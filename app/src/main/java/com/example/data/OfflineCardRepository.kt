package com.example.data

import android.content.Context
import com.example.model.DeckCatalogEntry
import com.example.model.DeckOrigin
import com.example.model.ExpansionTopicPackIds
import com.example.model.ImportSummary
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
    val fromCustomDeckCount: Int,
    val fromBuiltInCount: Int,
    val remainingPrefetchQueue: List<StudyCard>,
)

/**
 * Manages the 3-tier Local-First offline vocabulary pool:
 * 1) Local AI Commute Prefetch Buffer (`filesDir/offline_queue.json`)
 * 2) User-imported Custom Offline Deck (`filesDir/custom_offline_deck.json` — supports 500+ cards without polluting study history)
 * 3) Built-in curated IT Japanese offline decks (`assets/offline_it_jp_deck.json` + all JSON files in `assets/decks/`)
 */
class OfflineCardRepository(context: Context) {

    private val appContext = context.applicationContext
    private val queueFile: File = File(appContext.filesDir, QUEUE_FILE_NAME)
    private val customDeckFile: File = File(appContext.filesDir, CUSTOM_DECK_FILE_NAME)
    private val ioMutex = Mutex()

    @Volatile
    private var cachedBuiltInDeck: List<StudyCard>? = null

    /** 受 ioMutex 保护的 AI 通勤缓冲池内存缓存，避免重复反序列化磁盘 JSON。 */
    private var cachedPrefetchQueue: List<StudyCard>? = null

    /** 受 ioMutex 保护的自建离线词库内存缓存，避免切换掌握/收藏时反复全量读取大词库。 */
    private var cachedCustomDeck: List<StudyCard>? = null

    suspend fun loadPrefetchQueue(): List<StudyCard> = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            readPrefetchQueueLocked()
        }
    }

    suspend fun savePrefetchQueue(cards: List<StudyCard>) = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val snapshot = cards.toList()
            writeCardsFileLocked(queueFile, snapshot)
            cachedPrefetchQueue = snapshot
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

    suspend fun loadCustomOfflineDeck(): List<StudyCard> = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            readCustomDeckLocked()
        }
    }

    suspend fun importCustomOfflineDeck(rawJson: String): ImportSummary = withContext(Dispatchers.IO) {
        val incoming = CardJsonCodec.decodeStoredCards(rawJson)
        if (incoming.isEmpty()) {
            throw IllegalArgumentException("词库文件中未找到有效的卡片数据")
        }

        val builtInTerms = loadBuiltInDeck().map { normalizeTerm(it.targetTerm) }.toSet()

        ioMutex.withLock {
            val existingCustom = readCustomDeckLocked()
            val seenTerms = (existingCustom.map { normalizeTerm(it.targetTerm) } + builtInTerms).toMutableSet()

            val toAdd = mutableListOf<StudyCard>()
            var skippedCount = 0

            for (card in incoming) {
                val key = normalizeTerm(card.targetTerm)
                if (seenTerms.add(key)) {
                    toAdd.add(card.copy(isMastered = false, isFavorite = false))
                } else {
                    skippedCount++
                }
            }

            val merged = existingCustom + toAdd
            writeCardsFileLocked(customDeckFile, merged)
            cachedCustomDeck = merged

            ImportSummary(
                addedCount = toAdd.size,
                skippedCount = skippedCount,
                totalAfterImport = merged.size,
            )
        }
    }

    suspend fun replaceCustomOfflineDeck(cards: List<StudyCard>) = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val snapshot = cards.toList()
            writeCardsFileLocked(customDeckFile, snapshot)
            cachedCustomDeck = snapshot
        }
    }

    suspend fun clearCustomOfflineDeck() = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            writeCardsFileLocked(customDeckFile, emptyList())
            cachedCustomDeck = emptyList()
        }
    }

    suspend fun removeCardFromCustomDeck(normalizedKey: String): Boolean = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val current = readCustomDeckLocked()
            val updated = current.filterNot { normalizeTerm(it.targetTerm) == normalizedKey }
            if (updated.size != current.size) {
                writeCardsFileLocked(customDeckFile, updated)
                cachedCustomDeck = updated
                true
            } else {
                false
            }
        }
    }

    suspend fun removeCardFromPrefetchQueue(normalizedKey: String): Boolean = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val current = readPrefetchQueueLocked()
            val updated = current.filterNot { normalizeTerm(it.targetTerm) == normalizedKey }
            if (updated.size != current.size) {
                writeCardsFileLocked(queueFile, updated)
                cachedPrefetchQueue = updated
                true
            } else {
                false
            }
        }
    }

    suspend fun buildUnifiedCatalog(learnedCards: List<StudyCard>): List<DeckCatalogEntry> = withContext(Dispatchers.IO) {
        val learnedByKey = LinkedHashMap<String, StudyCard>()
        for (card in learnedCards) {
            val key = normalizeTerm(card.targetTerm)
            if (key.isNotEmpty() && key !in learnedByKey) {
                learnedByKey[key] = card
            }
        }

        val (prefetchQueue, customDeck) = ioMutex.withLock {
            readPrefetchQueueLocked() to readCustomDeckLocked()
        }
        val builtInDeck = loadBuiltInDeck()

        val result = ArrayList<DeckCatalogEntry>(
            customDeck.size + prefetchQueue.size + builtInDeck.size + learnedCards.size,
        )
        val seenKeys = HashSet<String>()

        fun appendPool(pool: List<StudyCard>, origin: DeckOrigin) {
            for (rawCard in pool) {
                val key = normalizeTerm(rawCard.targetTerm)
                if (key.isEmpty() || !seenKeys.add(key)) continue
                val liveLearned = learnedByKey[key]
                val effectiveCard = liveLearned ?: rawCard
                result.add(
                    DeckCatalogEntry(
                        normalizedKey = key,
                        card = effectiveCard,
                        origin = origin,
                        learnedCardId = liveLearned?.id,
                        isMastered = liveLearned?.isMastered ?: false,
                        isFavorite = liveLearned?.isFavorite ?: false,
                    ),
                )
            }
        }

        // Order: User-imported custom deck -> AI prefetch buffer -> Built-in curated decks -> Personal AI/sample cards
        appendPool(customDeck, DeckOrigin.CUSTOM)
        appendPool(prefetchQueue, DeckOrigin.PREFETCH)
        appendPool(builtInDeck, DeckOrigin.BUILTIN)
        appendPool(learnedCards, DeckOrigin.PERSONAL)

        result
    }

    suspend fun countAvailableCustomDeckCards(existingCards: List<StudyCard>): Int {
        val learnedTerms = existingCards.map { normalizeTerm(it.targetTerm) }.toSet()
        return loadCustomOfflineDeck().count { normalizeTerm(it.targetTerm) !in learnedTerms }
    }

    suspend fun loadBuiltInDeck(): List<StudyCard> = withContext(Dispatchers.IO) {
        cachedBuiltInDeck?.let { return@withContext it }

        val combined = mutableListOf<StudyCard>()
        val seenTerms = mutableSetOf<String>()

        fun appendFromAsset(assetPath: String) {
            val decoded = runCatching {
                appContext.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { reader ->
                    CardJsonCodec.decodeStoredCards(reader.readText())
                }
            }.getOrElse { emptyList() }
            for (card in decoded) {
                if (seenTerms.add(normalizeTerm(card.targetTerm))) {
                    combined.add(card)
                }
            }
        }

        // Primary built-in deck
        appendFromAsset(BUILTIN_ASSET_NAME)

        // Auto-discover modular expansion decks in assets/decks/*.json
        val extraFiles = runCatching {
            appContext.assets.list(BUILTIN_DECKS_DIR)
                ?.filter { it.endsWith(".json", ignoreCase = true) }
                ?.sorted()
                .orEmpty()
        }.getOrElse { emptyList() }

        for (fileName in extraFiles) {
            appendFromAsset("$BUILTIN_DECKS_DIR/$fileName")
        }

        cachedBuiltInDeck = combined
        combined
    }

    suspend fun countAvailableBuiltInCards(existingCards: List<StudyCard>): Int {
        val learnedTerms = existingCards.map { normalizeTerm(it.targetTerm) }.toSet()
        return loadBuiltInDeck().count { normalizeTerm(it.targetTerm) !in learnedTerms }
    }

    /**
     * Draws up to [batchCount] fresh cards offline:
     * 1) AI Commute Prefetch Pool matching [scenario] (then any unlearned queued card).
     * 2) User-imported Custom Offline Deck (`custom_offline_deck.json`) matching [scenario], then any unlearned.
     * 3) Built-in curated IT Japanese decks (`assets/offline_it_jp_deck.json` + JSON files in `assets/decks/`).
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

        // Pass 2: remaining unlearned queued cards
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

        // Pass 3: User-imported Custom Offline Deck (500+ large deck)
        val neededFromCustom = (batchCount - selectedFromQueue.size).coerceAtLeast(0)
        val selectedFromCustom = mutableListOf<StudyCard>()
        if (neededFromCustom > 0) {
            val customAll = loadCustomOfflineDeck()
            if (customAll.isNotEmpty()) {
                val scenarioMatches = customAll
                    .filter { matchesScenario(it.category, scenario) && normalizeTerm(it.targetTerm) !in learnedTerms }
                    .shuffled()
                for (card in scenarioMatches) {
                    if (selectedFromCustom.size >= neededFromCustom) break
                    selectedFromCustom.add(card)
                    learnedTerms.add(normalizeTerm(card.targetTerm))
                }
                if (selectedFromCustom.size < neededFromCustom) {
                    val anyRemaining = customAll
                        .filter { normalizeTerm(it.targetTerm) !in learnedTerms }
                        .shuffled()
                    for (card in anyRemaining) {
                        if (selectedFromCustom.size >= neededFromCustom) break
                        selectedFromCustom.add(card)
                        learnedTerms.add(normalizeTerm(card.targetTerm))
                    }
                }
            }
        }

        // Pass 4: Built-in curated offline decks
        val neededFromBuiltIn = (batchCount - selectedFromQueue.size - selectedFromCustom.size).coerceAtLeast(0)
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

        val combinedRaw = selectedFromQueue + selectedFromCustom + selectedFromBuiltIn
        val stampedCards = combinedRaw.mapIndexed { idx, card ->
            card.copy(
                id = UUID.randomUUID().toString(),
                createdDate = todayDate,
                createdAtMillis = now + (combinedRaw.size - idx),
                isMastered = false,
                isFavorite = false,
            )
        }

        if (remainingQueue.size != currentQueue.size) {
            savePrefetchQueue(remainingQueue)
        }

        return OfflineDrawResult(
            cards = stampedCards,
            fromPrefetchCount = selectedFromQueue.size,
            fromCustomDeckCount = selectedFromCustom.size,
            fromBuiltInCount = selectedFromBuiltIn.size,
            remainingPrefetchQueue = remainingQueue,
        )
    }

    /**
     * 在 ioMutex 保护下读取 AI 缓冲池（优先命中内存缓存）。
     */
    private fun readPrefetchQueueLocked(): List<StudyCard> {
        return cachedPrefetchQueue ?: readCardsFileLocked(queueFile).also { cachedPrefetchQueue = it }
    }

    /**
     * 在 ioMutex 保护下读取自建离线词库（优先命中内存缓存）。
     */
    private fun readCustomDeckLocked(): List<StudyCard> {
        return cachedCustomDeck ?: readCardsFileLocked(customDeckFile).also { cachedCustomDeck = it }
    }

    private fun readCardsFileLocked(file: File): List<StudyCard> {
        if (!file.exists()) return emptyList()
        val raw = runCatching { file.readText(Charsets.UTF_8) }.getOrNull().orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching { CardJsonCodec.decodeStoredCards(raw) }.getOrElse { emptyList() }
    }

    private fun writeCardsFileLocked(file: File, cards: List<StudyCard>) {
        val encoded = CardJsonCodec.encodeCardsToJson(cards)
        val tempFile = File(appContext.filesDir, "${file.name}.tmp")
        tempFile.writeText(encoded, Charsets.UTF_8)
        // 直接使用 renameTo 原子替换目标文件，避免先 delete() 在异常掉电时丢失原文件
        if (!tempFile.renameTo(file)) {
            file.writeText(encoded, Charsets.UTF_8)
            tempFile.delete()
        }
    }

    @Volatile
    private var cachedExpansionPacks: List<TopicDeckPack>? = null

    /**
     * 加载 5 个后增 N2-N1 专题扩展包（共 451 词），用于方案 B「按需预缓 Gemini 真人语音」。
     */
    suspend fun loadExpansionTopicPacks(): List<TopicDeckPack> = withContext(Dispatchers.IO) {
        cachedExpansionPacks?.let { return@withContext it }
        val loaded = ExpansionTopicPackIds.ORDERED_ASSET_SPECS.mapNotNull { (packId, fileName) ->
            val raw = runCatching {
                appContext.assets.open("$BUILTIN_DECKS_DIR/$fileName")
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
            }.getOrNull().orEmpty()
            if (raw.isBlank()) return@mapNotNull null
            val cards = runCatching { CardJsonCodec.decodeStoredCards(raw) }.getOrElse { emptyList() }
            if (cards.isEmpty()) return@mapNotNull null
            TopicDeckPack(
                packId = packId,
                assetFileName = fileName,
                cards = cards,
            )
        }
        cachedExpansionPacks = loaded
        loaded
    }

    private fun matchesScenario(category: String, scenario: StudyScenario): Boolean =
        matchesScenarioCategory(category, scenario)

    private fun normalizeTerm(term: String): String = normalizeTermKey(term)

    companion object {
        private const val QUEUE_FILE_NAME = "offline_queue.json"
        private const val CUSTOM_DECK_FILE_NAME = "custom_offline_deck.json"
        private const val BUILTIN_ASSET_NAME = "offline_it_jp_deck.json"
        private const val BUILTIN_DECKS_DIR = "decks"

        fun normalizeTermKey(term: String): String = CardJsonCodec.normalizeTermKey(term)

        fun matchesScenarioCategory(category: String, scenario: StudyScenario): Boolean {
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
    }
}

data class TopicDeckPack(
    val packId: String,
    val assetFileName: String,
    val cards: List<StudyCard>,
)

