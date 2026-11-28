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

        vm.selectBatchCount(3)
        vm.drawOfflineCards()

        waitUntil {
            vm.uiState.value.allCards.size == initialCount + 3 &&
                vm.uiState.value.availableBuiltInCount == initialRemaining - 3
        }

        val after = vm.uiState.value
        assertEquals(initialCount + 3, after.allCards.size)
        assertEquals(initialRemaining - 3, after.availableBuiltInCount)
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

        vm.selectBatchCount(3)
        // 触发异步离线抽卡的同时，并发修改既有卡片的收藏与掌握状态
        vm.drawOfflineCards()
        vm.toggleFavorite(targetA.id)
        vm.toggleMastered(targetB.id)

        // 等待异步抽卡及落盘全部完成
        waitUntil {
            vm.uiState.value.allCards.size == initialCount + 3 &&
                kotlinx.coroutines.runBlocking { CardStorage(app).loadAllCards().size == initialCount + 3 }
        }

        val finalCards = vm.uiState.value.allCards
        assertEquals(expectedFavA, finalCards.first { it.id == targetA.id }.isFavorite)
        assertEquals(expectedMasteredB, finalCards.first { it.id == targetB.id }.isMastered)

        // 同时校验持久化磁盘文件没有被旧快照覆盖
        val persisted = kotlinx.coroutines.runBlocking { CardStorage(app).loadAllCards() }
        assertEquals(initialCount + 3, persisted.size)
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
}
