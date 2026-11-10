package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MarkdownTest {
    @Test
    fun `blocks - headings, paragraphs with their line breaks, lists, quotes, code and rules`() {
        val md = """
            # 標題
            第一行
            第二行

            - 項目一
            * 項目二
            1. 第一步
            > 引言
            ```
            val x = 1
            ```
            ---
        """.trimIndent()
        assertEquals(
            listOf(
                MdBlock.Heading(1, "標題"),
                MdBlock.Paragraph("第一行\n第二行"),
                MdBlock.Item("項目一", null),
                MdBlock.Item("項目二", null),
                MdBlock.Item("第一步", 1),
                MdBlock.Quote("引言"),
                MdBlock.Code("val x = 1"),
                MdBlock.Rule,
            ),
            Markdown.parse(md),
        )
    }

    @Test
    fun `inline - bold, italic, code and links`() {
        assertEquals(
            listOf(
                MdSpan("金幣 "), MdSpan("翻倍", bold = true), MdSpan("、"), MdSpan("限時", italic = true),
                MdSpan("、"), MdSpan("test1", code = true), MdSpan("、"), MdSpan("官網", link = "https://example.com"),
            ),
            Markdown.inline("金幣 **翻倍**、*限時*、`test1`、[官網](https://example.com)"),
        )
        // Not a link without http(s): left as text.
        assertEquals(listOf(MdSpan("[x](javascript:alert)")), Markdown.inline("[x](javascript:alert)"))
        assertEquals("標題\n・金幣 翻倍", Markdown.plain("# 標題\n- 金幣 **翻倍**"))
    }

    @Test
    fun `an uploaded md file - the first heading is the title, else the file name`() {
        assertEquals("雙倍金幣週" to "這週末金幣翻倍", Markdown.announcement("news.md", "﻿# 雙倍金幣週\n\n這週末金幣翻倍\n"))
        assertEquals("0.60.7 更新" to "- 修正存檔\n- 新攤位", Markdown.announcement("0.60.7 更新.md", "- 修正存檔\n- 新攤位"))
        assertNull(Markdown.announcement("empty.md", "  \n "))
    }
}
