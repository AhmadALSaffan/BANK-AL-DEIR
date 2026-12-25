package bankal_deir.com.Fatora.UI

import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.LayoutRes
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import bankal_deir.com.Fatora.Data.PaymentTransaction
import bankal_deir.com.Fatora.Data.PaymentUtils
import bankal_deir.com.R
import bankal_deir.com.ShowTransaction.ShowTransaction
import bankal_deir.com.common.Motion
import bankal_deir.com.common.OtpGate
import bankal_deir.com.common.acceptMoneyOnly
import bankal_deir.com.common.focusFrom
import bankal_deir.com.common.money
import bankal_deir.com.common.say
import com.google.android.material.button.MaterialButton
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

/**
 * One bill to pay. Each bill only says what it needs ([problem]) and what to record ([record]);
 * the amount plaque, the code, the payment and the receipt work the same for all of them.
 */
abstract class BillFormFragment(@LayoutRes layout: Int) : Fragment(layout) {

    /** The three letters its transaction number starts with. */
    protected abstract val code: String

    /** What is still missing, and where; null when it is ready to pay. */
    protected abstract fun problem(): Pair<String, View>?

    protected abstract fun record(blank: PaymentTransaction): PaymentTransaction

    /** Fixed fees override this; otherwise it is whatever was typed. */
    protected open fun amount(): Double = amountField?.money() ?: 0.0

    private val amountField get() = view?.findViewById<EditText>(R.id.amountEditText)
    private val button get() = view?.findViewById<MaterialButton>(R.id.continueButton)
    private val message get() = view?.findViewById<TextView>(R.id.formMessage)
    private val wallets = FirebaseDatabase.getInstance().getReference("wallets")

    protected fun field(id: Int): EditText = requireView().findViewById(id)
    protected fun typed(id: Int): String = field(id).text.toString().trim()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        amountField?.let { field ->
            field.acceptMoneyOnly()
            field.focusFrom(view.findViewById(R.id.amountPlaque), requireActivity())
            field.doAfterTextChanged { refresh() }
        }
        for (id in listOf(
            R.id.mobileNumberEditText, R.id.billNumberEditText, R.id.idNumberEditText, R.id.studentNumberEditText
        )) {
            view.findViewById<EditText>(id)?.apply {
                imeOptions = EditorInfo.IME_ACTION_DONE
                doAfterTextChanged { message?.say(null) }
            }
        }
        button?.setOnClickListener { review() }
        refresh()
    }

    /** The button always says exactly what pressing it will cost. */
    protected fun refresh() {
        message?.say(null)
        val amount = amount()
        button?.text = if (amount > 0) "Pay ${Motion.money(amount)}" else "Pay"
    }

    /** One of several tiles; the picked one gets the oxblood edge and a tick. */
    protected fun choose(tiles: Map<String, Pair<Int, Int>>, picked: String) {
        tiles.forEach { (name, ids) ->
            requireView().findViewById<View>(ids.first).isSelected = name == picked
            requireView().findViewById<ImageView>(ids.second).visibility =
                if (name == picked) View.VISIBLE else View.INVISIBLE
        }
        message?.say(null)
    }

    private fun review() {
        if (amountField != null && amount() <= 0) {
            message?.say("Enter the amount to pay.", requireView().findViewById(R.id.amountPlaque))
            return
        }
        problem()?.let { (text, about) ->
            message?.say(text, about)
            return
        }
        val uid = FirebaseAuth.getInstance().uid ?: return stop("Sign in again to pay.")
        val amount = amount()
        busy(true)
        OtpGate.require(
            requireActivity(),
            confirmText = "Pay ${Motion.money(amount)}",
            onCancelled = { busy(false) }
        ) { pay(uid, amount) }
    }

    private fun pay(uid: String, amount: Double) {
        if (view == null) return
        val tx = record(
            PaymentTransaction(
                transactionNumber = PaymentUtils.generateTransactionNumber(code),
                senderUserId = uid,
                amount = amount,
                date = PaymentUtils.getCurrentDate(),
                transactionType = code
            )
        )
        val db = FirebaseDatabase.getInstance()
        db.getReference("users").child(uid).child("walletId").get().addOnFailureListener(::failed)
            .addOnSuccessListener { wallet ->
                val walletId = wallet.value?.toString().orEmpty()
                if (walletId.isEmpty()) return@addOnSuccessListener stop("Your account isn't ready to pay yet.")
                val balance = wallets.child(walletId).child("Balance")
                balance.get().addOnFailureListener(::failed).addOnSuccessListener { snapshot ->
                    val before = snapshot.value?.toString()?.toDoubleOrNull() ?: 0.0
                    if (before < amount) {
                        return@addOnSuccessListener stop("You have ${Motion.money(before)}, which isn't enough.")
                    }
                    balance.setValue(Math.round((before - amount) * 100) / 100.0)
                        .addOnFailureListener(::failed)
                        .addOnSuccessListener {
                            db.getReference("history").child(tx.transactionNumber).setValue(tx)
                                .addOnSuccessListener { done(tx) }
                                .addOnFailureListener {
                                    // Nothing was recorded, so the money goes back.
                                    balance.setValue(before)
                                    failed(it)
                                }
                        }
                }
            }
    }

    private fun done(tx: PaymentTransaction) {
        val host = activity ?: return
        host.startActivity(ShowTransaction.intent(host, tx, justPaid = true))
        host.finish()
    }

    private fun failed(error: Exception) {
        Log.e("BillForm", "Payment failed", error)
        stop("The payment didn't go through. Nothing was taken.")
    }

    private fun stop(text: String) {
        busy(false)
        message?.say(text)
    }

    private fun busy(yes: Boolean) {
        button?.isEnabled = !yes
        if (yes) button?.text = "Paying…" else refresh()
    }
}
