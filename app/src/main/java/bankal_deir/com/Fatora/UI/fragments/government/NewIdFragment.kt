package bankal_deir.com.Fatora.UI.fragments.government

import android.view.View
import bankal_deir.com.Fatora.Data.PaymentTransaction
import bankal_deir.com.Fatora.Data.PaymentUtils
import bankal_deir.com.Fatora.UI.BillFormFragment
import bankal_deir.com.R

class NewIdFragment : BillFormFragment(R.layout.fragment_new_id) {
    override val code = "SGD"

    override fun amount() = 20.0

    override fun problem(): Pair<String, View>? =
        if (PaymentUtils.isValidIdNumber(typed(R.id.idNumberEditText))) null
        else "Enter the ID number." to field(R.id.idNumberEditText)

    override fun record(blank: PaymentTransaction) = blank.copy(
        orderNumber = PaymentUtils.generateOrderNumber(),
        idNumber = typed(R.id.idNumberEditText)
    )
}
