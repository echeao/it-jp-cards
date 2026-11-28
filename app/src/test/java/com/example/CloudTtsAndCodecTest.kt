package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.CardJsonCodec
import com.example.data.SettingsStorage
import com.example.tts.CloudJapaneseTtsClient
import org.junit.Assert.assertEquals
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
}
