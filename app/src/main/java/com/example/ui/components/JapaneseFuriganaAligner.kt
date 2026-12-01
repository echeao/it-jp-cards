package com.example.ui.components

import kotlin.math.abs

enum class FuriganaSegmentKind {
    KANJI,
    KANA,
    ASCII_OR_NUMBER,
    PUNCTUATION,
}

data class FuriganaSegment(
    val text: String,
    val furigana: String? = null,
    val kind: FuriganaSegmentKind,
)

/**
 * Zero-dependency Japanese Kanji-to-Furigana (Ruby) alignment engine.
 *
 * Aligns a surface Japanese term or sentence against its full kana reading using
 * globally optimal dynamic programming:
 * - Only KANJI runs receive [FuriganaSegment.furigana].
 * - Hiragana, katakana, English/ASCII acronyms, numbers, and punctuation always have
 *   `furigana = null` so their ruby track stays cleanly empty.
 * - Includes IT Japanese English acronym & number pronunciation tables to split
 *   adjacent kanji + ASCII/digits cleanly (e.g. `決済APIから`, `PM間で`, `100文字を超える`).
 * - Falls back safely to unannotated segments if input kana is missing or severely corrupted.
 */
object JapaneseFuriganaAligner {

    private enum class TokenKind {
        KANJI,
        HIRAGANA,
        KATAKANA,
        ASCII_ALPHA,
        DIGITS,
        PUNCTUATION,
    }

    private data class SurfaceToken(
        val text: String,
        val kind: TokenKind,
        val normalizedHiragana: String = "",
        val candidateReadings: List<String> = emptyList(),
    )

    private const val INF = 1_000_000_000

    private val ignorableKanaChars = setOf(
        ' ', '　', '\t', '\n',
        '〜', '～', '~', '・', '、', '。', ',', '.', '，', '．',
        '/', '／', '(', ')', '（', '）', '[', ']', '［', '］',
        '「', '」', '『', '』', '【', '】', '〈', '〉', '《', '》',
        '!', '！', '?', '？', ':', '：', ';', '；',
        '-', '‐', '‑', '–', '—', '―', '+', '＋', '=', '＝',
        '_', '＿', '*', '＊', '#', '＃', '%', '％', '&', '＆',
        '"', '\'', '“', '”', '‘', '’', '…', '‥',
    )

    private val sentenceBarrierKanaChars = setOf(
        '、', '。', '！', '？', '!', '?', '/', '／',
        '「', '」', '『', '』', '（', '）', '(', ')',
    )

    // Standard Japanese katakana/hiragana readings for Latin letters A..Z
    private val letterReadings: Map<Char, List<String>> = mapOf(
        'a' to listOf("えー", "えい", "あ"),
        'b' to listOf("びー", "び"),
        'c' to listOf("しー", "し"),
        'd' to listOf("でぃー", "でー", "でぃ"),
        'e' to listOf("いー", "い"),
        'f' to listOf("えふ"),
        'g' to listOf("じー", "じ"),
        'h' to listOf("えいち", "えっち"),
        'i' to listOf("あい"),
        'j' to listOf("じぇー", "じぇい"),
        'k' to listOf("けー", "けい"),
        'l' to listOf("える"),
        'm' to listOf("えむ"),
        'n' to listOf("えぬ", "ん"),
        'o' to listOf("おー", "おう"),
        'p' to listOf("ぴー", "ぴ"),
        'q' to listOf("きゅー", "きゅう"),
        'r' to listOf("あーる"),
        's' to listOf("えす"),
        't' to listOf("てぃー", "てー", "てぃ"),
        'u' to listOf("ゆー", "ゆう"),
        'v' to listOf("ぶい", "ヴい"),
        'w' to listOf("だぶりゅー", "だぶりゅう"),
        'x' to listOf("えっくす"),
        'y' to listOf("わい"),
        'z' to listOf("ぜっと", "ずぃー"),
    )

    // Common IT English words & acronyms that are pronounced as words or have irregular readings
    private val itWordReadings: Map<String, List<String>> = mapOf(
        "api" to listOf("えーぴーあい", "えいぴーあい"),
        "db" to listOf("でぃーびー", "でーびー"),
        "pm" to listOf("ぴーえむ"),
        "pr" to listOf("ぴーあーる"),
        "ui" to listOf("ゆーあい"),
        "ux" to listOf("ゆーえっくす"),
        "id" to listOf("あいでぃー", "あいでぃ", "あいでー"),
        "ip" to listOf("あいぴー"),
        "os" to listOf("おーえす"),
        "pc" to listOf("ぴーしー"),
        "qa" to listOf("きゅーえー", "きゅーえい"),
        "ci" to listOf("しーあい"),
        "cd" to listOf("しーでぃー"),
        "se" to listOf("えすいー"),
        "it" to listOf("あいてぃー", "あいてー"),
        "ai" to listOf("えーあい", "えいあい"),
        "ml" to listOf("えむえる"),
        "io" to listOf("あいおー"),
        "vm" to listOf("ぶいえむ"),
        "k8s" to listOf("くばねてぃす", "くーばねてぃす", "けーえいとえす"),
        "sql" to listOf("えすきゅーえる", "しーくえる"),
        "nosql" to listOf("のーえすきゅーえる"),
        "json" to listOf("じぇいそん", "じぇーそん"),
        "yaml" to listOf("やむる"),
        "xml" to listOf("えっくすえむえる"),
        "csv" to listOf("しーえすぶい"),
        "html" to listOf("えいちてぃーえむえる"),
        "css" to listOf("しーえすえす"),
        "http" to listOf("えいちてぃーてぃーぴー"),
        "https" to listOf("えいちてぃーてぃーぴーえす"),
        "url" to listOf("ゆーあーるえる"),
        "uri" to listOf("ゆーあーるあい"),
        "dns" to listOf("でぃーえぬえす"),
        "tls" to listOf("てぃーえるえす"),
        "ssl" to listOf("えすえすえる"),
        "ssh" to listOf("えすえすえいち"),
        "vpn" to listOf("ぶいぴーえぬ"),
        "cdn" to listOf("しーでぃーえぬ"),
        "tcp" to listOf("てぃーしーぴー"),
        "udp" to listOf("ゆーでぃーぴー"),
        "jwt" to listOf("じょっと", "じぇーだぶりゅーてぃー", "じぇいだぶりゅーてぃー"),
        "oom" to listOf("おーおーえむ"),
        "cpu" to listOf("しーぴーゆー"),
        "gpu" to listOf("じーぴーゆー"),
        "ram" to listOf("らむ"),
        "sdk" to listOf("えすでぃーけー"),
        "cli" to listOf("しーえるあい"),
        "gui" to listOf("じーゆーあい"),
        "sre" to listOf("えすあーるいー"),
        "sla" to listOf("えすえるえー", "えすえるえい"),
        "slo" to listOf("えすえるおー"),
        "sli" to listOf("えすえるあい"),
        "ses" to listOf("えすいーえす"),
        "uat" to listOf("ゆーえーてぃー", "ゆーえいてぃー"),
        "e2e" to listOf("いーとぅーいー", "いーつーいー"),
        "aws" to listOf("えーだぶりゅーえす"),
        "gcp" to listOf("じーしーぴー"),
        "vpc" to listOf("ぶいぴーしー"),
        "iam" to listOf("あいえーえむ", "あいあむ"),
        "waf" to listOf("わふ", "だぶりゅーえーえふ"),
        "kms" to listOf("けーえむえす"),
        "sso" to listOf("えすえすおー"),
        "rds" to listOf("あーるでぃーえす"),
        "ecs" to listOf("いーしーえす"),
        "eks" to listOf("いーけーえす"),
        "sqs" to listOf("えすきゅーえす"),
        "sns" to listOf("えすえぬえす"),
        "alb" to listOf("えーえるびー"),
        "elb" to listOf("いーえるびー"),
        "rbac" to listOf("あーるばっく", "あーるびーえーしー"),
        "cors" to listOf("こーず", "しーおーあーるえす"),
        "csrf" to listOf("しーさーふ", "しーえすあーるえふ"),
        "xss" to listOf("えっくすえすえす", "くろすさいとすくりぷてぃんぐ"),
        "ddos" to listOf("でぃーどす"),
        "dos" to listOf("どす"),
        "crud" to listOf("くらっど"),
        "rest" to listOf("れすと"),
        "grpc" to listOf("じーあーるぴーしー"),
        "rpc" to listOf("あーるぴーしー"),
        "orm" to listOf("おーあーるえむ"),
        "dto" to listOf("でぃーてぃーおー"),
        "dao" to listOf("だお", "でぃーえーおー"),
        "mvp" to listOf("えむぶいぴー"),
        "poc" to listOf("ぽっく", "ぴーおーしー"),
        "wip" to listOf("うぃっぷ", "だぶりゅーあいぴー"),
        "lgtm" to listOf("えるじーてぃーえむ"),
        "mttr" to listOf("えむてぃーてぃーあーる"),
        "mtbf" to listOf("えむてぃーびーえふ"),
        "rto" to listOf("あーるてぃーおー"),
        "rpo" to listOf("あーるぴーおー"),
        "ttl" to listOf("てぃーてぃーえる"),
        "kpi" to listOf("けーぴーあい"),
        "okr" to listOf("おーけーあーる"),
        "faq" to listOf("えふえーきゅー"),
        "nda" to listOf("えぬでぃーえー"),
        "rfp" to listOf("あーるえふぴー"),
        "wbs" to listOf("だぶりゅーびーえす"),
        "saas" to listOf("さーす"),
        "paas" to listOf("ぱーす"),
        "iaas" to listOf("いあーす", "あいあーす"),
        "b2b" to listOf("びーとぅーびー", "びーつーびー"),
        "b2c" to listOf("びーとぅーしー", "びーつーしー"),
        "tdd" to listOf("てぃーでぃーでぃー"),
        "ddd" to listOf("でぃーでぃーでぃー"),
        "dry" to listOf("どらい"),
        "acid" to listOf("あしっど"),
        "uuid" to listOf("ゆーゆーあいでぃー"),
        "utf" to listOf("ゆーてぃーえふ"),
        "ascii" to listOf("あすきー"),
        "dom" to listOf("どむ"),
        "spa" to listOf("えすぴーえー"),
        "ssr" to listOf("えすえすあーる"),
        "oauth" to listOf("おーおーす", "おーあうす"),
        "git" to listOf("ぎっと"),
        "github" to listOf("ぎっとはぶ"),
        "gitlab" to listOf("ぎっとらぼ"),
        "docker" to listOf("どっかー"),
        "kubernetes" to listOf("くーばねてぃす", "くばねてぃす"),
        "linux" to listOf("りなっくす"),
        "java" to listOf("じゃば"),
        "kotlin" to listOf("ことりん"),
        "python" to listOf("ぱいそん"),
        "redis" to listOf("れでぃす"),
        "kafka" to listOf("かふか"),
        "nginx" to listOf("えんじんえっくす"),
        "wiki" to listOf("うぃき"),
        "teams" to listOf("ちーむず"),
        "slack" to listOf("すらっく"),
        "jira" to listOf("じら"),
        "excel" to listOf("えくせる"),
        "word" to listOf("わーど"),
        "pdf" to listOf("ぴーでぃーえふ"),
        "web" to listOf("うぇぶ"),
        "app" to listOf("あぷり", "あっぷ"),
        "bug" to listOf("ばぐ"),
        "log" to listOf("ろぐ"),
        "null" to listOf("ぬる", "なる"),
        "true" to listOf("とぅるー"),
        "false" to listOf("ふぉるす"),
        "get" to listOf("げっと"),
        "post" to listOf("ぽすと"),
        "put" to listOf("ぷっと"),
        "patch" to listOf("ぱっち"),
        "delete" to listOf("でりーと"),
        "cron" to listOf("くーろん", "くろん"),
        "pod" to listOf("ぽっど"),
        "node" to listOf("のーど"),
        "prod" to listOf("ぷろっど"),
        "stg" to listOf("すてーじんぐ", "えすてぃーじー"),
        "dev" to listOf("でぶ"),
        "test" to listOf("てすと"),
        "mock" to listOf("もっく"),
        "stub" to listOf("すたぶ"),
        "diff" to listOf("でぃふ"),
        "cache" to listOf("きゃっしゅ"),
        "lock" to listOf("ろっく"),
        "sync" to listOf("しんく"),
        "async" to listOf("えいしんく", "あしんく"),
        "error" to listOf("えらー"),
        "warn" to listOf("わーん"),
        "info" to listOf("いんふぉ"),
        "debug" to listOf("でばっぐ"),
        "fatal" to listOf("ふぇいたる"),
        "timeout" to listOf("たいむあうと"),
        "retry" to listOf("りとらい"),
        "batch" to listOf("ばっち"),
        "index" to listOf("いんでっくす"),
        "queue" to listOf("きゅー"),
        "webhook" to listOf("うぇぶふっく"),
        "graphql" to listOf("ぐらふきゅーえる"),
        "terraform" to listOf("てらふぉーむ"),
        "ansible" to listOf("あんしぶる"),
        "jenkins" to listOf("じぇんきんす"),
        "datadog" to listOf("でーたどっぐ"),
        "prometheus" to listOf("ぷろめてうす"),
        "grafana" to listOf("ぐらふぁな"),
        "sentry" to listOf("せんとりー"),
        "figma" to listOf("ふぃぐま"),
        "notion" to listOf("のーしょん"),
        "backlog" to listOf("ばっくろぐ"),
        "redmine" to listOf("れっどまいん"),
        "conflu" to listOf("こんふる"),
        "confluence" to listOf("こんふるえんす"),
        "zoom" to listOf("ずーむ"),
        "google" to listOf("ぐーぐる"),
        "azure" to listOf("あじゅーる"),
        "spring" to listOf("すぷりんぐ"),
        "react" to listOf("りあくと"),
        "vue" to listOf("びゅー"),
        "next" to listOf("ねくすと"),
        "type" to listOf("たいぷ"),
        "script" to listOf("すくりぷと"),
        "typescript" to listOf("たいぷすくりぷと"),
        "javascript" to listOf("じゃばすくりぷと"),
        "mysql" to listOf("まいえすきゅーえる"),
        "postgres" to listOf("ぽすぐれ"),
        "postgresql" to listOf("ぽすとぐれえすきゅーえる"),
        "mongodb" to listOf("もんごでぃーびー"),
        "s3" to listOf("えすすりー"),
        "ec2" to listOf("いーしーつー"),
        "ng" to listOf("えぬじー"),
        "ok" to listOf("おーけー"),
        "cc" to listOf("しーしー"),
        "bcc" to listOf("びーしーしー"),
        "asap" to listOf("えーえすえーぴー", "あさっぷ"),
        "tbd" to listOf("てぃーびーでぃー"),
        "tba" to listOf("てぃーびーえー"),
        "eta" to listOf("いーてぃーえー"),
        "fyi" to listOf("えふわいあい"),
        "eol" to listOf("いーおーえる"),
        "eos" to listOf("いーおーえす"),
        "oomkiller" to listOf("おーおーえむきらー"),
    )

    fun containsKanji(text: String): Boolean = text.any { isKanji(it) }

    fun align(surface: String, rawKanaReading: String): List<FuriganaSegment> {
        if (surface.isEmpty()) return emptyList()
        val tokens = tokenize(surface)
        if (tokens.none { it.kind == TokenKind.KANJI } || rawKanaReading.isBlank()) {
            return tokensToUnannotatedSegments(tokens)
        }

        val normalizedKana = normalizeReadingStream(rawKanaReading)
        if (normalizedKana.isEmpty()) {
            return tokensToUnannotatedSegments(tokens)
        }

        val tCount = tokens.size
        val kLen = normalizedKana.length

        // Guard against pathological inputs
        if (tCount > 240 || kLen > 600) {
            return tokensToUnannotatedSegments(tokens)
        }

        val dp = Array(tCount + 1) { IntArray(kLen + 1) { INF } }
        val prevT = Array(tCount + 1) { IntArray(kLen + 1) { -1 } }
        val prevK = Array(tCount + 1) { IntArray(kLen + 1) { -1 } }

        dp[0][0] = 0

        for (i in 0..tCount) {
            for (j in 0..kLen) {
                val curCost = dp[i][j]
                if (curCost >= INF) continue

                // Allow skipping stray ignorable punctuation/whitespace in the kana stream
                if (j < kLen && normalizedKana[j] in ignorableKanaChars) {
                    val skipCost = curCost + 2
                    if (skipCost < dp[i][j + 1]) {
                        dp[i][j + 1] = skipCost
                        prevT[i][j + 1] = i
                        prevK[i][j + 1] = j
                    }
                }

                if (i == tCount) continue
                val token = tokens[i]

                when (token.kind) {
                    TokenKind.HIRAGANA, TokenKind.KATAKANA -> {
                        val matches = matchKanaAnchor(token.normalizedHiragana, normalizedKana, j)
                        for ((endJ, penalty) in matches) {
                            val nextCost = curCost + penalty
                            if (nextCost < dp[i + 1][endJ]) {
                                dp[i + 1][endJ] = nextCost
                                prevT[i + 1][endJ] = i
                                prevK[i + 1][endJ] = j
                            }
                        }
                    }

                    TokenKind.PUNCTUATION -> {
                        // Case 1: surface punctuation matches current kana char (or normalized equivalent)
                        if (j < kLen && isMatchingPunctuation(token.text[0], normalizedKana[j])) {
                            val nextCost = curCost
                            if (nextCost < dp[i + 1][j + 1]) {
                                dp[i + 1][j + 1] = nextCost
                                prevT[i + 1][j + 1] = i
                                prevK[i + 1][j + 1] = j
                            }
                        }
                        // Case 2: surface punctuation omitted from kana reading (e.g. "〜に限り" vs "にかぎり")
                        val omitPenalty = if (token.text[0] in sentenceBarrierKanaChars) 4 else 1
                        if (curCost + omitPenalty < dp[i + 1][j]) {
                            dp[i + 1][j] = curCost + omitPenalty
                            prevT[i + 1][j] = i
                            prevK[i + 1][j] = j
                        }
                        // Case 3: decimal point / slash / plus pronounced in kana
                        for (spoken in spokenPunctuationReadings(token.text[0])) {
                            val matches = matchKanaAnchor(spoken, normalizedKana, j)
                            for ((endJ, penalty) in matches) {
                                val nextCost = curCost + 2 + penalty
                                if (nextCost < dp[i + 1][endJ]) {
                                    dp[i + 1][endJ] = nextCost
                                    prevT[i + 1][endJ] = i
                                    prevK[i + 1][endJ] = j
                                }
                            }
                        }
                    }

                    TokenKind.ASCII_ALPHA, TokenKind.DIGITS -> {
                        // 1. Exact/fuzzy match against known Japanese readings (or literal ASCII/digits)
                        for (candidate in token.candidateReadings) {
                            val matches = matchKanaAnchor(candidate, normalizedKana, j)
                            for ((endJ, penalty) in matches) {
                                val nextCost = curCost + penalty
                                if (nextCost < dp[i + 1][endJ]) {
                                    dp[i + 1][endJ] = nextCost
                                    prevT[i + 1][endJ] = i
                                    prevK[i + 1][endJ] = j
                                }
                            }
                        }
                        // 2. Fallback variable consumption for unknown English/numeric words (still ruby = null)
                        val maxFallback = (token.text.length * 4 + 4).coerceAtMost(24)
                        val maxEnd = (j + maxFallback).coerceAtMost(kLen)
                        // Allow 0 consumption with high penalty (e.g., decorative tag omitted from kana)
                        val zeroCost = curCost + 28
                        if (zeroCost < dp[i + 1][j]) {
                            dp[i + 1][j] = zeroCost
                            prevT[i + 1][j] = i
                            prevK[i + 1][j] = j
                        }
                        for (endJ in (j + 1)..maxEnd) {
                            if (normalizedKana[endJ - 1] in sentenceBarrierKanaChars) break
                            val spanLen = endJ - j
                            val fallbackCost = curCost + 18 + spanLen * 2
                            if (fallbackCost < dp[i + 1][endJ]) {
                                dp[i + 1][endJ] = fallbackCost
                                prevT[i + 1][endJ] = i
                                prevK[i + 1][endJ] = j
                            }
                        }
                    }

                    TokenKind.KANJI -> {
                        val kanjiLen = token.text.length
                        val maxReadingLen = (kanjiLen * 6 + 2).coerceAtMost(40)
                        val maxEnd = (j + maxReadingLen).coerceAtMost(kLen)
                        for (endJ in (j + 1)..maxEnd) {
                            val lastChar = normalizedKana[endJ - 1]
                            if (lastChar in sentenceBarrierKanaChars) break
                            val spanLen = endJ - j
                            // Soft length prior: ~2.0 kana per kanji
                            val deviationPenalty = abs(spanLen * 10 - kanjiLen * 20) / 8
                            val extraLongPenalty = if (spanLen > kanjiLen * 4) (spanLen - kanjiLen * 4) * 5 else 0
                            val nextCost = curCost + 1 + deviationPenalty + extraLongPenalty
                            if (nextCost < dp[i + 1][endJ]) {
                                dp[i + 1][endJ] = nextCost
                                prevT[i + 1][endJ] = i
                                prevK[i + 1][endJ] = j
                            }
                        }
                    }
                }
            }
        }

        if (dp[tCount][kLen] >= INF) {
            return tokensToUnannotatedSegments(tokens)
        }

        // Backtrack to recover per-token kana spans
        val tokenReadings = arrayOfNulls<String>(tCount)
        var ci = tCount
        var cj = kLen
        while (ci > 0 || cj > 0) {
            val pi = prevT[ci][cj]
            val pj = prevK[ci][cj]
            if (pi < 0 || pj < 0) {
                return tokensToUnannotatedSegments(tokens)
            }
            if (pi == ci - 1) {
                if (tokens[pi].kind == TokenKind.KANJI) {
                    val rawSlice = normalizedKana.substring(pj, cj).trim()
                    if (rawSlice.isEmpty() || rawSlice.length > tokens[pi].text.length * 7 + 4) {
                        return tokensToUnannotatedSegments(tokens)
                    }
                    tokenReadings[pi] = rawSlice
                }
            }
            ci = pi
            cj = pj
        }

        return tokens.mapIndexed { index, token ->
            when (token.kind) {
                TokenKind.KANJI -> FuriganaSegment(
                    text = token.text,
                    furigana = tokenReadings[index]?.takeIf { it.isNotBlank() },
                    kind = FuriganaSegmentKind.KANJI,
                )

                TokenKind.HIRAGANA, TokenKind.KATAKANA -> FuriganaSegment(
                    text = token.text,
                    furigana = null,
                    kind = FuriganaSegmentKind.KANA,
                )

                TokenKind.ASCII_ALPHA, TokenKind.DIGITS -> FuriganaSegment(
                    text = token.text,
                    furigana = null,
                    kind = FuriganaSegmentKind.ASCII_OR_NUMBER,
                )

                TokenKind.PUNCTUATION -> FuriganaSegment(
                    text = token.text,
                    furigana = null,
                    kind = FuriganaSegmentKind.PUNCTUATION,
                )
            }
        }
    }

    private fun tokensToUnannotatedSegments(tokens: List<SurfaceToken>): List<FuriganaSegment> {
        return tokens.map { token ->
            val kind = when (token.kind) {
                TokenKind.KANJI -> FuriganaSegmentKind.KANJI
                TokenKind.HIRAGANA, TokenKind.KATAKANA -> FuriganaSegmentKind.KANA
                TokenKind.ASCII_ALPHA, TokenKind.DIGITS -> FuriganaSegmentKind.ASCII_OR_NUMBER
                TokenKind.PUNCTUATION -> FuriganaSegmentKind.PUNCTUATION
            }
            FuriganaSegment(text = token.text, furigana = null, kind = kind)
        }
    }

    private fun tokenize(surface: String): List<SurfaceToken> {
        val result = mutableListOf<SurfaceToken>()
        var idx = 0
        val len = surface.length
        while (idx < len) {
            val ch = surface[idx]
            when {
                isKanji(ch) -> {
                    val start = idx
                    idx++
                    while (idx < len && isKanji(surface[idx])) idx++
                    result += SurfaceToken(
                        text = surface.substring(start, idx),
                        kind = TokenKind.KANJI,
                    )
                }

                isHiragana(ch) -> {
                    val start = idx
                    idx++
                    while (idx < len && (isHiragana(surface[idx]) || surface[idx] == 'ー')) idx++
                    val sub = surface.substring(start, idx)
                    result += SurfaceToken(
                        text = sub,
                        kind = TokenKind.HIRAGANA,
                        normalizedHiragana = toHiraganaString(sub),
                    )
                }

                isKatakana(ch) -> {
                    val start = idx
                    idx++
                    while (idx < len && (isKatakana(surface[idx]) || surface[idx] == 'ー')) idx++
                    val sub = surface.substring(start, idx)
                    result += SurfaceToken(
                        text = sub,
                        kind = TokenKind.KATAKANA,
                        normalizedHiragana = toHiraganaString(sub),
                    )
                }

                isAsciiLetter(ch) -> {
                    // Keep alphanumeric IT tokens like K8s, S3, EC2, E2E, B2B, B2C, HTTP2 together when known
                    val start = idx
                    idx++
                    while (idx < len && isAsciiLetter(surface[idx])) idx++
                    val alphaOnly = surface.substring(start, idx)
                    // Check if followed by digits forming a known IT compound (e.g., S3, EC2, K8s, B2B, E2E)
                    val probeEnd = scanAlphanumericCompoundEnd(surface, start, idx)
                    if (probeEnd > idx) {
                        val compound = surface.substring(start, probeEnd)
                        val lower = normalizeAscii(compound).lowercase()
                        if (lower in itWordReadings) {
                            idx = probeEnd
                            result += SurfaceToken(
                                text = compound,
                                kind = TokenKind.ASCII_ALPHA,
                                candidateReadings = buildAsciiCandidates(compound),
                            )
                            continue
                        }
                    }
                    result += SurfaceToken(
                        text = alphaOnly,
                        kind = TokenKind.ASCII_ALPHA,
                        candidateReadings = buildAsciiCandidates(alphaOnly),
                    )
                }

                isDigit(ch) -> {
                    val start = idx
                    idx++
                    while (idx < len && isDigit(surface[idx])) idx++
                    val sub = surface.substring(start, idx)
                    result += SurfaceToken(
                        text = sub,
                        kind = TokenKind.DIGITS,
                        candidateReadings = buildDigitCandidates(sub),
                    )
                }

                else -> {
                    // Single punctuation/symbol token for fine-grained matching
                    result += SurfaceToken(
                        text = ch.toString(),
                        kind = TokenKind.PUNCTUATION,
                    )
                    idx++
                }
            }
        }
        return result
    }

    private fun scanAlphanumericCompoundEnd(surface: String, start: Int, afterAlpha: Int): Int {
        var idx = afterAlpha
        val len = surface.length
        while (idx < len && (isDigit(surface[idx]) || isAsciiLetter(surface[idx]))) {
            idx++
            if (idx - start > 6) break
        }
        return idx
    }

    private fun buildAsciiCandidates(raw: String): List<String> {
        val ascii = normalizeAscii(raw).lowercase()
        val candidates = LinkedHashSet<String>()
        // 1. Literal lowercase match (in case kanaReading preserved ASCII)
        candidates += ascii
        // 2. Curated IT dictionary readings
        itWordReadings[ascii]?.let { candidates.addAll(it) }
        // 3. Letter-by-letter Japanese spelling for acronyms (length 1..6)
        if (ascii.length in 1..6 && ascii.all { it in 'a'..'z' }) {
            var expanded = listOf("")
            for (c in ascii) {
                val options = letterReadings[c] ?: listOf(c.toString())
                val next = ArrayList<String>(expanded.size * options.size)
                for (prefix in expanded) {
                    for (opt in options) {
                        next += prefix + opt
                        if (next.size >= 16) break
                    }
                    if (next.size >= 16) break
                }
                expanded = next
            }
            candidates.addAll(expanded)
        }
        return candidates.toList()
    }

    private fun buildDigitCandidates(rawDigits: String): List<String> {
        val ascii = normalizeAscii(rawDigits)
        val candidates = LinkedHashSet<String>()
        // Literal digits in case kana kept Arabic numerals
        candidates += ascii

        val value = ascii.toLongOrNull() ?: return candidates.toList()
        if (value in 0L..99_999L) {
            candidates.addAll(japaneseNumberReadings(value.toInt()))
        }
        // Digit-by-digit readings for status codes / short codes like 403, 404, 500, 503
        if (ascii.length in 2..4) {
            val digitSingle = mapOf(
                '0' to listOf("ぜろ", "まる", "れい"),
                '1' to listOf("いち"),
                '2' to listOf("に", "にー"),
                '3' to listOf("さん"),
                '4' to listOf("よん", "し"),
                '5' to listOf("ご", "ごー"),
                '6' to listOf("ろく"),
                '7' to listOf("なな", "しち"),
                '8' to listOf("はち"),
                '9' to listOf("きゅう", "く"),
            )
            var expanded = listOf("")
            for (d in ascii) {
                val opts = digitSingle[d] ?: continue
                val next = ArrayList<String>()
                for (prefix in expanded) {
                    for (o in opts) {
                        next += prefix + o
                        if (next.size >= 12) break
                    }
                    if (next.size >= 12) break
                }
                expanded = next
            }
            candidates.addAll(expanded)
        }
        return candidates.toList()
    }

    private fun japaneseNumberReadings(n: Int): List<String> {
        val out = LinkedHashSet<String>()
        when (n) {
            0 -> out.addAll(listOf("ぜろ", "れい", "まる"))
            1 -> out.addAll(listOf("いち", "いっ", "ひと", "ついたち"))
            2 -> out.addAll(listOf("に", "ふた", "ふつ"))
            3 -> out.addAll(listOf("さん", "みっ", "み"))
            4 -> out.addAll(listOf("よん", "し", "よ", "よっ"))
            5 -> out.addAll(listOf("ご", "いつ"))
            6 -> out.addAll(listOf("ろく", "ろっ", "むっ", "むい"))
            7 -> out.addAll(listOf("なな", "しち", "なの"))
            8 -> out.addAll(listOf("はち", "はっ", "やっ", "よう"))
            9 -> out.addAll(listOf("きゅう", "く", "ここの"))
            10 -> out.addAll(listOf("じゅう", "じゅっ", "じっ", "とお"))
            20 -> out.addAll(listOf("にじゅう", "にじゅっ", "はつか", "はたち"))
            else -> {
                if (n < 100) {
                    val tens = n / 10
                    val ones = n % 10
                    val tensPrefixes = when (tens) {
                        1 -> listOf("じゅう")
                        4 -> listOf("よんじゅう", "しじゅう")
                        7 -> listOf("ななじゅう", "しちじゅう")
                        9 -> listOf("きゅうじゅう", "くじゅう")
                        else -> listOf(basicDigitCore(tens) + "じゅう")
                    }
                    if (ones == 0) {
                        for (tp in tensPrefixes) {
                            out += tp
                            out += tp.dropLast(1) + "っ" // e.g. 30分 -> さんじゅっぷん
                        }
                    } else {
                        val onesList = when (ones) {
                            1 -> listOf("いち", "いっ")
                            4 -> listOf("よん", "し", "よ")
                            6 -> listOf("ろく", "ろっ")
                            7 -> listOf("なな", "しち")
                            8 -> listOf("はち", "はっ")
                            9 -> listOf("きゅう", "く")
                            else -> listOf(basicDigitCore(ones))
                        }
                        for (tp in tensPrefixes) {
                            for (op in onesList) {
                                out += tp + op
                            }
                        }
                    }
                } else if (n < 1000) {
                    val hundreds = n / 100
                    val rem = n % 100
                    val hPrefixes = when (hundreds) {
                        1 -> listOf("ひゃく", "ひゃっ")
                        3 -> listOf("さんびゃく", "さんびゃっ")
                        6 -> listOf("ろっぴゃく", "ろっぴゃっ")
                        8 -> listOf("はっぴゃく", "はっぴゃっ")
                        else -> listOf(basicDigitCore(hundreds) + "ひゃく")
                    }
                    if (rem == 0) {
                        out.addAll(hPrefixes)
                    } else {
                        val remList = japaneseNumberReadings(rem).take(4)
                        for (hp in hPrefixes.take(1)) {
                            for (r in remList) out += hp + r
                        }
                    }
                } else if (n < 10_000) {
                    val thousands = n / 1000
                    val rem = n % 1000
                    val tPrefixes = when (thousands) {
                        1 -> listOf("せん", "いっせん")
                        3 -> listOf("さんぜん")
                        8 -> listOf("はっせん")
                        else -> listOf(basicDigitCore(thousands) + "せん")
                    }
                    if (rem == 0) {
                        out.addAll(tPrefixes)
                    } else {
                        val remList = japaneseNumberReadings(rem).take(3)
                        for (tp in tPrefixes.take(1)) {
                            for (r in remList) out += tp + r
                        }
                    }
                }
            }
        }
        return out.toList()
    }

    private fun basicDigitCore(d: Int): String = when (d) {
        1 -> "いち"
        2 -> "に"
        3 -> "さん"
        4 -> "よん"
        5 -> "ご"
        6 -> "ろく"
        7 -> "なな"
        8 -> "はち"
        9 -> "きゅう"
        else -> ""
    }

    /**
     * Matches [expected] (normalized hiragana or ascii) starting at [startIdx] inside [kana].
     * Returns candidate `(endIdx, penalty)` pairs, preferring exact matches (`penalty = 0`)
     * while gracefully tolerating standard Japanese kana orthographic equivalences
     * (`は/わ`, `へ/え`, `を/お`, `づ/ず`, `ぢ/じ`, long vowel `ー` vs `あ/い/う/え/お`, `ヴ/ぶ`).
     */
    private fun matchKanaAnchor(
        expected: String,
        kana: String,
        startIdx: Int,
    ): List<Pair<Int, Int>> {
        if (expected.isEmpty()) return listOf(startIdx to 0)
        // Fast path: exact substring match
        if (startIdx + expected.length <= kana.length &&
            kana.regionMatches(startIdx, expected, 0, expected.length)
        ) {
            return listOf((startIdx + expected.length) to 0)
        }

        // Small bounded fuzzy search (e.g. ユーザー vs ゆうざあ, フェーズ vs ふぇえず, は vs わ)
        val results = mutableMapOf<Int, Int>()
        fun dfs(eIdx: Int, kIdx: Int, penalty: Int, prevChar: Char) {
            if (penalty > 12) return
            if (eIdx == expected.length) {
                val prevBest = results[kIdx]
                if (prevBest == null || penalty < prevBest) {
                    results[kIdx] = penalty
                }
                return
            }
            if (kIdx >= kana.length) return

            val ec = expected[eIdx]
            val kc = kana[kIdx]

            if (ec == kc) {
                dfs(eIdx + 1, kIdx + 1, penalty, ec)
                return
            }

            // Allow skipping stray space in kana inside a long katakana phrase
            if (kc == ' ' || kc == '　' || kc == '・') {
                dfs(eIdx, kIdx + 1, penalty + 2, prevChar)
            }

            // Equivalence: long vowel mark 'ー' <-> vowel kana (あ/い/う/え/お)
            if (ec == 'ー' && isLongVowelKana(kc)) {
                dfs(eIdx + 1, kIdx + 1, penalty + 2, ec)
            }
            if (kc == 'ー' && isLongVowelKana(ec)) {
                dfs(eIdx + 1, kIdx + 1, penalty + 2, ec)
            }

            // Equivalence: standard Japanese particle/dakuten pairs
            if (isEquivalentKanaPair(ec, kc)) {
                dfs(eIdx + 1, kIdx + 1, penalty + 3, ec)
            }

            // Special katakana-to-hiragana phonetic combos:
            // e.g. ヴ(ゔ) <-> ぶ, ヴァ/ヴィ/ヴェ/ヴォ <-> ば/び/べ/ぼ or ぶぁ/ぶぃ
            if (ec == 'ゔ' && kc == 'ぶ') {
                dfs(eIdx + 1, kIdx + 1, penalty + 3, ec)
            }
            if (ec == 'ぶ' && kc == 'ゔ') {
                dfs(eIdx + 1, kIdx + 1, penalty + 3, ec)
            }
        }

        dfs(0, startIdx, 0, '\u0000')
        return results.entries.map { it.key to it.value }
    }

    private fun isLongVowelKana(ch: Char): Boolean =
        ch == 'あ' || ch == 'い' || ch == 'う' || ch == 'え' || ch == 'お'

    private fun isEquivalentKanaPair(a: Char, b: Char): Boolean {
        return (a == 'は' && b == 'わ') || (a == 'わ' && b == 'は') ||
            (a == 'へ' && b == 'え') || (a == 'え' && b == 'へ') ||
            (a == 'を' && b == 'お') || (a == 'お' && b == 'を') ||
            (a == 'づ' && b == 'ず') || (a == 'ず' && b == 'づ') ||
            (a == 'ぢ' && b == 'じ') || (a == 'じ' && b == 'ぢ')
    }

    private fun isMatchingPunctuation(surfaceChar: Char, kanaChar: Char): Boolean {
        if (surfaceChar == kanaChar) return true
        return when (surfaceChar) {
            '〜', '～', '~' -> kanaChar == '〜' || kanaChar == '～' || kanaChar == '~'
            '/', '／' -> kanaChar == '/' || kanaChar == '／'
            '(', '（' -> kanaChar == '(' || kanaChar == '（'
            ')', '）' -> kanaChar == ')' || kanaChar == '）'
            ',', '、', '，' -> kanaChar == ',' || kanaChar == '、' || kanaChar == '，'
            '.', '。', '．' -> kanaChar == '.' || kanaChar == '。' || kanaChar == '．'
            ' ', '　' -> kanaChar == ' ' || kanaChar == '　'
            else -> false
        }
    }

    private fun spokenPunctuationReadings(ch: Char): List<String> = when (ch) {
        '.', '．' -> listOf("てん", "どっと", "ぽいんと")
        '%', '％' -> listOf("ぱーせんと")
        '+', '＋' -> listOf("ぷらす")
        '-', 'ー', '‐' -> listOf("まいなす", "はいふん")
        '&', '＆' -> listOf("あんど")
        else -> emptyList()
    }

    private fun normalizeReadingStream(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw.trim()) {
            sb.append(
                when {
                    ch in '\u30A1'..'\u30F4' -> (ch.code - 0x60).toChar()
                    ch == 'ヴ' -> 'ゔ'
                    ch in 'A'..'Z' -> ch.lowercaseChar()
                    ch in 'Ａ'..'Ｚ' -> (ch.code - 'Ａ'.code + 'a'.code).toChar()
                    ch in 'ａ'..'ｚ' -> (ch.code - 'ａ'.code + 'a'.code).toChar()
                    ch in '０'..'９' -> (ch.code - '０'.code + '0'.code).toChar()
                    else -> ch
                },
            )
        }
        return sb.toString()
    }

    private fun toHiraganaString(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s) {
            sb.append(
                when {
                    ch in '\u30A1'..'\u30F4' -> (ch.code - 0x60).toChar()
                    ch == 'ヴ' -> 'ゔ'
                    else -> ch
                },
            )
        }
        return sb.toString()
    }

    private fun normalizeAscii(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s) {
            sb.append(
                when (ch) {
                    in 'Ａ'..'Ｚ' -> (ch.code - 'Ａ'.code + 'A'.code).toChar()
                    in 'ａ'..'ｚ' -> (ch.code - 'ａ'.code + 'a'.code).toChar()
                    in '０'..'９' -> (ch.code - '０'.code + '0'.code).toChar()
                    else -> ch
                },
            )
        }
        return sb.toString()
    }

    internal fun isKanji(ch: Char): Boolean {
        val code = ch.code
        return (code in 0x4E00..0x9FFF) ||
            (code in 0x3400..0x4DBF) ||
            (code in 0xF900..0xFAFF) ||
            ch == '々' || ch == '〆' || ch == '〇' || ch == 'ヶ' || ch == 'ヵ'
    }

    private fun isHiragana(ch: Char): Boolean = ch.code in 0x3041..0x3096 || ch == 'ゝ' || ch == 'ゞ'

    private fun isKatakana(ch: Char): Boolean = ch.code in 0x30A1..0x30F4 || ch == 'ヴ' || ch == 'ヽ' || ch == 'ヾ'

    private fun isAsciiLetter(ch: Char): Boolean =
        ch in 'A'..'Z' || ch in 'a'..'z' || ch in 'Ａ'..'Ｚ' || ch in 'ａ'..'ｚ'

    private fun isDigit(ch: Char): Boolean = ch in '0'..'9' || ch in '０'..'９'
}
