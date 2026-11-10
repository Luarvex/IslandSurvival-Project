package com.islandsurvival.app.platform

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.islandsurvival.app.R

/**
 * Sound effects, all 8-bit (競賽版 0.60.10). Every file in res/raw/sfx_*.ogg is synthesised by
 * `tools/generate_sfx.py` from pulse, triangle and noise channels (no third-party samples).
 * Files are peak-normalised, so [volume] sets how loud each one plays.
 */
enum class Sfx(val res: Int, val volume: Float, val label: String) {
    /** Every button ([com.islandsurvival.app.ui.buttonSounds]). */
    TAP(R.raw.sfx_tap, 0.3f, "按鈕"),
    FOCUS_START(R.raw.sfx_focus_start, 0.7f, "專注開始"),
    FOCUS_COMPLETE(R.raw.sfx_focus_complete, 0.8f, "專注完成"),
    ABANDON(R.raw.sfx_abandon, 0.6f, "放棄"),
    COIN(R.raw.sfx_coin, 0.5f, "金幣"),
    PLACE(R.raw.sfx_place, 0.7f, "放置建築"),
    EXPAND(R.raw.sfx_expand, 0.7f, "開拓土地"),
    CHEST(R.raw.sfx_chest, 0.7f, "寶箱"),
    LEVEL_UP(R.raw.sfx_level_up, 0.8f, "升級"),
    PURCHASE(R.raw.sfx_purchase, 0.7f, "購買"),
    ITEM(R.raw.sfx_item, 0.6f, "使用道具"),
    ERROR(R.raw.sfx_error, 0.45f, "錯誤"),
    FIRE(R.raw.sfx_fire, 0.7f, "大火"),
    GAME_OVER(R.raw.sfx_game_over, 0.8f, "Game Over"),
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
            .setMaxStreams(6)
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

    private var lastTapMs = -TAP_GAP_MS
    private var lastTapStream = 0

    /** Tests: told about every sound that plays (after the sound switch and the pip dedupe). */
    @androidx.annotation.VisibleForTesting
    var heard: ((Sfx) -> Unit)? = null

    fun play(sfx: Sfx) {
        if (prefs?.sound == false) return
        val now = android.os.SystemClock.uptimeMillis()
        val pipJustPlayed = now - lastTapMs in 0 until TAP_GAP_MS
        if (sfx == Sfx.TAP) {
            // The button pip and an explicit TAP for the same press: once is enough.
            if (pipJustPlayed) return
            lastTapMs = now
        }
        heard?.invoke(sfx)
        val p = pool ?: return
        val id = ids[sfx] ?: return
        if (synchronized(loaded) { id !in loaded }) return // still loading right after launch
        if (sfx == Sfx.TAP) {
            lastTapStream = p.play(id, sfx.volume, sfx.volume, 1, 0, 1f)
            return
        }
        // The button's own sound (a coin, a purchase) takes over from its pip.
        if (pipJustPlayed && lastTapStream != 0) p.stop(lastTapStream)
        p.play(id, sfx.volume, sfx.volume, 1, 0, 1f)
    }

    private const val TAP_GAP_MS = 150L
}
