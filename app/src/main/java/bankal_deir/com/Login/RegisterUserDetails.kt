package bankal_deir.com.Login

import android.os.Bundle
import android.util.Log
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.activity.viewModels
import androidx.core.widget.doAfterTextChanged
import bankal_deir.com.Login.repository.AuthRepository
import bankal_deir.com.Login.viewmodel.LoginViewModel
import bankal_deir.com.Login.viewmodel.LoginViewModelFactory
import bankal_deir.com.common.padForBarsAndKeyboard
import bankal_deir.com.common.say
import bankal_deir.com.databinding.ActivityRegisterUserDetailsBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

/** The first time someone signs in by phone, the bank only knows their number. */
class RegisterUserDetails : AppCompatActivity() {
    private lateinit var binding: ActivityRegisterUserDetailsBinding
    private val viewModel: LoginViewModel by viewModels { LoginViewModelFactory(AuthRepository()) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityRegisterUserDetailsBinding.inflate(layoutInflater)
        hideSystemBars()
        setContentView(binding.root)
        padForBarsAndKeyboard(binding.root)

        listOf(binding.edtFirstName, binding.edtLastName, binding.edtEmailPhone).forEach {
            it.doAfterTextChanged { binding.registerError.say(null) }
        }
        binding.checkBox.setOnCheckedChangeListener { _, _ -> binding.registerError.say(null) }
        binding.btnSaveDetails.setOnClickListener { save() }
    }

    private fun save() {
        val uid = FirebaseAuth.getInstance().uid ?: return
        val first = binding.edtFirstName.text.toString().trim()
        val last = binding.edtLastName.text.toString().trim()
        val email = binding.edtEmailPhone.text.toString().trim()
        val error = binding.registerError
        when {
            first.isEmpty() -> return error.say("Enter your first name.", binding.edtFirstName)
            last.isEmpty() -> return error.say("Enter your last name.", binding.edtLastName)
            !looksLikeEmail(email) -> return error.say("Enter your email.", binding.edtEmailPhone)
            !binding.checkBox.isChecked -> return error.say("Agree to the terms first.", binding.checkBox)
        }
        busy(true)
        val user = FirebaseDatabase.getInstance().getReference("users").child(uid)
        user.get().addOnFailureListener(::failed).addOnSuccessListener { existing ->
            // Saving again would replace the account, and its wallet, with an empty one.
            if (existing.exists()) return@addOnSuccessListener openAfterSignIn(onFailed = ::failed)
            viewModel.saveUserProfile(uid, first, last, email).observe(this) { result ->
                result.onFailure(::failed).onSuccess {
                    user.child("phoneNumber").setValue(intent.getStringExtra("phoneNumber").orEmpty())
                        .addOnCompleteListener { openAfterSignIn(onFailed = ::failed) }
                }
            }
        }
    }

    private fun failed(error: Throwable) {
        Log.e("Register", "Account was not saved", error)
        failed(signInProblem(error))
    }

    private fun failed(message: String) {
        if (isDestroyed) return
        busy(false)
        binding.registerError.say(message)
    }

    private fun busy(yes: Boolean) {
        binding.btnSaveDetails.isEnabled = !yes
        binding.btnSaveDetails.text = if (yes) "Opening…" else "Open my account"
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.navigationBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}
