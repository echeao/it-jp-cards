package com.example

import com.example.data.CardJsonCodec
import com.example.data.FolderSyncSnapshot
import com.example.data.LocalFolderSyncCodec
import com.example.data.SettingsStorage
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.CardQuiz
import com.example.model.GeminiTtsVoice
import com.example.model.ReadingFontScale
import com.example.model.StudyCard
import com.example.model.StudyScenario
import com.example.model.SyncableSettings
import com.example.model.TtsPlaybackMode
import com.example.model.TtsSpeechSpeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalFolderSyncUnitTest {

    private fun sampleCard(
        id: String,
        term: String,
        createdAt: Long = 1_000L,
        updatedAt: Long = 0L,
        isMastered: Boolean = false,
        isFavorite: Boolean = false,
        reviewCount: Int = 0,
        wrongCount: Int = 0,
        lastReviewedDate: String = "",
        nextReviewDate: String = "",
        personalNote: String = "",
    ): StudyCard = StudyCard(
        id = id,
        createdDate = "2026-12-01",
        createdAtMillis = createdAt,
        category = "仕様書読解",
        targetTerm = term,
        kanaReading = "テスト",
        meaningCn = "测试释义",
        exampleSentence = "テスト文です。",
        exampleKana = "てすとぶんです。",
        exampleTranslation = "这是测试例句。",
        logicBreakdown = "逻辑拆解",
        quiz = CardQuiz(
            question = "问题？",
            options = listOf("A", "B", "C"),
            correctIndex = 0,
            explanation = "解析",
        ),
        isMastered = isMastered,
        isFavorite = isFavorite,
        reviewCount = reviewCount,
        wrongCount = wrongCount,
        nextReviewDate = nextReviewDate,
        lastReviewedDate = lastReviewedDate,
        personalNote = personalNote,
        updatedAtMillis = updatedAt,
    )

    @Test
    fun `encodeSnapshot round trips full snapshot and strictly excludes API keys`() {
        val original = FolderSyncSnapshot(
            syncedAtMillis = 1_700_000_000_000L,
            settingsUpdatedAtMillis = 1_700_000_000_500L,
            settings = SyncableSettings(
                modelName = "gemini-3.8-flash",
                dailyBatchCount = 10,
                selectedScenario = StudyScenario.SPEC_READING,
                showKana = false,
                isRecallMaskEnabled = true,
                appLanguage = AppLanguage.JA,
                themeMode = AppThemeMode.DARK,
                fontScale = ReadingFontScale.LARGE,
                ttsSpeechSpeed = TtsSpeechSpeed.SLOW,
                ttsPlaybackMode = TtsPlaybackMode.CLOUD_FREE,
                geminiTtsVoice = GeminiTtsVoice.PUCK,
                reminderEnabled = true,
                reminderHour = 21,
                reminderMinute = 30,
                customDailyQuotaLimits = mapOf("gemini-3.8-flash" to 50),
            ),
            cards = listOf(
                sampleCard(
                    id = "c1",
                    term = "整合性チェック",
                    updatedAt = 1_700_000_000_200L,
                    isMastered = true,
                    isFavorite = true,
                    reviewCount = 3,
                    wrongCount = 1,
                    lastReviewedDate = "2026-12-01",
                    nextReviewDate = "2026-12-08",
                    personalNote = "核心术语",
                ),
            ),
            deletedCardTombstones = mapOf("旧词条" to 1_700_000_000_100L),
            customOfflineDeck = listOf(sampleCard(id = "custom1", term = "排他制御")),
            prefetchQueue = listOf(sampleCard(id = "pref1", term = "暫定対処")),
        )

        val encoded = LocalFolderSyncCodec.encodeSnapshot(original)
        assertFalse("Snapshot JSON must never contain api_key", encoded.contains("api_key", ignoreCase = true))
        assertFalse("Snapshot JSON must never contain gemini_api_key", encoded.contains("gemini_api_key", ignoreCase = true))
        assertFalse("Snapshot JSON must never contain tts_preferred_voice_id", encoded.contains("tts_preferred_voice_id", ignoreCase = true))

        val decoded = LocalFolderSyncCodec.decodeSnapshot(encoded)
        assertEquals(original.settings, decoded.settings)
        assertEquals(original.settingsUpdatedAtMillis, decoded.settingsUpdatedAtMillis)
        assertEquals(1, decoded.cards.size)
        assertEquals("整合性チェック", decoded.cards[0].targetTerm)
        assertEquals(1_700_000_000_200L, decoded.cards[0].updatedAtMillis)
        assertEquals("核心术语", decoded.cards[0].personalNote)
        assertEquals(1, decoded.customOfflineDeck.size)
        assertEquals(1, decoded.prefetchQueue.size)
        assertEquals(1_700_000_000_100L, decoded.deletedCardTombstones["旧词条"])
    }

    @Test
    fun `decodeSnapshot rejects malformed or unrelated JSON safely`() {
        val cases = listOf(
            "",
            "<html>not json</html>",
            """{"unrelated": 123}""",
            """{"app": "other_app", "schema_version": 1, "cards": [], "settings": {}}""",
        )
        for (raw in cases) {
            val result = runCatching { LocalFolderSyncCodec.decodeSnapshot(raw) }
            assertTrue("Expected failure for input: $raw", result.isFailure)
        }
    }

    @Test
    fun `mergeSnapshots merges card SRS progress, newer note, tombstones, decks, and newer settings`() {
        val now = 2_000_000_000L
        val local = FolderSyncSnapshot(
            settingsUpdatedAtMillis = 1_000L,
            settings = SyncableSettings(themeMode = AppThemeMode.LIGHT, dailyBatchCount = 5),
            cards = listOf(
                // Same term: local has lower SRS progress, older note
                sampleCard(
                    id = "local_1",
                    term = "整合性チェック",
                    createdAt = 500L,
                    updatedAt = 1_100L,
                    isMastered = false,
                    isFavorite = false,
                    reviewCount = 1,
                    wrongCount = 2,
                    lastReviewedDate = "2026-11-29",
                    nextReviewDate = "2026-11-30",
                    personalNote = "旧备注",
                ),
                // Local-only card that should survive
                sampleCard(id = "local_2", term = "境界値判定", createdAt = 600L, updatedAt = 1_500L),
                // Card deleted remotely after local last touched it -> should be removed
                sampleCard(id = "local_3", term = "已删词条", createdAt = 400L, updatedAt = 1_000L),
            ),
            deletedCardTombstones = mapOf(
                // Local deleted a remote card after remote updated it
                CardJsonCodec.normalizeTermKey("远端已删") to 1_900L,
            ),
            customOfflineDeck = listOf(sampleCard(id = "cd_1", term = "自建词A")),
            prefetchQueue = listOf(
                sampleCard(id = "pq_1", term = "缓冲词1"),
                // Already learned remotely -> should be pruned from merged prefetch queue
                sampleCard(id = "pq_2", term = "远端新词"),
            ),
        )

        val remote = FolderSyncSnapshot(
            settingsUpdatedAtMillis = 5_000L, // Newer than local!
            settings = SyncableSettings(
                themeMode = AppThemeMode.DARK,
                dailyBatchCount = 15,
                appLanguage = AppLanguage.JA,
            ),
            cards = listOf(
                // Same term: remote has newer SRS review date and newer note & favorite
                sampleCard(
                    id = "remote_1",
                    term = "整合性チェック",
                    createdAt = 500L,
                    updatedAt = 1_800L,
                    isMastered = true,
                    isFavorite = true,
                    reviewCount = 3,
                    wrongCount = 1,
                    lastReviewedDate = "2026-12-01",
                    nextReviewDate = "2026-12-08",
                    personalNote = "新备注",
                ),
                // Remote-only new card
                sampleCard(id = "remote_2", term = "远端新词", createdAt = 700L, updatedAt = 1_700L),
                // Should be suppressed by local tombstone (deletedAt 1_900 > updatedAt 1_200)
                sampleCard(id = "remote_3", term = "远端已删", createdAt = 300L, updatedAt = 1_200L),
            ),
            deletedCardTombstones = mapOf(
                CardJsonCodec.normalizeTermKey("已删词条") to 1_600L,
            ),
            customOfflineDeck = listOf(
                sampleCard(id = "cd_1_dup", term = "自建词A"),
                sampleCard(id = "cd_2", term = "自建词B"),
            ),
            prefetchQueue = listOf(
                sampleCard(id = "pq_3", term = "缓冲词2"),
            ),
        )

        val result = LocalFolderSyncCodec.mergeSnapshots(local, remote, nowMillis = now)
        val merged = result.mergedSnapshot

        // Cards: 整合性チェック (merged) + 境界値判定 (local) + 远端新词 (remote) = 3
        assertEquals(3, merged.cards.size)
        val mergedCore = merged.cards.first { it.targetTerm == "整合性チェック" }
        assertTrue(mergedCore.isMastered)
        assertTrue(mergedCore.isFavorite)
        assertEquals(3, mergedCore.reviewCount)
        assertEquals(2, mergedCore.wrongCount) // max(2, 1)
        assertEquals("2026-12-08", mergedCore.nextReviewDate)
        assertEquals("新备注", mergedCore.personalNote)

        assertTrue(merged.cards.any { it.targetTerm == "境界値判定" })
        assertTrue(merged.cards.any { it.targetTerm == "远端新词" })
        assertFalse(merged.cards.any { it.targetTerm == "已删词条" })
        assertFalse(merged.cards.any { it.targetTerm == "远端已删" })

        // Custom deck union dedup: A + B
        assertEquals(2, merged.customOfflineDeck.size)
        // Prefetch queue union dedup minus learned ("远端新词" dropped): 缓冲词1 + 缓冲词2
        assertEquals(2, merged.prefetchQueue.size)
        assertFalse(merged.prefetchQueue.any { it.targetTerm == "远端新词" })

        // Settings: remote wins because 5_000 > 1_000
        assertTrue(result.settingsRestored)
        assertEquals(AppThemeMode.DARK, merged.settings.themeMode)
        assertEquals(15, merged.settings.dailyBatchCount)
        assertEquals(AppLanguage.JA, merged.settings.appLanguage)
        assertTrue(result.remoteNeedsWrite)
    }

    @Test
    fun `applySyncedSettings preserves secret API key untouched`() {
        val context = RuntimeEnvironment.getApplication()
        val storage = SettingsStorage(context)
        storage.saveApiConfig("AIzaSuperSecretKey999", "gemini-3.8-flash")

        storage.applySyncedSettings(
            synced = SyncableSettings(
                modelName = "gemini-3.5-flash-lite",
                themeMode = AppThemeMode.DARK,
                dailyBatchCount = 12,
                showKana = false,
            ),
            updatedAtMillis = 9_999L,
        )

        val reloaded = storage.load()
        assertEquals("AIzaSuperSecretKey999", reloaded.apiKey)
        assertEquals("gemini-3.5-flash-lite", reloaded.modelName)
        assertEquals(AppThemeMode.DARK, reloaded.themeMode)
        assertEquals(12, reloaded.dailyBatchCount)
        assertFalse(reloaded.showKana)
        assertEquals(9_999L, reloaded.settingsUpdatedAtMillis)
    }
}
