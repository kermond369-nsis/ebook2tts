package com.kermond.ebook2tts.engine

import android.content.Context
import android.util.Log
import com.kermond.ebook2tts.core.RuntimeLogBuffer
import java.io.File
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.Executors

/**
 * 统一应用内运行日志（彻底修复早期双进程隔离导致诊断页看不到引擎日志的缺陷）：
 * - 内存环形缓冲（最多 300 条，自动脱敏 Bearer / sk- / tp- 密钥）；
 * - 同步落盘至 `filesDir/runtime.log`（超过 64 KB 自动裁剪至最近 200 条），冷启动可回溯历史故障；
 * - 镜像输出到 Android Logcat，并实时通知已打开的诊断页刷新。
 */
object RuntimeLog {
    private const val MAX_LINES = 300
    private const val TRIM_KEEP_LINES = 200
    private const val MAX_FILE_BYTES = 64 * 1024L

    private val buffer = RuntimeLogBuffer(MAX_LINES)
    private val listeners = CopyOnWriteArraySet<() -> Unit>()
    private val diskWriter = Executors.newSingleThreadExecutor { r ->
        Thread(r, "runtime-log-io").apply { isDaemon = true }
    }

    @Volatile
    private var logFile: File? = null

    fun init(context: Context) {
        val f = File(context.applicationContext.filesDir, "runtime.log")
        logFile = f
        if (f.exists()) {
            runCatching {
                val lines = f.readLines(Charsets.UTF_8)
                buffer.loadPersistedLines(lines.takeLast(MAX_LINES))
            }
        }
    }

    fun i(tag: String, msg: String) {
        append("I", tag, msg) { t, m -> Log.i(t, m) }
    }

    fun w(tag: String, msg: String) {
        append("W", tag, msg) { t, m -> Log.w(t, m) }
    }

    fun e(tag: String, msg: String, throwable: Throwable? = null) {
        val full = if (throwable == null) {
            msg
        } else {
            val detail = throwable.message?.takeIf { it.isNotBlank() }?.let { ": $it" }.orEmpty()
            "$msg (${throwable.javaClass.simpleName}$detail)"
        }
        append("E", tag, full) { t, m -> Log.e(t, m) }
    }

    fun recent(): List<String> = buffer.snapshot()

    fun clear() {
        buffer.clear()
        val f = logFile
        if (f != null) {
            diskWriter.execute {
                runCatching { if (f.exists()) f.writeText("", Charsets.UTF_8) }
            }
        }
        notifyListeners()
    }

    fun addListener(listener: () -> Unit) {
        listeners.add(listener)
    }

    fun removeListener(listener: () -> Unit) {
        listeners.remove(listener)
    }

    private inline fun append(
        level: String,
        tag: String,
        msg: String,
        logcat: (String, String) -> Int,
    ) {
        val line = buffer.append(level, tag, msg)
        runCatching { logcat(tag, RuntimeLogBuffer.sanitizeMessage(msg)) }
        val f = logFile
        if (f != null) {
            diskWriter.execute { persistLine(f, line) }
        }
        notifyListeners()
    }

    private fun persistLine(file: File, line: String) {
        runCatching {
            file.parentFile?.mkdirs()
            file.appendText(line + "\n", Charsets.UTF_8)
            if (file.length() > MAX_FILE_BYTES) {
                val kept = file.readLines(Charsets.UTF_8).takeLast(TRIM_KEEP_LINES)
                file.writeText(kept.joinToString("\n", postfix = "\n"), Charsets.UTF_8)
            }
        }
    }

    private fun notifyListeners() {
        for (l in listeners) {
            runCatching { l() }
        }
    }
}
