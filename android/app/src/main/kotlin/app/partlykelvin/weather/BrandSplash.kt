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
import android.widget.LinearLayout

@SuppressLint("ViewConstructor") // Constructed in code with its screen dependencies.
internal class BrandSplash(context: Context, ui: Ui) : FrameLayout(context) {
    init {
        setBackgroundColor(ui.background)
        addView(Bands(ui), LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        var brand: LinearLayout? = ui.column()
        brand!!.setGravity(Gravity.CENTER_HORIZONTAL)
        var mark: ImageView? = ui.mark()
        brand.addView(mark, ui.fixed(132, 132))

        var name: ImageView = ImageView(context)
        name.setImageResource(R.drawable.kelvin_wordmark)
        if (ui.dark) {
            name.setColorFilter(ui.accent)
        }
        name.setContentDescription(context.getString(R.string.app_name))
        name.setScaleType(ImageView.ScaleType.FIT_CENTER)
        var nameParams: LinearLayout.LayoutParams? = ui.fixed(218, 43)
        nameParams!!.topMargin = ui.dp(2f)
        brand.addView(name, nameParams)
        addView(
            brand,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        )
    }

    private class Bands internal constructor(private val ui: Ui) : View(ui.context) {
        private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val wave: Path = Path()

        init {
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO)
        }

        protected override fun onDraw(canvas: Canvas) {
            var width: Int = getWidth()
            var height: Int = getHeight()
            paint.setStyle(Paint.Style.STROKE)
            wave.reset()
            wave.moveTo(-width * .08f, height * .80f)
            wave.cubicTo(
                width * .25f, height * .77f, width * .47f, height * .98f,
                width * 1.05f, height * .89f
            )
            paint.setColor(ui.accent)
            paint.setStrokeWidth(width * .065f)
            canvas.drawPath(wave, paint)

            canvas.save()
            canvas.translate(0f, -width * .056f)
            paint.setColor(ui.warm)
            paint.setStrokeWidth(width * .015f)
            canvas.drawPath(wave, paint)
            canvas.restore()
        }
    }
}
