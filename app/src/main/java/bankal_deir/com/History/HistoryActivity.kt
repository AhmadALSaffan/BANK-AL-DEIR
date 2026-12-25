package bankal_deir.com.History

import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import bankal_deir.com.Fatora.Data.PaymentTransaction
import bankal_deir.com.common.Motion
import bankal_deir.com.common.padForBarsAndKeyboard
import bankal_deir.com.common.setChosen
import bankal_deir.com.databinding.ActivityHistoryBinding
import bankal_deir.com.transactions.Direction
import bankal_deir.com.transactions.MyAdapter
import bankal_deir.com.transactions.MyWallet
import bankal_deir.com.transactions.TransactionDates
import bankal_deir.com.transactions.belongsTo
import bankal_deir.com.transactions.kind
import bankal_deir.com.transactions.time
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

/** Everything that moved, grouped by day, with search and a received/spent filter. */
class HistoryActivity : AppCompatActivity() {
    private lateinit var binding: ActivityHistoryBinding
    private val adapter = MyAdapter(emptyList(), byDay = true)
    private var all: List<PaymentTransaction>? = null
    private var only: Direction? = null
    private var listener: ValueEventListener? = null
    private var started = false
    private val history = FirebaseDatabase.getInstance().getReference("history")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityHistoryBinding.inflate(layoutInflater)
        hideSystemBars()
        setContentView(binding.root)
        padForBarsAndKeyboard(binding.root)

        binding.fullHistoryRec.layoutManager = LinearLayoutManager(this)
        binding.fullHistoryRec.adapter = adapter
        binding.fullHistoryRec.visibility = View.INVISIBLE
        binding.backHistory.setOnClickListener { finish() }
        binding.searchFullHistory.doAfterTextChanged { show() }

        val filters = mapOf(
            binding.filterAll to null,
            binding.filterIn to Direction.IN,
            binding.filterOut to Direction.OUT
        )
        filters.forEach { (pill, direction) ->
            pill.setChosen(direction == only)
            pill.setOnClickListener {
                only = direction
                filters.forEach { (other, its) -> other.setChosen(its == only) }
                show()
                binding.fullHistoryRec.scrollToPosition(0)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        started = true
        MyWallet.find { uid, walletId ->
            if (!started || listener != null) return@find
            listener = history.addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    all = snapshot.children
                        .mapNotNull { it.getValue(PaymentTransaction::class.java) }
                        .filter { it.belongsTo(uid, walletId) }
                        .sortedByDescending { it.time() }
                    show()
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.e("History", "Failed to read transactions: ${error.message}")
                    if (all == null) {
                        binding.historySkeleton.visibility = View.GONE
                        showEmpty("Couldn't load your history", "Check your connection and open this page again.")
                    }
                }
            })
        }
    }

    override fun onStop() {
        super.onStop()
        started = false
        listener?.let { history.removeEventListener(it) }
        listener = null
    }

    private fun show() {
        val everything = all ?: return
        val query = binding.searchFullHistory.text.toString().trim()
        val shown = everything.filter { (only == null || it.kind().direction == only) && it.matches(query) }

        Motion.reveal(binding.fullHistoryRec, binding.historySkeleton)
        adapter.updateData(shown)
        binding.txtHistoryCount.text = when (shown.size) {
            0 -> ""
            1 -> "1 item"
            else -> "${shown.size} items"
        }
        when {
            shown.isNotEmpty() -> binding.emptyHistory.visibility = View.GONE
            query.isNotEmpty() -> showEmpty("Nothing found", "Try a name, an amount or a date.")
            only == Direction.IN -> showEmpty("Nothing received yet", "Money sent to you will appear here.")
            only == Direction.OUT -> showEmpty("Nothing spent yet", "Bills and money you send will appear here.")
            else -> showEmpty("No transactions yet", "Your payments and transfers will appear here.")
        }
    }

    private fun showEmpty(title: String, detail: String) {
        binding.emptyTitle.text = title
        binding.emptySub.text = detail
        Motion.reveal(binding.emptyHistory)
    }

    private fun PaymentTransaction.matches(query: String): Boolean {
        if (query.isEmpty()) return true
        return listOf(
            kind().label, transactionNumber, date, TransactionDates.long(this), Motion.money(amount),
            amount.toString(), provider, company, university, reason, notes
        ).any { it.contains(query, ignoreCase = true) }
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.navigationBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}
