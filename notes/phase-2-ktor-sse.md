# Phase 2 · Ktor Server + SSE 通道（假事件）

> 一句话：让 `/chat` 真的逐条往外推事件，先不接真模型。

## 原理（我的话）

（待写 — 提示：SSE 和 WebSocket 的区别？为什么 `Transfer-Encoding: chunked` 是必须的？
`event:` 和 `data:` 两个字段各自给谁看？挂起函数在 `send()` 时让出了什么？）

## 断点观测记录（看到了什么）

建议的观测点：
- `ChatRoutes.kt` 里 `llm.stream(history) { event -> send(...) }` 的 lambda：
  每个事件命中一次，观察 `event` 的实际类型。
- `send()` 内部：挂起函数在这里让出线程，观察线程名是否变化。
- `FakeLlm.kt` 的 `delay(chunkDelayMillis)`：验证 coroutine 不是阻塞的。

- 断点位置：
- 进入时的线程 / 协程名：
- 关键变量及其值：
- 单步后发生了什么：

## 踩坑与解决

| 现象 | 我以为是 | 实际是 | 怎么解决的 |
| --- | --- | --- | --- |
| `POST /chat` 返回 404 | 路由写错 | 8080 被 IDE 里旧代码的调试会话占着，新进程 `Address already in use` 直接退出 | 改用 `RELAY_PORT=18080` 起新实例验证 |
| `testApplication` 里只读到 `: ping` | 服务端没推 token | `bodyAsText()` 在流式响应上会提前返回 | 改成按行读 `bodyAsChannel()` |
|  |  |  |  |

## 还说不清楚的地方

（待写 — 不许空着）
