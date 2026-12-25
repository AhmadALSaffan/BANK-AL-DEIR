package bankal_deir.com.Fatora.UI

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.annotation.LayoutRes
import bankal_deir.com.Fatora.Data.PaymentTransaction
import bankal_deir.com.Fatora.Data.PaymentUtils
import bankal_deir.com.R

/** Anything paid to a university: the university was picked on the page before. */
abstract class UniversityBillFragment(@LayoutRes layout: Int) : BillFormFragment(layout) {
    private val university get() = arguments?.getString("university_name").orEmpty()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<TextView>(R.id.universityNameTextView).text = university
    }

    override fun problem(): Pair<String, View>? =
        if (PaymentUtils.isValidStudentNumber(typed(R.id.studentNumberEditText))) null
        else "Enter the student number." to field(R.id.studentNumberEditText)

    override fun record(blank: PaymentTransaction) = blank.copy(
        referenceNumber = PaymentUtils.generateReferenceNumber(),
        university = university,
        studentNumber = typed(R.id.studentNumberEditText)
    )
}
