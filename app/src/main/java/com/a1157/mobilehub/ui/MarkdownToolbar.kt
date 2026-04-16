package com.a1157.mobilehub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp

private data class MarkdownTool(
    val symbol: String,
    val label: String,
    val tint: Color,
    val apply: () -> Unit,
)

@Composable
fun MarkdownToolbar(
    textFieldValue: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val tools = listOf(
        MarkdownTool("H1", "标题", colorScheme.primary) {
            onValueChange(insertPrefix(textFieldValue, "## "))
        },
        MarkdownTool("B", "加粗", colorScheme.secondary) {
            onValueChange(wrapSelection(textFieldValue, "**", "**"))
        },
        MarkdownTool("I", "斜体", colorScheme.tertiary) {
            onValueChange(wrapSelection(textFieldValue, "_", "_"))
        },
        MarkdownTool("S", "删除", colorScheme.error) {
            onValueChange(wrapSelection(textFieldValue, "~~", "~~"))
        },
        MarkdownTool("•", "列表", colorScheme.primary) {
            onValueChange(insertPrefix(textFieldValue, "- "))
        },
        MarkdownTool("☐", "待办", colorScheme.secondary) {
            onValueChange(insertPrefix(textFieldValue, "- [ ] "))
        },
        MarkdownTool("☑", "完成", colorScheme.tertiary) {
            onValueChange(insertPrefix(textFieldValue, "- [x] "))
        },
        MarkdownTool("❝", "引用", colorScheme.primary) {
            onValueChange(insertPrefix(textFieldValue, "> "))
        },
        MarkdownTool("</>", "代码", colorScheme.secondary) {
            onValueChange(wrapSelection(textFieldValue, "`", "`"))
        },
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        colorScheme.primary.copy(alpha = 0.20f),
                        colorScheme.secondary.copy(alpha = 0.12f),
                        colorScheme.tertiary.copy(alpha = 0.20f),
                    ),
                ),
                shape = RoundedCornerShape(24.dp),
            )
            .background(
                color = colorScheme.surfaceVariant.copy(alpha = 0.16f),
                shape = RoundedCornerShape(24.dp),
            )
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "FORMAT",
                style = MaterialTheme.typography.labelLarge,
                color = colorScheme.secondary,
            )
            Text(
                text = "轻点插入 Markdown，让记录像整理过的手账一样干净。",
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            tools.forEach { tool ->
                MarkdownToolChip(
                    symbol = tool.symbol,
                    label = tool.label,
                    tint = tool.tint,
                    onClick = tool.apply,
                )
            }
        }
    }
}

@Composable
private fun MarkdownToolChip(
    symbol: String,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .widthIn(min = 78.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(tint.copy(alpha = 0.10f))
            .border(1.dp, tint.copy(alpha = 0.20f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = symbol,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = tint,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
        )
    }
}

private fun insertPrefix(
    value: TextFieldValue,
    prefix: String,
): TextFieldValue {
    val text = value.text
    val cursor = value.selection.start.coerceAtLeast(0)
    val safeCursor = cursor.coerceAtMost(text.length)
    val lineStart = text.lastIndexOf('\n', safeCursor - 1).let { if (it < 0) 0 else it + 1 }
    val newText = text.substring(0, lineStart) + prefix + text.substring(lineStart)
    val newCursor = safeCursor + prefix.length
    return value.copy(
        text = newText,
        selection = TextRange(newCursor),
    )
}

private fun wrapSelection(
    value: TextFieldValue,
    before: String,
    after: String,
): TextFieldValue {
    val text = value.text
    val start = value.selection.start.coerceIn(0, text.length)
    val end = value.selection.end.coerceIn(0, text.length)

    return if (start == end) {
        val newText = text.substring(0, start) + before + after + text.substring(start)
        value.copy(
            text = newText,
            selection = TextRange(start + before.length),
        )
    } else {
        val selected = text.substring(start, end)
        val newText = text.substring(0, start) + before + selected + after + text.substring(end)
        value.copy(
            text = newText,
            selection = TextRange(start + before.length, end + before.length),
        )
    }
}
