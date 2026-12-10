package eu.kanade.tachiyomi.extension.ko.naveraudio

import keiyoushi.source.model.SChapter
import keiyoushi.source.model.SManga
import kotlinx.serialization.Serializable

@Serializable
class ApiMangaSearchResponse(
    private val pageInfo: PageInfo,
    private val searchList: List<Manga>,
) {
    val hasNextPage: Boolean get() = pageInfo.nextPage != 0
    fun toSMangas(mType: String): List<SManga> = searchList.map { it.toSManga(mType) }
}

@Serializable
class ApiMangaChapterListResponse(
    val pageInfo: PageInfo,
    val titleId: Int,
    val articleList: List<MangaChapter>,
    // Paid episodes ahead of the free ones, on the first page only
    val chargeFolderArticleList: List<MangaChapter> = emptyList(),
) {
    val hasNextPage: Boolean get() = pageInfo.nextPage != 0
}

@Serializable
class PageInfo(
    val nextPage: Int,
)

@Serializable
class MangaChapter(
    private val serviceDateDescription: String,
    private val subtitle: String,
    private val no: Int,
    private val bgm: Boolean = false,
    private val thumbnailUrl: String?,
    private val charge: Boolean = false,
    /** Readers' 0-10 score of this episode; paid episodes have none. */
    val starScore: Double? = null,
) {
    fun toSChapter(mType: String, titleId: Int, parseDate: (String) -> Long) = SChapter.create().apply {
        url = "/$mType/detail?titleId=$titleId&no=$no"
        name = subtitle
        hasMusic = bgm
        number = no.toString()
        // 202x120, as the site's episode list shows them
        thumbnail = thumbnailUrl?.let { SChapter.Thumbnail(it, 202.0 / 120) }
        if (charge) {
            // Paid until it turns free: the description says when ("N일 후 무료"), in days
            contentAccess = SChapter.ContentAccess.Locked
            note = serviceDateDescription
        } else {
            date_upload = parseDate(serviceDateDescription)
        }
    }
}

@Serializable
class Manga(
    private val thumbnailUrl: String,
    private val titleName: String,
    private val titleId: Int,
    private val finished: Boolean = false,
    private val rest: Boolean = false,
    private val communityArtists: List<Author> = emptyList(),
    private val synopsis: String = "",
    private val curationTagList: List<CurationTag> = emptyList(),
    // The info API only: followers and the age rating
    private val favoriteCount: Long? = null,
    private val age: Age? = null,
) {
    fun toSManga(mType: String) = SManga.create().apply {
        title = titleName
        description = synopsis
        thumbnail_url = thumbnailUrl
        url = "/$mType/list?titleId=$titleId"
        // Writers and original authors, then illustrators, as the site credits them
        author = communityArtists.filterNot { it.artistTypeList == listOf(PAINTER) }.joinToString { it.name }
        artist = communityArtists.filter { PAINTER in it.artistTypeList }.joinToString { it.name }.ifEmpty { null }
        status = when {
            rest -> SManga.ON_HIATUS
            finished -> SManga.COMPLETED
            else -> SManga.ONGOING
        }
        genres = curationTagList.map { it.tagName }
        stats = SManga.Stats(followers = favoriteCount)
        contentRating = when (age?.type) {
            "ALL" -> SManga.ContentRating.Everyone
            "RATE_12", "RATE_15" -> SManga.ContentRating.Teen
            "RATE_18" -> SManga.ContentRating.Adults
            else -> null
        }
    }
}

// ALL, RATE_12, RATE_15, RATE_18 or NONE
@Serializable
class Age(
    val type: String,
)

private const val PAINTER = "ARTIST_PAINTER"

@Serializable
class CurationTag(
    val tagName: String,
)

@Serializable
class Author(
    val name: String,
    val artistTypeList: List<String> = emptyList(),
)
