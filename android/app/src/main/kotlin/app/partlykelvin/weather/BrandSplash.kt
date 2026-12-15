package app.partlykelvin.weather

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView

@SuppressLint("ViewConstructor") // Constructed in code with its screen dependencies.
internal class BrandSplash(context: Context, ui: Ui) : FrameLayout(context) {
    init {
        setBackgroundColor(Ui.ICE)
        addView(Bands(context), LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        val brand = ui.column()
        brand.gravity = Gravity.CENTER_HORIZONTAL
        val mark = ImageView(context)
        mark.setImageResource(R.drawable.kelvin_mark)
        mark.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        brand.addView(mark, ui.fixed(132, 132))

        val name = ImageView(context)
        name.setImageResource(R.drawable.kelvin_wordmark)
        name.contentDescription = context.getString(R.string.app_name)
        name.scaleType = ImageView.ScaleType.FIT_CENTER
        val nameParams = ui.fixed(218, 43)
        nameParams.topMargin = ui.dp(2f)
        brand.addView(name, nameParams)
        addView(
            brand,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        )
    }

    private class Bands(context: Context?) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val wave = Path()

        init {
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        override fun onDraw(canvas: Canvas) {
            val width = width
            val height = height
            paint.style = Paint.Style.STROKE
            wave.reset()
            wave.moveTo(-width * .08f, height * .80f)
            wave.cubicTo(
                width * .25f, height * .77f, width * .47f, height * .98f,
                width * 1.05f, height * .89f
            )
            paint.color = Ui.BLUE
            paint.strokeWidth = width * .065f
            canvas.drawPath(wave, paint)

            canvas.save()
            canvas.translate(0f, -width * .056f)
            paint.color = Ui.ORANGE
            paint.strokeWidth = width * .015f
            canvas.drawPath(wave, paint)
            canvas.restore()
        }
    }
}
