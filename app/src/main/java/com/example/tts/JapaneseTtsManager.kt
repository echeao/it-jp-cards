package com.example.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class JapaneseTtsManager(
    context: Context,
    private val onStatusMessage: (String) -> Unit,
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var isReady: Boolean = false
    private var isJapaneseAvailable: Boolean = false
    private var pendingUtterance: String? = null
    private var activeUtteranceId: String? = null

    private val _speakingText = MutableStateFlow<String?>(null)
    val speakingText: StateFlow<String?> = _speakingText.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            isReady = false
            isJapaneseAvailable = false
            return
        }
        val engine = tts ?: return
        val langResult = engine.setLanguage(Locale.JAPAN)
        isReady = true
        isJapaneseAvailable =
            langResult != TextToSpeech.LANG_MISSING_DATA &&
                langResult != TextToSpeech.LANG_NOT_SUPPORTED
        engine.setSpeechRate(0.95f)

        engine.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    // speakingText already set synchronously on speak()
                }

                override fun onDone(utteranceId: String?) {
                    if (utteranceId == activeUtteranceId) {
                        _speakingText.value = null
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    if (utteranceId == activeUtteranceId) {
                        _speakingText.value = null
                    }
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    if (utteranceId == activeUtteranceId) {
                        _speakingText.value = null
                    }
                }

                override fun onStop(utteranceId: String?, interrupted: Boolean) {
                    if (utteranceId == activeUtteranceId) {
                        _speakingText.value = null
                    }
                }
            },
        )

        val queued = pendingUtterance
        pendingUtterance = null
        if (!queued.isNullOrBlank()) {
            speakOrToggle(queued)
        }
    }

    fun speakOrToggle(text: String) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return

        if (_speakingText.value == cleaned) {
            stop()
            return
        }

        val engine = tts
        if (engine == null) {
            onStatusMessage("语音朗读引擎不可用")
            return
        }

        if (!isReady) {
            pendingUtterance = cleaned
            return
        }

        if (!isJapaneseAvailable) {
            onStatusMessage("当前设备缺少日语 TTS 语音包，请在系统设置中安装日语语音数据")
            return
        }

        val utteranceId = "jp_tts_${System.nanoTime()}"
        activeUtteranceId = utteranceId
        _speakingText.value = cleaned

        val result = engine.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (result == TextToSpeech.ERROR) {
            _speakingText.value = null
            onStatusMessage("日语朗读启动失败，请重试")
        }
    }

    fun stop() {
        activeUtteranceId = null
        _speakingText.value = null
        tts?.stop()
    }

    fun shutdown() {
        pendingUtterance = null
        activeUtteranceId = null
        _speakingText.value = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        isReady = false
        isJapaneseAvailable = false
    }
}
