package bankal_deir.com.common

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import androidx.core.content.withStyledAttributes
import bankal_deir.com.R

/** A keylined enamel ticket: a coloured body, a tear line with punched notches, and a stub. */
class TicketLayout @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    private val dp = resources.displayMetrics.density
    private val radius = 22f * dp
    private val notch = 12f * dp
    private val keyline = 1.5f * dp
    private var stubId = View.NO_ID
    private var bodyColor = Color.BLACK
    private var stubColor = Color.WHITE

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = keyline
        color = ContextCompat.getColor(context, R.color.enamel_keyline)
    }
    private val tear = Paint(edge).apply {
        pathEffect = DashPathEffect(floatArrayOf(6 * dp, 5 * dp), 0f)
    }
    private val outline = Path()
    private val punch = Path()
    private val rect = RectF()
    private var tearY = 0f

    init {
        orientation = VERTICAL
        setWillNotDraw(false)
        context.withStyledAttributes(attrs, R.styleable.TicketLayout) {
            stubId = getResourceId(R.styleable.TicketLayout_ticketStub, View.NO_ID)
            bodyColor = getColor(R.styleable.TicketLayout_ticketField, bodyColor)
            stubColor = getColor(R.styleable.TicketLayout_ticketStubField, stubColor)
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        tearY = findViewById<View>(stubId)?.top?.toFloat() ?: height.toFloat()
        val inset = keyline / 2
        rect.set(inset, inset, width - inset, height - inset)
        outline.reset()
        outline.addRoundRect(rect, radius, radius, Path.Direction.CW)
        punch.reset()
        punch.addCircle(0f, tearY, notch, Path.Direction.CW)
        punch.addCircle(width.toFloat(), tearY, notch, Path.Direction.CW)
        outline.op(punch, Path.Op.DIFFERENCE)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.save()
        canvas.clipPath(outline)
        fill.color = bodyColor
        canvas.drawRect(0f, 0f, width.toFloat(), tearY, fill)
        fill.color = stubColor
        canvas.drawRect(0f, tearY, width.toFloat(), height.toFloat(), fill)
        canvas.restore()
        canvas.drawLine(notch + 6 * dp, tearY, width - notch - 6 * dp, tearY, tear)
        canvas.drawPath(outline, edge)
    }
}
