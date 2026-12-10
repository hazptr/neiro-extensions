package eu.kanade.tachiyomi.extension.all.webtoons

import kotlinx.serialization.Serializable

typealias EpisodeListResponse = ResultDto<EpisodeList>

@Serializable
class ResultDto<T>(
    val result: T,
)

@Serializable
class EpisodeList(
    val episodeList: List<Episode>,
)

@Serializable
class Episode(
    val episodeNo: Int? = null,
    val episodeTitle: String,
    val viewerLink: String,
    val exposureDateMillis: Long,
    val thumbnail: String?,
    val hasBgm: Boolean = false,
) {
    var chapterNumber = -1f
    var seasonNumber = 1
}

// The mobile series page inlines window.__titleHomeState__ (Canvas: __challengeTitleHomeState__); its dto carries
// the exact counts and the age rating
@Serializable
class TitleHome(
    val title: TitleInfo? = null,
    val challengeTitle: TitleInfo? = null,
    val tag: TitleTags? = null,
) {
    val info: TitleInfo? get() = title ?: challengeTitle
}

@Serializable
class TitleTags(
    val tagList: List<String> = emptyList(),
)

@Serializable
class TitleInfo(
    val readCount: Long? = null,
    val favoriteCount: Long? = null,
    val contentRating: String? = null,
    val mature: Boolean = false,
    val regionalContentRatingMap: Map<String, String> = emptyMap(),
    // Originals: the localized status line ("On hiatus", "New Episode Every Monday")
    val titleStatusString: String? = null,
    // Canvas: SERIES, REST or TERMINATION
    val restTerminationStatus: String? = null,
)

@Serializable
class LikeCounts(
    val contents: List<LikeContent>,
)

@Serializable
class LikeContent(
    val contentsId: String,
    val reactions: List<Reaction> = emptyList(),
)

@Serializable
class Reaction(
    val reactionType: String,
    val count: Long,
)

@Serializable
class MotionToonResponse(
    val assets: MotionToonAssets,
)

@Serializable
class MotionToonAssets(
    val images: Map<String, String>,
)

// Background music ("sound episodes"). The viewer page inlines a window.__audioProperties__
// object; each entry names an audio track plus the images it should start and stop on.
@Serializable
class EpisodeBgm(
    val audioId: String,
    val playImageUrl: String = "",
    val stopImageUrl: String = "",
)

// Naver audiocloud hands back a base64 blob that wraps the real, signed media URL.
@Serializable
class AudioToken(
    val playToken: String,
)

@Serializable
class PlayToken(
    val audioInfo: AudioInfo,
)

@Serializable
class AudioInfo(
    val url: String,
    val expireTime: Long,
)
