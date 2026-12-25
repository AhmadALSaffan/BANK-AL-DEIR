package bankal_deir.com.Fatora.UI.fragments.government

import android.os.Bundle
import android.view.View
import android.widget.ImageView
import bankal_deir.com.Fatora.Data.PaymentTransaction
import bankal_deir.com.Fatora.Data.PaymentUtils
import bankal_deir.com.Fatora.UI.BillFormFragment
import bankal_deir.com.R
import bankal_deir.com.common.Motion

class PassportPaymentFragment : BillFormFragment(R.layout.fragment_passport_payment) {
    override val code = "SGI"
    private var speed = "slow"

    override fun amount() = if (speed == "fast") 400.0 else 200.0

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<View>(R.id.cardFastPassport).setOnClickListener { pick("fast") }
        view.findViewById<View>(R.id.cardSlowPassport).setOnClickListener { pick("slow") }
        pick(speed)
    }

    private fun pick(chosen: String) {
        speed = chosen
        mapOf(
            "fast" to (R.id.cardFastPassport to R.id.fastRadioIcon),
            "slow" to (R.id.cardSlowPassport to R.id.slowRadioIcon)
        ).forEach { (name, ids) ->
            requireView().findViewById<View>(ids.first).isSelected = name == chosen
            requireView().findViewById<ImageView>(ids.second).setImageResource(
                if (name == chosen) R.drawable.ic_radio_checked else R.drawable.ic_radio_unchecked
            )
        }
        Motion.rollMoney(requireView().findViewById(R.id.priceText), amount())
        refresh()
    }

    override fun problem(): Pair<String, View>? =
        if (PaymentUtils.isValidIdNumber(typed(R.id.idNumberEditText))) null
        else "Enter the ID number." to field(R.id.idNumberEditText)

    override fun record(blank: PaymentTransaction) = blank.copy(
        orderNumber = PaymentUtils.generateOrderNumber(),
        idNumber = typed(R.id.idNumberEditText),
        passportType = speed
    )
}
