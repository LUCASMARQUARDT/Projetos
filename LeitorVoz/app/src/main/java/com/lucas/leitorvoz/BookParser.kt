package com.lucas.leitorvoz

import android.net.Uri
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.io.File
import java.io.IOException
import java.util.zip.ZipFile

class ParsedChapter(val title: String, val text: String)
class ParsedBook(val title: String, val chapters: List<ParsedChapter>)

/**
 * Lê EPUB e PDF SEM DRM e separa em capítulos.
 * Arquivos protegidos (Kindle, Adobe DRM) são recusados com uma mensagem clara.
 */
object BookParser {

    fun isPdf(f: File): Boolean = f.inputStream().use {
        val b = ByteArray(4)
        it.read(b) == 4 && String(b, Charsets.ISO_8859_1) == "%PDF"
    }

    // ---------------------------------------------------------------- EPUB

    private class Draft(val title: String, val text: StringBuilder)

    fun parseEpub(file: File, fallbackTitle: String): ParsedBook {
        ZipFile(file).use { zip ->
            fun read(path: String): String? {
                val e = zip.getEntry(path) ?: return null
                return zip.getInputStream(e).bufferedReader(Charsets.UTF_8).use { it.readText() }
            }

            val enc = read("META-INF/encryption.xml")
            if (zip.getEntry("META-INF/rights.xml") != null || (enc != null && hasRealEncryption(enc))) {
                throw IllegalStateException(
                    "Este EPUB tem DRM (Adobe/Kindle). O app só lê arquivos sem proteção."
                )
            }

            val container = Jsoup.parse(
                read("META-INF/container.xml") ?: throw IllegalStateException("EPUB inválido"),
                "", Parser.xmlParser()
            )
            val opfPath = container.selectFirst("rootfile")?.attr("full-path")
                ?: throw IllegalStateException("EPUB inválido")
            val opf = Jsoup.parse(
                read(opfPath) ?: throw IllegalStateException("EPUB inválido"),
                "", Parser.xmlParser()
            )

            val title = opf.getElementsByTag("dc:title").firstOrNull()?.text()
                ?.takeIf { it.isNotBlank() } ?: fallbackTitle

            val manifest = opf.select("manifest > item").associateBy { it.attr("id") }
            val spine = opf.select("spine > itemref")
                .mapNotNull { manifest[it.attr("idref")] }
                .filter { it.attr("media-type").contains("html") }

            // Sumário (EPUB3 nav ou EPUB2 ncx): arquivo -> título
            val toc = LinkedHashMap<String, String>()
            val navItem = manifest.values.firstOrNull { it.attr("properties").split(" ").contains("nav") }
            val ncxItem = manifest.values.firstOrNull { it.attr("media-type") == "application/x-dtbncx+xml" }

            if (navItem != null) {
                val p = resolve(opfPath, navItem.attr("href"))
                read(p)?.let { html ->
                    val d = Jsoup.parse(html)
                    val nav = d.select("nav").firstOrNull { n ->
                        n.attributes().any { a -> a.key.endsWith("type") && a.value.contains("toc") }
                    } ?: d.selectFirst("nav")
                    nav?.select("a[href]")?.forEach { a ->
                        val label = a.text().trim()
                        if (label.isNotEmpty()) toc.putIfAbsent(resolve(p, a.attr("href")), label)
                    }
                }
            }
            if (toc.isEmpty() && ncxItem != null) {
                val p = resolve(opfPath, ncxItem.attr("href"))
                read(p)?.let { xml ->
                    Jsoup.parse(xml, "", Parser.xmlParser()).select("navPoint").forEach { np ->
                        val label = np.selectFirst("navLabel > text")?.text()?.trim()
                        val src = np.selectFirst("content")?.attr("src")
                        if (!label.isNullOrEmpty() && src != null) toc.putIfAbsent(resolve(p, src), label)
                    }
                }
            }

            val drafts = mutableListOf<Draft>()
            for (item in spine) {
                val path = resolve(opfPath, item.attr("href"))
                val html = read(path) ?: continue
                val text = htmlToText(html)
                val tocTitle = toc[path]

                // Arquivo fora do sumário = continuação do capítulo anterior
                if (tocTitle == null && toc.isNotEmpty() && drafts.isNotEmpty()) {
                    if (text.isNotBlank()) drafts.last().text.append("\n\n").append(text)
                    continue
                }
                if (text.length < 80) continue

                val heading = Jsoup.parse(html).selectFirst("h1,h2,h3")?.text()?.trim()
                    ?.takeIf { it.isNotEmpty() && it.length < 120 }
                drafts += Draft(tocTitle ?: heading ?: "Capítulo ${drafts.size + 1}", StringBuilder(text))
            }

            if (drafts.isEmpty()) throw IllegalStateException("Não encontrei texto neste EPUB.")
            return ParsedBook(title, drafts.map { ParsedChapter(it.title, it.text.toString()) })
        }
    }

    private fun hasRealEncryption(xml: String): Boolean =
        Regex("Algorithm=\"([^\"]+)\"").findAll(xml).any {
            val a = it.groupValues[1]
            !a.contains("idpf.org/2008/embedding") && !a.contains("ns.adobe.com/pdf/enc#RC")
        }

    private fun resolve(from: String, href: String): String {
        val clean = Uri.decode(href.substringBefore('#'))
        val dir = from.substringBeforeLast('/', "")
        return norm(if (dir.isEmpty()) clean else "$dir/$clean")
    }

    private fun norm(p: String): String {
        val st = ArrayDeque<String>()
        for (s in p.split('/')) {
            when (s) {
                "", "." -> {}
                ".." -> if (st.isNotEmpty()) st.removeLast()
                else -> st.addLast(s)
            }
        }
        return st.joinToString("/")
    }

    private fun htmlToText(html: String): String {
        val doc = Jsoup.parse(html)
        doc.select("script,style").remove()
        doc.select("br").append("¶")
        doc.select("p,div,h1,h2,h3,h4,h5,h6,li,tr,blockquote").append("¶¶")
        return doc.body().wholeText()
            .replace(Regex("\\s+"), " ")
            .replace("¶", "\n")
            .replace(Regex(" *\n *"), "\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    // ----------------------------------------------------------------- PDF

    fun parsePdf(file: File, fallbackTitle: String): ParsedBook {
        val doc = try {
            PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly())
        } catch (e: IOException) {
            throw IllegalStateException("Não consegui abrir o PDF (protegido por senha ou DRM?).")
        }
        doc.use {
            val n = doc.numberOfPages
            val stripper = PDFTextStripper()
            fun pagesText(from: Int, to: Int): String {
                stripper.startPage = from + 1
                stripper.endPage = to + 1
                return cleanPdf(stripper.getText(doc))
            }

            val marks = outline(doc)
            val ranges = mutableListOf<Triple<String, Int, Int>>()
            if (marks.size >= 2) {
                for (i in marks.indices) {
                    val s = if (i == 0) 0 else marks[i].second
                    val e = if (i + 1 < marks.size) marks[i + 1].second - 1 else n - 1
                    if (e >= s) ranges += Triple(marks[i].first.trim(), s, e)
                }
            } else {
                // Sem marcadores no PDF: blocos de 10 páginas
                var s = 0
                while (s < n) {
                    val e = minOf(s + 9, n - 1)
                    ranges += Triple("Páginas ${s + 1}–${e + 1}", s, e)
                    s = e + 1
                }
            }

            val chapters = ranges
                .map { (t, s, e) -> ParsedChapter(t.ifEmpty { "Páginas ${s + 1}–${e + 1}" }, pagesText(s, e)) }
                .filter { it.text.length >= 20 }
            if (chapters.sumOf { it.text.length } < 200) {
                throw IllegalStateException("Este PDF não tem texto (parece escaneado). Seria preciso OCR.")
            }
            val title = doc.documentInformation?.title?.takeIf { it.isNotBlank() } ?: fallbackTitle
            return ParsedBook(title, chapters)
        }
    }

    private fun outline(doc: PDDocument): List<Pair<String, Int>> {
        val root = doc.documentCatalog.documentOutline ?: return emptyList()
        var items = root.children().toList()
        if (items.size == 1 && items[0].hasChildren()) items = items[0].children().toList()
        val out = mutableListOf<Pair<String, Int>>()
        for (item in items) {
            val page = try { item.findDestinationPage(doc) } catch (e: Exception) { null } ?: continue
            val idx = doc.pages.indexOf(page)
            if (idx >= 0) out += (item.title ?: "Capítulo ${out.size + 1}") to idx
        }
        return out.sortedBy { it.second }.distinctBy { it.second }
    }

    private fun cleanPdf(s: String): String = s
        .replace(Regex("(?<=\\p{L})-\\n(?=\\p{Ll})"), "")
        .replace(Regex("\\s*\\n\\s*"), " ")
        .replace(Regex(" {2,}"), " ")
        .trim()
}
