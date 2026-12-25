package bankal_deir.com.cards

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.content.withStyledAttributes
import androidx.core.graphics.ColorUtils
import bankal_deir.com.R
import kotlin.math.abs

/** Page dots that stretch and recolour continuously with the carousel's scroll position. */
class CardPagerDots @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val small = 7f * density
    private val wide = 22f * density
    private val gap = 6f * density
    private val thick = 5f * density
    private var active = ContextCompat.getColor(context, R.color.md_theme_primary)
    private var rest = ContextCompat.getColor(context, R.color.md_theme_outlineVariant)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        context.withStyledAttributes(attrs, R.styleable.CardPagerDots) {
            active = getColor(R.styleable.CardPagerDots_dotActive, active)
            rest = getColor(R.styleable.CardPagerDots_dotRest, rest)
        }
    }

    var count = 0
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    /** Current page, fractional while the user is dragging between two cards. */
    var position = 0f
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    override fun onDraw(canvas: Canvas) {
        if (count < 2) return
        val rtl = layoutDirection == LAYOUT_DIRECTION_RTL
        val total = small * (count - 1) + wide + gap * (count - 1)
        var x = (width - total) / 2f
        val top = (height - thick) / 2f
        for (slot in 0 until count) {
            val page = if (rtl) count - 1 - slot else slot
            val near = (1f - abs(page - position)).coerceIn(0f, 1f)
            val w = small + (wide - small) * near
            paint.color = ColorUtils.blendARGB(rest, active, near)
            canvas.drawRoundRect(x, top, x + w, top + thick, thick / 2, thick / 2, paint)
            x += w + gap
        }
    }
}
