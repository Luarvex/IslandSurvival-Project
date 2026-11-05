package com.islandsurvival.app.platform

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.islandsurvival.app.R

/**
 * Sound effects. Every file in res/raw/sfx_*.ogg is synthesised by `tools/generate_sfx.py`
 * (no third-party samples). Files are peak-normalised, so [volume] sets how loud each one plays.
 */
enum class Sfx(val res: Int, val volume: Float) {
    TAP(R.raw.sfx_tap, 0.25f),
    FOCUS_START(R.raw.sfx_focus_start, 0.7f),
    FOCUS_COMPLETE(R.raw.sfx_focus_complete, 0.8f),
    ABANDON(R.raw.sfx_abandon, 0.6f),
    COIN(R.raw.sfx_coin, 0.5f),
    PLACE(R.raw.sfx_place, 0.7f),
    EXPAND(R.raw.sfx_expand, 0.7f),
    CHEST(R.raw.sfx_chest, 0.7f),
    LEVEL_UP(R.raw.sfx_level_up, 0.8f),
    PURCHASE(R.raw.sfx_purchase, 0.7f),
    ITEM(R.raw.sfx_item, 0.6f),
    ERROR(R.raw.sfx_error, 0.45f),
    FIRE(R.raw.sfx_fire, 0.7f),
}

/**
 * Plays [Sfx] through a [SoundPool] (game usage, so it follows the media volume and stays silent
 * when the user has muted it). Turned off in Settings → 外觀 via [UiPrefs.sound].
 */
object Sounds {
    private var pool: SoundPool? = null
    private val ids = mutableMapOf<Sfx, Int>()
    private val loaded = mutableSetOf<Int>()
    private var prefs: UiPrefs? = null

    fun init(context: Context) {
        if (pool != null) return
        prefs = UiPrefs(context)
        val p = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .build()
        p.setOnLoadCompleteListener { _, id, status -> if (status == 0) synchronized(loaded) { loaded += id } }
        Sfx.entries.forEach { ids[it] = p.load(context.applicationContext, it.res, 1) }
        pool = p
    }

    fun play(sfx: Sfx) {
        if (prefs?.sound == false) return
        val p = pool ?: return
        val id = ids[sfx] ?: return
        if (synchronized(loaded) { id !in loaded }) return // still loading right after launch
        p.play(id, sfx.volume, sfx.volume, 1, 0, 1f)
    }
}
