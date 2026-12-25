package bankal_deir.com.cards

import android.widget.ImageView
import androidx.annotation.DrawableRes
import bankal_deir.com.R
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy

/** One card design the bank issues. [key] is what the database calls it. */
class CardDesign(
    val key: String,
    val title: String,
    val network: String,
    val usualFee: Int,
    @DrawableRes val art: Int
)

object CardCatalog {
    val networks = listOf("visa" to "Visa", "mastercard" to "Mastercard", "discover" to "Discover", "fatora" to "Fatora")

    val all = listOf(
        CardDesign("visaclassic", "Visa Classic", "visa", 25, R.drawable.visaclassic),
        CardDesign("visagold", "Visa Gold", "visa", 60, R.drawable.visagold),
        CardDesign("visasignature", "Visa Signature", "visa", 150, R.drawable.visasignature),
        CardDesign("visasignaturesy", "Visa Signature SY", "visa", 200, R.drawable.visasignaturesy),
        CardDesign("visatravel", "Visa Travel", "visa", 40, R.drawable.visatravel),
        CardDesign("mastercardclassic", "Mastercard Classic", "mastercard", 25, R.drawable.mastercardclassic),
        CardDesign("mastercardplatinum", "Mastercard Platinum", "mastercard", 60, R.drawable.mastercardplatinum),
        CardDesign("discoverregular", "Discover Regular", "discover", 15, R.drawable.discoverregular),
        CardDesign("discoversecured", "Discover Secured", "discover", 60, R.drawable.discoversecured),
        CardDesign("fatoradigital", "Fatora Digital", "fatora", 0, R.drawable.fatoradigital),
        CardDesign("fatoraclassic", "Fatora Classic", "fatora", 0, R.drawable.fatoraclassic),
        CardDesign("fatoracashback", "Fatora Cash Back", "fatora", 10, R.drawable.fatoracashback)
    )

    /** Stored names vary in spacing and spelling ("visa classic", "discover reguler"). */
    fun find(name: String): CardDesign {
        val key = name.lowercase().filter { it.isLetter() }
            .replace("reguler", "regular").replace("travle", "travel")
        return all.firstOrNull { it.key == key }
            ?: all.filter { key.startsWith(it.key) }.maxByOrNull { it.key.length }
            ?: when {
                "visa" in key -> all.first { it.key == "visaclassic" }
                "master" in key -> all.first { it.key == "mastercardclassic" }
                "discover" in key -> all.first { it.key == "discoverregular" }
                else -> all.first { it.key == "fatoraclassic" }
            }
    }
}

/**
 * The artwork files are up to 4096 px wide; this decodes them at the size they are shown. Never
 * from disk: Glide files them by resource number, and an app update can give a number to another card.
 */
fun ImageView.showArt(@DrawableRes art: Int) {
    Glide.with(this).load(art).diskCacheStrategy(DiskCacheStrategy.NONE).into(this)
}

fun ImageView.showCard(design: CardDesign) = showArt(design.art)
