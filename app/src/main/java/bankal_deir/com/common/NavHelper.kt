package bankal_deir.com.common

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat
import androidx.core.view.doOnLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import bankal_deir.com.Fatora.UI.FatoraMain
import bankal_deir.com.R
import bankal_deir.com.cards.cards
import bankal_deir.com.common.Motion.contentRoot
import bankal_deir.com.home.MainPage
import bankal_deir.com.profile.profilePage

/**
 * Shared floating bottom nav. An oxblood plaque marks the current tab. Tap a tab, or drag
 * the plaque across the bar and let go.
 *
 * Each tab is its own Activity, so the bar is really four bars in the same place. On a
 * switch the leaving screen hands over where its plaque was ([handoff]) and the arriving
 * one carries on from there, which makes them read as a single bar.
 *
 * [current] is "home" | "cards" | "bills" | "profile".
 */
object NavHelper {

    private val keys = listOf("home", "cards", "bills", "profile")

    private class Handoff(val fromIndex: Int, val plaqueX: Float)

    private var handoff: Handoff? = null

    fun setup(activity: Activity, current: String) {
        val row = activity.findViewById<LinearLayout>(R.id.navItems) ?: return
        val plaque = activity.findViewById<View>(R.id.navIndicator) ?: return
        val bar = activity.findViewById<View>(R.id.floatingNav) ?: return
        val items = listOf(R.id.navHome, R.id.navCards, R.id.navBills, R.id.navProfile)
            .map { activity.findViewById<LinearLayout>(it) }
        val currentIndex = keys.indexOf(current).coerceAtLeast(0)
        var active = currentIndex

        // The row handles touch for all four; the items stay reachable for TalkBack below.
        items.forEach { it.isClickable = false }

        fun restX(i: Int) = (items[i].left - plaque.left).toFloat()

        /** Colours follow the plaque itself, so an icon lights up as it is covered. */
        fun tintItems() {
            val on = ContextCompat.getColor(activity, R.color.porcelain_bright)
            val off = ContextCompat.getColor(activity, R.color.md_theme_onSurfaceVariant)
            items.forEachIndexed { i, item ->
                val width = item.width.coerceAtLeast(1)
                val covered = 1f - (kotlin.math.abs(plaque.translationX - restX(i)) / width).coerceIn(0f, 1f)
                val color = ColorUtils.blendARGB(off, on, covered)
                (item.getChildAt(0) as? ImageView)?.setColorFilter(color)
                (item.getChildAt(1) as? TextView)?.setTextColor(color)
            }
        }

        fun mark(i: Int) {
            active = i
            items.forEachIndexed { k, item ->
                (item.getChildAt(1) as? TextView)
                    ?.setTypeface(null, if (k == i) Typeface.BOLD else Typeface.NORMAL)
                item.isSelected = k == i
            }
        }

        fun place(x: Float) {
            plaque.animate().cancel()
            plaque.scaleX = 1f
            plaque.scaleY = 1f
            plaque.translationX = x
            tintItems()
        }

        fun glideTo(i: Int) {
            plaque.animate().translationX(restX(i)).scaleX(1f).scaleY(1f)
                .setInterpolator(OvershootInterpolator(0.9f)).setDuration(380)
                .setUpdateListener { tintItems() }
                .start()
        }

        fun choose(i: Int) {
            mark(i)
            if (i == currentIndex) {
                glideTo(i)
                return
            }
            handoff = Handoff(currentIndex, plaque.translationX)
            navigate(activity, i)
        }

        val root = activity.contentRoot()
        val scroller = root?.let { Motion.scrollerIn(it) }

        // The plaque fills a tab, inset evenly from the bar's own keyline.
        row.doOnLayout {
            plaque.layoutParams = plaque.layoutParams.apply {
                width = items[0].width
                height = row.height - (plaque.layoutParams as ViewGroup.MarginLayoutParams).topMargin * 2
            }
        }

        var dragging = false
        var downX = 0f
        val slop = android.view.ViewConfiguration.get(activity).scaledTouchSlop

        fun indexAt(x: Float) =
            items.indices.minByOrNull { kotlin.math.abs(items[it].left + items[it].width / 2f - x) } ?: active

        row.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.x
                    dragging = false
                    plaque.animate().scaleX(0.94f).scaleY(0.94f).setDuration(110)
                        .setInterpolator(Motion.EMPHASIZED).setUpdateListener(null).start()
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!dragging && kotlin.math.abs(ev.x - downX) > slop) {
                        dragging = true
                        plaque.animate().cancel()
                    }
                    if (dragging) {
                        val lo = items.minOf { it.left } - plaque.left
                        val hi = items.maxOf { it.left } - plaque.left
                        val wanted = ev.x - plaque.left - plaque.width / 2f
                        // Ease toward the finger so grabbing from another tab doesn't jump.
                        plaque.translationX +=
                            (wanted.coerceIn(lo.toFloat(), hi.toFloat()) - plaque.translationX) * 0.45f
                        tintItems()
                        val over = indexAt(ev.x)
                        if (over != active) {
                            mark(over)
                            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        }
                    }
                }
                MotionEvent.ACTION_UP -> {
                    val target = indexAt(ev.x)
                    if (!dragging) v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    // Tapping the tab you're on takes you back to the top of it.
                    if (!dragging && target == currentIndex) scroller?.scrollToTop()
                    choose(target)
                }
                MotionEvent.ACTION_CANCEL -> {
                    mark(currentIndex)
                    glideTo(currentIndex)
                }
            }
            true
        }

        items.forEachIndexed { i, item ->
            item.isFocusable = true
            ViewCompat.replaceAccessibilityAction(
                item, AccessibilityActionCompat.ACTION_CLICK, null
            ) { _, _ -> choose(i); true }
            item.setOnKeyListener { _, code, event ->
                val confirm = code == android.view.KeyEvent.KEYCODE_ENTER ||
                    code == android.view.KeyEvent.KEYCODE_DPAD_CENTER
                if (confirm && event.action == android.view.KeyEvent.ACTION_UP) choose(i)
                confirm
            }
        }

        scroller?.let { hideWhileReading(it, bar) }

        // Pages are reused (REORDER_TO_FRONT) without re-running onCreate, so the arrival
        // runs every time this page comes forward.
        (activity as? LifecycleOwner)?.lifecycle?.addObserver(
            LifecycleEventObserver { _, event ->
                if (event != Lifecycle.Event.ON_RESUME) return@LifecycleEventObserver
                val arrival = handoff
                handoff = null
                mark(currentIndex)
                bar.animate().cancel()
                bar.translationY = 0f
                if (arrival != null && root != null) slidePage(root, bar, currentIndex - arrival.fromIndex)
                row.doOnLayout {
                    if (arrival == null) {
                        place(restX(currentIndex))
                    } else {
                        place(arrival.plaqueX)
                        glideTo(currentIndex)
                    }
                }
            }
        )
    }

    /** The page moves in from the side its tab is on; the bar itself stays put. */
    private fun slidePage(root: ViewGroup, bar: View, direction: Int) {
        val mirror = if (root.layoutDirection == View.LAYOUT_DIRECTION_RTL) -1 else 1
        val from = Integer.signum(direction) * mirror * 36f * root.resources.displayMetrics.density
        val pages = (0 until root.childCount).map { root.getChildAt(it) }.filter { it !== bar }
        // One animator of its own: the sections' entrance already uses each view's animate().
        ValueAnimator.ofFloat(from, 0f).apply {
            duration = 380
            interpolator = Motion.EMPHASIZED
            addUpdateListener { a -> pages.forEach { it.translationX = a.animatedValue as Float } }
            start()
        }
    }

    /** Reading down tucks the bar away; any move back up returns it. */
    private fun hideWhileReading(scroller: ViewGroup, bar: View) {
        var hidden = false
        val threshold = 6 * scroller.resources.displayMetrics.density
        scroller.setOnScrollChangeListener { v, _, y, _, oldY ->
            val delta = y - oldY
            val hide = when {
                y <= 0 || !v.canScrollVertically(1) -> false
                delta > threshold -> true
                delta < -threshold -> false
                else -> hidden
            }
            if (hide != hidden) {
                hidden = hide
                val away = bar.height * 1.6f
                bar.animate().translationY(if (hide) away else 0f)
                    .setDuration(if (hide) 260 else 340)
                    .setInterpolator(Motion.EMPHASIZED).start()
            }
        }
    }

    private fun ViewGroup.scrollToTop() {
        when (this) {
            is androidx.core.widget.NestedScrollView -> smoothScrollTo(0, 0)
            is android.widget.ScrollView -> smoothScrollTo(0, 0)
        }
    }

    private fun navigate(activity: Activity, index: Int) {
        val target = when (keys[index]) {
            "home" -> MainPage::class.java
            "cards" -> cards::class.java
            "bills" -> FatoraMain::class.java
            else -> profilePage::class.java
        }
        activity.startActivity(
            Intent(activity, target)
                .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        )
        activity.overridePendingTransition(R.anim.nav_fade_in, R.anim.nav_fade_out)
    }
}
