package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.BuildConfig
import com.example.firebase.hasDebugTokenConfigured
import com.example.model.CharacterExpression
import com.example.model.DialogueLine
import com.example.model.SpeakerRole
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.SpeechMetadata
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.appcheck.FirebaseAppCheck
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import android.os.Handler
import android.os.Looper
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume

data class VoicePackState(
    val totalCount: Int = 0,
    val downloadedCount: Int = 0,
    val isDownloading: Boolean = false,
    val statusMessage: String = "Download voices once to play all cutscenes offline.",
    val lastError: String? = null
) {
    val isComplete: Boolean get() = totalCount > 0 && downloadedCount >= totalCount
    val progressFraction: Float
        get() = if (totalCount <= 0) 0f else (downloadedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
}

/**
 * Natural Hinglish voice service backed by Firebase AI Logic (`gemini-3.1-flash-tts-preview`)
 * with bulletproof real-device playback via direct `AudioTrack` PCM streaming (plus `MediaPlayer`
 * fallback for compressed codecs), local WAV caching + offline Voice Pack downloader, prefetch
 * preemption so background warming never blocks live cutscene lines, and instant fallback to
 * `HindiVoiceManager` if offline or App Check rejects cloud calls.
 */
@OptIn(PublicPreviewAPI::class)
class GeminiHindiVoiceService(
    context: Context,
    private val offlineFallback: HindiVoiceManager
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cacheDir = File(appContext.filesDir, "gemini_hinglish_tts_v2").apply { mkdirs() }
    private val offlineCacheDir = File(appContext.filesDir, "device_offline_tts_v1").apply { mkdirs() }
    private val inFlight = ConcurrentHashMap<String, Mutex>()
    private val queuedPrefetchKeys = ConcurrentHashMap.newKeySet<String>()
    private val activeSpeakCount = AtomicInteger(0)
    private val playerLock = Any()

    @Volatile
    private var activeSpeakJob: Job? = null
    @Volatile
    private var activePrefetchJob: Job? = null
    @Volatile
    private var pendingPrefetchLines: List<DialogueLine> = emptyList()
    @Volatile
    private var activeSessionId: String? = null
    @Volatile
    private var activeRequestKey: String? = null
    @Volatile
    private var activeAudioTrack: AudioTrack? = null
    @Volatile
    private var mediaPlayer: MediaPlayer? = null
    @Volatile
    private var cloudCooldownUntilMs = 0L
    @Volatile
    private var lastPrefetchBackoffUntilMs = 0L

    private fun isCloudTemporarilyPaused(): Boolean = System.currentTimeMillis() < cloudCooldownUntilMs

    private val _voicePackState = MutableStateFlow(VoicePackState())
    val voicePackState: StateFlow<VoicePackState> = _voicePackState.asStateFlow()

    private val appCheckRefreshMutex = Mutex()
    private val adaptiveBackoffUntilMs = AtomicLong(0L)
    @Volatile
    private var useSpeechMetadata = true
    @Volatile
    private var activeDownloadJob: Job? = null
    @Volatile
    private var previewIndex = 0

    private val modelCache = ConcurrentHashMap<String, GenerativeModel>()

    init {
        scope.launch {
            runCatching {
                val legacyDir = File(appContext.filesDir, "gemini_hindi_tts")
                if (legacyDir.exists()) legacyDir.deleteRecursively()
            }
        }
    }

    private fun voiceNameFor(speaker: SpeakerRole): String = when (speaker) {
        SpeakerRole.NARRATOR -> "Aoede"      // Warm, melodic human storyteller
        SpeakerRole.EXPLORER -> "Puck"       // Bright, youthful adventure hero
        else -> "Charon"                     // Deep, resonant ancient guardian (widely supported prebuilt voice)
    }

    private fun styleFor(line: DialogueLine): String = when (line.speaker) {
        SpeakerRole.NARRATOR ->
            "Warm, expressive human storyteller speaking natural conversational Hinglish (a friendly mix of everyday Hindi and clear English words). Natural breathing, smooth pacing, cinematic fantasy wonder, never robotic or formal."
        SpeakerRole.EXPLORER -> when (line.expression) {
            CharacterExpression.EXCITED ->
                "Young, energetic, real-sounding adventure hero speaking natural Hinglish (everyday Hindi mixed with crisp English words) with genuine excitement."
            CharacterExpression.SURPRISED ->
                "Young, curious hero speaking natural conversational Hinglish with real surprise and amazement, warm human tone."
            CharacterExpression.WORRIED ->
                "Young hero speaking natural conversational Hinglish softly with honest concern and emotion."
            CharacterExpression.HAPPY ->
                "Young hero speaking natural conversational Hinglish with warm relief and a smile in the voice."
            else ->
                "Young, brave, determined hero speaking natural conversational Hinglish with steady confidence and human warmth."
        }
        else ->
            "Deep, wise, ancient guardian speaking natural Hinglish slowly with calm dramatic weight and crisp English pronunciation."
    }

    private fun modelFor(voiceName: String): GenerativeModel {
        return modelCache.getOrPut(voiceName) {
            val config = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(voice = Voice(voiceName), languageCode = "hi-IN")
            }
            Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = PRIMARY_TTS_MODEL,
                generationConfig = config
            )
        }
    }

    private fun isOnline(): Boolean = runCatching {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return@runCatching false
        val network = cm.activeNetwork ?: return@runCatching false
        val caps = cm.getNetworkCapabilities(network) ?: return@runCatching false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(false)

    private fun cacheFileFor(line: DialogueLine): File {
        val text = line.spokenHindi.ifBlank { line.text }.trim()
        val key = "$CACHE_VERSION|${line.speaker.name}|${voiceNameFor(line.speaker)}|${line.expression.name}|$text"
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }.take(24)
        return File(cacheDir, "$hex.wav")
    }

    private fun offlineCacheFileFor(line: DialogueLine): File {
        val text = line.spokenHindi.ifBlank { line.text }.trim()
        val key = "offline_v1|${line.speaker.name}|${line.expression.name}|$text"
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }.take(24)
        return File(offlineCacheDir, "$hex.wav")
    }

    private fun isValidOfflineAudioFile(file: File): Boolean =
        file.exists() && file.length() > 512L

    private fun isLineSavedLocally(line: DialogueLine): Boolean =
        isValidWavFile(cacheFileFor(line)) || isValidOfflineAudioFile(offlineCacheFileFor(line))

    private data class WavInfo(
        val sampleRate: Int,
        val channels: Int,
        val bitsPerSample: Int,
        val dataOffset: Int,
        val dataLength: Int
    )

    private fun parsePcmWav(bytes: ByteArray): WavInfo? {
        if (bytes.size <= 44) return null
        if (bytes[0] != 'R'.code.toByte() || bytes[1] != 'I'.code.toByte() ||
            bytes[2] != 'F'.code.toByte() || bytes[3] != 'F'.code.toByte() ||
            bytes[8] != 'W'.code.toByte() || bytes[9] != 'A'.code.toByte() ||
            bytes[10] != 'V'.code.toByte() || bytes[11] != 'E'.code.toByte()
        ) return null

        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var pos = 12
        var audioFormat = 0
        var channels = 0
        var sampleRate = 0
        var bitsPerSample = 0
        var dataOffset = -1
        var dataLength = 0

        while (pos + 8 <= bytes.size) {
            val id = String(bytes, pos, 4, Charsets.US_ASCII)
            val chunkSize = buf.getInt(pos + 4)
            val payloadStart = pos + 8
            if (chunkSize < 0) break
            when (id) {
                "fmt " -> if (payloadStart + 16 <= bytes.size) {
                    audioFormat = buf.getShort(payloadStart).toInt() and 0xFFFF
                    channels = buf.getShort(payloadStart + 2).toInt() and 0xFFFF
                    sampleRate = buf.getInt(payloadStart + 4)
                    bitsPerSample = buf.getShort(payloadStart + 14).toInt() and 0xFFFF
                }
                "data" -> {
                    dataOffset = payloadStart
                    dataLength = chunkSize.coerceAtMost(bytes.size - payloadStart).coerceAtLeast(0)
                    break
                }
            }
            pos = payloadStart + chunkSize + (chunkSize and 1)
        }

        if (audioFormat != 1 || channels !in 1..2 || sampleRate !in 8000..48000 ||
            bitsPerSample != 16 || dataOffset < 0 || dataLength <= 100
        ) return null

        return WavInfo(sampleRate, channels, bitsPerSample, dataOffset, dataLength)
    }

    private fun isValidWavFile(file: File): Boolean {
        if (!file.exists() || file.length() <= 100L) return false
        return runCatching {
            FileInputStream(file).use { fis ->
                val header = ByteArray(12)
                val read = fis.read(header)
                read == 12 &&
                    header[0] == 'R'.code.toByte() && header[1] == 'I'.code.toByte() &&
                    header[2] == 'F'.code.toByte() && header[3] == 'F'.code.toByte() &&
                    header[8] == 'W'.code.toByte() && header[9] == 'A'.code.toByte() &&
                    header[10] == 'V'.code.toByte() && header[11] == 'E'.code.toByte()
            }
        }.getOrDefault(false)
    }

    private fun isValidWavBytes(bytes: ByteArray): Boolean =
        bytes.size > 44 &&
            bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() && bytes[9] == 'A'.code.toByte() &&
            bytes[10] == 'V'.code.toByte() && bytes[11] == 'E'.code.toByte()

    private fun ensurePlayableWavBytes(raw: ByteArray, mimeType: String): ByteArray {
        if (isValidWavBytes(raw)) return raw
        val lowerMime = mimeType.lowercase()
        val isRawPcm = lowerMime.contains("l16") || lowerMime.contains("pcm") || lowerMime.contains("raw")
        if (!isRawPcm) return raw

        val rateMatch = Regex("rate=(\\d+)").find(lowerMime)
        val sampleRate = rateMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 24000
        val channels = 1
        val bitsPerSample = 16
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val dataSize = raw.size
        val chunkSize = 36 + dataSize

        val out = ByteArrayOutputStream(44 + dataSize)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(chunkSize)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)
        header.putShort(1)
        header.putShort(channels.toShort())
        header.putInt(sampleRate)
        header.putInt(byteRate)
        header.putShort(blockAlign.toShort())
        header.putShort(bitsPerSample.toShort())
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataSize)
        out.write(header.array())
        out.write(raw)
        return out.toByteArray()
    }

    /**
     * Scans persistent local storage and updates how many distinct cutscene voices are
     * already saved for instant offline replay (Gemini Studio cloud + on-device offline pack).
     */
    fun refreshVoicePackStatus(lines: List<DialogueLine>) {
        if (lines.isEmpty()) return
        val distinct = lines.distinctBy { cacheFileFor(it).name }
        val total = distinct.size
        scope.launch {
            val cloudSaved = distinct.count { isValidWavFile(cacheFileFor(it)) }
            val saved = distinct.count { isLineSavedLocally(it) }
            val current = _voicePackState.value
            if (!current.isDownloading) {
                val msg = when {
                    offlineFallback.isMediaVolumeMuted() -> "Phone media volume muted hai — volume badhao!"
                    cloudSaved >= total -> "All $total Studio humanized voices ready offline!"
                    saved >= total -> "All $total offline voices ready! (3 distinct character voices)"
                    saved > 0 -> "$saved/$total voices saved offline. Tap Download to finish."
                    BuildConfig.DEBUG && !hasDebugTokenConfigured(appContext) ->
                        "Tap Download to save all $total offline voices (no internet/Play Console needed)!"
                    !isOnline() -> "Tap Download to build all $total offline voices on device!"
                    else -> "Download once to save all $total story voices offline."
                }
                _voicePackState.value = VoicePackState(
                    totalCount = total,
                    downloadedCount = saved,
                    isDownloading = false,
                    statusMessage = msg,
                    lastError = if (saved >= total) null else current.lastError
                )
            }
        }
    }

    /**
     * Forces a fresh App Check token fetch once before declaring cloud voice calls blocked,
     * recovering cleanly from expired/transient token glitches without killing downloads.
     */
    private suspend fun refreshAppCheckTokenOnce(): Boolean = appCheckRefreshMutex.withLock {
        withTimeoutOrNull(4_500L) {
            suspendCancellableCoroutine<Boolean> { cont ->
                val started = runCatching {
                    FirebaseAppCheck.getInstance().getAppCheckToken(true)
                        .addOnSuccessListener { if (cont.isActive) cont.resume(true) }
                        .addOnFailureListener { err ->
                            Log.w(TAG, "App Check token refresh failed: ${err.message}")
                            if (cont.isActive) cont.resume(false)
                        }
                }.isSuccess
                if (!started && cont.isActive) cont.resume(false)
            }
        } ?: false
    }

    private fun buildFriendlyAuthMessage(rawError: String?): String {
        val offlineNote = offlineFallback.describeVoiceStatus()
        return if (BuildConfig.DEBUG && !hasDebugTokenConfigured(appContext)) {
            "Debug APK mein App Check token missing (403). AI Studio ya Release build se download karo — $offlineNote"
        } else {
            val short = rawError?.replace(Regex("\\s+"), " ")?.trim()?.take(48).orEmpty()
            val detail = if (short.isNotEmpty()) " ($short)" else ""
            "Cloud voice auth rejected$detail. Dobara Retry dabao — $offlineNote"
        }
    }

    /**
     * Synthesizes all missing story dialogue lines locally onto the device using the phone's
     * distinct 3-character TTS cast (Narrator, Explorer, Guardian). Works 100% offline on
     * USB-installed Debug APKs with zero App Check / Play Console requirement.
     */
    private suspend fun saveOfflineVoicePack(distinct: List<DialogueLine>, total: Int) {
        val missing = distinct.filter { !isLineSavedLocally(it) }
        var savedCount = distinct.count { isLineSavedLocally(it) }
        if (missing.isEmpty()) {
            _voicePackState.value = VoicePackState(
                totalCount = total,
                downloadedCount = total,
                isDownloading = false,
                statusMessage = "All $total offline voices ready! (3 distinct character voices)",
                lastError = null
            )
            return
        }

        _voicePackState.value = VoicePackState(
            totalCount = total,
            downloadedCount = savedCount,
            isDownloading = true,
            statusMessage = "Preparing offline voice engine...",
            lastError = null
        )

        if (!offlineFallback.awaitReady(timeoutMs = 7_000L)) {
            _voicePackState.value = VoicePackState(
                totalCount = total,
                downloadedCount = savedCount,
                isDownloading = false,
                statusMessage = "Phone TTS engine unavailable. Settings > Text-to-speech check karo.",
                lastError = "TTS unavailable"
            )
            return
        }

        var failed = 0
        for (line in missing) {
            currentCoroutineContext().ensureActive()
            val speakerLabel = when (line.speaker) {
                SpeakerRole.NARRATOR -> "Narrator"
                SpeakerRole.EXPLORER -> "Explorer"
                else -> "Guardian"
            }
            val target = offlineCacheFileFor(line)
            val ok = offlineFallback.synthesizeToFile(line, target, timeoutMs = 10_000L)
            if (ok) {
                savedCount++
                _voicePackState.value = VoicePackState(
                    totalCount = total,
                    downloadedCount = savedCount,
                    isDownloading = true,
                    statusMessage = "Saving offline $speakerLabel ($savedCount/$total)...",
                    lastError = null
                )
            } else {
                failed++
                Log.w(TAG, "Offline synthesize failed for $speakerLabel (${target.name})")
            }
        }

        val finalMsg = when {
            savedCount >= total -> "All $total offline voices ready! (3 distinct character voices)"
            offlineFallback.isMediaVolumeMuted() -> "$savedCount/$total offline saved. Media volume muted hai!"
            else -> "$savedCount/$total offline voices saved ($failed skipped). Retry dabao."
        }
        _voicePackState.value = VoicePackState(
            totalCount = total,
            downloadedCount = savedCount,
            isDownloading = false,
            statusMessage = finalMsg,
            lastError = if (failed > 0 && savedCount < total) "$failed clips failed" else null
        )
    }

    /**
     * Downloads all missing humanized Hinglish cutscene clips (Aoede Narrator, Puck Explorer,
     * Charon Guardians) using 4 concurrent workers when cloud auth is available. If offline
     * or running on a USB-installed Debug APK where App Check blocks cloud TTS, seamlessly
     * saves all remaining clips locally using the phone's 3 distinct character voices!
     */
    fun downloadAllStoryVoices(lines: List<DialogueLine>) {
        if (lines.isEmpty()) return
        if (activeDownloadJob?.isActive == true) return

        val distinct = lines.distinctBy { cacheFileFor(it).name }
        val total = distinct.size

        // Reset cooldowns and cancel slow background prefetch.
        cloudCooldownUntilMs = 0L
        lastPrefetchBackoffUntilMs = 0L
        adaptiveBackoffUntilMs.set(0L)
        activePrefetchJob?.cancel()
        activePrefetchJob = null

        val shouldUseDeviceOfflineDirectly = !isOnline() ||
            (BuildConfig.DEBUG && !hasDebugTokenConfigured(appContext))

        activeDownloadJob = scope.launch {
            val initialCloud = distinct.count { isValidWavFile(cacheFileFor(it)) }
            val initialSaved = distinct.count { isLineSavedLocally(it) }
            if (initialSaved >= total) {
                _voicePackState.value = VoicePackState(
                    totalCount = total,
                    downloadedCount = total,
                    isDownloading = false,
                    statusMessage = if (initialCloud >= total) {
                        "All $total Studio voices already ready offline!"
                    } else {
                        "All $total offline voices ready! (3 distinct character voices)"
                    },
                    lastError = null
                )
                return@launch
            }

            if (shouldUseDeviceOfflineDirectly) {
                saveOfflineVoicePack(distinct, total)
                return@launch
            }

            val missing = distinct.filter { !isLineSavedLocally(it) }

            // Pre-warm App Check token quietly when debug token exists so all 4 workers succeed immediately.
            val downloaded = AtomicInteger(initialSaved)
            val failedCount = AtomicInteger(0)
            val consecutiveAuthFails = AtomicInteger(0)
            val abortRequested = AtomicBoolean(false)
            val hardAuthError = AtomicReference<String?>(null)
            val wentOffline = AtomicBoolean(false)
            val tokenRefreshedOnce = AtomicBoolean(false)

            _voicePackState.value = VoicePackState(
                totalCount = total,
                downloadedCount = initialSaved,
                isDownloading = true,
                statusMessage = "Fast downloading (${DOWNLOAD_CONCURRENCY}x)... $initialSaved/$total saved",
                lastError = null
            )

            // Queue all missing lines into a shared channel drained concurrently by 4 workers.
            val queue = Channel<DialogueLine>(Channel.UNLIMITED)
            missing.forEach { queue.trySend(it) }
            queue.close()

            coroutineScope {
                val workerCount = DOWNLOAD_CONCURRENCY.coerceAtMost(missing.size)
                (1..workerCount).map {
                    async(Dispatchers.IO) {
                        for (line in queue) {
                            currentCoroutineContext().ensureActive()
                            if (abortRequested.get()) break
                            if (!isOnline()) {
                                wentOffline.set(true)
                                abortRequested.set(true)
                                break
                            }

                            // Pause briefly only if the server previously signaled rate limiting (429/503).
                            val waitMs = adaptiveBackoffUntilMs.get() - System.currentTimeMillis()
                            if (waitMs > 0) delay(waitMs)

                            // Yield briefly if a live cutscene preview is speaking right now.
                            while (activeSpeakCount.get() > 0 && !abortRequested.get()) {
                                currentCoroutineContext().ensureActive()
                                delay(150L)
                            }
                            if (abortRequested.get()) break

                            val speakerLabel = when (line.speaker) {
                                SpeakerRole.NARRATOR -> "Narrator"
                                SpeakerRole.EXPLORER -> "Explorer"
                                else -> "Guardian"
                            }

                            var attemptError: Throwable? = null
                            var savedFile = runCatching {
                                getOrSynthesizeWav(
                                    line = line,
                                    forceFresh = false,
                                    timeoutMs = DOWNLOAD_TIMEOUT_MS,
                                    allowRetry = true
                                )
                            }.onFailure { err ->
                                if (err is CancellationException) throw err
                                attemptError = err
                            }.getOrNull()

                            // If we hit an auth/403 error, force-refresh App Check once and retry this clip
                            // before counting it as a genuine hard failure.
                            if (savedFile == null && attemptError != null && isHardAuthOrConfigError(attemptError!!)) {
                                if (tokenRefreshedOnce.compareAndSet(false, true)) {
                                    Log.w(TAG, "Refreshing App Check token after auth error: ${attemptError!!.message}")
                                    val refreshed = refreshAppCheckTokenOnce()
                                    if (refreshed) {
                                        attemptError = null
                                        savedFile = runCatching {
                                            getOrSynthesizeWav(
                                                line = line,
                                                forceFresh = false,
                                                timeoutMs = DOWNLOAD_TIMEOUT_MS,
                                                allowRetry = false
                                            )
                                        }.onFailure { err ->
                                            if (err is CancellationException) throw err
                                            attemptError = err
                                        }.getOrNull()
                                    }
                                }
                            }

                            if (savedFile != null && isValidWavFile(savedFile)) {
                                consecutiveAuthFails.set(0)
                                val count = downloaded.incrementAndGet()
                                _voicePackState.value = VoicePackState(
                                    totalCount = total,
                                    downloadedCount = count,
                                    isDownloading = true,
                                    statusMessage = "Fast downloading (${DOWNLOAD_CONCURRENCY}x)... $count/$total ($speakerLabel)",
                                    lastError = null
                                )
                            } else {
                                val err = attemptError
                                if (err != null && isHardAuthOrConfigError(err)) {
                                    val streak = consecutiveAuthFails.incrementAndGet()
                                    Log.w(TAG, "Auth failure #$streak for $speakerLabel: ${err.message}")
                                    if (streak >= HARD_AUTH_FAIL_THRESHOLD) {
                                        hardAuthError.compareAndSet(null, err.message ?: "App Check / HTTP 403")
                                        cloudCooldownUntilMs = System.currentTimeMillis() + CLOUD_AUTH_COOLDOWN_MS
                                        abortRequested.set(true)
                                        break
                                    }
                                } else {
                                    failedCount.incrementAndGet()
                                    val msg = err?.message.orEmpty().lowercase()
                                    if (err is QuotaExceededException || "429" in msg || "quota" in msg || "resource" in msg) {
                                        // Shared brief cooldown only when server actually asks us to slow down.
                                        adaptiveBackoffUntilMs.updateAndGet { prev ->
                                            maxOf(prev, System.currentTimeMillis() + RATE_LIMIT_BACKOFF_MS)
                                        }
                                    }
                                    Log.w(TAG, "Voice clip failed ($speakerLabel): ${err?.message}")
                                }
                            }
                        }
                    }
                }.awaitAll()
            }

            val finalSaved = downloaded.get()
            val finalFailed = failedCount.get()
            val authMsg = hardAuthError.get()
            when {
                wentOffline.get() -> {
                    // Seamless fallback: finish saving remaining lines locally on device!
                    saveOfflineVoicePack(distinct, total)
                }
                authMsg != null -> {
                    // Cloud auth blocked (e.g. App Check on sideloaded Debug APK): automatically
                    // save the complete 3-character offline voice pack instead of failing!
                    Log.w(TAG, "Switching to on-device offline voice pack after auth error: $authMsg")
                    saveOfflineVoicePack(distinct, total)
                }
                finalSaved >= total -> {
                    _voicePackState.value = VoicePackState(
                        totalCount = total,
                        downloadedCount = finalSaved,
                        isDownloading = false,
                        statusMessage = "All $total Studio humanized voices ready for offline play!",
                        lastError = null
                    )
                }
                offlineFallback.isMediaVolumeMuted() -> {
                    _voicePackState.value = VoicePackState(
                        totalCount = total,
                        downloadedCount = finalSaved,
                        isDownloading = false,
                        statusMessage = "$finalSaved/$total saved. Media volume muted hai!",
                        lastError = null
                    )
                }
                else -> {
                    _voicePackState.value = VoicePackState(
                        totalCount = total,
                        downloadedCount = finalSaved,
                        isDownloading = false,
                        statusMessage = "$finalSaved/$total saved ($finalFailed failed). Retry se baki download karo.",
                        lastError = if (finalFailed > 0) "$finalFailed clips failed" else null
                    )
                }
            }
        }
    }

    fun cancelVoicePackDownload() {
        activeDownloadJob?.cancel()
        activeDownloadJob = null
        val cur = _voicePackState.value
        _voicePackState.value = cur.copy(
            isDownloading = false,
            statusMessage = "Download paused (${cur.downloadedCount}/${cur.totalCount} saved)."
        )
    }

    /**
     * Plays a quick character preview cycling through Narrator (Aoede), Explorer (Puck),
     * and Guardian (Charon) so the player can verify audio & distinct voices immediately.
     */
    fun playVoicePreview(lines: List<DialogueLine>) {
        if (lines.isEmpty()) return
        val narratorSample = lines.firstOrNull { it.speaker == SpeakerRole.NARRATOR }
        val explorerSample = lines.firstOrNull { it.speaker == SpeakerRole.EXPLORER }
        val guardianSample = lines.firstOrNull {
            it.speaker != SpeakerRole.NARRATOR && it.speaker != SpeakerRole.EXPLORER
        }
        val samples = listOfNotNull(narratorSample, explorerSample, guardianSample)
        if (samples.isEmpty()) return
        val chosen = samples[previewIndex % samples.size]
        previewIndex++

        if (offlineFallback.isMediaVolumeMuted()) {
            _voicePackState.value = _voicePackState.value.copy(
                statusMessage = "Phone media volume 0 hai — side button se volume badhao!"
            )
        } else {
            val source = if (isValidWavFile(cacheFileFor(chosen))) "Studio" else "Offline Cast"
            val label = when (chosen.speaker) {
                SpeakerRole.NARRATOR -> "Narrator ($source)"
                SpeakerRole.EXPLORER -> "Explorer ($source)"
                else -> "Guardian ($source)"
            }
            _voicePackState.value = _voicePackState.value.copy(
                statusMessage = "Testing $label..."
            )
        }

        speak(chosen, sessionId = PREVIEW_SESSION_ID) {
            val cur = _voicePackState.value
            if (!cur.isDownloading) {
                refreshVoicePackStatus(lines)
            }
        }
    }

    /**
     * Gently warms cache one clip at a time in the background. Immediately preempted whenever
     * live playback needs to fetch an uncached line so prefetch NEVER blocks or silences scenes.
     */
    fun prefetchLines(lines: List<DialogueLine>) {
        if (lines.isEmpty()) return
        // Merge uncached lines so interrupted prefetch can quietly resume once the active line starts playing
        val merged = (pendingPrefetchLines + lines)
            .distinctBy { cacheFileFor(it).name }
            .filter { !isValidWavFile(cacheFileFor(it)) }
        pendingPrefetchLines = merged
        if (!isOnline() || isCloudTemporarilyPaused() || merged.isEmpty()) return
        if (activeDownloadJob?.isActive == true) return
        launchPrefetchLoop()
    }

    private fun launchPrefetchLoop() {
        if (!isOnline() || isCloudTemporarilyPaused()) return
        val pending = pendingPrefetchLines
            .filter { line ->
                val file = cacheFileFor(line)
                !isValidWavFile(file) && queuedPrefetchKeys.add(file.name)
            }
        if (pending.isEmpty()) return

        // Avoid stacking overlapping background prefetch loops
        val previous = activePrefetchJob
        if (previous != null && previous.isActive) return

        activePrefetchJob = scope.launch {
            try {
                for (line in pending) {
                    currentCoroutineContext().ensureActive()
                    if (isCloudTemporarilyPaused() || !isOnline()) break
                    val file = cacheFileFor(line)
                    if (isValidWavFile(file)) {
                        queuedPrefetchKeys.remove(file.name)
                        continue
                    }

                    // Yield whenever a live line is actively synthesizing
                    while (activeSpeakCount.get() > 0) {
                        currentCoroutineContext().ensureActive()
                        delay(250L)
                    }

                    val waitMs = lastPrefetchBackoffUntilMs - System.currentTimeMillis()
                    if (waitMs > 0) delay(waitMs)

                    try {
                        val saved = runCatching {
                            getOrSynthesizeWav(line, forceFresh = false, timeoutMs = PREFETCH_TIMEOUT_MS, allowRetry = false)
                        }.onFailure {
                            if (it is CancellationException) throw it
                            if (isHardAuthOrConfigError(it)) {
                                cloudCooldownUntilMs = System.currentTimeMillis() + CLOUD_AUTH_COOLDOWN_MS
                                Log.e(TAG, "Cloud TTS auth/config rejected (${it.message}); pausing cloud attempts briefly.")
                            } else {
                                Log.w(TAG, "Prefetch skipped for ${file.name}: ${it.message}")
                                lastPrefetchBackoffUntilMs = System.currentTimeMillis() + PREFETCH_FAILURE_GAP_MS
                            }
                        }.getOrNull()
                        if (saved != null) {
                            delay(PREFETCH_GAP_MS)
                        }
                    } finally {
                        queuedPrefetchKeys.remove(file.name)
                    }
                }
            } finally {
                pending.forEach { queuedPrefetchKeys.remove(cacheFileFor(it).name) }
            }
        }
    }

    fun speak(line: DialogueLine, sessionId: String, onLineFinished: (() -> Unit)? = null) {
        val text = line.spokenHindi.ifBlank { line.text }.trim()
        if (text.isEmpty()) {
            onLineFinished?.let { mainHandler.post(it) }
            return
        }

        stopPlaybackOnly()
        offlineFallback.stop()

        val target = cacheFileFor(line)
        val reqKey = "${sessionId}::${target.name}::${System.nanoTime()}"
        activeSessionId = sessionId
        activeRequestKey = reqKey
        val notified = AtomicBoolean(false)
        fun notifyFinishedOnce() {
            if (onLineFinished != null && activeRequestKey == reqKey && activeSessionId == sessionId &&
                notified.compareAndSet(false, true)
            ) {
                mainHandler.post(onLineFinished)
            }
        }

        activeSpeakJob = scope.launch {
            var evictedCorrupt = false
            try {
                // Step 1: Play Studio cloud WAV if cached (works 100% offline!)
                if (isValidWavFile(target)) {
                    val started = playAudioFile(target, sessionId, reqKey, ::notifyFinishedOnce)
                    if (started) {
                        Log.d(TAG, "Played cached Studio Hinglish clip: ${target.name}")
                        return@launch
                    }
                    Log.w(TAG, "Evicting unreadable cached clip: ${target.name}")
                    runCatching { target.delete() }
                    evictedCorrupt = true
                } else if (target.exists()) {
                    Log.w(TAG, "Evicting invalid WAV header file: ${target.name}")
                    runCatching { target.delete() }
                    evictedCorrupt = true
                }

                // Step 1b: Play pre-saved on-device offline cast clip instantly via AudioTrack/MediaPlayer
                val offlineFile = offlineCacheFileFor(line)
                if (isValidOfflineAudioFile(offlineFile)) {
                    val started = playAudioFile(offlineFile, sessionId, reqKey, ::notifyFinishedOnce)
                    if (started) {
                        Log.d(TAG, "Played saved offline cast clip: ${offlineFile.name}")
                        return@launch
                    }
                    Log.w(TAG, "Evicting unreadable offline clip: ${offlineFile.name}")
                    runCatching { offlineFile.delete() }
                }

                // Step 2: Fetch fresh Gemini Hinglish audio if online and cloud cooldown has passed
                if (isOnline() && !isCloudTemporarilyPaused()) {
                    // Preempt background prefetch so the active scene never blocks on another line!
                    activePrefetchJob?.cancel()
                    activePrefetchJob = null

                    var holdingSpeakSlot = true
                    activeSpeakCount.incrementAndGet()
                    try {
                        val wav = getOrSynthesizeWav(
                            line = line,
                            forceFresh = evictedCorrupt,
                            timeoutMs = ACTIVE_TIMEOUT_MS,
                            allowRetry = false
                        )
                        if (activeRequestKey != reqKey || activeSessionId != sessionId) return@launch
                        if (wav != null && isValidWavFile(wav)) {
                            if (holdingSpeakSlot) {
                                holdingSpeakSlot = false
                                activeSpeakCount.decrementAndGet()
                            }
                            launchPrefetchLoop()
                            val started = playAudioFile(wav, sessionId, reqKey, ::notifyFinishedOnce)
                            if (started) {
                                Log.d(TAG, "Played Gemini Hinglish clip: ${wav.name}")
                                return@launch
                            }
                            Log.w(TAG, "Fresh clip failed playback; evicting ${wav.name}")
                            runCatching { wav.delete() }
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        if (isHardAuthOrConfigError(e)) {
                            cloudCooldownUntilMs = System.currentTimeMillis() + CLOUD_AUTH_COOLDOWN_MS
                            Log.e(TAG, "Cloud TTS auth/config error (${e.message}); switching to offline cast for this session.")
                        } else {
                            Log.w(TAG, "Cloud TTS failed for ${target.name}: ${e.message}")
                        }
                    } finally {
                        if (holdingSpeakSlot) {
                            holdingSpeakSlot = false
                            activeSpeakCount.decrementAndGet()
                        }
                        launchPrefetchLoop()
                    }
                }

                // Step 3: Always-audible distinct offline voices so NO scene is ever silent
                if (activeRequestKey == reqKey && activeSessionId == sessionId) {
                    Log.w(TAG, "Using offline TTS fallback for ${target.name} (online=${isOnline()}, paused=${isCloudTemporarilyPaused()})")
                    offlineFallback.speak(line) { notifyFinishedOnce() }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Voice speak error (${e.message}); falling back to offline TTS", e)
                if (activeRequestKey == reqKey && activeSessionId == sessionId) {
                    offlineFallback.speak(line) { notifyFinishedOnce() }
                }
            }
        }
    }

    private suspend fun getOrSynthesizeWav(
        line: DialogueLine,
        forceFresh: Boolean,
        timeoutMs: Long,
        allowRetry: Boolean
    ): File? {
        val target = cacheFileFor(line)
        if (!forceFresh && isValidWavFile(target)) return target

        val lock = inFlight.getOrPut(target.name) { Mutex() }
        return lock.withLock {
            if (!forceFresh && isValidWavFile(target)) return@withLock target

            val voiceName = voiceNameFor(line.speaker)
            val text = line.spokenHindi.ifBlank { line.text }.trim()
            val prompt = if (useSpeechMetadata) {
                content {
                    text(text = text, speechMetadata = SpeechMetadata(style = styleFor(line)))
                }
            } else {
                content { text(text) }
            }

            val payload = generateAudio(voiceName, text, prompt, timeoutMs, allowRetry) ?: return@withLock null
            val wavBytes = ensurePlayableWavBytes(payload.bytes, payload.mimeType)
            if (wavBytes.size <= 100) {
                Log.w(TAG, "Generated audio too small (${wavBytes.size} bytes)")
                return@withLock null
            }

            val tmp = File(cacheDir, "${target.name}.${System.nanoTime()}.tmp")
            tmp.writeBytes(wavBytes)
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            if (isValidWavFile(target)) target else {
                runCatching { target.delete() }
                null
            }
        }
    }

    private data class AudioPayload(val bytes: ByteArray, val mimeType: String)

    private fun extractAudioPayload(parts: List<com.google.firebase.ai.type.Part>): AudioPayload? {
        val inline = parts.filterIsInstance<InlineDataPart>().firstOrNull { part ->
            part.mimeType.startsWith("audio/", ignoreCase = true) && part.inlineData.size > 44
        } ?: parts.filterIsInstance<InlineDataPart>().firstOrNull { it.inlineData.size > 44 }
        return inline?.let { AudioPayload(it.inlineData, it.mimeType) }
    }

    private suspend fun generateAudio(
        voiceName: String,
        plainText: String,
        prompt: Content,
        timeoutMs: Long,
        allowRetry: Boolean
    ): AudioPayload? {
        val model = modelFor(voiceName)
        var lastError: Exception? = null
        var activePrompt = prompt
        var triedPlainFallback = !useSpeechMetadata
        val maxAttempts = if (allowRetry) 2 else 1

        for (attempt in 1..maxAttempts) {
            currentCoroutineContext().ensureActive()
            try {
                val response = withTimeout(timeoutMs) { model.generateContent(activePrompt) }
                val payload = extractAudioPayload(response.candidates.firstOrNull()?.content?.parts.orEmpty())
                if (payload != null) return payload
                Log.w(TAG, "TTS attempt $attempt returned empty audio payload")
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                lastError = e
                Log.w(TAG, "TTS attempt $attempt timed out after ${timeoutMs}ms")
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                lastError = e
                val msg = e.message.orEmpty().lowercase()
                if (!triedPlainFallback && ("400" in msg || "metadata" in msg || "invalid" in msg) && !isHardAuthOrConfigError(e)) {
                    // Remember SpeechMetadata rejection for the rest of the session so remaining clips
                    // never waste an extra failed round-trip!
                    Log.w(TAG, "Disabling SpeechMetadata after 400; retrying plain text for voice=$voiceName")
                    useSpeechMetadata = false
                    triedPlainFallback = true
                    activePrompt = content { text(plainText) }
                    continue
                }
                if (!isTransientAiFailure(e)) {
                    throw e
                }
                Log.w(TAG, "TTS attempt $attempt hit transient error: ${e.message}")
            }

            if (attempt < maxAttempts) {
                delay(RETRY_BACKOFF_MS)
            }
        }

        if (lastError != null) throw lastError
        return null
    }

    private fun isHardAuthOrConfigError(e: Throwable): Boolean {
        val msg = e.message.orEmpty().lowercase()
        return HARD_AUTH_CODE_REGEX.containsMatchIn(msg) ||
            "app check" in msg ||
            "unauthenticated" in msg ||
            "permission_denied" in msg ||
            "permission denied" in msg ||
            "invalid api key" in msg ||
            "api key not valid" in msg
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (isHardAuthOrConfigError(e)) return false
        val msg = e.message.orEmpty().lowercase()
        if (NON_TRANSIENT_REGEX.containsMatchIn(msg)) return false
        if (e is ServerException) {
            return TRANSIENT_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return TRANSIENT_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
    }

    /**
     * Plays standard 16-bit PCM WAV directly via `AudioTrack` (identical rock-solid path to
     * `AudioManager` across all real Android devices), falling back to `MediaPlayer` only for
     * compressed audio codecs.
     */
    private suspend fun playAudioFile(
        file: File,
        sessionId: String,
        reqKey: String,
        onFinished: () -> Unit
    ): Boolean {
        if (activeRequestKey != reqKey || activeSessionId != sessionId) return false
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return false
        val wavInfo = parsePcmWav(bytes)
        return if (wavInfo != null) {
            playPcmWithAudioTrack(bytes, wavInfo, sessionId, reqKey, onFinished)
        } else {
            playWithMediaPlayer(file, sessionId, reqKey, onFinished)
        }
    }

    private suspend fun playPcmWithAudioTrack(
        bytes: ByteArray,
        wav: WavInfo,
        sessionId: String,
        reqKey: String,
        onFinished: () -> Unit
    ): Boolean {
        val channelMask = if (wav.channels == 2) AudioFormat.CHANNEL_OUT_STEREO else AudioFormat.CHANNEL_OUT_MONO
        val minBuf = AudioTrack.getMinBufferSize(wav.sampleRate, channelMask, AudioFormat.ENCODING_PCM_16BIT)
            .coerceAtLeast(4096)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(wav.sampleRate)
                        .setChannelMask(channelMask)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(minBuf * 2)
                .build()
        }.getOrElse {
            Log.w(TAG, "AudioTrack creation failed", it)
            return false
        }

        synchronized(playerLock) {
            if (activeRequestKey != reqKey || activeSessionId != sessionId) {
                runCatching { track.release() }
                return false
            }
            releasePlayersLocked()
            activeAudioTrack = track
        }

        val startedOk = runCatching {
            track.setVolume(1.0f)
            track.play()
        }.isSuccess
        if (!startedOk) {
            synchronized(playerLock) {
                runCatching { track.release() }
                if (activeAudioTrack === track) activeAudioTrack = null
            }
            return false
        }

        // Stream PCM chunks on this IO coroutine so stopping is instantaneous
        var offset = wav.dataOffset
        val end = (wav.dataOffset + wav.dataLength).coerceAtMost(bytes.size)
        val bytesPerFrame = (wav.channels * (wav.bitsPerSample / 8)).coerceAtLeast(2)
        val totalFrames = (end - wav.dataOffset) / bytesPerFrame
        val chunkSize = 4096
        var finishedNaturally = false
        try {
            while (offset < end && currentCoroutineContext().isActive &&
                activeRequestKey == reqKey && activeSessionId == sessionId
            ) {
                val len = (end - offset).coerceAtMost(chunkSize)
                val written = runCatching { track.write(bytes, offset, len) }.getOrDefault(-1)
                if (written < 0) {
                    Log.w(TAG, "AudioTrack write error=$written")
                    break
                }
                offset += if (written > 0) written else len
            }
            finishedNaturally = offset >= end && currentCoroutineContext().isActive &&
                activeRequestKey == reqKey && activeSessionId == sessionId
            if (finishedNaturally) {
                runCatching { track.stop() }
                // Wait for the hardware audio buffer to finish draining so the last words NEVER clip!
                val maxWaitMs = ((totalFrames.toLong() * 1000L) / wav.sampleRate.coerceAtLeast(8000)).coerceIn(300L, 4500L)
                val deadline = System.currentTimeMillis() + maxWaitMs
                while (currentCoroutineContext().isActive &&
                    activeRequestKey == reqKey && activeSessionId == sessionId &&
                    System.currentTimeMillis() < deadline
                ) {
                    val head = runCatching { track.playbackHeadPosition }.getOrDefault(totalFrames)
                    if (head >= totalFrames - 64) break
                    delay(45L)
                }
                delay(180L)
                onFinished()
            }
        } finally {
            synchronized(playerLock) {
                if (!finishedNaturally) {
                    runCatching { track.pause() }
                    runCatching { track.flush() }
                    runCatching { track.stop() }
                }
                runCatching { track.release() }
                if (activeAudioTrack === track) activeAudioTrack = null
            }
        }
        return true
    }

    private fun playWithMediaPlayer(
        file: File,
        sessionId: String,
        reqKey: String,
        onFinished: () -> Unit
    ): Boolean {
        if (activeRequestKey != reqKey || activeSessionId != sessionId) return false
        return synchronized(playerLock) {
            if (activeRequestKey != reqKey || activeSessionId != sessionId) return@synchronized false
            releasePlayersLocked()
            runCatching {
                val player = MediaPlayer()
                try {
                    player.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    // Keep FileInputStream open across prepare() for older/OEM Android devices
                    FileInputStream(file).use { fis ->
                        player.setDataSource(fis.fd)
                        player.setVolume(1.0f, 1.0f)
                        player.setOnCompletionListener { mp ->
                            synchronized(playerLock) {
                                runCatching { mp.release() }
                                if (mediaPlayer === mp) mediaPlayer = null
                            }
                            onFinished()
                        }
                        player.setOnErrorListener { mp, what, extra ->
                            Log.w(TAG, "MediaPlayer error what=$what extra=$extra on ${file.name}")
                            synchronized(playerLock) {
                                runCatching { mp.release() }
                                if (mediaPlayer === mp) mediaPlayer = null
                            }
                            onFinished()
                            true
                        }
                        player.prepare()
                    }
                    if (activeRequestKey != reqKey || activeSessionId != sessionId) {
                        player.release()
                        return@synchronized false
                    }
                    player.start()
                    mediaPlayer = player
                    true
                } catch (ex: Exception) {
                    runCatching { player.release() }
                    throw ex
                }
            }.getOrElse {
                Log.w(TAG, "MediaPlayer failed for ${file.name}", it)
                false
            }
        }
    }

    private fun stopPlaybackOnly() {
        activeRequestKey = null
        activeSpeakJob?.cancel()
        activeSpeakJob = null
        synchronized(playerLock) {
            releasePlayersLocked()
        }
    }

    private fun releasePlayersLocked() {
        val tr = activeAudioTrack
        activeAudioTrack = null
        if (tr != null) {
            runCatching { tr.pause() }
            runCatching { tr.flush() }
            runCatching { tr.stop() }
            runCatching { tr.release() }
        }
        val mp = mediaPlayer
        mediaPlayer = null
        if (mp != null) {
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
    }

    fun stop(sessionId: String? = null) {
        if (sessionId != null && activeSessionId != null && activeSessionId != sessionId) {
            return
        }
        activeSessionId = null
        stopPlaybackOnly()
        offlineFallback.stop()
    }

    fun release() {
        activeDownloadJob?.cancel()
        activeDownloadJob = null
        activePrefetchJob?.cancel()
        activePrefetchJob = null
        stop(sessionId = null)
        scope.cancel()
    }

    companion object {
        private const val TAG = "GeminiHinglishVoice"
        private const val PREVIEW_SESSION_ID = "voice_pack_preview"
        private const val CACHE_VERSION = "v3_hinglish_cast"
        private const val PRIMARY_TTS_MODEL = "gemini-3.1-flash-tts-preview"
        private const val ACTIVE_TIMEOUT_MS = 7_500L
        private const val PREFETCH_TIMEOUT_MS = 14_000L
        private const val DOWNLOAD_TIMEOUT_MS = 15_000L
        private const val DOWNLOAD_CONCURRENCY = 4
        private const val HARD_AUTH_FAIL_THRESHOLD = 2
        private const val RATE_LIMIT_BACKOFF_MS = 1_500L
        private const val PREFETCH_GAP_MS = 1_200L
        private const val PREFETCH_FAILURE_GAP_MS = 2_500L
        private const val RETRY_BACKOFF_MS = 500L
        private const val CLOUD_AUTH_COOLDOWN_MS = 45_000L

        private val HARD_AUTH_CODE_REGEX = Regex("\\b(?:401|403)\\b")
        private val TRANSIENT_REGEX = Regex("\\b(?:429|500|503|504)\\b")
        private val NON_TRANSIENT_REGEX = Regex("\\b(?:400|401|403|404)\\b")
        private val TRANSIENT_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded",
            "connection reset",
            "socket timeout",
            "try again"
        )
    }
}
