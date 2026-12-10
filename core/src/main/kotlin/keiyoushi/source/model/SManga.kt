package keiyoushi.source.model

import eu.kanade.tachiyomi.source.model.UpdateStrategy
import kotlinx.serialization.json.JsonObject

/**
 * A manga as sources build it. [KeiSource][keiyoushi.source.KeiSource] hands it to the app as the lib's `SManga`,
 * setting each member the app has and putting the rest in the description where it fits. See the lib's `SManga`
 * for what each member means; [rating], [trackers] and [links] take the site's own forms and are converted.
 */
@Suppress("PropertyName")
class SManga {
    var url: String = ""
    var title: String = ""
    var altTitles: List<String> = emptyList()
    var thumbnail_url: String? = null
    var banner: String? = null
    var artist: String? = null
    var author: String? = null
    var status: Int = UNKNOWN
    var language: String? = null
    var originalLanguage: String? = null
    var contentRating: ContentRating? = null
    var description: String? = null
    var genres: List<String> = emptyList()
    var readingMode: ReadingMode? = null

    /** The site's rating on its own scale: [Rating.value] out of [Rating.max]. */
    var rating: Rating? = null

    /** Tracker ids keyed by the lib's `SManga.Tracker` name, in any case; other keys are dropped. */
    var trackers: Map<String, String> = emptyMap()
    var links: List<Link> = emptyList()
    var extraInfo: List<ExtraInfo> = emptyList()
    var stats: Stats = Stats()
    var update_strategy: UpdateStrategy = UpdateStrategy.ALWAYS_UPDATE
    var memo: JsonObject = JsonObject(emptyMap())
    var initialized: Boolean = false

    enum class ContentRating { Everyone, Teen, Mature, Adults }

    enum class ReadingMode { RightToLeft, LeftToRight, LongStrip }

    class Rating(val value: Double, val max: Int, val votes: Int? = null)

    class Link(val label: String, val url: String, val language: String? = null)

    class ExtraInfo(val label: String, val value: String)

    data class Stats(val views: Long? = null, val likes: Long? = null, val followers: Long? = null)

    companion object {
        const val UNKNOWN = 0
        const val ONGOING = 1
        const val COMPLETED = 2
        const val LICENSED = 3
        const val PUBLISHING_FINISHED = 4
        const val CANCELLED = 5
        const val ON_HIATUS = 6
        const val DROPPED = 7
        const val UPCOMING = 8

        fun create() = SManga()
    }
}
