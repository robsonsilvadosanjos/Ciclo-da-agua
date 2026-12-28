package com.example

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.model.ReminderSlot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

/**
 * Speaks calm, gentle Portuguese (Brazil) reminders using the device's on-device
 * TextToSpeech engine, prioritizing soft female pt-BR voices and offline playback.
 */
object VoiceAlertSpeaker {

    private val PT_BR_LOCALE: Locale = Locale.forLanguageTag("pt-BR")

    // Gently unhurried pace and slightly warmer feminine pitch.
    const val SOFT_SPEECH_RATE = 0.88f
    const val SOFT_PITCH = 1.06f
    private const val ALARM_VOICE_VOLUME = 0.88f
    private const val PREVIEW_VOICE_VOLUME = 0.95f
    private const val INIT_TIMEOUT_MS = 3_500L
    private const val SPEAK_TIMEOUT_MS = 8_500L
    private const val CHIME_SETTLE_DELAY_MS = 450L

    private val FEMALE_NAME_HINTS = listOf(
        "#female",
        "_female",
        "-female",
        "female",
        "feminin",
        "pt-br-x-afs",
        "pt-br-x-ptc",
        "francisca",
        "maria",
        "luciana",
        "raquel",
        "vitoria",
        "camila",
        "leticia",
        "fernanda",
        "thalita",
        "brenda",
        "giovanna",
        "helena",
        "yara",
        "leila",
        "manuela",
        "elza",
        "ana",
    )

    private val MALE_NAME_HINTS = listOf(
        "#male",
        "_male",
        "-male",
        "male_",
        "masculin",
        "pt-br-x-ptd",
        "pt-br-x-pte",
        "antonio",
        "ricardo",
        "daniel",
        "felipe",
        "joao",
        "pedro",
        "lucas",
        "marcus",
        "thiago",
        "nicolau",
        "julio",
        "humberto",
    )

    private val EMOJI_AND_SYMBOL_REGEX = Regex("[\\p{So}\\p{Cn}\\uFE0F\\u200D]+")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    data class VoiceCandidate(
        val name: String,
        val language: String,
        val country: String,
        val quality: Int,
        val isNetworkRequired: Boolean,
        val features: Set<String> = emptySet(),
    )

    fun buildSpokenMessage(
        context: Context,
        slot: ReminderSlot,
        isFollowUp: Boolean = false,
        isTest: Boolean = false,
    ): String {
        val base = when {
            isFollowUp && slot == ReminderSlot.MORNING ->
                context.getString(R.string.voice_message_morning_followup)
            isFollowUp && slot == ReminderSlot.EVENING ->
                context.getString(R.string.voice_message_evening_followup)
            slot == ReminderSlot.MORNING ->
                context.getString(R.string.voice_message_morning)
            else ->
                context.getString(R.string.voice_message_evening)
        }
        return if (isTest) {
            base
        } else {
            base
        }
    }

    fun sanitizeForSpeech(raw: String): String {
        return raw
            .replace(EMOJI_AND_SYMBOL_REGEX, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
    }

    /**
     * Ranks Portuguese voice candidates to pick the most natural, soft female pt-BR voice.
     * Prefers local/offline voices so scheduled alarms still speak without internet access.
     */
    fun selectBestSoftFemaleVoiceName(candidates: List<VoiceCandidate>): String? {
        return candidates
            .filter { it.language.equals("pt", ignoreCase = true) }
            .maxByOrNull { scoreVoiceCandidate(it) }
            ?.name
    }

    internal fun scoreVoiceCandidate(candidate: VoiceCandidate): Int {
        var score = 0
        val lowerName = candidate.name.lowercase(Locale.ROOT)
        val lowerFeatures = candidate.features.map { it.lowercase(Locale.ROOT) }

        if (candidate.country.equals("BR", ignoreCase = true)) {
            score += 40
        } else if (candidate.country.isEmpty()) {
            score += 10
        }

        val hasFemaleFeature = lowerFeatures.any {
            it.contains("gender=female") || it == "female"
        }
        val hasMaleFeature = lowerFeatures.any {
            it.contains("gender=male") || it == "male"
        }

        if (hasFemaleFeature) score += 120
        if (hasMaleFeature) score -= 120

        if (FEMALE_NAME_HINTS.any { lowerName.contains(it) }) {
            score += 100
        }
        if (MALE_NAME_HINTS.any { lowerName.contains(it) }) {
            score -= 100
        }

        // Strongly prefer Google's classic soft female voice id when present
        if (lowerName.startsWith("pt-br-x-afs")) {
            score += 25
        }

        // Prefer offline/local playback for alarm reliability
        if (!candidate.isNetworkRequired) {
            score += 35
        }

        score += when {
            candidate.quality >= Voice.QUALITY_VERY_HIGH -> 30
            candidate.quality >= Voice.QUALITY_HIGH -> 20
            candidate.quality >= Voice.QUALITY_NORMAL -> 10
            else -> 0
        }

        return score
    }

    suspend fun speakSlotAlert(
        context: Context,
        slot: ReminderSlot,
        isFollowUp: Boolean = false,
        isTest: Boolean = false,
        isPreview: Boolean = false,
    ): Boolean {
        val text = sanitizeForSpeech(
            buildSpokenMessage(
                context = context,
                slot = slot,
                isFollowUp = isFollowUp,
                isTest = isTest,
            ),
        )
        if (text.isEmpty()) return false
        if (!isPreview) {
            delay(CHIME_SETTLE_DELAY_MS)
        }
        return speakText(
            context = context.applicationContext,
            text = text,
            isPreview = isPreview,
        )
    }

    suspend fun speakText(
        context: Context,
        text: String,
        isPreview: Boolean = false,
    ): Boolean = withContext(Dispatchers.Main.immediate) {
        val appContext = context.applicationContext
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(if (isPreview) AudioAttributes.USAGE_MEDIA else AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        var tts: TextToSpeech? = null
        var focusRequest: AudioFocusRequest? = null
        val legacyFocusListener = AudioManager.OnAudioFocusChangeListener { }

        try {
            val initOk = withTimeoutOrNull(INIT_TIMEOUT_MS) {
                suspendCancellableCoroutine<Boolean> { cont ->
                    tts = TextToSpeech(appContext) { status ->
                        if (cont.isActive) {
                            cont.resume(status == TextToSpeech.SUCCESS)
                        }
                    }
                    cont.invokeOnCancellation {
                        runCatching { tts?.stop() }
                        runCatching { tts?.shutdown() }
                    }
                }
            } == true

            val engine = tts ?: return@withContext false
            if (!initOk) return@withContext false

            val langResult = runCatching { engine.setLanguage(PT_BR_LOCALE) }
                .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                val fallbackPt = runCatching { engine.setLanguage(Locale.forLanguageTag("pt")) }
                    .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
                if (fallbackPt == TextToSpeech.LANG_MISSING_DATA || fallbackPt == TextToSpeech.LANG_NOT_SUPPORTED) {
                    return@withContext false
                }
            }

            runCatching {
                val voices = engine.voices.orEmpty()
                if (voices.isNotEmpty()) {
                    val candidates = voices.map { v ->
                        VoiceCandidate(
                            name = v.name,
                            language = v.locale?.language.orEmpty(),
                            country = v.locale?.country.orEmpty(),
                            quality = v.quality,
                            isNetworkRequired = v.isNetworkConnectionRequired,
                            features = v.features.orEmpty(),
                        )
                    }
                    val chosenName = selectBestSoftFemaleVoiceName(candidates)
                    if (chosenName != null) {
                        val chosenVoice = voices.firstOrNull { it.name == chosenName }
                        if (chosenVoice != null) {
                            engine.voice = chosenVoice
                        }
                    }
                }
            }

            engine.setSpeechRate(SOFT_SPEECH_RATE)
            engine.setPitch(SOFT_PITCH)
            engine.setAudioAttributes(audioAttrs)

            if (audioManager != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                        .setAudioAttributes(audioAttrs)
                        .setAcceptsDelayedFocusGain(false)
                        .setOnAudioFocusChangeListener(legacyFocusListener)
                        .build()
                    focusRequest = req
                    runCatching { audioManager.requestAudioFocus(req) }
                } else {
                    @Suppress("DEPRECATION")
                    val stream = if (isPreview) AudioManager.STREAM_MUSIC else AudioManager.STREAM_ALARM
                    @Suppress("DEPRECATION")
                    runCatching {
                        audioManager.requestAudioFocus(
                            legacyFocusListener,
                            stream,
                            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
                        )
                    }
                }
            }

            val utteranceId = "ciclo_agua_voice_${UUID.randomUUID()}"
            val params = Bundle().apply {
                putFloat(
                    TextToSpeech.Engine.KEY_PARAM_VOLUME,
                    if (isPreview) PREVIEW_VOICE_VOLUME else ALARM_VOICE_VOLUME,
                )
            }

            val spokenOk = withTimeoutOrNull(SPEAK_TIMEOUT_MS) {
                suspendCancellableCoroutine<Boolean> { cont ->
                    engine.setOnUtteranceProgressListener(
                        object : UtteranceProgressListener() {
                            override fun onStart(id: String?) = Unit

                            override fun onDone(id: String?) {
                                if (id == utteranceId && cont.isActive) {
                                    cont.resume(true)
                                }
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(id: String?) {
                                if (id == utteranceId && cont.isActive) {
                                    cont.resume(false)
                                }
                            }

                            override fun onError(id: String?, errorCode: Int) {
                                if (id == utteranceId && cont.isActive) {
                                    cont.resume(false)
                                }
                            }

                            override fun onStop(id: String?, interrupted: Boolean) {
                                if (id == utteranceId && cont.isActive) {
                                    cont.resume(!interrupted)
                                }
                            }
                        },
                    )

                    val enqueueStatus = engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
                    if (enqueueStatus != TextToSpeech.SUCCESS && cont.isActive) {
                        cont.resume(false)
                    }
                    cont.invokeOnCancellation {
                        runCatching { engine.stop() }
                    }
                }
            } == true

            spokenOk
        } catch (_: Exception) {
            false
        } finally {
            runCatching { tts?.stop() }
            runCatching { tts?.shutdown() }
            if (audioManager != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    focusRequest?.let { req ->
                        runCatching { audioManager.abandonAudioFocusRequest(req) }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    runCatching { audioManager.abandonAudioFocus(legacyFocusListener) }
                }
            }
        }
    }
}
