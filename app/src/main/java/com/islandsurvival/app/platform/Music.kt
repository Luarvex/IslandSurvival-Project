package com.islandsurvival.app.platform

import com.islandsurvival.app.domain.Txt
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import com.islandsurvival.app.R

/**
 * The 8-bit background music (競賽版 0.60.10). Every track in res/raw/bgm_*.ogg is an original
 * tune composed and rendered by `tools/generate_music.py`; each loops seamlessly. [volume] is how
 * loud each one plays (the focus music is the quietest).
 */
enum class Bgm(val res: Int, val volume: Float, private val labelText: Txt) {
    /** Sign-in, first launch and the story. */
    TITLE(R.raw.bgm_title, 0.45f, Txt("標題", "Title")),
    /** The island and the other tabs in the daytime (清晨, 白天, 下午). */
    ISLAND(R.raw.bgm_island, 0.4f, Txt("島嶼（白天）", "Island (day)")),
    /** The same at night (夜晚, 深夜): a slow lullaby. */
    NIGHT(R.raw.bgm_night, 0.4f, Txt("夜晚", "Night")),
    /** The focus page and a running focus session: calm and sparse. */
    FOCUS(R.raw.bgm_focus, 0.28f, Txt("專注", "Focus")),
    SHOP(R.raw.bgm_shop, 0.4f, Txt("商店", "Shop")),
    ;

    val label: String get() = labelText.toString()
}

/**
 * Plays one [Bgm] at a time while the app is on screen, fading between tracks. Stays quiet when
 * the player turned it off ([UiPrefs.music]), while another app is already playing music (a
 * player's own study playlist wins), and when another app takes the audio focus (a call, a
 * video); it comes back when the focus returns. Main thread only.
 */
object Music {
    private var app: Context? = null
    private var prefs: UiPrefs? = null
    private val main = Handler(Looper.getMainLooper())

    /** What the screen asks for (null = silence, e.g. the Game Over screen). */
    private var wanted: Bgm? = null
    /** 測試工具 → 試聽: plays this instead, even with 背景音樂 off or other music playing. */
    private var preview: Bgm? = null
    private var visible = false
    private var player: MediaPlayer? = null
    private var playing: Bgm? = null
    private var focus: AudioFocusRequest? = null
    /** Another app holds the focus for a moment (a notification, a short call): paused. */
    private var pausedForOther = false
    private var ducked = false

    /** Robolectric has no real media playback; the music is simply skipped there. */
    private val disabled: Boolean get() = android.os.Build.FINGERPRINT == "robolectric"

    fun init(context: Context) {
        if (app != null) return
        app = context.applicationContext
        prefs = UiPrefs(context)
    }

    /** The current screen's music. */
    fun want(track: Bgm?) {
        wanted = track
        update()
    }

    fun onStart() {
        visible = true
        update()
    }

    fun onStop() {
        visible = false
        update()
    }

    /** The 背景音樂 switch changed. */
    fun refresh() = update()

    /** 測試工具: listen to [track] (null = back to the screen's own music). */
    fun preview(track: Bgm?) {
        preview = track
        update()
    }

    private fun update() {
        val ctx = app ?: return
        val forced = preview != null
        val target = (preview ?: wanted).takeIf { visible && (forced || prefs?.music != false) && !disabled }
        if (target == null) {
            stop()
            return
        }
        if (pausedForOther) return
        if (player != null && playing == target) {
            runCatching { if (!player!!.isPlaying) player!!.start() }
            fadeTo(level(target))
            return
        }
        // Nothing of ours is playing yet: leave someone else's music alone.
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (player == null && am.isMusicActive && !forced) return
        if (!requestFocus(am)) return
        val old = player
        player = null
        playing = null
        if (old != null) fadeOutAndRelease(old)
        val p = runCatching {
            MediaPlayer.create(ctx, target.res, attributes, am.generateAudioSessionId())
        }.getOrNull() ?: return
        p.isLooping = true
        p.setVolume(0f, 0f)
        runCatching { p.start() }
        player = p
        playing = target
        fadeTo(level(target))
    }

    private fun level(t: Bgm) = if (ducked) t.volume * 0.3f else t.volume

    private fun stop() {
        main.removeCallbacksAndMessages(FADE)
        player?.let { fadeOutAndRelease(it) }
        player = null
        playing = null
        pausedForOther = false
        ducked = false
        abandonFocus()
    }

    // ---- Fades --------------------------------------------------------------------------

    private val FADE = Any()
    private var volume = 0f

    private fun fadeTo(target: Float, ms: Long = 600) {
        val p = player ?: return
        main.removeCallbacksAndMessages(FADE)
        val from = volume
        val steps = 12
        for (i in 1..steps) {
            main.postAtTime({
                if (player === p) {
                    volume = from + (target - from) * i / steps
                    runCatching { p.setVolume(volume, volume) }
                }
            }, FADE, android.os.SystemClock.uptimeMillis() + ms * i / steps)
        }
    }

    private fun fadeOutAndRelease(p: MediaPlayer, ms: Long = 400) {
        val start = volume
        volume = 0f
        val steps = 8
        for (i in 1..steps) {
            main.postDelayed({ runCatching { val v = start * (1 - i / steps.toFloat()); p.setVolume(v, v) } }, ms * i / steps)
        }
        main.postDelayed({ runCatching { p.stop() }; runCatching { p.release() } }, ms + 20)
    }

    // ---- Audio focus ----------------------------------------------------------------------

    private val attributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private val listener = AudioManager.OnAudioFocusChangeListener { change ->
        main.post {
            when (change) {
                AudioManager.AUDIOFOCUS_GAIN -> {
                    ducked = false
                    if (pausedForOther) {
                        pausedForOther = false
                        runCatching { player?.start() }
                    }
                    playing?.let { fadeTo(level(it)) }
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    ducked = true
                    playing?.let { fadeTo(level(it), 200) }
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    pausedForOther = true
                    runCatching { player?.pause() }
                }
                AudioManager.AUDIOFOCUS_LOSS -> {
                    // Another app's music or video took over: stop until the app is opened again.
                    val keep = wanted
                    stop()
                    wanted = keep
                }
            }
        }
    }

    private fun requestFocus(am: AudioManager): Boolean {
        if (focus != null) return true
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener(listener, main)
            .build()
        val ok = runCatching { am.requestAudioFocus(req) }.getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        if (ok) focus = req
        return ok
    }

    private fun abandonFocus() {
        val req = focus ?: return
        focus = null
        val am = app?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching { am.abandonAudioFocusRequest(req) }
    }
}
