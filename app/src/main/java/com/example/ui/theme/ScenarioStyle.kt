package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

data class ScenarioColorTokens(
    val container: Color,
    val content: Color,
    val accent: Color,
)

/**
 * Returns refined, low-saturation semantic colors for each IT Japanese workplace scenario
 * adapting automatically to the active light or dark Material 3 color scheme.
 */
@Composable
fun scenarioColorTokensFor(category: String): ScenarioColorTokens {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val normalized = category.lowercase()

    return when {
        // 障害報告・原因分析 — Warm Coral-Rose
        normalized.contains("障害") || normalized.contains("原因") || normalized.contains("bug") -> {
            if (isDark) {
                ScenarioColorTokens(
                    container = Color(0xFF4A2018),
                    content = Color(0xFFFFC5B8),
                    accent = Color(0xFFFF8A70),
                )
            } else {
                ScenarioColorTokens(
                    container = Color(0xFFFFE4DC),
                    content = Color(0xFF9C3019),
                    accent = Color(0xFFC84B31),
                )
            }
        }

        // コードコメント・設計書 — Cool Teal-Emerald
        normalized.contains("コード") || normalized.contains("設計") || normalized.contains("注释") || normalized.contains("设计") -> {
            if (isDark) {
                ScenarioColorTokens(
                    container = Color(0xFF0E4540),
                    content = Color(0xFF99F6E4),
                    accent = Color(0xFF5EEAD4),
                )
            } else {
                ScenarioColorTokens(
                    container = Color(0xFFCCFBF1),
                    content = Color(0xFF0F625B),
                    accent = Color(0xFF0F766E),
                )
            }
        }

        // Teams 仕様確認 — Refined Amber-Ochre
        normalized.contains("teams") || normalized.contains("確認") || normalized.contains("确认") || normalized.contains("slack") -> {
            if (isDark) {
                ScenarioColorTokens(
                    container = Color(0xFF47330B),
                    content = Color(0xFFFDE68A),
                    accent = Color(0xFFFBBF24),
                )
            } else {
                ScenarioColorTokens(
                    container = Color(0xFFFEF3C7),
                    content = Color(0xFF8C5308),
                    accent = Color(0xFFD97706),
                )
            }
        }

        // 仕様書読解 / Default — Deep Indigo
        else -> {
            ScenarioColorTokens(
                container = MaterialTheme.colorScheme.primaryContainer,
                content = MaterialTheme.colorScheme.onPrimaryContainer,
                accent = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/**
 * Refined warm amber-gold semantic tokens for starred / favorite flashcards and the Favorites view,
 * harmonized with the Tokyo Tech Stationery × HyperOS 4 palette in both light and dark themes.
 */
@Composable
fun favoriteColorTokens(): ScenarioColorTokens {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return if (isDark) {
        ScenarioColorTokens(
            container = Color(0xFF47330B),
            content = Color(0xFFFDE68A),
            accent = Color(0xFFFBBF24),
        )
    } else {
        ScenarioColorTokens(
            container = Color(0xFFFEF3C7),
            content = Color(0xFF92400E),
            accent = Color(0xFFD97706),
        )
    }
}
