package bankal_deir.com.scanner

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import androidx.core.content.ContextCompat
import bankal_deir.com.R
import com.journeyapps.barcodescanner.ViewfinderView

/** Dims the camera around a square and marks its corners in brass. */
class CustomViewfinderView(context: Context, attrs: AttributeSet?) : ViewfinderView(context, attrs) {
    private val dp = resources.displayMetrics.density
    private val shade = Paint().apply { color = 0xB3201512.toInt() }
    private val corner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.enamel_brass_light)
        style = Paint.Style.STROKE
        strokeWidth = 5 * dp
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val around = Path()
    private val frame = RectF()

    override fun onDraw(canvas: Canvas) {
        val side = minOf(width, height) * SHARE
        val left = (width - side) / 2
        val top = (height - side) / 2
        frame.set(left, top, left + side, top + side)
        val radius = 24 * dp
        around.reset()
        around.fillType = Path.FillType.EVEN_ODD
        around.addRect(0f, 0f, width.toFloat(), height.toFloat(), Path.Direction.CW)
        around.addRoundRect(frame, radius, radius, Path.Direction.CW)
        canvas.drawPath(around, shade)

        // One corner, drawn four times around the middle.
        val arm = 30 * dp
        for (turn in 0 until 4) {
            canvas.save()
            canvas.rotate(90f * turn, frame.centerX(), frame.centerY())
            around.reset()
            around.moveTo(frame.left, frame.top + radius + arm)
            around.lineTo(frame.left, frame.top + radius)
            around.quadTo(frame.left, frame.top, frame.left + radius, frame.top)
            around.lineTo(frame.left + radius + arm, frame.top)
            canvas.drawPath(around, corner)
            canvas.restore()
        }
    }

    companion object {
        /** The part of the screen's short side that is scanned. */
        const val SHARE = 0.7f
    }
}
