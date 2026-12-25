package bankal_deir.com.common

import android.text.InputFilter
import android.widget.EditText
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import android.app.Activity
import android.view.View
import bankal_deir.com.R

private val MONEY = Regex("\\d{0,7}(\\.\\d{0,2})?")

/** Lets only a valid amount be typed: up to seven digits and two decimals. */
fun EditText.acceptMoneyOnly() {
    filters = arrayOf(InputFilter { source, start, end, dest, dStart, dEnd ->
        val next = dest.replaceRange(dStart, dEnd, source.subSequence(start, end))
        // Keep what was there when the edit would not be a valid amount.
        if (MONEY.matches(next)) null else dest.subSequence(dStart, dEnd)
    })
}

fun EditText.money(): Double = text.toString().toDoubleOrNull() ?: 0.0

/** Tapping anywhere on [plaque] starts typing the amount. */
fun EditText.focusFrom(plaque: View, activity: Activity) {
    plaque.setOnClickListener {
        requestFocus()
        WindowCompat.getInsetsController(activity.window, this).show(WindowInsetsCompat.Type.ime())
    }
}

/** Marks a [R.style.ChoicePill] as picked or not. */
fun TextView.setChosen(chosen: Boolean) {
    isSelected = chosen
    setBackgroundResource(if (chosen) R.drawable.chip_tab_selected else R.drawable.chip_tab_unselected)
    setTextColor(
        ContextCompat.getColor(context, if (chosen) R.color.porcelain_bright else R.color.md_theme_onSurface)
    )
}

/** Keeps [root] clear of the system bars and, while typing, of the keyboard. */
fun Activity.padForBarsAndKeyboard(root: View) {
    ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
        val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        v.setPadding(bars.left, bars.top, bars.right, maxOf(ime.bottom, bars.bottom))
        insets
    }
}

/** Shows one plain sentence about what is wrong, and shakes the thing it is about. */
fun TextView.say(message: String?, about: View? = null) {
    text = message.orEmpty()
    visibility = if (message == null) View.GONE else View.VISIBLE
    if (message != null) {
        setTextColor(ContextCompat.getColor(context, R.color.md_theme_error))
        about?.let { Motion.shake(it) }
    }
}
