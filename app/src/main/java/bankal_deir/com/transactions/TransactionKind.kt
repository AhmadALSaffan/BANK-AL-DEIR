package bankal_deir.com.transactions

import androidx.annotation.DrawableRes
import bankal_deir.com.Fatora.Data.PaymentTransaction
import bankal_deir.com.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Which way the money went, seen from the signed-in person. */
enum class Direction { IN, OUT, OWN }

class TransactionKind(val label: String, @DrawableRes val icon: Int, val direction: Direction)

/** The first three characters of a transaction number say what it is. */
fun PaymentTransaction.kind(): TransactionKind = when (transactionNumber.take(3)) {
    "PLP" -> TransactionKind("Added money", R.drawable.google_pay, Direction.IN)
    "TRF" -> TransactionKind("Between your cards", R.drawable.ic_payment, Direction.OWN)
    "SYP" ->
        if (senderUserId == FirebaseAuth.getInstance().uid) {
            TransactionKind("Sent", R.drawable.ic_send_transfer, Direction.OUT)
        } else {
            TransactionKind("Received", R.drawable.ic_receive_income, Direction.IN)
        }
    "SUN" -> TransactionKind("Tuition", R.drawable.ic_student, Direction.OUT)
    "SUF" -> TransactionKind("University fine", R.drawable.ic_fine, Direction.OUT)
    "SUH" -> TransactionKind("Hostel fees", R.drawable.ic_hostel, Direction.OUT)
    "SGI" -> TransactionKind("New passport", R.drawable.ic_passport, Direction.OUT)
    "SGF" -> TransactionKind("Immigration fine", R.drawable.ic_government, Direction.OUT)
    "SGD" -> TransactionKind("New ID card", R.drawable.ic_id_card, Direction.OUT)
    "SMP" -> TransactionKind("Mobile bill", R.drawable.ic_bill, Direction.OUT)
    "SMR" -> TransactionKind("Mobile top-up", R.drawable.ic_refill, Direction.OUT)
    "SEL" -> TransactionKind("Electricity", R.drawable.ic_electricity, Direction.OUT)
    else -> TransactionKind("Transaction", R.drawable.ic_send_transfer, Direction.OUT)
}

/** True for anything paid on the Bills tab. */
fun PaymentTransaction.isBill() =
    transactionNumber.take(2) in setOf("SU", "SG", "SM", "SE")

fun PaymentTransaction.signedAmount(): String {
    val amount = bankal_deir.com.common.Motion.money(amount)
    return when (kind().direction) {
        Direction.IN -> "+$amount"
        Direction.OUT -> "-$amount"
        Direction.OWN -> amount
    }
}

/** Stored dates are text written in the phone's own locale; 0 when unreadable. */
fun PaymentTransaction.time(): Long {
    for (locale in listOf(Locale.getDefault(), Locale.US)) {
        val parsed = runCatching { SimpleDateFormat("dd/MM/yyyy HH:mm:ss", locale).parse(date) }.getOrNull()
        if (parsed != null) return parsed.time
    }
    return 0L
}

object TransactionDates {
    private fun format(pattern: String, time: Long) = SimpleDateFormat(pattern, Locale.ENGLISH).format(Date(time))

    private fun daysAgo(time: Long): Int {
        fun day(at: Long) = Calendar.getInstance().apply {
            timeInMillis = at
            set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return Math.round((day(System.currentTimeMillis()) - day(time)) / 86_400_000.0).toInt()
    }

    /** "Today", "Yesterday", "18 December", "18 December 2025". */
    fun day(time: Long): String = when {
        time == 0L -> "Earlier"
        daysAgo(time) == 0 -> "Today"
        daysAgo(time) == 1 -> "Yesterday"
        format("yyyy", time) == format("yyyy", System.currentTimeMillis()) -> format("d MMMM", time)
        else -> format("d MMMM yyyy", time)
    }

    fun clock(time: Long): String = format("HH:mm", time)

    /** One line for lists without day headings: "Today, 14:05". */
    fun short(tx: PaymentTransaction): String {
        val time = tx.time()
        return if (time == 0L) tx.date else "${day(time)}, ${clock(time)}"
    }

    fun long(tx: PaymentTransaction): String {
        val time = tx.time()
        return if (time == 0L) tx.date else format("d MMMM yyyy, HH:mm", time)
    }
}

/** Finds the signed-in person's wallet once, so money sent to it can be recognised as theirs. */
object MyWallet {
    private var owner = ""
    private var id = ""

    fun find(onFound: (uid: String, walletId: String) -> Unit) {
        val uid = FirebaseAuth.getInstance().uid ?: return
        if (owner == uid && id.isNotEmpty()) return onFound(uid, id)
        FirebaseDatabase.getInstance().getReference("users").child(uid).child("walletId").get()
            .addOnCompleteListener { task ->
                owner = uid
                id = if (task.isSuccessful) task.result?.value?.toString().orEmpty() else ""
                onFound(uid, id)
            }
    }
}

fun PaymentTransaction.belongsTo(uid: String, walletId: String) =
    senderUserId == uid || receiverWalletID == uid ||
        (walletId.isNotEmpty() && receiverWalletID == walletId)
