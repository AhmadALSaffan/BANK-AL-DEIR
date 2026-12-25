package bankal_deir.com.home

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityManager
import androidx.core.content.getSystemService
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import bankal_deir.com.cards.CardPagerDots
import bankal_deir.com.common.BridgeSceneView
import bankal_deir.com.common.Motion
import bankal_deir.com.databinding.ItemBannerPageBinding
import kotlin.math.abs

/**
 * Home banner: a few messages over one continuous drawing of the bridge. Swiping (or the
 * slow auto-advance) walks along the river; the words fade past at their own pace.
 *
 * Auto-advance stops for good once the user touches it, and never runs with TalkBack on or
 * with system animations off.
 */
class HomeBanner(
    private val pager: ViewPager2,
    private val scene: BridgeSceneView,
    private val dots: CardPagerDots
) {
    class Page(val title: String, val body: String, val action: String, val onOpen: () -> Unit)

    private var pages: List<Page> = emptyList()
    private var touched = false
    private var glide: ValueAnimator? = null
    private val advance = Runnable { glideToNext() }

    init {
        pager.adapter = PageAdapter()
        pager.setPageTransformer { page, position ->
            // Words leave before their neighbours arrive, so two messages never overlap.
            page.alpha = (1f - abs(position) * 1.8f).coerceIn(0f, 1f)
        }
        pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageScrolled(position: Int, offset: Float, offsetPixels: Int) {
                scene.pan = position + offset
                dots.position = position + offset
            }
        })
        pager.getChildAt(0).let { list ->
            (list as RecyclerView).addOnItemTouchListener(object : RecyclerView.SimpleOnItemTouchListener() {
                override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
                    if (e.actionMasked == MotionEvent.ACTION_DOWN) {
                        touched = true
                        stop()
                    }
                    return false
                }
            })
        }
    }

    fun show(newPages: List<Page>) {
        if (newPages.map { it.title } == pages.map { it.title }) return
        pages = newPages
        dots.count = newPages.size
        pager.adapter?.notifyDataSetChanged()
    }

    fun start() {
        stop()
        val reading = pager.context.getSystemService<AccessibilityManager>()?.isTouchExplorationEnabled == true
        if (touched || reading || pages.size < 2 || !ValueAnimator.areAnimatorsEnabled()) return
        pager.postDelayed(advance, HOLD_MS)
    }

    fun stop() {
        pager.removeCallbacks(advance)
        glide?.cancel()
        glide = null
    }

    /** ViewPager2's own smooth scroll is a quick snap; this drifts across instead. */
    private fun glideToNext() {
        val last = pager.currentItem == pages.lastIndex
        val travel = if (last) pager.width.toFloat() * pages.lastIndex else -pager.width.toFloat()
        val sign = if (pager.layoutDirection == View.LAYOUT_DIRECTION_RTL) -1f else 1f
        if (travel == 0f || !pager.beginFakeDrag()) return
        var previous = 0f
        glide = ValueAnimator.ofFloat(0f, travel * sign).apply {
            duration = if (last) 1100L else 800L
            interpolator = Motion.EMPHASIZED
            addUpdateListener {
                val now = it.animatedValue as Float
                pager.fakeDragBy(now - previous)
                previous = now
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    pager.endFakeDrag()
                }
            })
            start()
        }
        pager.postDelayed(advance, HOLD_MS)
    }

    private inner class PageAdapter : RecyclerView.Adapter<PageHolder>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            PageHolder(ItemBannerPageBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun getItemCount() = pages.size

        override fun onBindViewHolder(holder: PageHolder, position: Int) {
            val page = pages[position]
            holder.view.bannerTitle.text = page.title
            holder.view.bannerBody.text = page.body
            holder.view.bannerAction.text = page.action
            holder.view.root.setOnClickListener { page.onOpen() }
        }
    }

    private class PageHolder(val view: ItemBannerPageBinding) : RecyclerView.ViewHolder(view.root)

    private companion object {
        const val HOLD_MS = 6500L
    }
}
