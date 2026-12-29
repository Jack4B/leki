package pl.asystent.leki

/** Telefon 360 dp ze zwykłą czcionką: najczęstsza szerokość, węższa niż na zrzutach (np. Realme GT 7T). */
class LayoutCommonTest : ScreenCases(AuditDevice(360, 1f))

/** 360 dp i czcionka 115%, czyli układ tuż powyżej progu [pl.asystent.leki.ui.tightWidth]. */
class LayoutLargerFontTest : ScreenCases(AuditDevice(360, 1.15f))

/** 360 dp i największa zwykła czcionka (130%): układy jednokolumnowe. */
class LayoutBigFontTest : ScreenCases(AuditDevice(360, 1.3f))

/** Najwęższy telefon (320 dp) ze zwykłą czcionką. */
class LayoutNarrowTest : ScreenCases(AuditDevice(320, 1f))

/** Najtrudniejszy przypadek: 320 dp i czcionka 130%. */
class LayoutNarrowBigFontTest : ScreenCases(AuditDevice(320, 1.3f))
