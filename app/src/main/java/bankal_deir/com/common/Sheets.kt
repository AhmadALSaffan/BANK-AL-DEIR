package bankal_deir.com.common

import android.app.Activity
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.ScrollView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import bankal_deir.com.R
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog

/** Raises [content] as a bottom sheet that stays fully open and clear of the keyboard. */
fun Activity.openSheet(content: View, typeInto: EditText? = null): BottomSheetDialog {
    val sheet = BottomSheetDialog(this, R.style.EnamelSheet)
    sheet.setContentView(ScrollView(this).apply { addView(content) })
    sheet.behavior.state = BottomSheetBehavior.STATE_EXPANDED
    sheet.behavior.skipCollapsed = true
    // The sheet runs to the very bottom of the screen, so it pads itself off the bar and keyboard.
    val rest = content.paddingBottom
    ViewCompat.setOnApplyWindowInsetsListener(content) { v, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
        v.updatePadding(bottom = rest + bars.bottom)
        insets
    }
    if (typeInto != null) {
        sheet.window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        )
        sheet.setOnShowListener { typeInto.requestFocus() }
    }
    sheet.show()
    return sheet
}
