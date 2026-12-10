package keiyoushi.source.model

import keiyoushi.utils.MarkdownDescription
import java.math.BigDecimal
import kotlin.math.roundToInt
import eu.kanade.tachiyomi.source.model.MangasPage as LibMangasPage
import eu.kanade.tachiyomi.source.model.Page as LibPage
import eu.kanade.tachiyomi.source.model.SChapter as LibSChapter
import eu.kanade.tachiyomi.source.model.SManga as LibSManga
import eu.kanade.tachiyomi.source.model.SMangaUpdate as LibSMangaUpdate

/**
 * Which of the lib's newer members the app has. An app has one when it declares it with the lib's name and JVM
 * signature; a member it lacks must never be touched, it throws a LinkageError.
 */
internal object AppSupport {
    private val manga by lazy { setters(LibSManga::class.java) }
    private val chapter by lazy { setters(LibSChapter::class.java) }

    private const val MODEL = "eu.kanade.tachiyomi.source.model"
    private val LONG = Long::class.javaObjectType

    // An app can declare a class under the same name with other constructors
    private fun hasConstructor(cls: String, vararg params: Class<*>) = runCatching { Class.forName("$MODEL.$cls").getConstructor(*params) }.isSuccess

    val altTitles by lazy { "setAltTitles(java.util.List)" in manga }
    val banner by lazy { "setBanner(java.lang.String)" in manga }
    val mangaLanguage by lazy { "setLanguage(java.lang.String)" in manga }
    val originalLanguage by lazy { "setOriginalLanguage(java.lang.String)" in manga }
    val contentRating by lazy { "setContentRating($MODEL.SManga\$ContentRating)" in manga }
    val genres by lazy { "setGenres(java.util.List)" in manga }
    val readingMode by lazy { "setReadingMode($MODEL.SManga\$ReadingMode)" in manga }
    val rating by lazy {
        "setRating($MODEL.SManga\$Rating)" in manga &&
            hasConstructor("SManga\$Rating", Int::class.java, Int::class.javaObjectType)
    }
    val trackers by lazy {
        "setTrackers(java.util.Map)" in manga && runCatching { Class.forName("$MODEL.SManga\$Tracker") }.isSuccess
    }
    val externalLinks by lazy {
        "setExternalLinks(java.util.List)" in manga &&
            hasConstructor("SManga\$ExternalLink", String::class.java, String::class.java, String::class.java)
    }
    val mangaStats by lazy {
        "setStats($MODEL.SManga\$Stats)" in manga && hasConstructor("SManga\$Stats", LONG, LONG, LONG)
    }
    val extraInfo by lazy {
        "setExtraInfo(java.util.List)" in manga && hasConstructor("SManga\$ExtraInfo", String::class.java, String::class.java)
    }

    val number by lazy { "setNumber(java.lang.String)" in chapter }
    val volume by lazy { "setVolume(java.lang.String)" in chapter }
    val scanlators by lazy { "setScanlators(java.util.List)" in chapter }
    val chapterLanguage by lazy { "setLanguage(java.lang.String)" in chapter }
    val contentAccess by lazy { "setContentAccess($MODEL.SChapter\$ContentAccess)" in chapter }
    val note by lazy { "setNote(java.lang.String)" in chapter }
    val thumbnail by lazy {
        "setThumbnail($MODEL.SChapter\$Thumbnail)" in chapter &&
            hasConstructor("SChapter\$Thumbnail", String::class.java, Double::class.java)
    }
    val chapterStats by lazy {
        "setStats($MODEL.SChapter\$Stats)" in chapter && hasConstructor("SChapter\$Stats", LONG, LONG)
    }

    val music by lazy { MusicSupport(LibSChapter::class.java, LibPage::class.java) }

    // The related list goes in the primary constructor's third lambda; apps before it have (SManga, List) only
    val relatedUpdate by lazy { hasConstructor("SMangaUpdate", Function1::class.java, Function1::class.java, Function1::class.java) }
    val listUpdate: java.lang.reflect.Constructor<LibSMangaUpdate> by lazy {
        LibSMangaUpdate::class.java.getConstructor(LibSManga::class.java, List::class.java)
    }
}

private fun setters(cls: Class<*>): Set<String> = cls.methods
    .filter { it.parameterTypes.size == 1 }
    .mapTo(HashSet()) { "${it.name}(${it.parameterTypes[0].name})" }

/** Whether an app with these `SChapter` and `Page` classes has the lib's music members. */
internal class MusicSupport(chapter: Class<*>, page: Class<*>) {
    val hasMusic = "setHasMusic(boolean)" in setters(chapter)
    val musicKey = "setMusicKey(java.lang.String)" in setters(page)
}

internal fun SManga.toLib(target: LibSManga = LibSManga.create()): LibSManga = target.also {
    it.url = url
    it.title = title
    it.thumbnail_url = thumbnail_url
    it.artist = artist
    it.author = author
    it.status = status
    it.description = fallbackDescription()
    it.genre = genres.joinToString().ifEmpty { null }
    it.update_strategy = update_strategy
    it.memo = memo
    it.initialized = initialized

    if (AppSupport.altTitles) it.altTitles = altTitles
    if (AppSupport.banner) it.banner = banner
    if (AppSupport.mangaLanguage) it.language = language
    if (AppSupport.originalLanguage) it.originalLanguage = originalLanguage
    if (AppSupport.contentRating) it.contentRating = contentRating?.let { r -> LibSManga.ContentRating.valueOf(r.name) }
    if (AppSupport.genres) it.genres = genres
    if (AppSupport.readingMode) it.readingMode = readingMode?.let { mode -> LibSManga.ReadingMode.valueOf(mode.name) }
    if (AppSupport.rating) it.rating = rating?.percent()?.let { score -> LibSManga.Rating(score, rating?.votes) }
    if (AppSupport.trackers) it.trackers = trackers.toLibTrackers()
    if (AppSupport.externalLinks) it.externalLinks = links.map { l -> LibSManga.ExternalLink(l.label, l.url, l.language) }
    if (AppSupport.mangaStats) it.stats = LibSManga.Stats(stats.views, stats.likes, stats.followers)
    if (AppSupport.extraInfo) it.extraInfo = extraInfo.map { e -> LibSManga.ExtraInfo(e.label, e.value) }
}

/** The rating as the lib's percentile score, rounded; null when it isn't one from 0 to 100. */
private fun SManga.Rating.percent(): Int? {
    if (max <= 0 || !value.isFinite()) return null
    return (value / max * 100).roundToInt().takeIf { it in 0..100 }
}

/** Trackers by the lib's enum, matched to core's keys by name; keys it doesn't know are dropped. */
private fun Map<String, String>.toLibTrackers(): Map<LibSManga.Tracker, String> = entries.mapNotNull { (key, id) ->
    LibSManga.Tracker.entries.firstOrNull { it.name.equals(key, ignoreCase = true) }?.let { it to id }
}.toMap()

/**
 * The description, with what the app can't show itself put in where it has a place: rating, extra info, alt titles,
 * links.
 */
internal fun SManga.fallbackDescription(appShowsExtraInfo: Boolean = AppSupport.extraInfo): String? {
    val shownRating = rating.takeUnless { AppSupport.rating }
    val shownExtraInfo = extraInfo.takeUnless { appShowsExtraInfo }.orEmpty()
    val shownAltTitles = altTitles.takeUnless { AppSupport.altTitles }.orEmpty()
    val shownLinks = links.takeUnless { AppSupport.externalLinks }.orEmpty()
    if (shownRating == null && shownExtraInfo.isEmpty() && shownAltTitles.isEmpty() && shownLinks.isEmpty()) return description

    return MarkdownDescription.Builder()
        .rating(shownRating?.value, shownRating?.max ?: 10, shownRating?.votes)
        .markdown(description)
        .apply { shownExtraInfo.forEach { field(it.label, it.value) } }
        .altTitles(shownAltTitles)
        .links(shownLinks.map { it.label to it.url })
        .build()
}

internal fun LibSManga.toCore(): SManga = SManga().also {
    it.url = url
    // The app's SManga leaves title unset when it only knows the url
    it.title = runCatching { title }.getOrDefault("")
    it.thumbnail_url = thumbnail_url
    it.artist = artist
    it.author = author
    it.status = status
    it.description = description
    it.update_strategy = update_strategy
    it.memo = memo
    it.initialized = initialized

    if (AppSupport.altTitles) it.altTitles = altTitles
    if (AppSupport.banner) it.banner = banner
    if (AppSupport.mangaLanguage) it.language = language
    if (AppSupport.originalLanguage) it.originalLanguage = originalLanguage
    if (AppSupport.contentRating) it.contentRating = contentRating?.let { r -> SManga.ContentRating.valueOf(r.name) }
    it.genres = (if (AppSupport.genres) genres else null).orEmpty().ifEmpty { genre.splitList() }
    if (AppSupport.readingMode) it.readingMode = readingMode?.let { mode -> SManga.ReadingMode.valueOf(mode.name) }
    if (AppSupport.rating) it.rating = rating?.let { r -> SManga.Rating(r.score / 10.0, 10, r.votes) }
    if (AppSupport.trackers) it.trackers = trackers.entries.associate { (tracker, id) -> tracker.name.lowercase() to id }
    if (AppSupport.externalLinks) it.links = externalLinks.map { l -> SManga.Link(l.label, l.url, l.language) }
    if (AppSupport.mangaStats) it.stats = stats.let { s -> SManga.Stats(s.views, s.likes, s.followers) }
    if (AppSupport.extraInfo) it.extraInfo = extraInfo.map { e -> SManga.ExtraInfo(e.label, e.value) }
}

internal fun SChapter.toLib(
    target: LibSChapter = LibSChapter.create(),
    music: MusicSupport = AppSupport.music,
): LibSChapter = target.also {
    it.url = url
    it.name = fallbackName(appShowsMusic = music.hasMusic)
    it.chapter_number = number?.toFloatOrNull() ?: -1f
    it.scanlator = scanlators.joinToString().ifEmpty { null }
    it.date_upload = date_upload
    it.memo = memo

    if (AppSupport.volume) it.volume = volume
    if (AppSupport.number) it.number = number
    if (AppSupport.scanlators) it.scanlators = scanlators
    if (AppSupport.chapterLanguage) it.language = language
    if (AppSupport.contentAccess) it.contentAccess = contentAccess.toLib()
    if (AppSupport.note) it.note = note
    if (AppSupport.thumbnail) it.thumbnail = thumbnail?.let { t -> t.url?.let { url -> LibSChapter.Thumbnail(url, t.aspectRatio) } }
    if (AppSupport.chapterStats) it.stats = LibSChapter.Stats(stats.views, stats.likes)
    if (music.hasMusic) it.hasMusic = hasMusic
}

/** The name, marked with what the app can't show itself: a lock, background music. */
internal fun SChapter.fallbackName(
    appShowsAccess: Boolean = AppSupport.contentAccess,
    appShowsMusic: Boolean = AppSupport.music.hasMusic,
): String {
    val lock = if (!appShowsAccess && contentAccess.isLocked()) "🔒 " else ""
    val music = if (!appShowsMusic && hasMusic) " ♫" else ""
    return "$lock$name$music"
}

private fun SChapter.ContentAccess.isLocked() = when (this) {
    SChapter.ContentAccess.Open, SChapter.ContentAccess.Unlocked -> false
    SChapter.ContentAccess.Locked -> true
    is SChapter.ContentAccess.Scheduled -> unlockAt.toEpochMilliseconds() > System.currentTimeMillis()
}

private fun SChapter.ContentAccess.toLib() = when (this) {
    SChapter.ContentAccess.Open -> LibSChapter.ContentAccess.Open
    SChapter.ContentAccess.Unlocked -> LibSChapter.ContentAccess.Unlocked
    SChapter.ContentAccess.Locked -> LibSChapter.ContentAccess.Locked
    is SChapter.ContentAccess.Scheduled -> LibSChapter.ContentAccess.Scheduled(unlockAt)
}

internal fun LibSChapter.toCore(): SChapter = SChapter().also {
    it.url = url
    it.name = name
    it.date_upload = date_upload
    it.memo = memo

    it.number = (if (AppSupport.number) number else null) ?: chapter_number.takeIf { n -> n >= 0 }?.toNumberString()
    it.scanlators = (if (AppSupport.scanlators) scanlators else null).orEmpty().ifEmpty { scanlator.splitList() }
    if (AppSupport.volume) it.volume = volume
    if (AppSupport.chapterLanguage) it.language = language
    if (AppSupport.contentAccess) {
        it.contentAccess = when (val access = contentAccess) {
            LibSChapter.ContentAccess.Open -> SChapter.ContentAccess.Open
            LibSChapter.ContentAccess.Unlocked -> SChapter.ContentAccess.Unlocked
            LibSChapter.ContentAccess.Locked -> SChapter.ContentAccess.Locked
            is LibSChapter.ContentAccess.Scheduled -> SChapter.ContentAccess.Scheduled(access.unlockAt)
        }
    }
    if (AppSupport.note) it.note = note
    if (AppSupport.thumbnail) it.thumbnail = thumbnail?.let { t -> SChapter.Thumbnail(t.url, t.aspectRatio) }
    if (AppSupport.chapterStats) it.stats = stats.let { s -> SChapter.Stats(s.views, s.likes) }
    if (AppSupport.music.hasMusic) it.hasMusic = hasMusic
}

// (index, url, imageUrl, uri) is the constructor every app has
@Suppress("DEPRECATION")
internal fun Page.toLib(): LibPage = LibPage(index, url, imageUrl, null).also {
    if (AppSupport.music.musicKey) it.musicKey = musicKey
}

@Suppress("DEPRECATION")
internal fun LibPage.toCore() = Page(index, url, imageUrl, if (AppSupport.music.musicKey) musicKey else null)

/** The lib's update, carrying [related] only to an app that takes it; the app runs it when it wants the list. */
internal fun libMangaUpdate(
    manga: LibSManga,
    chapters: List<LibSChapter>,
    related: (suspend () -> List<LibSManga>)?,
): LibSMangaUpdate = if (related != null && AppSupport.relatedUpdate) {
    LibSMangaUpdate({ manga }, { chapters }, related)
} else {
    AppSupport.listUpdate.newInstance(manga, chapters)
}

internal fun MangasPage.toLib() = LibMangasPage(mangas.map { it.toLib() }, hasNextPage)

private fun String?.splitList() = this?.split(",")?.map(String::trim)?.filter(String::isNotEmpty).orEmpty()

private fun Float.toNumberString() = BigDecimal(toString()).stripTrailingZeros().toPlainString()
