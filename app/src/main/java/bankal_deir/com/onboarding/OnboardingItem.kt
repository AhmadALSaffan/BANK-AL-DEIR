package bankal_deir.com.onboarding

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import bankal_deir.com.R

data class OnboardingItem(
    @DrawableRes val image: Int,
    val title: String,
    val description: String,
    /** Enamel tile behind an icon; 0 when [image] is a picture that stands on its own. */
    @DrawableRes val plaque: Int = 0,
    @ColorRes val ink: Int = R.color.porcelain_bright
)
