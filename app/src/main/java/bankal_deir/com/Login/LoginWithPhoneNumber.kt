package bankal_deir.com.Login

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.widget.doAfterTextChanged
import bankal_deir.com.common.padForBarsAndKeyboard
import bankal_deir.com.common.say
import bankal_deir.com.databinding.ActivityLoginWithPhoneNumberBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthCredential

class LoginWithPhoneNumber : AppCompatActivity() {
    private lateinit var binding: ActivityLoginWithPhoneNumberBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityLoginWithPhoneNumberBinding.inflate(layoutInflater)
        hideSystemBars()
        setContentView(binding.root)
        padForBarsAndKeyboard(binding.root)

        binding.btnBack.setOnClickListener { finish() }
        binding.editFullPhoneText.doAfterTextChanged { binding.phoneError.say(null) }
        binding.getOTPPhoneBtn.setOnClickListener { textCode() }
    }

    private fun textCode() {
        val phone = fullPhone(binding.editFirstText.selectedItem, binding.editFullPhoneText.text)
            ?: return binding.phoneError.say("Enter your phone number.", binding.editFullPhoneText)
        busy(true)
        PhoneSignIn.textCode(
            this, phone,
            onSent = {
                busy(false)
                startActivity(Intent(this, VerifyPhoneNumber::class.java).putExtra("phoneNumber", phone))
            },
            onRecognised = { signIn(it, phone) },
            onFailed = ::failed
        )
    }

    private fun signIn(credential: PhoneAuthCredential, phone: String) {
        FirebaseAuth.getInstance().signInWithCredential(credential)
            .addOnSuccessListener { openAfterSignIn(phone, ::failed) }
            .addOnFailureListener { failed(signInProblem(it)) }
    }

    private fun failed(message: String) {
        if (isDestroyed) return
        busy(false)
        binding.phoneError.say(message)
    }

    private fun busy(yes: Boolean) {
        binding.getOTPPhoneBtn.isEnabled = !yes
        binding.getOTPPhoneBtn.text = if (yes) "Sending…" else "Text me a code"
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.navigationBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}

/**
 * The number with its country code, or null when it is too short to be one. A leading 0 is how
 * the number is dialled at home and is not part of it.
 */
fun fullPhone(country: Any?, typed: CharSequence?): String? {
    val code = country?.toString()?.substringAfterLast(' ') ?: "+963"
    val number = typed?.filter { it.isDigit() }?.toString().orEmpty().trimStart('0')
    return if (number.length in 6..12) code + number else null
}
