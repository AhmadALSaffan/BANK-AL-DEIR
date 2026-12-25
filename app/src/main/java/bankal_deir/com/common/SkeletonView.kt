package bankal_deir.com.common

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.util.AttributeSet
import android.view.View

/** Flat placeholder that breathes while its content loads. Shape comes from the background. */
class SkeletonView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val breathe = ObjectAnimator.ofFloat(this, ALPHA, 1f, 0.45f).apply {
        duration = 760
        repeatMode = ValueAnimator.REVERSE
        repeatCount = ValueAnimator.INFINITE
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        // Only spend frames while someone can see it. With animations turned off
        // system-wide it simply stays a still plate.
        if (isVisible && ValueAnimator.areAnimatorsEnabled()) breathe.start() else breathe.cancel()
    }

    override fun onDetachedFromWindow() {
        breathe.cancel()
        super.onDetachedFromWindow()
    }
}
