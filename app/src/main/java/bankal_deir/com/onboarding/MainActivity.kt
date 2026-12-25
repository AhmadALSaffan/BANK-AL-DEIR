package bankal_deir.com.onboarding

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.content.edit
import androidx.viewpager2.widget.ViewPager2
import bankal_deir.com.Login.LoginPage
import bankal_deir.com.R
import bankal_deir.com.common.padForBarsAndKeyboard
import bankal_deir.com.databinding.ActivityMainBinding
import bankal_deir.com.pinPage.PinPage
import com.google.firebase.auth.FirebaseAuth

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding

    private val pages = listOf(
        OnboardingItem(
            R.drawable.visasignaturesy, "Your bank, on your phone",
            "Check your balance and look after your cards without going to a branch."
        ),
        OnboardingItem(
            R.drawable.ic_send_transfer, "Money moves in seconds",
            "Send to any Bank Al-Deir account, pay bills and top up your phone.",
            R.drawable.tile_oxblood
        ),
        OnboardingItem(
            R.drawable.ic_fingerprint, "Only you can open it",
            "Unlock with your PIN or your fingerprint.",
            R.drawable.tile_brass, R.color.enamel_ink
        )
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        hideSystemBars()
        setContentView(binding.root)
        padForBarsAndKeyboard(binding.root)

        binding.viewPager2.adapter = ViewPagerAdapter(pages)
        binding.dots.count = pages.size
        binding.viewPager2.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageScrolled(position: Int, offset: Float, offsetPixels: Int) {
                // The bridge walks past behind the pages.
                val rtl = binding.root.layoutDirection == View.LAYOUT_DIRECTION_RTL
                binding.scene.pan = (position + offset) * if (rtl) -1 else 1
                binding.dots.position = position + offset
            }

            override fun onPageSelected(position: Int) {
                val last = position == pages.lastIndex
                binding.btnGetStarted.text = if (last) "Get started" else "Continue"
                binding.tvSkip.visibility = if (last) View.INVISIBLE else View.VISIBLE
            }
        })
        binding.viewPager2.setPageTransformer { page, position ->
            // The thing in front moves further than the words, so the scene has depth.
            page.findViewById<View>(R.id.ivOnboarding).translationX = position * page.width * 0.35f
        }
        binding.btnGetStarted.setOnClickListener {
            if (binding.viewPager2.currentItem < pages.lastIndex) binding.viewPager2.currentItem++ else openLogin()
        }
        binding.tvSkip.setOnClickListener { openLogin() }
    }

    override fun onStart() {
        super.onStart()
        if (FirebaseAuth.getInstance().currentUser != null) {
            startActivity(Intent(this, PinPage::class.java))
            finish()
        }
    }

    private fun openLogin() {
        getSharedPreferences("app_prefs", MODE_PRIVATE).edit { putBoolean("onboarding_completed", true) }
        startActivity(Intent(this, LoginPage::class.java))
        finish()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.navigationBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}
