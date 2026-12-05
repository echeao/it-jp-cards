package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.CardJsonCodec
import com.example.data.SettingsStorage
import com.example.tts.CloudJapaneseTtsClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * 覆盖归一化工具、WAV PCM 头部封装、云端 TTS 智能分块及密钥备份迁移逻辑的单元测试。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CloudTtsAndCodecTest {

    @Test
    fun `normalizeTermKey trims collapses whitespace and lowercases uniformly`() {
        assertEquals("api gateway", CardJsonCodec.normalizeTermKey("  API   Gateway \n\t "))
        assertEquals("〜に限り", CardJsonCodec.normalizeTermKey(" 〜に限り "))
        assertEquals("", CardJsonCodec.normalizeTermKey("   \t  "))
    }

    @Test
    fun `wrapPcm16MonoToWav builds valid 44-byte RIFF WAVE header`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val client = CloudJapaneseTtsClient(context)
        val pcm = ByteArray(480) { 0x1A }
        val wav = client.wrapPcm16MonoToWav(pcmData = pcm, sampleRate = 24_000)

        assertEquals(44 + pcm.size, wav.size)
        assertEquals("RIFF", String(wav.sliceArray(0..3), Charsets.US_ASCII))
        assertEquals("WAVE", String(wav.sliceArray(8..11), Charsets.US_ASCII))
        assertEquals("fmt ", String(wav.sliceArray(12..15), Charsets.US_ASCII))
        assertEquals("data", String(wav.sliceArray(36..39), Charsets.US_ASCII))

        val header = ByteBuffer.wrap(wav, 0, 44).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(36 + pcm.size, header.getInt(4))
        assertEquals(1.toShort(), header.getShort(20)) // PCM 格式码
        assertEquals(1.toShort(), header.getShort(22)) // 单声道
        assertEquals(24_000, header.getInt(24)) // 采样率
        assertEquals(pcm.size, header.getInt(40)) // data 块长度
    }

    @Test
    fun `splitForGoogleFreeTts splits long text cleanly at Japanese punctuation`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val client = CloudJapaneseTtsClient(context)
        val text = "仕様書の前提条件を確認し、影響範囲を洗い出します。本番環境への反映前には、必ずステージング環境で回帰テストを実施してください。"
        val chunks = client.splitForGoogleFreeTts(text, maxChunkChars = 35)

        assertTrue("长文本应被拆分为多段", chunks.size >= 2)
        assertTrue("每段均不应超过最大长度限制", chunks.all { it.length <= 35 })
        assertTrue("首段应在句号或顿号处自然断开", chunks.first().endsWith("。") || chunks.first().endsWith("、"))
    }

    @Test
    fun `settingsStorage migrates legacy api key to isolated secret prefs`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val legacyPrefs = context.getSharedPreferences("it_jp_cards_prefs", Context.MODE_PRIVATE)
        val secretPrefs = context.getSharedPreferences("it_jp_cards_secrets", Context.MODE_PRIVATE)
        legacyPrefs.edit().clear().putString("gemini_api_key", "AIza-legacy-demo-key").apply()
        secretPrefs.edit().clear().apply()

        val storage = SettingsStorage(context)
        val loaded = storage.load()

        assertEquals("AIza-legacy-demo-key", loaded.apiKey)
        assertTrue("旧常规 prefs 中不应再保留敏感密钥", !legacyPrefs.contains("gemini_api_key"))
        assertEquals("AIza-legacy-demo-key", secretPrefs.getString("gemini_api_key", null))
    }

    @Test
    fun `cloudTtsClient awaitInitialized resolves cleanly after initializeAsync`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val client = CloudJapaneseTtsClient(context)
        assertTrue("初始化前 isInitialized 应为 false", !client.isInitialized)

        kotlinx.coroutines.runBlocking {
            client.initializeAsync()
            client.awaitInitialized()
        }

        assertTrue("awaitInitialized 返回后 isInitialized 应为 true", client.isInitialized)
    }

    @Test
    fun `imported offline audio pack zip supports nested folders ignores metadata and resolves by sha256 key`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val client = CloudJapaneseTtsClient(context)

        kotlinx.coroutines.runBlocking {
            client.initializeAsync()
            client.clearImportedAudioPack()
        }

        val sampleTerm = com.example.tts.SystemVoiceSelector.preprocessForNaturalProsody("排他制御")
        val sampleSentence = com.example.tts.SystemVoiceSelector.preprocessForNaturalProsody(
            com.example.tts.JapaneseTtsManager.SAMPLE_IT_JAPANESE_SENTENCE,
        )
        val termHash = com.example.widget.WidgetAudioPlayer.bundledAssetHash(sampleTerm)
        val sentenceHash = com.example.widget.WidgetAudioPlayer.bundledAssetHash(sampleSentence)
        val fakeAudioBytes = ByteArray(512) { 0x42 }

        val zipBytes = java.io.ByteArrayOutputStream().apply {
            java.util.zip.ZipOutputStream(this).use { zos ->
                // 1) 直接根目录文件
                zos.putNextEntry(java.util.zip.ZipEntry("b_${termHash}.m4a"))
                zos.write(fakeAudioBytes)
                zos.closeEntry()
                // 2) 嵌套目录文件（模拟直接压缩整个 audio_m4a 文件夹）
                zos.putNextEntry(java.util.zip.ZipEntry("audio_m4a/b_${sentenceHash}.m4a"))
                zos.write(fakeAudioBytes)
                zos.closeEntry()
                // 3) 应被安全忽略的杂项与 macOS 元数据
                zos.putNextEntry(java.util.zip.ZipEntry("manifest.json"))
                zos.write("""{"count":2}""".toByteArray())
                zos.closeEntry()
                zos.putNextEntry(java.util.zip.ZipEntry("__MACOSX/._b_${termHash}.m4a"))
                zos.write(fakeAudioBytes)
                zos.closeEntry()
            }
        }.toByteArray()

        val summary = kotlinx.coroutines.runBlocking {
            client.importAudioPackZip(java.io.ByteArrayInputStream(zipBytes))
        }

        assertEquals(2, summary.importedCount)
        assertEquals(2, summary.totalClipsAfterImport)
        assertTrue(summary.totalBytesAfterImport >= 1024L)
        assertNotNull("导入的词条音频应可 O(1) 命中", client.findImportedAudioFile(sampleTerm))
        assertNotNull("嵌套目录中的例句音频应可 O(1) 命中", client.findImportedAudioFile(sampleSentence))
        assertTrue(client.hasOfflineAudio(sampleTerm, com.example.model.GeminiTtsVoice.KORE))

        val cleared = kotlinx.coroutines.runBlocking { client.clearImportedAudioPack() }
        assertEquals(2, cleared)
        assertEquals(0, client.countImportedClips())
        assertNull(client.findImportedAudioFile(sampleTerm))
    }

    @Test
    fun `ttsManager exposes clear active engine status and auto-falls back when local Japanese TTS is absent`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = com.example.tts.JapaneseTtsManager(
            context = context,
            onStatusMessage = {},
        )
        try {
            // 1. 本机无日语系统语音 + 无 API Key + 旧配置 SYSTEM_ONLY -> 自动回退为免 Key 云端，而非系统不可用
            manager.updatePreferences(
                speed = com.example.model.TtsSpeechSpeed.NATURAL,
                systemVoiceId = "",
                mode = com.example.model.TtsPlaybackMode.SYSTEM_ONLY,
                geminiTtsVoice = com.example.model.GeminiTtsVoice.KORE,
                apiKey = "",
                isOnline = true,
            )
            val noKeyStatus = manager.engineStatus.value
            assertTrue("即使手机无日语系统 TTS，整体发音仍应保持可用", noKeyStatus.isJapaneseAvailable)
            assertTrue("默认测试环境无本机日语系统 TTS", !noKeyStatus.isSystemJapaneseAvailable)
            assertEquals("Google 免费", noKeyStatus.fallbackEngineBadge)

            // 2. 配置 Gemini API Key 后 -> 补充引擎清晰切换为对应 Gemini 音色
            manager.updatePreferences(
                speed = com.example.model.TtsSpeechSpeed.NATURAL,
                systemVoiceId = "",
                mode = com.example.model.TtsPlaybackMode.AUTO,
                geminiTtsVoice = com.example.model.GeminiTtsVoice.PUCK,
                apiKey = "AIza-test-key",
                isOnline = true,
            )
            val geminiStatus = manager.engineStatus.value
            assertEquals("Gemini · Puck", geminiStatus.fallbackEngineBadge)

            // 3. 手动切至免 Key 云端 -> 即使已填 API Key 也清晰显示免 Key 云端生效
            manager.updatePreferences(
                speed = com.example.model.TtsSpeechSpeed.NATURAL,
                systemVoiceId = "",
                mode = com.example.model.TtsPlaybackMode.CLOUD_FREE,
                geminiTtsVoice = com.example.model.GeminiTtsVoice.PUCK,
                apiKey = "AIza-test-key",
                isOnline = true,
            )
            assertEquals("Google 免费", manager.engineStatus.value.fallbackEngineBadge)
        } finally {
            manager.shutdown()
        }
    }

    @Test
    fun `cardJsonCodec preserves SRS scheduling fields and personalNote with legacy fallback`() {
        val sample = com.example.data.SampleTestDataProvider.buildSampleCards().first().copy(
            isMastered = true,
            reviewCount = 3,
            wrongCount = 2,
            nextReviewDate = "2026-12-05",
            lastReviewedDate = "2026-11-28",
            personalNote = "本项目中用于描述支付接口幂等校验",
        )
        val encoded = CardJsonCodec.encodeCardsToJson(listOf(sample))
        val decoded = CardJsonCodec.decodeStoredCards(encoded).first()

        assertEquals(3, decoded.reviewCount)
        assertEquals(2, decoded.wrongCount)
        assertEquals("2026-12-05", decoded.nextReviewDate)
        assertEquals("2026-11-28", decoded.lastReviewedDate)
        assertEquals("本项目中用于描述支付接口幂等校验", decoded.personalNote)
    }

    @Test
    fun `settingsStorage migrates retired 2_x models preserves active Flash models and persists quota and live models`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("it_jp_cards_prefs", Context.MODE_PRIVATE)
        prefs.edit()
            .clear()
            .putString("gemini_model_name", "gemini-2.5-flash")
            .apply()

        val storage = SettingsStorage(context)
        val migrated = storage.load()
        assertEquals(com.example.model.GeminiModelOptions.DEFAULT_MODEL, migrated.modelName)
        assertEquals(false, migrated.isRecallMaskEnabled)

        // 现役 Flash 模型（如 gemini-3.5-flash-lite）与自定义模型 ID 必须原样保留且剥离 models/ 前缀
        storage.saveApiConfig("", "gemini-3.5-flash-lite")
        assertEquals("gemini-3.5-flash-lite", storage.load().modelName)

        storage.saveApiConfig("", "  models/gemini-3.8-flash-custom  ")
        storage.saveRecallMaskEnabled(true)
        val reloaded = storage.load()
        assertEquals("gemini-3.8-flash-custom", reloaded.modelName)
        assertTrue(reloaded.isRecallMaskEnabled)

        // 持久化免费额度账本与在线拉取模型缓存
        val ledger = com.example.data.AiQuotaLedger(
            quotaDatePt = "2026-11-28",
            usedByModel = mapOf("gemini-3.8-flash" to 7),
            rateLimitedModels = setOf("gemini-3.6-flash"),
            customDailyLimits = mapOf("gemini-3.8-flash" to 50),
        )
        storage.saveQuotaLedger(ledger)
        val loadedLedger = storage.loadQuotaLedger(currentPtDate = "2026-11-28")
        assertEquals(7, loadedLedger.usedByModel["gemini-3.8-flash"])
        assertEquals(50, loadedLedger.customDailyLimits["gemini-3.8-flash"])
        assertTrue("gemini-3.6-flash" in loadedLedger.rateLimitedModels)

        val liveModels = listOf(
            com.example.model.GeminiModelDescriptor(
                id = "gemini-3.8-flash",
                displayName = "Gemini 3.8 Flash",
                isFromLiveApi = true,
                outputTokenLimit = 65_536,
                inputTokenLimit = 1_048_576,
            ),
        )
        storage.saveCachedLiveModels(liveModels)
        val loadedLive = storage.loadCachedLiveModels()
        assertEquals(1, loadedLive.size)
        assertEquals("gemini-3.8-flash", loadedLive.first().id)
        assertEquals("Gemini 3.8 Flash", loadedLive.first().displayName)
        assertEquals(65_536, loadedLive.first().outputTokenLimit)
        assertEquals(1_048_576, loadedLive.first().inputTokenLimit)
        assertTrue(loadedLive.first().isFromLiveApi)
    }

    @Test
    fun `settingsStorage migrates legacy 1 and 3 batch counts to 5 while preserving dynamic tiers`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("it_jp_cards_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().putInt("daily_batch_count", 3).apply()

        val storage = SettingsStorage(context)
        assertEquals(5, storage.load().dailyBatchCount)
        assertEquals(5, prefs.getInt("daily_batch_count", -1))

        storage.saveBatchCount(15)
        assertEquals(15, storage.load().dailyBatchCount)
        storage.saveBatchCount(20)
        assertEquals(20, storage.load().dailyBatchCount)
    }

    @Test
    fun `cardJsonCodec detects MAX_TOKENS truncation in both ZH and JA`() {
        val truncatedResponse = """
            {
              "candidates": [
                {
                  "finishReason": "MAX_TOKENS",
                  "content": {
                    "parts": [{ "text": "{\"cards\": [{\"target_term\": \"排他制御\"" }]
                  }
                }
              ]
            }
        """.trimIndent()

        val zhErr = runCatching {
            CardJsonCodec.parseGeminiResponseBody(
                responseBody = truncatedResponse,
                defaultCategory = "仕様書読解",
                language = com.example.model.ResolvedAppLanguage.ZH,
            )
        }.exceptionOrNull()
        assertTrue("中文错误提示应明确包含 MAX_TOKENS", zhErr?.message?.contains("MAX_TOKENS") == true)

        val jaErr = runCatching {
            CardJsonCodec.parseGeminiResponseBody(
                responseBody = truncatedResponse,
                defaultCategory = "仕様書読解",
                language = com.example.model.ResolvedAppLanguage.JA,
            )
        }.exceptionOrNull()
        assertTrue("日文错误提示应明确包含 MAX_TOKENS", jaErr?.message?.contains("MAX_TOKENS") == true)
    }

    @Test
    fun `geminiApiClient adds anti-dilution rules for large batches and autonomous guidance for paste`() {
        val client = com.example.data.GeminiApiClient()
        val batchPayload = client.buildRequestPayload(
            scenario = com.example.model.StudyScenario.SPEC_READING,
            batchCount = 15,
            recentLearnedTerms = listOf("排他制御", "整合性チェック"),
        )
        val batchPrompt = batchPayload.getJSONArray("contents")
            .getJSONObject(0)
            .getJSONArray("parts")
            .getJSONObject(0)
            .getString("text")
        assertTrue(batchPrompt.contains("大批量生成防稀释红线"))
        assertTrue(batchPrompt.contains("15"))

        val pastePayload = client.buildSourceTextRequestPayload(
            sourceText = "障害発生時は暫定対処を実施の上、恒久対策を検討する。",
            scenario = com.example.model.StudyScenario.INCIDENT_REPORT,
            maxCards = 12,
            recentLearnedTerms = listOf("一次回答"),
        )
        val pastePrompt = pastePayload.getJSONArray("contents")
            .getJSONObject(0)
            .getJSONArray("parts")
            .getJSONObject(0)
            .getString("text")
        assertTrue(pastePrompt.contains("数量由你自主判断"))
        assertTrue(pastePrompt.contains("上限不超过 12 张"))
    }
}
