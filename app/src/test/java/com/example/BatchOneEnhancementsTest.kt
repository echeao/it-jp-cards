package com.example

import android.app.Application
import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.FileOutputStream
import com.example.data.FolderSyncSnapshot
import com.example.data.GeminiApiClient
import com.example.data.ImagePayloadEncoder
import com.example.data.LocalFolderSyncCodec
import com.example.data.SettingsStorage
import com.example.model.AppTab
import com.example.model.CardQuiz
import com.example.model.ResolvedAppLanguage
import com.example.model.StudyCard
import com.example.model.StudyScenario
import com.example.model.SyncableSettings
import com.example.reminder.ReminderNotificationHelper
import com.example.ui.components.WeeklyTrendBottomSheet
import com.example.ui.theme.ItJapaneseCardsTheme
import com.example.viewmodel.StudyCardOperations
import com.example.viewmodel.StudyViewModel
import com.example.widget.LauncherDeepLink
import com.example.widget.LauncherShortcutsManager
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BatchOneEnhancementsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `LauncherShortcutsManager parses external text share, image share, process text, and due notification intents`() {
        val textShareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "切り分けをお願いします")
        }
        assertEquals(
            LauncherDeepLink.OpenPasteWithText("切り分けをお願いします"),
            LauncherShortcutsManager.parseLaunchAction(textShareIntent),
        )

        val processTextIntent = Intent(Intent.ACTION_PROCESS_TEXT).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_PROCESS_TEXT, "差し戻し")
        }
        assertEquals(
            LauncherDeepLink.OpenPasteWithText("差し戻し"),
            LauncherShortcutsManager.parseLaunchAction(processTextIntent),
        )

        val sampleImageUri = Uri.parse("content://media/external/images/media/42")
        val imageShareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, sampleImageUri)
        }
        assertEquals(
            LauncherDeepLink.OpenImageAnalyze(sampleImageUri.toString()),
            LauncherShortcutsManager.parseLaunchAction(imageShareIntent),
        )

        val clipOnlyImageUri = Uri.parse("content://media/external/images/media/99")
        val clipOnlyImageShareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            clipData = ClipData.newRawUri("shared_image", clipOnlyImageUri)
        }
        assertEquals(
            LauncherDeepLink.OpenImageAnalyze(clipOnlyImageUri.toString()),
            LauncherShortcutsManager.parseLaunchAction(clipOnlyImageShareIntent),
        )

        val dueIntent = Intent(LauncherShortcutsManager.ACTION_REMINDER_OPEN_DUE)
        assertEquals(
            LauncherDeepLink.OpenDueReview,
            LauncherShortcutsManager.parseLaunchAction(dueIntent),
        )
    }

    @Test
    fun `ImagePayloadEncoder computes power-of-two sample sizes and GeminiApiClient builds multimodal inlineData payload`() {
        assertEquals(1, ImagePayloadEncoder.computeInSampleSize(1200, 900, maxLongEdgePx = 1600))
        assertEquals(2, ImagePayloadEncoder.computeInSampleSize(3200, 1800, maxLongEdgePx = 1600))
        assertEquals(4, ImagePayloadEncoder.computeInSampleSize(6400, 3600, maxLongEdgePx = 1600))

        val client = GeminiApiClient()
        val root = client.buildImageRequestPayload(
            imageBase64 = "ZmFrZV9qcGVnX2J5dGVz",
            mimeType = "image/jpeg",
            optionalHintText = "Slack 障害連絡",
            scenario = StudyScenario.INCIDENT_REPORT,
            maxCards = 8,
            recentLearnedTerms = listOf("切り分け"),
        )
        val parts = root.getJSONArray("contents").getJSONObject(0).getJSONArray("parts")
        assertEquals(2, parts.length())
        assertTrue(parts.getJSONObject(0).getString("text").contains("Slack 障害連絡"))
        val inlineData = parts.getJSONObject(1).getJSONObject("inlineData")
        assertEquals("image/jpeg", inlineData.getString("mimeType"))
        assertEquals("ZmFrZV9qcGVnX2J5dGVz", inlineData.getString("data"))
        val genConfig = root.getJSONObject("generationConfig")
        assertEquals("application/json", genConfig.getString("responseMimeType"))
        assertNotNull(genConfig.optJSONObject("responseSchema"))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `ImagePayloadEncoder encodes normal PNG and JPEG, fills transparent PNG with white, handles tall screenshots, and fails gracefully on invalid streams`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val tempDir = File(app.cacheDir, "image_encoder_test_${System.nanoTime()}").apply { mkdirs() }
        try {
            // 1. Normal JPEG image
            val normalFile = File(tempDir, "normal.jpg")
            writeBitmapFile(normalFile, width = 2000, height = 1000, format = Bitmap.CompressFormat.JPEG, transparentBg = false)
            val normalResult = ImagePayloadEncoder.encodeUriToJpegBase64(app.contentResolver, Uri.fromFile(normalFile))
            assertTrue("Expected normal JPEG encoding success, got: ${normalResult.exceptionOrNull()}", normalResult.isSuccess)
            val normalPayload = normalResult.getOrThrow()
            assertEquals("image/jpeg", normalPayload.mimeType)
            assertTrue(normalPayload.base64Data.isNotEmpty())
            assertTrue(normalPayload.byteSize > 0)
            assertEquals(1600, normalPayload.widthPx)
            assertEquals(800, normalPayload.heightPx)

            // 2. Transparent PNG with dark foreground should be flattened onto white background
            val transparentPng = File(tempDir, "transparent.png")
            writeBitmapFile(transparentPng, width = 200, height = 200, format = Bitmap.CompressFormat.PNG, transparentBg = true)
            val pngResult = ImagePayloadEncoder.encodeUriToJpegBase64(app.contentResolver, Uri.fromFile(transparentPng))
            assertTrue("Expected transparent PNG encoding success, got: ${pngResult.exceptionOrNull()}", pngResult.isSuccess)
            val pngPayload = pngResult.getOrThrow()
            val decodedBytes = Base64.decode(pngPayload.base64Data, Base64.NO_WRAP)
            val redecoded = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
            assertNotNull("Output JPEG bytes must be decodable", redecoded)
            val cornerPixel = redecoded!!.getPixel(5, 5)
            assertTrue("Transparent corner must be filled white, got R=${Color.red(cornerPixel)}", Color.red(cornerPixel) >= 240)
            assertTrue("Transparent corner must be filled white, got G=${Color.green(cornerPixel)}", Color.green(cornerPixel) >= 240)
            assertTrue("Transparent corner must be filled white, got B=${Color.blue(cornerPixel)}", Color.blue(cornerPixel) >= 240)
            redecoded.recycle()

            // 3. Tall rolling screenshot (aspect ratio > 2.5) keeps readable short edge
            val tallFile = File(tempDir, "tall_screenshot.png")
            writeBitmapFile(tallFile, width = 540, height = 3500, format = Bitmap.CompressFormat.PNG, transparentBg = false)
            val tallResult = ImagePayloadEncoder.encodeUriToJpegBase64(app.contentResolver, Uri.fromFile(tallFile))
            assertTrue("Expected tall screenshot encoding success, got: ${tallResult.exceptionOrNull()}", tallResult.isSuccess)
            val tallPayload = tallResult.getOrThrow()
            assertTrue("Tall screenshot width should remain readable (>= 450px), got ${tallPayload.widthPx}", tallPayload.widthPx >= 450)
            assertEquals(3200, tallPayload.heightPx)

            // 4. Corrupt byte stream returns Result.failure without throwing
            val corruptFile = File(tempDir, "corrupt.jpg").apply { writeBytes("not_a_valid_image".toByteArray()) }
            val corruptResult = ImagePayloadEncoder.encodeUriToJpegBase64(app.contentResolver, Uri.fromFile(corruptFile))
            assertTrue("Corrupt bytes must fail gracefully", corruptResult.isFailure)

            // 5. Missing file URI returns Result.failure without throwing
            val missingFile = File(tempDir, "does_not_exist.png")
            val missingResult = ImagePayloadEncoder.encodeUriToJpegBase64(app.contentResolver, Uri.fromFile(missingFile))
            assertTrue("Missing file URI must fail gracefully", missingResult.isFailure)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `ImagePayloadEncoder decodeWithBitmapFactory two-pass path decodes valid image and fails cleanly on invalid stream`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val tempFile = File(app.cacheDir, "bitmap_factory_path_test_${System.nanoTime()}.png")
        try {
            writeBitmapFile(tempFile, width = 800, height = 600, format = Bitmap.CompressFormat.PNG, transparentBg = true)
            val decoded = ImagePayloadEncoder.decodeWithBitmapFactory(
                contentResolver = app.contentResolver,
                uri = Uri.fromFile(tempFile),
                maxLongEdgePx = ImagePayloadEncoder.DEFAULT_MAX_LONG_EDGE_PX,
            )
            assertEquals(800, decoded.width)
            assertEquals(600, decoded.height)
            val flattened = ImagePayloadEncoder.flattenAlphaOnWhiteIfNeeded(decoded)
            val cornerPixel = flattened.getPixel(5, 5)
            assertTrue("Flattened transparent corner must be white", Color.red(cornerPixel) >= 240 && Color.green(cornerPixel) >= 240 && Color.blue(cornerPixel) >= 240)
            if (flattened !== decoded) flattened.recycle()
            decoded.recycle()

            val missingFile = File(app.cacheDir, "missing_bf_${System.nanoTime()}.png")
            val missingResult = runCatching {
                ImagePayloadEncoder.decodeWithBitmapFactory(
                    contentResolver = app.contentResolver,
                    uri = Uri.fromFile(missingFile),
                    maxLongEdgePx = ImagePayloadEncoder.DEFAULT_MAX_LONG_EDGE_PX,
                )
            }
            assertTrue("Missing file must fail gracefully", missingResult.isFailure)
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun `Smart reminder evaluates live cards, skips quietly when completed, and routes due notifications`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val today = "2026-06-15"

        val completedCards = listOf(
            sampleCard(id = "c1", term = "切り分け", createdDate = today, isMastered = true, nextReviewDate = "2026-06-22"),
            sampleCard(id = "c2", term = "差し戻し", createdDate = today, isMastered = true, nextReviewDate = "2026-06-22"),
        )
        val quietSnap = ReminderNotificationHelper.evaluateSmartReminder(
            cards = completedCards,
            todayDate = today,
            skipWhenCompleted = true,
            isTest = false,
        )
        assertTrue(quietSnap.isTodayCompleted)
        assertTrue(quietSnap.shouldSkip)
        assertFalse(quietSnap.opensDueReview)

        val testSnap = ReminderNotificationHelper.evaluateSmartReminder(
            cards = completedCards,
            todayDate = today,
            skipWhenCompleted = true,
            isTest = true,
        )
        assertFalse(testSnap.shouldSkip)

        val dueAndPending = listOf(
            sampleCard(id = "d1", term = "巻き戻し", createdDate = "2026-06-10", isMastered = true, nextReviewDate = today),
            // 今日新建待学卡尚未进入 SRS 复习排期（nextReviewDate 为空），仅计入 todayPending
            sampleCard(id = "t1", term = "横展開", createdDate = today, isMastered = false, nextReviewDate = ""),
        )
        val dueSnap = ReminderNotificationHelper.evaluateSmartReminder(
            cards = dueAndPending,
            todayDate = today,
            skipWhenCompleted = true,
            isTest = false,
        )
        assertFalse(dueSnap.shouldSkip)
        assertTrue(dueSnap.opensDueReview)
        assertEquals(1, dueSnap.dueCount)
        assertEquals(1, dueSnap.todayPending)

        val (title, body) = ReminderNotificationHelper.buildNotificationContent(app, dueSnap, isTest = false)
        assertTrue(title.contains("1"))
        assertTrue(body.contains("1"))
    }

    @Test
    fun `LocalFolderSyncCodec preserves reminderSkipWhenCompleted across encode and decode`() {
        val snapshot = FolderSyncSnapshot(
            schemaVersion = LocalFolderSyncCodec.SCHEMA_VERSION,
            syncedAtMillis = 1_700_000_000_000L,
            settingsUpdatedAtMillis = 1_700_000_000_000L,
            settings = SyncableSettings(reminderSkipWhenCompleted = false),
            cards = emptyList(),
            deletedCardTombstones = emptyMap(),
            customOfflineDeck = emptyList(),
            prefetchQueue = emptyList(),
        )
        val encoded = LocalFolderSyncCodec.encodeSnapshot(snapshot)
        val decoded = LocalFolderSyncCodec.decodeSnapshot(encoded)
        assertFalse(decoded.settings.reminderSkipWhenCompleted)
    }

    @Test
    fun `Soft SRS backoff halves reviewCount on wrong answer and steps back by 1 on manual unmaster`() {
        assertEquals(0, StudyCardOperations.computeSoftBackoffReviewCount(0, isWrongAnswer = true))
        assertEquals(0, StudyCardOperations.computeSoftBackoffReviewCount(1, isWrongAnswer = true))
        assertEquals(1, StudyCardOperations.computeSoftBackoffReviewCount(2, isWrongAnswer = true))
        assertEquals(1, StudyCardOperations.computeSoftBackoffReviewCount(3, isWrongAnswer = true))
        assertEquals(2, StudyCardOperations.computeSoftBackoffReviewCount(5, isWrongAnswer = true))

        assertEquals(0, StudyCardOperations.computeSoftBackoffReviewCount(1, isWrongAnswer = false))
        assertEquals(1, StudyCardOperations.computeSoftBackoffReviewCount(2, isWrongAnswer = false))
        assertEquals(4, StudyCardOperations.computeSoftBackoffReviewCount(5, isWrongAnswer = false))

        val veteranCard = sampleCard(
            id = "vet_1",
            term = "切り分け",
            createdDate = "2026-05-01",
            isMastered = true,
            reviewCount = 5,
            nextReviewDate = "2026-06-15",
        )
        val afterWrong = StudyCardOperations.scheduleOnPendingOrWrong(
            card = veteranCard,
            todayDate = "2026-06-15",
            incrementWrong = true,
        )
        assertFalse(afterWrong.isMastered)
        assertEquals(2, afterWrong.reviewCount)
        assertEquals(1, afterWrong.wrongCount)
        assertEquals("2026-06-15", afterWrong.nextReviewDate)

        // 柔和降级后再次答对/掌握：reviewCount 2 -> 3，间隔恢复为 7 天而不是从 1 天重来
        val afterRecovered = StudyCardOperations.scheduleOnMastered(afterWrong, todayDate = "2026-06-15")
        assertTrue(afterRecovered.isMastered)
        assertEquals(3, afterRecovered.reviewCount)
        assertEquals("2026-06-22", afterRecovered.nextReviewDate)
    }

    @Test
    fun `computeLearningInsights calculates scenario breakdown, 7-day forecast, and top mistakes`() {
        val today = "2026-06-15"
        val cards = listOf(
            sampleCard(
                id = "m1",
                term = "切り分け",
                category = "障害報告・インシデント対応",
                createdDate = "2026-06-10",
                isMastered = true,
                wrongCount = 1,
                nextReviewDate = today,
            ),
            sampleCard(
                id = "m2",
                term = "差し戻し",
                category = "PR レビュー・コードレビュー",
                createdDate = "2026-06-12",
                isMastered = false,
                wrongCount = 4,
                nextReviewDate = "2026-06-16",
            ),
            sampleCard(
                id = "m3",
                term = "横展開",
                category = "朝会・スタンドアップ",
                createdDate = today,
                isMastered = true,
                wrongCount = 2,
                nextReviewDate = "2026-06-18",
            ),
        )

        val insights = StudyCardOperations.computeLearningInsights(cards, todayDate = today)
        assertEquals(3, insights.totalLearnedCount)
        assertEquals(2, insights.totalMasteredCount)
        assertEquals(3, insights.activeLearningDays)
        assertEquals(4, insights.scenarioStats.size)
        assertEquals(7, insights.upcomingSevenDaysDue.size)
        assertEquals(1, insights.upcomingSevenDaysDue[0].dueCount)
        assertEquals(1, insights.upcomingSevenDaysDue[1].dueCount)
        assertEquals(1, insights.upcomingSevenDaysDue[3].dueCount)
        // Top mistakes sorted by wrongCount desc
        assertEquals(listOf("m2", "m3", "m1"), insights.topMistakeCards.map { it.id })
    }

    @Test
    fun `StudyViewModel handles shared text deep link, reminder smart skip setting, and due notification routing`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        SettingsStorage(app).markDemoDataSeeded()
        val viewModel = StudyViewModel(app)
        ShadowLooper.idleMainLooper()

        viewModel.openPasteWithSharedText("  本番環境で障害が発生したため、影響範囲の切り分けを進めています。  ")
        val afterShare = viewModel.uiState.value
        assertEquals(AppTab.TODAY, afterShare.currentTab)
        assertTrue(afterShare.isGeneratorExpanded)
        assertTrue(afterShare.pasteModeRequestVersion > 0)
        assertEquals("本番環境で障害が発生したため、影響範囲の切り分けを進めています。", afterShare.pasteSourceText)

        viewModel.setReminderSkipWhenCompleted(false)
        assertFalse(viewModel.uiState.value.reminderSkipWhenCompleted)
        assertFalse(SettingsStorage(app).load().reminderSkipWhenCompleted)

        // When no due cards exist, opening due review falls back gracefully to Today tab
        viewModel.openDueReviewFromNotification()
        assertEquals(AppTab.TODAY, viewModel.uiState.value.currentTab)
    }

    @Test
    fun `WeeklyTrendBottomSheet switches to Learning Insights tab and dispatches mistake card click`() {
        val today = "2026-06-15"
        val mistakeCard = sampleCard(
            id = "mistake_top_1",
            term = "手戻り",
            category = "要件定義・仕様確認",
            createdDate = today,
            isMastered = false,
            wrongCount = 3,
            nextReviewDate = today,
        )
        val cards = listOf(mistakeCard)
        val weekly = StudyCardOperations.computeWeeklyStats(cards, todayDate = today)
        val insights = StudyCardOperations.computeLearningInsights(cards, todayDate = today)
        var openedCardId: String? = null

        composeTestRule.setContent {
            ItJapaneseCardsTheme {
                WeeklyTrendBottomSheet(
                    stats = weekly.lastSevenDaysStats,
                    weeklyMasteredCount = weekly.weeklyMasteredCount,
                    weeklyStreakDays = weekly.weeklyStreakDays,
                    insights = insights,
                    onOpenMistakeCard = { openedCardId = it },
                    onDismiss = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("weekly_trend_chart").assertIsDisplayed()
        composeTestRule.onNodeWithTag("trend_sheet_tab_insights").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("learning_insights_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("insights_scenario_section").assertIsDisplayed()
        composeTestRule.onNodeWithTag("insights_srs_forecast_section")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("insights_mistake_item_mistake_top_1")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        assertEquals("mistake_top_1", openedCardId)
    }

    @Test
    fun `WeeklyTrendBottomSheet auto-dismisses when stats list is empty`() {
        var dismissed = false
        composeTestRule.setContent {
            ItJapaneseCardsTheme {
                WeeklyTrendBottomSheet(
                    stats = emptyList(),
                    weeklyMasteredCount = 0,
                    weeklyStreakDays = 0,
                    onDismiss = { dismissed = true },
                )
            }
        }
        composeTestRule.waitForIdle()
        assertTrue("Empty stats should trigger onDismiss to avoid stuck chip state", dismissed)
    }

    private fun writeBitmapFile(
        target: File,
        width: Int,
        height: Int,
        format: Bitmap.CompressFormat,
        transparentBg: Boolean,
    ) {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        if (transparentBg) {
            canvas.drawColor(Color.TRANSPARENT)
        } else {
            canvas.drawColor(Color.WHITE)
        }
        val paint = Paint().apply { color = Color.rgb(20, 30, 60) }
        canvas.drawRect(
            width * 0.25f,
            height * 0.25f,
            width * 0.75f,
            height * 0.75f,
            paint,
        )
        FileOutputStream(target).use { out ->
            bmp.compress(format, 95, out)
        }
        bmp.recycle()
    }

    private fun sampleCard(
        id: String,
        term: String,
        category: String = "障害報告・原因分析",
        createdDate: String = "2026-06-15",
        isMastered: Boolean = false,
        reviewCount: Int = 0,
        wrongCount: Int = 0,
        nextReviewDate: String = createdDate,
    ): StudyCard = StudyCard(
        id = id,
        createdDate = createdDate,
        createdAtMillis = 1_700_000_000_000L,
        category = category,
        targetTerm = term,
        kanaReading = "テスト",
        meaningCn = "测试词义",
        exampleSentence = "テストの例文です。",
        exampleKana = "てすとのれいぶんです。",
        exampleTranslation = "这是测试例句。",
        logicBreakdown = "用于验证单元测试。",
        quiz = CardQuiz(
            question = "测试题",
            options = listOf("A", "B", "C"),
            correctIndex = 0,
            explanation = "解析",
        ),
        isMastered = isMastered,
        reviewCount = reviewCount,
        wrongCount = wrongCount,
        nextReviewDate = nextReviewDate,
    )
}
