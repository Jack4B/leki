package pl.asystent.leki.core

import kotlin.test.Test
import kotlin.test.assertEquals

class AppUpdateTest {
    @Test fun `zainstalowana wersja w zapisie tagu wydania`() {
        assertEquals("v0.28.0-preview-b210", AppUpdate.releaseTag("0.28.0-preview", 2800210))
        assertEquals("v0.28.0-preview-b7", AppUpdate.releaseTag("0.28.0-preview-obok", 2800007), "wersja testowa obok ma ten sam tag")
        assertEquals("v0.28.0-preview", AppUpdate.releaseTag("0.28.0-preview", 2800000), "kompilacja lokalna bez numeru przebiegu")
    }

    @Test fun `adresy prowadza do repozytorium projektu`() {
        assertEquals("https://github.com/Jack4B/leki/releases", AppUpdate.RELEASES_URL)
        assertEquals("obtainium://add/https://github.com/Jack4B/leki", AppUpdate.OBTAINIUM_LINK)
    }
}
