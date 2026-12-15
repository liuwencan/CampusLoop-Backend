# Chat 模块接口与 WebSocket

> 只读系统会话和 NOTICE 卡片，详见[系统通知前端对接文档](系统通知前端对接文档.md)。以下用户发送约定适用于 TEXT、IMAGE、ITEM。

代码目录：`src/main/java/cn/lwccxy/campusloop/business/chat`。

## 目录与数据设计

- `controller`：HTTP 接口。
- `service / service/impl`：参与者校验、幂等发送、会话复用、已读、事务。
- `mapper`：MyBatis-Plus Mapper 与消息游标查询、行锁。
- `domain/entity / dto / vo`：数据库实体、请求、公开响应。
- `config / websocket`：WebSocket 注册、一次性票据、连接管理、协议处理、提交后推送。

建表脚本：`src/main/resources/db/migration/V13__chat.sql`。所有关联都是逻辑外键，没有 FOREIGN KEY。
同一对用户将较小 ID 存入 user_low_id，较大 ID 存入 user_high_id，通过唯一键确保只有一个会话。咨询不同商品、双方交换买卖身份均复用它。
没有 message_count、buyer_unread_count、seller_unread_count、item_snapshot。未读以 receiver_id 和 read_at 实时统计。

## 初始化与配置

1. 现有数据库已执行 V1—V12 时，由 Flyway 执行 V13；仅手工维护表结构的环境可在审核后执行该 SQL。本文操作没有连接或修改业务数据库。
2. 确保已有 Redis 配置可用；Sa-Token、限流及一次性票据依赖 Redis。
3. 设置 `campusloop.chat.allowed-origins` 为前端实际 Origin；参考 application-sample.yml 的 CAMPUSLOOP_CHAT_ALLOWED_ORIGINS。生产使用 HTTPS/WSS。
4. 反向代理放行 `/ws/chat` 的 Upgrade / Connection 请求头；代理读取超时应大于心跳间隔。

当前连接注册表位于单个应用进程内，适用于单实例部署。多实例部署需要 Redis Pub/Sub 等跨节点事件分发；仅配置负载均衡粘性会话无法覆盖两个用户处于不同节点的情况。

## HTTP 接口

前缀 `/api/business/chat`，均要求项目现有 Sa-Token 登录凭据。普通响应沿用 `Response<T>`，会话列表沿用 `PageResponse<T>`。
请求中不允许指定发送者/接收者；发送者由登录身份确定，接收者由会话另一方确定。非参与者查询、发送、已读统一返回 CHAT_CONVERSATION_NOT_FOUND，避免泄漏会话。

| 方法 | 路径 | 用途 |
|---|---|---|
| POST | /conversations | 从商品详情查找或创建会话 |
| GET | /conversations?pageNo=1&pageSize=20 | 我的会话分页，包含对方昵称头像、最后消息、未读数 |
| GET | /conversations/{id} | 获取本人会话详情 |
| GET | /conversations/{id}/messages?size=20 | 最近消息，返回 items / nextCursor / hasMore |
| GET | /conversations/{id}/messages?beforeId=100&size=20 | 向前翻历史，不包含边界 |
| GET | /conversations/{id}/messages?afterId=100&size=20 | 重连后向后补拉，不包含边界 |
| POST | /conversations/{id}/messages | 发送消息，可作为 WebSocket 不可用时的发送入口 |
| PUT | /conversations/{id}/read | 标记接收方已读到指定边界 |
| GET | /unread-count | 当前用户全部会话未读消息数 |
| POST | /ws-ticket | 生成 30 秒有效、仅能消费一次的 WebSocket 握手票据 |

pageSize / size 最大 100，默认 20。beforeId 与 afterId 不能同时传；返回的 items 始终按消息 ID 升序。
nextCursor 用于沿本次查询方向继续查询：历史分页取最早一条消息 ID，补拉分页取最后一条消息 ID。读取历史本身不标记已读。
服务端时间字段使用 LocalDateTime，JSON 格式例如 `2026-12-10T20:00:00.123456`；部署时统一 JVM / 数据库时区。

### 1. 打开会话

`POST /conversations`

```json
{"itemId": 10}
```

后端查询在售商品及卖家，禁止咨询自己或不可用账号，复用双方会话。响应：

```json
{
  "success": true,
  "data": {
    "conversation": {
      "id": 5,
      "peer": {"id": 2, "nickname": "卖家", "avatarUrl": null},
      "unreadCount": 0,
      "lastMessage": null,
      "lastMessageAt": null,
      "createdAt": "2026-12-10T20:00:00"
    },
    "item": {
      "id": 10,
      "title": "二手电脑",
      "coverUrl": null,
      "price": 100.00,
      "status": "ON_SALE",
      "available": true
    }
  }
}
```

打开页面不自动发消息。前端展示 item 作为当前咨询上下文；用户主动发起商品咨询时发送 ITEM 消息，使商品卡片进入持久化聊天记录。

### 2. 发送消息

`POST /conversations/5/messages`，三种载荷：

```json
{"clientMessageId":"uuid-1","messageType":"TEXT","content":"电脑还在吗？"}
```

```json
{"clientMessageId":"uuid-2","messageType":"IMAGE","content":"https://example.com/chat/image.jpg"}
```

```json
{"clientMessageId":"uuid-3","messageType":"ITEM","itemId":10}
```

TEXT 限制 4000 个字符；IMAGE 要求 HTTP/HTTPS URL、最多 2048 个字符，图片先走已有上传接口，本接口不接收二进制。TEXT / IMAGE 不可带 itemId，ITEM 只带 itemId，content 省略或为 null。
ITEM 必须关联会话双方之一发布的在售商品；后端查询商品信息生成返回对象，客户端不能伪造标题或价格。

消息响应 data：

```json
{
  "id": 100,
  "conversationId": 5,
  "senderId": 1,
  "receiverId": 2,
  "clientMessageId": "uuid-1",
  "messageType": "TEXT",
  "content": "电脑还在吗？",
  "itemId": null,
  "readAt": null,
  "createdAt": "2026-12-10T20:01:00",
  "item": null
}
```

ITEM 响应的 item 包含最新 title / coverUrl / price / status / available；未保存快照，商品修改后历史卡片展示最新信息。商品删除、下架或不可公开时返回 id、status=UNAVAILABLE、available=false，其余商品字段为空；SOLD 商品可展示信息但 available=false。

clientMessageId 在发送前生成，仅允许字母、数字、下划线、短横线，长度 1—64。重试必须复用原 ID 和原始载荷：重复请求返回原消息，不重复插入或推送；同一标识换内容返回 RESOURCE_CONFLICT。

### 3. 已读与未读

`PUT /conversations/5/read`

```json
{"upToMessageId":100}
```

只更新该会话中 receiver_id=当前用户、id<=100 且 read_at 为空的消息。边界消息必须属于当前会话，可以是自己或对方发出的消息。
响应 data 包含 conversationId / readerId / upToMessageId / readAt / updatedCount。重复已读操作不改写原已读时间，不重复推送。
返回的 readAt 是本次操作时间；updatedCount=0 时不会改变已有消息时间。
客户端实际展示消息后再上报；连接在线、消息已推送或接口拉取成功都不等于已读。

`GET /unread-count` 返回 `{"success":true,"data":{"unreadCount":3}}`。
会话列表中 unreadCount 为当前用户收到且未读的条数，包含 TEXT / IMAGE / ITEM。

## WebSocket 协议

### 连接与鉴权

先使用登录凭据请求 `POST /api/business/chat/ws-ticket`：

```json
{"success":true,"data":{"ticket":"一次性随机票据","expiresInSeconds":30,"path":"/ws/chat"}}
```

浏览器随后连接 `ws://localhost:8080/ws/chat?ticket=...`。票据只能使用一次，过期或重连时重新申请。长期 Sa-Token 不放入 URL。
握手成功返回 READY；每次客户端帧、推送和定时清理都会重新检查原登录令牌及账号状态。登录失效/封禁时连接被关闭，空闲检查每 30 秒执行一次。
浏览器 Origin 必须在配置白名单内。

### 客户端请求

发送文本：

```json
{
  "type":"SEND",
  "requestId":"r1",
  "conversationId":5,
  "data":{"clientMessageId":"uuid-1","messageType":"TEXT","content":"电脑还在吗？"}
}
```

发送商品卡片：

```json
{
  "type":"SEND",
  "requestId":"r2",
  "conversationId":5,
  "data":{"clientMessageId":"uuid-2","messageType":"ITEM","itemId":10}
}
```

上报已读：

```json
{"type":"READ","requestId":"r3","conversationId":5,"data":{"upToMessageId":100}}
```

每 30 秒发送应用层心跳：

```json
{"type":"PING","requestId":"heartbeat-1"}
```

requestId 可选，最长 64 个字符，用于关联本次响应；不替代 clientMessageId。
单帧最多 32 KiB，仅接受文本 JSON。每个用户 WebSocket 帧限流 240 次/分钟，握手 30 次/分钟。

### 服务端事件

| type | data | 含义 |
|---|---|---|
| READY | null | 连接已认证 |
| PONG | null | 心跳响应，回传 requestId |
| ACK | 消息对象或已读结果 | 请求已完成，回传 requestId |
| MESSAGE | 完整消息对象 | 提交后向双方所有在线设备推送 |
| READ | 已读结果 | 更新成功后向双方所有在线设备推送 |
| ERROR | null | errorCode / message 提供错误，回传 requestId |

ACK 例子：

```json
{"type":"ACK","requestId":"r1","data":{"id":100,"conversationId":5,"senderId":1,"receiverId":2,"clientMessageId":"uuid-1","messageType":"TEXT","content":"电脑还在吗？","itemId":null,"readAt":null,"createdAt":"2026-12-10T20:01:00","item":null},"errorCode":null,"message":null}
```

ERROR 例子：

```json
{"type":"ERROR","requestId":"r1","data":null,"errorCode":"CHAT_CONVERSATION_NOT_FOUND","message":"会话不存在"}
```

MESSAGE 与 ACK 可能先后到达，前端按消息 id 合并，按 clientMessageId 替换发送中的临时消息，不能收到 ACK / MESSAGE 各追加一次。
同一会话内发送串行提交，last_message_id 与消息入库原子更新；推送在提交后执行，网络事件仍可能乱序，前端按消息 id 排序。READ 可先于对应 MESSAGE 到达，前端维护每个会话接收人的已读边界并在合并消息时应用。

### 断线恢复与送达语义

普通聊天消息先入库，收件人在线则尝试推送，离线仅保存在数据库；推送失败不回滚消息。ACK 表示服务端已保存，不表示对方收到或已读。
连接注册表支持同一用户多设备；单连接发送缓存超过 256 KiB 或发送超时将关闭，超过 90 秒无客户端帧也会关闭。
重连流程：申请新票据 -> 建立连接 -> 刷新会话列表/未读数 -> 对本地有缓存的会话使用 afterId 补拉，持续到 hasMore=false。
已读状态可能在离线时变化，重新进入会话时应刷新可见消息页的 readAt；只补拉新消息不会刷新旧消息的已读状态。

## 验证

回归测试位于 `src/test/java/cn/lwccxy/campusloop/business/chat`，覆盖事务回滚、提交后推送、离线持久化、并发复用与重试去重、参与者权限、已读边界、游标补拉、商品实时信息及真实 WebSocket 升级收发。
服务集成测试使用 H2 MySQL 模式，并对 ASCII 排序及表选项做兼容转换；不能替代真实 MySQL 环境的部署验证。
