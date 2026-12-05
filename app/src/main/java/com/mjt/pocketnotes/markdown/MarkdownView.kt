package com.mjt.pocketnotes.markdown

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mjt.pocketnotes.ui.theme.AppColors
import com.mjt.pocketnotes.ui.theme.Radii

/** Renders parsed Markdown with the design system's type scale. */
@Composable
fun MarkdownView(
    source: String,
    colors: AppColors,
    textScale: Float = 1f,
    onToggleChecklist: ((Int) -> Unit)? = null,
) {
    val document = androidx.compose.runtime.remember(source) { Markdown.parse(source) }
    Column(Modifier.fillMaxWidth()) {
        document.blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> {
                    Spacer(Modifier.height(if (block.level <= 2) 12.dp else 8.dp))
                    Text(
                        inlineAnnotated(block.text, colors),
                        color = colors.textPrimary,
                        style = TextStyle(
                            fontSize = when (block.level) {
                                1 -> 25.sp; 2 -> 21.sp; 3 -> 18.sp; else -> 16.sp
                            } * textScale,
                            lineHeight = when (block.level) {
                                1 -> 32.sp; 2 -> 28.sp; 3 -> 24.sp; else -> 22.sp
                            } * textScale,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.3).sp,
                        ),
                    )
                }
                is MdBlock.Paragraph -> {
                    Spacer(Modifier.height(7.dp))
                    Text(
                        inlineAnnotated(block.text, colors),
                        color = colors.textPrimary,
                        style = TextStyle(fontSize = 15.5.sp * textScale, lineHeight = 25.sp * textScale),
                    )
                }
                is MdBlock.Bullet -> Row(Modifier.padding(start = 4.dp, top = 5.dp)) {
                    Text(
                        if (block.marker == "\u2022") "\u2022" else "${block.marker}.",
                        color = colors.textTertiary,
                        fontSize = 15.sp * textScale,
                        modifier = Modifier.width(20.dp),
                    )
                    Text(
                        inlineAnnotated(block.text, colors),
                        color = colors.textPrimary,
                        style = TextStyle(fontSize = 15.5.sp * textScale, lineHeight = 23.sp * textScale),
                    )
                }
                is MdBlock.Checklist -> Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(Radii.xs)
                        .then(if (onToggleChecklist != null) Modifier.clickable { onToggleChecklist(block.index) } else Modifier)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        Modifier
                            .padding(top = 1.dp)
                            .size(17.dp)
                            .clip(CircleShape)
                            .background(if (block.checked) colors.accent else colors.surfaceRaised)
                            .border(1.dp, if (block.checked) colors.accent else colors.outlineStrong, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (block.checked) Icon(Icons.Default.Check, null, tint = colors.onAccent, modifier = Modifier.size(11.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        inlineAnnotated(block.text, colors),
                        color = if (block.checked) colors.textTertiary else colors.textPrimary,
                        style = TextStyle(
                            fontSize = 15.5.sp * textScale,
                            lineHeight = 23.sp * textScale,
                            textDecoration = if (block.checked) TextDecoration.LineThrough else null,
                        ),
                    )
                }
                is MdBlock.Quote -> Row(
                    Modifier.padding(vertical = 6.dp).fillMaxWidth(),
                ) {
                    Box(
                        Modifier
                            .width(2.dp)
                            .heightIn(min = 20.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(colors.accent.copy(alpha = 0.5f)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        inlineAnnotated(block.text, colors),
                        color = colors.textSecondary,
                        style = TextStyle(fontSize = 15.sp * textScale, lineHeight = 24.sp * textScale, fontStyle = FontStyle.Italic),
                    )
                }
                is MdBlock.Code -> {
                    Spacer(Modifier.height(8.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(Radii.sm)
                            .background(colors.surfaceSunken)
                            .border(1.dp, colors.outline, Radii.sm)
                            .padding(12.dp),
                    ) {
                        Text(
                            block.code,
                            color = colors.textPrimary,
                            style = TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.5.sp * textScale,
                                lineHeight = 19.sp * textScale,
                            ),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                }
                MdBlock.Rule -> {
                    Spacer(Modifier.height(12.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.outline))
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

private fun inlineAnnotated(text: String, colors: AppColors): AnnotatedString {
    val runs = Markdown.inline(text)
    return buildAnnotatedString {
        runs.forEach { run ->
            withStyle(
                SpanStyle(
                    fontWeight = if (run.bold) FontWeight.SemiBold else null,
                    fontStyle = if (run.italic) FontStyle.Italic else null,
                    textDecoration = when {
                        run.strike && run.link != null -> TextDecoration.combine(
                            listOf(TextDecoration.LineThrough, TextDecoration.Underline),
                        )
                        run.strike -> TextDecoration.LineThrough
                        run.link != null -> TextDecoration.Underline
                        else -> null
                    },
                    fontFamily = if (run.code) FontFamily.Monospace else null,
                    background = if (run.highlight) colors.accent.copy(alpha = 0.22f) else androidx.compose.ui.graphics.Color.Unspecified,
                    color = if (run.link != null) colors.accent else androidx.compose.ui.graphics.Color.Unspecified,
                ),
            ) { append(run.text) }
        }
    }
}
