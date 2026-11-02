package com.mushka.aether

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool

/** Tiny chiptune sound effects (bundled WAVs), with a mute switch remembered in the app's preferences. */
object Sfx {
    private var pool: SoundPool? = null
    private val ids = HashMap<Int, Int>()

    var muted: Boolean
        get() = App.prefs.getBoolean("muted", false)
        set(v) = App.prefs.edit().putBoolean("muted", v).apply()

    fun init(ctx: Context) {
        if (pool != null) return
        val p = SoundPool.Builder().setMaxStreams(3)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .build()
        listOf(R.raw.sfx_done, R.raw.sfx_rest_end, R.raw.sfx_clear, R.raw.sfx_skip, R.raw.sfx_pop).forEach { ids[it] = p.load(ctx, it, 1) }
        pool = p
    }

    private fun play(res: Int) {
        if (!muted) ids[res]?.let { pool?.play(it, 0.7f, 0.7f, 1, 0, 1f) }
    }

    fun done() = play(R.raw.sfx_done)
    fun restEnd() = play(R.raw.sfx_rest_end)
    fun clear() = play(R.raw.sfx_clear)
    fun skip() = play(R.raw.sfx_skip)
    fun pop() = play(R.raw.sfx_pop)
}
