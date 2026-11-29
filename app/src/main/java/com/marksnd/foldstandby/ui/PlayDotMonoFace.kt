package com.marksnd.foldstandby.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color as NativeColor
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.LinearGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.text.LineBreaker
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.PathParser
import androidx.compose.ui.graphics.toArgb
import com.marksnd.foldstandby.data.MediaState
import com.marksnd.foldstandby.data.Sky
import com.marksnd.foldstandby.data.WeatherState
import com.marksnd.foldstandby.data.skyOf
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

internal data class DotGlyph(val path: Path, val stroke: Float, val tx: Float, val ty: Float, val width: Float, val top: Float, val height: Float)
internal data class DotPlacement(val digit: Char, val slot: Int, val x: Float, val y: Float, val scale: Float)
internal data class DotCircle(val x: Float, val y: Float, val radius: Float)
internal data class DotFrame(val glyphs: List<DotPlacement>, val circles: List<DotCircle>, val scale: Float)

/** Exact approved paths and precomputed contour/paint-area optical advances; no numeral font. */
internal class PlayDotAssets private constructor(val json: JSONObject) {
    val glyphs = ('0'..'9').associateWith { digit ->
        val g = json.getJSONObject("glyphs").getJSONObject(digit.toString())
        val b = g.getJSONObject("bounds"); val t = g.getJSONArray("translate")
        DotGlyph(requireNotNull(PathParser.createPathFromPathData(g.getString("d"))), g.float("strokeWidth"),
            t.float(0), t.float(1), b.float("width"), b.float("y"), b.float("height"))
    }
    private val pairs = json.getJSONObject("pairs")
    private val slots = json.getJSONObject("appearance").getJSONArray("slots")
    val colors = IntArray(4) { NativeColor.parseColor(slots.getJSONObject(it).getJSONArray("stops").getJSONObject(0).getString("color")) }
    fun shader(slot: Int, g: DotGlyph, hues: IntArray? = null): Shader {
        val stops = slots.getJSONObject(slot).getJSONArray("stops")
        val vector = slots.getJSONObject(slot).getJSONArray("vector")
        // SVG objectBoundingBox is a nonuniform coordinate transform, not simply two world endpoints.
        val matrix = Matrix().apply {
            setScale(g.width - g.stroke, g.height - g.stroke)
            postTranslate(g.stroke / 2 - g.tx, g.top + g.stroke / 2 - g.ty)
        }
        return LinearGradient(vector.float(0), vector.float(1), vector.float(2), vector.float(3),
            IntArray(stops.length()) { val color = NativeColor.parseColor(stops.getJSONObject(it).getString("color")); val index = colors.indexOf(color); if (hues != null && index >= 0) hues[index] else color },
            FloatArray(stops.length()) { stops.getJSONObject(it).float("offset") }, Shader.TileMode.CLAMP).apply { setLocalMatrix(matrix) }
    }
    val alpha = IntArray(4) { (slots.getJSONObject(it).float("opacity") * 255).roundToInt() }
    fun preset(view: PresetViewport): JSONObject = json.getJSONObject("layouts").getJSONObject(view.name.replaceFirstChar { it.lowercaseChar() })
    fun pair(a: Char, b: Char): Float = pairs.float("$a$b")
    fun frame(view: PresetViewport, hour: Int, minute: Int): DotFrame {
        require(hour in 0..23 && minute in 0..59)
        val chars = String.format(Locale.ROOT, "%02d%02d", hour, minute)
        val p = preset(view); val c = p.getJSONObject("compiled")
        val offsets = json.getJSONObject("spacing").getJSONObject("verticalOffsets")
        val planeTop = c.float("planeTop"); val planeBottom = c.float("planeBottom")
        val planeHeight = planeBottom - planeTop
        val placements = mutableListOf<DotPlacement>()
        val circles: List<DotCircle>
        val scale: Float
        if (view == PresetViewport.CoverPortrait) {
            scale = c.float("scale")
            for ((start, bottom) in listOf(0 to p.float("hourBottom"), 2 to p.float("minuteBottom"))) {
                val advance = pair(chars[start], chars[start + 1])
                val width = advance + glyphs.getValue(chars[start + 1]).width
                val x = view.width / 2 - width * scale / 2; val y = bottom - planeBottom * scale
                for (i in 0..1) {
                    val slot = start + i; val digit = chars[slot]
                    placements += DotPlacement(digit, slot, x + (if (i == 1) advance else 0f) * scale, y + offsets.float(digit.toString()) * scale, scale)
                }
            }
            val top = p.float("hourBottom"); val bottom = p.float("minuteBottom") - planeHeight * scale
            val first = top + (bottom - top - 204 * scale) / 2 + 37 * scale
            circles = if (p.optString("colonOrientation") == "horizontal") {
                listOf(-65f, 65f).map { DotCircle(view.width / 2 + it * scale, first + 65 * scale, 37 * scale) }
            } else listOf(first, first + 130 * scale).map { DotCircle(view.width / 2, it, 37 * scale) }
        } else {
            val second = pair(chars[0], chars[1]); val colon = second + pair(chars[1], ':')
            val firstMinute = colon + pair(':', chars[2]); val secondMinute = firstMinute + pair(chars[2], chars[3])
            val positions = floatArrayOf(0f, second, firstMinute, secondMinute)
            val width = secondMinute + glyphs.getValue(chars[3]).width
            val box = p.box("timeBox")
            val available = 2 * min(p.float("centerX") - box.x, box.x + box.width - p.float("centerX"))
            scale = if (p.optBoolean("constantScale")) c.float("scale") else min(p.float("maxScale"), min(available / width, box.height / planeHeight))
            val sourcePlane = json.getJSONObject("spacing").getJSONObject("sourcePlane")
            val x = p.float("centerX") - width * scale / 2
            val y = p.float("centerY") - (sourcePlane.float("top") + sourcePlane.float("bottom")) / 2 * scale
            chars.forEachIndexed { slot, digit -> placements += DotPlacement(digit, slot, x + positions[slot] * scale, y + offsets.float(digit.toString()) * scale, scale) }
            circles = listOf(108f, 238f).map { DotCircle(x + (colon + 37) * scale, y + it * scale, 37 * scale) }
        }
        return DotFrame(placements, circles, scale)
    }
    companion object {
        @Volatile private var cached: PlayDotAssets? = null
        fun load(context: Context): PlayDotAssets = cached ?: synchronized(this) {
            cached ?: PlayDotAssets(JSONObject(context.assets.open("play_dot_mono.json").bufferedReader().use { it.readText() })).also { cached = it }
        }
    }
}
private fun JSONObject.float(key: String) = getDouble(key).toFloat()
private fun JSONArray.float(index: Int) = getDouble(index).toFloat()
private fun JSONObject.box(key: String): DesignBox {
    val b = getJSONObject(key)
    return DesignBox(b.float("x"), b.float("y"), b.float("width"), b.float("height"))
}

/** Shared by the live Compose face and settings preview; all values come from app sources. */
internal class PlayDotPainter(
    context: Context, private val view: PresetViewport, private val d: PresetContent, private val palette: Palette,
    private val weatherTint: Boolean = false,
    /** 있으면 숫자 대신 이것으로 시계 영역을 그린다(디자인 K). 날짜·날씨·배터리·음악은 그대로 여기서 그린다. */
    private val clockOverride: ((Canvas, Long) -> Unit)? = null,
) {
    private val assets = PlayDotAssets.load(context)
    private val preset = assets.preset(view)
    private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val regular = Typeface.create("sans-serif", Typeface.NORMAL)
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private lateinit var canvas: Canvas
    private val ink get() = if (palette.night || palette.quiet) palette.primary.toArgb() else 0xFFF8F6FB.toInt()
    private val muted get() = if (palette.night || palette.quiet) palette.secondary.toArgb() else 0xFFBBB4C5.toInt()
    private val orange get() = if (palette.night || palette.quiet) palette.accent.toArgb() else 0xFFFFCF55.toInt()
    private fun word(ko: String, en: String) = if (d.korean) ko else en
    /** Recorded during real native rendering, used by the layout-fit tests. */
    internal val textRegions = mutableListOf<RectF>()
    internal var truncatedText = false
        private set
    private fun setup(color: Int, stroke: Float = 0f, alpha: Int = 255) {
        paint.reset(); paint.isAntiAlias = true; paint.color = color; paint.alpha = (NativeColor.alpha(color) * alpha / 255f).roundToInt()
        paint.style = if (stroke > 0) Paint.Style.STROKE else Paint.Style.FILL
        paint.strokeWidth = stroke; paint.strokeCap = Paint.Cap.ROUND; paint.strokeJoin = Paint.Join.ROUND
    }
    private fun rectangle(x: Float, y: Float, width: Float, height: Float, color: Int, radius: Float = 0f, stroke: Float = 0f) {
        setup(color, stroke); canvas.drawRoundRect(x, y, x + width, y + height, radius, radius, paint)
    }
    private fun circle(x: Float, y: Float, r: Float, color: Int, stroke: Float = 0f) {
        setup(color, stroke); canvas.drawCircle(x, y, r, paint)
    }
    private fun line(x: Float, y: Float, xx: Float, yy: Float) {
        setup(if (palette.night || palette.quiet) palette.tick.toArgb() else 0x1CFFFFFF, 1f); canvas.drawLine(x, y, xx, yy, paint)
    }
    private fun layout(value: String, width: Float, size: Float, bold: Boolean = false, color: Int = ink,
                       align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL, maxHeight: Float = Float.MAX_VALUE): StaticLayout {
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; textSize = size; typeface = if (bold) medium else regular }
        val safe = value.replace('\r', ' ')
        val builder = StaticLayout.Builder.obtain(safe, 0, safe.length, tp, width.toInt().coerceAtLeast(1))
            .setIncludePad(false).setAlignment(align).setLineSpacing(size * .10f, 1f)
            .setBreakStrategy(LineBreaker.BREAK_STRATEGY_HIGH_QUALITY).setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
        if (maxHeight.isFinite() && maxHeight < Float.MAX_VALUE) {
            val lines = (maxHeight / (size * 1.3f)).toInt().coerceAtLeast(1)
            builder.setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END)
        }
        return builder.build()
    }
    private fun put(block: StaticLayout, x: Float, y: Float) {
        canvas.save(); canvas.translate(x, y); block.draw(canvas); canvas.restore()
        textRegions += RectF(x, y, x + block.width, y + block.height)
        if ((0 until block.lineCount).any { block.getEllipsisCount(it) > 0 }) truncatedText = true
    }
    private fun text(value: String, x: Float, y: Float, width: Float, size: Float, bold: Boolean = false, color: Int = ink,
                     align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL): Float {
        val block = layout(value, width, size, bold, color, align); put(block, x, y); return block.height.toFloat()
    }
    private val date get() = d.today.format(DateTimeFormatter.ofPattern(if (d.korean) "M월 d일" else "MMM d", if (d.korean) Locale.KOREAN else Locale.ENGLISH))
    private val weekday get() = d.today.format(DateTimeFormatter.ofPattern("EEEE", if (d.korean) Locale.KOREAN else Locale.ENGLISH))
    private val weather get() = when (val state = d.weather) {
        is WeatherState.Ready -> {
            val temp = if (d.fahrenheit) (state.weather.temp * 9 / 5.0 + 32).roundToInt() else state.weather.temp
            "${state.weather.place} · $temp°"
        }
        WeatherState.Loading -> word("날씨 불러오는 중", "Loading weather")
        WeatherState.Failed -> word("날씨 정보 없음", "Weather unavailable")
    }
    private fun weatherIcon(x: Float, y: Float) {
        val sky = (d.weather as? WeatherState.Ready)?.let { skyOf(it.weather.code) }
        when (sky) {
            Sky.Clear -> circle(x + 15, y + 13, 9f, orange)
            Sky.PartlyCloudy, Sky.Cloudy, Sky.Fog, Sky.Rain, Sky.Snow, Sky.Storm -> {
                if (sky == Sky.PartlyCloudy) circle(x + 12, y + 9, 7f, orange)
                canvas.save(); canvas.translate(x, y)
                setup(ink); canvas.drawPath(cloud, paint); canvas.restore()
                if (sky == Sky.Rain || sky == Sky.Storm) { setup(orange, 2f); canvas.drawLine(x + 10, y + 23, x + 8, y + 27, paint); canvas.drawLine(x + 22, y + 23, x + 20, y + 27, paint) }
                if (sky == Sky.Snow) circle(x + 15, y + 25, 2f, ink)
            }
            null -> { circle(x + 15, y + 13, 9f, muted, 1.7f); text("?", x + 10, y + 3, 12f, 15f, color = muted) }
        }
    }
    private fun battery(x: Float, y: Float) {
        rectangle(x, y, 38f, 18f, ink, 4f, 2f)
        rectangle(x + 3, y + 3, 32f * d.battery.percent.coerceIn(0, 100) / 100, 12f, ink, 2f)
        rectangle(x + 39, y + 5, 3f, 8f, ink, 1f)
    }
    private data class Music(val label: String, val title: String, val artist: String)
    private fun musicData(): Music {
        val now = (d.media as? MediaState.Playing)?.now
        return when {
            now != null -> Music(if (now.playing) word("♪ 재생 중", "♪ Playing") else word("♪ 일시 정지", "♪ Paused"), now.title, now.artist.ifBlank { now.appLabel })
            d.media == MediaState.NoAccess -> Music(word("음악", "Music"), word("음악 정보 접근 필요", "Allow notification access"), word("설정에서 알림 접근을 허용하세요", "Enable notification access in settings"))
            else -> Music(word("음악", "Music"), word("재생 중인 음악 없음", "Nothing playing"), word("음악 앱에서 재생해 주세요", "Start music in your player"))
        }
    }
    private fun clock(timestamp: Long) {
        val time = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalTime()
        val frame = assets.frame(view, time.hour, time.minute)
        for (placement in frame.glyphs) {
            if (placement.slot == 2) frame.circles.forEach { circle(it.x, it.y, it.radius, orange, if (palette.quiet) 2f else 0f) }
            val g = assets.glyphs.getValue(placement.digit)
            canvas.save(); canvas.translate(placement.x, placement.y); canvas.scale(placement.scale, placement.scale); canvas.translate(g.tx, g.ty)
            val color = if (palette.night) palette.primary.toArgb() else if (palette.quiet) palette.accent.toArgb() else assets.colors[placement.slot]
            setup(color, g.stroke, assets.alpha[placement.slot])
            if (palette.quiet) {
                val outline = Path(); paint.getFillPath(g.path, outline); setup(color, 1.8f, 180); canvas.drawPath(outline, paint)
            } else {
                val hues = if (weatherTint) playDotWeatherHues(d.weather, palette.night) else null
                if (!palette.night || hues != null) paint.shader = assets.shader(placement.slot, g, hues)
                canvas.drawPath(g.path, paint)
            }
            canvas.restore()
        }
    }
    private fun coverInformation() {
        val b = preset.box("info")
        val heading = d.today.format(DateTimeFormatter.ofPattern(if (d.korean) "M월 d일 EEE" else "EEE, MMM d", if (d.korean) Locale.KOREAN else Locale.ENGLISH))
        text(heading, b.x, 88f, b.width, 26f, true)
        weatherIcon(b.x, 137f); text(weather, b.x + 44, 143f, b.width - 44, 18f)
        if (d.showBattery) { battery(b.x, 190f); text("${d.battery.percent.coerceIn(0,100)}%", b.x + 55, 188f, b.width - 55, 18f) }
        bottomMusic()
    }
    private fun header() {
        val b = preset.box("header"); val portrait = view == PresetViewport.CoverPortrait
        if (portrait) {
            val heading = d.today.format(DateTimeFormatter.ofPattern(if (d.korean) "M월 d일 EEE" else "EEE, MMM d", if (d.korean) Locale.KOREAN else Locale.ENGLISH))
            text(heading, b.x, b.y + 4, b.width, 25f, true, align = Layout.Alignment.ALIGN_CENTER)
        } else {
            text(date, b.x, b.y + 2, b.width * .48f, 28f, true)
            text(weekday, b.x, b.y + 40, b.width * .48f, 20f, color = muted)
        }
        val x = b.x + if (portrait) b.width / 2 - 140 else b.width - 360
        val baseline = b.y + if (portrait) b.height - 10 else 27f
        weatherIcon(x, baseline - 23)
        text(weather, x + 44, baseline - (if (portrait) 17 else 20), if (portrait) 140f else 191f, if (portrait) 18f else 21f)
        if (d.showBattery) {
            val bx = b.x + if (portrait) b.width / 2 + 65 else b.width - 102
            battery(bx, baseline - 18)
            text("${d.battery.percent.coerceIn(0,100)}%", bx + 55, baseline - 20, b.x + b.width - bx - 55, 18f)
        }
    }
    private fun bottomMusic() {
        // Drawing and the clickable playback controls share the same geometry.
        MusicPanelPainter(palette, presetLayout(view), d).drawMusic(canvas)
    }
    fun draw(canvas: Canvas, timestamp: Long) {
        this.canvas = canvas; textRegions.clear(); truncatedText = false
        if (clockOverride != null) clockOverride.invoke(canvas, timestamp) else clock(timestamp)
        if (view == PresetViewport.CoverLandscape) coverInformation() else { header(); bottomMusic() }
    }
    companion object {
        private val cloud = requireNotNull(PathParser.createPathFromPathData("M8 22 C0 22 0 12 7 12 C9 4 22 5 23 13 C31 13 31 22 23 22 Z"))
    }
}
