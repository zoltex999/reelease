package dev.zoltex.reelease.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import dev.zoltex.reelease.R
import dev.zoltex.reelease.data.TargetApp
import dev.zoltex.reelease.ui.theme.Palette

@DrawableRes
private fun glyph(app: TargetApp): Int = when (app) {
    TargetApp.INSTAGRAM -> R.drawable.ic_brand_instagram
    TargetApp.YOUTUBE -> R.drawable.ic_brand_youtube
    TargetApp.TIKTOK -> R.drawable.ic_brand_tiktok
    TargetApp.SNAPCHAT -> R.drawable.ic_brand_snapchat
    TargetApp.FACEBOOK -> R.drawable.ic_brand_facebook
}

@Composable
fun AppIcon(app: TargetApp, size: Dp, active: Boolean = true) {
    Box(
        modifier = Modifier
            .size(size)
            .background(if (active) Palette.Cream else Palette.Bar, RoundedCornerShape(size * 0.28f)),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(glyph(app)),
            contentDescription = null,
            modifier = Modifier.size(size * 0.62f),
            colorFilter = ColorFilter.tint(if (active) Palette.OnCream else Palette.TextSoft),
        )
    }
}
