package com.aireview.logging;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 应用日志查询：直接读取 Logback 文件（默认 {@code logs/aireview.log}），不做数据库存储。
 *
 * <ul>
 *   <li>只读取配置的应用日志文件，不接受任意文件路径；</li>
 *   <li>在同一目录内匹配 Logback 滚动文件（如 {@code aireview.log.2026-11-28.0.log}），
 *       与当前文件合并后按时间倒序返回，禁止扫描无关文件、禁止跟随目录外符号链接；</li>
 *   <li>单次查询总读取量受限（默认最近 32MB），优先读取当前文件与最新滚动文件；</li>
 *   <li>文件不存在 / 为空时返回空列表，不抛 500；</li>
 *   <li>所有返回字段都经过敏感信息脱敏，避免泄露密码 / Token / Authorization / Cookie 等。</li>
 * </ul>
 */
@Service
public class LogQueryService {
    private static final Logger log = LoggerFactory.getLogger(LogQueryService.class);

    static final int MAX_SIZE = 100;
    static final int MAX_KEYWORD_LENGTH = 200;
    static final int MAX_TRACE_ID_LENGTH = 64;
    /** 单次查询最多读取的总字节数（跨当前文件与滚动文件累计）。 */
    private static final long DEFAULT_MAX_TOTAL_READ_BYTES = 32L * 1024 * 1024;

    /** 匹配 Logback 输出：时间 级别 [线程] [traceId=xxx] logger - message。 */
    private static final Pattern LOG_LINE = Pattern.compile(
        "^(\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}\\.\\d{3})\\s+(\\S+)\\s+\\[[^\\]]*]\\s+\\[traceId=([^\\]]*)]\\s+(\\S+)\\s+-\\s+(.*)$");

    /** 滚动文件后缀：{@code .2026-11-28.0.log}。 */
    private static final Pattern ROLLING_SUFFIX = Pattern.compile("\\d{4}-\\d{2}-\\d{2}\\.\\d+\\.log");
    /** 从滚动文件名中提取日期与序号，用于按新旧排序。 */
    private static final Pattern ROLLING_KEY = Pattern.compile(".*\\.(\\d{4}-\\d{2}-\\d{2})\\.(\\d+)\\.log$");

    /** 敏感键值对：password / token / authorization / cookie / captcha / pat / jwt 等。 */
    private static final Pattern SENSITIVE = Pattern.compile(
        "(?i)\\b(password|passwd|pwd|secret|token|accesstoken|refreshtoken|authorization|cookie"
            + "|captcha|captchacode|captchakey|pat|jwt)\\b(\\s*[=:]\\s*)([^\\s,;\"'<>]+)");

    /** Bearer 令牌。 */
    private static final Pattern BEARER = Pattern.compile("(?i)(bearer\\s+)([a-z0-9._~+/=-]+)");

    /** 形如 xxx.yyy.zzz 的 JWT。 */
    private static final Pattern JWT = Pattern.compile("\\b[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\b");

    /** 时间戳格式为定宽 {@code yyyy-MM-dd HH:mm:ss.SSS}，字典序即时间序。 */
    private static final Comparator<LogEntry> NEWEST_FIRST =
        Comparator.comparing(LogEntry::timestamp).reversed();

    private final Path logFile;
    private final long maxTotalReadBytes;
    /** 当前文件名 + "."，用于识别同名前缀的滚动文件。 */
    private final String rollingPrefix;

    @Autowired
    public LogQueryService(@Value("${logging.file.name:logs/aireview.log}") String logFileName) {
        this(Paths.get(resolveLogFileName(logFileName)).toAbsolutePath().normalize(),
            DEFAULT_MAX_TOTAL_READ_BYTES);
    }

    /** 测试专用：直接指定日志文件，绕过 Spring 的日志路径配置。 */
    LogQueryService(Path logFile) {
        this(logFile, DEFAULT_MAX_TOTAL_READ_BYTES);
    }

    /** 测试专用：指定日志文件与总读取上限。 */
    LogQueryService(Path logFile, long maxTotalReadBytes) {
        this.logFile = logFile;
        this.maxTotalReadBytes = maxTotalReadBytes;
        String fileName = logFile.getFileName() == null ? "" : logFile.getFileName().toString();
        this.rollingPrefix = fileName + ".";
    }

    /** Spring Boot 初始化日志时会把实际文件路径写入 LOG_FILE 系统属性（绝对路径），优先使用以保证一致。 */
    private static String resolveLogFileName(String configured) {
        String resolved = System.getProperty("LOG_FILE");
        return resolved == null || resolved.isBlank() ? configured : resolved;
    }

    public LogPage query(int page, int size, String level, String keyword, String traceId) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
        String safeLevel = normalizeLevel(level);
        String safeKeyword = truncate(keyword, MAX_KEYWORD_LENGTH);
        String safeTraceId = truncate(traceId, MAX_TRACE_ID_LENGTH);

        List<LogEntry> entries = collectAndMerge(safeLevel, safeKeyword, safeTraceId);
        // 跨文件统一按时间倒序；稳定排序，相同时间戳保持读取顺序
        entries.sort(NEWEST_FIRST);
        return paginate(entries, safePage, safeSize);
    }

    /** 文件发现、跨文件读取、解析、筛选与去重；返回已合并的（未分页）日志条目。 */
    private List<LogEntry> collectAndMerge(String level, String keyword, String traceId) {
        List<LogEntry> entries = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        long budget = maxTotalReadBytes;

        for (Path file : discoverLogFiles()) {
            if (budget <= 0) {
                break;
            }
            long fileSize;
            try {
                fileSize = Files.size(file);
            } catch (IOException exception) {
                continue;
            }
            if (fileSize <= 0) {
                continue;
            }
            long readBytes = Math.min(budget, fileSize);
            List<String> lines = readTailLines(file, readBytes);
            budget -= readBytes;

            // 单个文件从尾部读取（lines 为旧→新），逆序遍历得到新→旧
            for (int i = lines.size() - 1; i >= 0; i--) {
                String line = lines.get(i);
                if (line.isBlank()) {
                    continue;
                }
                if (!seen.add(line)) {
                    continue; // 同一条日志因文件切换出现重复，去重
                }
                LogEntry entry = parse(line);
                if (matches(entry, level, keyword, traceId)) {
                    entries.add(entry);
                }
            }
        }
        return entries;
    }

    /** 发现当前文件与同目录下的滚动文件，按「最新优先」排序（当前文件最前）。 */
    private List<Path> discoverLogFiles() {
        List<Path> result = new ArrayList<>();
        Path dir = logFile.getParent();
        if (dir == null) {
            if (Files.isRegularFile(logFile)) {
                result.add(logFile);
            }
            return result;
        }

        Path realDir;
        try {
            realDir = dir.toRealPath();
        } catch (IOException exception) {
            return result; // 目录不存在，自然没有可读文件
        }

        if (Files.isRegularFile(logFile) && isSafeLogFile(logFile, realDir)) {
            result.add(logFile);
        }

        try (Stream<Path> stream = Files.list(dir)) {
            List<Path> rolling = stream
                .filter(path -> isRollingLogFile(path, realDir))
                .sorted(this::compareRollingNewestFirst)
                .toList();
            result.addAll(rolling);
        } catch (IOException exception) {
            log.warn("扫描日志滚动文件失败 dir={}", dir, exception);
        }
        return result;
    }

    /** 只接受与当前文件同名前缀、且符合 Logback 滚动命名（.yyyy-MM-dd.i.log）的文件。 */
    private boolean isRollingLogFile(Path path, Path realDir) {
        String name = path.getFileName().toString();
        if (!name.startsWith(rollingPrefix)) {
            return false;
        }
        String suffix = name.substring(rollingPrefix.length());
        if (!ROLLING_SUFFIX.matcher(suffix).matches()) {
            return false;
        }
        return Files.isRegularFile(path) && isSafeLogFile(path, realDir);
    }

    /** 禁止跟随解析到日志目录之外的符号链接。 */
    private static boolean isSafeLogFile(Path candidate, Path realDir) {
        try {
            Path real = candidate.toRealPath();
            Path parent = real.getParent();
            return parent != null && parent.equals(realDir);
        } catch (IOException exception) {
            return false;
        }
    }

    /** 滚动文件按日期倒序、同日按序号倒序（序号越大越新）。 */
    private int compareRollingNewestFirst(Path a, Path b) {
        String dateA = rollingDate(a);
        String dateB = rollingDate(b);
        if (!dateA.equals(dateB)) {
            return dateB.compareTo(dateA);
        }
        return Integer.compare(rollingIndex(b), rollingIndex(a));
    }

    private static String rollingDate(Path path) {
        Matcher matcher = ROLLING_KEY.matcher(path.getFileName().toString());
        return matcher.matches() ? matcher.group(1) : "";
    }

    private static int rollingIndex(Path path) {
        Matcher matcher = ROLLING_KEY.matcher(path.getFileName().toString());
        return matcher.matches() ? Integer.parseInt(matcher.group(2)) : 0;
    }

    /** 从文件尾部读取最多 {@code maxBytes} 字节，返回完整行（旧→新顺序）。 */
    private List<String> readTailLines(Path file, long maxBytes) {
        try {
            long fileSize = Files.size(file);
            if (fileSize == 0) {
                return List.of();
            }
            long start = Math.max(0, fileSize - maxBytes);
            byte[] buffer = new byte[(int) (fileSize - start)];
            try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "r")) {
                raf.seek(start);
                raf.readFully(buffer);
            }
            String content = new String(buffer, StandardCharsets.UTF_8);
            String[] rawLines = content.split("\n", -1);
            List<String> lines = new ArrayList<>(rawLines.length);
            for (int i = 0; i < rawLines.length; i++) {
                if (start > 0 && i == 0) {
                    continue; // 跳过从文件中间开始的不完整首行
                }
                String line = rawLines[i];
                if (line.endsWith("\r")) {
                    line = line.substring(0, line.length() - 1);
                }
                lines.add(line);
            }
            return lines;
        } catch (IOException | RuntimeException exception) {
            log.warn("读取日志文件失败 file={}", file, exception);
            return List.of();
        }
    }

    private static LogPage paginate(List<LogEntry> entries, int page, int size) {
        int total = entries.size();
        int start = (page - 1) * size;
        if (start >= total) {
            return new LogPage(List.of(), page, size, total, false);
        }
        int end = Math.min(start + size, total);
        List<LogEntry> items = new ArrayList<>(entries.subList(start, end));
        return new LogPage(items, page, size, total, page * size < total);
    }

    private static LogEntry parse(String line) {
        Matcher matcher = LOG_LINE.matcher(line);
        if (matcher.matches()) {
            String timestamp = matcher.group(1);
            String level = matcher.group(2);
            String traceId = emptyToNull(matcher.group(3));
            String logger = matcher.group(4);
            String message = matcher.group(5);
            return new LogEntry(timestamp, level, traceId, logger, redact(message), redact(line));
        }
        // 解析失败（例如堆栈续行）：保留原始行，其余字段给合理默认值
        return new LogEntry("", "INFO", null, "", redact(line), redact(line));
    }

    private static boolean matches(LogEntry entry, String level, String keyword, String traceId) {
        if (level != null && !level.equalsIgnoreCase(entry.level())) {
            return false;
        }
        if (keyword != null && !keyword.isBlank()) {
            String haystack = entry.message() + " " + entry.raw();
            if (!haystack.toLowerCase(Locale.ROOT).contains(keyword.toLowerCase(Locale.ROOT))) {
                return false;
            }
        }
        if (traceId != null && !traceId.isBlank()) {
            if (entry.traceId() == null || !entry.traceId().equals(traceId)) {
                return false;
            }
        }
        return true;
    }

    private static String normalizeLevel(String level) {
        if (level == null || level.isBlank()) {
            return null;
        }
        String upper = level.trim().toUpperCase(Locale.ROOT);
        return switch (upper) {
            case "INFO", "WARN", "ERROR", "DEBUG", "TRACE" -> upper;
            default -> null; // 非法级别直接忽略，不当作关键字
        };
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max);
    }

    private static String emptyToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }

    private static String redact(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        String result = BEARER.matcher(value).replaceAll("$1***");
        result = SENSITIVE.matcher(result).replaceAll("$1$2***");
        result = JWT.matcher(result).replaceAll("***");
        return result;
    }
}
