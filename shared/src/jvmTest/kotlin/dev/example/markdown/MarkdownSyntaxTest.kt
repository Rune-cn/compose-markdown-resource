package dev.example.markdown

import com.hrm.markdown.parser.ast.*
import com.hrm.markdown.parser.html.HtmlRenderer
import kotlin.math.roundToInt
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownSyntaxTest {
    private fun html(source: String, dialect: MarkdownDialect = MarkdownDialect.GFM) =
        HtmlRenderer().render(parseDocument(source, dialect))

    @Test
    fun commonMarkDoesNotApplyGfmExtensions() {
        val output = html("- [X] completed\n\n[TOC]\n\n~~word~~ www.example.net", MarkdownDialect.CommonMark)
        assertFalse(output.contains("checkbox"))
        assertTrue(output.contains("[X] completed"))
        assertTrue(output.contains("<p>[TOC]</p>"))
        assertTrue(output.contains("~~word~~ www.example.net"))
    }

    @Test
    fun nestedStrongAndSingleAndDoubleStrike() {
        val text = html("****one**** ~two **3**~ ~~four~~ ~~~five~~~")
        assertTrue(text.contains("<strong><strong>one</strong></strong>"))
        assertTrue(text.contains("<del>two <strong>3</strong></del>"))
        assertTrue(text.contains("<del>four</del> ~~~five~~~"))
        val nested = parseDocument("~two **3**~", MarkdownDialect.GFM).children.single() as Paragraph
        val deleted = nested.children.single() as Strikethrough
        assertTrue(deleted.children.all { it.parent === deleted })
    }

    @Test
    fun preservesDelimiterAndCodeBoundariesInNestedTables() {
        val text = html("> Caption\n> |A|B|\n> |:-|-:|\n> |`a \\| b`|x\\|y|\n")
        assertTrue(text.contains("<p>Caption</p>\n<table>"))
        assertTrue(text.contains("<th align=\"left\">A</th>"))
        assertTrue(text.contains("<th align=\"right\">B</th>"))
        assertTrue(text.contains("<td align=\"left\"><code>a | b</code></td>"))
        assertTrue(text.contains("<td align=\"right\">x|y</td>"))
    }

    @Test
    fun checksTableWidthsAndTermination() {
        assertFalse(html("a | b\n|--|\n|c|").contains("<table>"))
        assertFalse(html("a | b\n|--|--|\n").contains("<tbody>"))
        val text = html("|a|b|\n|--|--|\nsolo\n\nnext\n")
        assertTrue(text.contains("<td>solo</td>\n<td></td>"))
        assertTrue(text.endsWith("</table>\n<p>next</p>\n"))
    }

    @Test
    fun autolinksKeepLabelsWithoutNestingInsideCodeOrLinks() {
        val output = html("www.example.net/a(1)). me+doc@test.org `www.example.org` [a@b.org](other)")
        assertTrue(output.contains("""<a href="http://www.example.net/a(1)">www.example.net/a(1)</a>)."""))
        assertTrue(output.contains("""<a href="mailto:me+doc@test.org">me+doc@test.org</a>"""))
        assertTrue(output.contains("<code>www.example.org</code>"))
        assertTrue(output.contains("""<a href="other">a@b.org</a>"""))
        assertFalse(html("foo@bar.test_ test@localhost").contains("<a "))
    }

    @Test
    fun disallowedTagsAreEscapedButCodeLiteralsRemainCode() {
        val output = html("<script>inline()</script>\n\n`<script>`\n\n<em>fine</em>")
        assertTrue(output.contains("&lt;script>inline()&lt;/script>"))
        assertTrue(output.contains("<code>&lt;script&gt;</code>"))
        assertTrue(output.contains("<em>fine</em>"))
    }

    @Test
    fun onlyIntendedLinksCanOpenOtherApplications() {
        for (link in listOf("https://kotlinlang.org", "HTTP://example.org", "mailto:me@example.org")) {
            assertTrue(link, isExternalLink(link))
        }
        for (link in listOf("content://local", "file:///tmp", "javascript:void(0)", "#anchor", "https://x\nbad", "intent://x")) {
            assertFalse(link, isExternalLink(link))
        }
        assertEquals("文件 名.png", decodePath("%E6%96%87%E4%BB%B6%20%E5%90%8D.png"))
        assertNull(localFile("", decodePath("%2e%2e%2fhidden")))
        assertNull(localFile("", decodePath("%FF.png")))
    }

    @Test
    fun extendedMathDoesNotSwallowPricesOrCode() {
        val dollar = '$'
        val sample = "`$dollar` $dollar" + "100 与 " + dollar + "200\n\n" +
            dollar + "x^2" + dollar + "\n\n" + dollar + dollar + "\ny=2\n" + dollar + dollar
        val doc = parseDocument(sample)
        val text = HtmlRenderer().render(doc)
        assertTrue(text.contains("$" + "100 与 $" + "200"))
        assertEquals(1, doc.children.filterIsInstance<MathBlock>().size)
        assertEquals(1, doc.children.filterIsInstance<Paragraph>().flatMap { it.children }.filterIsInstance<InlineMath>().size)
    }

    @Test
    fun metadataRequiresAClosedNonEmptyHeader() {
        val mode = MarkdownDialect.Extended
        assertEquals("<p>+++</p>\n", html("+++\n", mode))
        assertEquals("<hr />\n<hr />\n", html("---\n---\n", mode))
        assertTrue(html("---\nChapter\n---\n", mode).contains("<h2>Chapter</h2>"))
        assertTrue(html("---\ntitle: missing close\n\nbody", mode).contains("body"))
        assertTrue(html("---\nhttps://example.org\n---", mode).contains("example.org"))
        assertEquals("<p>body</p>\n", html("---\ntitle: Note\n---\nbody", mode))
        assertEquals("<p>body</p>\n", html("+++\n[book]\nname = 'Note'\n+++\nbody", mode))
    }

    @Test
    fun independentTildesStrikeAndAttachedTildesSubscript() {
        val output = html("~deleted~ ~~gone~~ H~2~O x~i~ 2~10~", MarkdownDialect.Extended)
        assertTrue(output, "<del>deleted</del> <del>gone</del>" in output)
        assertTrue(output, "H<sub>2</sub>O x<sub>i</sub> 2<sub>10</sub>" in output)
        assertEquals("<p>====</p>\n", html("====\n", MarkdownDialect.Extended))
        assertTrue(html("==yes== and ++new++", MarkdownDialect.Extended).contains("<mark>yes</mark>"))
    }

    @Test
    fun referencesTakePrecedenceOverWikiShorthand() {
        val mode = MarkdownDialect.Extended
        val source = "[[*manual*]]\n\n[*manual*]: /guide\n\n[[wiki|Wiki]]"
        val output = html(source, mode)
        assertTrue(output, """[<a href="/guide"><em>manual</em></a>]""" in output)
        assertTrue(output, """class="wikilink">Wiki""" in output)
        assertTrue(html("[[[nested]]]", mode).contains("[[[nested]]]"))
        assertTrue(html("[[text]]: value", mode).contains("[[text]]: value"))
        assertTrue(html("[[wiki]]", mode).contains("wikilink"))
    }

    @Test
    fun headingLinksWorkWithAndWithoutAGeneratedToc() {
        for (prefix in listOf("", "[TOC]\n\n", "[[toc]]\n\n")) {
            val doc = parseDocument(prefix + "# One\n\n# One\n\n二\n===")
            val start = if (prefix.isEmpty()) 0 else 1
            assertEquals(mapOf("one" to start, "one-1" to start + 1, "二" to start + 2), headingTargets(doc))
            if (start > 0) assertEquals("one", doc.children.filterIsInstance<Heading>().first().id)
        }
    }

    @Test
    fun tocCountsFoldedDetailsAsOneBlockAndLeavesIncompleteDetailsUnfolded() {
        val src = "# Intro\n\n<details>\n<summary>More</summary>\n\nBody\n\n- One\n\n</details>\n\n## Next"
        assertEquals(2, headingTargets(parseDocument(src))["next"])
        assertEquals(4, headingTargets(parseDocument(src.replace("</details>", "")))["next"])
    }

    @Test
    fun missingResourcesLeaveAltTextAndDoNotChangeCode() = runBlocking {
        val src = "![lost](none.png)\n\n[![remote](https://example.org/image)](https://example.org)\n\n" +
            "`![not an image](local.png)`\n\n![missing](drawable://unknown)"
        val page = preparePage(src, MarkdownDialect.Extended, "", 320)
        val html = HtmlRenderer().render(page.document)
        assertTrue(html.contains("<p>lost</p>"))
        assertTrue(html.contains("""<a href="https://example.org">remote</a>"""))
        assertTrue(html.contains("<code>![not an image](local.png)</code>"))
        assertTrue(html.contains("<p>missing</p>"))
        assertTrue(page.images.isEmpty())
    }

    @Test
    fun resolvesRepeatedImagesOnceBeforeLayout() = runBlocking {
        val page = preparePage("![a](images/lake.png)\n\n![b](./images/lake.png)", MarkdownDialect.Extended, "", 300)
        assertEquals(1, page.images.size)
        val image = (page.document.children.first() as Paragraph).children.single() as Image
        assertEquals(300, image.imageWidth)
        val bitmap = page.images.values.single()
        assertEquals((300f * bitmap.height / bitmap.width).roundToInt(), image.imageHeight)
    }

    @Test
    fun mermaidParallelLabelsRemainSeparateAndOtherDiagramsAreUnchanged() {
        val src = "flowchart TD\nA{choose} -->|yes| B[done]\nA -->|no| B\n"
        val displayed = routeParallelLabels(src)
        assertTrue(displayed.contains("A{choose} --> cmrEdgeLabel1[yes]"))
        assertTrue(displayed.contains("A --> cmrEdgeLabel2[no]"))
        assertTrue(displayed.contains("cmrEdgeLabel1 --> B[done]"))
        assertTrue(displayed.contains("cmrEdgeLabel2 --> B"))
        val simple = "flowchart LR\nA -->|done| B"
        assertEquals(simple, routeParallelLabels(simple))
        assertEquals(src + "linkStyle 1 stroke:red", routeParallelLabels(src + "linkStyle 1 stroke:red"))
    }

    @Test
    fun malformedInlineMarkupAndLongUnicodeLinesRetainEofFence() {
        val src = "**unclosed\n\n`open\n\n" + "多语言😄e\u0301".repeat(1200) +
            "\n\n```python\ndef tail():\n    return 42"
        val last = parseDocument(src).children.last() as FencedCodeBlock
        assertEquals("python", last.language)
        assertEquals("def tail():\n    return 42", last.literal.trimEnd())
    }
}
