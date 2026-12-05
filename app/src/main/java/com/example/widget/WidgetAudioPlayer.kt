package com.example.widget

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import com.example.data.SettingsStorage
import com.example.model.GeminiTtsVoice
import com.example.tts.SystemVoiceSelector
import java.io.File
import java.security.MessageDigest

/**
 * 桌面小部件专用极轻离线发音器（零常驻服务、零额外权限）：
 * - 优先查找 APK 内置 1,123 条离线真人语音包（assets/audio/b_<32hex>.m4a）
 * - 其次查找本地已缓存的 Gemini 大模型真人音频（filesDir/tts_audio_cache/gm_<32hex>.wav）
 * - 播完或二次点击即刻释放 MediaPlayer 与 AudioFocus；若本地无离线音频返回 false 交由上层平滑跳转 App
 */
internal object WidgetAudioPlayer {

    private const val BUNDLED_DIR = "audio"
    private const val CACHE_DIR = "tts_audio_cache"
    private const val IMPORTED_PACK_DIR = "imported_audio_pack"

    private val lock = Any()
    private var activePlayer: MediaPlayer? = null
    private var activeText: String? = null
    private var focusRequest: AudioFocusRequest? = null
    private var audioManager: AudioManager? = null

    fun bundledAssetHash(rawText: String): String {
        val normalized = SystemVoiceSelector.preprocessForNaturalProsody(rawText)
        return sha256("bundled|$normalized")
    }

    fun findImportedAudioFile(context: Context, rawText: String): File? {
        val hash = bundledAssetHash(rawText)
        val dir = File(context.applicationContext.filesDir, IMPORTED_PACK_DIR)
        if (!dir.exists()) return null
        val extensions = listOf("m4a", "ogg", "mp3", "wav")
        for (ext in extensions) {
            val file = File(dir, "b_$hash.$ext")
            if (file.exists() && file.isFile && file.length() > 128L) {
                return file
            }
        }
        return null
    }

    fun findBundledAssetPath(context: Context, rawText: String): String? {
        val hash = bundledAssetHash(rawText)
        val extensions = listOf("m4a", "ogg", "mp3", "wav")
        for (ext in extensions) {
            val candidate = "$BUNDLED_DIR/b_$hash.$ext"
            val exists = runCatching {
                context.applicationContext.assets.openFd(candidate).use { true }
            }.getOrElse {
                runCatching {
                    context.applicationContext.assets.open(candidate).use { true }
                }.getOrDefault(false)
            }
            if (exists) return candidate
        }
        return null
    }

    fun findCachedGeminiFile(
        context: Context,
        rawText: String,
        preferredVoice: GeminiTtsVoice,
    ): File? {
        val normalized = SystemVoiceSelector.preprocessForNaturalProsody(rawText)
        val cacheDir = File(context.applicationContext.filesDir, CACHE_DIR)
        if (!cacheDir.exists()) return null

        val voicesToCheck = listOf(preferredVoice) + GeminiTtsVoice.entries.filter { it != preferredVoice }
        for (voice in voicesToCheck) {
            val hash = sha256("gemini|${voice.voiceName}|$normalized")
            val file = File(cacheDir, "gm_$hash.wav")
            if (file.exists() && file.isFile && file.length() > 256L) {
                return file
            }
        }
        return null
    }

    /**
     * 尝试播放本地离线真人日语词条发音。
     * @return true 表示已开始播放或已点击停止；false 表示本地无该词条的离线音频文件。
     */
    fun playOfflineOrStop(context: Context, rawText: String): Boolean {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return false
        val appContext = context.applicationContext

        synchronized(lock) {
            if (activeText == trimmed && activePlayer != null) {
                releaseLocked()
                return true
            }
            releaseLocked()
        }

        val settings = SettingsStorage(appContext).load()
        val speechRate = settings.ttsSpeechSpeed.rate.coerceIn(0.6f, 1.4f)
        val importedFile = findImportedAudioFile(appContext, trimmed)
        val bundledPath = if (importedFile == null) findBundledAssetPath(appContext, trimmed) else null
        val cachedFile = importedFile ?: if (bundledPath == null) {
            findCachedGeminiFile(appContext, trimmed, settings.geminiTtsVoice)
        } else {
            null
        }
        if (bundledPath == null && cachedFile == null) {
            return false
        }

        return runCatching {
            val manager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()

            val player = MediaPlayer().apply {
                setAudioAttributes(attrs)
                if (bundledPath != null) {
                    val afd = runCatching { appContext.assets.openFd(bundledPath) }.getOrNull()
                    if (afd != null) {
                        afd.use { descriptor ->
                            setDataSource(descriptor.fileDescriptor, descriptor.startOffset, descriptor.length)
                        }
                    } else {
                        val temp = File(appContext.cacheDir, "widget_tts_tmp.m4a")
                        appContext.assets.open(bundledPath).use { input ->
                            temp.outputStream().use { output -> input.copyTo(output) }
                        }
                        setDataSource(temp.absolutePath)
                    }
                } else if (cachedFile != null) {
                    setDataSource(cachedFile.absolutePath)
                }
                prepare()
                runCatching {
                    playbackParams = PlaybackParams().setSpeed(speechRate)
                }
                setOnCompletionListener {
                    synchronized(lock) { releaseLocked() }
                }
                setOnErrorListener { _, _, _ ->
                    synchronized(lock) { releaseLocked() }
                    true
                }
            }

            requestTransientFocus(manager, attrs)
            synchronized(lock) {
                activePlayer = player
                activeText = trimmed
                audioManager = manager
            }
            player.start()
            true
        }.getOrElse {
            synchronized(lock) { releaseLocked() }
            false
        }
    }

    fun stop() {
        synchronized(lock) { releaseLocked() }
    }

    private fun requestTransientFocus(manager: AudioManager?, attrs: AudioAttributes) {
        if (manager == null) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attrs)
                .build()
            focusRequest = req
            runCatching { manager.requestAudioFocus(req) }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                manager.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
                )
            }
        }
    }

    private fun releaseLocked() {
        activePlayer?.let { player ->
            runCatching {
                if (player.isPlaying) player.stop()
            }
            runCatching { player.release() }
        }
        activePlayer = null
        activeText = null
        val manager = audioManager
        if (manager != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { req -> runCatching { manager.abandonAudioFocusRequest(req) } }
            } else {
                @Suppress("DEPRECATION")
                runCatching { manager.abandonAudioFocus(null) }
            }
        }
        focusRequest = null
        audioManager = null
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.take(16).joinToString("") { "%02x".format(it) }
    }
}
