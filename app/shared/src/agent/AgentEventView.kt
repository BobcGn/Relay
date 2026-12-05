package org.example.relay.agent

/**
 * 练习 1 · sealed 穷尽性
 *
 * 把下面这个 `when` 从 `else` 分支改写为逐个列出 5 个具体分支，每个返回
 * "token" / "tool_call" / "tool_result" / "done" / "error"。
 *
 * 步骤：
 *  1. 删掉 `else ->` 这一行，让它变成 `when (this) { }` —— 观察编译器报错
 *     "'when' expression must be exhaustive"。
 *  2. 补上 `is AgentEvent.Token -> "token"` 等 5 个分支，报错消失。
 *  3. 之后任何时候给 AgentEvent 加第 6 个子类型，这个函数都会立刻编译失败。
 */
fun AgentEvent.displayLabel(): String = when (this) {
    is AgentEvent.Done -> "done"
    is AgentEvent.Error -> "error"
    is AgentEvent.Token -> "token"
    is AgentEvent.ToolCall -> "tool_call"
    is AgentEvent.ToolResult -> "tool_result"
}
