package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.example.ui.theme.AppMotion
import com.example.ui.theme.LocalReducedMotion
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

private val noLineStartChars = setOf(
    '、', '。', '，', '．', ',', '.', '！', '？', '!', '?', '：', '；', ':', ';',
    '）', ')', '」', '』', '】', '》', '〉', '〕', ']', '・', 'ー', '…', '‥',
    'ぁ', 'ぃ', 'ぅ', 'ぇ', 'ぉ', 'っ', 'ゃ', 'ゅ', 'ょ', 'ゎ',
    'ァ', 'ィ', 'ゥ', 'ェ', 'ォ', 'ッ', 'ャ', 'ュ', 'ョ', 'ヮ', 'ヶ', 'ヵ',
)

private val noLineEndChars = setOf(
    '（', '(', '「', '『', '【', '《', '〈', '〔', '[',
)

private data class RubyAtom(
    val baseText: String,
    val rubyText: String?,
    val isHighlighted: Boolean,
    val keepWithPrevious: Boolean,
    val keepWithNext: Boolean,
)

private data class MeasuredRubyAtom(
    val atom: RubyAtom,
    val baseResult: TextLayoutResult,
    val rubyResult: TextLayoutResult?,
    val baseWidth: Float,
    val rubyWidth: Float,
    val leftPad: Float,
    val effectiveWidth: Float,
    val baseHeight: Float,
    val baseBaseline: Float,
    val rubyHeight: Float,
)

private data class RubyLine(
    val atoms: List<MeasuredRubyAtom>,
    val width: Float,
    val baseHeight: Float,
    val baseBaseline: Float,
    val rubyTrackHeight: Float,
) {
    val totalHeight: Float get() = rubyTrackHeight + baseHeight
}

/**
 * High-performance, single-node Jetpack Compose Japanese Ruby (Furigana) text renderer.
 *
 * - Draws furigana centered directly above kanji runs while leaving hiragana, katakana,
 *   English acronyms, numbers, and punctuation completely clean above.
 * - Aligns every character on a line to the exact mathematical typographic baseline.
 * - Applies Japanese Kinsoku (禁則処理) wrapping so punctuation never strands at line start.
 * - Smoothly fades out furigana and collapses ruby track height when [showKana] is toggled off.
 * - Supports continuous rounded target-term highlight backdrops for example sentences.
 */
@Composable
fun FuriganaText(
    text: String,
    kanaReading: String,
    showKana: Boolean,
    style: TextStyle,
    color: Color,
    rubyColor: Color,
    modifier: Modifier = Modifier,
    rubyStyle: TextStyle? = null,
    highlightRanges: List<IntRange> = emptyList(),
    highlightBackgroundColor: Color = Color.Transparent,
    highlightTextColor: Color = color,
    highlightRubyColor: Color = rubyColor,
    highlightFontWeight: FontWeight = FontWeight.Bold,
    rubyGap: Dp = 1.dp,
    lineGap: Dp = 3.dp,
    maxLines: Int = Int.MAX_VALUE,
) {
    val reducedMotion = LocalReducedMotion.current
    val segments = remember(text, kanaReading) {
        JapaneseFuriganaAligner.align(text, kanaReading)
    }
    val hasAnyRuby = remember(segments) {
        segments.any { !it.furigana.isNullOrEmpty() }
    }
    val atoms = remember(segments, highlightRanges) {
        buildRubyAtoms(segments, highlightRanges)
    }

    val targetProgress = if (showKana && hasAnyRuby) 1f else 0f
    val rubyProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = if (reducedMotion) {
            tween(durationMillis = AppMotion.DURATION_INSTANT)
        } else if (targetProgress > 0.5f) {
            tween(durationMillis = AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)
        } else {
            tween(durationMillis = AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)
        },
        label = "furigana_ruby_progress",
    )

    val normalBaseStyle = remember(style, color) {
        style.copy(color = color)
    }
    val highlightedBaseStyle = remember(style, highlightTextColor, highlightFontWeight) {
        style.copy(color = highlightTextColor, fontWeight = highlightFontWeight)
    }

    val resolvedRubyStyle = remember(rubyStyle, style, rubyColor) {
        if (rubyStyle != null) {
            rubyStyle.copy(color = rubyColor)
        } else {
            val baseSp = if (style.fontSize.isSpecified) style.fontSize.value else 16f
            // 收敛注音假名字号并附加微负字距，减轻单汉字注音撑开正文造成的断层空白
            val rubySp = (baseSp * 0.42f).coerceIn(8.5f, 12f)
            style.copy(
                fontSize = rubySp.sp,
                lineHeight = (rubySp * 1.15f).sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = (-0.25).sp,
                color = rubyColor,
            )
        }
    }
    val highlightedRubyStyle = remember(resolvedRubyStyle, highlightRubyColor) {
        resolvedRubyStyle.copy(color = highlightRubyColor, fontWeight = FontWeight.SemiBold)
    }

    val textMeasurer = rememberTextMeasurer(cacheSize = 96)

    // Hold latest computed lines from measure pass for draw pass within the same frame
    val layoutHolder = remember { arrayOfNulls<List<RubyLine>>(1) }

    Spacer(
        modifier = modifier
            .semantics {
                this.text = AnnotatedString(text)
            }
            .layout { measurable, constraints ->
                val maxWidthPx = if (constraints.hasBoundedWidth) {
                    constraints.maxWidth.toFloat().coerceAtLeast(1f)
                } else {
                    Float.POSITIVE_INFINITY
                }
                val rubyGapPx = rubyGap.toPx()
                val lineGapPx = lineGap.toPx()
                // 极简水平安全边距，防止相邻汉字注音粘连的同时不拉宽正文间距
                val rubyHorizontalPadPx = 0.5.dp.toPx()

                // 先完成基础正文与振假名的尺寸测量，再根据邻接字符计算 JIS 风格 Ruby 借位（Overhang）
                val rawBaseResults = atoms.map { atom ->
                    val bStyle = if (atom.isHighlighted) highlightedBaseStyle else normalBaseStyle
                    textMeasurer.measure(
                        text = atom.baseText,
                        style = bStyle,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                val rawRubyResults = atoms.map { atom ->
                    if (!atom.rubyText.isNullOrEmpty()) {
                        val rStyle = if (atom.isHighlighted) highlightedRubyStyle else resolvedRubyStyle
                        textMeasurer.measure(
                            text = atom.rubyText,
                            style = rStyle,
                            maxLines = 1,
                            softWrap = false,
                        )
                    } else {
                        null
                    }
                }

                // 若相邻字符为无注音的假名/标点，允许振假名向邻位适度借出，消除「に 準拠 する」式正文断层空白
                val measuredAtoms = atoms.mapIndexed { index, atom ->
                    val baseRes = rawBaseResults[index]
                    val rubyRes = rawRubyResults[index]
                    val baseW = baseRes.size.width.toFloat()
                    val rubyW = rubyRes?.size?.width?.toFloat() ?: 0f

                    val extraTotal = if (rubyRes != null) {
                        ((rubyW + rubyHorizontalPadPx * 2f) - baseW).coerceAtLeast(0f)
                    } else {
                        0f
                    }
                    val halfExtra = extraTotal / 2f

                    val prevCanOverhang = index > 0 && rawRubyResults[index - 1] == null
                    val nextCanOverhang = index < atoms.lastIndex && rawRubyResults[index + 1] == null
                    val maxLeftBorrow = if (prevCanOverhang) {
                        (rawBaseResults[index - 1].size.width.toFloat() * 0.68f).coerceAtLeast(0f)
                    } else {
                        0f
                    }
                    val maxRightBorrow = if (nextCanOverhang) {
                        (rawBaseResults[index + 1].size.width.toFloat() * 0.68f).coerceAtLeast(0f)
                    } else {
                        0f
                    }

                    val targetLeftPad = (halfExtra - maxLeftBorrow).coerceAtLeast(0f)
                    val targetRightPad = (halfExtra - maxRightBorrow).coerceAtLeast(0f)
                    val leftPad = lerp(0f, targetLeftPad, rubyProgress)
                    val rightPad = lerp(0f, targetRightPad, rubyProgress)
                    val effectiveW = baseW + leftPad + rightPad

                    MeasuredRubyAtom(
                        atom = atom,
                        baseResult = baseRes,
                        rubyResult = rubyRes,
                        baseWidth = baseW,
                        rubyWidth = rubyW,
                        leftPad = leftPad,
                        effectiveWidth = effectiveW,
                        baseHeight = baseRes.size.height.toFloat(),
                        baseBaseline = baseRes.firstBaseline,
                        rubyHeight = rubyRes?.size?.height?.toFloat() ?: 0f,
                    )
                }

                val lines = wrapIntoLines(
                    measured = measuredAtoms,
                    maxWidthPx = maxWidthPx,
                    rubyProgress = rubyProgress,
                    rubyGapPx = rubyGapPx,
                    maxLines = maxLines,
                )
                layoutHolder[0] = lines

                val contentWidth = lines.maxOfOrNull { it.width } ?: 0f
                val contentHeight = if (lines.isEmpty()) {
                    0f
                } else {
                    lines.sumOf { it.totalHeight.toDouble() }.toFloat() +
                        lineGapPx * (lines.size - 1).coerceAtLeast(0)
                }

                val finalWidth = ceil(contentWidth).roundToInt()
                    .coerceIn(constraints.minWidth, constraints.maxWidth)
                val finalHeight = ceil(contentHeight).roundToInt()
                    .coerceIn(constraints.minHeight, constraints.maxHeight)

                val placeable = measurable.measure(
                    constraints.copy(
                        minWidth = finalWidth,
                        maxWidth = finalWidth,
                        minHeight = finalHeight,
                        maxHeight = finalHeight,
                    ),
                )
                layout(finalWidth, finalHeight) {
                    placeable.place(0, 0)
                }
            }
            .drawBehind {
                val lines = layoutHolder[0] ?: return@drawBehind
                val rubyGapPx = rubyGap.toPx()
                val lineGapPx = lineGap.toPx()
                val highlightCornerPx = 4.dp.toPx()
                val highlightPadXPx = 2.dp.toPx()
                val highlightInsetYPx = 1.dp.toPx()
                val glideOffsetPx = (1f - rubyProgress) * 3.dp.toPx()

                var cursorY = 0f
                for (line in lines) {
                    val baseTopY = cursorY + line.rubyTrackHeight
                    val baselineY = baseTopY + line.baseBaseline

                    // 1. Draw continuous rounded highlight backdrop behind base text spans
                    if (highlightBackgroundColor != Color.Transparent) {
                        var runX = 0f
                        var hlStartX = -1f
                        var hlEndX = -1f
                        for (item in line.atoms) {
                            if (item.atom.isHighlighted) {
                                if (hlStartX < 0f) hlStartX = runX
                                hlEndX = runX + item.effectiveWidth
                            } else if (hlStartX >= 0f) {
                                drawRoundRect(
                                    color = highlightBackgroundColor,
                                    topLeft = Offset(
                                        x = (hlStartX - highlightPadXPx).coerceAtLeast(0f),
                                        y = baseTopY + highlightInsetYPx,
                                    ),
                                    size = Size(
                                        width = (hlEndX - hlStartX + highlightPadXPx * 2f)
                                            .coerceAtMost(size.width),
                                        height = (line.baseHeight - highlightInsetYPx * 2f)
                                            .coerceAtLeast(2f),
                                    ),
                                    cornerRadius = CornerRadius(highlightCornerPx, highlightCornerPx),
                                )
                                hlStartX = -1f
                                hlEndX = -1f
                            }
                            runX += item.effectiveWidth
                        }
                        if (hlStartX >= 0f) {
                            drawRoundRect(
                                color = highlightBackgroundColor,
                                topLeft = Offset(
                                    x = (hlStartX - highlightPadXPx).coerceAtLeast(0f),
                                    y = baseTopY + highlightInsetYPx,
                                ),
                                size = Size(
                                    width = (hlEndX - hlStartX + highlightPadXPx * 2f)
                                        .coerceAtMost(size.width),
                                    height = (line.baseHeight - highlightInsetYPx * 2f)
                                        .coerceAtLeast(2f),
                                ),
                                cornerRadius = CornerRadius(highlightCornerPx, highlightCornerPx),
                            )
                        }
                    }

                    // 2. Draw base characters aligned on baseline & furigana centered directly above kanji
                    var cursorX = 0f
                    for (item in line.atoms) {
                        val baseX = cursorX + item.leftPad
                        val baseY = baselineY - item.baseBaseline
                        drawText(
                            textLayoutResult = item.baseResult,
                            topLeft = Offset(baseX, baseY),
                        )

                        val rubyRes = item.rubyResult
                        if (rubyRes != null && rubyProgress > 0.01f) {
                            val rawRubyX = baseX + (item.baseWidth - item.rubyWidth) / 2f
                            val maxRubyX = (size.width - item.rubyWidth).coerceAtLeast(0f)
                            val rubyX = rawRubyX.coerceIn(0f, maxRubyX)
                            val rawRubyY = (baseTopY - rubyGapPx - item.rubyHeight) + glideOffsetPx
                            val rubyY = rawRubyY.coerceAtLeast(cursorY)
                            drawText(
                                textLayoutResult = rubyRes,
                                topLeft = Offset(rubyX, rubyY),
                                alpha = rubyProgress.coerceIn(0f, 1f),
                            )
                        }
                        cursorX += item.effectiveWidth
                    }

                    cursorY += line.totalHeight + lineGapPx
                }
            },
    )
}

private fun buildRubyAtoms(
    segments: List<FuriganaSegment>,
    highlightRanges: List<IntRange>,
): List<RubyAtom> {
    if (segments.isEmpty()) return emptyList()
    val atoms = ArrayList<RubyAtom>(segments.size * 2)
    var charOffset = 0

    for (segment in segments) {
        val segLen = segment.text.length
        val segRange = charOffset until (charOffset + segLen)

        when (segment.kind) {
            FuriganaSegmentKind.KANJI -> {
                // Keep kanji + its furigana together as one atomic ruby unit
                val highlighted = isRangeHighlighted(segRange, highlightRanges)
                atoms += RubyAtom(
                    baseText = segment.text,
                    rubyText = segment.furigana,
                    isHighlighted = highlighted,
                    keepWithPrevious = false,
                    keepWithNext = false,
                )
            }

            FuriganaSegmentKind.ASCII_OR_NUMBER -> {
                // Keep English acronyms / numbers unbroken unless a highlight boundary splits them
                var subStart = 0
                while (subStart < segLen) {
                    val curHl = isCharHighlighted(charOffset + subStart, highlightRanges)
                    var subEnd = subStart + 1
                    while (subEnd < segLen && isCharHighlighted(charOffset + subEnd, highlightRanges) == curHl) {
                        subEnd++
                    }
                    atoms += RubyAtom(
                        baseText = segment.text.substring(subStart, subEnd),
                        rubyText = null,
                        isHighlighted = curHl,
                        keepWithPrevious = false,
                        keepWithNext = false,
                    )
                    subStart = subEnd
                }
            }

            FuriganaSegmentKind.KANA, FuriganaSegmentKind.PUNCTUATION -> {
                // Character-level wrapping for smooth Japanese prose flow with Kinsoku flags
                for (i in 0 until segLen) {
                    val ch = segment.text[i]
                    val hl = isCharHighlighted(charOffset + i, highlightRanges)
                    atoms += RubyAtom(
                        baseText = ch.toString(),
                        rubyText = null,
                        isHighlighted = hl,
                        keepWithPrevious = ch in noLineStartChars,
                        keepWithNext = ch in noLineEndChars,
                    )
                }
            }
        }

        charOffset += segLen
    }
    return atoms
}

private fun isCharHighlighted(index: Int, ranges: List<IntRange>): Boolean =
    ranges.any { index in it }

private fun isRangeHighlighted(segRange: IntRange, ranges: List<IntRange>): Boolean =
    ranges.any { r -> r.first <= segRange.last && segRange.first <= r.last }

private fun wrapIntoLines(
    measured: List<MeasuredRubyAtom>,
    maxWidthPx: Float,
    rubyProgress: Float,
    rubyGapPx: Float,
    maxLines: Int,
): List<RubyLine> {
    if (measured.isEmpty() || maxLines <= 0) return emptyList()

    // Group atoms according to Japanese Kinsoku rules
    val groups = mutableListOf<List<MeasuredRubyAtom>>()
    var idx = 0
    while (idx < measured.size) {
        val group = mutableListOf(measured[idx])
        idx++
        while (idx < measured.size) {
            val prev = group.last()
            val cur = measured[idx]
            if (prev.atom.keepWithNext || cur.atom.keepWithPrevious) {
                group += cur
                idx++
            } else {
                break
            }
        }
        groups += group
    }

    val lines = mutableListOf<RubyLine>()
    val currentLine = mutableListOf<MeasuredRubyAtom>()
    var currentWidth = 0f

    fun flushLine() {
        if (currentLine.isEmpty()) return
        val maxBaseH = currentLine.maxOf { it.baseHeight }
        val maxBaseline = currentLine.maxOf { it.baseBaseline }
        val maxRubyH = currentLine.maxOf { it.rubyHeight }
        val rubyTrackH = if (maxRubyH > 0f) (maxRubyH + rubyGapPx) * rubyProgress else 0f
        lines += RubyLine(
            atoms = currentLine.toList(),
            width = currentWidth,
            baseHeight = maxBaseH,
            baseBaseline = maxBaseline,
            rubyTrackHeight = rubyTrackH,
        )
        currentLine.clear()
        currentWidth = 0f
    }

    for (group in groups) {
        if (lines.size >= maxLines) break
        val groupWidth = group.sumOf { it.effectiveWidth.toDouble() }.toFloat()

        if (currentLine.isNotEmpty() && currentWidth + groupWidth > maxWidthPx) {
            flushLine()
            if (lines.size >= maxLines) break
        }

        if (groupWidth <= maxWidthPx || currentLine.isEmpty()) {
            // If even a single group exceeds maxWidthPx (very narrow container), break atom-by-atom
            if (groupWidth > maxWidthPx && group.size > 1) {
                for (item in group) {
                    if (lines.size >= maxLines) break
                    if (currentLine.isNotEmpty() && currentWidth + item.effectiveWidth > maxWidthPx) {
                        flushLine()
                        if (lines.size >= maxLines) break
                    }
                    currentLine += item
                    currentWidth += item.effectiveWidth
                }
            } else {
                currentLine.addAll(group)
                currentWidth += groupWidth
            }
        }
    }

    if (lines.size < maxLines) {
        flushLine()
    }

    return lines
}
