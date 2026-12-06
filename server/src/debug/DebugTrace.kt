package org.example.relay.server.debug

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext

/**
 * 学习用诊断输出。与 IDEA Debug 面板里的字段一一对应，方便对照：
 *
 *  - `thread`    ↔ Threads 树里的线程名（含 `@coroutine#N`，由 kotlinx-coroutines 调试代理附加）
 *  - `coroutine` ↔ Frames 上方下拉里 `@` 后面那段协程名
 *  - `job`       ↔ Debug 窗口 Coroutines 标签里的协程对象
 *  - `seq`       ↔ 命中顺序，与断点命中次数对齐
 *
 * 用 `RELAY_TRACE=1` 打开；默认关闭，避免污染测试输出。
 * `RELAY_TRACE=0` 或未设置都表示关闭。
 */
object DebugTrace {

    private val enabled: Boolean =
        System.getenv("RELAY_TRACE")?.let { it != "0" && it.isNotEmpty() } ?: false

    private val seq = AtomicInteger(0)

    /** 每个断点旁边调一次，输出行会与断点命中一一对应。 */
    suspend fun trace(where: String, detail: String = "") {
        if (!enabled) return

        val n = seq.incrementAndGet()
        val context = currentCoroutineContext()
        val thread = Thread.currentThread()
        val coroutineName = context[CoroutineName]?.name ?: "<unnamed>"
        val job = context[Job]

        // Job 的 toString 形如 StandaloneCoroutine{Active}@1a2b3c，
        // 和 IDEA Coroutines 标签里显示的是一致的。
        val jobText = job?.toString() ?: "<no job>"

        println(
            "[TRACE #%02d] %-28s thread=\"%s\" coroutine=\"%s\" job=%s%s".format(
                n,
                where,
                thread.name,
                coroutineName,
                jobText,
                if (detail.isEmpty()) "" else " | $detail",
            )
        )
    }
}
