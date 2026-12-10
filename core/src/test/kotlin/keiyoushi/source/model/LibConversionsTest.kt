package keiyoushi.source.model

import eu.kanade.tachiyomi.source.model.UpdateStrategy
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import eu.kanade.tachiyomi.source.model.SChapter as LibSChapter
import eu.kanade.tachiyomi.source.model.SManga as LibSManga

class LibConversionsTest {
    @Test
    fun `the stub's members are detected`() {
        assertTrue(AppSupport.mangaStats)
        assertTrue(AppSupport.chapterStats)
        assertTrue(AppSupport.extraInfo)
        assertTrue(AppSupport.relatedUpdate)
        assertTrue(AppSupport.music.hasMusic)
        assertTrue(AppSupport.music.musicKey)
    }

    @Test
    fun `an app without the music members gets none`() {
        val music = MusicSupport(MihonChapter::class.java, MihonPage::class.java)
        assertFalse(music.hasMusic)
        assertFalse(music.musicKey)
    }

    @Test
    fun `music is a flag where the app has one`() {
        val chapter = SChapter.create().apply {
            url = "/c"
            name = "Ep. 3"
            hasMusic = true
        }
        val lib = chapter.toLib(AppChapter())
        assertEquals("Ep. 3", lib.name)
        assertTrue(lib.hasMusic)
        assertTrue(lib.toCore().hasMusic)
        assertFalse(SChapter.create().apply { name = "x" }.toLib(AppChapter()).hasMusic)
    }

    @Test
    fun `music marks the name where the app has no flag`() {
        val chapter = SChapter.create().apply {
            name = "Ep. 3"
            hasMusic = true
        }
        val lib = chapter.toLib(AppChapter(), MusicSupport(MihonChapter::class.java, MihonPage::class.java))
        assertEquals("Ep. 3 ♫", lib.name)
        assertFalse(lib.hasMusic)
        assertEquals("Ep. 3", chapter.fallbackName(appShowsAccess = true, appShowsMusic = true))
        chapter.contentAccess = SChapter.ContentAccess.Locked
        assertEquals("🔒 Ep. 3 ♫", chapter.fallbackName(appShowsAccess = false, appShowsMusic = false))
        chapter.hasMusic = false
        assertEquals("Ep. 3", chapter.fallbackName(appShowsAccess = true, appShowsMusic = false))
    }

    @Test
    fun `extra info round-trips where the app has it`() {
        val manga = SManga.create().apply {
            url = "/m"
            title = "x"
            description = "Story."
            extraInfo = listOf(SManga.ExtraInfo("Año", "2005"))
        }
        val lib = manga.toLib(AppManga())
        assertEquals(listOf("Año" to "2005"), lib.extraInfo.map { it.label to it.value })
        assertEquals("Story.", lib.description)
        assertEquals(listOf("Año" to "2005"), lib.toCore().extraInfo.map { it.label to it.value })
    }

    @Test
    fun `extra info goes in the description where the app lacks it`() {
        val manga = SManga.create().apply {
            description = "Story."
            extraInfo = listOf(SManga.ExtraInfo("Año", "2005"), SManga.ExtraInfo("Editorial", "Shueisha"))
        }
        assertEquals("Story.\n\n**Año:** 2005 · **Editorial:** Shueisha", manga.fallbackDescription(appShowsExtraInfo = false))
        assertEquals("Story.", manga.fallbackDescription(appShowsExtraInfo = true))
    }

    @Test
    fun `related goes to the app only when the source has it`() = runBlocking {
        val manga = AppManga().apply { title = "m" }
        val plain = libMangaUpdate(manga, emptyList(), related = null)
        assertEquals(null, plain.related)
        assertEquals("m", plain.manga().title)

        val related = AppManga().apply { title = "r" }
        val withRelated = libMangaUpdate(manga, emptyList(), related = { listOf(related) })
        assertEquals(listOf("r"), withRelated.related!!().map { it.title })
    }

    @Test
    fun `manga stats round-trip`() {
        val manga = SManga.create().apply {
            url = "/m"
            title = "x"
            stats = SManga.Stats(views = 3_000_000_000, likes = 12, followers = null)
        }
        val lib = manga.toLib(AppManga())
        assertEquals(LibSManga.Stats(views = 3_000_000_000, likes = 12), lib.stats)
        assertEquals(manga.stats, lib.toCore().stats)
        assertEquals(LibSManga.Stats(), SManga.create().toLib(AppManga()).stats)
    }

    @Test
    fun `chapter stats round-trip`() {
        val chapter = SChapter.create().apply {
            url = "/c"
            name = "x"
            stats = SChapter.Stats(likes = 41_000)
        }
        val lib = chapter.toLib(AppChapter())
        assertEquals(LibSChapter.Stats(likes = 41_000), lib.stats)
        assertEquals(chapter.stats, lib.toCore().stats)
    }

    /** The app's classes, as far as the conversions touch them. */
    @Suppress("PropertyName")
    private class AppManga : LibSManga {
        override var url = ""
        override var title = ""
        override var altTitles = emptyList<String>()
        override var thumbnail_url: String? = null
        override var banner: String? = null
        override var artist: String? = null
        override var author: String? = null
        override var status = 0
        override var language: String? = null
        override var originalLanguage: String? = null
        override var contentRating: LibSManga.ContentRating? = null
        override var rating: LibSManga.Rating? = null
        override var description: String? = null
        override var genre: String? = null
        override var genres = emptyList<String>()
        override var readingMode: LibSManga.ReadingMode? = null
        override var externalLinks = emptyList<LibSManga.ExternalLink>()
        override var extraInfo = emptyList<LibSManga.ExtraInfo>()
        override var trackers = emptyMap<LibSManga.Tracker, String>()
        override var stats = LibSManga.Stats()
        override var update_strategy = UpdateStrategy.ALWAYS_UPDATE
        override var memo = JsonObject(emptyMap())
        override var initialized = false
    }

    @Suppress("PropertyName")
    private class AppChapter : LibSChapter {
        override var url = ""
        override var name = ""
        override var volume: String? = null
        override var chapter_number = -1f
        override var number: String? = null
        override var scanlator: String? = null
        override var scanlators = emptyList<String>()
        override var date_upload = 0L
        override var language: String? = null
        override var contentAccess: LibSChapter.ContentAccess = LibSChapter.ContentAccess.Open
        override var note: String? = null
        override var stats = LibSChapter.Stats()
        override var thumbnail: LibSChapter.Thumbnail? = null
        override var hasMusic = false
        override var memo = JsonObject(emptyMap())
    }

    /** Mihon's chapter and page, as far as the music members go: neither has them. */
    @Suppress("unused")
    private class MihonChapter {
        var name = ""
    }

    @Suppress("unused")
    private class MihonPage(val index: Int, val url: String = "", var imageUrl: String? = null)
}
