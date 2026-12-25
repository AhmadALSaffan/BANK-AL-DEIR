package bankal_deir.com.ShowTransaction

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.widget.ImageViewCompat
import bankal_deir.com.Fatora.Data.PaymentTransaction
import bankal_deir.com.R
import bankal_deir.com.common.Motion
import bankal_deir.com.common.copyWithTick
import bankal_deir.com.databinding.ActivityShowTransactionBinding
import bankal_deir.com.databinding.ItemReceiptRowBinding
import bankal_deir.com.transactions.Direction
import bankal_deir.com.transactions.TransactionDates
import bankal_deir.com.transactions.kind
import bankal_deir.com.transactions.signedAmount

/** One payment as a paper receipt. Straight after paying it doubles as the confirmation. */
class ShowTransaction : AppCompatActivity() {
    private lateinit var binding: ActivityShowTransactionBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityShowTransactionBinding.inflate(layoutInflater)
        hideSystemBars()
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        val tx = IntentCompat.getSerializableExtra(intent, TRANSACTION, PaymentTransaction::class.java)
            ?: return finish()
        val justPaid = intent.getBooleanExtra(JUST_PAID, false)
        val kind = tx.kind()
        val rows = details(tx)

        binding.typeTransactionTxt.text = kind.label
        binding.typeIcon.setImageResource(kind.icon)
        if (kind.icon != R.drawable.google_pay) {
            ImageViewCompat.setImageTintList(
                binding.typeIcon,
                ColorStateList.valueOf(ContextCompat.getColor(this, R.color.enamel_brass_light))
            )
        }
        binding.txtAmount.text = tx.signedAmount()
        binding.DateShow.text = TransactionDates.long(tx)
        binding.transactionNShow.text = tx.transactionNumber.chunked(4).joinToString(" ")
        rows.forEach { (label, value) ->
            ItemReceiptRowBinding.inflate(layoutInflater, binding.detailsList, true).apply {
                rowLabel.text = label
                rowValue.text = value
            }
        }

        binding.CopyTransaction.setOnClickListener {
            copyWithTick("Transaction number", tx.transactionNumber, binding.CopyTransaction)
        }
        binding.btnShareReceipt.setOnClickListener { share(tx, rows) }
        binding.btnBackShow.setOnClickListener { finish() }
        binding.btnDoneReceipt.setOnClickListener { finish() }
        if (justPaid) {
            binding.receiptTitle.text = when {
                kind.direction == Direction.OWN -> "Money moved"
                tx.transactionType == "SYP" -> "Money sent"
                else -> "Payment done"
            }
            binding.btnDoneReceipt.visibility = View.VISIBLE
        }
        if (savedInstanceState == null) print(justPaid)
    }

    /** Only what this payment really recorded; nothing is shown empty. */
    private fun details(tx: PaymentTransaction): List<Pair<String, String>> {
        val own = when (tx.transactionNumber.take(3)) {
            "PLP" -> listOf("From" to "Google Pay", "To" to "Your account")
            "TRF" -> listOf("Moved" to "Between your own cards")
            else -> emptyList()
        }
        val speed = when (tx.passportType) {
            "fast" -> "Fast, 1 to 3 days"
            "slow" -> "Standard, 10 to 15 days"
            else -> ""
        }
        val recorded = listOf(
            "Network" to tx.provider,
            "Mobile number" to tx.mobileNumber,
            "Company" to tx.company,
            "Bill number" to tx.billNumber,
            "University" to tx.university,
            "Student number" to tx.studentNumber,
            "Processing" to speed,
            "ID number" to tx.idNumber,
            "Order number" to tx.orderNumber,
            "Reference number" to tx.referenceNumber,
            "Reason" to tx.reason,
            "Note" to tx.notes
        )
        return (own + recorded).filter { it.second.isNotBlank() }
    }

    private fun share(tx: PaymentTransaction, rows: List<Pair<String, String>>) {
        val text = buildString {
            appendLine("Bank Al-Deir receipt")
            appendLine("${tx.kind().label}: ${tx.signedAmount()}")
            appendLine(TransactionDates.long(tx))
            rows.forEach { (label, value) -> appendLine("$label: $value") }
            append("Transaction number: ${tx.transactionNumber}")
        }
        startActivity(
            Intent.createChooser(
                Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text),
                "Share receipt"
            )
        )
    }

    /** The ticket feeds out from under the top bar, then its lines settle in. */
    private fun print(justPaid: Boolean) {
        val ticket = binding.ticket
        val dp = resources.displayMetrics.density
        ticket.alpha = 0f
        ticket.translationY = -56 * dp
        ticket.pivotY = 0f
        ticket.scaleY = 0.92f
        ticket.animate().alpha(1f).translationY(0f).scaleY(1f)
            .setStartDelay(60).setDuration(520).setInterpolator(Motion.EMPHASIZED).start()
        for (i in 0 until binding.detailsList.childCount) {
            Motion.rise(binding.detailsList.getChildAt(i), 220L + minOf(i, 7) * 45L, 10f)
        }
        if (!justPaid) return
        // Paid: the emblem lands with a small stamp the hand can feel.
        binding.typeIcon.apply {
            scaleX = 1.7f
            scaleY = 1.7f
            alpha = 0f
            animate().scaleX(1f).scaleY(1f).alpha(1f)
                .setStartDelay(420).setDuration(300).setInterpolator(Motion.EMPHASIZED)
                .withEndAction {
                    performHapticFeedback(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM
                        else HapticFeedbackConstants.VIRTUAL_KEY
                    )
                }.start()
        }
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.navigationBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    companion object {
        private const val TRANSACTION = "transaction"
        private const val JUST_PAID = "justPaid"

        fun intent(context: Context, tx: PaymentTransaction, justPaid: Boolean = false): Intent =
            Intent(context, ShowTransaction::class.java)
                .putExtra(TRANSACTION, tx)
                .putExtra(JUST_PAID, justPaid)
    }
}
