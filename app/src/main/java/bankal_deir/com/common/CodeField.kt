package bankal_deir.com.common

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.text.InputType
import android.util.AttributeSet
import android.view.View
import androidx.appcompat.widget.AppCompatEditText
import androidx.core.content.ContextCompat
import androidx.core.content.withStyledAttributes
import androidx.core.widget.doAfterTextChanged
import bankal_deir.com.R

/**
 * One box per digit, but a single real text field underneath, so pasting, autofill, deleting
 * and screen readers all work the way they do in any other field.
 */
class CodeField @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : AppCompatEditText(context, attrs) {

    private val dp = resources.displayMetrics.density
    private val length: Int
    private var masked = false
    private var popped = 1f
    private var lastLength = 0
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val digit = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 28 * resources.displayMetrics.scaledDensity
        typeface = this@CodeField.typeface
        isFakeBoldText = true
    }
    private val paper = ContextCompat.getColor(context, R.color.md_theme_surfaceContainerLowest)
    private val keyline = ContextCompat.getColor(context, R.color.enamel_keyline)
    private val accent = ContextCompat.getColor(context, R.color.enamel_oxblood)

    /** Called with the full code as soon as the last digit is in. */
    var onComplete: ((String) -> Unit)? = null

    init {
        length = attrs?.getAttributeIntValue(ANDROID, "maxLength", 4) ?: 4
        context.withStyledAttributes(attrs, R.styleable.CodeField) {
            masked = getBoolean(R.styleable.CodeField_codeMasked, false)
        }
        background = null
        isCursorVisible = false
        layoutDirection = LAYOUT_DIRECTION_LTR
        textDirection = TEXT_DIRECTION_LTR
        setTextIsSelectable(false)
        setPadding(0, 0, 0, 0)
        inputType = if (masked) InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        else InputType.TYPE_CLASS_NUMBER
        if (masked) importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        contentDescription = "$length digit code"
        doAfterTextChanged {
            val now = it?.length ?: 0
            if (now > lastLength) pop() else invalidate()
            lastLength = now
            // After every other listener, so an answer about this code is not cleared by them.
            if (now == length) post { if (text?.length == length) onComplete?.invoke(text.toString()) }
        }
    }

    private fun pop() {
        ValueAnimator.ofFloat(0.6f, 1f).apply {
            duration = 220
            interpolator = Motion.EMPHASIZED
            addUpdateListener { a ->
                popped = a.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        // A long entry can scroll the hidden text; the boxes must not move with it.
        canvas.translate(scrollX.toFloat(), scrollY.toFloat())
        val typed = text?.toString().orEmpty()
        val gap = 10 * dp
        val box = minOf((width - gap * (length - 1)) / length, 68 * dp)
        var x = (width - (box * length + gap * (length - 1))) / 2
        val radius = 14 * dp
        for (i in 0 until length) {
            val active = isFocused && i == typed.length.coerceAtMost(length - 1)
            edge.strokeWidth = (if (active) 2.5f else 1.5f) * dp
            edge.color = if (active) accent else keyline
            fill.color = paper
            val inset = edge.strokeWidth / 2
            canvas.drawRoundRect(x + inset, inset, x + box - inset, height - inset, radius, radius, fill)
            canvas.drawRoundRect(x + inset, inset, x + box - inset, height - inset, radius, radius, edge)
            if (i < typed.length) {
                val scale = if (i == typed.length - 1) popped else 1f
                val cx = x + box / 2
                val cy = height / 2f
                canvas.save()
                canvas.scale(scale, scale, cx, cy)
                fill.color = accent
                digit.color = accent
                if (masked) canvas.drawCircle(cx, cy, 8 * dp, fill)
                else canvas.drawText(typed[i].toString(), cx, cy - (digit.ascent() + digit.descent()) / 2, digit)
                canvas.restore()
            }
            x += box + gap
        }
    }

    private companion object {
        const val ANDROID = "http://schemas.android.com/apk/res/android"
    }
}
