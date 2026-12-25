package bankal_deir.com.Signup

import android.os.Bundle
import android.os.CountDownTimer
import android.os.SystemClock
import android.util.Log
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.widget.doAfterTextChanged
import bankal_deir.com.Login.openAfterSignIn
import bankal_deir.com.Login.signInProblem
import bankal_deir.com.SendMail
import bankal_deir.com.common.padForBarsAndKeyboard
import bankal_deir.com.common.say
import bankal_deir.com.databinding.ActivityOtpPageBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import java.security.SecureRandom
import java.util.UUID

/** Confirms the email with a code, then opens the account. */
class OTP_Page : AppCompatActivity() {
    private lateinit var binding: ActivityOtpPageBinding
    private var code = ""
    private var sentAt = 0L
    private var countdown: CountDownTimer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityOtpPageBinding.inflate(layoutInflater)
        hideSystemBars()
        setContentView(binding.root)
        padForBarsAndKeyboard(binding.root)

        binding.codeBody.text = "We emailed 6 digits to \u2066${extra("email")}\u2069."
        binding.btnBack.setOnClickListener { finish() }
        binding.codeField.doAfterTextChanged { if (!it.isNullOrEmpty()) binding.codeError.say(null) }
        binding.codeField.onComplete = { confirm() }
        binding.btnConfirm.setOnClickListener { confirm() }
        binding.btnResend.setOnClickListener { sendCode() }
        binding.codeField.requestFocus()
        sendCode()
    }

    private fun extra(name: String) = intent.getStringExtra(name).orEmpty()

    // ── The code ─────────────────────────────────────────────────────────────

    private fun sendCode() {
        code = (100000 + SecureRandom().nextInt(900000)).toString()
        sentAt = SystemClock.elapsedRealtime()
        binding.codeField.text = null
        SendMail(
            "bank.al.deir.sup@gmail.com",
            "pgeh xdyv cycc boyg",
            extra("email"),
            "Your Bank Al-Deir code",
            codeEmail(code)
        ).execute()

        countdown?.cancel()
        binding.btnResend.isEnabled = false
        countdown = object : CountDownTimer(60_000, 1000) {
            override fun onTick(left: Long) {
                binding.btnResend.text = "Send a new code in ${left / 1000 + 1}"
            }

            override fun onFinish() {
                binding.btnResend.text = "Send a new code"
                binding.btnResend.isEnabled = true
            }
        }.start()
    }

    private fun confirm() {
        if (!binding.btnConfirm.isEnabled) return
        val typed = binding.codeField.text.toString()
        when {
            typed.length < 6 -> binding.codeError.say("Type all 6 digits.", binding.codeField)
            SystemClock.elapsedRealtime() - sentAt > CODE_LIFE -> {
                binding.codeField.text = null
                binding.codeError.say("That code has expired. Send a new one.", binding.codeField)
            }
            typed != code -> {
                binding.codeField.text = null
                binding.codeError.say("That isn't the code. Try again.", binding.codeField)
            }
            else -> openAccount()
        }
    }

    // ── The account ──────────────────────────────────────────────────────────

    private fun openAccount() {
        busy(true)
        FirebaseAuth.getInstance().createUserWithEmailAndPassword(extra("email"), extra("password"))
            .addOnFailureListener(::failed)
            .addOnSuccessListener { result ->
                val uid = result.user?.uid ?: return@addOnSuccessListener failed("That didn't work. Try again.")
                val walletId = "WAL" + UUID.randomUUID().toString().replace("-", "").take(12)
                val account = mapOf(
                    "userId" to uid,
                    "iban" to "SYR${System.currentTimeMillis()}${uid.take(5)}",
                    "accountNumber" to "ACC" + (1000000000..9999999999).random(),
                    "firstName" to extra("firstName"),
                    "lastName" to extra("lastName"),
                    "phoneNumber" to extra("phoneNumber"),
                    "email" to extra("email"),
                    "walletId" to walletId
                )
                val wallet = mapOf("userId" to uid, "walletNumber" to walletId, "Balance" to 0)
                val db = FirebaseDatabase.getInstance().reference
                db.child("wallets").child(walletId).setValue(wallet).addOnFailureListener(::failed)
                    .addOnSuccessListener {
                        db.child("users").child(uid).setValue(account).addOnFailureListener(::failed)
                            .addOnSuccessListener { openAfterSignIn(onFailed = ::failed) }
                    }
            }
    }

    private fun failed(error: Exception) {
        Log.e("SignUp", "Account was not opened", error)
        failed(signInProblem(error))
    }

    private fun failed(message: String) {
        if (isDestroyed) return
        busy(false)
        binding.codeError.say(message)
    }

    private fun busy(yes: Boolean) {
        binding.btnConfirm.isEnabled = !yes
        binding.btnConfirm.text = if (yes) "Opening your account…" else "Confirm"
    }

    override fun onDestroy() {
        countdown?.cancel()
        super.onDestroy()
    }

    private fun codeEmail(code: String) = """
<!DOCTYPE html>
<html lang="en">
<head><meta charset="UTF-8"/><meta name="viewport" content="width=device-width, initial-scale=1.0"/></head>
<body style="margin:0;padding:0;background-color:#F1E7D2;font-family:'Roboto Condensed','Arial Narrow',Arial,sans-serif;color:#201512;">
  <table width="100%" cellpadding="0" cellspacing="0" style="padding:32px 12px;">
    <tr><td align="center">
      <table width="100%" cellpadding="0" cellspacing="0" style="max-width:480px;background-color:#FBF3E2;border:2px solid #201512;border-radius:18px;overflow:hidden;">
        <tr><td style="background-color:#7A1B2B;padding:22px 28px;font-size:22px;font-weight:bold;color:#FBF3E2;">Bank Al-Deir</td></tr>
        <tr><td style="padding:28px 28px 8px;font-size:18px;line-height:1.5;">Type this code in the app to open your account.</td></tr>
        <tr><td align="center" style="padding:16px 28px;font-size:46px;font-weight:bold;letter-spacing:8px;color:#7A1B2B;">$code</td></tr>
        <tr><td style="padding:8px 28px 28px;font-size:15px;line-height:1.5;color:#6B5A4C;">It works for 10 minutes. Nobody from the bank will ever ask you for it. If you didn't ask for a code, ignore this email.</td></tr>
      </table>
      <p style="font-size:13px;color:#6B5A4C;">Bank Al-Deir, Deir Ez-Zor, Syria</p>
    </td></tr>
  </table>
</body>
</html>
""".trimIndent()

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.navigationBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private companion object {
        const val CODE_LIFE = 10 * 60 * 1000L
    }
}
