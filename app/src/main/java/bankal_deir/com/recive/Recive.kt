package bankal_deir.com.recive

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import bankal_deir.com.R
import bankal_deir.com.common.Motion
import bankal_deir.com.common.copyWithTick
import bankal_deir.com.databinding.ActivityReciveBinding
import bankal_deir.com.home.MainPage

class Recive : AppCompatActivity() {
    private lateinit var binding: ActivityReciveBinding
    private val viewModel: ReciveViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityReciveBinding.inflate(layoutInflater)
        hideSystemBars()
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        observeViewModel()
        viewModel.loadUserData()

        binding.btnBack.setOnClickListener {
            if (isTaskRoot) startActivity(Intent(this, MainPage::class.java))
            finish()
        }
        binding.btnCopy1.setOnClickListener {
            copyWithTick("IBAN", binding.textIBAN.text.toString(), binding.btnCopy1Icon)
        }
        binding.btnCopy2.setOnClickListener {
            copyWithTick("Account number", binding.textAccountNumber.text.toString(), binding.btnCopy2Icon)
        }
        binding.btnShare.setOnClickListener { shareDetails() }
    }

    private fun shareDetails() {
        val iban = binding.textIBAN.text.toString()
        val text = buildString {
            append("Pay ${binding.textName.text} at Bank Al-Deir\n")
            append("Account number: ${binding.textAccountNumber.text}")
            if (iban.isNotBlank()) append("\nIBAN: $iban")
        }
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        startActivity(Intent.createChooser(send, "Share my details"))
    }

    private fun observeViewModel() {
        lifecycleScope.launchWhenStarted {
            viewModel.userData.collect { data ->
                data?.let {
                    fun field(key: String) = it[key]?.toString().orEmpty()
                    binding.textName.text = "${field("firstName")} ${field("lastName")}".trim()
                    binding.textAccountNumber.text = field("accountNumber")
                    binding.textIBAN.text = field("iban")
                    binding.btnCopy1.visibility = if (field("iban").isBlank()) View.GONE else View.VISIBLE
                    binding.btnShare.isEnabled = field("accountNumber").isNotBlank()
                    listOf(binding.textName, binding.textAccountNumber, binding.textIBAN)
                        .forEach { label -> Motion.rise(label, distanceDp = 6f) }
                }
            }
        }
        lifecycleScope.launchWhenStarted {
            viewModel.qrBitmap.collect { bitmap ->
                if (bitmap == null) return@collect
                binding.qrSkeleton.visibility = View.GONE
                binding.qrCodeImg.setImageBitmap(bitmap)
                binding.qrCodeImg.alpha = 0f
                binding.qrCodeImg.scaleX = 0.94f
                binding.qrCodeImg.scaleY = 0.94f
                binding.qrCodeImg.animate().alpha(1f).scaleX(1f).scaleY(1f)
                    .setDuration(320).setInterpolator(Motion.EMPHASIZED).start()
            }
        }
        lifecycleScope.launchWhenStarted {
            viewModel.failed.collect { failed ->
                if (failed) Toast.makeText(
                    this@Recive, "Couldn't load your details. Check your connection.", Toast.LENGTH_LONG
                ).show()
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
