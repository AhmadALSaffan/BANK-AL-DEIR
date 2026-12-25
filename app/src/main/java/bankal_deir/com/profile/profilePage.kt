package bankal_deir.com.profile
import bankal_deir.com.R

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import bankal_deir.com.Login.LoginPage
import bankal_deir.com.common.AskSheet
import bankal_deir.com.common.Motion
import bankal_deir.com.common.NavHelper
import bankal_deir.com.common.copyWithTick
import bankal_deir.com.databinding.ActivityProfilePageBinding
import bankal_deir.com.security.FingerprintUnlock
import bankal_deir.com.updateProfile.updateProfile
import com.bumptech.glide.Glide
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

class profilePage : AppCompatActivity() {
    private lateinit var binding: ActivityProfilePageBinding
    private lateinit var mAuth: FirebaseAuth
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityProfilePageBinding.inflate(layoutInflater)
        mAuth= FirebaseAuth.getInstance()
        setContentView(binding.root)
        NavHelper.setup(this, "profile")
        hideSystemBars()
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        fields = listOf(
            binding.txtFullName, binding.txtAccountNumber, binding.txtPhoneNumber, binding.txtEmail
        )
        fields.forEach { it.alpha = 0f }

        binding.btnCopyAccount.setOnClickListener {
            copyWithTick("Account number", binding.txtAccountNumber.text.toString(), binding.copyAccountIcon)
        }
        binding.fingerprintRow.setOnClickListener { toggleFingerprint() }
        binding.btnEdit.setOnClickListener { startActivity(Intent(this, updateProfile::class.java)) }
        binding.btnLogOut.setOnClickListener {
            AskSheet.show(
                this, R.drawable.logout26,
                title = "Log out?",
                body = "You'll need your password to come back in, and fingerprint unlock will be turned off.",
                yes = "Log out",
                no = "Stay"
            ) { logOut() }
        }
    }

    // The tab stays alive in the background, so refresh whenever it comes back to front.
    override fun onStart() {
        super.onStart()
        readDataUser()
    }

    override fun onResume() {
        super.onResume()
        showFingerprintState(animate = false)
    }

    private fun logOut() {
        FingerprintUnlock.disable(this)
        mAuth.signOut()
        val intent = Intent(this, LoginPage::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    // ── Fingerprint ──────────────────────────────────────────────────────────

    private fun showFingerprintState(animate: Boolean = true) {
        val on = FingerprintUnlock.isEnabled(this, mAuth.uid.orEmpty())
        val support = FingerprintUnlock.support(this)
        binding.switchFingerprint.isChecked = on
        if (!animate) binding.switchFingerprint.jumpDrawablesToCurrentState()
        binding.switchFingerprint.isEnabled = support == FingerprintUnlock.Support.READY
        binding.fingerprintRow.isEnabled = support != FingerprintUnlock.Support.UNAVAILABLE
        binding.txtFingerprintState.text = when (support) {
            FingerprintUnlock.Support.READY ->
                if (on) "On. Your PIN still works too" else "Use it instead of typing your PIN"
            FingerprintUnlock.Support.NOT_ENROLLED -> "Add a fingerprint in phone settings first"
            FingerprintUnlock.Support.UNAVAILABLE -> "Not available on this phone"
        }
    }

    private fun toggleFingerprint() {
        val uid = mAuth.uid ?: return
        when {
            FingerprintUnlock.support(this) == FingerprintUnlock.Support.NOT_ENROLLED ->
                startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
            FingerprintUnlock.isEnabled(this, uid) -> {
                FingerprintUnlock.disable(this)
                showFingerprintState()
            }
            else -> FingerprintUnlock.enable(this, uid) { _, message ->
                showFingerprintState()
                if (message != null) binding.txtFingerprintState.text = message
            }
        }
    }

    // ── Details ──────────────────────────────────────────────────────────────

    private lateinit var fields: List<TextView>
    private var shownImageUrl: String? = null

    private fun readDataUser() {
        val userID = mAuth.uid ?: return
        FirebaseDatabase.getInstance().getReference("users").child(userID).get().addOnSuccessListener {
            if (isDestroyed) return@addOnSuccessListener
            fun field(key: String) = it.child(key).value?.toString().orEmpty()
            binding.txtFullName.text = "${field("firstName")} ${field("lastName")}".trim()
            binding.txtInitials.text = field("firstName").take(1) + field("lastName").take(1)
            binding.txtAccountNumber.text = field("accountNumber")
            binding.txtPhoneNumber.text = field("phoneNumber").ifEmpty { "Not added" }
            binding.txtEmail.text = field("email").ifEmpty { "Not added" }

            val imageUrl = field("profileImageUrl")
            if (imageUrl.isNotEmpty() && imageUrl != shownImageUrl) {
                shownImageUrl = imageUrl
                Glide.with(this).load(imageUrl).into(binding.profileImageEdit)
            }
            // Details fade in where they belong instead of blocking the page behind a spinner.
            fields.forEachIndexed { i, field ->
                if (field.alpha == 1f) return@forEachIndexed
                field.animate().alpha(1f).setStartDelay(i * 30L).setDuration(260)
                    .setInterpolator(Motion.EMPHASIZED).start()
            }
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