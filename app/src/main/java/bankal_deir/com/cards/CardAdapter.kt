package bankal_deir.com.cards

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import bankal_deir.com.R
import bankal_deir.com.common.Motion
import bankal_deir.com.common.copyWithTick
import bankal_deir.com.databinding.CardFacesBinding
import bankal_deir.com.databinding.CardItemBinding

/** Fills both printed sides of a card. */
fun CardFacesBinding.show(card: CardModel) {
    cardArtImage.showCard(CardCatalog.find(card.cardname))
    cardArtImage.contentDescription =
        "${CardCatalog.find(card.cardname).title} ending ${card.cardnumber.takeLast(4)}"
    backNumber.text = card.cardnumber
    backExpiry.text = card.cardexp
    backCvv.text = card.cardcvv
    backHolder.text = card.cardholder
    lockOverlay.visibility = if (card.locked) View.VISIBLE else View.GONE
    copyNumber.setOnClickListener { copyWithTick("Card number", card.cardnumber.replace(" ", ""), copyNumber) }
}

class CardAdapter(private val actions: Actions) : RecyclerView.Adapter<CardAdapter.Holder>() {

    interface Actions {
        fun fill(card: CardModel)
        fun lock(card: CardModel)
        fun more(card: CardModel)
    }

    private var cards: List<CardModel> = emptyList()
    private var mainKey = ""
    private var walletBalance = 0.0
    private val turned = mutableSetOf<String>()

    /** The main card shows the wallet's balance instead of its own. */
    fun show(newCards: List<CardModel>, mainKey: String, walletBalance: Double) {
        if (newCards == cards && mainKey == this.mainKey && walletBalance == this.walletBalance) return
        val sameCards = newCards.map { it.cardKey } == cards.map { it.cardKey }
        cards = newCards
        this.mainKey = mainKey
        this.walletBalance = walletBalance
        // A changed balance or lock updates in place; only a changed set redraws the carousel.
        if (sameCards) notifyItemRangeChanged(0, cards.size, UPDATE) else notifyDataSetChanged()
    }

    class Holder(val view: CardItemBinding) : RecyclerView.ViewHolder(view.root)

    override fun getItemCount() = cards.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(CardItemBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val card = cards[position]
        // A reused label must not roll from the previous card's balance.
        holder.view.cardBalance.setTag(R.id.motion_money, balanceOf(card))
        holder.view.cardBalance.text = Motion.money(balanceOf(card))
        holder.view.faces.flipCard.face(card.cardKey in turned)
        fill(holder, card)
    }

    override fun onBindViewHolder(holder: Holder, position: Int, payloads: MutableList<Any>) {
        if (payloads.isEmpty()) return onBindViewHolder(holder, position)
        fill(holder, cards[position])
        Motion.rollMoney(holder.view.cardBalance, balanceOf(cards[position]))
    }

    private fun balanceOf(card: CardModel) = if (isMain(card)) walletBalance else card.Balnce
    private fun isMain(card: CardModel) = card.cardKey.isNotEmpty() && card.cardKey == mainKey

    private fun fill(holder: Holder, card: CardModel) = with(holder.view) {
        faces.show(card)
        cardTitle.text = CardCatalog.find(card.cardname).title
        cardLast4.text = "•••• ${card.cardnumber.takeLast(4)}" + if (isMain(card)) "   Main card" else ""
        labelTurn(showLabel, card.cardKey in turned)
        lockLabel.text = if (card.locked) "Unlock" else "Lock"

        val turn = View.OnClickListener {
            if (!turned.remove(card.cardKey)) turned.add(card.cardKey)
            labelTurn(showLabel, card.cardKey in turned)
            faces.flipCard.flip()
        }
        faces.flipCard.setOnClickListener(turn)
        actionShow.setOnClickListener(turn)
        actionFill.setOnClickListener { actions.fill(card) }
        actionLock.setOnClickListener { actions.lock(card) }
        actionMore.setOnClickListener { actions.more(card) }
    }

    private fun labelTurn(label: TextView, back: Boolean) {
        label.text = if (back) "Hide" else "Details"
    }

    private companion object {
        const val UPDATE = "update"
    }
}
