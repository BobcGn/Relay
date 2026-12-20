# Relay — 阶段路线图

> 本文件是 `~/.commandcode/plans/relay-kotlin-fullstack-roadmap.md` 的可勾选版本。
> 每个阶段关门条件：**验收测试绿 + 你能口头解释原理 + `notes/phase-N-*.md` 笔记完成**。
> 每日推进时勾这里，笔记写进 `notes/`。

## 环境事实

- 构建：`./kotlin build | test | run -m <module>`（Kotlin Toolchain / Amper 0.14.1，无 gradlew）
- 现有模块：`app/androidApp`、`app/desktopApp`、`app/iosApp`、`app/shared`（UI 已在 commonMain）、`core`、`server`
- 本机：Xcode 27.2 + iOS 27 模拟器、Pixel_9_Pro AVD、arm64
- 服务端默认绑定 `localhost`（127.0.0.1），端口可用 `RELAY_PORT` 覆盖
  - 局域网其它设备无法直连（实测 LAN IP 返回 000）
  - Android 模拟器里的 `localhost` 指**模拟器自己**，不是宿主机；必须 `adb reverse tcp:8080 tcp:8080`
  - iOS 模拟器与宿主机共享网络栈，`localhost` 直接可用

---

## Phase 0 · 工具链体检 + 三端点亮
- 笔记：`notes/phase-0-toolchain.md`
- [x] `./kotlin build` 全绿
- [x] `./kotlin test` 全绿（jvm / android / ios 三端共 9 个用例）
- [x] server 起 8080，`curl` 通 → `Hello, Ktor!`
- [x] 新增 `app/desktopApp`（jvm/app + compose），弹窗成功
- [x] `shared` 加 `jvm` target 后 build 仍绿
- [x] Android 装上 Pixel_9_Pro AVD，模板页跑通
- [ ] iOS 装上模拟器，模板页跑通（CLI 已验：`org.example.relay.Relay: 10240` 正常渲染；待 IDE 内手动验证）
- 环境备忘：iOS 的 Xcode scheme 统一叫 `app`（工具链按 target 名派生，会清理其它 scheme）；IntelliJ 侧重启后设备下拉才刷新
- 观测：断点在 `Application.module` 与 `testApplication`；`-Dkotlinx.coroutines.debug=on` 后线程名带协程名
- **门禁：三端未全部点亮，不进入 Phase 1**

## Phase 1 · Kotlin 语言底座：领域模型
- 笔记：`notes/phase-1-kotlin-basics.md`
- [x] `AgentEvent` sealed 层级（Token/ToolCall/ToolResult/Done/Error）在 commonMain
- [x] `ToolCallId` value class（`@JvmInline`，commonMain 需显式 `import kotlin.jvm.JvmInline`）
- [x] `ChatMessage` / `ChatRequest` DTO（`Role` 用 `@SerialName` 映射 wire 名）
  - 注：不做单体 `ChatResponse` —— 服务端是 SSE 事件流，响应形状就是 `AgentEvent` 序列
  - 注：通用 `Result` 封装暂缓，工具失败先用 `ToolResult.isError` 表达，Phase 4 再定
- [x] 序列化 roundtrip 测试绿（jvm / android / ios 三端均跑通）
- [x] **练习 1**：`AgentEvent.displayLabel()` 穷尽 `when`（`app/shared/src/agent/AgentEventView.kt`）
  - 测试 `display label covers all five events` 已转绿
  - 顺带验证：删掉 `else` 看编译器报 "must be exhaustive"
- 调试方式：Amper 的 IDE 测试调试器要求模块**只含 JVM/Android 平台**，`shared` 带
  iOS target 所以没有 Debug 按钮。统一走终端 + 远程附加，不新增模块：
  ```sh
  ./kotlin test -m shared -p jvm --include-classes '<FQN>' \
    --jvm-args "-agentlib:jdwp=transport=dt_socket,server=y,suspend=y,address=5005"
  # 然后 IDE: Run → Attach to Process（或 Remote JVM Debug, localhost:5005）
  ```
- 观测：断点在 `when` 分支与 `data class copy`

## Phase 2 · Ktor Server + SSE 通道（假事件）
- 笔记：`notes/phase-2-ktor-sse.md`
- [x] `POST /chat` 以 SSE 返回事件流
- [x] ContentNegotiation、CallLogging、心跳
- [x] FakeLlm 每 100ms 发一个 Token
- [x] `curl -N` 逐条看到 `data:`（实测间隔 ~100ms，`Transfer-Encoding: chunked`）
- [ ] 浏览器 Network 面板可见 event stream
- 观测：route lambda 与 SSE 写入处断点，看挂起函数让出线程
- 实现备注：
  - `sse(path)` 只注册 GET；POST 要写成 `route(path, HttpMethod.Post) { sse { ... } }`
  - `data:` 是 `AgentEventCodec` 的 JSON，`event:` 必须与 JSON 里的 `type` 一致
  - 服务端端口可用 `RELAY_PORT` 覆盖，默认 8080
  - `testApplication` 里不能用 `bodyAsText()` 读 SSE（会提前返回只剩心跳），
    要按行读 `bodyAsChannel()`

## Phase 3 · 协程与 Flow 深潜
- 笔记：`notes/phase-3-coroutines-flow.md`
- [x] FakeLlm 用 `flow {}` 产出增量文本
- [x] Agent 主循环骨架（`ChatService`，`maxSteps` 步数上限）
- [x] `ChatService` 暴露 `Flow<AgentEvent>`
- [x] `runTest`：正常流
- [x] `runTest`：`catch` 收尾（模型抛异常 → 终止 `AgentEvent.Error`）
- [x] `runTest`：`cancel()` 后 `finally` 必执行
- [x] `runTest`：`withTimeout` 生效
- [x] `runTest`：冷流 —— 同一 Flow 收集两次，生产者执行两次
- 观测：协程调试器 Job 树；`flow {}` 与 `collect` 双断点验证冷流每次收集一次执行
- 实现备注：
  - `LlmClient.stream(history): Flow<AgentEvent>`（回调式 → Flow 式）
  - `runTest` 用虚拟时间，`delay(10_000)` 不会真的等 10 秒
  - `TimeoutCancellationException` 是 `CancellationException`，`catch (e: CancellationException) { throw e }` 必须放行

## Phase 4 · Tool 系统 + 多步 Agent Loop
- 笔记：`notes/phase-4-tools-agent-loop.md`
- [ ] `Tool` 统一接口 + 注册表
- [ ] 工具 · 读本地笔记（路径白名单、防目录穿越）
- [ ] 工具 · 计算器（自写解析，不用 eval）
- [ ] 工具 · HTTP fetch（超时 + 响应体上限）
- [ ] 最多 N 步循环
- [ ] 单工具超时
- [ ] 工具异常转 `ToolResult.Error` 回喂模型
- [ ] FakeLlm 离线五种 case：单步 / 多步 / 工具超时 / 工具抛异常 / 超步数
- 观测：循环体断点看 step 计数与 tool_call 累积；异常断点区分被捕获与真崩
- **门禁：五种 case 不绿，不进入 Phase 5**

## Phase 5 · 真实 OpenAI 兼容接入（流式）
- 笔记：`notes/phase-5-openai-streaming.md`
- [ ] `LlmClient` 抽象 + OpenAI 兼容实现
- [ ] key 只走环境变量
- [ ] `/v1/chat/completions` + `stream:true` + `tools`
- [ ] `tool_calls` 增量拼接（按 `index` 累积 `arguments`）
- [ ] `finish_reason` 分支处理
- [ ] 网络失败 / 超时 / 半截 JSON 兜底为 Error 事件
- [ ] 真实 key 跑通一次带工具调用的完整对话
- [ ] 断网/断流返回 Error 事件而非崩溃
- [ ] 换 base_url 只改环境变量
- 观测：原始 chunk 打日志逐块比对；参数累积处断点看半成品 JSON
- 备注：OpenAI 兼容 ≠ 一致，按实际供应商（base_url + 模型名）对字段

## Phase 6 · KMP shared 客户端（接缝层）
- 笔记：`notes/phase-6-kmp-client.md`
- [ ] commonMain `ChatApiClient`，SSE 解析为 `Flow<AgentEvent>`
- [ ] engine expect/actual：JVM=CIO / Android=OkHttp / iOS=Darwin
- [ ] baseUrl expect/actual：Android 模拟器 `10.0.2.2`，iOS 模拟器与 Desktop `127.0.0.1`
- [ ] commonTest 用 MockEngine 覆盖分片 / 断流 / 取消
- [ ] JVM 与 Desktop 均可编译运行
- 观测：断点进 commonMain 看 source set 归属；对比两份 actual
- **门禁：接缝层不通，不进入 Phase 7**

## Phase 7 · 三端 UI（一份 UI，三个壳）
- 笔记：`notes/phase-7-compose-ui.md`
- [ ] commonMain 聊天 UI：输入框、消息列表、逐字流式渲染、工具卡片、取消按钮
- [ ] Desktop launcher 接入
- [ ] Android launcher 接入
- [ ] iOS launcher 接入
- [ ] 点取消后请求真停（服务端日志显示中断）
- [ ] 取消后可继续发新消息
- 观测：Layout Inspector 看重组范围；取消后两侧 Job 树同时消失

## Phase 8 · K/N 与跨端冲刷
- 笔记：`notes/phase-8-kmp-native-debug.md`
- [ ] iOS 模拟器完整跑通一次带工具的对话
- [ ] Darwin engine 差异核对
- [ ] K/N 线程模型对照 JVM 记录
- [ ] Xcode LLDB 里读到 Kotlin 栈帧
- [ ] Android logcat + attach 调试
- 观测：LLDB 看挂起点；logcat 对照协程日志

## Phase 9 · 总验收 + 复盘
- 笔记：`notes/phase-9-retrospective.md`
- [ ] 取消后 1s 内释放测试（commonTest，Job 追踪 + `withTimeout`），三端各跑一次
- [ ] 线程 dump 确认无残留 IO 线程持有请求
- [ ] README 一条命令启动
- [ ] FR1–FR5 + 3 条 NFR 逐条对照表（指向实现与测试）
- [ ] 演示脚本
- [ ] 整月复盘（汇总各篇"还说不清楚的地方"）
