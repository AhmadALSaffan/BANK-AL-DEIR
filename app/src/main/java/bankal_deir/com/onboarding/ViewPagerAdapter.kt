package bankal_deir.com.onboarding

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import bankal_deir.com.cards.showArt
import bankal_deir.com.databinding.ItemOnboardingBinding
import com.bumptech.glide.Glide

/** Each page puts one thing in front of the bridge that all three share. */
class ViewPagerAdapter(private val items: List<OnboardingItem>) :
    RecyclerView.Adapter<ViewPagerAdapter.Page>() {

    class Page(val view: ItemOnboardingBinding) : RecyclerView.ViewHolder(view.root)

    override fun getItemCount() = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Page(ItemOnboardingBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Page, position: Int): Unit = with(holder.view) {
        val item = items[position]
        val dp = root.resources.displayMetrics.density
        tvTitle.text = item.title
        tvDescription.text = item.description
        if (item.plaque == 0) {
            // A real card, held at a slight angle.
            size(ivOnboarding, (250 * dp).toInt(), (156 * dp).toInt())
            ivOnboarding.background = null
            ivOnboarding.setPadding(0, 0, 0, 0)
            ivOnboarding.clearColorFilter()
            ivOnboarding.scaleType = ImageView.ScaleType.FIT_XY
            ivOnboarding.rotation = -7f
            ivOnboarding.showArt(item.image)
        } else {
            size(ivOnboarding, (148 * dp).toInt(), (148 * dp).toInt())
            ivOnboarding.setBackgroundResource(item.plaque)
            val pad = (36 * dp).toInt()
            ivOnboarding.setPadding(pad, pad, pad, pad)
            ivOnboarding.rotation = 0f
            Glide.with(ivOnboarding).clear(ivOnboarding)
            ivOnboarding.setImageResource(item.image)
            ivOnboarding.setColorFilter(ContextCompat.getColor(root.context, item.ink))
        }
    }

    private fun size(view: ImageView, width: Int, height: Int) {
        view.layoutParams = (view.layoutParams as FrameLayout.LayoutParams).also {
            it.width = width
            it.height = height
        }
    }
}
