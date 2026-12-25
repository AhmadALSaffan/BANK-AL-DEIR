package bankal_deir.com.cards

import android.animation.ValueAnimator
import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider
import android.graphics.Outline
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import bankal_deir.com.common.Motion

/**
 * A bank card with two faces: the first child is the front, the second the back. It keeps the
 * proportions of a real card and turns over around its own middle.
 */
class FlipCardView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    var showsBack = false
        private set
    private var turning: ValueAnimator? = null
    private val front get() = getChildAt(0)
    private val back get() = getChildAt(1)

    override fun onFinishInflate() {
        super.onFinishInflate()
        cameraDistance = 9000 * resources.displayMetrics.density
        val rounded = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(
                0, 0, view.width, view.height, 18 * view.resources.displayMetrics.density
            )
        }
        for (face in listOf(front, back)) {
            face.outlineProvider = rounded
            face.clipToOutline = true
        }
        face(false)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        super.onMeasure(
            widthMeasureSpec, MeasureSpec.makeMeasureSpec((width / RATIO).toInt(), MeasureSpec.EXACTLY)
        )
    }

    /** Shows a side at once, for binding a recycled card. */
    fun face(back: Boolean) {
        turning?.cancel()
        rotationY = 0f
        scaleX = 1f
        scaleY = 1f
        swap(back)
    }

    /**
     * One turn from side to side, changing faces halfway. It skips the few degrees around edge-on:
     * a view with no width isn't redrawn, and the card would vanish for the rest of the turn.
     */
    fun flip(delay: Long = 0) {
        val toBack = !showsBack
        val turn = if (toBack) 1f else -1f
        turning?.cancel()
        turning = ValueAnimator.ofFloat(0f, 1f).apply {
            startDelay = delay
            duration = 520
            interpolator = PathInterpolator(0.6f, 0f, 0.3f, 1f)
            addUpdateListener {
                val done = it.animatedValue as Float
                val past = done >= 0.5f
                if (past && showsBack != toBack) swap(toBack)
                rotationY = turn * (if (past) (done - 1f) else done) * 2f * EDGE
                val size = 1f - 0.06f * (1f - Math.abs(done * 2f - 1f))
                scaleX = size
                scaleY = size
            }
            start()
        }
    }

    private fun swap(toBack: Boolean) {
        showsBack = toBack
        front.visibility = if (toBack) View.INVISIBLE else View.VISIBLE
        back.visibility = if (toBack) View.VISIBLE else View.INVISIBLE
    }

    private companion object {
        const val RATIO = 1.6f
        const val EDGE = 87f
    }
}
