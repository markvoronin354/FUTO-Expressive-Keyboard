package org.futo.inputmethod.latin

/*
 * Extra haptic feels (click, tick, heavy click) and synthesized key sound styles on top of FUTO's own
 * vibration and sound settings. Both default to "like before", so nothing changes until a style is picked.
 *
 * Ported from Expressive Keyboard (MIT), EK:HapticsEngine.kt and EK:KeySounds.kt. The sounds are generated
 * in the app (no sound files, no licences) and cached as small WAV files.
 */

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.annotation.StringRes
import org.futo.inputmethod.latin.uix.PreferenceUtils
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Random
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** What a key press feels like. [DEFAULT] keeps FUTO's behavior (system tap or the duration setting). */
enum class HapticFeel(@StringRes val title: Int) {
    DEFAULT(R.string.haptic_feel_default),
    CLICK(R.string.haptic_feel_click),
    TICK(R.string.haptic_feel_tick),
    HEAVY(R.string.haptic_feel_heavy),
}

enum class KeySoundStyle(@StringRes val title: Int) {
    SYSTEM(R.string.key_sound_system),
    SOFT(R.string.key_sound_soft),
    BUBBLE(R.string.key_sound_bubble),
    WOOD(R.string.key_sound_wood),
    MECHANICAL(R.string.key_sound_mechanical),
    GLASS(R.string.key_sound_glass),
}

object FeedbackStyles {
    // Stored in the default SharedPreferences (with FUTO's other feedback settings); the values are ordinals
    const val PREF_HAPTIC_FEEL = "pref_haptic_feel"
    const val PREF_HAPTIC_STRONG_SPECIAL = "pref_haptic_strong_special"
    const val PREF_SOUND_STYLE = "pref_key_sound_style"

    @Volatile var feel = HapticFeel.DEFAULT
        private set
    @Volatile var strongSpecial = false
        private set
    @Volatile var soundStyle = KeySoundStyle.SYSTEM
        private set

    fun load(context: Context) {
        val prefs = PreferenceUtils.getDefaultSharedPreferences(context)
        feel = HapticFeel.entries.getOrElse(prefs.getInt(PREF_HAPTIC_FEEL, 0)) { HapticFeel.DEFAULT }
        strongSpecial = prefs.getBoolean(PREF_HAPTIC_STRONG_SPECIAL, false)
        soundStyle = KeySoundStyle.entries.getOrElse(prefs.getInt(PREF_SOUND_STYLE, 0)) { KeySoundStyle.SYSTEM }
    }

    /** Vibration is a system call: it goes to its own thread so key handling isn't delayed. */
    private val worker: Handler by lazy {
        Handler(HandlerThread("feedback-haptics").also { it.start() }.looper)
    }

    /**
     * Vibrates in the chosen feel. Returns false when the feel is [HapticFeel.DEFAULT] (the caller then does
     * what FUTO always did).
     */
    @JvmStatic
    fun vibrate(vibrator: Vibrator?, special: Boolean, repeat: Boolean): Boolean {
        val v = vibrator ?: return false
        if (feel == HapticFeel.DEFAULT || !v.hasVibrator()) return false

        val boost = strongSpecial && special
        // Repeating keys (holding backspace) get the lightest tick so they don't buzz continuously
        val mode = if (repeat) HapticFeel.TICK else feel
        val q = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

        val effect: VibrationEffect? = when {
            Build.VERSION.SDK_INT < Build.VERSION_CODES.O -> null
            q -> when (mode) {
                HapticFeel.CLICK -> VibrationEffect.createPredefined(
                    if (boost) VibrationEffect.EFFECT_HEAVY_CLICK else VibrationEffect.EFFECT_CLICK
                )
                HapticFeel.TICK -> VibrationEffect.createPredefined(
                    if (boost) VibrationEffect.EFFECT_CLICK else VibrationEffect.EFFECT_TICK
                )
                else -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
            }
            else -> when (mode) {
                HapticFeel.CLICK -> VibrationEffect.createOneShot(if (boost) 22L else 12L, if (boost) 200 else 140)
                HapticFeel.TICK -> VibrationEffect.createOneShot(if (boost) 14L else 8L, if (boost) 130 else 80)
                else -> VibrationEffect.createOneShot(28L, 255)
            }
        }

        worker.post {
            runCatching {
                if (effect != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) v.vibrate(effect)
                else @Suppress("DEPRECATION") v.vibrate(if (mode == HapticFeel.HEAVY) 28L else if (mode == HapticFeel.CLICK) 12L else 8L)
            }
        }
        return true
    }

    // ------------------------------------------------------------------------------------------ sounds

    private var pool: SoundPool? = null
    /** Sounds in the pool: [0] letters, [1] space/enter/backspace. */
    private var poolSounds = IntArray(0)
    private var poolStyle: KeySoundStyle? = null
    private val loaded = ConcurrentHashMap.newKeySet<Int>()
    private val jitter = Random()
    /** A sound asked for before it finished loading: (id, volume, when). */
    @Volatile private var pending: Triple<Int, Float, Long>? = null

    /** Is a synthesized style chosen? */
    @JvmStatic fun hasCustomSound() = soundStyle != KeySoundStyle.SYSTEM

    private fun ensurePool(context: Context, style: KeySoundStyle): Boolean {
        if (style == poolStyle) return pool != null
        poolStyle = style
        loaded.clear()
        runCatching { pool?.release() }
        pool = null
        poolSounds = IntArray(0)
        val files = KeySounds.files(context, style) ?: return false
        pool = runCatching {
            SoundPool.Builder()
                .setMaxStreams(6)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .build().also { sp ->
                    sp.setOnLoadCompleteListener { p, id, status ->
                        if (status != 0) return@setOnLoadCompleteListener
                        loaded += id
                        // Pressed while the sound was loading (choosing a style, the first letter): play it
                        val wanted = pending
                        if (wanted != null && wanted.first == id && SystemClock.uptimeMillis() - wanted.third < 600L) {
                            pending = null
                            runCatching { p.play(id, wanted.second, wanted.second, 1, 0, 1f) }
                        }
                    }
                    poolSounds = IntArray(files.size) { sp.load(files[it].absolutePath, 1) }
                }
        }.getOrNull()
        return pool != null
    }

    /** Plays the chosen style. False: the system sound should play instead. [volume] below 0 means default. */
    @JvmStatic
    fun playSound(context: Context, special: Boolean, volume: Float): Boolean {
        val style = soundStyle
        if (style == KeySoundStyle.SYSTEM) return false
        return playStyle(context, style, special, volume)
    }

    /** Plays [style] once, e.g. when it is chosen in settings. */
    @JvmStatic
    fun preview(context: Context, style: KeySoundStyle) {
        if (style != KeySoundStyle.SYSTEM) playStyle(context.applicationContext, style, false, -1f)
    }

    private fun playStyle(context: Context, style: KeySoundStyle, special: Boolean, volume: Float): Boolean {
        if (!ensurePool(context, style)) return false
        val vol = if (volume < 0f) 0.6f else volume.coerceIn(0f, 1f)
        val id = poolSounds.getOrElse(if (special) 1 else 0) { 0 }
        if (id != 0 && id in loaded) {
            // A slightly different pitch for neighbouring presses, so it doesn't sound like a machine gun
            val rate = 0.97f + jitter.nextFloat() * 0.06f
            runCatching { pool?.play(id, vol, vol, 1, 0, rate) }
        } else if (id != 0) {
            pending = Triple(id, vol, SystemClock.uptimeMillis())
        }
        return true
    }
}

/**
 * Key sounds synthesized in the app: there are no files in the APK and no licences. Each style has two
 * variants: letters, and a lower, "heavier" one for space, Enter and backspace. The finished WAVs go to the
 * cache and are loaded into a SoundPool.
 */
object KeySounds {
    private const val RATE = 44_100
    /** Bump when the formulas change: old files in the cache are rewritten. */
    private const val VERSION = 1

    /** [0] letters, [1] space/enter/backspace. Created on first use. */
    fun files(context: Context, style: KeySoundStyle): List<File>? {
        if (style == KeySoundStyle.SYSTEM) return null
        val dir = File(context.cacheDir, "key_sounds").apply { mkdirs() }
        return listOf(false, true).map { special ->
            val f = File(dir, "${style.name.lowercase()}_${if (special) "s" else "n"}_v$VERSION.wav")
            if (!f.exists() || f.length() < 64) runCatching { f.writeBytes(wav(synth(style, special))) }
            f
        }
    }

    internal fun synth(style: KeySoundStyle, special: Boolean): FloatArray {
        val pitch = if (special) 0.8f else 1f
        val lenMs = when (style) {
            KeySoundStyle.SOFT -> 45
            KeySoundStyle.BUBBLE -> 70
            KeySoundStyle.WOOD -> 90
            KeySoundStyle.MECHANICAL -> 70
            KeySoundStyle.GLASS -> 160
            else -> 40
        } * (if (special) 1.2f else 1f)
        val n = (RATE * lenMs / 1000f).toInt()
        val out = FloatArray(n)
        val rnd = Random(7L + style.ordinal)
        var lp = 0f
        var lp2 = 0f
        var phase = 0.0
        for (i in 0 until n) {
            val t = i / RATE.toFloat()
            val v: Float = when (style) {
                // A dull soft "thud": a low tone with falling pitch and a little noise at the start
                KeySoundStyle.SOFT -> {
                    val f = (170f + 230f * exp(-t / 0.006f)) * pitch
                    phase += 2 * PI * f / RATE
                    val noise = rnd.nextFloat() * 2f - 1f
                    lp += 0.18f * (noise - lp)
                    (0.75f * sin(phase).toFloat() * exp(-t / 0.011f) + 0.5f * lp * exp(-t / 0.003f))
                }
                // A "blup": the tone shoots up, like a popping bubble
                KeySoundStyle.BUBBLE -> {
                    val f = (380f + 900f * (1f - exp(-t / 0.018f))) * pitch
                    phase += 2 * PI * f / RATE
                    val env = min(1f, t / 0.003f) * exp(-t / 0.02f)
                    sin(phase).toFloat() * env
                }
                // A wooden block: a main tone and an inharmonic overtone that dies faster
                KeySoundStyle.WOOD -> {
                    val f = 620f * pitch
                    val a = sin(2 * PI * f * t).toFloat() * exp(-t / 0.022f)
                    val b = 0.45f * sin(2 * PI * f * 2.76 * t).toFloat() * exp(-t / 0.007f)
                    val c = 0.2f * sin(2 * PI * f * 5.4 * t).toFloat() * exp(-t / 0.003f)
                    (a + b + c) * min(1f, t / 0.0008f)
                }
                // A mechanical keyboard: the switch click, and 14 ms later the keycap hitting the plate
                KeySoundStyle.MECHANICAL -> {
                    val noise = rnd.nextFloat() * 2f - 1f
                    // The click is high noise (the difference of two filters removes the lows)
                    lp += 0.5f * (noise - lp)
                    lp2 += 0.08f * (noise - lp2)
                    val click = (lp - lp2) * exp(-t / 0.0018f)
                    val t2 = t - 0.014f
                    val thock = if (t2 < 0f) 0f else {
                        val f = 210f * pitch
                        (sin(2 * PI * f * t2).toFloat() * 0.7f + 0.35f * lp2) * exp(-t2 / 0.012f)
                    }
                    1.3f * click + thock
                }
                // A light glass "ding": three pure tones with a soft attack
                KeySoundStyle.GLASS -> {
                    val f = 1568f * pitch
                    val env = min(1f, t / 0.002f)
                    (sin(2 * PI * f * t).toFloat() * exp(-t / 0.05f) +
                        0.35f * sin(2 * PI * f * 2.0 * t).toFloat() * exp(-t / 0.025f) +
                        0.2f * sin(2 * PI * f * 2.98 * t).toFloat() * exp(-t / 0.012f)) * env
                }
                else -> 0f
            }
            out[i] = v
        }
        // No click at the end: a short fade, then level the loudness between styles
        val fade = min(n, RATE * 4 / 1000)
        for (i in 0 until fade) out[n - 1 - i] *= i / fade.toFloat()
        var peak = 1e-6f
        for (v in out) peak = max(peak, abs(v))
        val gain = (if (style == KeySoundStyle.GLASS) 0.55f else 0.85f) / peak
        for (i in out.indices) out[i] *= gain
        return out
    }

    /** 16-bit mono WAV. */
    private fun wav(samples: FloatArray): ByteArray {
        val data = samples.size * 2
        val b = ByteBuffer.allocate(44 + data).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()); b.putInt(36 + data); b.put("WAVE".toByteArray())
        b.put("fmt ".toByteArray()); b.putInt(16); b.putShort(1); b.putShort(1)
        b.putInt(RATE); b.putInt(RATE * 2); b.putShort(2); b.putShort(16)
        b.put("data".toByteArray()); b.putInt(data)
        for (s in samples) b.putShort((s.coerceIn(-1f, 1f) * 32767f).toInt().toShort())
        return b.array()
    }
}
