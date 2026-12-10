package eu.kanade.tachiyomi.extension.zh.dongmanaudio

import eu.kanade.tachiyomi.source.model.FilterList
import keiyoushi.annotation.Source
import keiyoushi.network.Fetch
import keiyoushi.network.get
import keiyoushi.source.KeiSource
import keiyoushi.source.SMangaUpdate
import keiyoushi.source.model.MangasPage
import keiyoushi.source.model.Page
import keiyoushi.source.model.SChapter
import keiyoushi.source.model.SManga
import keiyoushi.utils.asJsoup
import keiyoushi.utils.tryParseDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale

@Source
abstract class DongmanAudio : KeiSource() {

    override suspend fun getPopularMangaList(page: Int): MangasPage {
        val document = client.get("$baseUrl/dailySchedule", Fetch.DOCUMENT).asJsoup()

        val entries = document.select("div#dailyList .daily_section li a, div.daily_lst.comp li a")
            .map(::mangaFromElement)
            .distinctBy { it.url }

        return MangasPage(entries, false)
    }

    private fun mangaFromElement(element: Element): SManga = SManga.create().apply {
        setUrlWithoutDomain(element.attr("href"))
        title = element.selectFirst("p.subj")!!.text()
        thumbnail_url = element.selectFirst("img")?.attr("abs:src")
    }

    override suspend fun getLatestMangaList(page: Int): MangasPage {
        val document = client.get("$baseUrl/dailySchedule?sortOrder=UPDATE&webtoonCompleteType=ONGOING", Fetch.DOCUMENT).asJsoup()
        val day = when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
            Calendar.SUNDAY -> "div._list_SUNDAY"
            Calendar.MONDAY -> "div._list_MONDAY"
            Calendar.TUESDAY -> "div._list_TUESDAY"
            Calendar.WEDNESDAY -> "div._list_WEDNESDAY"
            Calendar.THURSDAY -> "div._list_THURSDAY"
            Calendar.FRIDAY -> "div._list_FRIDAY"
            Calendar.SATURDAY -> "div._list_SATURDAY"
            else -> "div"
        }

        val entries = document.select("div#dailyList > $day li > a")
            .map(::mangaFromElement)
            .distinctBy { it.url }

        return MangasPage(entries, false)
    }

    override suspend fun getSearchMangaList(page: Int, query: String, filters: FilterList): MangasPage {
        val url = baseUrl.toHttpUrl().newBuilder().apply {
            addPathSegment("search")
            addQueryParameter("keyword", query)
            if (page > 1) {
                addQueryParameter("page", page.toString())
            }
        }.build()

        val document = client.get(url, Fetch.DOCUMENT).asJsoup()
        val entries = document.select("#content > div.card_wrap.search ul:not(#filterLayer) li a")
            .map(::mangaFromElement)
        val hasNextPage = document.selectFirst("div.more_area, div.paginate a[onclick] + a") != null

        return MangasPage(entries, hasNextPage)
    }

    override suspend fun fetchMangaUpdate(
        manga: SManga,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SMangaUpdate = coroutineScope {
        val onHiatus = async { fetchDetails && isOnHiatus(manga) }
        val document = client.get(getMangaUrl(manga), Fetch.DOCUMENT).asJsoup()

        val updatedManga = mangaDetailsParse(document, onHiatus.await()).apply { url = manga.url }

        SMangaUpdate(updatedManga, if (fetchChapters) chapterListParse(document) else chapters)
    }

    // Only the mobile page says a series is on hiatus; the desktop one keeps its schedule
    private suspend fun isOnHiatus(manga: SManga): Boolean {
        val url = getMangaUrl(manga).toHttpUrl().newBuilder().host(MOBILE_HOST).build()
        return try {
            client.get(url, Fetch.DOCUMENT).asJsoup().selectFirst(".info_update .ico_hiatus_cn") != null
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            false
        }
    }

    private fun mangaDetailsParse(document: Document, onHiatus: Boolean): SManga {
        val detailElement = document.selectFirst(".detail_header .info")
        val infoElement = document.selectFirst("#_asideDetail")

        return SManga.create().apply {
            title = document.selectFirst("h1.subj, h3.subj")!!.text()
            author = detailElement?.selectFirst(".author:nth-of-type(1)")?.ownText()
                ?: detailElement?.selectFirst(".author_area")?.ownText()
            artist = detailElement?.selectFirst(".author:nth-of-type(2)")?.ownText()
                ?: detailElement?.selectFirst(".author_area")?.ownText() ?: author
            // One element, genres separated by spaces: "古风 少年"
            genres = detailElement?.select(".genre").orEmpty().flatMap { it.text().split(' ') }.filter(String::isNotBlank)
            description = infoElement?.selectFirst("p.summary")?.text()
            status = with(infoElement?.selectFirst("p.day_info")?.text().orEmpty()) {
                when {
                    onHiatus -> SManga.ON_HIATUS
                    contains("更新") -> SManga.ONGOING
                    contains("完结") -> SManga.COMPLETED
                    else -> SManga.UNKNOWN
                }
            }
            language = lang
            readingMode = SManga.ReadingMode.LongStrip
            banner = document.selectFirst(".detail_bg[style]")?.attr("style")
                ?.let { backgroundUrlRegex.find(it)?.groupValues?.get(1) }
            rating = document.selectFirst("#_starScoreAverage")?.text()?.toDoubleOrNull()
                ?.let { SManga.Rating(it, 10) }
            thumbnail_url = run {
                val picElement = document.selectFirst("#content > div.cont_box > div.detail_body")
                val discoverPic = document.selectFirst("#content > div.cont_box > div.detail_header > span.thmb")
                picElement?.attr("style")
                    ?.substringAfter("url(")
                    ?.substringBeforeLast(")")
                    ?.removeSurrounding("\"")
                    ?.removeSurrounding("'")
                    ?.takeUnless { it.isBlank() }
                    ?: discoverPic?.selectFirst("img:not([alt='Representative image'])")
                        ?.attr("src")
            }
        }
    }

    private suspend fun chapterListParse(firstPage: Document): List<SChapter> {
        var document = firstPage
        var continueParsing = true
        val chapters = mutableListOf<SChapter>()

        while (continueParsing) {
            document.select("ul#_listUl li").map { chapters.add(chapterFromElement(it)) }
            document.select("div.paginate a[onclick] + a").let { element ->
                if (element.isNotEmpty()) {
                    document = client.get(element.attr("abs:href"), Fetch.DOCUMENT).asJsoup()
                } else {
                    continueParsing = false
                }
            }
        }
        return chapters
    }

    private fun chapterFromElement(element: Element): SChapter = SChapter.create().apply {
        name = element.selectFirst("span.subj span")!!.text()
        hasMusic = element.selectFirst("em.ico_bgm") != null
        setUrlWithoutDomain(element.selectFirst("a")!!.absUrl("href"))
        date_upload = dateFormat.tryParseDate(element.selectFirst("span.date")?.text())
        number = element.selectFirst("span.tx")?.text()?.removePrefix("#")?.takeIf { it.toIntOrNull() != null }
        thumbnail = element.selectFirst(".thmb img[src]")?.let { img ->
            val width = img.attr("width").toDoubleOrNull()
            val height = img.attr("height").toDoubleOrNull()
            val aspectRatio = if (width != null && height != null && height > 0) width / height else 1.0
            SChapter.Thumbnail(img.absUrl("src"), aspectRatio)
        }
    }

    private val backgroundUrlRegex = Regex("""url\(['"]?([^'")]+)""")

    private val dateFormat = DateTimeFormatter.ofPattern("yyyy-M-d", Locale.ENGLISH)

    override suspend fun getPageList(chapter: SChapter): List<Page> {
        val document = client.get(getChapterUrl(chapter), Fetch.DOCUMENT).asJsoup()

        val pages = document.select("div#_imageList > img").mapIndexed { i, element ->
            Page(i, imageUrl = element.attr("data-url"))
        }

        // One track per episode, named in an inline prismplayer script; it starts at the top (the page's start-image
        // hook never matches) and doesn't loop.
        val script = document.select("div#naverAudioPlayer script").joinToString("\n") { it.data() }
        val music = bgmRegex.find(script)?.groupValues?.get(1)?.let { baseUrl.toHttpUrl().resolve(it)?.toString() }
        if (music != null) pages.forEach { it.musicKey = music }

        return pages
    }

    private val bgmRegex = Regex("""["']?source["']?\s*:\s*["']([^"']+)["']""")
}

private const val MOBILE_HOST = "m.dongmanmanhua.cn"
