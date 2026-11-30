package eu.kanade.tachiyomi.extension.all.webtoons

/**
 * The track playing on each of [pageCount] pages, as an [EpisodeBgm.audioId] or null for silence, as the site's player
 * plays them reading down: a track starts on its play image, replacing the one playing, and stops on its stop image.
 * [imageUrls] are the episode's images (their `data-url`), the first pages.
 */
internal fun List<EpisodeBgm>.trackPerPage(imageUrls: List<String>, pageCount: Int): List<String?> {
    fun anchor(image: String) = imageUrls.indexOfFirst { it.indexOf(image) > 0 }.takeIf { it >= 0 }

    val anchors = map { (anchor(it.playImageUrl) ?: 0) to anchor(it.stopImageUrl) }
    var playing: String? = null
    return List(pageCount) { page ->
        for ((bgm, range) in zip(anchors)) {
            if (range.first == page && playing != bgm.audioId) {
                playing = bgm.audioId
                break
            }
            if (range.second == page && playing == bgm.audioId) playing = null
        }
        playing
    }
}
