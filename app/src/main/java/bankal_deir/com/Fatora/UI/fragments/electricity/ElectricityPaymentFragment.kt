package bankal_deir.com.Fatora.UI.fragments.electricity

import android.os.Bundle
import android.view.View
import bankal_deir.com.Fatora.Data.PaymentTransaction
import bankal_deir.com.Fatora.Data.PaymentUtils
import bankal_deir.com.Fatora.UI.BillFormFragment
import bankal_deir.com.R

class ElectricityPaymentFragment : BillFormFragment(R.layout.fragment_electricity_payment) {
    override val code = "SEL"
    private var company = ""

    private val companies = mapOf(
        "Green Energy" to (R.id.cardGreenEnergy to R.id.greenEnergyCheckIcon),
        "Ministry of Electricity" to (R.id.cardMinistryElectricity to R.id.ministryCheckIcon)
    )

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        companies.forEach { (name, ids) ->
            view.findViewById<View>(ids.first).setOnClickListener {
                company = name
                choose(companies, name)
            }
        }
        if (company.isNotEmpty()) choose(companies, company)
    }

    override fun problem(): Pair<String, View>? = when {
        company.isEmpty() ->
            "Choose the company." to (requireView().findViewById<View>(R.id.cardGreenEnergy).parent as View)
        !PaymentUtils.isBillValid(typed(R.id.billNumberEditText)) ->
            "The bill number has 9 digits." to field(R.id.billNumberEditText)
        else -> null
    }

    override fun record(blank: PaymentTransaction) = blank.copy(
        referenceNumber = PaymentUtils.generateReferenceNumber(),
        company = company,
        billNumber = typed(R.id.billNumberEditText)
    )
}
