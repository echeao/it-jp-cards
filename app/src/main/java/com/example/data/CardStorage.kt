package com.example.data

import android.content.Context
import com.example.model.ImportSummary
import com.example.model.StudyCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

class CardStorage(context: Context) {

    private val appContext = context.applicationContext
    private val cardsFile: File = File(appContext.filesDir, CARDS_FILE_NAME)

    suspend fun loadAllCards(): List<StudyCard> = withContext(Dispatchers.IO) {
        sharedIoMutex.withLock {
            readCardsUnlocked()
        }
    }

    suspend fun saveAllCards(cards: List<StudyCard>) = withContext(Dispatchers.IO) {
        sharedIoMutex.withLock {
            writeCardsUnlocked(cards)
        }
    }

    /**
     * 原子化读取 → 变换 → 写盘，用于桌面小组件原地标已掌握/星标收藏等跨入口修改，
     * 与 StudyViewModel 共享进程内互斥锁，杜绝并发覆盖。
     */
    suspend fun mutateCardsAtomically(
        transform: (List<StudyCard>) -> Pair<List<StudyCard>, Boolean>,
    ): List<StudyCard> = withContext(Dispatchers.IO) {
        sharedIoMutex.withLock {
            val current = readCardsUnlocked()
            val (updated, changed) = transform(current)
            if (changed) {
                writeCardsUnlocked(updated)
            }
            updated
        }
    }

    private fun readCardsUnlocked(): List<StudyCard> {
        if (!cardsFile.exists()) return emptyList()
        val raw = runCatching { cardsFile.readText(Charsets.UTF_8) }.getOrNull().orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching { CardJsonCodec.decodeStoredCards(raw) }
            .getOrElse { emptyList() }
            .sortedByDescending { it.createdAtMillis }
    }

    private fun writeCardsUnlocked(cards: List<StudyCard>) {
        val encoded = CardJsonCodec.encodeCardsToJson(cards)
        val tempFile = File(appContext.filesDir, "$CARDS_FILE_NAME.tmp")
        tempFile.writeText(encoded, Charsets.UTF_8)
        // 直接使用 renameTo 原子覆盖目标文件，避免先 delete() 再重命名之间进程被杀导致丢数据
        if (!tempFile.renameTo(cardsFile)) {
            cardsFile.writeText(encoded, Charsets.UTF_8)
            tempFile.delete()
        }
    }

    fun exportCardsJson(cards: List<StudyCard>): String {
        return CardJsonCodec.encodeCardsToJson(cards, prettyIndent = 2)
    }

    /**
     * Merges imported JSON cards into existing list, deduplicating by card id or normalized targetTerm
     * while preserving original timestamps and chronological sorting.
     */
    fun mergeImportedJson(
        existingCards: List<StudyCard>,
        importedJson: String,
    ): Pair<List<StudyCard>, ImportSummary> {
        val incoming = CardJsonCodec.decodeStoredCards(importedJson)
        if (incoming.isEmpty()) {
            throw IllegalArgumentException("导入文件中未找到有效的卡片数据")
        }

        val existingIds = existingCards.map { it.id }.toMutableSet()
        val existingTerms = existingCards.map { normalizeTerm(it.targetTerm) }.toMutableSet()

        val addedCards = mutableListOf<StudyCard>()
        var skippedCount = 0

        for (card in incoming) {
            val termKey = normalizeTerm(card.targetTerm)
            if (card.id in existingIds || termKey in existingTerms) {
                skippedCount++
            } else {
                existingIds.add(card.id)
                existingTerms.add(termKey)
                addedCards.add(card)
            }
        }

        val merged = (existingCards + addedCards).sortedByDescending { it.createdAtMillis }
        val summary = ImportSummary(
            addedCount = addedCards.size,
            skippedCount = skippedCount,
            totalAfterImport = merged.size,
        )
        return merged to summary
    }

    private fun normalizeTerm(term: String): String = CardJsonCodec.normalizeTermKey(term)

    private companion object {
        const val CARDS_FILE_NAME = "study_cards.json"
        val sharedIoMutex = Mutex()
    }
}
