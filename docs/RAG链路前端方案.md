# AI_Review RAG 链路前端方案

## 一、现状与目标

RAG 需求文档把系统定义为「备忘录与个人知识库问答系统」：注册用户以本人笔记和 Markdown 文件为资料，在明确授权的范围内检索并由千问百炼生成带引用的回答。当前仓库中，索引侧已经完成——Markdown 切片、千问百炼嵌入、Milvus 写入、索引状态回写与失败重试均已落地；但问答侧尚未形成闭环：后端没有会话/消息/引用接口与对应数据表，前端也没有任何会话或问答页面。

本方案聚焦用户要求的前端部分，在不改动后端的前提下，按需求文档中的接口与数据契约设计前端实现，使前端代码可先行落地、可单测、可构建，并在后端接口就绪后直接联调。普通聊天与知识库问答在页面、状态和接口上保持分离，避免把资料带进普通聊天。

## 二、现状盘点

| 层次 | 已具备 | 未覆盖 |
|------|--------|------|
| 路由 | 笔记、文档、知识库、设置、管理 | `/chats`、`/chats/:id`、`/rag/sessions/:id` 等会话路由 |
| 页面 | 知识库详情（成员/资料管理） | 会话列表页、知识库问答页、普通聊天页 |
| 组件 | MarkdownRenderer、资料条目 | 消息气泡、引用卡片、范围选择器、提问输入框 |
| 状态 | notes、knowledgeBases、auth | chatSessions、ragSession、chat 三类 Pinia store |
| API | note、document、knowledgeBase、admin | chat、rag 两类类型化 API 封装与 TS 类型 |
| 入口 | 知识库详情页可关联资料 | 「开始问答」按钮与「普通聊天」导航入口 |

后端当前没有 `chat_session` / `chat_message` / `message_citation` 表，也没有 `POST /api/rag/sessions/{id}/messages` 接口。前端按需求文档契约预留，接口不可用时页面显示明确的空态或错误提示，不伪造回答与引用。

## 三、前端总体设计

### 3.1 路由

在 `AppLayout` 的受保护子路由下新增：

- `chats`：会话列表，按 mode 分为「知识库问答」与「普通聊天」两组。
- `chats/rag/new`：新建知识库问答会话，默认携带知识库 ID 或资料 ID 列表。
- `chats/rag/:id`：知识库问答会话详情，支持回看与续聊。
- `chats/chat/:id`：普通聊天会话详情；普通聊天不接收任何资料范围参数。

侧栏导航增加「问答」入口；知识库详情页增加「开始问答」按钮，跳转到 `chats/rag/new` 并带上 `knowledgeBaseId` 查询参数。

### 3.2 页面与组件

| 文件 | 职责 |
|------|------|
| `views/ChatSessionListView.vue` | 会话列表、按模式分组、新建与删除入口 |
| `views/RagSessionView.vue` | 知识库问答主页面：范围摘要、消息流、引用、输入框 |
| `views/ChatView.vue` | 普通聊天主页面：无检索、无引用 |
| `components/chat/MessageBubble.vue` | 用户/助手消息，助手消息内渲染 Markdown |
| `components/chat/CitationCard.vue` | 引用卡片：序号、资料名、片段摘要、跳转原文 |
| `components/chat/ScopePicker.vue` | 范围选择：一个知识库或多个本人资料，展示索引状态 |
| `components/chat/Composer.vue` | 提问输入框，Enter 发送、Shift+Enter 换行，发送中禁用 |

消息流中的回答由 `MarkdownRenderer` 渲染；引用卡片使用服务端返回的 `content_snapshot`，不重新查询原文，保证历史回答可回看。

### 3.3 状态管理

新增三个 setup 语法 Pinia store，与现有 `stores/notes.ts` 风格一致：

- `stores/chatSessions.ts`：`sessions`、`load()`、`create()`、`remove()`，按 mode 过滤。
- `stores/ragSession.ts`：`current`、`messages`、`citations`、`scope`、`loading`、`error`、`ask()`、`loadSession()`。`ask()` 提交问题与范围，成功后把回答与引用追加到消息流。
- `stores/chat.ts`：普通聊天会话状态；严禁持有 `knowledgeBaseId` / `resourceIds` 等资料字段。

范围选择只在 RAG store 中存在。切换会话时重新拉取服务端保存的 `selected_scope` 与引用快照，localStorage 不保存问答内容。

## 四、API 契约与类型

新增 `src/types/chat.ts`，与需求文档的会话模型对应：

- `ChatMode = 'chat' | 'rag'`
- `ChatSession { id, mode, title, createdAt, updatedAt }`
- `ChatMessage { id, role: 'user' | 'assistant', content, createdAt, citations?: Citation[] }`
- `Citation { ordinal, chunkId, resourceType, resourceId, resourceName, contentSnapshot }`
- `SelectedScope { knowledgeBaseId?: number; resourceIds?: Array<{ resourceType: 'NOTE' | 'DOCUMENT'; resourceId: number }> }`

新增 `src/api/chat.ts`，统一走 `request.ts` 的 Result 解析：

| 方法 | 路径 | 用途 |
|------|------|------|
| GET | `/api/chat/sessions?mode=rag` | 会话列表 |
| POST | `/api/chat/sessions` | 新建会话，body 含 mode 与可选 title |
| DELETE | `/api/chat/sessions/{id}` | 删除会话 |
| GET | `/api/chat/sessions/{id}/messages` | 回看消息与引用快照 |
| POST | `/api/chat/sessions/{id}/messages` | 普通聊天提问，不发送资料范围 |
| POST | `/api/rag/sessions/{id}/messages` | 知识库问答提问，body 含 question 与 selectedScope |

接口路径以需求文档 `POST /api/rag/sessions/{id}/messages` 为权威；其余路径为前端按 REST 惯例的预留约定，后端实现时以同一组路径落地即可。请求头由 `request.ts` 注入 Bearer Token，前端不传 userId。

错误口径：空范围、未索引资料、检索无结果分别提示「请选择知识库或资料」「所选资料尚未完成索引」「未找到依据，回答不展示引用」；401 由拦截器跳转登录，403/404 在页面内提示。

## 五、与现有页面接入

1. `AppLayout.vue` 的 `navItems` 增加「问答」，图标沿用现有线性风格，指向 `chats`。
2. `KnowledgeBaseDetailView.vue` 在标题操作区增加「开始问答」按钮，跳转到 `chats/rag/new?knowledgeBaseId=<id>`；仅知识库成员可见，VIEWER 也可问答。
3. `ResourceItem.vue` 已有索引状态展示，问答范围选择器复用同样的资料列表与状态字段，只列出 `INDEXED` 资料。
4. 不修改笔记编辑器、文档上传、管理后台与既有鉴权逻辑。

## 六、实施步骤

1. **P0 类型与 API**：新增 `types/chat.ts`、`api/chat.ts` 及对应 spec，覆盖 URL、方法、body 与 Result 解析。
2. **P1 Store**：新增三个 store 与单测，覆盖加载、新建、提问、引用追加、错误与未索引拦截。
3. **P2 组件与页面**：实现 MessageBubble、CitationCard、ScopePicker、Composer 与三个页面，接入 MarkdownRenderer 与现有 CSS 变量。
4. **P3 路由与入口**：登记路由、侧栏入口、知识库详情页按钮，补路由守卫。
5. **P4 验证**：`npm run test -- --run` 与 `npm run build` 全绿；后端接口就绪后补联调测试。

## 七、测试清单

- `api/chat.spec.ts`：所有 URL/方法/body 正确，401 与业务错误透传。
- `stores/chatSessions.spec.ts`、`stores/ragSession.spec.ts`、`stores/chat.spec.ts`：加载、新建、提问成功/失败、续聊、引用快照回显、普通聊天不带资料字段。
- 组件测试：范围为空时禁止发送；未索引资料不可选；引用卡片显示快照且序号稳定；助手消息 Markdown 渲染且原生 HTML 被关闭。
- 手动验收：从知识库详情点击「开始问答」→ 选择范围 → 提问 → 看到回答与引用 → 刷新后回看历史；普通聊天不出现资料选择器。

## 八、风险与边界

- 后端接口与数据表尚未实现，前端只能以契约方式落地；联调前不得把 mock 数据当真实回答展示。
- 需求中的普通聊天使用 DeepSeek、知识库问答使用千问百炼，前端不感知模型名，只按 mode 区分。
- 引用必须为不可变快照；历史会话不能因为资料后续修改而改变展示内容。
- 会话与消息不落 localStorage，避免敏感问答留在浏览器；刷新后依赖服务端会话列表恢复。
- 本轮只补前端；后端会话接口、建表与 RAG 编排属于后续独立工作，不在本次交付范围内。
