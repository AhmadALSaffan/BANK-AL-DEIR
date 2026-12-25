package bankal_deir.com.cards

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import bankal_deir.com.R
import bankal_deir.com.common.padForBarsAndKeyboard
import bankal_deir.com.common.setChosen
import bankal_deir.com.databinding.ActivityCreateNewCardBinding
import bankal_deir.com.databinding.ItemCardDesignBinding
import bankal_deir.com.databinding.ItemFeatureBinding
import com.google.firebase.database.FirebaseDatabase
import kotlin.math.roundToInt

/** Every design in one row to swipe through; the network pills jump along it. */
class createNewCard : AppCompatActivity() {
    private lateinit var binding: ActivityCreateNewCardBinding
    private lateinit var carousel: CardCarousel
    private val pills = mutableListOf<TextView>()
    private var fees: Map<String, Int> = emptyMap()
    private var shown = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityCreateNewCardBinding.inflate(layoutInflater)
        hideSystemBars()
        setContentView(binding.root)
        padForBarsAndKeyboard(binding.root)

        CardCatalog.networks.forEach { (network, name) ->
            val pill = TextView(ContextThemeWrapper(this, R.style.ChoicePill), null, 0, R.style.ChoicePill)
            pill.text = name
            pill.setOnClickListener { carousel.goTo(CardCatalog.all.indexOfFirst { it.network == network }) }
            pills += pill
            binding.typeTabs.addView(pill, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = (8 * resources.displayMetrics.density).toInt() })
        }
        binding.designs.adapter = Designs()
        carousel = CardCarousel(binding.designs, R.id.designArt) { page ->
            val index = page.roundToInt().coerceIn(CardCatalog.all.indices)
            // Posing happens during layout, when the texts below must not be changed yet.
            if (index != shown) binding.root.post { show(index) }
            // The words leave with one card and arrive with the next, at the finger's speed.
            binding.heroText.alpha = (1f - 1.8f * kotlin.math.abs(page - index)).coerceIn(0.1f, 1f)
        }
        show(0)

        binding.btnBack.setOnClickListener { finish() }
        binding.btnGetCard.setOnClickListener {
            val design = CardCatalog.all[shown]
            startActivity(
                Intent(this, finalDetailsNewCard::class.java)
                    .putExtra("fullcardname", design.key)
                    .putExtra("fees", feeOf(design))
            )
        }
        FirebaseDatabase.getInstance().getReference("CardsPrice").get()
            .addOnSuccessListener { snapshot ->
                fees = snapshot.children.mapNotNull { fee ->
                    fee.value?.toString()?.toDoubleOrNull()?.toInt()?.let { fee.key.orEmpty() to it }
                }.toMap()
                val again = shown
                shown = -1
                show(again)
            }
            .addOnFailureListener { Log.w("NewCard", "Using the usual fees: ${it.message}") }
    }

    private fun feeOf(design: CardDesign) = fees[design.key] ?: design.usualFee

    private fun show(index: Int) {
        if (index == shown) return
        shown = index
        val design = CardCatalog.all[index]
        val fee = feeOf(design)
        CardCatalog.networks.forEachIndexed { i, (network, _) -> pills[i].setChosen(network == design.network) }
        binding.txtHeroTitle.text = design.title
        binding.txtHeroFee.text = if (fee > 0) "$$fee" else "Free"
        binding.txtHeroDesc.text = describe(design.key)
        binding.btnGetCard.text = "Choose ${design.title}"
        binding.featureList.removeAllViews()
        featuresOf(design).forEach { (icon, text) ->
            ItemFeatureBinding.inflate(layoutInflater, binding.featureList, true).apply {
                featureIcon.setImageResource(icon)
                if (icon !in OWN_COLOURS) {
                    featureIcon.setColorFilter(ContextCompat.getColor(this@createNewCard, R.color.md_theme_primary))
                }
                featureText.text = text
            }
        }
    }

    private fun describe(key: String) = when (key) {
        "visasignaturesy" -> "The Syrian edition of Visa Signature."
        "fatoracashback" -> "Cash back on everything you buy, at home and abroad."
        "visagold", "visasignature", "mastercardplatinum" -> "Better rewards, higher limits and priority support."
        "visatravel" -> "Travel perks and fair exchange rates."
        "discoversecured" -> "Builds your credit history, with a secured limit."
        "fatoradigital" -> "Only in the app, and ready the moment you create it."
        else -> "For everyday shopping, online and in shops."
    }

    private fun featuresOf(design: CardDesign): List<Pair<Int, String>> = buildList {
        when (design.key) {
            "visagold" -> add(R.drawable.visaairport to "25 airport lounges with Visa Airport Companion")
            "visasignature", "visasignaturesy" ->
                add(R.drawable.visaairport to "Over 1,000 airport lounges with Visa Airport Companion")
            "mastercardplatinum" -> add(R.drawable.dragonpass to "Over 1,000 airport lounges with DragonPass")
        }
        if (design.network == "fatora") {
            add(R.drawable.ic_language to "Works across Syria")
        } else {
            add(R.drawable.ic_language to "Accepted worldwide")
            add(R.drawable.google_pay to if (design.network == "discover") "Google Pay" else "Google Pay and Samsung Pay")
        }
        add(R.drawable.ic_contactless to "Contactless")
        if (design.network == "visa" || design.network == "mastercard") {
            add(R.drawable.defence to "3-D Secure for online shopping")
        }
    }

    private class Designs : RecyclerView.Adapter<Designs.Holder>() {
        class Holder(val view: ItemCardDesignBinding) : RecyclerView.ViewHolder(view.root)

        override fun getItemCount() = CardCatalog.all.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val view = ItemCardDesignBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            // The list has no width of its own yet the first time it asks for a card.
            val room = parent.resources.displayMetrics.widthPixels - parent.paddingLeft - parent.paddingRight - view.root.paddingLeft - view.root.paddingRight
            view.designArt.layoutParams.height = (room / 1.6f).toInt()
            return Holder(view)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            holder.view.designArt.showCard(CardCatalog.all[position])
            holder.view.designArt.contentDescription = CardCatalog.all[position].title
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
        val OWN_COLOURS = setOf(R.drawable.google_pay, R.drawable.visaairport, R.drawable.dragonpass)
    }
}
