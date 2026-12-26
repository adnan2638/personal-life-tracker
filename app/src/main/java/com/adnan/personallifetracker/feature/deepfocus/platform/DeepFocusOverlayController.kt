package com.adnan.personallifetracker.feature.deepfocus.platform

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Immediate-cover block surface shown by [DeepFocusAccessibilityService] the moment a blocked
 * app reaches the foreground.
 *
 * Why an accessibility overlay window in addition to the block activity: bringing up an
 * activity from a background service is subject to Android 10+ background-activity-start
 * restrictions and stricter OEM (MIUI/EMUI/One UI) policies, and even when the start is
 * allowed it is asynchronous — the blocked app can be visible and tappable for a beat, and on
 * some devices the start is refused outright. A TYPE_ACCESSIBILITY_OVERLAY window is added
 * synchronously by the accessibility service itself, so the blocked app's content is covered
 * (and untappable) instantly, on every device, with no permission beyond the accessibility
 * service the user already enabled.
 *
 * The overlay is the cover, not the whole enforcement story: the service also launches
 * DeepFocusBlockActivity as the primary surface whenever the platform allows it, hides this
 * overlay as soon as our own UI is in front, and re-evaluates every second while a session
 * runs — so dismissing either surface while a blocked app is front re-covers it immediately.
 *
 * The view is built programmatically (no layout inflation, no Compose owners needed inside an
 * accessibility-service window) and colored with the app's locked Calm Precision tokens:
 * background #FAF8F4 / #121413, primary teal #0E7C74 / mint #6FD3C0 at night.
 */
class DeepFocusOverlayController(
    private val context: Context,
    private val onGoHome: () -> Unit,
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager

    private var rootView: LinearLayout? = null
    private var labelView: TextView? = null
    private var remainingView: TextView? = null

    var isShowing: Boolean = false
        private set

    /**
     * Shows the overlay (or updates its texts when already showing). Safe to call repeatedly:
     * each call just refreshes the label and countdown text.
     */
    fun showOrUpdate(label: String, remainingText: String) {
        val manager = windowManager ?: return
        val root = rootView ?: buildRootView().also { rootView = it }
        labelView?.text = label
        remainingView?.text = remainingText
        if (isShowing) return

        val params = WindowManager.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE,
        ).apply { gravity = Gravity.CENTER }

        runCatching { manager.addView(root, params) }
            .onSuccess { isShowing = true }
            .onFailure { isShowing = false }
    }

    fun hide() {
        val root = rootView ?: return
        if (!isShowing) return
        runCatching { windowManager?.removeViewImmediate(root) }
        isShowing = false
    }

    private fun buildRootView(): LinearLayout {
        val night = (context.resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val density = context.resources.displayMetrics.density
        fun dp(value: Float): Int = (value * density).toInt()

        val screenColor = if (night) Color.parseColor("#121413") else Color.parseColor("#FAF8F4")
        val primaryText = if (night) Color.parseColor("#E3E5E3") else Color.parseColor("#1A1C1B")
        val secondaryText = if (night) Color.parseColor("#C1C5C2") else Color.parseColor("#444846")
        val accent = if (night) Color.parseColor("#6FD3C0") else Color.parseColor("#0E7C74")
        val onAccent = if (night) Color.parseColor("#003733") else Color.WHITE

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(screenColor)
            setPadding(dp(24f), dp(24f), dp(24f), dp(24f))
        }

        val eyebrow = TextView(context).apply {
            text = "DEEP FOCUS"
            setTextColor(accent)
            textSize = 13f
            setLetterSpacing(0.12f)
            gravity = Gravity.CENTER
        }
        root.addView(eyebrow)

        val label = TextView(context).apply {
            textSize = 26f
            setTypeface(android.graphics.Typeface.DEFAULT_BOLD)
            setTextColor(primaryText)
            gravity = Gravity.CENTER
            setPadding(0, dp(8f), 0, dp(4f))
        }
        labelView = label
        root.addView(label)

        val message = TextView(context).apply {
            text = "This app is blocked during Deep Focus"
            setTextColor(secondaryText)
            textSize = 17f
            gravity = Gravity.CENTER
        }
        root.addView(message)

        val remaining = TextView(context).apply {
            textSize = 15f
            setTextColor(secondaryText)
            gravity = Gravity.CENTER
            setPadding(0, dp(16f), 0, dp(28f))
        }
        remainingView = remaining
        root.addView(remaining)

        val buttonBackground = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(12f).toFloat()
            setColor(accent)
        }
        val homeButton = Button(context).apply {
            text = "Go to Home"
            setTextColor(onAccent)
            textSize = 16f
            setBackgroundDrawable(buttonBackground)
            setPadding(dp(16f), dp(10f), dp(16f), dp(10f))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { gravity = Gravity.CENTER_HORIZONTAL }
            setOnClickListener { onGoHome() }
        }
        root.addView(homeButton)

        return root
    }
}
