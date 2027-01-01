package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager as SystemAudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.model.CharacterExpression
import com.example.model.DialogueLine
import com.example.model.SpeakerRole
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

/**
 * Humanized offline Android TextToSpeech fallback that assigns genuinely distinct
 * voice profiles, natural breathing pauses, and expressive cadence to Narrator,
 * Explorer, and Guardian — never using one monotone voice for all characters.
 * Reliably reports completion via UtteranceProgressListener so cutscenes never cut lines off.
 */
class HindiVoiceManager(context: Context) : TextToSpeech.OnInitListener {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    @Volatile
    private var isReady = false
    @Volatile
    private var isInitializing = false
    @Volatile
    private var pendingRequest: PendingRequest? = null
    @Volatile
    private var activeUtteranceId: String? = null
    private val completionCallbacks = ConcurrentHashMap<String, () -> Unit>()
    private val synthCallbacks = ConcurrentHashMap<String, (Boolean) -> Unit>()
    private val initWaiters = ConcurrentHashMap<Long, (Boolean) -> Unit>()
    private val synthMutex = Mutex()
    private var initWaiterCounter = 0L

    private data class PendingRequest(
        val line: DialogueLine,
        val onFinished: (() -> Unit)?
    )

    private data class RoleVoiceProfile(
        val voice: Voice?,
        val isHindiVoice: Boolean,
        val defaultPitch: Float,
        val defaultRate: Float
    )

    private var narratorProfile = RoleVoiceProfile(null, true, 0.98f, 0.90f)
    private var explorerProfile = RoleVoiceProfile(null, true, 1.18f, 1.04f)
    private var guardianProfile = RoleVoiceProfile(null, true, 0.72f, 0.83f)
    private var fallbackLocale: Locale = Locale.forLanguageTag("hi-IN")
    private var utteranceCounter = 0L

    init {
        initEngine()
    }

    @Synchronized
    private fun initEngine() {
        if (tts != null || isInitializing) return
        isInitializing = true
        runCatching {
            tts = TextToSpeech(appContext, this)
        }.onFailure {
            isInitializing = false
            Log.w(TAG, "Offline Android TTS unavailable", it)
            pendingRequest?.onFinished?.let { cb -> mainHandler.post(cb) }
            pendingRequest = null
        }
    }

    private fun fireCallback(utteranceId: String?, succeeded: Boolean = true) {
        if (utteranceId == null) return
        synthCallbacks.remove(utteranceId)?.let { synthCb ->
            synthCb(succeeded)
            return
        }
        val cb = completionCallbacks.remove(utteranceId) ?: return
        if (activeUtteranceId == utteranceId) {
            activeUtteranceId = null
        }
        mainHandler.post(cb)
    }

    private fun notifyInitWaiters(ready: Boolean) {
        val pending = initWaiters.values.toList()
        initWaiters.clear()
        pending.forEach { cb -> runCatching { cb(ready) } }
    }

    override fun onInit(status: Int) {
        isInitializing = false
        val engine = tts ?: run {
            notifyInitWaiters(false)
            return
        }
        if (status != TextToSpeech.SUCCESS) {
            Log.w(TAG, "Offline TTS init failed with status=$status")
            isReady = false
            tts = null
            runCatching { engine.shutdown() }
            pendingRequest?.onFinished?.let { cb -> mainHandler.post(cb) }
            pendingRequest = null
            notifyInitWaiters(false)
            return
        }

        runCatching {
            engine.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit
                override fun onDone(utteranceId: String?) = fireCallback(utteranceId, succeeded = true)
                @Deprecated("Deprecated in API 21")
                override fun onError(utteranceId: String?) = fireCallback(utteranceId, succeeded = false)
                override fun onError(utteranceId: String?, errorCode: Int) = fireCallback(utteranceId, succeeded = false)
                override fun onStop(utteranceId: String?, interrupted: Boolean) {
                    if (utteranceId != null) {
                        synthCallbacks.remove(utteranceId)?.invoke(false)
                        completionCallbacks.remove(utteranceId)
                        if (activeUtteranceId == utteranceId) activeUtteranceId = null
                    }
                }
            })
        }

        val allVoices = runCatching { engine.voices.orEmpty().toList() }.getOrDefault(emptyList())
        // CRITICAL: exclude voices marked KEY_FEATURE_NOT_INSTALLED so Android never
        // returns SUCCESS while playing zero audio on a real device.
        val installedVoices = allVoices.filter { v ->
            val notInstalled = v.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) == true
            !notInstalled
        }
        val usableVoices = if (installedVoices.isNotEmpty()) installedVoices else allVoices
        val localVoices = usableVoices.filter { !it.isNetworkConnectionRequired }
        val candidateBase = if (localVoices.isNotEmpty()) localVoices else usableVoices

        val hindiVoices = candidateBase
            .filter { v ->
                val lang = v.locale?.language.orEmpty().lowercase()
                lang == "hi" || v.name.contains("hi-in", ignoreCase = true) || v.name.contains("hindi", ignoreCase = true)
            }
            .sortedByDescending { scoreVoice(it, preferHindi = true) }

        val englishVoices = candidateBase
            .filter { v -> v.locale?.language.equals("en", ignoreCase = true) }
            .sortedByDescending { scoreVoice(it, preferHindi = false) }

        val hiInSupported = isLangSupported(engine, Locale.forLanguageTag("hi-IN")) ||
            isLangSupported(engine, Locale.forLanguageTag("hi"))

        val pool = when {
            hindiVoices.isNotEmpty() -> hindiVoices
            hiInSupported -> emptyList()
            englishVoices.isNotEmpty() -> englishVoices
            else -> candidateBase
        }
        val poolIsHindi = hindiVoices.isNotEmpty() || hiInSupported

        fallbackLocale = if (poolIsHindi) {
            Locale.forLanguageTag("hi-IN")
        } else if (isLangSupported(engine, Locale.forLanguageTag("en-IN"))) {
            Locale.forLanguageTag("en-IN")
        } else {
            runCatching { engine.setLanguage(Locale.US) }
            Locale.US
        }

        // Assign genuinely different voices when multiple local voices exist on the device
        val distinct = pool.distinctBy { it.name }
        val vNarrator = pickRoleVoice(distinct, role = SpeakerRole.NARRATOR, used = emptySet())
        val vExplorer = pickRoleVoice(distinct, role = SpeakerRole.EXPLORER, used = setOfNotNull(vNarrator?.name))
        val vGuardian = pickRoleVoice(distinct, role = SpeakerRole.FOREST_GUARDIAN, used = setOfNotNull(vNarrator?.name, vExplorer?.name))

        val sameNarExp = vNarrator?.name == vExplorer?.name
        val sameNarGrd = vNarrator?.name == vGuardian?.name

        narratorProfile = RoleVoiceProfile(
            voice = vNarrator,
            isHindiVoice = poolIsHindi,
            defaultPitch = if (sameNarExp && sameNarGrd) 0.96f else 0.98f,
            defaultRate = 0.90f
        )
        explorerProfile = RoleVoiceProfile(
            voice = vExplorer,
            isHindiVoice = poolIsHindi,
            defaultPitch = if (sameNarExp) 1.22f else 1.07f,
            defaultRate = if (sameNarExp) 1.05f else 1.02f
        )
        guardianProfile = RoleVoiceProfile(
            voice = vGuardian,
            isHindiVoice = poolIsHindi,
            defaultPitch = if (sameNarGrd) 0.70f else 0.84f,
            defaultRate = if (sameNarGrd) 0.82f else 0.86f
        )

        Log.d(
            TAG,
            "TTS ready (hindi=$poolIsHindi, pool=${distinct.size}) -> " +
                "Narrator=${vNarrator?.name}, Explorer=${vExplorer?.name}, Guardian=${vGuardian?.name}"
        )

        isReady = true
        notifyInitWaiters(true)
        pendingRequest?.let { req ->
            pendingRequest = null
            speak(req.line, req.onFinished)
        }
    }

    private fun isLangSupported(engine: TextToSpeech, locale: Locale): Boolean {
        val res = runCatching { engine.setLanguage(locale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        return res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
    }

    private fun scoreVoice(v: Voice, preferHindi: Boolean): Int {
        var score = 0
        val notInstalled = v.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) == true
        if (!notInstalled) score += 100
        if (!v.isNetworkConnectionRequired) score += 45
        if (preferHindi && v.locale?.country.equals("IN", ignoreCase = true)) score += 25
        if (!preferHindi && v.locale?.country.equals("IN", ignoreCase = true)) score += 20
        if (!preferHindi && v.locale?.country.equals("US", ignoreCase = true)) score += 12
        if (v.quality >= Voice.QUALITY_VERY_HIGH) score += 35
        else if (v.quality >= Voice.QUALITY_HIGH) score += 25
        else if (v.quality >= Voice.QUALITY_NORMAL) score += 10
        val name = v.name.lowercase()
        if ("neural" in name || "wavenet" in name || "studio" in name) score += 22
        return score
    }

    fun isMediaVolumeMuted(): Boolean = runCatching {
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? SystemAudioManager
            ?: return@runCatching false
        am.getStreamVolume(SystemAudioManager.STREAM_MUSIC) <= 0
    }.getOrDefault(false)

    fun describeVoiceStatus(): String {
        if (isMediaVolumeMuted()) return "Phone media volume muted hai — volume badhao!"
        if (!isReady) return "Offline voice engine load ho raha hai..."
        val distinctNames = setOfNotNull(
            narratorProfile.voice?.name,
            explorerProfile.voice?.name,
            guardianProfile.voice?.name
        ).size
        return when {
            distinctNames >= 2 -> "Offline cast ready ($distinctNames distinct voices)."
            narratorProfile.isHindiVoice -> "Offline Hindi voice ready (3 pitched character styles)."
            else -> "Offline voice ready (English fallback — Hindi pack install nahi hai)."
        }
    }

    private fun pickRoleVoice(voices: List<Voice>, role: SpeakerRole, used: Set<String>): Voice? {
        if (voices.isEmpty()) return null
        val preferredTokens = when (role) {
            SpeakerRole.NARRATOR -> listOf("hia", "hic", "hie", "sfg", "tpd", "female", "f0", "f1", "wavenet-a", "wavenet-d")
            SpeakerRole.EXPLORER -> listOf("hid", "hib", "hif", "sfb", "tpc", "male", "m0", "m1", "wavenet-b", "wavenet-c")
            else -> listOf("hib", "hid", "hig", "sfd", "deep", "wavenet-c", "wavenet-b")
        }
        val unused = voices.filter { it.name !in used }
        val candidates = if (unused.isNotEmpty()) unused else voices

        return candidates.firstOrNull { v ->
            val n = v.name.lowercase()
            preferredTokens.any { it in n }
        } ?: candidates.firstOrNull()
    }

    private fun profileFor(role: SpeakerRole): RoleVoiceProfile = when (role) {
        SpeakerRole.NARRATOR -> narratorProfile
        SpeakerRole.EXPLORER -> explorerProfile
        else -> guardianProfile
    }

    private fun humanizeText(raw: String): String = raw
        .replace("...", ", ")
        .replace("…", ", ")
        .replace("—", ", ")
        .replace(" - ", ", ")
        .replace(Regex("\\s+"), " ")
        .trim()

    fun speak(line: DialogueLine, onFinished: (() -> Unit)? = null) {
        val profile = profileFor(line.speaker)
        val rawHindi = line.spokenHindi.ifBlank { line.text }.trim()
        val rawEnglish = line.text.trim()
        val chosen = if (!profile.isHindiVoice && rawEnglish.isNotEmpty()) rawEnglish else rawHindi
        val text = humanizeText(chosen)
        if (text.isEmpty()) {
            onFinished?.let { mainHandler.post(it) }
            return
        }

        val engine = tts
        if (engine == null) {
            pendingRequest = PendingRequest(line, onFinished)
            initEngine()
            return
        }
        if (!isReady) {
            pendingRequest = PendingRequest(line, onFinished)
            return
        }

        var pitch = profile.defaultPitch
        var rate = profile.defaultRate
        if (line.speaker == SpeakerRole.EXPLORER) {
            when (line.expression) {
                CharacterExpression.EXCITED -> { pitch += 0.06f; rate += 0.05f }
                CharacterExpression.SURPRISED -> { pitch += 0.05f; rate += 0.02f }
                CharacterExpression.WORRIED -> { pitch -= 0.06f; rate -= 0.06f }
                CharacterExpression.HAPPY -> { pitch += 0.04f; rate += 0.02f }
                else -> Unit
            }
        }
        pitch = pitch.coerceIn(0.62f, 1.38f)
        rate = rate.coerceIn(0.75f, 1.18f)

        runCatching {
            val appliedVoice = profile.voice?.let { v ->
                val notInstalled = v.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) == true
                if (notInstalled) TextToSpeech.ERROR
                else runCatching { engine.setVoice(v) }.getOrDefault(TextToSpeech.ERROR)
            } ?: TextToSpeech.ERROR
            if (appliedVoice == TextToSpeech.ERROR) {
                val langRes = runCatching { engine.setLanguage(fallbackLocale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
                if (langRes == TextToSpeech.LANG_MISSING_DATA || langRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                    runCatching { engine.setLanguage(Locale.US) }
                }
            }
            engine.setPitch(pitch)
            engine.setSpeechRate(rate)
            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
            }
            val uid = "skybound_${++utteranceCounter}"
            completionCallbacks.clear()
            if (onFinished != null) {
                completionCallbacks[uid] = onFinished
            }
            activeUtteranceId = uid
            val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, uid)
            if (result == TextToSpeech.ERROR) {
                completionCallbacks.remove(uid)
                activeUtteranceId = null
                Log.w(TAG, "engine.speak returned ERROR; re-initializing TTS")
                pendingRequest = PendingRequest(line, onFinished)
                isReady = false
                runCatching { engine.shutdown() }
                tts = null
                initEngine()
            }
        }.onFailure {
            Log.w(TAG, "Offline TTS speak failed", it)
            onFinished?.let { cb -> mainHandler.post(cb) }
        }
    }

    private fun applyVoiceProfile(engine: TextToSpeech, line: DialogueLine, profile: RoleVoiceProfile) {
        var pitch = profile.defaultPitch
        var rate = profile.defaultRate
        if (line.speaker == SpeakerRole.EXPLORER) {
            when (line.expression) {
                CharacterExpression.EXCITED -> { pitch += 0.06f; rate += 0.05f }
                CharacterExpression.SURPRISED -> { pitch += 0.05f; rate += 0.02f }
                CharacterExpression.WORRIED -> { pitch -= 0.06f; rate -= 0.06f }
                CharacterExpression.HAPPY -> { pitch += 0.04f; rate += 0.02f }
                else -> Unit
            }
        }
        pitch = pitch.coerceIn(0.62f, 1.38f)
        rate = rate.coerceIn(0.75f, 1.18f)

        val appliedVoice = profile.voice?.let { v ->
            val notInstalled = v.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) == true
            if (notInstalled) TextToSpeech.ERROR
            else runCatching { engine.setVoice(v) }.getOrDefault(TextToSpeech.ERROR)
        } ?: TextToSpeech.ERROR
        if (appliedVoice == TextToSpeech.ERROR) {
            val langRes = runCatching { engine.setLanguage(fallbackLocale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (langRes == TextToSpeech.LANG_MISSING_DATA || langRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                runCatching { engine.setLanguage(Locale.US) }
            }
        }
        engine.setPitch(pitch)
        engine.setSpeechRate(rate)
    }

    /**
     * Suspends until the on-device TTS engine finishes initializing (or times out).
     */
    suspend fun awaitReady(timeoutMs: Long = 6_000L): Boolean {
        if (isReady && tts != null) return true
        return withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine<Boolean> { cont ->
                val id = synchronized(this@HindiVoiceManager) { ++initWaiterCounter }
                initWaiters[id] = { ok -> if (cont.isActive) cont.resume(ok) }
                cont.invokeOnCancellation { initWaiters.remove(id) }
                if (isReady && tts != null) {
                    initWaiters.remove(id)
                    if (cont.isActive) cont.resume(true)
                } else {
                    mainHandler.post { initEngine() }
                }
            }
        } ?: (isReady && tts != null)
    }

    /**
     * Synthesizes a single dialogue line straight into a local audio file inside app storage
     * using the character's distinct offline voice profile so cutscenes play instantly offline
     * via AudioTrack/MediaPlayer without needing cloud auth or a Play Console release build.
     */
    suspend fun synthesizeToFile(line: DialogueLine, target: File, timeoutMs: Long = 10_000L): Boolean {
        if (!awaitReady()) return false
        val profile = profileFor(line.speaker)
        val rawHindi = line.spokenHindi.ifBlank { line.text }.trim()
        val rawEnglish = line.text.trim()
        val chosen = if (!profile.isHindiVoice && rawEnglish.isNotEmpty()) rawEnglish else rawHindi
        val text = humanizeText(chosen)
        if (text.isEmpty()) return false

        return synthMutex.withLock {
            val engine = tts ?: return@withLock false
            val tmp = File(target.parentFile, "${target.name}.${System.nanoTime()}.tmp")
            val uid = "skybound_synth_${++utteranceCounter}"
            val ok = withTimeoutOrNull(timeoutMs) {
                suspendCancellableCoroutine<Boolean> { cont ->
                    synthCallbacks[uid] = { succeeded ->
                        if (cont.isActive) cont.resume(succeeded)
                    }
                    cont.invokeOnCancellation {
                        synthCallbacks.remove(uid)
                    }
                    runCatching {
                        applyVoiceProfile(engine, line, profile)
                        val params = Bundle()
                        val res = engine.synthesizeToFile(text, params, tmp, uid)
                        if (res == TextToSpeech.ERROR) {
                            synthCallbacks.remove(uid)
                            if (cont.isActive) cont.resume(false)
                        }
                    }.onFailure { err ->
                        Log.w(TAG, "synthesizeToFile threw for $uid", err)
                        synthCallbacks.remove(uid)
                        if (cont.isActive) cont.resume(false)
                    }
                }
            } ?: false

            if (ok && tmp.exists() && tmp.length() > 512L) {
                if (target.exists()) target.delete()
                if (!tmp.renameTo(target)) {
                    tmp.copyTo(target, overwrite = true)
                    tmp.delete()
                }
                target.exists() && target.length() > 512L
            } else {
                runCatching { tmp.delete() }
                false
            }
        }
    }

    fun stop() {
        pendingRequest = null
        activeUtteranceId = null
        completionCallbacks.clear()
        runCatching { tts?.stop() }
    }

    fun release() {
        pendingRequest = null
        activeUtteranceId = null
        completionCallbacks.clear()
        synthCallbacks.values.toList().forEach { it(false) }
        synthCallbacks.clear()
        notifyInitWaiters(false)
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        isReady = false
        isInitializing = false
    }

    companion object {
        private const val TAG = "HindiVoiceManager"
    }
}
