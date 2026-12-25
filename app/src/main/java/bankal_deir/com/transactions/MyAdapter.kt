package bankal_deir.com.transactions

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import bankal_deir.com.Fatora.Data.PaymentTransaction
import bankal_deir.com.R
import bankal_deir.com.ShowTransaction.ShowTransaction
import bankal_deir.com.databinding.TrasnactionItemBinding

/** Transaction rows. With [byDay], a heading sits above the first one of each day. */
class MyAdapter(
    initial: List<PaymentTransaction>,
    private val byDay: Boolean = false
) : RecyclerView.Adapter<MyAdapter.MyViewHolder>() {

    private class Row(val tx: PaymentTransaction, val heading: String?)

    private var rows: List<Row> = rowsFor(initial)

    private fun rowsFor(list: List<PaymentTransaction>): List<Row> {
        var last: String? = null
        return list.map { tx ->
            val day = if (byDay) TransactionDates.day(tx.time()) else null
            Row(tx, day.takeIf { it != last }).also { last = day }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        MyViewHolder(TrasnactionItemBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: MyViewHolder, position: Int) {
        val row = rows[position]
        val tx = row.tx
        val kind = tx.kind()
        val view = holder.view
        val context = view.root.context

        view.dayHeader.text = row.heading
        view.dayHeader.visibility = if (row.heading == null) View.GONE else View.VISIBLE

        // Green and orange mean received and spent; moving your own money is neither.
        val ink = ContextCompat.getColor(
            context,
            when (kind.direction) {
                Direction.IN -> R.color.signal_green
                Direction.OUT -> R.color.signal_orange
                Direction.OWN -> R.color.md_theme_onSurface
            }
        )
        view.trType.text = kind.label
        view.trAmount.text = tx.signedAmount()
        view.trAmount.setTextColor(ink)
        view.trDate.text = detail(tx)
        view.outlineBox.setImageResource(kind.icon)
        // The Google Pay mark keeps its own colours.
        ImageViewCompat.setImageTintList(
            view.outlineBox,
            if (kind.icon == R.drawable.google_pay) null else ColorStateList.valueOf(ink)
        )
        view.txRow.setOnClickListener { context.startActivity(ShowTransaction.intent(context, tx)) }
    }

    /** When it happened, and who was paid if we know. */
    private fun detail(tx: PaymentTransaction): String {
        val time = tx.time()
        val at = if (byDay && time != 0L) TransactionDates.clock(time) else TransactionDates.short(tx)
        val who = listOf(tx.provider, tx.company, tx.university, tx.reason).firstOrNull { it.isNotBlank() }
        return if (who == null) at else "$at, $who"
    }

    override fun getItemCount() = rows.size

    fun updateData(newList: List<PaymentTransaction>) {
        val old = rows
        val new = rowsFor(newList)
        val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize() = old.size
            override fun getNewListSize() = new.size
            override fun areItemsTheSame(o: Int, n: Int) =
                old[o].tx.transactionNumber == new[n].tx.transactionNumber
            override fun areContentsTheSame(o: Int, n: Int) =
                old[o].tx == new[n].tx && old[o].heading == new[n].heading
        })
        rows = new
        diff.dispatchUpdatesTo(this)
    }

    class MyViewHolder(val view: TrasnactionItemBinding) : RecyclerView.ViewHolder(view.root)
}
