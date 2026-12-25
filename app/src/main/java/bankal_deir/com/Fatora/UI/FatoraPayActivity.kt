package bankal_deir.com.Fatora.UI

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import bankal_deir.com.R
import bankal_deir.com.common.padForBarsAndKeyboard

class FatoraPayActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemBars()
        setContentView(R.layout.activity_fatora_pay)
        padForBarsAndKeyboard(findViewById(R.id.main))

        // So OTP codes can be delivered as notifications.
        bankal_deir.com.common.OtpGate.ensurePermission(this)

        // Back steps through the payment flow, then leaves Fatora.
        val navHost = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as androidx.navigation.fragment.NavHostFragment
        val navController = navHost.navController
        // Opened from a tile on the Bills tab: start on that page, so Back returns to the tab.
        val start = intent.getIntExtra(START, 0)
        if (start != 0 && savedInstanceState == null) {
            navController.graph = navController.navInflater.inflate(R.navigation.fatora_nav_graph)
                .apply { setStartDestination(start) }
        }
        findViewById<android.widget.ImageView>(R.id.btnBack).setOnClickListener {
            if (!navController.popBackStack()) finish()
        }
    }

    companion object {
        const val START = "start"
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