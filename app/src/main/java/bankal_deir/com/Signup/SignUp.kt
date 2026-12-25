package bankal_deir.com.Signup

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.widget.doAfterTextChanged
import bankal_deir.com.Login.fullPhone
import bankal_deir.com.Login.looksLikeEmail
import bankal_deir.com.common.padForBarsAndKeyboard
import bankal_deir.com.common.say
import bankal_deir.com.databinding.ActivitySignUpBinding

/** Who the account is for. The account itself is only opened once the email is confirmed. */
class SignUp : AppCompatActivity() {
    private lateinit var binding: ActivitySignUpBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivitySignUpBinding.inflate(layoutInflater)
        hideSystemBars()
        setContentView(binding.root)
        padForBarsAndKeyboard(binding.root)

        listOf<TextView>(
            binding.edtFirstName, binding.edtLastName, binding.edtEmailsign,
            binding.edtPhoneNumber, binding.edtPasswordsign, binding.edtPasswordCheck
        ).forEach { it.doAfterTextChanged { binding.signUpError.say(null) } }
        binding.checkBox.setOnCheckedChangeListener { _, _ -> binding.signUpError.say(null) }
        binding.btnBack.setOnClickListener { finish() }
        binding.btnSignUp.setOnClickListener { next() }
    }

    private fun next() {
        val first = binding.edtFirstName.text.toString().trim()
        val last = binding.edtLastName.text.toString().trim()
        val email = binding.edtEmailsign.text.toString().trim()
        val phone = fullPhone(binding.edtPhoneCode.selectedItem, binding.edtPhoneNumber.text)
        val password = binding.edtPasswordsign.text.toString()
        val problem: Pair<String, View>? = when {
            first.isEmpty() -> "Enter your first name." to binding.edtFirstName
            last.isEmpty() -> "Enter your last name." to binding.edtLastName
            !looksLikeEmail(email) -> "Enter your email." to binding.edtEmailsign
            phone == null -> "Enter your phone number." to (binding.edtPhoneNumber.parent as View)
            password.length < 6 -> "Choose a password with at least 6 characters." to box(binding.edtPasswordsign)
            password != binding.edtPasswordCheck.text.toString() ->
                "The two passwords don't match." to box(binding.edtPasswordCheck)
            !binding.checkBox.isChecked -> "Agree to the terms first." to binding.checkBox
            else -> null
        }
        if (problem != null) {
            // The field may be scrolled out of sight.
            problem.second.requestRectangleOnScreen(android.graphics.Rect(0, 0, 1, problem.second.height))
            return binding.signUpError.say(problem.first, problem.second)
        }
        startActivity(
            Intent(this, OTP_Page::class.java)
                .putExtra("email", email)
                .putExtra("firstName", first)
                .putExtra("lastName", last)
                .putExtra("phoneNumber", phone)
                .putExtra("password", password)
        )
    }

    private fun box(password: View) = password.parent.parent as View

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.navigationBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}
