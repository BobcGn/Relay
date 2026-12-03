# Phase 1 · Kotlin 语言底座：领域模型

> 一句话：用 sealed / value class / data class / kotlinx.serialization 把 Agent 的事件流和请求体模型化。

## 原理（我的话）

（待写 — 提示：为什么 `AgentEvent` 用 sealed interface 而不是普通 interface？为什么 `ToolCallId` 用 value class？`classDiscriminator` 在解码时起什么作用？）

## 断点观测记录（看到了什么）

建议的观测点：
- `AgentEventCodec.decode()` 里 `json.decodeFromString(...)`：单步进去看它如何读 `type` 再分派到子类型。
- 测试 `every event survives a json roundtrip` 的 `assertEquals`：`sample` 列表里每个元素的实际运行时类型。
- `AgentEvent.Codec.encode(Token("hi"))` 的返回值：确认 `"type":"token"` 出现在 JSON 里。
- `displayLabel()` 的 `when` 分支：条件为真时 `this` 的实际类型。

- 断点位置：
- 进入时的线程 / 协程名：
- 关键变量及其值：
- 单步后发生了什么：

## 踩坑与解决

| 现象 | 我以为是 | 实际是 | 怎么解决的 |
| --- | --- | --- | --- |
| `unresolved reference 'JvmInline'` | 以为 value class 不需要 import | `@JvmInline` 在 `kotlin.jvm` 包，commonMain 也要显式 import | 加 `import kotlin.jvm.JvmInline` |
|  |  |  |  |

## 还说不清楚的地方

（待写 — 不许空着）
