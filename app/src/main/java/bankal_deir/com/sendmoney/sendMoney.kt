package bankal_deir.com.sendmoney

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.widget.doAfterTextChanged
import bankal_deir.com.R
import bankal_deir.com.Fatora.Data.PaymentTransaction
import bankal_deir.com.ShowTransaction.ShowTransaction
import bankal_deir.com.common.openSheet
import bankal_deir.com.common.Motion
import bankal_deir.com.common.acceptMoneyOnly
import bankal_deir.com.common.focusFrom
import bankal_deir.com.common.padForBarsAndKeyboard
import bankal_deir.com.common.setChosen
import bankal_deir.com.databinding.ActivitySendMoneyBinding
import bankal_deir.com.databinding.SheetConfirmSendBinding
import bankal_deir.com.home.MainPage
import bankal_deir.com.scanner.CustomCaptureActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class sendMoney : AppCompatActivity() {
    private lateinit var binding: ActivitySendMoneyBinding
    private lateinit var mAuth: FirebaseAuth
    private var selectedReason = ""
    private var ownWalletId = ""
    private var balance: Double? = null

    /** Who [account] belongs to, as far as we have looked it up. */
    private class Recipient(val account: String, val walletId: String, val name: String)

    private var recipient: Recipient? = null
    private val lookUpWhileTyping = Runnable { previewRecipient() }

    private val scanner = registerForActivityResult(ScanContract()) { result ->
        val code = result.contents ?: return@registerForActivityResult
        if (code.startsWith("ACC")) binding.edtAcountNumberWallet.setText(code)
        else showError("That isn't a Bank Al-Deir code.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        mAuth = FirebaseAuth.getInstance()
        binding = ActivitySendMoneyBinding.inflate(layoutInflater)
        hideSystemBars()
        setContentView(binding.root)

        padForBarsAndKeyboard(binding.root)

        setUpAmount()
        setUpRecipient()
        setUpReasons()
        loadBalance()

        binding.btnSendMoney.setOnClickListener { review() }
        binding.imageView8.setOnClickListener { goBack() }

        if (savedInstanceState == null) {
            intent.getStringExtra("account_number")?.let { binding.edtAcountNumberWallet.setText(it) }
        }
    }

    private fun goBack() {
        // Opened from a notification or scan with nothing underneath: land on Home.
        if (isTaskRoot) startActivity(Intent(this, MainPage::class.java))
        finish()
    }

    // ── Amount ───────────────────────────────────────────────────────────────

    private fun amount(): Double = binding.edtAmount.text.toString().toDoubleOrNull() ?: 0.0

    private fun setUpAmount() {
        binding.edtAmount.acceptMoneyOnly()
        binding.edtAmount.focusFrom(binding.amountPlaque, this)
        binding.edtAmount.doAfterTextChanged { refresh() }

        listOf(10.0, 50.0, 100.0, null).forEachIndexed { i, preset ->
            val pill = pill(if (preset == null) "All" else "$${preset.toInt()}") {
                val value = preset ?: balance ?: return@pill
                val text = if (value % 1.0 == 0.0) value.toLong().toString()
                else String.format(Locale.US, "%.2f", value)
                binding.edtAmount.setText(text)
                binding.edtAmount.setSelection(binding.edtAmount.text.length)
            }
            binding.quickAmounts.addView(
                pill,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (i > 0) marginStart = dp(8)
                }
            )
        }
    }

    /** Keeps the button and the balance line in step with what has been typed. */
    private fun refresh() {
        hideError()
        val amount = amount()
        binding.btnSendMoney.text = if (amount > 0) "Review ${Motion.money(amount)}" else "Review"
        val tooMuch = balance.let { it != null && amount > it }
        binding.txtBalanceNote.text = if (tooMuch) "available, not enough" else "available"
        val tone = ContextCompat.getColor(this, if (tooMuch) R.color.enamel_brass_light else R.color.porcelain_dim)
        binding.txtBalance.setTextColor(tone)
        binding.txtBalanceNote.setTextColor(tone)
    }

    // ── Recipient ────────────────────────────────────────────────────────────

    private fun typedAccount() = binding.edtAcountNumberWallet.text.toString().trim()

    private fun setUpRecipient() {
        binding.btnScan.setOnClickListener {
            scanner.launch(
                ScanOptions()
                    .setPrompt("Scan their code")
                    .setOrientationLocked(true)
                    .setBeepEnabled(false)
                    .setCaptureActivity(CustomCaptureActivity::class.java)
            )
        }
        binding.edtAcountNumberWallet.doAfterTextChanged {
            hideError()
            if (recipient?.account != typedAccount()) {
                recipient = null
                binding.recipientRow.visibility = View.GONE
            }
            binding.root.removeCallbacks(lookUpWhileTyping)
            if (typedAccount().length >= MIN_ACCOUNT_LENGTH) {
                binding.root.postDelayed(lookUpWhileTyping, 450)
            }
        }
    }

    private fun previewRecipient() {
        val account = typedAccount()
        if (recipient?.account == account) return
        queryRecipient(account) { found, _ ->
            if (found != null && account == typedAccount()) showRecipient(found)
        }
    }

    private fun showRecipient(found: Recipient) {
        recipient = found
        binding.recipientName.text = found.name
        binding.recipientInitials.text =
            found.name.split(" ").filter { it.isNotEmpty() }.take(2).joinToString("") { it.take(1) }
        Motion.reveal(binding.recipientRow)
    }

    /** Looks an account up by number. The flag says whether the lookup itself failed. */
    private fun queryRecipient(account: String, onResult: (Recipient?, Boolean) -> Unit) {
        FirebaseDatabase.getInstance().getReference("users")
            .orderByChild("accountNumber").equalTo(account).get()
            .addOnSuccessListener { snapshot ->
                if (isDestroyed) return@addOnSuccessListener
                onResult(snapshot.children.firstNotNullOfOrNull { recipientFrom(it, account) }, false)
            }
            .addOnFailureListener { if (!isDestroyed) onResult(null, true) }
    }

    private fun findRecipient(account: String, onResult: (Recipient?) -> Unit) {
        queryRecipient(account) { found, _ ->
            if (found != null) onResult(found) else findRecipientManually(account, onResult)
        }
    }

    /** Fallback for account numbers stored with stray spaces, or when the query is refused. */
    private fun findRecipientManually(account: String, onResult: (Recipient?) -> Unit) {
        FirebaseDatabase.getInstance().getReference("users")
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    if (isDestroyed) return
                    onResult(
                        snapshot.children
                            .filter { it.child("accountNumber").value?.toString()?.trim() == account }
                            .firstNotNullOfOrNull { recipientFrom(it, account) }
                    )
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.e("SendMoney", "Recipient search refused: ${error.message}")
                    if (!isDestroyed) onResult(null)
                }
            })
    }

    /** Shows "Sara K.", enough to recognise the right person without giving out a full name. */
    private fun recipientFrom(user: DataSnapshot, account: String): Recipient? {
        val walletId = user.child("walletId").value?.toString().orEmpty()
        if (walletId.isEmpty()) return null
        val first = user.child("firstName").value?.toString().orEmpty().trim()
        val last = user.child("lastName").value?.toString().orEmpty().trim()
        val name = listOf(first, if (last.isEmpty()) "" else "${last.take(1)}.")
            .filter { it.isNotEmpty() }.joinToString(" ")
        return Recipient(account, walletId, name.ifEmpty { "Bank Al-Deir account" })
    }

    // ── Reason ───────────────────────────────────────────────────────────────

    private fun setUpReasons() {
        val pills = mutableListOf<TextView>()
        listOf(
            "Personal expenses", "Family and friends expenses", "Tuition fees", "Individual", "Other"
        ).forEach { reason ->
            val pill = pill(reason) {
                // Tapping the chosen one again clears it: the reason is optional.
                selectedReason = if (selectedReason == reason) "" else reason
                pills.forEach { it.setChosen(it.text == selectedReason) }
            }
            pills += pill
            binding.reasonChips.addView(pill)
        }
    }

    private fun pill(label: String, onClick: () -> Unit): TextView =
        TextView(ContextThemeWrapper(this, R.style.ChoicePill), null, 0, R.style.ChoicePill).apply {
            text = label
            gravity = Gravity.CENTER
            setOnClickListener { onClick() }
        }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    // ── Review and send ──────────────────────────────────────────────────────

    private fun review() {
        val account = typedAccount()
        val amount = amount()
        val available = balance
        when {
            amount <= 0 -> return refuse("Enter an amount to send.", binding.amountRow)
            available != null && amount > available ->
                return refuse("That's more than your balance.", binding.amountRow)
            account.isEmpty() -> return refuse("Enter the account you're sending to.", binding.recipientField)
        }
        recipient?.takeIf { it.account == account }?.let { return openConfirm(it, amount) }

        setChecking(true)
        findRecipient(account) { found ->
            setChecking(false)
            if (found == null) {
                refuse("No account with that number.", binding.recipientField)
            } else {
                showRecipient(found)
                openConfirm(found, amount)
            }
        }
    }

    private fun setChecking(checking: Boolean) {
        binding.btnSendMoney.isEnabled = !checking
        if (checking) binding.btnSendMoney.text = "Checking account…" else refresh()
    }

    private fun openConfirm(to: Recipient, amount: Double) {
        if (to.walletId == ownWalletId) {
            refuse("That's your own account.", binding.recipientField)
            return
        }
        WindowCompat.getInsetsController(window, binding.root).hide(WindowInsetsCompat.Type.ime())

        val note = binding.edtNotes.text.toString().trim()
        val view = SheetConfirmSendBinding.inflate(layoutInflater)
        val sheet = openSheet(view.root)
        view.confirmAmount.text = Motion.money(amount)
        view.confirmName.text = "to ${to.name}"
        view.confirmAccount.text = to.account
        view.confirmReason.text = selectedReason
        view.confirmReasonRow.visibility = if (selectedReason.isEmpty()) View.GONE else View.VISIBLE
        view.confirmNote.text = note
        view.confirmNoteRow.visibility = if (note.isEmpty()) View.GONE else View.VISIBLE
        view.confirmLeft.text = balance?.let { Motion.money(it - amount) }.orEmpty()
        view.confirmLeftRow.visibility = if (balance == null) View.GONE else View.VISIBLE
        view.btnConfirmSend.text = "Send ${Motion.money(amount)}"
        view.btnConfirmBack.setOnClickListener { sheet.dismiss() }

        fun sending(busy: Boolean) {
            sheet.setCancelable(!busy)
            view.btnConfirmSend.isEnabled = !busy
            view.btnConfirmBack.isEnabled = !busy
            view.btnConfirmSend.text = if (busy) "Sending…" else "Try again"
        }

        view.btnConfirmSend.setOnClickListener {
            view.confirmError.visibility = View.GONE
            sending(true)
            withOwnWallet { ownId ->
                val fail = { message: String ->
                    sending(false)
                    view.confirmError.text = message
                    view.confirmError.visibility = View.VISIBLE
                    Motion.shake(view.confirmError)
                }
                when (ownId) {
                    null -> fail("Your wallet couldn't be reached. Nothing was sent.")
                    to.walletId -> fail("That's your own account.")
                    else -> transferMoney(ownId, to.walletId, amount, selectedReason, note, fail) { number, date ->
                        sheet.dismiss()
                        startActivity(
                            ShowTransaction.intent(
                                this,
                                PaymentTransaction(
                                    transactionNumber = number, senderUserId = mAuth.uid.orEmpty(),
                                    senderWalletID = ownId, receiverWalletID = to.walletId,
                                    amount = amount, date = date, transactionType = "SYP",
                                    reason = selectedReason, notes = note
                                ),
                                justPaid = true
                            )
                        )
                        finish()
                    }
                }
            }
        }
    }

    private fun refuse(message: String, field: View) {
        showError(message)
        Motion.shake(field)
    }

    private fun showError(message: String) {
        binding.txtSendError.text = message
        Motion.reveal(binding.txtSendError)
    }

    private fun hideError() {
        binding.txtSendError.visibility = View.GONE
    }

    // ── Data ─────────────────────────────────────────────────────────────────

    /** Passes null when the user's own wallet id can't be read. */
    private fun withOwnWallet(onReady: (String?) -> Unit) {
        if (ownWalletId.isNotEmpty()) return onReady(ownWalletId)
        val uid = mAuth.uid ?: return onReady(null)
        FirebaseDatabase.getInstance().getReference("users").child(uid).child("walletId").get()
            .addOnSuccessListener {
                ownWalletId = it.value?.toString().orEmpty()
                if (!isDestroyed) onReady(ownWalletId.ifEmpty { null })
            }
            .addOnFailureListener { if (!isDestroyed) onReady(null) }
    }

    private fun loadBalance() = withOwnWallet { walletId ->
        if (walletId == null) return@withOwnWallet
        FirebaseDatabase.getInstance().getReference("wallets").child(walletId).child("Balance").get()
            .addOnSuccessListener {
                val value = it.value?.toString()?.toDoubleOrNull() ?: 0.0
                balance = value
                Motion.rollMoney(binding.txtBalance, value)
                refresh()
            }
    }

    private fun transferMoney(
        senderWalletID: String,
        receiverWalletID: String,
        amount: Double,
        reason: String,
        notes: String,
        onFailed: (String) -> Unit,
        onSent: (String, String) -> Unit
    ) {
        val wallets = FirebaseDatabase.getInstance().getReference("wallets")
        val unreachable = "Couldn't reach the bank. Nothing was sent."
        wallets.child(senderWalletID).child("Balance").get().addOnSuccessListener { sender ->
            val senderBalance = sender.value?.toString()?.toDoubleOrNull() ?: 0.0
            if (senderBalance < amount) {
                onFailed("That's more than your balance.")
                return@addOnSuccessListener
            }
            wallets.child(receiverWalletID).child("Balance").get().addOnSuccessListener { receiver ->
                val receiverBalance = receiver.value?.toString()?.toDoubleOrNull() ?: 0.0
                val updateBalances = hashMapOf<String, Any>(
                    "$senderWalletID/Balance" to cents(senderBalance - amount),
                    "$receiverWalletID/Balance" to cents(receiverBalance + amount)
                )
                wallets.updateChildren(updateBalances).addOnSuccessListener {
                    val date = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()).format(Date())
                    val number = saveTransactionHistory(senderWalletID, receiverWalletID, amount, reason, notes, date)
                    onSent(number, date)
                }.addOnFailureListener { onFailed("The transfer was refused. Nothing was sent.") }
            }.addOnFailureListener { onFailed(unreachable) }
        }.addOnFailureListener { onFailed(unreachable) }
    }

    private fun cents(value: Double) = Math.round(value * 100) / 100.0

    private fun saveTransactionHistory(
        senderWalletID: String, receiverWalletID: String, amount: Double,
        reason: String, notes: String, date: String
    ): String {
        val transactionNumber = "SYP" + System.currentTimeMillis() + (1000..9999).random()
        val transactionData = mapOf(
            "transactionNumber" to transactionNumber,
            "senderWalletID" to senderWalletID,
            "receiverWalletID" to receiverWalletID,
            "amount" to amount,
            "date" to date,
            "senderUserId" to mAuth.currentUser?.uid,
            "transactionType" to "SYP",
            "reason" to reason,
            "notes" to notes
        )
        FirebaseDatabase.getInstance().getReference("history").child(transactionNumber)
            .setValue(transactionData)
            .addOnFailureListener {
                Log.e("SendMoney", "History not saved: ${it.message}")
                Toast.makeText(applicationContext, "Sent, but it may be missing from History.", Toast.LENGTH_LONG).show()
            }
        return transactionNumber
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        windowInsetsController.apply {
            hide(WindowInsetsCompat.Type.navigationBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private companion object {
        const val MIN_ACCOUNT_LENGTH = 8
    }
}
