package bankal_deir.com.cards

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.ViewCompat
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import org.mindrot.jbcrypt.BCrypt
import bankal_deir.com.Fatora.Data.PaymentTransaction
import bankal_deir.com.History.HistoryActivity
import bankal_deir.com.R
import bankal_deir.com.ShowTransaction.ShowTransaction
import bankal_deir.com.common.AskSheet
import bankal_deir.com.common.Motion
import bankal_deir.com.common.NavHelper
import bankal_deir.com.common.OtpGate
import bankal_deir.com.common.acceptMoneyOnly
import bankal_deir.com.common.money
import bankal_deir.com.common.openSheet
import bankal_deir.com.common.say
import bankal_deir.com.databinding.ActivityCardsBinding
import bankal_deir.com.databinding.ItemChoiceRowBinding
import bankal_deir.com.databinding.SheetCardMoreBinding
import bankal_deir.com.databinding.SheetCardPinBinding
import bankal_deir.com.databinding.SheetFillCardBinding
import bankal_deir.com.transactions.MyAdapter
import bankal_deir.com.transactions.MyWallet
import bankal_deir.com.transactions.belongsTo
import bankal_deir.com.transactions.time
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The Cards tab. Everything about a card happens on the card: turn it, fill it, lock it. */
class cards : AppCompatActivity(), CardAdapter.Actions {
    private lateinit var binding: ActivityCardsBinding
    private val adapter = CardAdapter(this)
    private val recent = MyAdapter(emptyList())

    private var uid = ""
    private var walletId = ""
    private var mainKey = ""
    private var balance = 0.0
    private var mainChanges = 0
    private var myCards: List<CardModel> = emptyList()

    private var started = false
    private var listener: ValueEventListener? = null
    private val wallet get() = FirebaseDatabase.getInstance().getReference("wallets").child(walletId)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityCardsBinding.inflate(layoutInflater)
        hideSystemBars()
        setContentView(binding.root)
        NavHelper.setup(this, "cards")
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        binding.cardsList.adapter = adapter
        CardCarousel(binding.cardsList, R.id.cardArt, R.id.cardDetails) { binding.cardDots.position = it }
        binding.recentUsageList.layoutManager = LinearLayoutManager(this)
        binding.recentUsageList.adapter = recent

        val choose = View.OnClickListener { startActivity(Intent(this, createNewCard::class.java)) }
        binding.btnCreateCard.setOnClickListener(choose)
        binding.btnFirstCard.setOnClickListener(choose)
        binding.tvViewAll.setOnClickListener { startActivity(Intent(this, HistoryActivity::class.java)) }
        // Codes for moving money arrive as notifications.
        OtpGate.ensurePermission(this)
    }

    // ── Data ─────────────────────────────────────────────────────────────────

    override fun onStart() {
        super.onStart()
        started = true
        MyWallet.find { uid, walletId ->
            this.uid = uid
            this.walletId = walletId
            if (!started || listener != null) return@find
            if (walletId.isEmpty()) return@find showCards()
            listener = wallet.addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    balance = snapshot.child("Balance").value?.toString()?.toDoubleOrNull() ?: 0.0
                    mainKey = snapshot.child("mainCardKey").value?.toString().orEmpty()
                    mainChanges = snapshot.child("mainCardChanges").value?.toString()?.toIntOrNull() ?: 0
                    myCards = snapshot.child("cards").children.mapNotNull { child ->
                        child.getValue(CardModel::class.java)?.apply { cardKey = child.key.orEmpty() }
                    }
                    showCards()
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.e("Cards", "Failed to read cards: ${error.message}")
                    binding.cardsSkeleton.visibility = View.GONE
                }
            })
            loadRecent()
        }
    }

    override fun onStop() {
        super.onStop()
        started = false
        listener?.let { wallet.removeEventListener(it) }
        listener = null
    }

    private fun showCards() {
        binding.cardsSkeleton.visibility = View.GONE
        binding.noCards.visibility = if (myCards.isEmpty()) View.VISIBLE else View.GONE
        binding.cardsList.visibility = if (myCards.isEmpty()) View.GONE else View.VISIBLE
        binding.tvTotalCards.text = if (myCards.isEmpty()) "" else myCards.size.toString()
        binding.cardDots.count = myCards.size
        adapter.show(myCards, mainKey, balance)
    }

    private fun loadRecent() {
        FirebaseDatabase.getInstance().getReference("history").get().addOnSuccessListener { snapshot ->
            if (isDestroyed) return@addOnSuccessListener
            val latest = snapshot.children.mapNotNull { it.getValue(PaymentTransaction::class.java) }
                    .filter { it.belongsTo(uid, walletId) }
                    .sortedByDescending { it.time() }
                    .take(5)
            recent.updateData(latest)
            binding.recentHeading.visibility = if (latest.isEmpty()) View.GONE else View.VISIBLE
        }
    }

    // ── Lock ─────────────────────────────────────────────────────────────────

    override fun lock(card: CardModel) {
        wallet.child("cards").child(card.cardKey).child("locked").setValue(!card.locked)
            .addOnFailureListener { tell("Couldn't change the card. Try again.") }
    }

    // ── Add to a card ────────────────────────────────────────────────────────

    /** Somewhere money can come from; an empty [key] is the main balance. */
    private class Source(val label: String, val key: String, val balance: Double)

    override fun fill(card: CardModel) {
        val toMain = card.cardKey == mainKey
        val sources = buildList {
            if (!toMain) add(Source("Main balance", "", balance))
            myCards.filter { it.cardKey != card.cardKey && it.cardKey != mainKey }.forEach {
                add(Source("${CardCatalog.find(it.cardname).title} ${it.cardnumber.takeLast(4)}", it.cardKey, it.Balnce))
            }
        }
        // Nothing to move from: money for the main card comes from outside.
        if (sources.isEmpty()) {
            startActivity(Intent(this, bankal_deir.com.AmountTopUp.AmountActivity::class.java))
            return
        }

        val view = SheetFillCardBinding.inflate(layoutInflater)
        var source = sources.first()
        view.fillTo.text = "${CardCatalog.find(card.cardname).title}, ending ${card.cardnumber.takeLast(4)}"
        view.fillAmount.acceptMoneyOnly()
        view.amountPlaque.setOnClickListener { view.fillAmount.requestFocus() }

        fun refresh() {
            view.fillError.say(null)
            val amount = view.fillAmount.money()
            view.btnFill.text = if (amount > 0) "Move ${Motion.money(amount)}" else "Move money"
        }

        val rows = sources.map { option ->
            ItemChoiceRowBinding.inflate(layoutInflater, view.fillSources, true).also { row ->
                row.choiceLabel.text = option.label
                row.choiceValue.text = Motion.money(option.balance)
            }
        }
        fun mark() = rows.forEachIndexed { i, row ->
            row.root.isSelected = sources[i] === source
            row.choiceMark.setImageResource(
                if (sources[i] === source) R.drawable.ic_radio_checked else R.drawable.ic_radio_unchecked
            )
        }
        rows.forEachIndexed { i, row ->
            row.root.setOnClickListener {
                source = sources[i]
                mark()
                refresh()
            }
        }
        mark()
        view.fillAmount.doAfterTextChanged { refresh() }

        val sheet = openSheet(view.root, view.fillAmount)
        view.btnFill.setOnClickListener {
            val amount = view.fillAmount.money()
            when {
                amount <= 0 -> view.fillError.say("Enter an amount to move.", view.amountPlaque)
                amount > source.balance ->
                    view.fillError.say("${source.label} has ${Motion.money(source.balance)}.", view.amountPlaque)
                else -> {
                    sheet.dismiss()
                    OtpGate.require(this, "Move ${Motion.money(amount)}") { move(source, card, amount) }
                }
            }
        }
    }

    /** Both sides change in one write, so money is never taken without arriving. */
    private fun move(source: Source, card: CardModel, amount: Double) {
        val from = if (source.key.isEmpty()) "Balance" else "cards/${source.key}/Balnce"
        val to = if (card.cardKey == mainKey) "Balance" else "cards/${card.cardKey}/Balnce"
        val failed = { tell("The money wasn't moved. Try again.") }
        wallet.get().addOnFailureListener { failed() }.addOnSuccessListener { now ->
            fun at(path: String) = now.child(path).value?.toString()?.toDoubleOrNull() ?: 0.0
            if (amount > at(from)) return@addOnSuccessListener tell("${source.label} no longer has enough.")
            wallet.updateChildren(mapOf(from to cents(at(from) - amount), to to cents(at(to) + amount)))
                .addOnFailureListener { failed() }
                .addOnSuccessListener { record(amount) }
        }
    }

    private fun record(amount: Double) {
        val date = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()).format(Date())
        val moved = bankal_deir.com.AmountTopUp.transactions.createTransferTransaction(uid, amount, date)
        FirebaseDatabase.getInstance().getReference("history").child(moved.transactionNumber).setValue(moved)
        startActivity(
            ShowTransaction.intent(
                this,
                PaymentTransaction(
                    transactionNumber = moved.transactionNumber, senderUserId = uid, receiverWalletID = uid,
                    amount = amount, date = date, transactionType = "TRF"
                ),
                justPaid = true
            )
        )
    }

    private fun cents(value: Double) = Math.round(value * 100) / 100.0

    // ── More ─────────────────────────────────────────────────────────────────

    override fun more(card: CardModel) {
        val view = SheetCardMoreBinding.inflate(layoutInflater)
        val isMain = card.cardKey == mainKey
        view.moreTitle.text = CardCatalog.find(card.cardname).title
        view.moreNumber.text = "Ending ${card.cardnumber.takeLast(4)}"
        view.pinLabel.text = if (card.pin.isEmpty()) "Choose a card PIN" else "Change the card PIN"
        view.optionWallets.isEnabled = false
        view.optionWallets.alpha = 0.55f
        if (isMain) {
            view.mainLabel.text = "This is your main card"
            view.mainSub.text = "Your balance shows on it"
            view.optionMain.isEnabled = false
        } else if (mainChanges >= MAX_MAIN_CHANGES) {
            view.mainSub.text = "You've used all $MAX_MAIN_CHANGES changes"
            view.optionMain.isEnabled = false
            view.optionMain.alpha = 0.55f
        }
        val sheet = openSheet(view.root)
        view.optionMain.setOnClickListener { sheet.dismiss(); askMain(card) }
        view.optionPin.setOnClickListener { sheet.dismiss(); choosePin(card) }
        view.optionDelete.setOnClickListener { sheet.dismiss(); askDelete(card) }
    }

    private fun askMain(card: CardModel) {
        val left = MAX_MAIN_CHANGES - mainChanges - 1
        AskSheet.show(
            this, R.drawable.ic_star, "Make this your main card?",
            "Your balance will show on this card, and anything already on it joins your balance. " +
                if (left == 0) "This is your last change." else "You can change it $left more ${if (left == 1) "time" else "times"}.",
            "Make it my main card", "Not now"
        ) {
            wallet.get().addOnSuccessListener { now ->
                fun at(path: String) = now.child(path).value?.toString()?.toDoubleOrNull() ?: 0.0
                wallet.updateChildren(
                    mapOf(
                        "Balance" to cents(at("Balance") + at("cards/${card.cardKey}/Balnce")),
                        "cards/${card.cardKey}/Balnce" to 0.0,
                        "mainCardKey" to card.cardKey,
                        "mainCardChanges" to mainChanges + 1
                    )
                ).addOnFailureListener { tell("Couldn't change your main card. Try again.") }
            }.addOnFailureListener { tell("Couldn't change your main card. Try again.") }
        }
    }

    /** Typed twice, so a slip of the finger can't lock someone out of their own card. */
    private fun choosePin(card: CardModel) {
        val view = SheetCardPinBinding.inflate(layoutInflater)
        view.pinTitle.text = if (card.pin.isEmpty()) "Choose a card PIN" else "Choose a new card PIN"
        view.pinBody.text = "Four digits, for shops and cash machines."
        val sheet = openSheet(view.root, view.pinField)
        var first = ""
        view.pinField.doAfterTextChanged { if (!it.isNullOrEmpty()) view.pinError.say(null) }
        view.pinField.onComplete = { typed ->
            // Let the last dot land before the field clears.
            view.pinField.postDelayed({
                when {
                    first.isEmpty() -> {
                        first = typed
                        view.pinField.text = null
                        view.pinTitle.text = "Type it again"
                        view.pinBody.text = "Just to be sure."
                        Motion.rise(view.pinTitle, distanceDp = 6f)
                    }
                    first == typed -> {
                        sheet.dismiss()
                        savePin(card, typed)
                    }
                    else -> {
                        first = ""
                        view.pinField.text = null
                        view.pinTitle.text = "Choose a card PIN"
                        view.pinError.say("Those didn't match. Start again.", view.pinField)
                    }
                }
            }, 180)
        }
    }

    private fun savePin(card: CardModel, pin: String) {
        wallet.child("cards").child(card.cardKey).child("pin").setValue(BCrypt.hashpw(pin, BCrypt.gensalt()))
            .addOnSuccessListener { tell("Card PIN saved") }
            .addOnFailureListener { tell("The PIN wasn't saved. Try again.") }
    }

    private fun askDelete(card: CardModel) {
        val left = if (card.cardKey == mainKey) 0.0 else card.Balnce
        AskSheet.show(
            this, R.drawable.ic_trash, "Delete this card?",
            if (left > 0) "The ${Motion.money(left)} on it moves to your main balance. The card itself can't be brought back."
            else "It can't be brought back.",
            "Delete card", "Keep it"
        ) {
            wallet.get().addOnFailureListener { tell("The card wasn't deleted. Try again.") }
                .addOnSuccessListener { now ->
                    fun at(path: String) = now.child(path).value?.toString()?.toDoubleOrNull() ?: 0.0
                    val changes = mutableMapOf<String, Any?>("cards/${card.cardKey}" to null)
                    val onCard = if (card.cardKey == mainKey) 0.0 else at("cards/${card.cardKey}/Balnce")
                    if (onCard > 0) changes["Balance"] = cents(at("Balance") + onCard)
                    if (card.cardKey == mainKey) changes["mainCardKey"] = null
                    wallet.updateChildren(changes)
                        .addOnFailureListener { tell("The card wasn't deleted. Try again.") }
                }
        }
    }

    private fun tell(message: String) {
        if (!isDestroyed) Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.navigationBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private companion object {
        const val MAX_MAIN_CHANGES = 3
    }
}
