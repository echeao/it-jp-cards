package com.example.data

import android.content.Context
import com.example.model.StudyCard
import com.example.model.StudyScenario
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class OfflineDrawResult(
    val cards: List<StudyCard>,
    val fromPrefetchCount: Int,
    val fromBuiltInCount: Int,
    val remainingPrefetchQueue: List<StudyCard>,
)

/**
 * Manages:
 * 1) Local AI Commute Prefetch Buffer (`filesDir/offline_queue.json`)
 * 2) Built-in curated IT Japanese offline deck (`assets/offline_it_jp_deck.json`)
 */
class OfflineCardRepository(context: Context) {

    private val appContext = context.applicationContext
    private val queueFile: File = File(appContext.filesDir, QUEUE_FILE_NAME)
    private val ioMutex = Mutex()

    @Volatile
    private var cachedBuiltInDeck: List<StudyCard>? = null

    suspend fun loadPrefetchQueue(): List<StudyCard> = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            if (!queueFile.exists()) return@withLock emptyList()
            val raw = runCatching { queueFile.readText(Charsets.UTF_8) }.getOrNull().orEmpty()
            if (raw.isBlank()) return@withLock emptyList()
            runCatching { CardJsonCodec.decodeStoredCards(raw) }.getOrElse { emptyList() }
        }
    }

    suspend fun savePrefetchQueue(cards: List<StudyCard>) = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val encoded = CardJsonCodec.encodeCardsToJson(cards)
            val tempFile = File(appContext.filesDir, "$QUEUE_FILE_NAME.tmp")
            tempFile.writeText(encoded, Charsets.UTF_8)
            if (queueFile.exists()) queueFile.delete()
            if (!tempFile.renameTo(queueFile)) {
                queueFile.writeText(encoded, Charsets.UTF_8)
                tempFile.delete()
            }
        }
    }

    suspend fun appendToPrefetchQueue(
        existingQueue: List<StudyCard>,
        newCards: List<StudyCard>,
        learnedTerms: Set<String>,
    ): List<StudyCard> {
        val seen = (existingQueue.map { normalizeTerm(it.targetTerm) } + learnedTerms).toMutableSet()
        val dedupedNew = newCards.filter { card ->
            val key = normalizeTerm(card.targetTerm)
            seen.add(key)
        }
        val updated = existingQueue + dedupedNew
        savePrefetchQueue(updated)
        return updated
    }

    suspend fun clearPrefetchQueue() {
        savePrefetchQueue(emptyList())
    }

    suspend fun loadBuiltInDeck(): List<StudyCard> = withContext(Dispatchers.IO) {
        cachedBuiltInDeck?.let { return@withContext it }
        val loaded = runCatching {
            appContext.assets.open(BUILTIN_ASSET_NAME).bufferedReader(Charsets.UTF_8).use { reader ->
                CardJsonCodec.decodeStoredCards(reader.readText())
            }
        }.getOrElse { emptyList() }
        cachedBuiltInDeck = loaded
        loaded
    }

    suspend fun countAvailableBuiltInCards(existingCards: List<StudyCard>): Int {
        val learnedTerms = existingCards.map { normalizeTerm(it.targetTerm) }.toSet()
        return loadBuiltInDeck().count { normalizeTerm(it.targetTerm) !in learnedTerms }
    }

    /**
     * Draws up to [batchCount] fresh cards offline:
     * 1) Prioritizes cards from the AI Commute Prefetch Pool matching [scenario] (or any queued card if MIXED).
     * 2) Tops up remaining slots from the built-in curated IT Japanese deck excluding already-learned terms.
     */
    suspend fun drawOfflineCards(
        scenario: StudyScenario,
        batchCount: Int,
        existingCards: List<StudyCard>,
        currentQueue: List<StudyCard>,
        todayDate: String,
    ): OfflineDrawResult {
        val learnedTerms = existingCards.map { normalizeTerm(it.targetTerm) }.toMutableSet()
        val now = System.currentTimeMillis()

        val selectedFromQueue = mutableListOf<StudyCard>()
        val remainingQueue = currentQueue.toMutableList()

        // Pass 1: matching scenario cards from AI prefetch queue
        val queueIterator = remainingQueue.iterator()
        while (queueIterator.hasNext() && selectedFromQueue.size < batchCount) {
            val candidate = queueIterator.next()
            val key = normalizeTerm(candidate.targetTerm)
            if (key in learnedTerms) {
                queueIterator.remove()
                continue
            }
            if (matchesScenario(candidate.category, scenario)) {
                selectedFromQueue.add(candidate)
                learnedTerms.add(key)
                queueIterator.remove()
            }
        }

        // Pass 2: if MIXED or still short, allow any remaining unlearned queued card
        if (selectedFromQueue.size < batchCount) {
            val fallbackIterator = remainingQueue.iterator()
            while (fallbackIterator.hasNext() && selectedFromQueue.size < batchCount) {
                val candidate = fallbackIterator.next()
                val key = normalizeTerm(candidate.targetTerm)
                if (key !in learnedTerms) {
                    selectedFromQueue.add(candidate)
                    learnedTerms.add(key)
                    fallbackIterator.remove()
                }
            }
        }

        // Pass 3: top up from built-in curated offline deck
        val neededFromBuiltIn = (batchCount - selectedFromQueue.size).coerceAtLeast(0)
        val selectedFromBuiltIn = mutableListOf<StudyCard>()
        if (neededFromBuiltIn > 0) {
            val builtInAll = loadBuiltInDeck()
            val scenarioMatches = builtInAll
                .filter { matchesScenario(it.category, scenario) && normalizeTerm(it.targetTerm) !in learnedTerms }
                .shuffled()
            for (card in scenarioMatches) {
                if (selectedFromBuiltIn.size >= neededFromBuiltIn) break
                selectedFromBuiltIn.add(card)
                learnedTerms.add(normalizeTerm(card.targetTerm))
            }
            if (selectedFromBuiltIn.size < neededFromBuiltIn) {
                val anyRemaining = builtInAll
                    .filter { normalizeTerm(it.targetTerm) !in learnedTerms }
                    .shuffled()
                for (card in anyRemaining) {
                    if (selectedFromBuiltIn.size >= neededFromBuiltIn) break
                    selectedFromBuiltIn.add(card)
                    learnedTerms.add(normalizeTerm(card.targetTerm))
                }
            }
        }

        val combinedRaw = selectedFromQueue + selectedFromBuiltIn
        val stampedCards = combinedRaw.mapIndexed { idx, card ->
            card.copy(
                id = UUID.randomUUID().toString(),
                createdDate = todayDate,
                createdAtMillis = now + (combinedRaw.size - idx),
                isMastered = false,
            )
        }

        if (remainingQueue.size != currentQueue.size) {
            savePrefetchQueue(remainingQueue)
        }

        return OfflineDrawResult(
            cards = stampedCards,
            fromPrefetchCount = selectedFromQueue.size,
            fromBuiltInCount = selectedFromBuiltIn.size,
            remainingPrefetchQueue = remainingQueue,
        )
    }

    private fun matchesScenario(category: String, scenario: StudyScenario): Boolean {
        if (scenario == StudyScenario.MIXED) return true
        val normalized = category.lowercase()
        return when (scenario) {
            StudyScenario.MIXED -> true
            StudyScenario.SPEC_READING -> normalized.contains("仕様書") || normalized.contains("条件")
            StudyScenario.CODE_COMMENT -> normalized.contains("コード") || normalized.contains("設計") || normalized.contains("注释")
            StudyScenario.INCIDENT_REPORT -> normalized.contains("障害") || normalized.contains("原因") || normalized.contains("bug")
            StudyScenario.TEAMS_CONFIRM -> normalized.contains("teams") || normalized.contains("確認") || normalized.contains("确认")
        }
    }

    private fun normalizeTerm(term: String): String =
        term.trim().replace(Regex("\\s+"), " ").lowercase()

    private companion object {
        const val QUEUE_FILE_NAME = "offline_queue.json"
        const val BUILTIN_ASSET_NAME = "offline_it_jp_deck.json"
    }
}
