package bankal_deir.com.AmountTopUp

import android.app.Dialog
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.Window
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.widget.doAfterTextChanged
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import bankal_deir.com.Fatora.Data.PaymentTransaction
import bankal_deir.com.R
import bankal_deir.com.ShowTransaction.ShowTransaction
import bankal_deir.com.common.Motion
import bankal_deir.com.common.acceptMoneyOnly
import bankal_deir.com.common.focusFrom
import bankal_deir.com.common.money
import bankal_deir.com.common.padForBarsAndKeyboard
import bankal_deir.com.common.say
import bankal_deir.com.common.setChosen
import bankal_deir.com.databinding.ActivityAmountBinding
import com.braintreepayments.api.BraintreeClient
import com.braintreepayments.api.ClientTokenCallback
import com.braintreepayments.api.ClientTokenProvider
import com.braintreepayments.api.GooglePayClient
import com.braintreepayments.api.GooglePayListener
import com.braintreepayments.api.GooglePayRequest
import com.braintreepayments.api.PaymentMethodNonce
import com.braintreepayments.api.UserCanceledException
import com.google.android.gms.wallet.TransactionInfo
import com.google.android.gms.wallet.WalletConstants
import com.google.android.gms.wallet.button.ButtonConstants
import com.google.android.gms.wallet.button.ButtonOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Adds money with Google Pay. The page opens straight away and asks the payment server for
 * permission in the background; if the server is down it says so before anyone types a card.
 */
class AmountActivity : AppCompatActivity(), GooglePayListener {
    private lateinit var binding: ActivityAmountBinding
    private lateinit var googlePay: GooglePayClient
    private lateinit var progress: Dialog
    private val uid = FirebaseAuth.getInstance().uid.orEmpty()
    private var walletId = ""
    private var balance: Double? = null
    private var pendingAmount = 0.0

    @Volatile
    private var token: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityAmountBinding.inflate(layoutInflater)
        hideSystemBars()
        setContentView(binding.root)
        padForBarsAndKeyboard(binding.root)
        // Google Pay can outlive this screen; what was being paid must survive with it.
        pendingAmount = savedInstanceState?.getDouble(PENDING) ?: 0.0

        progress = Dialog(this).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setCancelable(false)
            setContentView(R.layout.progress)
            window?.setBackgroundDrawable(Color.TRANSPARENT.toDrawable())
        }

        setUpAmount()
        drawGooglePayButton()
        // Must exist before the screen resumes: it registers for Google Pay's answer.
        val client = BraintreeClient(applicationContext, object : ClientTokenProvider {
            override fun getClientToken(callback: ClientTokenCallback) {
                token?.let { return callback.onSuccess(it) }
                Thread {
                    runCatching { PaymentService.clientToken(applicationContext) }
                        .onSuccess { token = it; callback.onSuccess(it) }
                        .onFailure { callback.onFailure(Exception(it)) }
                }.start()
            }
        })
        googlePay = GooglePayClient(this, client)
        googlePay.setListener(this)

        binding.btnBack.setOnClickListener { finish() }
        binding.btnRetry.setOnClickListener { connect() }
        binding.btnGooglePay.setOnClickListener { pay() }
        loadWallet()
        connect()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putDouble(PENDING, pendingAmount)
    }

    override fun onDestroy() {
        progress.dismiss()
        super.onDestroy()
    }

    // ── Amount ───────────────────────────────────────────────────────────────

    private fun setUpAmount() {
        val pills = mapOf(
            binding.chip10 to 10, binding.chip25 to 25, binding.chip50 to 50, binding.chip100 to 100
        )
        binding.etAmount.acceptMoneyOnly()
        binding.etAmount.focusFrom(binding.amountPlaque, this)
        binding.etAmount.doAfterTextChanged {
            binding.amountError.say(null)
            pills.forEach { (pill, value) -> pill.setChosen(binding.etAmount.money() == value.toDouble()) }
            showAfter()
        }
        pills.forEach { (pill, value) ->
            pill.setOnClickListener {
                binding.etAmount.setText(value.toString())
                binding.etAmount.setSelection(binding.etAmount.text.length)
            }
        }
        showAfter()
    }

    private fun showAfter() {
        val amount = binding.etAmount.money()
        val now = balance
        binding.tvAfter.text = when {
            amount <= 0 -> "How much would you like to add?"
            now == null -> " "
            else -> "You'll have ${Motion.money(now + amount)}"
        }
    }

    private fun loadWallet() {
        if (uid.isEmpty()) return
        val db = FirebaseDatabase.getInstance()
        db.getReference("users").child(uid).child("walletId").get().addOnSuccessListener { wallet ->
            walletId = wallet.value?.toString().orEmpty()
            if (walletId.isEmpty()) return@addOnSuccessListener
            db.getReference("wallets").child(walletId).child("Balance").get().addOnSuccessListener {
                val value = it.value?.toString()?.toDoubleOrNull() ?: 0.0
                balance = value
                Motion.rollMoney(binding.tvCurrentBalance, value)
                showAfter()
            }
        }
    }

    // ── Payment server ───────────────────────────────────────────────────────

    /** Asks for a token now, so an outage shows up before the amount is typed, not after. */
    private fun connect() {
        binding.payStatus.visibility = View.GONE
        binding.btnGooglePay.isEnabled = true
        binding.btnGooglePay.alpha = 1f
        Thread {
            val answer = runCatching { PaymentService.clientToken(applicationContext) }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                answer.onSuccess { token = it }.onFailure {
                    Log.e("AddMoney", "Payment server unavailable", it)
                    unavailable()
                }
            }
        }.start()
    }

    private fun unavailable() {
        binding.payStatusText.text = "Adding money isn't available right now."
        Motion.reveal(binding.payStatus)
        binding.btnGooglePay.isEnabled = false
        binding.btnGooglePay.alpha = 0.4f
    }

    // Google's own drawing of the button. The payment methods here only affect its looks.
    private fun drawGooglePayButton() {
        val methods = JSONArray().put(
            JSONObject().put("type", "CARD").put(
                "parameters",
                JSONObject()
                    .put("allowedAuthMethods", JSONArray(listOf("PAN_ONLY", "CRYPTOGRAM_3DS")))
                    .put("allowedCardNetworks", JSONArray(listOf("VISA", "MASTERCARD", "AMEX", "DISCOVER")))
            )
        )
        binding.btnGooglePay.initialize(
            ButtonOptions.newBuilder()
                .setButtonTheme(ButtonConstants.ButtonTheme.DARK)
                .setButtonType(ButtonConstants.ButtonType.PAY)
                .setCornerRadius((14 * resources.displayMetrics.density).toInt())
                .setAllowedPaymentMethods(methods.toString())
                .build()
        )
    }

    private fun pay() {
        val amount = binding.etAmount.money()
        if (amount <= 0) return binding.amountError.say("Enter an amount to add.", binding.amountPlaque)
        if (walletId.isEmpty()) return binding.amountError.say("Your account is still loading. Try again in a moment.")
        pendingAmount = amount
        busy(true)
        googlePay.requestPayment(this, GooglePayRequest().apply {
            transactionInfo = TransactionInfo.newBuilder()
                .setTotalPrice(String.format(Locale.US, "%.2f", amount))
                .setTotalPriceStatus(WalletConstants.TOTAL_PRICE_STATUS_FINAL)
                .setCurrencyCode("USD")
                .build()
            isBillingAddressRequired = true
            googleMerchantName = "BANK AL DEIR"
            environment = "TEST"
        })
    }

    override fun onGooglePaySuccess(paymentMethodNonce: PaymentMethodNonce) {
        val amount = pendingAmount
        if (amount <= 0) return stop("That payment was interrupted. Nothing was taken.")
        busy(true)
        Thread {
            val problem = PaymentService.charge(paymentMethodNonce.string, amount)
            if (problem == null) credit(amount)
            runOnUiThread {
                if (problem == null) return@runOnUiThread finishWithReceipt(amount)
                Log.e("AddMoney", "Charge failed: $problem")
                if (!isDestroyed) stop("The payment didn't go through.")
            }
        }.start()
    }

    override fun onGooglePayFailure(error: Exception) {
        if (error is UserCanceledException) return stop(null)
        Log.e("AddMoney", "Google Pay failed", error)
        stop("Google Pay couldn't start on this phone.")
    }

    /**
     * Only ever called after the charge went through. The wallet is looked up again here
     * because the screen may have been rebuilt while Google Pay was open.
     */
    private fun credit(amount: Double) {
        FirebaseDatabase.getInstance().getReference("users").child(uid).child("walletId").get()
            .addOnCompleteListener { lookup ->
                val found = if (lookup.isSuccessful) lookup.result?.value?.toString() else null
                WorkManager.getInstance(applicationContext).enqueue(
                    OneTimeWorkRequestBuilder<UpdateWalletWorker>()
                        .setInputData(
                            Data.Builder().putDouble("amount", amount)
                                .putString("walletId", found ?: walletId).build()
                        )
                        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
                        .build()
                )
            }
    }

    private fun finishWithReceipt(amount: Double) {
        val date = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()).format(Date())
        val record = transactions.createTopUpTransaction(uid, amount, date)
        FirebaseDatabase.getInstance().getReference("history").child(record.transactionNumber).setValue(record)
        startActivity(
            ShowTransaction.intent(
                this,
                PaymentTransaction(
                    transactionNumber = record.transactionNumber,
                    senderUserId = uid,
                    receiverWalletID = uid,
                    amount = amount,
                    date = date,
                    transactionType = "PLP"
                ),
                justPaid = true
            )
        )
        finish()
    }

    private fun stop(message: String?) {
        busy(false)
        binding.amountError.say(message)
    }

    private fun busy(yes: Boolean) {
        binding.btnGooglePay.isEnabled = !yes
        if (yes && !isFinishing) progress.show() else progress.dismiss()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.navigationBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private companion object {
        const val PENDING = "pendingAmount"
    }
}
