package bankal_deir.com.Fatora.UI.fragments.mobile

import android.os.Bundle
import android.view.View
import bankal_deir.com.Fatora.Data.PaymentTransaction
import bankal_deir.com.Fatora.Data.PaymentUtils
import bankal_deir.com.Fatora.UI.BillFormFragment
import bankal_deir.com.R

/** Adds credit to any mobile line. */
class RefillBalanceFragment : BillFormFragment(R.layout.fragment_refill_balance) {
    override val code = "SMR"
    private var network = ""

    private val networks = mapOf(
        "MTN" to (R.id.cardMTN to R.id.mtnCheckIcon),
        "Syriatel" to (R.id.cardSyriatel to R.id.syriatelCheckIcon),
        "Syrian Telecom" to (R.id.cardSyrianTelecom to R.id.syrianTelecomCheckIcon)
    )

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        networks.forEach { (name, ids) ->
            view.findViewById<View>(ids.first).setOnClickListener {
                network = name
                choose(networks, name)
            }
        }
        if (network.isNotEmpty()) choose(networks, network)
    }

    override fun problem(): Pair<String, View>? = when {
        network.isEmpty() ->
            "Choose the network." to (requireView().findViewById<View>(R.id.cardMTN).parent as View)
        !PaymentUtils.isValidMobileNumber(typed(R.id.mobileNumberEditText)) ->
            "Enter the full mobile number." to field(R.id.mobileNumberEditText)
        else -> null
    }

    override fun record(blank: PaymentTransaction) = blank.copy(
        orderNumber = PaymentUtils.generateOrderNumber(),
        mobileNumber = typed(R.id.mobileNumberEditText),
        provider = network
    )
}
