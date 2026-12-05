package keiyoushi.source.model

import eu.kanade.tachiyomi.source.model.UpdateStrategy
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import eu.kanade.tachiyomi.source.model.SChapter as LibSChapter
import eu.kanade.tachiyomi.source.model.SManga as LibSManga

class LibConversionsTest {
    @Test
    fun `the stub's stats members are detected`() {
        assertTrue(AppSupport.mangaStats)
        assertTrue(AppSupport.chapterStats)
        assertTrue(AppSupport.backgroundMusic)
    }

    @Test
    fun `background music is a flag where the app has one`() {
        val chapter = SChapter.create().apply {
            url = "/c"
            name = "Ep. 3"
            backgroundMusic = true
        }
        val lib = chapter.toLib(AppChapter())
        assertEquals("Ep. 3", lib.name)
        assertTrue(lib.backgroundMusic)
        assertTrue(lib.toCore().backgroundMusic)
        assertFalse(SChapter.create().apply { name = "x" }.toLib(AppChapter()).backgroundMusic)
    }

    @Test
    fun `background music marks the name where the app has no flag`() {
        val chapter = SChapter.create().apply {
            name = "Ep. 3"
            backgroundMusic = true
        }
        assertEquals("Ep. 3 ♫", chapter.fallbackName(appShowsAccess = true, appShowsMusic = false))
        assertEquals("Ep. 3", chapter.fallbackName(appShowsAccess = true, appShowsMusic = true))
        chapter.contentAccess = SChapter.ContentAccess.Locked
        assertEquals("🔒 Ep. 3 ♫", chapter.fallbackName(appShowsAccess = false, appShowsMusic = false))
        chapter.backgroundMusic = false
        assertEquals("Ep. 3", chapter.fallbackName(appShowsAccess = true, appShowsMusic = false))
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
        override var backgroundMusic = false
        override var memo = JsonObject(emptyMap())
    }
}
