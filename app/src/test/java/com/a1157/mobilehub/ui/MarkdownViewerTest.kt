package com.a1157.mobilehub.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownViewerTest {
    @Test
    fun buildMarkdownPreviewBlocksSplitsMarkdownAndTaskLines() {
        val content = """
            ## 今天
            - [ ] 第一件事
            
            结尾说明
        """.trimIndent()

        val blocks = buildMarkdownPreviewBlocks(content)

        assertEquals(3, blocks.size)
        assertTrue(blocks[0] is MarkdownPreviewBlock.MarkdownBlock)
        assertTrue(blocks[1] is MarkdownPreviewBlock.TaskBlock)
        assertTrue(blocks[2] is MarkdownPreviewBlock.MarkdownBlock)
        assertEquals(
            "第一件事",
            (blocks[1] as MarkdownPreviewBlock.TaskBlock).task.text,
        )
    }

    @Test
    fun toggleMarkdownTaskFlipsUncheckedLineToChecked() {
        val content = """
            ## 今天
            - [ ] 第一件事
            - [x] 第二件事
        """.trimIndent()

        val updated = toggleMarkdownTask(content, 1)

        assertEquals(
            """
                ## 今天
                - [x] 第一件事
                - [x] 第二件事
            """.trimIndent(),
            updated,
        )
    }

    @Test
    fun toggleMarkdownTaskPreservesIndentAndBulletMarker() {
        val content = """
            - [ ] 顶层
              * [x] 子任务
        """.trimIndent()

        val updated = toggleMarkdownTask(content, 1)

        assertEquals(
            """
                - [ ] 顶层
                  * [ ] 子任务
            """.trimIndent(),
            updated,
        )
    }
}
