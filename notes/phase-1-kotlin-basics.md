# Phase 1 · Kotlin 语言底座：领域模型

> 一句话：用 sealed / value class / data class / kotlinx.serialization 把 Agent 的事件流和请求体模型化。

## 原理（我的话）
- 使用密封类/接口保证继承者类型和行为稳定，如果是普通interface，会导致越界行为
- 通过value class能够对ToolCallId进行校验
- 将数据结构化
（待写 — 提示：为什么 `AgentEvent` 用 sealed interface 而不是普通 interface？为什么 `ToolCallId` 用 value class？`classDiscriminator` 在解码时起什么作用？）

## 断点观测记录（看到了什么）

建议的观测点：
- `AgentEventCodec.decode()` 里 `json.decodeFromString(...)`：单步进去看它如何读 `type` 再分派到子类型。
- 测试 `every event survives a json roundtrip` 的 `assertEquals`：`sample` 列表里每个元素的实际运行时类型。
- `AgentEvent.Codec.encode(Token("hi"))` 的返回值：确认 `"type":"token"` 出现在 JSON 里。
- `displayLabel()` 的 `when` 分支：条件为真时 `this` 的实际类型。

- 断点位置：Application.kt: 19
- 进入时的线程 / 协程名：eventLoopGroupProxy-4-2
- 关键变量及其值：
  - call.request.uri = "/"
  - call.request.httpMethod = GET
  - call.request.headers["User-Agent"] = IntelliJ HTTP Client/Intellij IDEA 2025.3.0.1
  - call.request.headers["Host"] = "localhost:8080"
  - call.response.status() = null
- 单步后发生了什么：
  - 步入到ApplicationResponseFunctions.kt，看到message如何被传递
  - 继续程序断点到达GreetingUtil.kt: 4


## 踩坑与解决

| 现象 | 我以为是 | 实际是 | 怎么解决的 |
| --- | --- | --- | --- |
| `unresolved reference 'JvmInline'` | 以为 value class 不需要 import | `@JvmInline` 在 `kotlin.jvm` 包，commonMain 也要显式 import | 加 `import kotlin.jvm.JvmInline` |
|  |  |  |  |

## 还说不清楚的地方
在ApplicationResponseFunctions.kt中，message如何被传递
（待写 — 不许空着）
