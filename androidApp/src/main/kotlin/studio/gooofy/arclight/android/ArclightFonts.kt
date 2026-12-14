package studio.gooofy.arclight.android

import android.content.res.AssetManager
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import studio.gooofy.arclight.ui.theme.ArclightTypography

private val onestWeights = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)

fun arclightTypography(assets: AssetManager) = ArclightTypography(
    youngSerif = FontFamily(Font("YoungSerif-Regular.ttf", assets)),
    onest = FontFamily(onestWeights.map { onest(assets, it) }),
)

@OptIn(ExperimentalTextApi::class)
private fun onest(assets: AssetManager, weight: FontWeight) =
    Font("Onest.ttf", assets, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))
