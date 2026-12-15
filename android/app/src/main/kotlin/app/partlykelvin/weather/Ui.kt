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
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

internal class Ui(val context: Context, appearance: Appearance?) {
    val dark: Boolean
    val background: Int
    val surface: Int
    val ink: Int
    val muted: Int
    val accent: Int
    val onAccent: Int
    val line: Int
    val soft: Int
    val ripple: Int
    val warm: Int
    private val density: Float

    init {
        dark = appearance!!.isDark
        // Use the same light and dark colors across Home, search, forecasts, and Settings.
        background = if (dark) -0xeee7d9 else -0x100b01
        surface = if (dark) -0xe4dac6 else Color.WHITE
        ink = if (dark) -0xf0b01 else -0xe8dab8
        muted = if (dark) -0x4f4220 else -0xae9c78
        accent = if (dark) -0x624b01 else -0xdab718
        onAccent = if (dark) -0xeee7d9 else Color.WHITE
        line = if (dark) -0xcbbd9d else -0x221906
        soft = if (dark) -0xd8caae else -0xd0901
        ripple = if (dark) 0x359DB4FF else 0x220E267B
        warm = if (dark) -0x72ae else ORANGE
        density = context.getResources().getDisplayMetrics().density
    }

    fun dp(value: Float): Int {
        return Math.round(value * density)
    }

    fun mark(): ImageView {
        var image: ImageView = ImageView(context)
        image.setImageResource(if (dark) R.drawable.kelvin_mark_dark else R.drawable.kelvin_mark)
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO)
        return image
    }

    fun text(value: CharSequence?, size: Float, color: Int, bold: Boolean): TextView {
        var text: TextView = TextView(context)
        text.setText(value)
        text.setTextSize(size)
        text.setTextColor(color)
        text.setIncludeFontPadding(false)
        text.setTypeface(
            Typeface.create(
                if (bold) "sans-serif-medium" else "sans-serif",
                Typeface.NORMAL
            )
        )
        return text
    }

    fun title(value: CharSequence?, size: Float): TextView {
        var heading: TextView = text(value, size, ink, true)
        if (Build.VERSION.SDK_INT >= 28) {
            heading.setAccessibilityHeading(true)
        }
        return heading
    }

    fun button(label: String?, tint: Int, fill: Int, action: Runnable): TextView {
        var button: TextView = text(label, 14f, tint, true)
        button.setGravity(Gravity.CENTER)
        button.setMinHeight(dp(48f))
        button.setPadding(dp(14f), dp(8f), dp(14f), dp(8f))
        clickable(button, fill, 18f, action)
        return button
    }

    fun clickable(view: View?, fill: Int, radius: Float, action: Runnable) {
        view!!.setBackground(
            RippleDrawable(
                ColorStateList.valueOf(ripple),
                shape(fill, radius), shape(Color.WHITE, radius)
            )
        )
        view.setOnClickListener(View.OnClickListener({ clicked: View? -> action.run() }))
        view.setFocusable(true)
        view.setAccessibilityDelegate(object : AccessibilityDelegate() {
            public override fun onInitializeAccessibilityNodeInfo(
                host: View,
                info: AccessibilityNodeInfo
            ) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.setClassName(Button::class.java.getName())
            }
        })
    }

    fun column(): LinearLayout {
        var column: LinearLayout = LinearLayout(context)
        column.setOrientation(LinearLayout.VERTICAL)
        return column
    }

    fun row(): LinearLayout {
        var row: LinearLayout = LinearLayout(context)
        row.setOrientation(LinearLayout.HORIZONTAL)
        row.setGravity(Gravity.CENTER_VERTICAL)
        return row
    }

    fun content(scroll: ScrollView): LinearLayout {
        scroll.setVerticalScrollBarEnabled(false)
        var content: LinearLayout = column()
        content.setPadding(dp(16f), dp(8f), dp(16f), dp(20f))
        var width: Int = context.getResources().getConfiguration().screenWidthDp
        scroll.addView(
            content, FrameLayout.LayoutParams(
                if (width > 645) dp(645f) else MATCH, WRAP, Gravity.CENTER_HORIZONTAL
            )
        )
        return content
    }

    fun card(): LinearLayout {
        var card: LinearLayout = column()
        card.setBackground(shape(surface, 25f, line))
        card.setPadding(dp(18f), dp(17f), dp(18f), dp(17f))
        return card
    }

    fun shape(fill: Int, radius: Float): GradientDrawable {
        var shape: GradientDrawable = GradientDrawable()
        shape.setColor(fill)
        shape.setCornerRadius(dp(radius).toFloat())
        return shape
    }

    fun shape(fill: Int, radius: Float, stroke: Int): GradientDrawable {
        var shape: GradientDrawable = shape(fill, radius)
        shape.setStroke(dp(1f), stroke)
        return shape
    }

    fun block(topMargin: Int): LinearLayout.LayoutParams {
        var params: LinearLayout.LayoutParams = LinearLayout.LayoutParams(MATCH, WRAP)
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
        val ORANGE: Int = -0x84c7
        val MATCH: Int = LinearLayout.LayoutParams.MATCH_PARENT
        val WRAP: Int = LinearLayout.LayoutParams.WRAP_CONTENT
    }
}
