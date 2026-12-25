package bankal_deir.com.cards

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import bankal_deir.com.common.Motion
import bankal_deir.com.common.padForBarsAndKeyboard
import bankal_deir.com.common.say
import bankal_deir.com.databinding.ActivityFinalDetailsNewCardBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.FirebaseDatabase
import java.util.Calendar

/** The last look before paying for a new card. */
class finalDetailsNewCard : AppCompatActivity() {
    private lateinit var binding: ActivityFinalDetailsNewCardBinding
    private lateinit var design: CardDesign
    private val db = FirebaseDatabase.getInstance()
    private val uid = FirebaseAuth.getInstance().uid.orEmpty()
    private var fee = 0
    private var total = 0.0
    private var holder = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityFinalDetailsNewCardBinding.inflate(layoutInflater)
        hideSystemBars()
        setContentView(binding.root)
        padForBarsAndKeyboard(binding.root)

        design = CardCatalog.find(intent.getStringExtra("fullcardname").orEmpty())
        fee = intent.getIntExtra("fees", 0)
        val tax = fee * TAX
        total = Math.round((fee + tax) * 100) / 100.0
        binding.imgCard.showCard(design)
        binding.txtCardVariant.text = design.title
        binding.txtFirstPrice.text = Motion.money(fee.toDouble())
        binding.txtTax.text = Motion.money(tax)
        binding.txtTotalPrice.text = Motion.money(total)

        binding.btnBack.setOnClickListener { finish() }
        binding.checkBox2.setOnCheckedChangeListener { _, _ -> binding.createError.say(null) }
        binding.btnCreate.setOnClickListener { create() }
        busy(false)
        loadOwner()
    }

    private fun loadOwner() {
        if (uid.isEmpty()) return
        db.getReference("users").child(uid).get().addOnSuccessListener { user ->
            if (isDestroyed) return@addOnSuccessListener
            holder = nameOf(user)
            binding.txtCardName.text = holder
            val walletId = user.child("walletId").value?.toString().orEmpty()
            if (walletId.isEmpty() || total <= 0) return@addOnSuccessListener
            db.getReference("wallets").child(walletId).child("Balance").get().addOnSuccessListener {
                val balance = it.value?.toString()?.toDoubleOrNull() ?: 0.0
                binding.txtFrom.text = "From your balance of ${Motion.money(balance)}"
            }
        }
    }

    private fun nameOf(user: DataSnapshot) = listOf("firstName", "lastName")
        .mapNotNull { user.child(it).value?.toString()?.trim() }.filter { it.isNotEmpty() }.joinToString(" ")

    private fun create() {
        if (!binding.checkBox2.isChecked) {
            return binding.createError.say("Agree to the card terms first.", binding.checkBox2)
        }
        // Off until there is an answer: a second tap here used to pay twice.
        busy(true)
        db.getReference("users").child(uid).get().addOnFailureListener(::failed).addOnSuccessListener { user ->
            val walletId = user.child("walletId").value?.toString().orEmpty()
            if (walletId.isEmpty()) return@addOnSuccessListener stop("Your account isn't ready for a card yet.")
            val wallet = db.getReference("wallets").child(walletId)
            wallet.get().addOnFailureListener(::failed).addOnSuccessListener { now ->
                val balance = now.child("Balance").value?.toString()?.toDoubleOrNull() ?: 0.0
                if (balance < total) {
                    return@addOnSuccessListener stop("You have ${Motion.money(balance)}, which isn't enough.")
                }
                val card = newCard(nameOf(user))
                // The first free name. Counting the cards could reuse a name after one was deleted.
                val key = generateSequence(1) { it + 1 }.map { "card$it" }
                    .first { !now.child("cards").hasChild(it) }
                // Paid and created in the same write: never one without the other.
                val changes = mutableMapOf<String, Any>("cards/$key" to card)
                if (total > 0) changes["Balance"] = Math.round((balance - total) * 100) / 100.0
                wallet.updateChildren(changes).addOnFailureListener(::failed).addOnSuccessListener {
                    val next = Intent(this, cardShowDetailsAfterCreate::class.java)
                    listOf("cardnumber", "cardholder", "cardexp", "cardcvv", "cardname")
                        .forEach { next.putExtra(it, card[it].toString()) }
                    startActivity(next)
                    finish()
                }
            }
        }
    }

    private fun newCard(name: String): Map<String, Any> {
        val first = when (design.network) {
            "mastercard" -> "5"
            "discover" -> "3"
            "fatora" -> "9"
            else -> "4"
        }
        val number = (first + (1..15).map { ('0'..'9').random() }.joinToString("")).chunked(4).joinToString(" ")
        val year = Calendar.getInstance().get(Calendar.YEAR) + (1..5).random()
        return mapOf(
            "cardnumber" to number,
            "cardholder" to name,
            "cardexp" to "%02d/%02d".format(java.util.Locale.US, (1..12).random(), year % 100),
            "cardcvv" to (100..999).random().toString(),
            "cardname" to design.key,
            "cardtype" to design.network,
            "variant" to design.title,
            "fees" to fee,
            "Balnce" to 0.0
        )
    }

    private fun failed(error: Exception) {
        Log.e("NewCard", "Card was not created", error)
        stop("The card wasn't created. Nothing was taken.")
    }

    private fun stop(message: String) {
        if (isDestroyed) return
        busy(false)
        binding.createError.say(message)
    }

    private fun busy(yes: Boolean) {
        binding.btnCreate.isEnabled = !yes
        binding.btnCreate.text = when {
            yes -> "Creating…"
            total > 0 -> "Pay ${Motion.money(total)}"
            else -> "Create card"
        }
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.navigationBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private companion object {
        const val TAX = 0.15
    }
}
