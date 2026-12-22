package io.legado.app.ui.theme

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import io.legado.app.R
import kotlin.math.roundToInt

/**
 * 冷启动欢迎页的统一绘制器：Activity 首个窗口帧（窗口背景 Drawable）与 Compose 启动页
 * 共用同一套坐标、字号和颜色，避免系统纯色启动窗切到 Compose 时出现闪跳。
 */
internal class StartupWelcomeRenderer(
    context: Context,
    primaryColor: Int,
) {
    private val resources = context.resources
    private val density = resources.displayMetrics.density
    private val fontScale = resources.configuration.fontScale

    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
        color = primaryColor
        letterSpacing = 6f / 74f
    }

    private val subtitlePaint = Paint(titlePaint).apply {
        typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
    }

    private val icon = ContextCompat.getDrawable(context, R.drawable.ic_read_book_mark)
        ?.mutate()
        ?.apply { setTint(primaryColor) }

    private fun sp(value: Float) = value * density * fontScale
    private fun dp(value: Float) = value * density

    fun drawForeground(canvas: Canvas, width: Float, height: Float) {
        val titleLine = sp(82f)
        val iconSize = dp(180f)
        val iconGap = dp(22f)
        val subtitleLine = sp(36f)
        val subtitleGap = dp(14f)
        val secondSubtitleLine = sp(30f)
        val fixedHeight = titleLine + iconSize + iconGap + subtitleLine +
                subtitleGap + secondSubtitleLine
        val remaining = (height - fixedHeight).coerceAtLeast(0f)
        val topSpace = remaining * 0.18f / 0.58f
        val betweenTitleAndIcon = remaining * 0.22f / 0.58f

        var y = topSpace
        titlePaint.textSize = sp(74f)
        drawCenteredLine(canvas, "阅己", width, y, titleLine, titlePaint)
        y += titleLine + betweenTitleAndIcon

        icon?.let { drawable ->
            val left = ((width - iconSize) / 2f).roundToInt()
            val top = y.roundToInt()
            drawable.setBounds(left, top, left + iconSize.roundToInt(), top + iconSize.roundToInt())
            drawable.draw(canvas)
        }
        y += iconSize + iconGap

        subtitlePaint.textSize = sp(28f)
        subtitlePaint.letterSpacing = 3f / 28f
        subtitlePaint.color = withAlpha(titlePaint.color, 0.86f)
        drawCenteredLine(canvas, "享受美好时光", width, y, subtitleLine, subtitlePaint)
        y += subtitleLine + subtitleGap

        subtitlePaint.textSize = sp(22f)
        subtitlePaint.letterSpacing = 2f / 22f
        subtitlePaint.color = withAlpha(titlePaint.color, 0.68f)
        drawCenteredLine(canvas, "品读万千故事", width, y, secondSubtitleLine, subtitlePaint)
    }

    private fun drawCenteredLine(
        canvas: Canvas,
        text: String,
        width: Float,
        top: Float,
        lineHeight: Float,
        paint: Paint,
    ) {
        val metrics = paint.fontMetrics
        val textHeight = metrics.descent - metrics.ascent
        val baseline = top + (lineHeight - textHeight) / 2f - metrics.ascent
        canvas.drawText(text, width / 2f, baseline, paint)
    }

    private fun withAlpha(color: Int, alpha: Float): Int {
        val value = (Color.alpha(color) * alpha).roundToInt().coerceIn(0, 255)
        return (color and 0x00FFFFFF) or (value shl 24)
    }
}

internal class StartupWelcomeDrawable(
    context: Context,
    private val backgroundColor: Int,
    primaryColor: Int,
) : Drawable() {
    private val backgroundPaint = Paint().apply { color = backgroundColor }
    private val renderer = StartupWelcomeRenderer(context, primaryColor)

    override fun draw(canvas: Canvas) {
        val bounds = bounds
        if (bounds.isEmpty) return
        canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        canvas.drawRect(0f, 0f, bounds.width().toFloat(), bounds.height().toFloat(), backgroundPaint)
        renderer.drawForeground(canvas, bounds.width().toFloat(), bounds.height().toFloat())
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) {
        backgroundPaint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}
