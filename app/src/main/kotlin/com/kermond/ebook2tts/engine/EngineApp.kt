package com.kermond.ebook2tts.engine

import android.app.Application
import android.content.Context
import java.io.File

/**
 * 单进程 Application 入口。
 */
class EngineApp : Application() {

    override fun onCreate() {
        super.onCreate()
        RuntimeLog.init(this)
        ConfigStore.init(this)
        RuntimeLog.i(TAG, "app started (single-process)")
        LegacyModelCleanup.cleanupIfNeeded(this)
    }

    companion object {
        private const val TAG = "EngineApp"
    }
}

/**
 * 一次性清理旧版（v1.0/v1.1）残留在内部存储中的纯本地离线模型目录，释放设备空间。
 */
object LegacyModelCleanup {
    private const val TAG = "LegacyCleanup"

    fun cleanupIfNeeded(context: Context) {
        if (ConfigStore.legacyCleanupDone()) return
        Thread({
            runCatching {
                val modelsDir = File(context.filesDir, "models")
                val stagingDir = File(context.filesDir, "models-staging")
                var deleted = false
                if (modelsDir.exists()) {
                    deleted = modelsDir.deleteRecursively() || deleted
                }
                if (stagingDir.exists()) {
                    deleted = stagingDir.deleteRecursively() || deleted
                }
                ConfigStore.setLegacyCleanupDone(true)
                if (deleted) RuntimeLog.i(TAG, "cleaned legacy offline model directories")
            }.onFailure {
                RuntimeLog.w(TAG, "cleanup skipped: ${it.javaClass.simpleName}")
            }
        }, "legacy-cleanup").apply { isDaemon = true }.start()
    }
}
