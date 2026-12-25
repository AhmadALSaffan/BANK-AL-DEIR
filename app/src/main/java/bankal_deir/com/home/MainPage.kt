package bankal_deir.com.home
import bankal_deir.com.R

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.recyclerview.widget.LinearLayoutManager
import bankal_deir.com.AmountTopUp.AmountActivity
import bankal_deir.com.Fatora.Data.PaymentTransaction
import bankal_deir.com.Fatora.UI.FatoraMain
import bankal_deir.com.History.HistoryActivity
import bankal_deir.com.ads.AdItem
import bankal_deir.com.ads.AdsAdapter
import bankal_deir.com.common.Motion
import bankal_deir.com.common.NavHelper
import bankal_deir.com.databinding.ActivityMainPageBinding
import bankal_deir.com.recive.Recive
import bankal_deir.com.scanner.CustomCaptureActivity
import bankal_deir.com.security.FingerprintUnlock
import bankal_deir.com.sendmoney.sendMoney
import bankal_deir.com.transactions.Direction
import bankal_deir.com.transactions.MyAdapter
import bankal_deir.com.transactions.MyWallet
import bankal_deir.com.transactions.belongsTo
import bankal_deir.com.transactions.kind
import bankal_deir.com.transactions.time
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.journeyapps.barcodescanner.CaptureActivity
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import java.util.Calendar

class MainPage : AppCompatActivity() {
    private lateinit var binding: ActivityMainPageBinding
    private lateinit var mAuth: FirebaseAuth
    private val historyAdapter = MyAdapter(arrayListOf())
    private var currentUserWalletId = ""
    private lateinit var banner: HomeBanner
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        mAuth = FirebaseAuth.getInstance()
        binding = ActivityMainPageBinding.inflate(layoutInflater)
        hideSystemBars()
        setContentView(binding.root)
//        window.setFlags(
//            WindowManager.LayoutParams.FLAG_SECURE,
//            WindowManager.LayoutParams.FLAG_SECURE
//        )
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        banner = HomeBanner(binding.bannerPager, binding.bannerScene, binding.bannerDots)
        loadAds()
        binding.btnRecive.setOnClickListener {
            val intent = Intent(this, Recive::class.java)
            startActivity(intent)
        }
        binding.btnSend.setOnClickListener {
            val intent = Intent(this, sendMoney::class.java)
            startActivity(intent)
        }
        binding.payWithQrCode.setOnClickListener {
            val options = ScanOptions()
            options.setPrompt("")
            options.setOrientationLocked(true)
            options.setBeepEnabled(false)
            options.setCaptureActivity(CustomCaptureActivity::class.java)
            barcodeluncher.launch(options)
        }
        // Shared floating bottom nav (Home selected here).
        NavHelper.setup(this, "home")
        // Arrived via the nav's Scan action? open the scanner.
        if (intent.getBooleanExtra("startScan", false)) {
            binding.payWithQrCode.post { binding.payWithQrCode.performClick() }
        }


        binding.btnPayPal.setOnClickListener {
            startActivity(Intent(this, AmountActivity::class.java))
        }

        binding.quickHistory.setOnClickListener {
            val intent = Intent(this@MainPage, HistoryActivity::class.java)
            startActivity(intent)
        }

        binding.seeAllHistory.setOnClickListener { binding.quickHistory.performClick() }

        binding.userList.layoutManager = LinearLayoutManager(this)
        binding.userList.adapter = historyAdapter
    }

    var barcodeluncher = registerForActivityResult(ScanContract()) { result ->
        if (result.contents != null) {
            if (result.contents.startsWith("ACC")) {
                val intent = Intent(this, sendMoney::class.java)
                intent.putExtra("account_number", result.contents)
                startActivity(intent)
            } else {

            }
        }
    }

    // ── Live data ────────────────────────────────────────────────────────────
    // One listener per node, attached only while the screen is visible. Firebase pushes
    // changes, so there is nothing to poll and nothing to redraw when nothing changed.

    private class Subscription(val ref: DatabaseReference, val listener: ValueEventListener)

    private val subscriptions = mutableListOf<Subscription>()

    private fun observe(ref: DatabaseReference, onData: (DataSnapshot) -> Unit): Subscription {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) = onData(snapshot)
            override fun onCancelled(error: DatabaseError) {
                Log.e("MainPage", "Failed to read ${ref.key}: ${error.message}")
            }
        }
        ref.addValueEventListener(listener)
        return Subscription(ref, listener).also { subscriptions.add(it) }
    }

    private var started = false

    override fun onStart() {
        super.onStart()
        started = true
        val uid = mAuth.uid ?: return
        val db = FirebaseDatabase.getInstance()
        observe(db.getReference("users").child(uid)) { showUser(it) }
        MyWallet.find { me, walletId ->
            // Leaving before the answer arrives must not leave a listener behind.
            if (!started) return@find
            observe(db.getReference("history")) { showTransactions(it, me, walletId) }
        }
    }

    override fun onStop() {
        super.onStop()
        started = false
        subscriptions.forEach { it.ref.removeEventListener(it.listener) }
        subscriptions.clear()
        balanceSubscription = null
    }

    private var balanceSubscription: Subscription? = null

    private fun observeBalance(walletId: String) {
        if (walletId.isEmpty()) return
        if (balanceSubscription != null && walletId == currentUserWalletId) return
        balanceSubscription?.let {
            it.ref.removeEventListener(it.listener)
            subscriptions.remove(it)
        }
        currentUserWalletId = walletId
        val ref = FirebaseDatabase.getInstance().getReference("wallets").child(walletId).child("Balance")
        balanceSubscription = observe(ref) { snapshot ->
            Motion.reveal(binding.balance, binding.progressBarBalance)
            Motion.rollMoney(binding.balance, snapshot.value?.toString()?.toDoubleOrNull() ?: 0.0)
        }
    }

    private fun showTransactions(snapshot: DataSnapshot, uid: String, walletId: String) {
        val mine = snapshot.children
            .mapNotNull { it.getValue(PaymentTransaction::class.java) }
            .filter { it.belongsTo(uid, walletId) }
        val dated = mine.map { it to it.time() }

        val monthStart = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val thisMonth = dated.filter { it.second >= monthStart }.map { it.first }
        val spent = thisMonth.filter { it.kind().direction == Direction.OUT }
        val received = thisMonth.filter { it.kind().direction == Direction.IN }
        updateAnalytics(received.sumOf { it.amount }, spent.sumOf { it.amount }, thisMonth.size)

        val latest = dated.sortedByDescending { it.second }.take(RECENT_COUNT).map { it.first }

        binding.progressBartran.visibility = View.GONE
        binding.userList.visibility = View.VISIBLE
        historyAdapter.updateData(latest)
    }

    // ── Privacy shield ───────────────────────────────────────────────────────
    // Blank the screen for the recents thumbnail, but only when leaving the app. Doing it
    // on our own navigation too would make this page vanish halfway through a transition.

    private var openingOwnScreen = false

    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
        openingOwnScreen = true
        super.startActivityForResult(intent, requestCode, options)
    }

    override fun onResume() {
        super.onResume()
        openingOwnScreen = false
        binding.main.visibility = View.VISIBLE
        banner.show(bannerPages())
        banner.start()
    }

    override fun onPause() {
        super.onPause()
        banner.stop()
        if (!openingOwnScreen) binding.main.visibility = View.INVISIBLE
    }

    private fun showUser(snapshot: DataSnapshot) {
        val accountNumber = snapshot.child("accountNumber").value?.toString().orEmpty()
        val profileImageUrl = snapshot.child("profileImageUrl").value?.toString()

        binding.firstNamett.text = snapshot.child("firstName").value?.toString() ?: ""
        Motion.reveal(binding.firstNamett, binding.progressBarName)
        binding.txtHeaderAccount.text =
            if (accountNumber.length >= 4) "•••• " + accountNumber.takeLast(4) else "•••• ••••"
        observeBalance(snapshot.child("walletId").value?.toString() ?: "")

        if (profileImageUrl != null && !isDestroyed) {
            Glide.with(this)
                .load(profileImageUrl)
                .transition(DrawableTransitionOptions.withCrossFade())
                .into(binding.profileImageMain)
        }
    }

    /** The fingerprint message only appears while there is something to turn on. */
    private fun bannerPages(): List<HomeBanner.Page> {
        val pages = mutableListOf(
            HomeBanner.Page("Get paid with a scan", "Show your code. The money lands here.", "Show my code") {
                startActivity(Intent(this, Recive::class.java))
            },
            HomeBanner.Page("Bills, done from here", "Electricity, mobile, university, government.", "Pay a bill") {
                startActivity(Intent(this, FatoraMain::class.java))
            }
        )
        val uid = mAuth.uid.orEmpty()
        if (FingerprintUnlock.support(this) == FingerprintUnlock.Support.READY &&
            !FingerprintUnlock.isEnabled(this, uid)
        ) {
            pages.add(0, HomeBanner.Page("Skip the PIN", "Open the app with your fingerprint.", "Turn it on") {
                FingerprintUnlock.enable(this, uid) { on, message ->
                    if (on) {
                        Toast.makeText(this, "Fingerprint unlock is on", Toast.LENGTH_SHORT).show()
                        banner.show(bannerPages())
                    } else if (message != null) {
                        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                    }
                }
            })
        }
        return pages
    }

    // Promotional cards, read from the `homeCards` node.
    private fun loadAds() {
        binding.adsList.layoutManager =
            LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        FirebaseDatabase.getInstance().getReference("homeCards")
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    Log.d("HomeCards", "onDataChange exists=${snapshot.exists()} count=${snapshot.childrenCount}")
                    // Parse defensively so values typed as strings in the console still work.
                    val ads = snapshot.children.mapNotNull { child ->
                        val title = child.child("title").value?.toString().orEmpty()
                        if (title.isBlank()) return@mapNotNull null
                        val subtitle = child.child("subtitle").value?.toString().orEmpty()
                        val imageUrl = child.child("imageUrl").value?.toString().orEmpty()
                        val order = child.child("order").value?.toString()?.toDoubleOrNull()?.toInt() ?: 0
                        val active = when (val a = child.child("active").value) {
                            is Boolean -> a
                            is String -> !a.equals("false", true)
                            null -> true
                            else -> true
                        }
                        AdItem(title, subtitle, imageUrl, order, active)
                    }.filter { it.active }.sortedBy { it.order }
                    Log.d("HomeCards", "usable cards=${ads.size}")
                    if (ads.isEmpty()) {
                        binding.adsList.visibility = View.GONE
                    } else {
                        binding.adsList.adapter = AdsAdapter(ads)
                        Motion.reveal(binding.adsList)
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.w("HomeCards", "cancelled: ${error.message}")
                    binding.adsList.visibility = View.GONE
                }
            })
    }

    private fun updateAnalytics(income: Double, expenses: Double, count: Int) {
        Motion.rollMoney(binding.tvIncome, income)
        Motion.rollMoney(binding.tvExpenses, expenses)

        // The green share is money in; what's left of the bar is money out.
        val total = income + expenses
        binding.flowBar.trackColor = ContextCompat.getColor(
            this, if (total > 0) R.color.signal_orange else R.color.md_theme_surfaceContainerHigh
        )
        binding.flowBar.setProgressCompat(if (total > 0) (income / total * 1000).toInt() else 0, true)
        binding.tvTotalTransactions.text = when (count) {
            0 -> "Nothing yet"
            1 -> "1 transaction"
            else -> "$count transactions"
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

    private companion object {
        const val RECENT_COUNT = 5
    }
}
