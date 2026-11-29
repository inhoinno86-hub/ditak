package com.marksnd.foldstandby.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.marksnd.foldstandby.R
import com.marksnd.foldstandby.data.HangulFace
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * 디자인 K 가로 화면의 아날로그 시계. 테두리·눈금·숫자·바늘은 코드로 그리고,
 * 그림(산수·매화·학·연꽃)만 res/drawable-nodpi/face_*.webp 를 얹는다.
 * 장식 그림은 테두리 원에 맞춘 정사각형이다(tools/make-analog-face-layers.py).
 */

internal data class AnalogDial(val cx: Float, val cy: Float, val radius: Float)

/** [dialColor] 시계판 바탕, [ink] 숫자, [gold] 테두리·눈금·바늘. */
private data class FaceStyle(val dialColor: Color, val ink: Color, val gold: Color, val ticks: Boolean, val art: Int)

private val HangulFace.style
    get() = when (this) {
        HangulFace.Sansu -> FaceStyle(Color(0xFF131A23), Color(0xFFEBDCCB), Color(0xFFE0C4AC), false, R.drawable.face_sansu)
        HangulFace.Maehwa -> FaceStyle(Color(0xFF2D241E), Color(0xFFE8D3BC), Color(0xFFD9AE86), true, R.drawable.face_maehwa)
        HangulFace.Hak -> FaceStyle(Color(0xFF012C2C), Color(0xFFF1DDB6), Color(0xFFE5BE7E), true, R.drawable.face_hak)
        HangulFace.Yeonkkot -> FaceStyle(Color(0xFF141E2E), Color(0xFFEAD7C0), Color(0xFFDDBFA0), false, R.drawable.face_yeonkkot)
    }

internal val HangulFace.dialColor: Color get() = style.dialColor

/** 바늘은 테두리보다 밝은 금크림색. */
internal val HangulFace.needleColor: Color get() = lerp(style.gold, style.ink, 0.6f)

/** 장식 그림은 크기가 커서 한 번 읽어 둔다. */
private object FaceArt {
    private val cache = HashMap<Int, Bitmap>()

    @Synchronized
    fun load(context: Context, id: Int): Bitmap = cache.getOrPut(id) {
        BitmapFactory.decodeResource(context.resources, id, BitmapFactory.Options().apply { inScaled = false })
    }
}

internal class HangulDialPainter(context: Context, face: HangulFace, private val palette: Palette) {
    private val style = face.style
    private val art = FaceArt.load(context, style.art)
    private val digits: Typeface = context.resources.getFont(R.font.clock_digits)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    /** 시계판 색·입체감은 주간 화면에만 쓴다. 쉬는 화면은 [HangulRestPainter]가 따로 그린다. */
    private val lively = !palette.night

    /** 야간은 빨강 팔레트. */
    private fun tone(color: Color, night: Color): Color = if (palette.night) night else color

    private val ink = tone(style.ink, palette.primary)
    private val gold = tone(style.gold, palette.accent)

    private val needle = tone(face.needleColor, palette.primary)

    private fun reset(color: Color, stroke: Float = 0f) {
        paint.reset()
        paint.isAntiAlias = true
        paint.color = color.toArgb()
        paint.style = if (stroke > 0) Paint.Style.STROKE else Paint.Style.FILL
        paint.strokeWidth = stroke
        paint.strokeCap = Paint.Cap.ROUND
    }

    /** 야간의 장식은 흑백으로 바꾼 뒤 붉게(번인·밝기). */
    private fun artFilter(): Pair<ColorMatrixColorFilter?, Int> {
        if (lively) return null to 255
        val matrix = ColorMatrix().apply { setSaturation(0f) }
        matrix.postConcat(ColorMatrix().apply { setScale(1.1f, 0.55f, 0.5f, 1f) })
        return ColorMatrixColorFilter(matrix) to 210
    }

    fun draw(canvas: Canvas, dial: AnalogDial, hour: Int, minute: Int) {
        val r = dial.radius
        if (lively) {
            reset(style.dialColor)
            canvas.drawCircle(dial.cx, dial.cy, r, paint)
        }
        val (filter, alpha) = artFilter()
        reset(Color.White)
        paint.isFilterBitmap = true
        paint.colorFilter = filter
        paint.alpha = alpha
        canvas.drawBitmap(art, null, RectF(dial.cx - r, dial.cy - r, dial.cx + r, dial.cy + r), paint)

        reset(gold, r * 0.009f)
        canvas.drawCircle(dial.cx, dial.cy, r, paint)
        fun x(turn: Float, length: Float) = dial.cx + (sin(turn * 2 * PI) * length).toFloat()
        fun y(turn: Float, length: Float) = dial.cy - (cos(turn * 2 * PI) * length).toFloat()
        if (style.ticks) {
            reset(gold, r * 0.008f)
            for (i in 0 until 12) {
                val t = i / 12f
                canvas.drawLine(x(t, r * 0.908f), y(t, r * 0.908f), x(t, r * 0.952f), y(t, r * 0.952f), paint)
            }
        }
        reset(ink)
        paint.typeface = digits
        paint.textSize = r * 0.168f
        paint.textAlign = Paint.Align.CENTER
        paint.fontFeatureSettings = "lnum"
        // 숫자 높이(글자 크기의 약 0.65)의 절반만큼 내려 눈에 보이는 가운데를 자리에 맞춘다.
        val baseline = paint.textSize * 0.325f
        for (n in 1..12) {
            canvas.drawText(n.toString(), x(n / 12f, r * 0.81f), y(n / 12f, r * 0.81f) + baseline, paint)
        }
        hand(canvas, dial, (hour % 12 + minute / 60f) / 12f, r * 0.55f, r * 0.029f)
        hand(canvas, dial, minute / 60f, r * 0.725f, r * 0.025f)
        cap(canvas, dial)
    }

    /** 가운데에서 끝으로 뾰족해지는 바늘. 두 면의 밝기를 달리해 금속처럼 보인다. */
    private fun hand(canvas: Canvas, dial: AnalogDial, turn: Float, length: Float, halfWidth: Float) {
        val dx = sin(turn * 2 * PI).toFloat()
        val dy = -cos(turn * 2 * PI).toFloat()
        val tip = dial.cx + dx * length to dial.cy + dy * length
        for (side in intArrayOf(-1, 1)) {
            val path = Path().apply {
                moveTo(dial.cx, dial.cy)
                lineTo(dial.cx - dy * halfWidth * side, dial.cy + dx * halfWidth * side)
                lineTo(tip.first, tip.second)
                close()
            }
            reset(if (side < 0) needle else lerp(needle, Color.Black, 0.1f))
            if (lively && side > 0) paint.setShadowLayer(dial.radius * 0.02f, 0f, dial.radius * 0.012f, 0x59000000)
            canvas.drawPath(path, paint)
        }
    }

    private fun cap(canvas: Canvas, dial: AnalogDial) {
        val r = dial.radius * 0.052f
        reset(gold)
        if (lively) {
            paint.shader = RadialGradient(dial.cx - r * 0.35f, dial.cy - r * 0.4f, r * 1.6f,
                lerp(gold, Color.White, 0.35f).toArgb(), lerp(gold, Color.Black, 0.3f).toArgb(), Shader.TileMode.CLAMP)
            paint.setShadowLayer(r * 0.5f, 0f, r * 0.3f, 0x73000000)
        }
        canvas.drawCircle(dial.cx, dial.cy, r, paint)
    }
}
