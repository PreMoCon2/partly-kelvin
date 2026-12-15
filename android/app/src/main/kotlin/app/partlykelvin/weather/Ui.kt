package app.partlykelvin.weather

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.View.AccessibilityDelegate
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

internal class Ui(val context: Context) {
    private val density = context.resources.displayMetrics.density

    fun dp(value: Float): Int {
        return Math.round(value * density)
    }

    fun text(value: CharSequence?, size: Float, color: Int, bold: Boolean): TextView {
        val text = TextView(context)
        text.text = value
        text.textSize = size
        text.setTextColor(color)
        text.includeFontPadding = false
        text.typeface =
            Typeface.create(if (bold) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)
        return text
    }

    fun title(value: CharSequence?, size: Float): TextView {
        val heading = text(value, size, INK, true)
        if (Build.VERSION.SDK_INT >= 28) {
            heading.isAccessibilityHeading = true
        }
        return heading
    }

    fun button(label: String?, tint: Int, fill: Int, action: Runnable): TextView {
        val button = text(label, 14f, tint, true)
        button.gravity = Gravity.CENTER
        button.minHeight = dp(48f)
        button.setPadding(dp(14f), dp(8f), dp(14f), dp(8f))
        button.background = RippleDrawable(
            ColorStateList.valueOf(0x220E267B),
            shape(fill, 18f), shape(WHITE, 18f)
        )
        button.setOnClickListener { view: View? -> action.run() }
        button.isFocusable = true
        button.setAccessibilityDelegate(object : AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(
                host: View,
                info: AccessibilityNodeInfo
            ) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.className = Button::class.java.getName()
            }
        })
        return button
    }

    fun column(): LinearLayout {
        val column = LinearLayout(context)
        column.orientation = LinearLayout.VERTICAL
        return column
    }

    fun row(): LinearLayout {
        val row = LinearLayout(context)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        return row
    }

    fun card(): LinearLayout {
        val card = column()
        card.background = shape(WHITE, 25f, LINE)
        card.setPadding(dp(18f), dp(17f), dp(18f), dp(17f))
        return card
    }

    fun shape(fill: Int, radius: Float): GradientDrawable {
        val shape = GradientDrawable()
        shape.setColor(fill)
        shape.cornerRadius = dp(radius).toFloat()
        return shape
    }

    fun shape(fill: Int, radius: Float, stroke: Int): GradientDrawable {
        val shape = shape(fill, radius)
        shape.setStroke(dp(1f), stroke)
        return shape
    }

    fun block(topMargin: Int): LinearLayout.LayoutParams {
        val params = LinearLayout.LayoutParams(MATCH, WRAP)
        params.topMargin = dp(topMargin.toFloat())
        return params
    }

    fun fixed(width: Int, height: Int): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            if (width == WRAP || width == MATCH) width else dp(width.toFloat()),
            if (height == WRAP || height == MATCH) height else dp(height.toFloat())
        )
    }

    fun weight(): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(0, WRAP, 1f)
    }

    companion object {
        const val ICE: Int = -0x100b01
        const val WHITE: Int = Color.WHITE
        const val INK: Int = -0xe8dab8
        const val MUTED: Int = -0xae9c78
        const val BLUE: Int = -0xdab718
        const val ORANGE: Int = -0x84c7
        const val LINE: Int = -0x221906
        const val SOFT: Int = -0xd0901
        const val MATCH: Int = LinearLayout.LayoutParams.MATCH_PARENT
        const val WRAP: Int = LinearLayout.LayoutParams.WRAP_CONTENT
    }
}
