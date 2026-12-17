package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.R

enum class Sfx { CORRECT, WRONG, MEOW, PURPO, COIN, SWIPE, CRASH, POWER, TICK, GO, OVER }

/**
 * Tiny sound-effect player (SoundPool). Safe to call before [init] or when sounds are off — it just does nothing,
 * so a sound problem can never break practice, battles or the cat.
 */
object SoundEffects {
    private const val PREFS = "testo_sound"
    private const val KEY_ENABLED = "enabled"

    private var pool: SoundPool? = null
    private val ids = mutableMapOf<Sfx, Int>()
    private val loaded = mutableSetOf<Int>()
    private var prefs: android.content.SharedPreferences? = null

    /** Observed by the settings switch. */
    var enabled by mutableStateOf(true)
        private set

    fun init(context: Context) {
        if (pool != null) return
        try {
            val app = context.applicationContext
            prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            enabled = prefs?.getBoolean(KEY_ENABLED, true) ?: true
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val sp = SoundPool.Builder().setMaxStreams(5).setAudioAttributes(attrs).build()
            sp.setOnLoadCompleteListener { _, sampleId, status -> if (status == 0) loaded += sampleId }
            ids[Sfx.CORRECT] = sp.load(app, R.raw.sfx_correct, 1)
            ids[Sfx.WRONG] = sp.load(app, R.raw.sfx_wrong, 1)
            ids[Sfx.MEOW] = sp.load(app, R.raw.sfx_meow, 1)
            ids[Sfx.PURPO] = sp.load(app, R.raw.sfx_purpo, 1)
            ids[Sfx.COIN] = sp.load(app, R.raw.sfx_coin, 1)
            ids[Sfx.SWIPE] = sp.load(app, R.raw.sfx_swipe, 1)
            ids[Sfx.CRASH] = sp.load(app, R.raw.sfx_crash, 1)
            ids[Sfx.POWER] = sp.load(app, R.raw.sfx_power, 1)
            ids[Sfx.TICK] = sp.load(app, R.raw.sfx_tick, 1)
            ids[Sfx.GO] = sp.load(app, R.raw.sfx_go, 1)
            ids[Sfx.OVER] = sp.load(app, R.raw.sfx_over, 1)
            pool = sp
        } catch (_: Throwable) {
            pool = null
        }
    }

    fun updateEnabled(value: Boolean) {
        enabled = value
        prefs?.edit()?.putBoolean(KEY_ENABLED, value)?.apply()
    }

    fun play(effect: Sfx) {
        if (!enabled) return
        try {
            val id = ids[effect] ?: return
            if (id !in loaded) return
            pool?.play(id, 1f, 1f, 1, 0, 1f)
        } catch (_: Throwable) {
            // never let audio break the UI
        }
    }

    fun playAnswer(correct: Boolean) = play(if (correct) Sfx.CORRECT else Sfx.WRONG)
}
