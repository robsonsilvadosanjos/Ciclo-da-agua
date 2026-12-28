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
 * TextToSpeech engine, prioritizing installed soft female pt-BR voices and
 * automatically falling back to Google Speech Services when the OEM engine
 * (e.g. Samsung TTS) fails to initialize or lacks Portuguese voice data.
 */
object VoiceAlertSpeaker {

    private val PT_BR_LOCALE: Locale = Locale.forLanguageTag("pt-BR")
    private val PT_LOCALE: Locale = Locale.forLanguageTag("pt")
    private val PT_PT_LOCALE: Locale = Locale.forLanguageTag("pt-PT")

    private const val GOOGLE_TTS_PACKAGE = "com.google.android.tts"
    private const val KEY_FEATURE_NOT_INSTALLED = "notInstalled"
    private const val KEY_PREFERRED_TTS_ENGINE = "preferred_tts_engine"
    private const val DEFAULT_ENGINE_MARKER = "__default__"

    // Gently unhurried pace and slightly warmer feminine pitch.
    const val SOFT_SPEECH_RATE = 0.92f
    const val SOFT_PITCH = 1.06f
    private const val ALARM_VOICE_VOLUME = 0.90f
    private const val PREVIEW_VOICE_VOLUME = 1.0f

    private const val PREVIEW_INIT_TIMEOUT_MS = 8_000L
    private const val PREVIEW_SPEAK_TIMEOUT_MS = 16_000L
    private const val ALARM_INIT_TIMEOUT_MS = 3_500L
    private const val ALARM_SPEAK_TIMEOUT_MS = 7_500L
    private const val CHIME_SETTLE_DELAY_MS = 300L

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

    sealed class VoiceSpeakResult {
        data object Success : VoiceSpeakResult()
        data object MissingLanguage : VoiceSpeakResult()
        data object NoEngine : VoiceSpeakResult()
        data class Error(val reason: String? = null) : VoiceSpeakResult()

        val isSuccess: Boolean get() = this is Success
    }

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
        return if (isTest) base else base
    }

    fun sanitizeForSpeech(raw: String): String {
        return raw
            .replace(EMOJI_AND_SYMBOL_REGEX, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
    }

    /**
     * Ranks Portuguese voice candidates to pick the most natural, soft female pt-BR voice.
     * Excludes voices marked as notInstalled so Android never errors with ERROR_NOT_INSTALLED_YET.
     * Prefers local/offline voices so scheduled alarms still speak without internet access.
     */
    fun selectBestSoftFemaleVoiceName(candidates: List<VoiceCandidate>): String? {
        return candidates
            .filter { candidate ->
                candidate.language.equals("pt", ignoreCase = true) &&
                    candidate.features.none { it.equals(KEY_FEATURE_NOT_INSTALLED, ignoreCase = true) }
            }
            .maxByOrNull { scoreVoiceCandidate(it) }
            ?.name
    }

    /**
     * Returns ordered TTS engine package names to attempt: preferred working engine first
     * (if known), then system default (null), Google Speech Services, and remaining engines.
     */
    internal fun buildEngineAttemptOrder(
        defaultEngine: String?,
        installedEngines: List<String>,
        preferredEngine: String? = null,
    ): List<String?> {
        val ordered = LinkedHashSet<String?>()
        val normalizedPreferred = preferredEngine?.takeIf { it.isNotBlank() }
        val normalizedDefault = defaultEngine?.takeIf { it.isNotBlank() }
        if (normalizedPreferred != null && normalizedPreferred != DEFAULT_ENGINE_MARKER) {
            ordered.add(normalizedPreferred)
        }
        ordered.add(null)
        if (
            normalizedDefault != GOOGLE_TTS_PACKAGE &&
            installedEngines.any { it == GOOGLE_TTS_PACKAGE }
        ) {
            ordered.add(GOOGLE_TTS_PACKAGE)
        }
        installedEngines
            .filter { it.isNotBlank() && it != normalizedDefault }
            .forEach { ordered.add(it) }
        return ordered.toList()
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
        return speakSlotAlertDetailed(
            context = context,
            slot = slot,
            isFollowUp = isFollowUp,
            isTest = isTest,
            isPreview = isPreview,
        ).isSuccess
    }

    suspend fun speakSlotAlertDetailed(
        context: Context,
        slot: ReminderSlot,
        isFollowUp: Boolean = false,
        isTest: Boolean = false,
        isPreview: Boolean = false,
        allowEngineFallback: Boolean = isPreview,
    ): VoiceSpeakResult {
        val text = sanitizeForSpeech(
            buildSpokenMessage(
                context = context,
                slot = slot,
                isFollowUp = isFollowUp,
                isTest = isTest,
            ),
        )
        if (text.isEmpty()) return VoiceSpeakResult.Error("empty_text")
        if (!isPreview) {
            delay(CHIME_SETTLE_DELAY_MS)
        }
        return speakTextDetailed(
            context = context.applicationContext,
            text = text,
            isPreview = isPreview,
            allowEngineFallback = allowEngineFallback,
        )
    }

    suspend fun speakText(
        context: Context,
        text: String,
        isPreview: Boolean = false,
    ): Boolean = speakTextDetailed(context, text, isPreview).isSuccess

    suspend fun speakTextDetailed(
        context: Context,
        text: String,
        isPreview: Boolean = false,
        allowEngineFallback: Boolean = isPreview,
    ): VoiceSpeakResult = withContext(Dispatchers.Main.immediate) {
        val appContext = context.applicationContext
        val useLongBudget = isPreview || allowEngineFallback
        val initTimeout = if (useLongBudget) PREVIEW_INIT_TIMEOUT_MS else ALARM_INIT_TIMEOUT_MS
        val speakTimeout = if (useLongBudget) PREVIEW_SPEAK_TIMEOUT_MS else ALARM_SPEAK_TIMEOUT_MS
        val savedPreferred = getPreferredEngine(appContext)
        val initialEngine = savedPreferred?.takeIf { it != DEFAULT_ENGINE_MARKER }

        var lastResult: VoiceSpeakResult = VoiceSpeakResult.NoEngine
        val attemptedEngines = mutableSetOf<String?>()

        // First pass: previously working engine (if known) or system default engine.
        val (firstResult, discoveredDefault, discoveredInstalled) = trySpeakWithEngine(
            appContext = appContext,
            enginePackage = initialEngine,
            text = text,
            isPreview = isPreview,
            initTimeoutMs = initTimeout,
            speakTimeoutMs = speakTimeout,
        )
        attemptedEngines.add(initialEngine)
        if (firstResult.isSuccess) {
            savePreferredEngine(appContext, initialEngine ?: DEFAULT_ENGINE_MARKER)
            return@withContext firstResult
        }
        lastResult = firstResult

        if (!allowEngineFallback) {
            return@withContext lastResult
        }

        val fallbackOrder = buildEngineAttemptOrder(
            defaultEngine = discoveredDefault,
            installedEngines = discoveredInstalled,
            preferredEngine = savedPreferred,
        ).filter { it !in attemptedEngines }

        // If no fallback was discovered via the first engine, still try Google Speech Services directly
        val finalFallbacks = if (
            fallbackOrder.isEmpty() &&
            discoveredDefault != GOOGLE_TTS_PACKAGE &&
            GOOGLE_TTS_PACKAGE !in attemptedEngines
        ) {
            listOf(GOOGLE_TTS_PACKAGE)
        } else {
            fallbackOrder
        }

        for (enginePkg in finalFallbacks) {
            val (result, _, _) = trySpeakWithEngine(
                appContext = appContext,
                enginePackage = enginePkg,
                text = text,
                isPreview = isPreview,
                initTimeoutMs = initTimeout,
                speakTimeoutMs = speakTimeout,
            )
            if (result.isSuccess) {
                savePreferredEngine(appContext, enginePkg ?: DEFAULT_ENGINE_MARKER)
                return@withContext result
            }
            if (result is VoiceSpeakResult.MissingLanguage || lastResult is VoiceSpeakResult.NoEngine) {
                lastResult = result
            }
        }

        lastResult
    }

    private fun getPreferredEngine(context: Context): String? {
        return runCatching {
            context.getSharedPreferences(com.example.data.ReminderPreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
                .getString(KEY_PREFERRED_TTS_ENGINE, null)
        }.getOrNull()
    }

    private fun savePreferredEngine(context: Context, engineOrMarker: String) {
        runCatching {
            context.getSharedPreferences(com.example.data.ReminderPreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_PREFERRED_TTS_ENGINE, engineOrMarker)
                .apply()
        }
    }

    private data class EngineAttemptOutput(
        val result: VoiceSpeakResult,
        val defaultEngine: String?,
        val installedEngines: List<String>,
    )

    private suspend fun trySpeakWithEngine(
        appContext: Context,
        enginePackage: String?,
        text: String,
        isPreview: Boolean,
        initTimeoutMs: Long,
        speakTimeoutMs: Long,
    ): EngineAttemptOutput {
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val alarmStreamMuted = audioManager?.getStreamVolume(AudioManager.STREAM_ALARM) == 0
        val ringVolumeActive = (audioManager?.getStreamVolume(AudioManager.STREAM_RING) ?: 0) > 0
        val usage = when {
            isPreview -> AudioAttributes.USAGE_MEDIA
            alarmStreamMuted && ringVolumeActive -> AudioAttributes.USAGE_NOTIFICATION
            else -> AudioAttributes.USAGE_ALARM
        }
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(usage)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        var tts: TextToSpeech? = null
        var focusRequest: AudioFocusRequest? = null
        val legacyFocusListener = AudioManager.OnAudioFocusChangeListener { }
        var discoveredDefault: String? = null
        var discoveredInstalled: List<String> = emptyList()

        return try {
            val initOk = withTimeoutOrNull(initTimeoutMs) {
                suspendCancellableCoroutine<Boolean> { cont ->
                    val listener = TextToSpeech.OnInitListener { status ->
                        if (cont.isActive) {
                            cont.resume(status == TextToSpeech.SUCCESS)
                        }
                    }
                    val created = if (enginePackage != null) {
                        TextToSpeech(appContext, listener, enginePackage)
                    } else {
                        TextToSpeech(appContext, listener)
                    }
                    tts = created
                    cont.invokeOnCancellation {
                        runCatching { created.stop() }
                    }
                }
            } == true

            val engine = tts ?: return EngineAttemptOutput(VoiceSpeakResult.NoEngine, null, emptyList())
            discoveredDefault = runCatching { engine.defaultEngine }.getOrNull()
            discoveredInstalled = runCatching {
                engine.engines.orEmpty().mapNotNull { it.name }
            }.getOrDefault(emptyList())

            if (!initOk) {
                return EngineAttemptOutput(
                    VoiceSpeakResult.NoEngine,
                    discoveredDefault,
                    discoveredInstalled,
                )
            }

            // Pick an installed soft female Portuguese voice if available (excluding notInstalled ones).
            var selectedPortugueseVoice = false
            val availableVoices = runCatching { engine.voices.orEmpty() }.getOrDefault(emptySet())
            if (availableVoices.isNotEmpty()) {
                val candidates = availableVoices.map { v ->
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
                    val chosenVoice = availableVoices.firstOrNull { it.name == chosenName }
                    if (chosenVoice != null) {
                        val voiceResult = runCatching { engine.setVoice(chosenVoice) }
                            .getOrDefault(TextToSpeech.ERROR)
                        if (voiceResult == TextToSpeech.SUCCESS) {
                            selectedPortugueseVoice = true
                        }
                    }
                }
            }

            if (!selectedPortugueseVoice) {
                var langOk = false
                for (locale in listOf(PT_BR_LOCALE, PT_LOCALE, PT_PT_LOCALE)) {
                    val status = runCatching { engine.setLanguage(locale) }
                        .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
                    if (status >= TextToSpeech.LANG_AVAILABLE) {
                        langOk = true
                        break
                    }
                }

                val currentLangIsPt = runCatching {
                    engine.voice?.locale?.language?.equals("pt", ignoreCase = true) == true
                }.getOrDefault(false)

                if (!langOk && !currentLangIsPt) {
                    return EngineAttemptOutput(
                        VoiceSpeakResult.MissingLanguage,
                        discoveredDefault,
                        discoveredInstalled,
                    )
                }
            }

            runCatching { engine.setSpeechRate(SOFT_SPEECH_RATE) }
            runCatching { engine.setPitch(SOFT_PITCH) }
            runCatching { engine.setAudioAttributes(audioAttrs) }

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

            var startedSpeaking = false
            val spokenResult = withTimeoutOrNull(speakTimeoutMs) {
                suspendCancellableCoroutine<VoiceSpeakResult> { cont ->
                    engine.setOnUtteranceProgressListener(
                        object : UtteranceProgressListener() {
                            override fun onStart(id: String?) {
                                if (id == utteranceId) startedSpeaking = true
                            }

                            override fun onDone(id: String?) {
                                if (id == utteranceId && cont.isActive) {
                                    cont.resume(VoiceSpeakResult.Success)
                                }
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(id: String?) {
                                if (id == utteranceId && cont.isActive) {
                                    cont.resume(VoiceSpeakResult.Error("tts_error"))
                                }
                            }

                            override fun onError(id: String?, errorCode: Int) {
                                if (id == utteranceId && cont.isActive) {
                                    val mapped = when (errorCode) {
                                        TextToSpeech.ERROR_NOT_INSTALLED_YET -> VoiceSpeakResult.MissingLanguage
                                        else -> VoiceSpeakResult.Error("tts_error_$errorCode")
                                    }
                                    cont.resume(mapped)
                                }
                            }

                            override fun onStop(id: String?, interrupted: Boolean) {
                                if (id == utteranceId && cont.isActive) {
                                    cont.resume(
                                        if (interrupted) VoiceSpeakResult.Error("interrupted")
                                        else VoiceSpeakResult.Success,
                                    )
                                }
                            }
                        },
                    )

                    val enqueueStatus = engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
                    if (enqueueStatus != TextToSpeech.SUCCESS && cont.isActive) {
                        cont.resume(VoiceSpeakResult.Error("enqueue_failed"))
                    }
                    cont.invokeOnCancellation {
                        runCatching { engine.stop() }
                    }
                }
            }

            val finalResult = spokenResult ?: if (startedSpeaking) {
                // Speech already began; don't show a false error banner just because the sentence ran slightly long.
                VoiceSpeakResult.Success
            } else {
                VoiceSpeakResult.Error("speak_timeout")
            }

            EngineAttemptOutput(finalResult, discoveredDefault, discoveredInstalled)
        } catch (e: Exception) {
            EngineAttemptOutput(VoiceSpeakResult.Error(e.javaClass.simpleName), discoveredDefault, discoveredInstalled)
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
