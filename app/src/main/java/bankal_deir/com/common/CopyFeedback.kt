package bankal_deir.com.common

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.HapticFeedbackConstants
import android.widget.ImageView
import bankal_deir.com.R

/** Copies [text] and turns the copy icon into a tick for a moment, right where the finger is. */
fun copyWithTick(label: String, text: String, icon: ImageView) {
    if (text.isBlank()) return
    val clipboard = icon.context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    icon.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    icon.announceForAccessibility("Copied")
    swapIcon(icon, R.drawable.ic_check)
    icon.postDelayed({ swapIcon(icon, R.drawable.copy) }, 1400)
}

private fun swapIcon(icon: ImageView, drawable: Int) {
    icon.animate().alpha(0f).scaleX(0.8f).scaleY(0.8f).setDuration(90).withEndAction {
        icon.setImageResource(drawable)
        icon.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(180)
            .setInterpolator(Motion.EMPHASIZED).start()
    }.start()
}
