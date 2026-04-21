package com.a1157.mobilehub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mikepenz.markdown.m3.Markdown

private val MarkdownTaskRegex = Regex("""^(\s*)([-*]) \[([ xX])] ?(.*)$""")

internal data class MarkdownTaskLine(
    val lineIndex: Int,
    val indent: String,
    val bullet: String,
    val checked: Boolean,
    val text: String,
)

internal sealed interface MarkdownPreviewBlock {
    data class MarkdownBlock(val content: String) : MarkdownPreviewBlock
    data class TaskBlock(val task: MarkdownTaskLine) : MarkdownPreviewBlock
}

internal fun parseMarkdownTaskLine(line: String, lineIndex: Int): MarkdownTaskLine? {
    val match = MarkdownTaskRegex.matchEntire(line) ?: return null
    return MarkdownTaskLine(
        lineIndex = lineIndex,
        indent = match.groupValues[1],
        bullet = match.groupValues[2],
        checked = match.groupValues[3].equals("x", ignoreCase = true),
        text = match.groupValues[4],
    )
}

internal fun buildMarkdownPreviewBlocks(content: String): List<MarkdownPreviewBlock> {
    val blocks = mutableListOf<MarkdownPreviewBlock>()
    val markdownBuffer = mutableListOf<String>()

    fun flushMarkdownBuffer() {
        if (markdownBuffer.any { it.isNotBlank() }) {
            blocks += MarkdownPreviewBlock.MarkdownBlock(markdownBuffer.joinToString("\n"))
        }
        markdownBuffer.clear()
    }

    content.lines().forEachIndexed { index, line ->
        val taskLine = parseMarkdownTaskLine(line, index)
        if (taskLine == null) {
            markdownBuffer += line
        } else {
            flushMarkdownBuffer()
            blocks += MarkdownPreviewBlock.TaskBlock(taskLine)
        }
    }
    flushMarkdownBuffer()
    return blocks
}

internal fun toggleMarkdownTask(content: String, lineIndex: Int): String {
    val lines = content.lines().toMutableList()
    if (lineIndex !in lines.indices) return content

    val taskLine = parseMarkdownTaskLine(lines[lineIndex], lineIndex) ?: return content
    val nextMarker = if (taskLine.checked) " " else "x"
    val separator = if (taskLine.text.isNotEmpty()) " " else ""
    lines[lineIndex] = buildString {
        append(taskLine.indent)
        append(taskLine.bullet)
        append(" [")
        append(nextMarker)
        append("]")
        append(separator)
        append(taskLine.text)
    }
    return lines.joinToString("\n")
}

@Composable
fun MarkdownViewer(
    content: String,
    modifier: Modifier = Modifier,
    emptyText: String = "还没有内容",
    decorated: Boolean = true,
    onContentChange: ((String) -> Unit)? = null,
) {
    if (content.isBlank()) {
        if (decorated) {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .background(
                        brush = Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.10f),
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.04f),
                            ),
                        ),
                        shape = RoundedCornerShape(20.dp),
                    )
                    .padding(horizontal = 16.dp, vertical = 18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "PREVIEW",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        text = "这一页还安静着",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = emptyText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            Text(
                text = emptyText,
                modifier = modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val previewBlocks = remember(content) { buildMarkdownPreviewBlocks(content) }

    if (decorated) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.12f),
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.04f),
                        ),
                    ),
                    shape = RoundedCornerShape(18.dp),
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MarkdownPreviewBlocks(
                blocks = previewBlocks,
                originalContent = content,
                onContentChange = onContentChange,
            )
        }
    } else {
        MarkdownPreviewBlocks(
            blocks = previewBlocks,
            originalContent = content,
            modifier = modifier.fillMaxWidth(),
            onContentChange = onContentChange,
        )
    }
}

@Composable
fun MarkdownPreviewCard(
    content: String,
    modifier: Modifier = Modifier,
    emptyText: String = "还没有内容",
    maxHeight: Dp? = null,
    showFade: Boolean = false,
    onContentChange: ((String) -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f),
                RoundedCornerShape(16.dp),
            )
            .padding(12.dp),
    ) {
        val contentModifier = if (maxHeight != null) {
            Modifier
                .fillMaxWidth()
                .height(maxHeight)
                .clip(RoundedCornerShape(12.dp))
        } else {
            Modifier.fillMaxWidth()
        }

        Box(modifier = contentModifier) {
            MarkdownViewer(
                content = content,
                modifier = Modifier.align(Alignment.TopStart),
                emptyText = emptyText,
                decorated = false,
                onContentChange = onContentChange,
            )

            if (showFade && maxHeight != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(40.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f),
                                ),
                            ),
                        ),
                )
            }
        }
    }
}

@Composable
private fun MarkdownPreviewBlocks(
    blocks: List<MarkdownPreviewBlock>,
    originalContent: String,
    modifier: Modifier = Modifier,
    onContentChange: ((String) -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownPreviewBlock.MarkdownBlock -> Markdown(
                    content = block.content,
                    modifier = Modifier.fillMaxWidth(),
                )

                is MarkdownPreviewBlock.TaskBlock -> MarkdownTaskRow(
                    task = block.task,
                    onToggle = onContentChange?.let { callback ->
                        { callback(toggleMarkdownTask(originalContent, block.task.lineIndex)) }
                    },
                )
            }
        }
    }
}

@Composable
private fun MarkdownTaskRow(
    task: MarkdownTaskLine,
    onToggle: (() -> Unit)?,
) {
    val indentPadding = (task.indent.replace("\t", "  ").length * 8).dp
    val enabled = onToggle != null

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = indentPadding)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (task.checked) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f)
                },
            )
            .clickable(enabled = enabled) { onToggle?.invoke() }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Checkbox(
            checked = task.checked,
            onCheckedChange = if (enabled) {
                { onToggle?.invoke() }
            } else {
                null
            },
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column(
            modifier = Modifier.padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (task.text.isBlank()) {
                Text(
                    text = "未命名任务",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Markdown(
                    content = task.text,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
