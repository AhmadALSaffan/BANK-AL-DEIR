package bankal_deir.com.cards

import android.view.View
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.abs

/**
 * Turns a horizontal list into a carousel of cards that stop in the middle and turn away as
 * they leave it. [onScroll] gets the page as a fraction while the finger is still moving.
 */
class CardCarousel(
    private val list: RecyclerView,
    private val artId: Int,
    private val detailsId: Int = 0,
    private val onScroll: (page: Float) -> Unit
) {
    init {
        list.layoutManager = LinearLayoutManager(list.context, LinearLayoutManager.HORIZONTAL, false)
        PagerSnapHelper().attachToRecyclerView(list)
        list.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) = pose()
        })
        // Also pose cards that arrive or are laid out again without a scroll.
        list.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> pose() }
    }

    fun goTo(page: Int) = list.smoothScrollToPosition(page)

    private fun pose() {
        val width = list.width.toFloat()
        if (width == 0f) return
        val depth = 9000f * list.resources.displayMetrics.density
        var page = 0f
        var nearest = Float.MAX_VALUE
        for (i in 0 until list.childCount) {
            val item = list.getChildAt(i)
            val offset = ((item.left + item.right) / 2f - width / 2f) / item.width.coerceAtLeast(1)
            val away = abs(offset).coerceAtMost(1f)
            item.findViewById<View>(artId)?.apply {
                cameraDistance = depth
                rotationY = -14f * offset.coerceIn(-1f, 1f)
                scaleX = 1f - 0.08f * away
                scaleY = 1f - 0.08f * away
            }
            if (detailsId != 0) {
                item.findViewById<View>(detailsId)?.alpha = 1f - (away * 1.6f).coerceAtMost(1f)
            }
            if (abs(offset) < nearest) {
                nearest = abs(offset)
                val rtl = list.layoutDirection == View.LAYOUT_DIRECTION_RTL
                page = list.getChildAdapterPosition(item) + (if (rtl) offset else -offset)
            }
        }
        if (nearest != Float.MAX_VALUE) onScroll(page)
    }
}
