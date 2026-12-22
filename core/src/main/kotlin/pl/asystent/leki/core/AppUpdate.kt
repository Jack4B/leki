package pl.asystent.leki.core

/**
 * Aktualizacja z poziomu aplikacji bez uprawnienia INTERNET: aplikacja sama niczego nie sprawdza ani nie pobiera, tylko otwiera Obtainium
 * albo stronę wydań w przeglądarce i pokazuje zainstalowaną wersję w tym samym zapisie co lista wydań, żeby dało się je porównać.
 */
object AppUpdate {
    const val REPO_URL = "https://github.com/Jack4B/leki"
    const val RELEASES_URL = "$REPO_URL/releases"

    /** Obtainium: karta aplikacji, gdy jest już dodana, a w przeciwnym razie okno dodawania z gotowym adresem. */
    const val OBTAINIUM_LINK = "obtainium://add/$REPO_URL"

    /**
     * Zainstalowana wersja w zapisie tagu wydania (`v<wersja>-b<przebieg>`). Numer przebiegu CI to trzy ostatnie cyfry [versionCode];
     * kompilacja lokalna ma przebieg 0, więc pokazujemy samą wersję. Dopisek wersji testowej „-obok” nie jest częścią tagu.
     */
    fun releaseTag(versionName: String, versionCode: Int): String {
        val run = versionCode % 1000
        return "v" + versionName.removeSuffix("-obok") + if (run > 0) "-b$run" else ""
    }
}
