# Phase 3 · 协程与 Flow 深潜

> 一句话：把 `LlmClient` 从回调式重写成 `Flow<AgentEvent>`，并用 `runTest` 把取消、异常、超时三条路径钉死。

## 原理（我的话）

（待写 — 提示：Flow 是冷流意味着什么？`collect` 和 `flow { }` 的关系？
为什么 `catch (e: CancellationException) { throw e }` 不能省？`runTest` 的虚拟时间怎么工作？）

## 断点观测记录（看到了什么）

建议的观测点：
- `FakeLlm.kt` 的 `flow { }` 块：只在 `collect` 被调用后才执行，双断点验证"每次收集一次执行"
- `ChatService.kt` 的 `try / catch / finally`：`take(2)` 提前结束后，`finally` 是否仍执行
- `ChatServiceTest` 的 `withTimeout`：超时抛的是 `TimeoutCancellationException`

- 断点位置：
- 进入时的线程 / 协程名：
- 关键变量及其值：
- 单步后发生了什么：

## 踩坑与解决

| 现象 | 我以为是 | 实际是 | 怎么解决的 |
| --- | --- | --- | --- |
| `Unresolved reference 'take'` | 以为是成员函数 | `take` 是 `kotlinx.coroutines.flow` 的扩展函数，需显式 import | 加 `import kotlinx.coroutines.flow.take` |
|  |  |  |  |

## 还说不清楚的地方

（待写 — 不许空着）
