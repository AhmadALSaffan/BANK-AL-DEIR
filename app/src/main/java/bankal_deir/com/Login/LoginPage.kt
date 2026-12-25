package bankal_deir.com.Login

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.widget.doAfterTextChanged
import bankal_deir.com.Login.repository.AuthRepository
import bankal_deir.com.Login.viewmodel.LoginViewModel
import bankal_deir.com.Login.viewmodel.LoginViewModelFactory
import bankal_deir.com.R
import bankal_deir.com.Signup.SignUp
import bankal_deir.com.common.openSheet
import bankal_deir.com.common.padForBarsAndKeyboard
import bankal_deir.com.common.say
import bankal_deir.com.databinding.ActivityLoginPageBinding
import bankal_deir.com.databinding.SheetResetPasswordBinding
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.GoogleAuthProvider

class LoginPage : AppCompatActivity() {
    private lateinit var binding: ActivityLoginPageBinding
    private lateinit var google: GoogleSignInClient
    private val viewModel: LoginViewModel by viewModels { LoginViewModelFactory(AuthRepository()) }

    private val googlePicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        try {
            val account = GoogleSignIn.getSignedInAccountFromIntent(result.data).getResult(ApiException::class.java)
            busy(true)
            viewModel.signInWithGoogle(GoogleAuthProvider.getCredential(account.idToken, null))
                .observe(this, ::answered)
        } catch (e: ApiException) {
            // Closing the picker is a choice, not a problem to report.
            if (e.statusCode !in CLOSED) {
                Log.e("LoginPage", "Google sign-in failed: ${e.statusCode}", e)
                binding.loginError.say("Google sign-in didn't work. Try again.")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityLoginPageBinding.inflate(layoutInflater)
        hideSystemBars()
        setContentView(binding.root)
        padForBarsAndKeyboard(binding.root)
        google = GoogleSignIn.getClient(
            this,
            GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(getString(R.string.default_web_client_id))
                .requestEmail()
                .build()
        )

        listOf(binding.edtEmail, binding.edtPassword).forEach {
            it.doAfterTextChanged { binding.loginError.say(null) }
        }
        binding.edtPassword.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) logIn()
            false
        }
        binding.btnLogin.setOnClickListener { logIn() }
        binding.btnForget.setOnClickListener { resetPassword() }
        binding.btnCreateAccount.setOnClickListener { startActivity(Intent(this, SignUp::class.java)) }
        binding.loginWithPhoneNumber.setOnClickListener {
            startActivity(Intent(this, LoginWithPhoneNumber::class.java))
        }
        binding.loginWithGoogle.setOnClickListener {
            // Sign out of the cached Google session first, otherwise the picker is
            // skipped and a stale account is silently reused.
            google.signOut().addOnCompleteListener { googlePicker.launch(google.signInIntent) }
        }
        binding.loginWithGitHub.setOnClickListener {
            busy(true)
            viewModel.signInWithGitHub(this).observe(this, ::answered)
        }
    }

    private fun logIn() {
        val email = binding.edtEmail.text.toString().trim()
        val password = binding.edtPassword.text.toString()
        when {
            !looksLikeEmail(email) -> return binding.loginError.say("Enter your email.", binding.edtEmail)
            password.isEmpty() ->
                return binding.loginError.say("Enter your password.", binding.edtPassword.parent.parent as View)
        }
        busy(true)
        viewModel.login(email, password).observe(this, ::answered)
    }

    private fun answered(result: Result<*>) {
        result.onSuccess { openAfterSignIn(onFailed = ::failed) }.onFailure {
            Log.w("LoginPage", "Sign-in failed", it)
            failed(signInProblem(it))
        }
    }

    private fun failed(message: String) {
        busy(false)
        binding.loginError.say(message)
    }

    private fun busy(yes: Boolean) {
        binding.loginError.say(null)
        listOf(
            binding.btnLogin, binding.loginWithGoogle, binding.loginWithPhoneNumber, binding.loginWithGitHub
        ).forEach { it.isEnabled = !yes }
        binding.btnLogin.text = if (yes) "Logging in…" else "Log in"
    }

    private fun resetPassword() {
        val view = SheetResetPasswordBinding.inflate(layoutInflater)
        view.edtEmailForget.setText(binding.edtEmail.text)
        view.edtEmailForget.doAfterTextChanged { view.resetError.say(null) }
        val sheet = openSheet(view.root, view.edtEmailForget)
        var sent = false
        view.btnReset.setOnClickListener {
            if (sent) return@setOnClickListener sheet.dismiss()
            val email = view.edtEmailForget.text.toString().trim()
            if (!looksLikeEmail(email)) {
                return@setOnClickListener view.resetError.say("Enter your email.", view.edtEmailForget)
            }
            view.btnReset.isEnabled = false
            view.btnReset.text = "Sending…"
            viewModel.resetPassword(email).observe(this) { result ->
                view.btnReset.isEnabled = true
                result.onSuccess {
                    sent = true
                    view.resetTitle.text = "Check your email"
                    view.resetBody.text = "If $email has an account, the link is on its way."
                    view.edtEmailForget.visibility = View.GONE
                    view.btnReset.text = "Done"
                }.onFailure {
                    view.btnReset.text = "Send the link"
                    view.resetError.say(signInProblem(it))
                }
            }
        }
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.navigationBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private companion object {
        /** Cancelled (by the person, by Google, or because a picker was already open). */
        val CLOSED = setOf(16, 12501, 12502)
    }
}
