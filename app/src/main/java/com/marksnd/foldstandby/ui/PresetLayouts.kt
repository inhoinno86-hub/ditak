package com.marksnd.foldstandby.ui

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import com.marksnd.foldstandby.data.DesignDisplay
import com.marksnd.foldstandby.data.HangulFace
import com.marksnd.foldstandby.data.PresetDesign

internal data class DesignBox(val x: Float, val y: Float, val width: Float, val height: Float)

/** Logical coordinates match the approved Fold7 SVG proposals. Every element scales together. */
internal enum class PresetViewport(val display: DesignDisplay, val width: Float, val height: Float) {
    CoverLandscape(DesignDisplay.Cover, 1260f, 540f),
    CoverPortrait(DesignDisplay.Cover, 540f, 1260f),
    InnerLandscape(DesignDisplay.Inner, 1092f, 984f),
    InnerPortrait(DesignDisplay.Inner, 984f, 1092f);

    companion object {
        fun forScreen(display: DesignDisplay, landscape: Boolean) = when (display) {
            DesignDisplay.Cover -> if (landscape) CoverLandscape else CoverPortrait
            DesignDisplay.Inner -> if (landscape) InnerLandscape else InnerPortrait
        }
    }
}

internal data class PresetLayout(val viewport: PresetViewport, val music: DesignBox)

internal fun presetLayout(viewport: PresetViewport): PresetLayout = PresetLayout(viewport, when (viewport) {
    PresetViewport.CoverLandscape -> DesignBox(995f, 262f, 225f, 246f)
    PresetViewport.CoverPortrait -> DesignBox(36f, 1070f, 468f, 146f)
    PresetViewport.InnerLandscape -> DesignBox(56f, 782f, 980f, 146f)
    PresetViewport.InnerPortrait -> DesignBox(54f, 884f, 876f, 150f)
})

/** Logical button centers are shared by the drawing and actual accessible playback controls. */
internal fun musicControlCenters(box: DesignBox): List<Pair<Float, Float>> {
    val (start, y, gap) = when {
        box.height > 240f -> Triple(box.x + box.width - 150f, box.y + box.height - 43f, 50f)
        box.width < 600f -> Triple(box.x + box.width - 150f, box.y + box.height - 36f, 50f)
        else -> Triple(box.x + box.width - 165f, box.y + box.height / 2f, 60f)
    }
    return (0..2).map { start + it * gap to y }
}

internal fun PresetDesign.dayPalette() = when (this) {
    PresetDesign.PlayDotMono, PresetDesign.PlayDotMonoWeather -> Palette(Color(0xFFFA70BD), Color(0xFFF8F6FB), Color(0xFFBBB4C5),
        Color(0xFF716B79), Color(0xFF3B3449), Color(0xFF262130), Color(0xFF121016), false)
    // K의 날짜·날씨·배터리·음악은 I·J와 같은 색. 색 있는 바탕에서도 보이게 구분선(tick)과 흐린 글자(dim)만 밝다.
    PresetDesign.HangulWordClock -> Palette(Color(0xFFFA70BD), Color(0xFFF8F6FB), Color(0xFFBBB4C5),
        Color(0xFF8B8794), Color(0xFF55566A), Color(0xFF262130), Color(0xFF121016), false)
}

private val PresetNight = Palette(
    accent = Color(0xFFDE8074), primary = Color(0xFFE9A096), secondary = Color(0xFFC88880),
    dim = Color(0xFFBB7972), tick = Color(0xFF56302F), card = Color(0xFF201014),
    onAccent = Color(0xFF070303), night = true,
)

private val PresetNightBackground = Brush.verticalGradient(
    0f to Color(0xFF29181D), 0.55f to Color(0xFF180C11), 1f to PresetNight.onAccent,
)

/** K의 주간 바탕: 고른 시계판의 색이 가운데에 오는 그라데이션. 위는 조금 밝고 아래는 어둡다. */
internal fun hangulDayBackground(face: HangulFace): Brush {
    val base = face.dialColor
    return Brush.verticalGradient(0f to lerp(base, Color.White, 0.09f), 0.5f to base, 1f to lerp(base, Color.Black, 0.4f))
}

internal fun PresetDesign.background(night: Boolean, rested: Boolean = false, face: HangulFace = HangulFace.Sansu): Brush = when {
    night -> PresetNightBackground
    // K의 쉬는 화면은 순검정(OLED 픽셀이 꺼진다).
    rested && this == PresetDesign.HangulWordClock -> SolidColor(Color.Black)
    rested -> SolidColor(Color(0xFF0B0A11))
    this == PresetDesign.HangulWordClock -> hangulDayBackground(face)
    else -> SolidColor(dayPalette().onAccent)
}

internal fun PresetDesign.palette(night: Boolean, rested: Boolean = false): Palette {
    val palette = if (night) PresetNight else dayPalette()
    return if (rested) palette.rested() else palette
}
