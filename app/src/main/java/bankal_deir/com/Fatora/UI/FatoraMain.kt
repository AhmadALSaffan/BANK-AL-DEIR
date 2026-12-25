package bankal_deir.com.Fatora.UI

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.recyclerview.widget.LinearLayoutManager
import bankal_deir.com.Fatora.Data.PaymentTransaction
import bankal_deir.com.R
import bankal_deir.com.common.Motion
import bankal_deir.com.common.NavHelper
import bankal_deir.com.databinding.ActivityFatoraMainBinding
import bankal_deir.com.transactions.MyAdapter
import bankal_deir.com.transactions.isBill
import bankal_deir.com.transactions.time
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

/** The Bills tab: four things to pay, and what was paid lately. */
class FatoraMain : AppCompatActivity() {
    private lateinit var binding: ActivityFatoraMainBinding
    private val recent = MyAdapter(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityFatoraMainBinding.inflate(layoutInflater)
        hideSystemBars()
        setContentView(binding.root)
        NavHelper.setup(this, "bills")
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        mapOf(
            binding.tileGovernment to R.id.governmentMenuFragment,
            binding.tileUniversity to R.id.universityMenuFragment,
            binding.tileMobile to R.id.mobileMenuFragment,
            binding.tileElectricity to R.id.electricityPaymentFragment
        ).forEach { (tile, page) ->
            tile.setOnClickListener {
                startActivity(Intent(this, FatoraPayActivity::class.java).putExtra(FatoraPayActivity.START, page))
            }
        }
        binding.recentBills.layoutManager = LinearLayoutManager(this)
        binding.recentBills.adapter = recent
    }

    override fun onStart() {
        super.onStart()
        val uid = FirebaseAuth.getInstance().uid ?: return
        FirebaseDatabase.getInstance().getReference("history").get().addOnSuccessListener { snapshot ->
            if (isDestroyed) return@addOnSuccessListener
            val bills = snapshot.children
                .mapNotNull { it.getValue(PaymentTransaction::class.java) }
                .filter { it.senderUserId == uid && it.isBill() }
                .sortedByDescending { it.time() }
                .take(4)
            recent.updateData(bills)
            if (bills.isEmpty()) binding.recentBillsHeading.visibility = View.GONE
            else Motion.reveal(binding.recentBillsHeading)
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
