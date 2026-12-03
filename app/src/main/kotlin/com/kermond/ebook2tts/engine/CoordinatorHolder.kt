package com.kermond.ebook2tts.engine

import android.content.Context

/**
 * 合成协调器单进程单例宿主。
 */
object CoordinatorHolder {

    @Volatile
    private var coordinator: SynthesisCoordinator? = null

    @Volatile
    private var wired = false

    fun getOrCreate(context: Context): SynthesisCoordinator {
        coordinator?.let { return it }
        synchronized(this) {
            coordinator?.let { return it }
            val created = SynthesisCoordinator(context.applicationContext)
            coordinator = created
            if (!wired) {
                wired = true
                ConfigStore.addListener { reason ->
                    coordinator?.reloadConfig(reason)
                }
            }
            return created
        }
    }
}
