package bankal_deir.com.common

import android.app.Activity
import android.view.LayoutInflater
import androidx.annotation.DrawableRes
import bankal_deir.com.databinding.SheetAskBinding

/** A bottom sheet with one question and two answers. Swiping it away counts as "no". */
object AskSheet {
    fun show(
        activity: Activity,
        @DrawableRes icon: Int,
        title: String,
        body: String,
        yes: String,
        no: String,
        onNo: () -> Unit = {},
        onYes: () -> Unit
    ) {
        val view = SheetAskBinding.inflate(LayoutInflater.from(activity))
        var accepted = false
        view.askIcon.setImageResource(icon)
        view.askTitle.text = title
        view.askBody.text = body
        view.askYes.text = yes
        view.askNo.text = no
        val sheet = activity.openSheet(view.root)
        view.askYes.setOnClickListener {
            accepted = true
            sheet.dismiss()
        }
        view.askNo.setOnClickListener { sheet.dismiss() }
        sheet.setOnDismissListener { if (accepted) onYes() else onNo() }
    }
}
