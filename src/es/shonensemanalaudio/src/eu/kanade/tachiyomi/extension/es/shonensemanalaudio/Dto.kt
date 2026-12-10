package eu.kanade.tachiyomi.extension.es.shonensemanalaudio

import keiyoushi.source.model.SManga
import keiyoushi.utils.MarkdownDescription
import keiyoushi.utils.parseAs
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.jsoup.nodes.Document

@Serializable
class MangaDto(
    val slug: String,
    val name: String,
    val description: String?,
    val year: String,
    val author: String,
    @SerialName("card_image")
    val cardImage: String,
    @SerialName("genre_name")
    val genreName: String,
    val tags: List<String>,
)

@Serializable
class ReaderChapterDto(
    val osts: List<OstDto>?,
    val ostTransitions: List<OstTransitionDto>?,
)

@Serializable
class OstDto(
    val id: Int,
    val src: String?,
)

@Serializable
class OstTransitionDto(
    val page: Int,
    val progress: Double?,
    val pageEnd: Int?,
    val progressEnd: Double?,
    val to: Int?,
)

private val catalogMarker = Regex("""mangaDataJson\s*=\s*"""")

internal fun Document.extractCatalog(): List<MangaDto> {
    val script = selectFirst("script:containsData(mangaDataJson)")!!.data()
    val start = script.indexOf('"', catalogMarker.find(script)!!.range.last) + 1
    val end = script.indexOf("]\";", start)
    return "\"${script.substring(start, end)}]\"".parseAs<String>().parseAs()
}

fun MangaDto.toSManga(): SManga = SManga.create().apply {
    title = name
    url = "/manga/$slug"
    thumbnail_url = cardImage
    author = this@toSManga.author.takeIf(String::isNotEmpty)
    genres = (listOf(genreName) + tags).filter(String::isNotEmpty)
    description = MarkdownDescription.Builder().description(this@toSManga.description).build()
    extraInfo = listOfNotNull(year.trim().takeIf(String::isNotEmpty)?.let { SManga.ExtraInfo("Año", it) })
    language = "es"
    initialized = true
}

/**
 * The track the site's reader plays at the top of each page, by page index; null where it is silent.
 * A transition covers 1-based positions from page + progress up to, not including, pageEnd + progressEnd,
 * and the first transition in order that covers a position wins.
 */
fun ReaderChapterDto.trackPerPage(pageCount: Int): List<String?> {
    val sources = osts.orEmpty().filterNot { it.src.isNullOrBlank() }.associate { it.id to it.src }
    val transitions = ostTransitions.orEmpty()
    return (1..pageCount).map { page ->
        transitions.firstOrNull {
            page >= it.page + (it.progress ?: 0.0) && (it.pageEnd == null || page < it.pageEnd + (it.progressEnd ?: 0.0))
        }?.let { sources[it.to] }
    }
}
