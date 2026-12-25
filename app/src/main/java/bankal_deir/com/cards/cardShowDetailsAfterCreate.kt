package bankal_deir.com.cards

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import bankal_deir.com.common.Motion
import bankal_deir.com.common.padForBarsAndKeyboard
import bankal_deir.com.databinding.ActivityCardShowDetailsAfterCreateBinding

/** The new card arrives face up. Turning it over shows its number. */
class cardShowDetailsAfterCreate : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val binding = ActivityCardShowDetailsAfterCreateBinding.inflate(layoutInflater)
        hideSystemBars()
        setContentView(binding.root)
        padForBarsAndKeyboard(binding.root)

        fun extra(name: String) = intent.getStringExtra(name).orEmpty()
        binding.faces.show(
            CardModel(
                cardnumber = extra("cardnumber"), cardexp = extra("cardexp"), cardcvv = extra("cardcvv"),
                cardholder = extra("cardholder"), cardname = extra("cardname")
            )
        )
        binding.faces.flipCard.setOnClickListener { binding.faces.flipCard.flip() }
        binding.btnClose.setOnClickListener {
            startActivity(
                Intent(this, cards::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
            finish()
        }
        if (savedInstanceState == null) deal(binding)
    }

    /** Dealt onto the table: it swings in from below and settles flat. */
    private fun deal(binding: ActivityCardShowDetailsAfterCreateBinding) {
        binding.cardStage.apply {
            cameraDistance = 9000 * resources.displayMetrics.density
            translationY = 220 * resources.displayMetrics.density
            rotationX = 48f
            rotation = -8f
            alpha = 0f
            post {
                animate().translationY(0f).rotationX(0f).rotation(0f).alpha(1f)
                    .setStartDelay(80).setDuration(760).setInterpolator(Motion.EMPHASIZED).start()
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
}
