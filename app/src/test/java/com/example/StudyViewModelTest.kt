package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.CardStorage
import com.example.model.AppTab
import com.example.model.DeckSourceFilter
import com.example.model.HistoryFilter
import com.example.viewmodel.StudyViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File

/**
 * StudyViewModel 核心状态机与并发一致性回归测试：
 * 覆盖冷启动示例词卡注入、离线抽卡、测验自动掌握、收藏/删除撤销、收藏专注复习快照、
 * 词库浏览器入列、跨日刷新、并发持久化防覆盖与 StudyDerivedMemo 衍生缓存复用。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StudyViewModelTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("it_jp_cards_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        app.getSharedPreferences("it_jp_cards_secrets", Context.MODE_PRIVATE).edit().clear().commit()
        File(app.filesDir, "study_cards.json").delete()
        File(app.filesDir, "offline_prefetch_queue.json").delete()
        File(app.filesDir, "custom_offline_deck.json").delete()
    }

    private fun waitUntil(timeoutMs: Long = 6_000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            ShadowLooper.idleMainLooper()
            if (condition()) return
            Thread.sleep(15)
        }
        ShadowLooper.idleMainLooper()
        assertTrue("等待异步状态更新超时（${timeoutMs}ms）", condition())
    }

    private fun createReadyViewModel(): StudyViewModel {
        val vm = StudyViewModel(app)
        waitUntil { !vm.uiState.value.isLoadingInitial && vm.uiState.value.totalBuiltInDeckCount > 0 }
        return vm
    }

    @Test
    fun `initial load seeds 16 sample cards and calculates offline inventory`() {
        val vm = createReadyViewModel()
        val state = vm.uiState.value

        assertEquals(16, state.allCards.size)
        assertTrue("应存在今日卡片", state.todayCards.isNotEmpty())
        assertTrue("内置词库总数应大于 0", state.totalBuiltInDeckCount > 0)
        assertTrue("内置待学数应小于等于总数", state.availableBuiltInCount <= state.totalBuiltInDeckCount)
        assertEquals(7, state.lastSevenDaysStats.size)

        // 重建 ViewModel 后不应重复注入示例卡
        val vm2 = createReadyViewModel()
        assertEquals(16, vm2.uiState.value.allCards.size)
    }

    @Test
    fun `drawOfflineCards adds new cards and decrements remaining offline inventory`() {
        val vm = createReadyViewModel()
        val initialCount = vm.uiState.value.allCards.size
        val initialRemaining = vm.uiState.value.availableBuiltInCount

        vm.selectBatchCount(5)
        vm.drawOfflineCards()

        waitUntil {
            vm.uiState.value.allCards.size == initialCount + 5 &&
                vm.uiState.value.availableBuiltInCount == initialRemaining - 5
        }

        val after = vm.uiState.value
        assertEquals(initialCount + 5, after.allCards.size)
        assertEquals(initialRemaining - 5, after.availableBuiltInCount)
        assertEquals(AppTab.TODAY, after.currentTab)
    }

    @Test
    fun `quiz selection auto masters on correct option and toggleMastered flips state`() {
        val vm = createReadyViewModel()
        val target = vm.uiState.value.allCards.first { !it.isMastered }
        val wrongIndex = (0 until target.quiz.options.size).first { it != target.quiz.correctIndex }

        // 选错不应自动标记为已掌握
        vm.selectQuizOption(target.id, wrongIndex)
        assertEquals(wrongIndex, vm.uiState.value.quizSelections[target.id])
        assertFalse(vm.uiState.value.allCards.first { it.id == target.id }.isMastered)

        // 选对应自动标记为已掌握
        vm.selectQuizOption(target.id, target.quiz.correctIndex)
        assertTrue(vm.uiState.value.allCards.first { it.id == target.id }.isMastered)

        // 手动切换应翻回未掌握
        vm.toggleMastered(target.id)
        assertFalse(vm.uiState.value.allCards.first { it.id == target.id }.isMastered)
    }

    @Test
    fun `favorite toggle undo and delete undo restore card state cleanly`() {
        val vm = createReadyViewModel()
        val target = vm.uiState.value.allCards.first()
        val initialFav = target.isFavorite

        // 确保进入已收藏态，然后取消收藏并撤销
        if (!initialFav) {
            vm.toggleFavorite(target.id)
            assertTrue(vm.uiState.value.allCards.first { it.id == target.id }.isFavorite)
        }
        vm.toggleFavorite(target.id, allowUndoSnackbar = true)
        assertFalse(vm.uiState.value.allCards.first { it.id == target.id }.isFavorite)

        vm.restoreFavorite(target.id)
        assertTrue(vm.uiState.value.allCards.first { it.id == target.id }.isFavorite)

        // 删除卡片并撤销恢复
        val countBeforeDelete = vm.uiState.value.allCards.size
        val cardToDelete = vm.uiState.value.allCards.first { it.id == target.id }
        vm.deleteCard(cardToDelete.id)
        assertEquals(countBeforeDelete - 1, vm.uiState.value.allCards.size)
        assertTrue(vm.uiState.value.allCards.none { it.id == cardToDelete.id })

        vm.restoreDeletedCard(cardToDelete)
        assertEquals(countBeforeDelete, vm.uiState.value.allCards.size)
        assertTrue(vm.uiState.value.allCards.any { it.id == cardToDelete.id })
    }

    @Test
    fun `favorites focus review keeps snapshot stable when unfavoriting current card`() {
        val vm = createReadyViewModel()
        val firstCard = vm.uiState.value.allCards[0]
        val secondCard = vm.uiState.value.allCards[1]
        if (!firstCard.isFavorite) vm.toggleFavorite(firstCard.id)
        if (!secondCard.isFavorite) vm.toggleFavorite(secondCard.id)

        vm.startFavoritesReview(startCardId = firstCard.id)
        assertTrue(vm.uiState.value.isReviewingFavorites)
        val snapshotSize = vm.uiState.value.activeFavoriteReviewCards.size
        assertTrue(snapshotSize >= 2)

        // 专注复习期间取消收藏，不应导致当前 Pager 快照长度突变跳卡
        vm.toggleFavorite(firstCard.id)
        assertEquals(snapshotSize, vm.uiState.value.activeFavoriteReviewCards.size)
        assertFalse(vm.uiState.value.activeFavoriteReviewCards.first { it.id == firstCard.id }.isFavorite)

        vm.exitFavoritesReview()
        assertFalse(vm.uiState.value.isReviewingFavorites)
    }

    @Test
    fun `deck browser loads catalog adds unlearned entry to today and jumps to AI paste`() {
        val vm = createReadyViewModel()
        vm.openDeckBrowser(DeckSourceFilter.BUILTIN)
        waitUntil { !vm.uiState.value.isDeckCatalogLoading && vm.uiState.value.deckCatalogEntries.isNotEmpty() }

        val unlearnedEntry = vm.uiState.value.deckCatalogEntries.firstOrNull { !it.isLearned }
        assertNotNull("内置词库中应存在待学词条", unlearnedEntry)
        val targetEntry = unlearnedEntry!!
        val countBefore = vm.uiState.value.allCards.size

        vm.addDeckEntryToToday(targetEntry.normalizedKey, markFavorite = true)
        waitUntil { vm.uiState.value.allCards.size == countBefore + 1 }

        val added = vm.uiState.value.allCards.firstOrNull { it.targetTerm == targetEntry.card.targetTerm }
        assertNotNull(added)
        assertTrue("传入 markFavorite=true 时应自动标为收藏", added!!.isFavorite)

        vm.jumpToAiPasteWithTerm("障害対応")
        val afterJump = vm.uiState.value
        assertFalse(afterJump.isDeckBrowserOpen)
        assertEquals(AppTab.TODAY, afterJump.currentTab)
        assertTrue(afterJump.isGeneratorExpanded)
        assertTrue(afterJump.pasteSourceText.contains("障害対応"))
    }

    @Test
    fun `midnight rollover recalculates todayCards and clears stale summary`() {
        val vm = createReadyViewModel()
        assertTrue(vm.uiState.value.todayCards.isNotEmpty())

        vm.refreshTodayDateIfNeeded(currentDateOverride = "2099-01-01")
        val afterRollover = vm.uiState.value
        assertEquals("2099-01-01", afterRollover.todayDate)
        assertTrue("跨日后今日卡片应为空", afterRollover.todayCards.isEmpty())
        assertEquals("2099-01-01", afterRollover.lastSevenDaysStats.last().dateKey)
    }

    @Test
    fun `concurrent favorite and mastered toggles survive async drawOfflineCards without lost updates`() {
        val vm = createReadyViewModel()
        val initialCards = vm.uiState.value.allCards
        val targetA = initialCards[0]
        val targetB = initialCards[1]
        val expectedFavA = !targetA.isFavorite
        val expectedMasteredB = !targetB.isMastered
        val initialCount = initialCards.size

        vm.selectBatchCount(5)
        // 触发异步离线抽卡的同时，并发修改既有卡片的收藏与掌握状态
        vm.drawOfflineCards()
        vm.toggleFavorite(targetA.id)
        vm.toggleMastered(targetB.id)

        // 等待异步抽卡及落盘全部完成
        waitUntil {
            vm.uiState.value.allCards.size == initialCount + 5 &&
                kotlinx.coroutines.runBlocking { CardStorage(app).loadAllCards().size == initialCount + 5 }
        }

        val finalCards = vm.uiState.value.allCards
        assertEquals(expectedFavA, finalCards.first { it.id == targetA.id }.isFavorite)
        assertEquals(expectedMasteredB, finalCards.first { it.id == targetB.id }.isMastered)

        // 同时校验持久化磁盘文件没有被旧快照覆盖
        val persisted = kotlinx.coroutines.runBlocking { CardStorage(app).loadAllCards() }
        assertEquals(initialCount + 5, persisted.size)
        assertEquals(expectedFavA, persisted.first { it.id == targetA.id }.isFavorite)
        assertEquals(expectedMasteredB, persisted.first { it.id == targetB.id }.isMastered)
    }

    @Test
    fun `derived memo reuses exact list references on unrelated state mutations`() {
        val vm = createReadyViewModel()
        val state1 = vm.uiState.value
        val todayRef1 = state1.todayCards
        val historyRef1 = state1.filteredHistoryCards
        val favRef1 = state1.favoriteCards

        // 无关字段变更（粘贴文本、趋势折叠开关）应严格复用同一集合引用
        vm.updatePasteSourceText("仕様書のレビューをお願いします。")
        vm.toggleTrendExpanded()

        val state2 = vm.uiState.value
        assertSame("无关更新不应重算 todayCards", todayRef1, state2.todayCards)
        assertSame("无关更新不应重算 filteredHistoryCards", historyRef1, state2.filteredHistoryCards)
        assertSame("无关更新不应重算 favoriteCards", favRef1, state2.favoriteCards)

        // 修改历史筛选条件时，仅 historyBucket 重算，todayCards 与 favoriteCards 仍复用原引用
        vm.selectHistoryFilter(HistoryFilter.MASTERED)
        val state3 = vm.uiState.value
        assertSame("修改历史筛选不应重算 todayCards", todayRef1, state3.todayCards)
        assertSame("修改历史筛选不应重算 favoriteCards", favRef1, state3.favoriteCards)
        assertNotSame("修改历史筛选后 filteredHistoryCards 应生成新列表", historyRef1, state3.filteredHistoryCards)
        assertTrue(state3.filteredHistoryCards.all { it.isMastered })
    }

    @Test
    fun `srs scheduling updates intervals tracks mistakes filters due and mistakes and enters due review`() {
        val vm = createReadyViewModel()
        val today = vm.uiState.value.todayDate
        val target = vm.uiState.value.allCards.first { !it.isMastered }
        val wrongIndex = (0 until target.quiz.options.size).first { it != target.quiz.correctIndex }

        // 1. 测验答错：计入错题本并立即到期
        vm.selectQuizOption(target.id, wrongIndex)
        val afterWrong = vm.uiState.value.allCards.first { it.id == target.id }
        assertEquals(1, afterWrong.wrongCount)
        assertEquals(today, afterWrong.nextReviewDate)

        vm.selectHistoryFilter(HistoryFilter.MISTAKES)
        assertTrue(vm.uiState.value.filteredHistoryCards.any { it.id == target.id })

        vm.selectHistoryFilter(HistoryFilter.DUE)
        assertTrue(vm.uiState.value.filteredHistoryCards.any { it.id == target.id })

        // 启动到期 SRS 专注复习并退出
        vm.startHistoryDueReview(startCardId = target.id)
        assertTrue(vm.uiState.value.isReviewingHistoryDue)
        assertTrue(vm.uiState.value.activeHistoryDueReviewCards.any { it.id == target.id })
        vm.exitHistoryDueReview()
        assertFalse(vm.uiState.value.isReviewingHistoryDue)

        // 2. 测验答对：标记掌握并推算下一次复习日期 (+1 天)
        vm.selectQuizOption(target.id, target.quiz.correctIndex)
        val afterMastered = vm.uiState.value.allCards.first { it.id == target.id }
        assertTrue(afterMastered.isMastered)
        assertEquals(1, afterMastered.reviewCount)
        assertEquals(com.example.viewmodel.StudyCardOperations.addDaysToDate(today, 1), afterMastered.nextReviewDate)
    }

    @Test
    fun `recall mask toggle personal notes history scenario filter and widget deep link work end to end`() {
        val vm = createReadyViewModel()
        val target = vm.uiState.value.todayCards.first()

        // 1. 主动回忆遮罩开关可切换并持久化
        assertFalse(vm.uiState.value.isRecallMaskEnabled)
        vm.toggleRecallMask()
        assertTrue(vm.uiState.value.isRecallMaskEnabled)

        // 2. 个人备注保存并支持历史检索命中
        vm.updateCardPersonalNote(target.id, "AWS Lambda 排障现场高频词")
        assertEquals("AWS Lambda 排障现场高频词", vm.uiState.value.allCards.first { it.id == target.id }.personalNote)
        vm.updateHistorySearchQuery("Lambda")
        assertTrue(vm.uiState.value.filteredHistoryCards.any { it.id == target.id })
        vm.resetHistoryFilters()
        assertEquals("", vm.uiState.value.historySearchQuery)

        // 3. 历史场景筛选仅返回对应场景卡片
        vm.selectHistoryScenarioFilter(com.example.model.StudyScenario.INCIDENT_REPORT)
        assertTrue(
            vm.uiState.value.filteredHistoryCards.all {
                com.example.data.OfflineCardRepository.matchesScenarioCategory(
                    it.category,
                    com.example.model.StudyScenario.INCIDENT_REPORT,
                )
            },
        )
        vm.resetHistoryFilters()

        // 4. 桌面小组件候选池优先排序与点击深链定位
        val pool = com.example.widget.DailyStudyWidgetProvider.buildCandidatePool(
            allCards = vm.uiState.value.allCards,
            todayCards = vm.uiState.value.todayCards,
            dueCards = vm.uiState.value.dueReviewCards,
        )
        assertTrue("小组件候选池不应为空", pool.isNotEmpty())

        val historyOnlyCard = vm.uiState.value.allCards.firstOrNull { it.createdDate != vm.uiState.value.todayDate }
        if (historyOnlyCard != null) {
            vm.openCardFromWidget(historyOnlyCard.id)
            assertEquals(AppTab.TODAY, vm.uiState.value.currentTab)
            assertEquals(historyOnlyCard.id, vm.uiState.value.reviewingHistoryCardId)
        }
        vm.openCardFromWidget(target.id)
        assertEquals(AppTab.TODAY, vm.uiState.value.currentTab)
        assertEquals(target.id, vm.uiState.value.pagerTargetCardId)
    }

    @Test
    fun `history date grouping and SRS relative schedule labels format accurately`() {
        val base = com.example.data.SampleTestDataProvider.buildSampleCards().first()
        val today = "2026-11-28"
        val cards = listOf(
            base.copy(id = "c-today", createdDate = "2026-11-28", isMastered = false, nextReviewDate = ""),
            base.copy(id = "c-yest", createdDate = "2026-11-27", isMastered = true, reviewCount = 2, nextReviewDate = "2026-12-01"),
            base.copy(id = "c-old", createdDate = "2026-11-20", isMastered = true, reviewCount = 1, nextReviewDate = "2026-11-26"),
        )

        val sections = com.example.viewmodel.StudyCardOperations.groupHistoryCardsByDate(cards, today)
        assertEquals(3, sections.size)
        assertEquals("今天 · 11·28", sections[0].displayLabel)
        assertEquals("昨天 · 11·27", sections[1].displayLabel)
        assertEquals("2026·11·20", sections[2].displayLabel)

        val pendingInfo = com.example.viewmodel.StudyCardOperations.buildSrsStatusInfo(cards[0], today)
        assertEquals(com.example.viewmodel.HistorySrsStatusType.PENDING, pendingInfo.type)
        assertEquals("待首次掌握", pendingInfo.label)

        val scheduledInfo = com.example.viewmodel.StudyCardOperations.buildSrsStatusInfo(cards[1], today)
        assertEquals(com.example.viewmodel.HistorySrsStatusType.SCHEDULED, scheduledInfo.type)
        assertEquals("3 天后复习 · 12·01", scheduledInfo.label)

        val overdueInfo = com.example.viewmodel.StudyCardOperations.buildSrsStatusInfo(cards[2], today)
        assertEquals(com.example.viewmodel.HistorySrsStatusType.DUE, overdueInfo.type)
        assertEquals("已逾期 2 天 · 已复习 1 次", overdueInfo.label)
    }

    @Test
    fun `stationery toast tone resolver classifies favorites deletions warnings successes and info accurately`() {
        assertEquals(
            com.example.ui.components.StationeryToastTone.FAVORITE_ADDED,
            com.example.ui.components.resolveToastTone("已收藏「〜に準拠する」"),
        )
        assertEquals(
            com.example.ui.components.StationeryToastTone.FAVORITE_REMOVED,
            com.example.ui.components.resolveToastTone("已取消收藏「〜に準拠する」"),
        )
        assertEquals(
            com.example.ui.components.StationeryToastTone.FAVORITE_REMOVED,
            com.example.ui.components.resolveToastTone("任意文案", isFavoriteUndo = true),
        )
        assertEquals(
            com.example.ui.components.StationeryToastTone.DELETED,
            com.example.ui.components.resolveToastTone("已删除「〜に準拠する」", isDeleteUndo = true),
        )
        assertEquals(
            com.example.ui.components.StationeryToastTone.WARNING,
            com.example.ui.components.resolveToastTone("尚未配置 Gemini API Key，请先前往「设置 / 备份」填写"),
        )
        assertEquals(
            com.example.ui.components.StationeryToastTone.WARNING,
            com.example.ui.components.resolveToastTone("今日免费额度偏低：gemini-3.8-flash 仅剩 3/20 次"),
        )
        assertEquals(
            com.example.ui.components.StationeryToastTone.WARNING,
            com.example.ui.components.resolveToastTone("触发 429 频率或每日免费额度限制，可切换 Flash-Lite 或明日太平洋时间 00:00 后重试"),
        )
        assertEquals(
            com.example.ui.components.StationeryToastTone.SUCCESS,
            com.example.ui.components.resolveToastTone("已保存 API 与模型配置（gemini-3.8-flash）"),
        )
        assertEquals(
            com.example.ui.components.StationeryToastTone.INFO,
            com.example.ui.components.resolveToastTone("已关闭主动回忆遮罩"),
        )
    }

    @Test
    fun `aiQuotaTracker tracks per-model usage saturates on 429 rolls over PT date and preserves custom limits`() {
        val initial = com.example.data.AiQuotaLedger(quotaDatePt = "2026-11-28")
        val afterReq = initial.recordSuccess(
            rawModelId = "gemini-3.8-flash",
            currentPtDate = "2026-11-28",
        )
        val snap1 = afterReq.snapshotFor("gemini-3.8-flash", "2026-11-28")
        assertEquals(1, snap1.usedToday)
        assertEquals(20, snap1.dailyLimit)
        assertEquals(19, snap1.remainingToday)
        assertEquals(com.example.model.AiQuotaStatusLevel.HEALTHY, snap1.statusLevel)

        // 自定义上限为 5，再记录 3 次（共 4 次）进入低额度状态
        var updated = afterReq.setCustomDailyLimit(
            rawModelId = "gemini-3.8-flash",
            dailyLimit = 5,
            currentPtDate = "2026-11-28",
        )
        repeat(3) {
            updated = updated.recordSuccess("gemini-3.8-flash", "2026-11-28")
        }
        val lowSnap = updated.snapshotFor("gemini-3.8-flash", "2026-11-28")
        assertEquals(4, lowSnap.usedToday)
        assertEquals(1, lowSnap.remainingToday)
        assertTrue(lowSnap.isCustomLimit)
        assertEquals(com.example.model.AiQuotaStatusLevel.LOW, lowSnap.statusLevel)

        // 命中 429 自动将剩余校准为 0 并标记 hitRateLimitToday
        val hit429 = updated.recordRateLimitHit("gemini-3.8-flash", "2026-11-28")
        val exhaustedSnap = hit429.snapshotFor("gemini-3.8-flash", "2026-11-28")
        assertEquals(0, exhaustedSnap.remainingToday)
        assertTrue(exhaustedSnap.hitRateLimitToday)
        assertEquals(com.example.model.AiQuotaStatusLevel.EXHAUSTED, exhaustedSnap.statusLevel)

        // 跨太平洋时间午夜后：计数与 429 标记归零，但自定义上限保留
        val nextDay = hit429.normalizedForDate("2026-11-29")
        val nextSnap = nextDay.snapshotFor("gemini-3.8-flash", "2026-11-29")
        assertEquals(0, nextSnap.usedToday)
        assertEquals(5, nextSnap.dailyLimit)
        assertFalse(nextSnap.hitRateLimitToday)
        assertTrue(nextSnap.isCustomLimit)

        // JSON 编解码往返一致
        val encoded = com.example.data.AiQuotaTracker.encodeLedger(hit429)
        val decoded = com.example.data.AiQuotaTracker.decodeLedger(encoded, currentPtDate = "2026-11-28")
        assertEquals(hit429, decoded)
    }

    @Test
    fun `geminiApiClient parses available models filters retired and non-text models and sorts Flash first`() {
        val rawJson = """
            {
              "models": [
                {
                  "name": "models/embedding-001",
                  "displayName": "Embedding 001",
                  "supportedGenerationMethods": ["embedContent"]
                },
                {
                  "name": "models/gemini-2.5-flash",
                  "displayName": "Gemini 2.5 Flash",
                  "supportedGenerationMethods": ["generateContent"]
                },
                {
                  "name": "models/gemini-2.0-flash",
                  "displayName": "Gemini 2.0 Flash",
                  "supportedGenerationMethods": ["generateContent"]
                },
                {
                  "name": "models/gemini-2.5-flash-preview-tts",
                  "displayName": "Gemini 2.5 Flash TTS",
                  "supportedGenerationMethods": ["generateContent"]
                },
                {
                  "name": "models/gemini-4-hydrogen",
                  "displayName": "Gemini 4 Hydrogen",
                  "supportedGenerationMethods": ["generateContent"]
                },
                {
                  "name": "models/gemini-3.5-flash-lite",
                  "displayName": "Gemini 3.5 Flash-Lite",
                  "supportedGenerationMethods": ["generateContent"]
                },
                {
                  "name": "models/gemini-3.8-flash",
                  "displayName": "Gemini 3.8 Flash",
                  "supportedGenerationMethods": ["generateContent", "countTokens"]
                }
              ]
            }
        """.trimIndent()

        val parsed = com.example.data.GeminiApiClient().parseAvailableModelsResponse(rawJson)
        assertEquals(
            listOf("gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-4-hydrogen"),
            parsed.map { it.id },
        )
        assertEquals("Gemini 3.8 Flash", parsed.first().displayName)
    }

    @Test
    fun `viewModel updates custom daily quota limit calibrates used count and persists across reload`() {
        val vm = createReadyViewModel()
        val defaultModel = com.example.model.GeminiModelOptions.DEFAULT_MODEL
        assertEquals(defaultModel, vm.uiState.value.modelName)
        assertEquals(20, vm.uiState.value.currentModelQuota.dailyLimit)

        vm.setModelDailyQuotaLimit(defaultModel, 100)
        assertEquals(100, vm.uiState.value.currentModelQuota.dailyLimit)
        assertTrue(vm.uiState.value.currentModelQuota.isCustomLimit)

        vm.calibrateModelUsedCount(defaultModel, 12)
        assertEquals(12, vm.uiState.value.currentModelQuota.usedToday)
        assertEquals(88, vm.uiState.value.currentModelQuota.remainingToday)

        // 重建 ViewModel 后额度记录应持久保留
        val reloadedVm = createReadyViewModel()
        assertEquals(100, reloadedVm.uiState.value.currentModelQuota.dailyLimit)
        assertEquals(12, reloadedVm.uiState.value.currentModelQuota.usedToday)

        // 恢复默认参考上限
        reloadedVm.setModelDailyQuotaLimit(defaultModel, null)
        assertEquals(20, reloadedVm.uiState.value.currentModelQuota.dailyLimit)
        assertFalse(reloadedVm.uiState.value.currentModelQuota.isCustomLimit)
    }

    @Test
    fun `deduplicateBatchAndSplit routes first 5 fresh cards to today and overflow to prefetch queue`() {
        val base = com.example.data.SampleTestDataProvider.buildSampleCards().first()
        val existingAll = listOf(base.copy(id = "e1", targetTerm = "既存語彙A"))
        val existingQueue = listOf(base.copy(id = "q1", targetTerm = "既存語彙B"))
        val generated = listOf(
            base.copy(id = "g0", targetTerm = "既存語彙A"), // 与主库重复
            base.copy(id = "g1", targetTerm = "既存語彙B"), // 与缓冲池重复
            base.copy(id = "g2", targetTerm = "新規語彙1"),
            base.copy(id = "g3", targetTerm = "新規語彙1"), // 组内重复
            base.copy(id = "g4", targetTerm = "新規語彙2"),
            base.copy(id = "g5", targetTerm = "新規語彙3"),
            base.copy(id = "g6", targetTerm = "新規語彙4"),
            base.copy(id = "g7", targetTerm = "新規語彙5"),
            base.copy(id = "g8", targetTerm = "新規語彙6"),
            base.copy(id = "g9", targetTerm = "新規語彙7"),
        )

        val split = com.example.viewmodel.StudyCardOperations.deduplicateBatchAndSplit(
            generatedCards = generated,
            existingAllCards = existingAll,
            existingPrefetchQueue = existingQueue,
        )
        assertEquals(5, split.immediateCards.size)
        assertEquals(2, split.overflowPrefetchCards.size)
        assertEquals(3, split.skippedDuplicateCount)
        assertEquals(listOf("新規語彙1", "新規語彙2", "新規語彙3", "新規語彙4", "新規語彙5"), split.immediateCards.map { it.targetTerm })
        assertEquals(listOf("新規語彙6", "新規語彙7"), split.overflowPrefetchCards.map { it.targetTerm })
    }

    @Test
    fun `switching models clamps batchCount to active model tier and updates prefetch cap`() {
        val vm = createReadyViewModel()
        assertEquals(listOf(5, 10, 15), vm.uiState.value.effectiveBatchOptions)
        assertEquals(15, vm.uiState.value.effectivePrefetchCount)

        // 切至旗舰模型并选定 20 张
        vm.saveApiSettings("AIza-demo-key", "gemini-4-neon")
        assertEquals(listOf(5, 10, 20), vm.uiState.value.effectiveBatchOptions)
        assertEquals(20, vm.uiState.value.effectivePrefetchCount)
        vm.selectBatchCount(20)
        assertEquals(20, vm.uiState.value.effectiveBatchCount)

        // 切至轻量模型时自动收敛至上限 12 张
        vm.saveApiSettings("AIza-demo-key", "gemini-3.5-flash-lite")
        assertEquals(listOf(5, 8, 12), vm.uiState.value.effectiveBatchOptions)
        assertEquals(12, vm.uiState.value.effectiveBatchCount)
        assertEquals(12, vm.uiState.value.effectivePrefetchCount)

        // 传入旧版 1/3 张数会被强制拉回最低 5 张
        vm.selectBatchCount(3)
        assertEquals(5, vm.uiState.value.effectiveBatchCount)
    }

    @Test
    fun `paste review workflow stages defaults detects duplicates preserves draft on discard and imports selected`() {
        val vm = createReadyViewModel()
        val existingTerm = vm.uiState.value.allCards.first().targetTerm
        val sample = com.example.data.SampleTestDataProvider.buildSampleCards().first()
        val initialCount = vm.uiState.value.allCards.size

        vm.updatePasteSourceText("仕様書ドラフト原文テスト")
        val extracted = listOf(
            sample.copy(id = "p-dup", targetTerm = existingTerm),
            sample.copy(id = "p-new-1", targetTerm = "ロールバック手順"),
            sample.copy(id = "p-new-2", targetTerm = "冪等性チェック"),
        )

        // 1. 暂存解析结果：默认全选并识别重复词条
        vm.stageParsedCardsForReview(extracted)
        val staged = vm.uiState.value
        assertTrue(staged.hasPendingParsedReview)
        assertEquals(3, staged.pendingParsedCards.size)
        assertEquals(3, staged.selectedParsedCount)
        assertTrue(
            com.example.data.CardJsonCodec.normalizeTermKey(existingTerm) in staged.parsedDuplicateTermKeys,
        )

        // 2. 放弃操作清空暂存，但保留粘贴草稿以便二次修改
        vm.dismissParsedCardReview()
        assertFalse(vm.uiState.value.hasPendingParsedReview)
        assertEquals("仕様書ドラフト原文テスト", vm.uiState.value.pasteSourceText)

        // 3. 重新暂存，取消勾选 1 张并开启自动收藏后确认入库
        vm.stageParsedCardsForReview(extracted)
        vm.toggleParsedCardSelection("p-dup")
        assertEquals(2, vm.uiState.value.selectedParsedCount)
        vm.setAutoFavoritePastedCards(true)
        vm.confirmImportParsedCards()

        waitUntil { vm.uiState.value.allCards.size == initialCount + 2 }
        val afterImport = vm.uiState.value
        assertFalse(afterImport.hasPendingParsedReview)
        assertEquals("", afterImport.pasteSourceText)
        val importedCard = afterImport.allCards.firstOrNull { it.targetTerm == "ロールバック手順" }
        assertNotNull(importedCard)
        assertTrue(importedCard!!.isFavorite)
    }

    @Test
    fun `home toggles persist across ViewModel restart while quick swipe and auto favorite stay local`() {
        val vm = createReadyViewModel()
        val settingsStorage = com.example.data.SettingsStorage(app)

        // 1. Toggle kana (true -> false) and recall mask (false -> true) — both synced settings
        vm.toggleGlobalKana()
        vm.toggleRecallMask()
        assertFalse(vm.uiState.value.showKana)
        assertTrue(vm.uiState.value.isRecallMaskEnabled)
        val syncStampBeforeLocalOnly = settingsStorage.loadSettingsUpdatedAtMillis()
        assertTrue(syncStampBeforeLocalOnly > 0L)

        // 2. Toggle quick swipe (true -> false) and auto-favorite pasted (true -> false) — local only
        vm.toggleQuickSwipeMark()
        vm.setAutoFavoritePastedCards(false)
        assertFalse(vm.uiState.value.isQuickSwipeMarkEnabled)
        assertFalse(vm.uiState.value.autoFavoritePastedCards)
        // Must NOT bump settingsUpdatedAtMillis so local folder sync snapshot stays untouched
        assertEquals(syncStampBeforeLocalOnly, settingsStorage.loadSettingsUpdatedAtMillis())

        // 3. Simulate cold start with a brand-new StudyViewModel instance
        val restartedVm = createReadyViewModel()
        assertFalse(restartedVm.uiState.value.showKana)
        assertTrue(restartedVm.uiState.value.isRecallMaskEnabled)
        assertFalse(restartedVm.uiState.value.isQuickSwipeMarkEnabled)
        assertFalse(restartedVm.uiState.value.autoFavoritePastedCards)
    }

    @Test
    fun `today and review pager positions survive tab switches and handle card deletion and explicit jumps`() {
        val vm = createReadyViewModel()
        val todayCards = vm.uiState.value.todayCards
        assertTrue(todayCards.size >= 3)

        // 1. Move Today pager to card index 2, switch tab away and back -> resolves back to index 2
        val thirdCard = todayCards[2]
        vm.updateTodayPagerPosition(cardId = thirdCard.id, pageIndex = 2)
        vm.selectTab(com.example.model.AppTab.HISTORY)
        vm.selectTab(com.example.model.AppTab.TODAY)
        assertEquals(2, vm.uiState.value.resolveTodayPagerIndex())

        // 2. Delete active card -> falls back safely to clamped fallback index
        vm.deleteCard(thirdCard.id)
        assertEquals(null, vm.uiState.value.todayActiveCardId)
        assertEquals(2, vm.uiState.value.resolveTodayPagerIndex())

        // 3. Explicit jump (e.g. openCardFromWidget) overrides saved position once, then is consumed
        val remainingToday = vm.uiState.value.todayCards
        val targetCard = remainingToday.last()
        vm.openCardFromWidget(targetCard.id)
        assertTrue(vm.uiState.value.hasPendingTodayPagerJump)
        assertEquals(remainingToday.lastIndex, vm.uiState.value.resolveTodayPagerIndex())
        // Stale page update while jump is pending must not clobber target
        vm.updateTodayPagerPosition(cardId = remainingToday.first().id, pageIndex = 0)
        assertEquals(remainingToday.lastIndex, vm.uiState.value.resolveTodayPagerIndex())
        // Consume jump -> subsequent user scroll updates freely
        vm.consumeTodayPagerJump(
            version = vm.uiState.value.pagerJumpVersion,
            landedCardId = targetCard.id,
            landedPageIndex = remainingToday.lastIndex,
        )
        assertFalse(vm.uiState.value.hasPendingTodayPagerJump)
        vm.updateTodayPagerPosition(cardId = remainingToday[1].id, pageIndex = 1)
        assertEquals(1, vm.uiState.value.resolveTodayPagerIndex())

        // 4. Favorites & History Due review pager positions survive tab switches and reset on exit
        vm.startFavoritesReview()
        assertTrue(vm.uiState.value.activeFavoriteReviewCards.size >= 2)
        vm.updateFavoriteReviewPage(1)
        vm.selectTab(com.example.model.AppTab.SETTINGS)
        vm.selectTab(com.example.model.AppTab.FAVORITES)
        assertEquals(1, vm.uiState.value.favoriteReviewInitialIndex)
        vm.exitFavoritesReview()
        assertEquals(0, vm.uiState.value.favoriteReviewInitialIndex)
        // Stale onDispose callback after exit must be ignored
        vm.updateFavoriteReviewPage(1)
        assertEquals(0, vm.uiState.value.favoriteReviewInitialIndex)

        vm.startHistoryDueReview()
        if (vm.uiState.value.activeHistoryDueReviewCards.size >= 2) {
            vm.updateHistoryDueReviewPage(1)
            vm.selectTab(com.example.model.AppTab.TODAY)
            vm.selectTab(com.example.model.AppTab.HISTORY)
            assertEquals(1, vm.uiState.value.historyDueReviewInitialIndex)
            vm.exitHistoryDueReview()
            assertEquals(0, vm.uiState.value.historyDueReviewInitialIndex)
            vm.updateHistoryDueReviewPage(1)
            assertEquals(0, vm.uiState.value.historyDueReviewInitialIndex)
        }
    }

    @Test
    fun openHistoryCardForReview_remembersOriginTabAndReturnsCorrectly() {
        val vm = createReadyViewModel()
        val targetId = vm.uiState.value.allCards.first().id

        // 1. 从「历史」页点进单卡，退出时应精准回到「历史」页而非误回「今日」页
        vm.selectTab(com.example.model.AppTab.HISTORY)
        vm.openHistoryCardForReview(targetId)
        assertEquals(targetId, vm.uiState.value.reviewingHistoryCardId)
        assertEquals(com.example.model.AppTab.HISTORY, vm.uiState.value.reviewReturnTab)

        vm.exitHistoryReview()
        assertEquals(null, vm.uiState.value.reviewingHistoryCardId)
        assertEquals(null, vm.uiState.value.reviewReturnTab)
        assertEquals(com.example.model.AppTab.HISTORY, vm.uiState.value.currentTab)

        // 2. 从「今日」洞察点进单卡，退出时应回到「今日」页
        vm.selectTab(com.example.model.AppTab.TODAY)
        vm.openHistoryCardForReview(targetId)
        assertEquals(com.example.model.AppTab.TODAY, vm.uiState.value.reviewReturnTab)
        vm.exitHistoryReview()
        assertEquals(com.example.model.AppTab.TODAY, vm.uiState.value.currentTab)

        // 3. 在单卡复习态下直接切到其他 Tab 时应清空单卡复习残留状态
        vm.selectTab(com.example.model.AppTab.HISTORY)
        vm.openHistoryCardForReview(targetId)
        vm.selectTab(com.example.model.AppTab.SETTINGS)
        assertEquals(null, vm.uiState.value.reviewingHistoryCardId)
        assertEquals(null, vm.uiState.value.reviewReturnTab)
        assertEquals(com.example.model.AppTab.SETTINGS, vm.uiState.value.currentTab)
    }
}
