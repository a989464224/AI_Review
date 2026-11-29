package com.aireview.logging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.aireview.util.UserContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestLoggingFilterTest {
    private RequestLoggingFilter filter;
    private ListAppender<ILoggingEvent> appender;
    private Logger logger;

    @BeforeEach
    void setUp() {
        filter = new RequestLoggingFilter();
        logger = (Logger) LoggerFactory.getLogger(RequestLoggingFilter.class);
        appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void tearDown() {
        logger.detachAppender(appender);
        UserContext.clear();
        MDC.clear();
    }

    private static MockHttpServletRequest apiRequest(String uri) {
        return new MockHttpServletRequest("GET", uri);
    }

    @Test
    void generatesTraceIdAndReturnsItInResponseHeader() throws Exception {
        MockHttpServletRequest request = apiRequest("/api/health");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> mdcTraceId = new AtomicReference<>();

        filter.doFilter(request, response, (req, res) -> mdcTraceId.set(MDC.get("traceId")));

        String header = response.getHeader("X-Trace-Id");
        assertThat(header).isNotBlank();
        assertThat(UUID.fromString(header).toString()).isEqualTo(header);
        assertThat(mdcTraceId.get()).isEqualTo(header);
    }

    @Test
    void reusesValidTraceIdFromHeader() throws Exception {
        MockHttpServletRequest request = apiRequest("/api/health");
        request.addHeader("X-Trace-Id", "trace-123_45.6789");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (req, res) -> {
        });

        assertThat(response.getHeader("X-Trace-Id")).isEqualTo("trace-123_45.6789");
    }

    @Test
    void regeneratesTraceIdWhenHeaderInvalidOrTooLong() throws Exception {
        // 非法（含空格）→ 重新生成
        MockHttpServletRequest invalid = apiRequest("/api/health");
        invalid.addHeader("X-Trace-Id", "bad trace id");
        MockHttpServletResponse invalidResponse = new MockHttpServletResponse();
        filter.doFilter(invalid, invalidResponse, (req, res) -> {
        });
        assertThat(invalidResponse.getHeader("X-Trace-Id")).isNotEqualTo("bad trace id");
        UUID.fromString(invalidResponse.getHeader("X-Trace-Id"));

        // 超长 → 重新生成
        String overlong = "a".repeat(200);
        MockHttpServletRequest tooLong = apiRequest("/api/health");
        tooLong.addHeader("X-Trace-Id", overlong);
        MockHttpServletResponse tooLongResponse = new MockHttpServletResponse();
        filter.doFilter(tooLong, tooLongResponse, (req, res) -> {
        });
        assertThat(tooLongResponse.getHeader("X-Trace-Id")).isNotEqualTo(overlong);
        UUID.fromString(tooLongResponse.getHeader("X-Trace-Id"));
    }

    @Test
    void clearsMdcAfterRequest() throws Exception {
        MockHttpServletRequest request = apiRequest("/api/health");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (req, res) ->
            assertThat(MDC.get("traceId")).isNotBlank());

        assertThat(MDC.get("traceId")).isNull();
    }

    @Test
    void clearsMdcEvenWhenChainThrows() throws Exception {
        MockHttpServletRequest request = apiRequest("/api/health");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain throwing = (req, res) -> {
            throw new ServletException("boom");
        };

        assertThatThrownBy(() -> filter.doFilter(request, response, throwing))
            .isInstanceOf(ServletException.class);

        assertThat(MDC.get("traceId")).isNull();
    }

    @Test
    void doesNotLogQueryString() throws Exception {
        MockHttpServletRequest request = apiRequest("/api/health");
        request.setQueryString("password=hunter2&token=secret");
        request.addParameter("password", "hunter2");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (req, res) -> {
        });

        String message = singleMessage();
        assertThat(message).contains("uri=/api/health");
        assertThat(message).doesNotContain("hunter2", "secret", "password", "token");
    }

    @Test
    void doesNotLogPasswordTokenOrAuthorization() throws Exception {
        MockHttpServletRequest request = apiRequest("/api/notes");
        request.addHeader("Authorization", "Bearer supersecret.jwt.token");
        request.addHeader("X-Trace-Id", "trace-abc");
        request.setContent("{\"password\":\"p@ss\",\"refreshToken\":\"rft\"}".getBytes());
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (req, res) -> {
        });

        String message = singleMessage();
        assertThat(message).contains("traceId=trace-abc");
        assertThat(message)
            .doesNotContain("supersecret", "jwt", "Authorization", "p@ss", "refreshToken", "rft");
    }

    @Test
    void logsUserIdFromUserContext() throws Exception {
        UserContext.set(42L);
        MockHttpServletRequest request = apiRequest("/api/notes");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (req, res) -> {
        });

        assertThat(singleMessage()).contains("userId=42");
    }

    @Test
    void logsAnonymousWhenNoUserContext() throws Exception {
        MockHttpServletRequest request = apiRequest("/api/health");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (req, res) -> {
        });

        assertThat(singleMessage()).contains("userId=anonymous");
    }

    @Test
    void skipsNonApiRequests() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/actuator/health");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (req, res) -> {
        });

        assertThat(response.getHeader("X-Trace-Id")).isNull();
        assertThat(appender.list).isEmpty();
    }

    @Test
    void logs500ErrorWhenChainThrowsServletException() throws Exception {
        MockHttpServletRequest request = apiRequest("/api/health");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain throwing = (req, res) -> {
            throw new ServletException("boom");
        };

        assertThatThrownBy(() -> filter.doFilter(request, response, throwing))
            .isInstanceOf(ServletException.class);

        ILoggingEvent event = singleEvent();
        assertThat(event.getLevel()).isEqualTo(Level.ERROR);
        assertThat(event.getFormattedMessage()).contains("status=500");
    }

    @Test
    void logs500ErrorWhenChainThrowsIOException() throws Exception {
        MockHttpServletRequest request = apiRequest("/api/health");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain throwing = (req, res) -> {
            throw new IOException("broken pipe");
        };

        assertThatThrownBy(() -> filter.doFilter(request, response, throwing))
            .isInstanceOf(IOException.class);

        ILoggingEvent event = singleEvent();
        assertThat(event.getLevel()).isEqualTo(Level.ERROR);
        assertThat(event.getFormattedMessage()).contains("status=500");
    }

    @Test
    void rethrowsOriginalExceptionAndClearsMdc() throws Exception {
        MockHttpServletRequest request = apiRequest("/api/health");
        MockHttpServletResponse response = new MockHttpServletResponse();
        ServletException original = new ServletException("boom");
        FilterChain throwing = (req, res) -> {
            throw original;
        };

        assertThatThrownBy(() -> filter.doFilter(request, response, throwing))
            .isSameAs(original);
        assertThat(MDC.get("traceId")).isNull();
    }

    @Test
    void logsActualStatusForHandledRequest() throws Exception {
        MockHttpServletRequest request = apiRequest("/api/notes");
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setStatus(404);

        filter.doFilter(request, response, (req, res) -> {
        });

        ILoggingEvent event = singleEvent();
        assertThat(event.getLevel()).isEqualTo(Level.WARN);
        assertThat(event.getFormattedMessage()).contains("status=404");
    }

    private ILoggingEvent singleEvent() {
        List<ILoggingEvent> events = appender.list;
        assertThat(events).hasSize(1);
        return events.get(0);
    }

    private String singleMessage() {
        return singleEvent().getFormattedMessage();
    }
}
