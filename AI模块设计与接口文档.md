# AI 模块设计与接口文档（前端对接版）

更新时间：2026-12-10。

本文依据 `src/main/java/cn/lwccxy/campusloop/ai/controller` 下的实际接口，以及相关 DTO、服务、消息实体和 SSE 发送代码整理。下列路径均为完整路径，部署域名由前端的 `baseUrl` 提供。

## 1. 接口总览

当前共 7 个接口。

| 功能 | 方法 | 完整路径 | 成功返回 |
|---|---|---|---|
| 创建会话 | POST | `/api/ai/conversations` | `Response<AiConversation>` |
| 发送问题 | POST | `/api/ai/chat` | SSE 流 |
| 停止生成 | POST | `/api/ai/chat/interrupt` | `Response<Void>` |
| 回答澄清问题并继续 | POST | `/api/ai/chat/resume` | SSE 流 |
| 会话列表 | GET | `/api/ai/conversations` | `PageResponse<AiConversation>` |
| 历史消息 | GET | `/api/ai/conversations/{conversationId}/messages` | `Response<AiMessagePage>` |
| 删除会话及消息 | DELETE | `/api/ai/conversations/{conversationId}` | `Response<Void>` |

已补充独立创建会话接口；当前仍没有会话详情、修改标题、执行状态查询接口。

### 创建会话

`POST /api/ai/conversations`，携带登录令牌，请求体为 `{ "title": "买教材" }`。
`title` 可省略，最多 200 字；省略或空白时使用“新对话”。响应为普通成功外层，
`data` 是已持久化的 `AiConversation`，包含真实 `id`。前端首次发送前调用本接口，
随后将 `data.id` 传入聊天接口，不猜测 ID，也不从刷新后的会话列表推断本轮归属。

## 2. 通用约定

### 2.1 登录与请求头

所有接口均要求登录，携带登录接口返回的 token：

```http
Authorization: Bearer <token>
```

POST 接口使用 JSON 请求体：

```http
Content-Type: application/json
```

普通 JSON 接口可使用 `Accept: application/json`；发送问题和恢复对话使用 `Accept: text/event-stream`。用户 ID、消息角色、操作人均由后端决定，前端不需要提交。

### 2.2 普通响应

```json
{
  "success": true,
  "message": null,
  "errorCode": null,
  "data": null
}
```

| 字段 | 类型 | 含义 |
|---|---|---|
| success | boolean | 本次请求是否成功 |
| message | string / null | 失败说明；成功时可为空 |
| errorCode | string / null | 业务错误码；成功时可为空 |
| data | 对应业务数据 / null | 实际数据；无返回数据时为空 |

示例保留空字段；前端同时兼容字段为 `null` 或被序列化配置省略的情况。

### 2.3 ID、时间与分页

- ID 对应后端 `Long`，当前实体按 JSON 数字返回。示例使用 JavaScript 安全整数；若数据可能超过 `Number.MAX_SAFE_INTEGER`，需要与后端统一字符串 ID 契约，不能先用普通 `JSON.parse` 丢失精度再转字符串。
- `createTime`、`updateTime` 对应 `LocalDateTime`，常见格式为 `2026-12-10T20:00:00`，可能带小数秒；字段本身不包含时区偏移。当前配置时区为 `Asia/Shanghai`，前端不要自行追加 `Z`。
- 会话列表使用页码分页，页码从 1 开始。
- 消息列表使用 `beforeId` 游标读取更早记录，不支持 `pageNo` 或 `afterId`。

## 3. 发送问题

```http
POST /api/ai/chat
Content-Type: application/json
Accept: text/event-stream
Authorization: Bearer <token>
```

请求体：

```json
{
  "conversationId": 357,
  "question": "帮我整理一下购买二手显示器时需要注意的事项"
}
```

| 字段 | 类型 | 必填 | 规则 |
|---|---|---|---|
| conversationId | number（Long） | 是 | 继续已有会话时使用会话列表返回的本人会话 ID；首次聊天的特殊行为见下文 |
| question | string | 是 | 不允许为 null、空串或纯空白，Java 字符串长度最多 4000，由服务层校验 |

处理行为：

1. 会话存在且属于当前用户时，在该会话继续对话。
2. 会话存在但属于其他用户时，返回 `404 AI_CONVERSATION_NOT_FOUND`。
3. 传入的会话 ID 在数据库中不存在时，后端创建新会话，由数据库生成真实 ID。真实 ID 不保证与请求中的 ID 相同。
4. 新会话标题取去除首尾空白后的问题前 8 个 Unicode 码点，不足 8 个时使用完整文本。目前异步生成标题仍是 TODO。
5. 后端先保存 `USER` 消息，再运行模型；合法的最终回答保存为 `ASSISTANT` 消息。

**首次聊天：** 前端先调用 `POST /api/ai/conversations` 获得真实 ID，再调用聊天接口。SSE 仍不返回会话 ID；不要提交临时 ID，也不要通过“刷新列表取第一条”关联会话。

成功时返回 `text/event-stream`，没有 `Response` 外层，事件格式见第 8 节。请求在建立流之前被拒绝时，返回 JSON 错误。

请求体校验现状：`ChatRequestDTO.conversationId` 虽声明了 `@NotNull @Positive`，但控制器的请求体没有 `@Valid`，因此不能依赖这两个注解产生稳定的 400 响应。前端应主动校验必填字段，并兼容服务端 500 错误；空值 ID 可能在拆箱时触发异常。

## 4. 停止生成

```http
POST /api/ai/chat/interrupt
Content-Type: application/json
Authorization: Bearer <token>
```

```json
{
  "conversationId": 357
}
```

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| conversationId | number（Long） | 是 | 要停止的本人会话真实 ID |

成功响应为第 2.2 节的普通成功响应，`data` 为空。

- 后端先校验会话归属。
- 本机找到活跃 Agent 时发出中断请求，并尝试在原 SSE 连接发送一条 `delta` 文本，然后关闭该连接：`已经成功中断Agent执行, 还有什么可以帮助到您的吗？`。
- 没有找到活跃 Agent 时也可能返回成功；成功响应不包含“是否找到任务”字段，不代表一定停止了某个运行中的任务。
- 未在本机命中时会尝试 Redis 广播，但当前源码中未发现该广播的订阅处理，不能据此保证跨节点中断。
- 中断后可能仍有模型收尾和消息持久化过程，前端可在流结束后重新查询历史消息。

前端“停止”按钮应调用本接口。仅中止浏览器 fetch 连接不能视为服务端 Agent 已经停止。此请求体没有字段校验注解，前端需校验 ID 非空。

## 5. 回答澄清问题并继续

```http
POST /api/ai/chat/resume
Content-Type: application/json
Accept: text/event-stream
Authorization: Bearer <token>
```

```json
{
  "conversationId": 357,
  "toolCallId": "call_example_001",
  "answer": "主要用于学习，预算 500 元以内"
}
```

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| conversationId | number（Long） | 是 | 产生澄清问题的本人会话真实 ID |
| toolCallId | string | 是 | 上一次 `ask` 事件携带的 `toolCallId`，原样回传 |
| answer | string | 是 | 用户选择的选项文本或自行输入的回答 |

使用流程：

1. 收到 `ask` 事件后，保存 `toolCallId`，展示 `input.question` 和可选的 `input.options`。
2. 原 SSE 会结束，前端进入等待用户补充信息的状态。
3. 用户回答后，用同一 `conversationId` 和保存的 `toolCallId` 调用本接口，打开新的 SSE 连接。
4. 用户的 `answer` 会先保存为 `USER` 消息，随后作为 `ask_user` 工具结果交给 Agent 恢复执行。
5. 后续可能继续收到 `delta`，也可能再次收到 `ask`；以最新澄清事件的 `toolCallId` 继续交互。

此接口不使用普通 JSON 成功外层。当前请求 DTO 没有非空、长度等校验注解，也没有显式验证 `toolCallId` 是否对应当前等待的澄清请求；前端须按已收到的 `ask` 关联提交，不要自行构造标识或重复提交。

## 6. 会话列表

```http
GET /api/ai/conversations?pageNo=1&pageSize=20
Authorization: Bearer <token>
```

| 参数 | 位置 | 类型 | 必填 | 默认值 | 约束 |
|---|---|---|---|---|---|
| pageNo | Query | integer | 否 | 1 | ≥ 1 |
| pageSize | Query | integer | 否 | 20 | 1～100 |

仅返回当前用户的会话，按 `updateTime DESC, id DESC` 排序。

```json
{
  "success": true,
  "message": null,
  "errorCode": null,
  "data": [
    {
      "id": 357,
      "userId": 12,
      "title": "帮我整理一下购买",
      "messageCount": 0,
      "createTime": "2026-12-10T20:00:00",
      "updateTime": "2026-12-10T20:00:00"
    }
  ],
  "pageNo": 1,
  "totalCount": 1,
  "pageSize": 20,
  "totalPage": 1
}
```

分页字段与 `success`、`data` 同级，`data` 直接是数组，不存在 `data.records` 或 `data.list`。

| 会话字段 | 类型 | 说明 |
|---|---|---|
| id | number（Long） | 会话真实 ID，后续发送、查询、停止、恢复、删除均使用此值 |
| userId | number（Long） | 会话归属用户 |
| title | string | 会话标题 |
| messageCount | integer | 存储的消息计数字段；当前聊天链路不会随消息追加同步更新，不能据此判断历史是否为空 |
| createTime | string | 创建时间 |
| updateTime | string | 会话记录的更新时间；当前聊天追加消息不会主动同步更新此字段 |

空列表返回 `data: []`、`totalCount: 0`、`totalPage: 0`。是否还有下一页可通过 `pageNo < totalPage` 判断。

## 7. 历史消息与删除会话

### 7.1 查询历史消息

```http
GET /api/ai/conversations/357/messages?size=30
Authorization: Bearer <token>
```

| 参数 | 位置 | 类型 | 必填 | 默认值 | 约束 |
|---|---|---|---|---|---|
| conversationId | Path | number（Long） | 是 | — | 正整数，且属于当前用户 |
| beforeId | Query | number（Long） | 否 | — | 正整数，必须是同一用户、同一会话的消息 ID |
| size | Query | integer | 否 | 30 | 1～100 |

首次进入会话不传 `beforeId`，读取最新一页。加载更早记录时使用上一次返回的 `nextCursor`。

```json
{
  "success": true,
  "message": null,
  "errorCode": null,
  "data": {
    "items": [
      {
        "id": 973,
        "conversationId": 357,
        "userId": 12,
        "role": "USER",
        "content": "帮我整理一下购买二手显示器时需要注意的事项",
        "createdBy": 12,
        "createTime": "2026-12-10T20:00:00"
      },
      {
        "id": 974,
        "conversationId": 357,
        "userId": 12,
        "role": "ASSISTANT",
        "content": "可以先检查屏幕、接口和保修情况。",
        "createdBy": 12,
        "createTime": "2026-12-10T20:00:05"
      }
    ],
    "nextCursor": 973,
    "hasMore": false
  }
}
```

| 字段 | 类型 | 说明 |
|---|---|---|
| items | AiMessage[] | 本页消息，按 `createTime ASC, id ASC` 正序排列 |
| nextCursor | number（Long）/ null | 本页最早消息的 ID；仅在本页没有消息时为空，`hasMore=false` 时仍可能有值 |
| hasMore | boolean | 是否还有更早的消息，以此字段决定是否继续翻页 |

上拉加载示例：`GET /api/ai/conversations/357/messages?size=30&beforeId=973`。读取的是游标之前的消息，不包含游标本身。新一页应插入当前消息列表头部，并按消息 `id` 去重。

`AiMessage` 字段说明：

| 字段 | 类型 | 说明 |
|---|---|---|
| id | number（Long） | 消息唯一 ID |
| conversationId | number（Long） | 所属会话 |
| userId | number（Long） | 归属用户 |
| role | string | `USER`、`ASSISTANT`、`TOOL` |
| content | string | 用户/助手正文，或 TOOL 的 JSON 字符串 |
| createdBy | number（Long） | 发起本次交互的认证用户，助手消息中也可能等于该用户 |
| createTime | string | 创建时间 |

当前实体不返回 `modelName`、`status`、`clientMessageId` 等字段。

澄清请求会保存为 `TOOL` 消息，`content` 是字符串，解析后的结构与 `ask` 事件数据一致：

```json
{
  "toolCallId": "call_example_001",
  "input": {
    "question": "你的预算是多少？",
    "options": ["500 元以内", "500～1000 元"]
  }
}
```

前端可对 TOOL.content 尝试 `JSON.parse`，识别成功后展示为澄清卡片；对无法识别的工具内容保留兼容展示。仅凭历史中存在 TOOL 消息不能断定仍在等待回答，后面可能已有用户回复。

空会话返回 `items: []`、`nextCursor: null`、`hasMore: false`。游标不存在或不属于同一用户、同一会话时，返回 `404 AI_MESSAGE_NOT_FOUND`。

### 7.2 删除会话及全部关联消息

```http
DELETE /api/ai/conversations/357
Authorization: Bearer <token>
```

无请求体。路径参数 `conversationId` 必须为正整数。成功响应为第 2.2 节的普通成功响应，`data` 为空。

- 仅允许删除当前用户的会话。
- 同一事务中先删除该会话所有 `ai_message`，再删除 `ai_conversation`，任一步失败都会回滚。
- 会话不存在、已被删除或属于其他用户时，返回 `404 AI_CONVERSATION_NOT_FOUND`；重复删除不会再次返回成功。
- 删除与消息追加使用同一会话锁，删除后拒绝后续消息写入。
- 当前删除接口不会主动停止正在执行的 Agent，也不会主动关闭对应 SSE。页面删除正在生成的会话时，建议先调用停止接口，再调用删除，并清理本地流和页面状态。
- 删除范围为会话表及关联消息表；AgentScope 的 `agentscope_session` 记忆记录未在此接口中清理。

## 8. SSE 事件与前端读取示例

### 8.1 当前实际发送的事件

按当前 `SseEmitterSender.send` 调用位置，实际发送的命名事件为以下两种：

| event | data 类型 | 前端处理 |
|---|---|---|
| delta | 原始文本字符串 | 直接追加到当前回复，保留空格和换行；不要统一调用 JSON.parse |
| ask | JSON 对象 | 解析 `toolCallId`、`input.question`、`input.options`，进入等待回答状态 |

文本增量示例：

```text
event:delta
data:可以先检查

event:delta
data:屏幕、接口和保修情况。

```

澄清事件示例：

```text
event:ask
data:{"toolCallId":"call_example_001","input":{"question":"你的预算是多少？","options":["500 元以内","500～1000 元"]}}

```

`input.options` 可缺省或为空数组，此时展示自由输入框；选中选项后可将选项文本作为 `answer`。`input` 来自模型的工具调用参数，前端应做结构判断并保留自由输入方式。

`SseEventEnum` 还声明了 `init`、`status`、`heartbeat`、`thinking`、`intent_start`、`intent_progress`、`intent_end`、`tool_start`、`tool_result`、`tool_error`、`items`、`draft`、`interrupted`、`confirm`、`agent_event`、`complete`、`error`、`plan_update`、`recommend_questions`，但当前链路没有实际发送这些事件。`ProgressNotificationHook` 当前也没有调用发送器，前端不能等待这些事件推进状态。

### 8.2 流结束、错误和重试

- 正常回复和澄清暂停通过关闭 SSE 连接结束，不发送 `complete` 或 `[DONE]`。前端通过 reader 的 `done` 结束加载状态。
- 若收到过 `ask`，流结束后保留等待用户补充信息的界面。
- 模型失败、后台任务提交失败等情况也可能只关闭连接，没有 `error` 事件。因此 EOF 只表示连接结束，不能单独证明回复成功。
- 最终模型回答会持久化，但目前没有最终全文事件。结束后应查询历史消息，用落库的 `ASSISTANT` 内容校准展示，兼容模型没有发送增量的情况。中断后若历史尚未出现最终记录，可由用户稍后刷新。
- 同一会话同时建立新流会替换并关闭旧 SSE。当前没有明确的同会话生成互斥错误契约，前端应在一轮完成前禁用重复发送。
- 当前没有请求幂等键和断点续传；重复发送会再次保存 USER 消息，不要自动重放 POST 请求，也不要使用 `Last-Event-ID` 恢复。
- 发送和恢复的 SSE 超时统一为 `1800000` 毫秒，即 30 分钟；前端流请求同样使用 30 分钟绝对超时。当前没有心跳事件，代理和网络也可能提前关闭连接。前端超时后尝试调用中断接口，并允许刷新历史查看落库结果，不自动重放 POST。

### 8.3 fetch 读取示例

接口采用 POST、JSON 请求体和 Bearer token，应使用 `fetch` 读取流；浏览器原生 `EventSource` 不支持这种 POST 用法。

下面示例同时适用于 `/api/ai/chat` 和 `/api/ai/chat/resume`，按事件边界解析，支持 UTF-8 跨块、LF/CRLF 换行及多行 data。`delta` 保留原始文本，只有 `ask` 做 JSON 解析。

```javascript
async function readAiStream({ baseUrl = "", path, token, body, signal, onEvent }) {
  const response = await fetch(`${baseUrl}${path}`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${token}`,
      "Content-Type": "application/json",
      Accept: "text/event-stream"
    },
    body: JSON.stringify(body),
    signal
  });

  const contentType = response.headers.get("content-type") || "";
  if (!response.ok || !contentType.includes("text/event-stream")) {
    const text = await response.text();
    let detail;
    try { detail = JSON.parse(text); } catch { detail = null; }
    const error = new Error(detail?.message || `请求失败：HTTP ${response.status}`);
    error.status = response.status;
    error.errorCode = detail?.errorCode;
    throw error;
  }
  if (!response.body) throw new Error("浏览器未提供可读取的响应流");

  const reader = response.body.getReader();
  const decoder = new TextDecoder("utf-8");
  let buffer = "";

  function dispatch(frame) {
    let event = "message";
    const data = [];
    for (const line of frame.split(/\r?\n/)) {
      if (!line || line.startsWith(":")) continue;
      const colon = line.indexOf(":");
      const field = colon < 0 ? line : line.slice(0, colon);
      let value = colon < 0 ? "" : line.slice(colon + 1);
      if (value.startsWith(" ")) value = value.slice(1);
      if (field === "event") event = value;
      if (field === "data") data.push(value);
    }
    if (!data.length) return;
    const text = data.join("\n");
    if (event === "delta") onEvent({ event, data: text });
    else if (event === "ask") onEvent({ event, data: JSON.parse(text) });
    // 未知事件保留兼容，不将它们当成普通回复。
  }

  function drain() {
    let boundary;
    while ((boundary = /\r?\n\r?\n/.exec(buffer)) !== null) {
      dispatch(buffer.slice(0, boundary.index));
      buffer = buffer.slice(boundary.index + boundary[0].length);
    }
  }

  try {
    while (true) {
      const { value, done } = await reader.read();
      if (done) break;
      buffer += decoder.decode(value, { stream: true });
      drain();
    }
    buffer += decoder.decode();
    drain();
    // 没有空行结束的不完整事件不交给界面。
  } catch (error) {
    try { await reader.cancel(); } catch { /* 连接可能已经关闭。 */ }
    throw error;
  } finally {
    reader.releaseLock();
  }
}

// conversationId 必须是已确认的本人会话真实 ID。
async function sendQuestion(baseUrl, token, conversationId, question, onEvent, signal) {
  await readAiStream({
    baseUrl,
    path: "/api/ai/chat",
    token,
    body: { conversationId, question },
    signal,
    onEvent
  });
  // 此处仅表示流结束。界面结束 loading，并重新查询该会话历史进行校准。
}

async function answerClarification(baseUrl, token, conversationId, toolCallId, answer, onEvent, signal) {
  await readAiStream({
    baseUrl,
    path: "/api/ai/chat/resume",
    token,
    body: { conversationId, toolCallId, answer },
    signal,
    onEvent
  });
}
```

调用方应在 `finally` 中清理 loading；收到 `delta` 时追加文本，收到 `ask` 时保存澄清信息。调用方可以使用 `AbortController` 清理本地连接；需要停止生成时仍要调用停止接口。

## 9. 错误码

流建立前和普通 JSON 接口的失败示例：

```json
{
  "success": false,
  "message": "AI会话不存在",
  "errorCode": "AI_CONVERSATION_NOT_FOUND",
  "data": null
}
```

| HTTP 状态 | errorCode | 典型场景 | 前端建议 |
|---|---|---|---|
| 400 | INVALID_ARGUMENT | 问题为空/超过 4000；查询参数不满足约束；JSON 或参数类型错误 | 展示输入提示 |
| 401 | AUTH_NOT_LOGIN | 未登录或登录态失效 | 重新登录 |
| 403 | AUTH_FORBIDDEN | 当前账号不可使用 AI，例如非 ACTIVE 状态或角色为 AI | 展示后端提示 |
| 404 | AI_CONVERSATION_NOT_FOUND | 查询、删除、停止或恢复的会话不存在或不属于本人；发送时传入他人的已有会话 ID | 清理过期会话选择，刷新列表 |
| 404 | AI_MESSAGE_NOT_FOUND | 历史查询的 beforeId 无效或属于其他会话/用户 | 清空游标并重新加载 |
| 409 | RESOURCE_CONFLICT | 数据完整性冲突 | 提示刷新后重试 |
| 429 | RATE_LIMITED / AUTH-20000 | 写请求触发全局限流 | 稍后重试，避免连续提交 |
| 503 | DEPENDENCY_UNAVAILABLE / AUTH_REDIS_UNAVAILABLE | 依赖或认证缓存不可用 | 展示暂不可用，保留输入 |
| 500 | INTERNAL_ERROR | 未覆盖的后端异常，例如缺失 ID 导致拆箱异常 | 保留输入，提示稍后重试 |

全局写请求限流默认每分钟 120 次，实际以部署配置为准。错误响应以 HTTP 状态和 `errorCode` 为准；不要按中文文案做业务判断。流建立后的模型错误不保证以本表形式返回，按第 8.2 节处理。

## 10. 推荐页面对接顺序与当前限制

1. 进入 AI 页面，请求会话列表；选中会话后请求最新一页消息。
2. 用户发送问题时，本地暂存输入并开启 SSE；一轮进行中禁用重复发送。
3. 收到 `delta` 追加文本；收到 `ask` 展示澄清卡片并保存 `toolCallId`。
4. 用户回答澄清问题时调用 `/api/ai/chat/resume`，读取新 SSE。
5. 流结束后结束 loading，查询历史消息并刷新会话列表；历史列表与本地临时消息合并时按服务器消息 ID 去重。
6. 上拉历史使用 `nextCursor`，只在 `hasMore=true` 时继续。
7. 停止按钮调用 `/api/ai/chat/interrupt`；删除生成中的会话先尝试停止，再删除并清理本地连接。

前后端联调时需确认的实现限制：

| 项目 | 当前实现及影响 |
|---|---|
| 首次新建会话 | 已提供 POST /api/ai/conversations 返回真实 ID，前端先创建再聊天 |
| 流完成/失败 | 没有 complete/error 事件；以 EOF 结束加载，再通过历史校准，不将断流直接视为成功 |
| 请求参数校验 | 三个聊天 POST 请求体均未启用 @Valid，resume/interrupt DTO 无字段约束，缺失参数可能返回 500 |
| 消息数量与会话更新时间 | 聊天使用 append 写入，未更新 messageCount/updateTime；列表不保证按最近发言顺序移动 |
| 并发与重试 | 没有公开的幂等键、重放和执行状态查询接口；同会话新流会替换旧流 |
| 停止与删除 | 删除不等于停止 Agent；跨节点停止没有可确认的订阅实现；删除未清理 AgentScope 记忆 |

## 11. 源码核对入口

- 路由：`src/main/java/cn/lwccxy/campusloop/ai/controller/AiChatController.java`、`AiConversationController.java`。
- 请求体：`src/main/java/cn/lwccxy/campusloop/ai/domain/dto/ChatRequestDTO.java`、`ChatInterruptDTO.java`、`ChatResumeDTO.java`。
- 返回数据：`src/main/java/cn/lwccxy/campusloop/ai/domain/entity/AiConversation.java`、`AiMessage.java`，以及 `domain/vo/AiMessagePage.java`。
- 流式执行与中断：`src/main/java/cn/lwccxy/campusloop/ai/service/ChatAgentPipeline.java`、`AgentRegistry.java`。
- 查询、归属与删除：`src/main/java/cn/lwccxy/campusloop/ai/service/AiConversationService.java`。
- 澄清事件：`src/main/java/cn/lwccxy/campusloop/ai/hook/ConfirmationHook.java`。
- SSE 格式：`src/main/java/cn/lwccxy/campusloop/ai/sse/SseEmitterSender.java`。
- 普通响应：`src/main/java/cn/lwccxy/campusloop/common/response/Response.java`、`PageResponse.java`。
- 错误状态：`src/main/java/cn/lwccxy/campusloop/config/GlobalExceptionHandler.java`。
