package bankal_deir.com.Login

import android.os.Bundle
import android.os.CountDownTimer
import android.util.Log
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.widget.doAfterTextChanged
import bankal_deir.com.common.padForBarsAndKeyboard
import bankal_deir.com.common.say
import bankal_deir.com.databinding.ActivityVerifyPhoneNumberBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthProvider

class VerifyPhoneNumber : AppCompatActivity() {
    private lateinit var binding: ActivityVerifyPhoneNumberBinding
    private var phone = ""
    private var countdown: CountDownTimer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityVerifyPhoneNumberBinding.inflate(layoutInflater)
        hideSystemBars()
        setContentView(binding.root)
        padForBarsAndKeyboard(binding.root)

        phone = intent.getStringExtra("phoneNumber").orEmpty()
        binding.codeBody.text = "We texted 6 digits to \u2066$phone\u2069."
        binding.btnBack.setOnClickListener { finish() }
        binding.codeField.doAfterTextChanged { if (!it.isNullOrEmpty()) binding.codeError.say(null) }
        binding.codeField.onComplete = { confirm() }
        binding.btnConfirm.setOnClickListener { confirm() }
        binding.btnResend.setOnClickListener { sendAgain() }
        binding.codeField.requestFocus()
        waitToResend()
    }

    private fun confirm() {
        val code = binding.codeField.text.toString()
        val id = PhoneSignIn.verificationId
        when {
            code.length < 6 -> return binding.codeError.say("Type all 6 digits.", binding.codeField)
            id == null -> return binding.codeError.say("That code has expired. Send a new one.")
        }
        signIn(PhoneAuthProvider.getCredential(id!!, code))
    }

    private fun signIn(credential: PhoneAuthCredential) {
        if (!binding.btnConfirm.isEnabled) return
        busy(true)
        FirebaseAuth.getInstance().signInWithCredential(credential)
            .addOnSuccessListener { openAfterSignIn(phone, ::failed) }
            .addOnFailureListener {
                Log.w("VerifyPhone", "Code refused", it)
                binding.codeField.text = null
                failed(
                    if (it is FirebaseAuthInvalidCredentialsException) "That isn't the code. Try again."
                    else signInProblem(it)
                )
            }
    }

    private fun sendAgain() {
        binding.btnResend.isEnabled = false
        PhoneSignIn.textCode(
            this, phone, again = true,
            onSent = { waitToResend() },
            onRecognised = ::signIn,
            onFailed = {
                binding.btnResend.isEnabled = true
                failed(it)
            }
        )
    }

    /** A new code can be asked for once a minute. */
    private fun waitToResend() {
        countdown?.cancel()
        binding.btnResend.isEnabled = false
        countdown = object : CountDownTimer(PhoneSignIn.WAIT_SECONDS * 1000, 1000) {
            override fun onTick(left: Long) {
                binding.btnResend.text = "Send a new code in ${left / 1000 + 1}"
            }

            override fun onFinish() {
                binding.btnResend.text = "Send a new code"
                binding.btnResend.isEnabled = true
            }
        }.start()
    }

    private fun failed(message: String) {
        if (isDestroyed) return
        busy(false)
        binding.codeError.say(message, binding.codeField)
    }

    private fun busy(yes: Boolean) {
        binding.btnConfirm.isEnabled = !yes
        binding.btnConfirm.text = if (yes) "Checking…" else "Confirm"
    }

    override fun onDestroy() {
        countdown?.cancel()
        super.onDestroy()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.navigationBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}
