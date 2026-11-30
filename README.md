# sihaoran-ai-server

`sihaoran.cn/ai` 对话后端：Spring Boot 3 + MySQL + JWT + OpenAI 兼容大模型（默认智谱 GLM-4.7-Flash）。

## 能力（MVP）

- 注册 / 登录 / Refresh Token / 当前用户
- 会话列表、新建、重命名、删除
- 流式聊天（SSE）并落库消息
- 服务端保管 API Key；聊天接口简易限流

## 目录

```
src/main/java/cn/sihaoran/ai/
  controller/     # HTTP API
  service/        # 业务
  llm/            # OpenAI 兼容客户端（流式）
  security/       # JWT
  entity/         # JPA
  repository/
  config/
src/main/resources/
  application*.yml
  db/schema.sql
deploy/nginx-ai.conf.example
```

## 快速开始

### 1. 建库

```bash
mysql -uroot -p < src/main/resources/db/schema.sql
```

### 2. 配置

复制 `.env.example`，至少设置：

| 变量 | 说明 |
|------|------|
| `LLM_API_KEY` | 智谱 API Key |
| `JWT_SECRET` | ≥32 字节随机串 |
| `DB_USERNAME` / `DB_PASSWORD` | MySQL 账号 |

可选：

| 变量 | 默认 | 说明 |
|------|------|------|
| `LLM_BASE_URL` | `https://open.bigmodel.cn/api/paas/v4` | OpenAI 兼容地址 |
| `LLM_MODEL` | `glm-4.7-flash` | 模型名 |

换通义 / DeepSeek：只改 `LLM_BASE_URL` + `LLM_API_KEY` + `LLM_MODEL`。

### 3. 启动

```bash
# Windows PowerShell 示例
$env:LLM_API_KEY="你的key"
$env:JWT_SECRET="please-change-to-a-random-string-at-least-32-bytes"
mvn spring-boot:run
```

健康检查：`GET http://localhost:8080/ai/api/health`

## API 一览

统一前缀：`/ai/api`  
统一响应（非 SSE）：`{ "code": 0, "message": "ok", "data": ... }`

| 方法 | 路径 | 鉴权 | 说明 |
|------|------|------|------|
| POST | `/auth/register` | 否 | 注册 |
| POST | `/auth/login` | 否 | 登录 |
| POST | `/auth/refresh` | 否 | 刷新 Token |
| GET | `/auth/me` | 是 | 当前用户 |
| GET | `/conversations` | 是 | 会话列表 |
| POST | `/conversations` | 是 | 新建会话 |
| PUT | `/conversations/{id}` | 是 | 重命名 |
| DELETE | `/conversations/{id}` | 是 | 删除 |
| GET | `/conversations/{id}/messages` | 是 | 消息列表 |
| POST | `/chat/completions` | 是 | 流式聊天（SSE） |

请求头：`Authorization: Bearer <accessToken>`

### 流式聊天

```http
POST /ai/api/chat/completions
Content-Type: application/json
Authorization: Bearer ...

{ "conversationId": 1, "content": "你好" }
```

SSE 事件：

- `meta` → `{ conversationId, userMessageId }`
- `delta` → `{ content }`（增量文本）
- `done` → `{ assistantMessageId, content }`
- `error` → `{ message }`

前端建议用 `fetch` + `ReadableStream`（可带 Authorization），不要用原生 `EventSource`。

## Nginx

见 `deploy/nginx-ai.conf.example`：`/ai/` 静态前端，`/ai/api/` 反代后端，并关闭 buffering 以支持 SSE。

## 表结构

- `users`：账号、密码哈希、状态
- `conversations`：会话标题、归属用户
- `messages`：role / content / 归属会话

## 说明

- API Key **只放服务端**，切勿写入 Vue 环境变量给浏览器。
- 免费模型常有限流；后端已做每用户每分钟 20 次聊天保护，失败时返回明确提示。
- 生产请用 `SPRING_PROFILES_ACTIVE=prod`，并通过环境变量注入 `DB_URL` / `JWT_SECRET` / `LLM_API_KEY`。
