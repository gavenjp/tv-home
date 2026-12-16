package com.tvhome.launcher

import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * One tile: shows the app's own logo tile (banner) or, if it has none, its icon on its color.
 * Also used for the "Edit row" / "Done" tile.
 */
class TileView(context: Context) : FrameLayout(context) {

    private val radius: Float = context.dpf(9f)
    private val image = ImageView(context)
    private val actionBox = LinearLayout(context)
    private val actionIcon = ImageView(context)
    private val actionText = TextView(context)
    private val ringNormal: Drawable
    private val ringFocus: Drawable
    private val ringLift: Drawable
    private var isAction = false

    /** Picked up in edit mode (gold outline, raised). */
    var lifted: Boolean = false
        set(value) {
            field = value
            updateState(true)
        }

    /** Faded while editing. */
    var dimmed: Boolean = false
        set(value) {
            field = value
            updateState(false)
        }

    init {
        isFocusable = true
        isClickable = true
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, radius)
            }
        }
        ringNormal = ring(0x24FFFFFF, 1f)
        ringFocus = ring(Color.WHITE, 2.5f)
        ringLift = ring(0xFFE5A00D.toInt(), 2.5f)

        addView(image, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        actionBox.orientation = LinearLayout.VERTICAL
        actionBox.gravity = Gravity.CENTER
        actionIcon.setColorFilter(Color.WHITE)
        actionBox.addView(actionIcon, LinearLayout.LayoutParams(context.dp(17f), context.dp(17f)))
        actionText.setTextColor(Color.WHITE)
        actionText.textSize = 12f
        actionText.typeface = Typeface.DEFAULT_BOLD
        val textParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        textParams.topMargin = context.dp(5f)
        actionBox.addView(actionText, textParams)
        actionBox.visibility = View.GONE
        addView(actionBox, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        updateState(false)
    }

    private fun ring(color: Int, widthDp: Float): Drawable {
        val d = GradientDrawable()
        d.shape = GradientDrawable.RECTANGLE
        d.cornerRadius = radius
        d.setColor(Color.TRANSPARENT)
        d.setStroke(context.dp(widthDp).coerceAtLeast(1), color)
        return d
    }

    private fun fresh(d: Drawable): Drawable = d.constantState?.newDrawable(resources) ?: d

    fun bindApp(app: AppEntry) {
        isAction = false
        actionBox.visibility = View.GONE
        image.visibility = View.VISIBLE
        contentDescription = app.label
        val banner = app.banner
        if (banner != null) {
            setBackgroundColor(Color.BLACK)
            image.scaleType = ImageView.ScaleType.CENTER_CROP
            image.setPadding(0, 0, 0, 0)
            image.setImageDrawable(fresh(banner))
        } else {
            setBackgroundColor(app.tileBg ?: darken(app.glow))
            image.scaleType = ImageView.ScaleType.FIT_CENTER
            val p = context.dp(16f)
            image.setPadding(p, p, p, p)
            image.setImageDrawable(fresh(app.icon))
        }
        updateState(false)
    }

    fun bindAction(iconRes: Int, text: String) {
        isAction = true
        image.visibility = View.GONE
        actionBox.visibility = View.VISIBLE
        actionIcon.setImageResource(iconRes)
        actionText.text = text
        contentDescription = text
        background = context.getDrawable(R.drawable.edit_tile_bg)
        updateState(false)
    }

    private fun darken(c: Int): Int =
        Color.rgb((Color.red(c) * 0.45f).toInt(), (Color.green(c) * 0.45f).toInt(), (Color.blue(c) * 0.45f).toInt())

    override fun onFocusChanged(gainFocus: Boolean, direction: Int, previouslyFocusedRect: Rect?) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect)
        updateState(true)
    }

    private fun updateState(animate: Boolean) {
        val focused = isFocused
        val big = focused || lifted
        val scale = if (big) 1.12f else 1f
        val lift = if (lifted) -context.dpf(7f) else 0f
        val a = when {
            big -> 1f
            dimmed -> 0.6f
            else -> 0.85f
        }
        foreground = when {
            lifted -> ringLift
            focused -> ringFocus
            isAction -> null
            else -> ringNormal
        }
        translationZ = if (big) context.dpf(8f) else 0f
        if (animate) {
            animate().scaleX(scale).scaleY(scale).translationY(lift).alpha(a).setDuration(140).start()
        } else {
            animate().cancel()
            scaleX = scale
            scaleY = scale
            translationY = lift
            alpha = a
        }
    }
}
