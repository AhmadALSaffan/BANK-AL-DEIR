package bankal_deir.com.common

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.widget.NestedScrollView
import android.animation.AnimatorInflater
import bankal_deir.com.R
import bankal_deir.com.ShowTransaction.ShowTransaction
import bankal_deir.com.Splash.SplashActivity
import bankal_deir.com.onboarding.MainActivity
import bankal_deir.com.scanner.CustomCaptureActivity
import com.google.android.material.textfield.TextInputLayout
import java.util.Locale

/**
 * The app's one motion language. Everything that enters decelerates on the same curve,
 * travels a short distance and overlaps its neighbour, so screens settle as one piece.
 *
 * All of it runs on the framework animators, which already honour the system
 * "remove animations" setting (durations collapse to zero and end states apply).
 */
object Motion {

    /** Fast start, long settle. Used for anything entering or responding to a touch. */
    val EMPHASIZED = PathInterpolator(0.23f, 1f, 0.32f, 1f)

    private const val ENTER_MS = 420L
    private const val STAGGER_MS = 38L
    private const val MAX_STAGGERED = 9

    /** Screens that choreograph their own entrance. */
    private val selfAnimated = setOf<Class<*>>(
        SplashActivity::class.java,
        MainActivity::class.java,
        ShowTransaction::class.java,
        CustomCaptureActivity::class.java
    )

    /** Gives every screen of ours the staggered entrance and press feedback. */
    fun install(app: Application) {
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityPostCreated(activity: Activity, savedInstanceState: Bundle?) {
                if (!activity.javaClass.name.startsWith("bankal_deir.com.")) return
                val root = activity.contentRoot() ?: return
                addPressFeedback(root, activity)
                if (savedInstanceState == null && activity.javaClass !in selfAnimated) {
                    enterContent(root)
                }
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }

    fun Activity.contentRoot(): ViewGroup? =
        findViewById<ViewGroup>(android.R.id.content)?.getChildAt(0) as? ViewGroup

    /** The scrolling page inside [root], if the screen has one. */
    fun scrollerIn(root: ViewGroup): ViewGroup? {
        for (i in 0 until root.childCount) {
            val child = root.getChildAt(i)
            if (child is ScrollView || child is NestedScrollView) return child as ViewGroup
        }
        return null
    }

    /** Sections rise into place one after another, top to bottom. */
    private fun enterContent(root: ViewGroup) {
        val sections = scrollerIn(root)?.getChildAt(0) as? ViewGroup ?: root
        var order = 0
        for (i in 0 until sections.childCount) {
            val child = sections.getChildAt(i)
            if (child.id == R.id.floatingNav || child is ProgressBar) continue
            if (child.visibility != View.VISIBLE || child.alpha == 0f) continue
            rise(child, minOf(order++, MAX_STAGGERED) * STAGGER_MS)
        }
    }

    /** Fades [view] up into its resting position. */
    fun rise(view: View, delay: Long = 0L, distanceDp: Float = 18f) {
        val restAlpha = view.alpha
        view.alpha = 0f
        view.translationY = distanceDp * view.resources.displayMetrics.density
        view.animate()
            .alpha(restAlpha)
            .translationY(0f)
            .setStartDelay(delay)
            .setDuration(ENTER_MS)
            .setInterpolator(EMPHASIZED)
            // animate() remembers its delay; later one-off animations must not inherit it.
            .withEndAction { view.animate().startDelay = 0 }
            .start()
    }

    /** Swaps a loading placeholder for the real content. Does nothing once revealed. */
    fun reveal(content: View, placeholder: View? = null) {
        placeholder?.visibility = View.GONE
        if (content.visibility == View.VISIBLE) return
        content.visibility = View.VISIBLE
        rise(content, distanceDp = 8f)
    }

    /**
     * Anything tappable sinks slightly under the finger, like the buttons do. The animator
     * loads from [activity]: views from other packages (the Google Pay button) carry a
     * context that cannot see our resources, and asking theirs crashes the screen.
     */
    private fun addPressFeedback(view: View, activity: Activity) {
        if (view is TextInputLayout) return
        val tappable = view.isClickable && view.hasOnClickListeners() &&
            view !is EditText && view !is CompoundButton
        if (tappable && view.stateListAnimator == null) {
            view.stateListAnimator =
                AnimatorInflater.loadStateListAnimator(activity, R.animator.button_press)
        }
        if (view is ViewGroup) for (i in 0 until view.childCount) addPressFeedback(view.getChildAt(i), activity)
    }

    fun money(value: Double): String = String.format(Locale.US, "$%,.2f", value)

    /**
     * Rolls an amount from what the label last showed to [value]. Repeat calls with the
     * same value are free, so this is safe to call from a live database listener.
     */
    fun rollMoney(label: TextView, value: Double) {
        val previous = label.getTag(R.id.motion_money) as? Double
        if (previous == value) return
        (label.getTag(R.id.motion_money_animator) as? ValueAnimator)?.cancel()
        label.setTag(R.id.motion_money, value)
        val from = previous ?: 0.0
        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = if (previous == null) 900L else 600L
            interpolator = EMPHASIZED
            addUpdateListener {
                val t = it.animatedFraction
                // Land on the exact amount, never a rounded interpolation of it.
                val shown = if (t >= 1f) value else from + (value - from) * t
                val text = money(shown)
                if (label.text.toString() != text) label.text = text
            }
        }
        label.setTag(R.id.motion_money_animator, animator)
        animator.start()
    }

    /** Refuses an action: a short sideways shake. */
    fun shake(view: View) {
        ObjectAnimator.ofFloat(view, View.TRANSLATION_X, 0f, -16f, 16f, -10f, 10f, 0f)
            .apply { duration = 400 }
            .start()
    }
}
