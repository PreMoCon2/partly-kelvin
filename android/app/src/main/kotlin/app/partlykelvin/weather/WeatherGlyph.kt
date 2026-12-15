package app.partlykelvin.weather

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View

@SuppressLint("ViewConstructor") // Constructed in code with its screen dependencies.
internal class WeatherGlyph(ui: Ui?, private val code: Int, private val daylight: Boolean) :
    View(ui!!.context) {
    private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path: Path = Path()
    private val rainColor: Int

    init {
        rainColor = ui!!.accent
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO)
    }

    protected override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        var scale: Float = minOf(getWidth(), getHeight()) / 96f
        canvas.save()
        canvas.translate((getWidth() - 96 * scale) / 2, (getHeight() - 96 * scale) / 2)
        canvas.scale(scale, scale)
        if (code == 0 || code == 1) {
            sunOrMoon(canvas, 48f, 46f, 20f, code == 0)
        } else if (code == 2) {
            sunOrMoon(canvas, 63f, 32f, 16f, true)
            cloud(canvas, 6f)
        } else if (code == 45 || code == 48) {
            cloud(canvas, -8f)
            stroke(OUTLINE, 4f)
            canvas.drawLine(22f, 65f, 77f, 65f, paint)
            canvas.drawLine(30f, 76f, 68f, 76f, paint)
        } else if (code == 3 || code < 0) {
            cloud(canvas, 0f)
        } else if (code >= 95) {
            cloud(canvas, -10f)
            fill(SUN)
            path.reset()
            path.moveTo(50f, 58f)
            path.lineTo(38f, 76f)
            path.lineTo(48f, 76f)
            path.lineTo(43f, 91f)
            path.lineTo(63f, 68f)
            path.lineTo(52f, 68f)
            path.lineTo(59f, 58f)
            path.close()
            canvas.drawPath(path, paint)
        } else if ((code >= 71 && code <= 77) || (code == 85) || (code == 86)) {
            cloud(canvas, -10f)
            fill(OUTLINE)
            canvas.drawCircle(30f, 71f, 3.5f, paint)
            canvas.drawCircle(49f, 76f, 3.5f, paint)
            canvas.drawCircle(68f, 70f, 3.5f, paint)
        } else {
            cloud(canvas, -10f)
            stroke(rainColor, 4f)
            canvas.drawLine(34f, 67f, 29f, 77f, paint)
            canvas.drawLine(51f, 71f, 46f, 81f, paint)
            canvas.drawLine(68f, 67f, 63f, 77f, paint)
        }
        canvas.restore()
    }

    private fun cloud(canvas: Canvas, offset: Float) {
        path.reset()
        path.moveTo(25f, 66 + offset)
        path.cubicTo(7f, 66 + offset, 7f, 45 + offset, 24f, 43 + offset)
        path.cubicTo(24f, 24 + offset, 55f, 20 + offset, 65f, 39 + offset)
        path.cubicTo(90f, 38 + offset, 94f, 66 + offset, 72f, 66 + offset)
        path.close()
        fill(CLOUD)
        canvas.drawPath(path, paint)
        stroke(OUTLINE, 3.5f)
        canvas.drawPath(path, paint)
    }

    private fun sunOrMoon(canvas: Canvas, x: Float, y: Float, radius: Float, rays: Boolean) {
        if (!daylight) {
            fill(-0x4395)
            path.reset()
            path.moveTo(x + radius * .6f, y - radius)
            path.cubicTo(
                x - radius * 1.55f, y - radius * 1.42f,
                x - radius * 1.46f, y + radius * 1.3f, x + radius * .8f, y + radius * .72f
            )
            path.cubicTo(
                x - radius * .3f, y + radius * .4f,
                x - radius * .48f, y - radius * .62f, x + radius * .6f, y - radius
            )
            path.close()
            canvas.drawPath(path, paint)
            return
        }
        fill(SUN)
        canvas.drawCircle(x, y, radius, paint)
        if (rays) {
            stroke(SUN, 3.6f)
            for (index in 0..7) {
                var angle: Double = Math.PI * index / 4
                var dx: Float = kotlin.math.cos(angle).toFloat()
                var dy: Float = kotlin.math.sin(angle).toFloat()
                canvas.drawLine(
                    x + dx * (radius + 5), y + dy * (radius + 5),
                    x + dx * (radius + 10), y + dy * (radius + 10), paint
                )
            }
        }
    }

    private fun fill(color: Int) {
        paint.setColor(color)
        paint.setStyle(Paint.Style.FILL)
    }

    private fun stroke(color: Int, width: Float) {
        paint.setColor(color)
        paint.setStyle(Paint.Style.STROKE)
        paint.setStrokeWidth(width)
        paint.setStrokeCap(Paint.Cap.ROUND)
        paint.setStrokeJoin(Paint.Join.ROUND)
    }

    companion object {
        private val SUN: Int = -0x5cb8
        private val CLOUD: Int = -0x261901
        private val OUTLINE: Int = -0xaf9144
    }
}
