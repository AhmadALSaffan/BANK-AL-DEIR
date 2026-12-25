package bankal_deir.com.pinPage

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.EditText
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import bankal_deir.com.Login.LoginPage
import bankal_deir.com.onboarding.MainActivity
import bankal_deir.com.home.MainPage
import bankal_deir.com.R
import bankal_deir.com.common.AskSheet
import bankal_deir.com.databinding.ActivityPinPageBinding
import bankal_deir.com.security.FingerprintUnlock
import com.google.android.material.button.MaterialButton
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException

class PinPage : AppCompatActivity() {
    private lateinit var binding: ActivityPinPageBinding
    private val viewModel: PinViewModel by viewModels()
    private lateinit var buttons: List<MaterialButton>
    private lateinit var userId: String
    private lateinit var mAuth: FirebaseAuth
    private lateinit var pinEdit: EditText
    private lateinit var circles: List<View>
    private val pinBuilder = StringBuilder()
    private val maxAttempts = 5
    private val lockoutDurationMillis = 15 * 60 * 1000L
    private val prefs by lazy { getSharedPreferences("PinPrefs", Context.MODE_PRIVATE) }
    private var failedAttempts = 0
    private var lockoutStartTime = 0L
    private var verifying = false
    private var fingerprintPrompted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        mAuth = FirebaseAuth.getInstance()
        binding = ActivityPinPageBinding.inflate(layoutInflater)
        hideSystemBars()
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        userId = mAuth.currentUser?.uid ?: run {
            Toast.makeText(this, "User not logged in. Please login again.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        binding.btnSignOut.setOnClickListener {
            FingerprintUnlock.disable(this)
            FirebaseAuth.getInstance().signOut()
            val intent = Intent(this, LoginPage::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        }

        pinEdit = binding.pinEdit

        circles = listOf(binding.circle1, binding.circle2, binding.circle3, binding.circle4)

        buttons = listOf(
            binding.btn1, binding.btn2, binding.btn3,
            binding.btn4, binding.btn5, binding.btn6,
            binding.btn7, binding.btn8, binding.btn9,
            binding.btn0
        )

        (buttons + binding.btnDelete + binding.btnFingerprint).forEach { PinFeedback.attachKeyPress(it) }

        failedAttempts = prefs.getInt("failedAttempts", 0)
        lockoutStartTime = prefs.getLong("lockoutStartTime", 0L)
        checkLockout()

        binding.btnFingerprint.setOnClickListener { askForFingerprint() }

        buttons.forEach { button ->
            button.setOnClickListener {
                if (verifying) return@setOnClickListener
                if (isLockedOut()) {
                    showMessage("Too many attempts. Try again in 15 minutes.")
                    return@setOnClickListener
                }
                if (pinBuilder.length < 4) {
                    hideMessage()
                    pinBuilder.append(button.text)
                    pinEdit.setText(pinBuilder)
                    PinFeedback.fillDot(circles[pinBuilder.length - 1])
                }
                if (pinBuilder.length == 4) submit()
            }
        }

        binding.btnDelete.setOnClickListener {
            if (verifying || pinBuilder.isEmpty()) return@setOnClickListener
            PinFeedback.clearDot(circles[pinBuilder.length - 1])
            pinBuilder.deleteCharAt(pinBuilder.length - 1)
            pinEdit.setText(pinBuilder)
        }

        viewModel.pinStatus.observe(this) { success ->
            if (success) {
                resetLockout()
                PinFeedback.acceptDots(circles) { offerFingerprintThenOpen() }
            } else {
                failedAttempts++
                saveFailedAttempts()
                val remaining = maxAttempts - failedAttempts

                PinFeedback.rejectDots(circles) {
                    pinBuilder.clear()
                    pinEdit.setText("")
                    verifying = false
                    if (failedAttempts >= maxAttempts) startLockout()
                }
                showMessage(
                    if (remaining > 0) "Wrong PIN. $remaining attempts left."
                    else "Too many attempts. Locked for 15 minutes."
                )
            }
        }

        viewModel.errorMessage.observe(this) { message ->
            if (message.isNotEmpty()) {
                verifying = false
                pinBuilder.clear()
                pinEdit.setText("")
                circles.forEach { PinFeedback.resetDot(it) }
                showMessage(message)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val enabled = FingerprintUnlock.isEnabled(this, userId) && !isLockedOut()
        binding.btnFingerprint.visibility = if (enabled) View.VISIBLE else View.INVISIBLE
        // Ask once by itself; after a cancel the key on the keypad brings it back.
        if (enabled && !fingerprintPrompted) {
            fingerprintPrompted = true
            binding.main.postDelayed({
                if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) askForFingerprint()
            }, 350)
        }
    }

    private fun askForFingerprint() {
        // Wrong-PIN lockout also blocks the fingerprint: it must not be a way around it.
        if (verifying || isLockedOut()) return
        FingerprintUnlock.unlock(
            this, userId,
            onFailed = { message ->
                if (!FingerprintUnlock.isEnabled(this, userId)) {
                    binding.btnFingerprint.visibility = View.INVISIBLE
                }
                if (message != null) showMessage(message)
            }
        ) {
            verifying = true
            resetLockout()
            circles.forEach { PinFeedback.fillDot(it) }
            PinFeedback.acceptDots(circles) { openHome() }
        }
    }

    private fun offerFingerprintThenOpen() {
        if (isFinishing || !FingerprintUnlock.shouldOffer(this, userId)) {
            openHome()
            return
        }
        FingerprintUnlock.markOffered(this, userId)
        AskSheet.show(
            this, R.drawable.ic_fingerprint,
            title = "Skip the PIN next time?",
            body = "Unlock with your fingerprint. Your PIN keeps working, and you can turn this off in Profile.",
            yes = "Use fingerprint",
            no = "Not now",
            onNo = { openHome() }
        ) {
            FingerprintUnlock.enable(this, userId) { _, message ->
                if (message != null) Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                openHome()
            }
        }
    }

    private fun openHome() {
        if (isFinishing) return
        startActivity(Intent(this, MainPage::class.java))
        overridePendingTransition(R.anim.unlock_in, R.anim.unlock_out)
        finish()
    }

    /** The 4th digit submits on its own — no OK key to hunt for. */
    private fun submit() {
        verifying = true
        viewModel.verifyPin(userId, pinBuilder.toString())
    }

    private fun showMessage(text: String) {
        binding.tvPinMessage.text = text
        binding.tvPinMessage.animate().alpha(1f).setDuration(160).start()
    }

    private fun hideMessage() {
        if (binding.tvPinMessage.alpha == 0f) return
        binding.tvPinMessage.animate().alpha(0f).setDuration(160).start()
    }

    override fun onStart() {
        super.onStart()
        val user = mAuth.currentUser
        if (user == null) {
            redirectToLogin()
        } else {
            // Only a login the server has ended sends the user away. Being offline is not that: the
            // welcome page would bounce straight back here, over and over, killing the fingerprint
            // prompt each time.
            user.getIdToken(true).addOnFailureListener { problem ->
                val ended = problem is FirebaseAuthInvalidUserException ||
                    problem is FirebaseAuthInvalidCredentialsException
                if (ended && !isFinishing) {
                    mAuth.signOut()
                    redirectToLogin()
                }
            }
        }
    }

    private fun redirectToLogin() {
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    private fun isLockedOut(): Boolean {
        if (lockoutStartTime == 0L) return false
        val elapsed = System.currentTimeMillis() - lockoutStartTime
        if (elapsed >= lockoutDurationMillis) {
            resetLockout()
            return false
        }
        return true
    }

    private fun startLockout() {
        lockoutStartTime = System.currentTimeMillis()
        saveLockoutStartTime()
        showMessage("Too many failed attempts. Locked for 15 minutes.")
        disableInput()
    }

    private fun resetLockout() {
        failedAttempts = 0
        lockoutStartTime = 0L
        saveFailedAttempts()
        saveLockoutStartTime()
        enableInput()
    }

    private fun disableInput() {
        binding.btnFingerprint.visibility = View.INVISIBLE
        buttons.forEach { it.isEnabled = false }
        binding.btnDelete.isEnabled = false
        val remaining = lockoutDurationMillis - (System.currentTimeMillis() - lockoutStartTime)
        Handler(Looper.getMainLooper()).postDelayed({ resetLockout() }, remaining)
    }

    private fun enableInput() {
        buttons.forEach { it.isEnabled = true }
        binding.btnDelete.isEnabled = true
    }

    private fun saveFailedAttempts() {
        prefs.edit().putInt("failedAttempts", failedAttempts).apply()
    }

    private fun saveLockoutStartTime() {
        prefs.edit().putLong("lockoutStartTime", lockoutStartTime).apply()
    }

    private fun checkLockout() {
        if (isLockedOut()) {
            disableInput()
            showMessage("Too many attempts. Try again later.")
        } else {
            enableInput()
        }
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        windowInsetsController.apply {
            hide(WindowInsetsCompat.Type.navigationBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}
