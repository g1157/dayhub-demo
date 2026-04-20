package com.a1157.mobilehub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mikepenz.markdown.m3.Markdown

@Composable
fun MarkdownViewer(
    content: String,
    modifier: Modifier = Modifier,
    emptyText: String = "还没有内容",
    decorated: Boolean = true,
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
            Markdown(
                content = content,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    } else {
        Markdown(
            content = content,
            modifier = modifier.fillMaxWidth(),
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
