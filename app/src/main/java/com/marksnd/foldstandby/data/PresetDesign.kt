package com.marksnd.foldstandby.data

/** Stable IDs are independent of display names and enum order. */
enum class PresetDesign(val id: String, val ko: String, val en: String) {
    PlayDotMono("play-dot-mono", "I · 플레이 닷 모노", "I · Play Dot Mono"),
    PlayDotMonoWeather("play-dot-mono-weather", "J · 플레이 닷 모노 · 날씨 애니메이션", "J · Play Dot Mono · Animated Weather"),
    HangulWordClock("hangul-word-clock", "K · 한글 글자 시계", "K · Hangul Word Clock");

    fun label(korean: Boolean) = if (korean) ko else en
    companion object {
        /** Used for new installs and for saved IDs that no longer exist (retired A/B/C designs included). */
        val Default = PlayDotMonoWeather
        fun find(id: String?) = entries.firstOrNull { it.id == id }
    }
}

/** 디자인 K의 글자 빛 색: 전구색(호박빛), 주광색(차가운 흰빛). 저장은 [id]. */
enum class HangulLight(val id: String, val ko: String, val en: String) {
    Bulb("bulb", "전구색", "Warm"),
    Daylight("daylight", "주광색", "Daylight");

    companion object { fun find(id: String?) = entries.firstOrNull { it.id == id } ?: Bulb }
}

/** 디자인 K 가로 화면의 아날로그 시계판. 저장은 [id]. */
enum class HangulFace(val id: String, val ko: String, val en: String) {
    Sansu("sansu", "산수", "Mountains"),
    Maehwa("maehwa", "매화", "Plum blossom"),
    Hak("hak", "학", "Crane"),
    Yeonkkot("yeonkkot", "연꽃", "Lotus");

    companion object { fun find(id: String?) = entries.firstOrNull { it.id == id } ?: Sansu }
}

/** 디자인 K에만 쓰는 설정. */
data class HangulOptions(
    val light: HangulLight = HangulLight.Bulb,
    val sentence: Boolean = true,
    /** true면 아침·낮·저녁·밤 경계를 그날의 일출·일몰로 정한다. 기본은 고정 시각. */
    val sunPeriods: Boolean = false,
    /** 가로 화면 시계판. 주간 바탕색도 이 시계판을 따른다. */
    val face: HangulFace = HangulFace.Sansu,
)

enum class DesignDisplay { Cover, Inner }

fun Settings.designFor(display: DesignDisplay) =
    if (display == DesignDisplay.Inner) innerDesign ?: coverDesign else coverDesign
