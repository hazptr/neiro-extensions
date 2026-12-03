package eu.kanade.tachiyomi.extension.ko.naveraudio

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
import keiyoushi.utils.parseAs
import keiyoushi.utils.tryParseDate
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import okhttp3.Response
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val dateFormat = DateTimeFormatter.ofPattern("yy.M.d")
private val seoulZone = ZoneId.of("Asia/Seoul")

@Source
abstract class NaverAudio : KeiSource() {

    // Challenge and Best Challenge episodes carry no background music, so only the regular series is here.
    private val mType = "webtoon"

    internal val mobileUrl = "https://m.comic.naver.com"

    // 1.4 stored absolute m.comic.naver.com URLs for entries added from popular/latest
    private fun SManga.titleId() = url.substringAfter("titleId=").substringBefore("&")

    override fun getMangaUrl(manga: SManga): String = "$baseUrl/$mType/list?titleId=${manga.titleId()}"

    // ============================== Popular ==============================

    override suspend fun getPopularMangaList(page: Int): MangasPage = client.get("$mobileUrl/$mType/weekday?sort=ALL_READER", Fetch.DOCUMENT).let(::parseMangaList)

    private fun parseMangaList(response: Response): MangasPage {
        val document = response.asJsoup()
        val mangas = document.select(".list_toon > [class='item ']").mapNotNull { element ->
            val url = element.selectFirst("a")?.attr("abs:href") ?: return@mapNotNull null
            val title = element.selectFirst("strong")?.text() ?: return@mapNotNull null

            SManga.create().apply {
                setUrlWithoutDomain(url)
                this.title = title
                this.author = element.selectFirst("span.author")?.text()?.split(" / ")?.joinToString() ?: ""
                this.thumbnail_url = element.selectFirst("img")?.attr("abs:src")
            }
        }
        return MangasPage(mangas, false)
    }

    // ============================== Latest ===============================

    override suspend fun getLatestMangaList(page: Int): MangasPage = client.get("$mobileUrl/$mType/weekday?sort=UPDATE", Fetch.DOCUMENT).let(::parseMangaList)

    // ============================== Search ===============================

    override suspend fun getSearchMangaList(page: Int, query: String, filters: FilterList): MangasPage {
        val result = client.get("$baseUrl/api/search/$mType?keyword=$query&page=$page", Fetch.XHR)
            .parseAs<ApiMangaSearchResponse>()
        return MangasPage(result.toSMangas(mType), result.hasNextPage)
    }

    // ============================== Details ==============================

    override suspend fun fetchMangaUpdate(
        manga: SManga,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SMangaUpdate = coroutineScope {
        val titleId = manga.titleId()
        // The first list page serves both the details' rating and the start of the chapter list
        val firstPage = async { fetchChapterPage(titleId, 1) }

        val details = if (fetchDetails) {
            async {
                client.get("$baseUrl/api/article/list/info?titleId=$titleId", Fetch.XHR)
                    .parseAs<Manga>()
                    .toSManga(mType)
                    .apply {
                        url = manga.url
                        language = lang
                        readingMode = SManga.ReadingMode.LongStrip
                        // No series rating on the site: the mean of the latest episodes' scores
                        rating = firstPage.await().articleList.mapNotNull { it.starScore }
                            .takeIf { it.isNotEmpty() }
                            ?.let { SManga.Rating(it.average(), 10) }
                    }
            }
        } else {
            null
        }

        val chapterList = if (fetchChapters) {
            async { fetchChapterList(titleId, firstPage.await()) }
        } else {
            null
        }

        SMangaUpdate(
            details?.await() ?: manga,
            chapterList?.await() ?: chapters,
        )
    }

    // ============================= Chapters ==============================

    private suspend fun fetchChapterPage(titleId: String, page: Int) = client.get("$baseUrl/api/article/list?titleId=$titleId&page=$page", Fetch.XHR)
        .parseAs<ApiMangaChapterListResponse>()

    private suspend fun fetchChapterList(titleId: String, firstPage: ApiMangaChapterListResponse): List<SChapter> {
        val chapters = mutableListOf<SChapter>()
        var result = firstPage

        while (true) {
            chapters.addAll(
                (result.chargeFolderArticleList + result.articleList).map { chapter ->
                    chapter.toSChapter(mType, result.titleId, ::parseChapterDate)
                },
            )

            if (!result.hasNextPage) break

            result = fetchChapterPage(titleId, result.pageInfo.nextPage)
        }

        return chapters
    }

    private fun parseChapterDate(date: String): Long = if (date.contains(":")) {
        System.currentTimeMillis()
    } else {
        dateFormat.tryParseDate(date, seoulZone)
    }

    // =============================== Pages ===============================

    override suspend fun getPageList(chapter: SChapter): List<Page> {
        val document = client.get(getChapterUrl(chapter), Fetch.DOCUMENT).asJsoup()

        var urls = document.select(".wt_viewer img").map { it.attr("abs:src").ifEmpty { it.attr("src") } }
        if (urls.isEmpty()) {
            urls = document.select(".toon_view_lst img.toon_image").map {
                it.attr("abs:data-src").ifEmpty { it.attr("abs:src") }
            }
        }

        val pages = urls.mapIndexed { index, url -> Page(index, imageUrl = url) }

        // One track per episode, from the top, not looping. Older episodes point at `/bgsound/<uuid>.mp3` without the
        // `bgm_` prefix: real tracks too (HEAD reports length 0, GET returns the audio).
        val music = document.selectFirst("audio#bgmPlayer source[src]")?.attr("abs:src")
        if (music != null) pages.forEach { it.backgroundMusicUrl = music }

        return pages
    }
}
