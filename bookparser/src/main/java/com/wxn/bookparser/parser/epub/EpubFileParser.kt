package com.wxn.bookparser.parser.epub

import android.content.Context
import androidx.documentfile.provider.DocumentFile
import com.anggrayudi.storage.file.baseName
import com.anggrayudi.storage.file.extension
import com.wxn.base.bean.Book
import com.wxn.base.bean.BookChapter
import com.wxn.base.util.Logger
import com.wxn.bookparser.FileParser
import com.wxn.bookparser.domain.file.CachedFile
import com.wxn.bookparser.exts.rawFile
import com.wxn.bookparser.util.fromMetaInfoToBook
import com.wxn.mobi.EpubParser
import com.wxn.mobi.data.model.MetaInfo
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.StringReader
import java.net.URLDecoder
import java.util.zip.ZipFile
import javax.inject.Inject

/**
 * EPUB 文件结构，本质是一个zip压缩文件
mimetype
│
├─META-INF
│      container.xml
│
└─OEBPS
│  chapter0001.xhtml
│  chapter0002.xhtml
│  chapter0003.xhtml
│  chapter0004.xhtml
│  chapter0005.xhtml
│  chapter0006.xhtml
|  ...
│  content.opf  必须
│  toc.ncx      必须
│
└─images
39655.jpg
39656.jpg
39657.jpg
...
固定文件：
------------------------------------------------------------------------
mimetype
mimetype是一个文本文件，内容固定为:application/epub+zip
------------------------------------------------------------------------
META-INF/container.xml
其中rootfile的属性full-path指定了此书的OPF文件路径。

<?xml version="1.0" encoding="UTF-8"?>
<container xmlns="urn:oasis:names:tc:opendocument:xmlns:container" version="1.0">
    <rootfiles>
        <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
    </rootfiles>
</container>
------------------------------------------------------------------------
OPF： Open Package Format(OPF)，即包文件格式，其主要功能是用于组织 OPS 文档和提供相应的导航机制，并形成一个开放式的基于 XML 的打包文档，该文档的后缀名为 “.opf” 。

<?xml version="1.0" encoding="UTF-8"?>
<package xmlns="http://www.idpf.org/2007/opf" unique-identifier="bookId" version="2.0">
    <metadata xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:opf="http://www.idpf.org/2007/opf">
        <dc:identifier id="bookId">urn:uuid:9bfb698f-dfa3-45ca-bea4-d0fbc2ead4f3</dc:identifier>
        <dc:language>en</dc:language>
        <dc:title>第一卷 虚伪的王国</dc:title>
        <meta content="cover-image" name="cover"/>
    </metadata>
    <manifest>
        <item href="toc.ncx" id="ncx" media-type="application/x-dtbncx+xml"/>
        <item href="chapter0001.xhtml" id="chapter0001.xhtml" media-type="application/xhtml+xml"/>
        <item href="chapter0002.xhtml" id="chapter0002.xhtml" media-type="application/xhtml+xml"/>
        <item href="chapter0003.xhtml" id="chapter0003.xhtml" media-type="application/xhtml+xml"/>
        <item href="chapter0004.xhtml" id="chapter0004.xhtml" media-type="application/xhtml+xml"/>
        <item href="chapter0005.xhtml" id="chapter0005.xhtml" media-type="application/xhtml+xml"/>
        <item href="chapter0006.xhtml" id="chapter0006.xhtml" media-type="application/xhtml+xml"/>
        ...
        <item href="images/39655.jpg" id="cover-image" media-type="image/jpeg"/>
    </manifest>
    <spine toc="ncx">
    <itemref idref="chapter0001.xhtml"/>
    <itemref idref="chapter0002.xhtml"/>
    <itemref idref="chapter0003.xhtml"/>
    <itemref idref="chapter0004.xhtml"/>
    <itemref idref="chapter0005.xhtml"/>
    <itemref idref="chapter0006.xhtml"/>
    ...
    </spine>
</package>
--------------------------------------
metadata EPUB文件元数据：
dc:identifier   书本唯一标识,这个字段一般包括 ISBN 或者 Library of Congress 编号；也可以使用 URL 或者随机生成的唯一用户 ID。
dc:language     书本使用的语言
dc:title        书名
meta:           设置的书的封面
manifest 整本书的清单文件，一般会列出ncx文件和小说正文文件以及封面。ncx文件是必须的，它定义了书籍的目录，具体格式查看下文。封面是可选的
item            清单文件项目
href        文件的相对路径
id          项目ID
media-type  文件的MIME类型
正文网页文件 一般格式都为XHTML，可以使用样式图片音频各种各样的资源。
指定封面图片：
1. metadata中包含name为cover的meta标签    <meta content="cover-image" name="cover"/>
2. manifest中包含id为上述meta的content属性的item
通过设置item的href即可指定封面路径
<item href="images/39655.jpg" id="cover-image" media-type="image/jpeg"/>
spine 翻译成中文就是书脊，通过引用的顺序来指定阅读顺序。
itemref         引用的manifest中的文件，只需要引入正文网页文件。
idref       需要与manifest中itme的id对应 代表此文件
linear      表明该项是作为线性阅读顺序中的一项，与先后顺序无关，默认为yes

------------------------------------------------------------------------
toc.ncx NCX是Navigation Content eXtended的缩写，用于表示本书的目录。NCX 中有章节内容，OPF spine 主要描述章节顺序。NCX 更详细。

<?xml version="1.0" encoding="UTF-8" standalone="no"?>
<ncx xmlns="http://www.daisy.org/z3986/2005/ncx/">
<head>
<meta content="urn:uuid:9bfb698f-dfa3-45ca-bea4-d0fbc2ead4f3" name="dtb:uid"/>
<meta content="1" name="dtb:depth"/>
<meta content="0" name="dtb:totalPageCount"/>
<meta content="0" name="dtb:maxPageNumber"/>
</head>
<docTitle>
<text>第一卷</text>
</docTitle>
<navMap>
<navPoint id="navPoint-1" playOrder="1">
<navLabel>
<text>插图</text>
</navLabel>
<content src="chapter0001.xhtml"/>
</navPoint>
<navPoint id="navPoint-2" playOrder="2">
<navLabel>
<text>序章</text>
</navLabel>
<content src="chapter0002.xhtml"/>
</navPoint>
<navPoint id="navPoint-3" playOrder="3">
<navLabel>
<text>第一章 前世</text>
</navLabel>
<content src="chapter0003.xhtml"/>
</navPoint>
<navPoint id="navPoint-4" playOrder="4">
<navLabel>
<text>第二章 异世界</text>
</navLabel>
<content src="chapter0004.xhtml"/>
</navPoint>
...
</navMap>
</ncx>
--------------------------------------
meta 元数据
dtb:uid             和opf中的dc:identifier应该保持一致，不一致也没问题
dtb:depth           反映目录表中层次的深度。对于电子书不需要进行修改，使用这几个值就OK。
dtb:totalPageCount  仅用于纸质图书，保留 0 即可。
dtb:maxPageNumber   仅用于纸质图书，保留 0 即可。
docTitle 应该和opf中的dc:title一致，书名以opf中的为准
navMap   定义图书目录，navMap 包含一个或多个 navPoint 元素
navPoint 每个navPoint代表目录中的一项，每个 navPoint都要包含下列元素：
playOrder:          说明文档的阅读顺序。和 OPF spine 中 itemref 元素的顺序相同。
navLabel/text:      该章节的标题。通常是本章的标题或者数字。
content:            其中的 src 属性指向包含这些内容的物理资源。为 OPF manifest 中声明的文件。
 */
class EpubFileParser @Inject constructor(val context: Context) : FileParser {
    override suspend fun parse(file: DocumentFile): Book? {
        val rawFile = file.rawFile(context)
        val title = file.baseName
        val path = rawFile?.absolutePath ?: file.uri.toString()
//        val path = file.uri.toString()
        val format = file.extension
        Logger.d("EpubFileParser::parse::path=[$path],\ntitle=[$title],\nformat=[$format]")
        return innerParse(rawFile, title, path, format)
    }

    override suspend fun parse(cachedFile: CachedFile): Book? {
        val title = cachedFile.name.substringBeforeLast(".").trim()
        val path = cachedFile.uri.toString()
        val rawPath = cachedFile.rawFile?.absolutePath
        Logger.d("EpubFileParser::parse::path=[$path],\ntitle=[$title],\nrawPath=[$rawPath],\ncachedFile[${cachedFile}]")
        val format = cachedFile.extension
        return innerParse(cachedFile.rawFile, title, path, format)
    }

    private suspend fun innerParse(rawFile: File?, title: String, uriPath: String, format: String): Book? {
        if (rawFile == null || !rawFile.isFile || !rawFile.exists() || !rawFile.canRead()) {
            return null
        }
        val path = rawFile.absolutePath

        val metaInfo: MetaInfo = EpubParser.getEpubInfo(context, path) ?: return null
        return fromMetaInfoToBook(metaInfo, title, uriPath, format)
    }
}

/**
 * Pure-Kotlin recursive EPUB2 (`toc.ncx`) and EPUB3 (`nav.xhtml`) TOC parser.
 *
 * Ensures deeply nested multi-volume omnibuses (e.g., Volumes 1–8 / 1,400+ chapters)
 * never stop after Volume 1 when native `xml_ext::parseEpub3NavInnerData` exits early
 * on multi-level `</ol>` boundaries or anchorless volume `<li><span>Volume N</span><ol>...`.
 */
object EpubTocParser {
    data class TocEntry(
        val title: String,
        val href: String,
        val depth: Int = 0,
    )

    private data class NavPointFrame(
        val label: StringBuilder = StringBuilder(),
        var src: String = "",
        val depth: Int = 0,
        var emitted: Boolean = false,
    )

    private data class NavLiFrame(
        val label: StringBuilder = StringBuilder(),
        var href: String = "",
        var hasAnchor: Boolean = false,
        val depth: Int = 0,
        var emitted: Boolean = false,
    )

    private val HTML_ENTITY_REGEX = Regex("&([a-zA-Z]+);")
    private val DOCTYPE_REGEX = Regex("<!DOCTYPE[^>]*>", RegexOption.IGNORE_CASE)

    /**
     * Parses both EPUB3 `nav.xhtml` and EPUB2 `toc.ncx` (when present) and returns the
     * richest deduplicated list of TOC entries in exact document order.
     */
    fun parseToc(epubPath: String): List<TocEntry> {
        val file = File(epubPath)
        if (!file.isFile || !file.exists() || !file.canRead()) return emptyList()

        return runCatching {
            ZipFile(file).use { zip ->
                val zipEntryNames = HashSet<String>(zip.size() * 2)
                val entriesEnum = zip.entries()
                while (entriesEnum.hasMoreElements()) {
                    zipEntryNames.add(entriesEnum.nextElement().name)
                }

                val opfPath = resolveOpfPath(zip) ?: return@use emptyList()
                val opfDir = opfPath.substringBeforeLast('/', "")
                val opfText = readZipText(zip, opfPath) ?: return@use emptyList()
                val (navHref, ncxHref) = locateTocHrefsFromOpf(opfText, opfDir)

                val navEntries = navHref?.let { path ->
                    val actual = findZipEntryName(zipEntryNames, path) ?: return@let emptyList()
                    val text = readZipText(zip, actual) ?: return@let emptyList()
                    val navDir = actual.substringBeforeLast('/', "")
                    parseEpub3NavRecursive(text, navDir)
                }.orEmpty()

                val ncxEntries = ncxHref?.let { path ->
                    val actual = findZipEntryName(zipEntryNames, path) ?: return@let emptyList()
                    val text = readZipText(zip, actual) ?: return@let emptyList()
                    val ncxDir = actual.substringBeforeLast('/', "")
                    parseNcxRecursive(text, ncxDir)
                }.orEmpty()

                val chosen = if (navEntries.size >= ncxEntries.size) navEntries else ncxEntries
                val deduped = ArrayList<TocEntry>(chosen.size)
                val seenHrefs = HashSet<String>(chosen.size * 2)
                for (entry in chosen) {
                    val normHref = normalizeHrefKey(entry.href)
                    if (normHref.isEmpty()) continue
                    if (seenHrefs.add(normHref)) {
                        deduped.add(entry)
                    }
                }
                deduped
            }
        }.getOrElse { e ->
            Logger.w("EpubTocParser::parseToc failed for $epubPath: ${e.message}")
            emptyList()
        }
    }

    /**
     * Fills blank/missing chapter titles across all volumes using recursive `toc.ncx` / `nav.xhtml`
     * parsing, and restores omitted chapters if the native parser truncated a multi-volume omnibus
     * after Volume 1. Returns `null` if no changes are needed.
     */
    fun enrichChaptersIfNeeded(
        epubPath: String,
        bookId: Long,
        existingChapters: List<BookChapter>,
    ): List<BookChapter>? {
        if (existingChapters.isEmpty()) return null
        val file = File(epubPath)
        if (!file.isFile || !file.exists() || !file.canRead()) return null

        return runCatching {
            ZipFile(file).use { zip ->
                val zipEntryNames = HashSet<String>(zip.size() * 2)
                val entriesEnum = zip.entries()
                while (entriesEnum.hasMoreElements()) {
                    zipEntryNames.add(entriesEnum.nextElement().name)
                }

                val opfPath = resolveOpfPath(zip) ?: return@use null
                val opfDir = opfPath.substringBeforeLast('/', "")
                val opfText = readZipText(zip, opfPath) ?: return@use null
                val (navHref, ncxHref) = locateTocHrefsFromOpf(opfText, opfDir)

                val navEntries = navHref?.let { path ->
                    val actual = findZipEntryName(zipEntryNames, path) ?: return@let emptyList()
                    val text = readZipText(zip, actual) ?: return@let emptyList()
                    parseEpub3NavRecursive(text, actual.substringBeforeLast('/', ""))
                }.orEmpty()

                val ncxEntries = ncxHref?.let { path ->
                    val actual = findZipEntryName(zipEntryNames, path) ?: return@let emptyList()
                    val text = readZipText(zip, actual) ?: return@let emptyList()
                    parseNcxRecursive(text, actual.substringBeforeLast('/', ""))
                }.orEmpty()

                val rawChosen = if (navEntries.size >= ncxEntries.size) navEntries else ncxEntries
                if (rawChosen.isEmpty()) return@use null

                // Filter to entries whose base file actually exists inside the zip archive.
                val validEntries = ArrayList<TocEntry>(rawChosen.size)
                val seenHrefs = HashSet<String>(rawChosen.size * 2)
                for (entry in rawChosen) {
                    val normHref = normalizeHrefKey(entry.href)
                    if (normHref.isEmpty()) continue
                    val basePath = normHref.substringBefore('#')
                    if (basePath.isEmpty()) continue
                    val resolvedZipPath = findZipEntryName(zipEntryNames, basePath) ?: continue
                    val canonicalHref = if (normHref.contains('#')) {
                        "$resolvedZipPath#${normHref.substringAfter('#')}"
                    } else {
                        resolvedZipPath
                    }
                    if (seenHrefs.add(canonicalHref.lowercase())) {
                        validEntries.add(entry.copy(href = canonicalHref))
                    }
                }
                if (validEntries.isEmpty()) return@use null

                val opfDirLower = opfDir.lowercase()
                val existingByExact = HashMap<String, BookChapter>(existingChapters.size * 2)
                val existingByBase = HashMap<String, BookChapter>(existingChapters.size * 2)
                val existingByFileName = HashMap<String, BookChapter?>(existingChapters.size * 2)
                val existingBasePaths = HashSet<String>(existingChapters.size * 2)
                val existingFileNames = HashSet<String>(existingChapters.size * 2)

                var sampleSrcCount = 0
                var srcWithOpfPrefix = 0
                var srcWithLeadingSlash = 0
                var sampleUrlCount = 0
                var urlWithOpfPrefix = 0
                var urlWithLeadingSlash = 0

                fun indexExistingKey(raw: String, ch: BookChapter) {
                    val norm = normalizeHrefKey(raw)
                    if (norm.isEmpty()) return
                    existingByExact.putIfAbsent(norm, ch)
                    val base = norm.substringBefore('#')
                    if (base.isNotEmpty()) {
                        existingByBase.putIfAbsent(base, ch)
                        existingBasePaths.add(base)
                        if (opfDirLower.isNotEmpty() && !base.startsWith("$opfDirLower/")) {
                            val prefixed = "$opfDirLower/$base"
                            existingByBase.putIfAbsent(prefixed, ch)
                            existingBasePaths.add(prefixed)
                        } else if (opfDirLower.isNotEmpty() && base.startsWith("$opfDirLower/")) {
                            val stripped = base.removePrefix("$opfDirLower/")
                            if (stripped.isNotEmpty()) {
                                existingByBase.putIfAbsent(stripped, ch)
                                existingBasePaths.add(stripped)
                            }
                        }
                        val fileName = base.substringAfterLast('/')
                        if (fileName.isNotEmpty()) {
                            existingFileNames.add(fileName)
                            existingByFileName[fileName] = if (!existingByFileName.containsKey(fileName)) {
                                ch
                            } else {
                                null // ambiguous duplicate filename
                            }
                        }
                    }
                }

                for (ch in existingChapters) {
                    val rawSrc = ch.srcName.orEmpty().trim()
                    if (rawSrc.isNotEmpty()) {
                        sampleSrcCount++
                        if (rawSrc.startsWith("/")) srcWithLeadingSlash++
                        val cleaned = rawSrc.removePrefix("/").lowercase()
                        if (opfDirLower.isNotEmpty() && cleaned.startsWith("$opfDirLower/")) {
                            srcWithOpfPrefix++
                        }
                        indexExistingKey(rawSrc, ch)
                    }
                    val rawUrl = ch.chapterUrl.orEmpty().trim()
                    if (rawUrl.isNotEmpty()) {
                        sampleUrlCount++
                        if (rawUrl.startsWith("/")) urlWithLeadingSlash++
                        val cleaned = rawUrl.removePrefix("/").lowercase()
                        if (opfDirLower.isNotEmpty() && cleaned.startsWith("$opfDirLower/")) {
                            urlWithOpfPrefix++
                        }
                        indexExistingKey(rawUrl, ch)
                    }
                }

                val srcStripsOpf = opfDirLower.isNotEmpty() && sampleSrcCount > 0 && srcWithOpfPrefix == 0
                val srcLeadingSlash = sampleSrcCount > 0 && srcWithLeadingSlash * 2 >= sampleSrcCount
                val urlHasValues = sampleUrlCount > 0
                val urlStripsOpf = opfDirLower.isNotEmpty() && sampleUrlCount > 0 && urlWithOpfPrefix == 0
                val urlLeadingSlash = sampleUrlCount > 0 && urlWithLeadingSlash * 2 >= sampleUrlCount

                fun formatHrefLikeExisting(canonicalZipHref: String, stripOpf: Boolean, leadingSlash: Boolean): String {
                    var formatted = canonicalZipHref.replace('\\', '/').removePrefix("/")
                    if (stripOpf && opfDir.isNotEmpty() && formatted.startsWith("$opfDir/", ignoreCase = true)) {
                        formatted = formatted.substring(opfDir.length + 1)
                    }
                    if (leadingSlash && formatted.isNotEmpty()) {
                        formatted = "/$formatted"
                    }
                    return formatted
                }

                fun entryMatchesExisting(entry: TocEntry): Boolean {
                    val norm = normalizeHrefKey(entry.href)
                    val base = norm.substringBefore('#')
                    val opfRelBase = if (opfDirLower.isNotEmpty() && base.startsWith("$opfDirLower/")) {
                        base.removePrefix("$opfDirLower/")
                    } else {
                        base
                    }
                    val fileName = base.substringAfterLast('/')
                    return base in existingBasePaths ||
                        opfRelBase in existingBasePaths ||
                        (fileName.isNotEmpty() && existingByFileName[fileName] != null)
                }

                val titleByExact = HashMap<String, String>(validEntries.size * 2)
                val titleByBase = HashMap<String, String>(validEntries.size * 2)
                val titleByFileName = HashMap<String, String?>(validEntries.size * 2)
                for (entry in validEntries) {
                    val cleanTitle = entry.title.trim()
                    if (cleanTitle.isEmpty()) continue
                    val norm = normalizeHrefKey(entry.href)
                    titleByExact.putIfAbsent(norm, cleanTitle)
                    val base = norm.substringBefore('#')
                    titleByBase.putIfAbsent(base, cleanTitle)
                    if (opfDirLower.isNotEmpty() && base.startsWith("$opfDirLower/")) {
                        val rel = base.removePrefix("$opfDirLower/")
                        if (rel.isNotEmpty()) titleByBase.putIfAbsent(rel, cleanTitle)
                    }
                    val fileName = base.substringAfterLast('/')
                    if (fileName.isNotEmpty()) {
                        titleByFileName[fileName] = if (!titleByFileName.containsKey(fileName)) {
                            cleanTitle
                        } else {
                            null // ambiguous duplicate filename
                        }
                    }
                }

                fun resolveTitleForChapter(ch: BookChapter): String {
                    val candidates = listOf(ch.srcName.orEmpty(), ch.chapterUrl.orEmpty())
                    for (raw in candidates) {
                        val norm = normalizeHrefKey(raw)
                        if (norm.isEmpty()) continue
                        val base = norm.substringBefore('#')
                        val prefixedBase = if (opfDirLower.isNotEmpty() && !base.startsWith("$opfDirLower/")) {
                            "$opfDirLower/$base"
                        } else {
                            base
                        }
                        val fileName = base.substringAfterLast('/')
                        val found = titleByExact[norm]
                            ?: titleByBase[base]
                            ?: titleByBase[prefixedBase]
                            ?: titleByFileName[fileName]
                        if (!found.isNullOrBlank()) return found
                    }
                    return ""
                }

                val missingEntries = ArrayList<TocEntry>()
                val seenMissingBases = HashSet<String>()
                for (entry in validEntries) {
                    val base = normalizeHrefKey(entry.href).substringBefore('#')
                    if (!entryMatchesExisting(entry) && seenMissingBases.add(base)) {
                        missingEntries.add(entry)
                    }
                }

                // Case 1: Native parser genuinely truncated a multi-volume omnibus (append only missing entries;
                // never rewrite existing valid chapterUrl/srcName paths or reorder already-indexed chapters).
                val looksTruncated = validEntries.size > existingChapters.size + 4 &&
                    missingEntries.size >= 5 &&
                    existingChapters.size < (validEntries.size * 0.75).toInt()
                if (looksTruncated) {
                    val total = existingChapters.size + missingEntries.size
                    val rebuilt = ArrayList<BookChapter>(total)
                    for (ch in existingChapters) {
                        val resolvedTitle = if (ch.chapterName.isBlank()) {
                            resolveTitleForChapter(ch).ifBlank { ch.chapterName }
                        } else {
                            ch.chapterName
                        }
                        rebuilt.add(
                            ch.copy(
                                bookId = bookId,
                                chapterName = resolvedTitle,
                                chaptersSize = total,
                            )
                        )
                    }
                    var nextIdx = existingChapters.size
                    for (entry in missingEntries) {
                        val normHref = normalizeHrefKey(entry.href)
                        val title = entry.title.trim().ifBlank { "Chapter ${nextIdx + 1}" }
                        val formattedSrc = formatHrefLikeExisting(entry.href, srcStripsOpf, srcLeadingSlash)
                        val formattedUrl = if (urlHasValues) {
                            formatHrefLikeExisting(entry.href, urlStripsOpf, urlLeadingSlash)
                        } else {
                            ""
                        }
                        rebuilt.add(
                            BookChapter(
                                chapterId = "toc_${nextIdx}_${normHref.hashCode()}",
                                bookId = bookId,
                                chapterIndex = nextIdx,
                                chapterName = title,
                                srcName = formattedSrc,
                                chapterUrl = formattedUrl,
                                chaptersSize = total,
                            )
                        )
                        nextIdx++
                    }
                    Logger.i("EpubTocParser::enrichChaptersIfNeeded appended ${missingEntries.size} missing chapters (${existingChapters.size} -> ${rebuilt.size})")
                    return@use rebuilt
                }

                // Case 2: All spine chapters are present, fill any missing/blank chapter titles in-place.
                val hasBlankTitles = existingChapters.any { it.chapterName.isBlank() }
                if (!hasBlankTitles) return@use null

                var changed = false
                val enriched = ArrayList<BookChapter>(existingChapters.size)
                for (ch in existingChapters) {
                    if (ch.chapterName.isNotBlank()) {
                        enriched.add(ch)
                        continue
                    }
                    val resolvedTitle = resolveTitleForChapter(ch)
                    if (resolvedTitle.isNotBlank()) {
                        changed = true
                        enriched.add(ch.copy(chapterName = resolvedTitle))
                    } else {
                        enriched.add(ch)
                    }
                }
                if (changed) {
                    Logger.i("EpubTocParser::enrichChaptersIfNeeded filled blank chapter titles for bookId=$bookId")
                    enriched
                } else {
                    null
                }
            }
        }.getOrElse { e ->
            Logger.w("EpubTocParser::enrichChaptersIfNeeded failed for $epubPath: ${e.message}")
            null
        }
    }

    private fun resolveOpfPath(zip: ZipFile): String? {
        val containerXml = readZipText(zip, "META-INF/container.xml") ?: return null
        val parser = newPullParser(containerXml) ?: return null
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && localName(parser.name).equals("rootfile", ignoreCase = true)) {
                val fullPath = parser.getAttributeValue(null, "full-path")
                if (!fullPath.isNullOrBlank()) {
                    return normalizeZipPath(fullPath)
                }
            }
            event = parser.next()
        }
        return null
    }

    private fun locateTocHrefsFromOpf(opfXml: String, opfDir: String): Pair<String?, String?> {
        val parser = newPullParser(opfXml) ?: return null to null
        var navHref: String? = null
        var ncxHref: String? = null
        var fallbackNcxHref: String? = null
        var spineTocId: String? = null
        val idToHref = HashMap<String, String>()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                val tag = localName(parser.name).lowercase()
                when (tag) {
                    "item" -> {
                        val id = parser.getAttributeValue(null, "id").orEmpty()
                        val href = parser.getAttributeValue(null, "href").orEmpty()
                        val mediaType = parser.getAttributeValue(null, "media-type").orEmpty()
                        val properties = parser.getAttributeValue(null, "properties").orEmpty()
                        if (href.isNotBlank()) {
                            val resolved = resolveRelativeHref(opfDir, href)
                            if (id.isNotBlank()) idToHref[id] = resolved
                            if (navHref == null && properties.split(' ', '\t', '\n', '\r').any { it.equals("nav", ignoreCase = true) }) {
                                navHref = resolved
                            }
                            if (ncxHref == null && mediaType.equals("application/x-dtbncx+xml", ignoreCase = true)) {
                                ncxHref = resolved
                            }
                            if (fallbackNcxHref == null && href.lowercase().endsWith(".ncx")) {
                                fallbackNcxHref = resolved
                            }
                        }
                    }
                    "spine" -> {
                        spineTocId = parser.getAttributeValue(null, "toc")
                    }
                }
            }
            event = parser.next()
        }
        val resolvedNcx = ncxHref ?: spineTocId?.let { idToHref[it] } ?: fallbackNcxHref
        return navHref to resolvedNcx
    }

    private fun parseNcxRecursive(ncxXml: String, ncxDir: String): List<TocEntry> {
        val parser = newPullParser(ncxXml) ?: return emptyList()
        val out = ArrayList<TocEntry>(256)
        val stack = ArrayDeque<NavPointFrame>()
        var inNavMap = false
        var inNavLabel = false
        var inText = false

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = localName(parser.name).lowercase()
                    when (tag) {
                        "navmap" -> inNavMap = true
                        "navpoint" -> if (inNavMap) {
                            // Emit parent frame in document order before descending into children
                            stack.lastOrNull()?.let { parent ->
                                if (!parent.emitted) {
                                    emitNavPointFrame(parent, out)
                                }
                            }
                            stack.addLast(NavPointFrame(depth = stack.size))
                        }
                        "navlabel" -> if (stack.isNotEmpty()) inNavLabel = true
                        "text" -> if (inNavLabel && stack.isNotEmpty()) inText = true
                        "content" -> if (stack.isNotEmpty()) {
                            val src = parser.getAttributeValue(null, "src").orEmpty().trim()
                            if (src.isNotEmpty()) {
                                stack.last().src = resolveRelativeHref(ncxDir, src)
                            }
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inText && stack.isNotEmpty()) {
                        stack.last().label.append(parser.text.orEmpty())
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = localName(parser.name).lowercase()
                    when (tag) {
                        "text" -> inText = false
                        "navlabel" -> inNavLabel = false
                        "navpoint" -> if (stack.isNotEmpty()) {
                            val finished = stack.removeLast()
                            if (!finished.emitted) {
                                emitNavPointFrame(finished, out)
                            }
                        }
                        "navmap" -> inNavMap = false
                    }
                }
            }
            event = parser.next()
        }
        while (stack.isNotEmpty()) {
            val frame = stack.removeLast()
            if (!frame.emitted) emitNavPointFrame(frame, out)
        }
        return out
    }

    private fun emitNavPointFrame(frame: NavPointFrame, out: MutableList<TocEntry>) {
        frame.emitted = true
        if (frame.src.isNotBlank()) {
            val cleanTitle = collapseWhitespace(frame.label.toString())
            out.add(TocEntry(title = cleanTitle, href = frame.src, depth = frame.depth))
        }
    }

    private fun parseEpub3NavRecursive(navXml: String, navDir: String): List<TocEntry> {
        val primary = parseEpub3NavPass(navXml, navDir, requireTocType = true)
        return if (primary.isNotEmpty()) primary else parseEpub3NavPass(navXml, navDir, requireTocType = false)
    }

    private fun parseEpub3NavPass(navXml: String, navDir: String, requireTocType: Boolean): List<TocEntry> {
        val parser = newPullParser(navXml) ?: return emptyList()
        val out = ArrayList<TocEntry>(256)
        val liStack = ArrayDeque<NavLiFrame>()
        var navDepth = 0
        var inTargetNav = false
        var olDepth = 0
        var inAnchor = false

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = localName(parser.name).lowercase()
                    when (tag) {
                        "nav" -> {
                            if (inTargetNav) {
                                navDepth++
                            } else if (!requireTocType || isTocNavTag(parser)) {
                                inTargetNav = true
                                navDepth = 1
                            }
                        }
                        "ol" -> if (inTargetNav) {
                            olDepth++
                            // Flush parent <li> before descending into nested <ol> (handles Vol 1..8 nesting!)
                            liStack.lastOrNull()?.let { parent ->
                                if (!parent.emitted) {
                                    emitNavLiFrame(parent, out)
                                }
                            }
                        }
                        "li" -> if (inTargetNav && olDepth > 0) {
                            liStack.addLast(NavLiFrame(depth = (olDepth - 1).coerceAtLeast(0)))
                        }
                        "a" -> if (inTargetNav && liStack.isNotEmpty()) {
                            val current = liStack.last()
                            if (!current.hasAnchor) {
                                val href = parser.getAttributeValue(null, "href").orEmpty().trim()
                                if (href.isNotEmpty()) {
                                    current.href = resolveRelativeHref(navDir, href)
                                    current.hasAnchor = true
                                }
                            }
                            inAnchor = true
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inTargetNav && inAnchor && liStack.isNotEmpty()) {
                        liStack.last().label.append(parser.text.orEmpty())
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = localName(parser.name).lowercase()
                    when (tag) {
                        "a" -> inAnchor = false
                        "li" -> if (inTargetNav && liStack.isNotEmpty()) {
                            val finished = liStack.removeLast()
                            if (!finished.emitted) {
                                emitNavLiFrame(finished, out)
                            }
                        }
                        "ol" -> if (inTargetNav && olDepth > 0) {
                            olDepth--
                        }
                        "nav" -> if (inTargetNav) {
                            navDepth--
                            if (navDepth <= 0) {
                                if (out.isNotEmpty()) break
                                inTargetNav = false
                                navDepth = 0
                                olDepth = 0
                                liStack.clear()
                            }
                        }
                    }
                }
            }
            event = parser.next()
        }
        return out
    }

    private fun emitNavLiFrame(frame: NavLiFrame, out: MutableList<TocEntry>) {
        frame.emitted = true
        if (frame.hasAnchor && frame.href.isNotBlank()) {
            val cleanTitle = collapseWhitespace(frame.label.toString())
            out.add(TocEntry(title = cleanTitle, href = frame.href, depth = frame.depth))
        }
    }

    private fun isTocNavTag(parser: XmlPullParser): Boolean {
        for (i in 0 until parser.attributeCount) {
            val attrName = parser.getAttributeName(i).orEmpty()
            val attrVal = parser.getAttributeValue(i).orEmpty()
            val attrLocal = localName(attrName).lowercase()
            if (attrLocal == "type" && attrVal.split(' ', '\t').any { it.equals("toc", ignoreCase = true) }) {
                return true
            }
            if (attrLocal == "role" && attrVal.equals("doc-toc", ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    private fun newPullParser(rawXml: String): XmlPullParser? {
        return runCatching {
            val factory = XmlPullParserFactory.newInstance()
            factory.isNamespaceAware = false
            val parser = factory.newPullParser()
            runCatching { parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false) }
            runCatching { parser.setFeature(XmlPullParser.FEATURE_VALIDATION, false) }
            parser.setInput(StringReader(sanitizeXmlEntities(rawXml)))
            parser
        }.getOrNull()
    }

    private fun sanitizeXmlEntities(raw: String): String {
        val noBom = raw.removePrefix("\uFEFF")
        val noDoctype = DOCTYPE_REGEX.replace(noBom, "")
        return HTML_ENTITY_REGEX.replace(noDoctype) { m ->
            when (m.groupValues[1].lowercase()) {
                "lt", "gt", "amp", "quot", "apos" -> m.value
                "nbsp" -> " "
                "mdash" -> "—"
                "ndash" -> "–"
                "rsquo" -> "’"
                "lsquo" -> "‘"
                "rdquo" -> "”"
                "ldquo" -> "“"
                "hellip" -> "…"
                "copy" -> "©"
                "reg" -> "®"
                "trade" -> "™"
                "middot" -> "·"
                else -> ""
            }
        }
    }

    private fun readZipText(zip: ZipFile, entryName: String): String? {
        val entry = zip.getEntry(entryName) ?: return null
        return runCatching {
            zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrNull()
    }

    private fun findZipEntryName(zipEntries: Set<String>, candidatePath: String): String? {
        val normalized = normalizeZipPath(candidatePath)
        if (normalized in zipEntries) return normalized
        val lower = normalized.lowercase()
        for (name in zipEntries) {
            if (name.lowercase() == lower) return name
        }
        val suffix = "/$lower"
        for (name in zipEntries) {
            if (name.lowercase().endsWith(suffix)) return name
        }
        return null
    }

    private fun resolveRelativeHref(baseDir: String, rawHref: String): String {
        val trimmed = rawHref.trim()
        val hashIdx = trimmed.indexOf('#')
        val pathPart = safeUrlDecode(if (hashIdx >= 0) trimmed.substring(0, hashIdx) else trimmed)
            .replace('\\', '/')
        val fragment = if (hashIdx >= 0) trimmed.substring(hashIdx) else ""
        val combined = when {
            pathPart.startsWith("/") -> pathPart.removePrefix("/")
            baseDir.isBlank() -> pathPart
            else -> "$baseDir/$pathPart"
        }
        val normalized = normalizeZipPath(combined)
        return normalized + fragment
    }

    private fun normalizeZipPath(path: String): String {
        val parts = path.replace('\\', '/').split('/')
        val resolved = ArrayList<String>(parts.size)
        for (part in parts) {
            when {
                part.isEmpty() || part == "." -> continue
                part == ".." -> if (resolved.isNotEmpty()) resolved.removeAt(resolved.lastIndex)
                else -> resolved.add(part)
            }
        }
        return resolved.joinToString("/")
    }

    private fun normalizeHrefKey(rawHref: String): String {
        val trimmed = rawHref.trim()
        if (trimmed.isEmpty()) return ""
        val hashIdx = trimmed.indexOf('#')
        val pathPart = safeUrlDecode(if (hashIdx >= 0) trimmed.substring(0, hashIdx) else trimmed)
            .replace('\\', '/')
        val fragment = if (hashIdx >= 0) trimmed.substring(hashIdx) else ""
        return (normalizeZipPath(pathPart) + fragment).lowercase()
    }

    private fun safeUrlDecode(value: String): String {
        return runCatching {
            URLDecoder.decode(value.replace("+", "%2B"), "UTF-8")
        }.getOrDefault(value)
    }

    private fun localName(rawName: String?): String {
        if (rawName == null) return ""
        val colonIdx = rawName.indexOf(':')
        return if (colonIdx >= 0) rawName.substring(colonIdx + 1) else rawName
    }

    private fun collapseWhitespace(raw: String): String {
        if (raw.isEmpty()) return ""
        val sb = StringBuilder(raw.length)
        var lastSpace = true
        for (ch in raw) {
            if (ch.isWhitespace() || ch == '\u00A0') {
                if (!lastSpace) {
                    sb.append(' ')
                    lastSpace = true
                }
            } else {
                sb.append(ch)
                lastSpace = false
            }
        }
        if (sb.isNotEmpty() && sb[sb.lastIndex] == ' ') {
            sb.deleteCharAt(sb.lastIndex)
        }
        return sb.toString()
    }
}