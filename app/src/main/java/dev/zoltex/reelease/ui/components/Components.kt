package dev.zoltex.reelease.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.zoltex.reelease.R
import dev.zoltex.reelease.ui.theme.Palette
import dev.zoltex.reelease.ui.theme.sans
import dev.zoltex.reelease.ui.theme.serif

enum class ButtonStyle { Primary, Quiet, Link }

@Composable
fun Modifier.pressable(enabled: Boolean = true, role: Role = Role.Button, onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && enabled) 0.97f else 1f, tween(120), label = "press")
    return this
        .scale(scale)
        .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = role, onClick = onClick)
}

@Composable
fun ReeleaseButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.Primary,
    enabled: Boolean = true,
    @DrawableRes icon: Int? = null,
) {
    val (background, content) = when (style) {
        ButtonStyle.Primary -> Palette.Cream to Palette.OnCream
        ButtonStyle.Quiet -> Palette.SurfaceActive to Palette.TextSoft
        ButtonStyle.Link -> Color.Transparent to Palette.TextSecondary
    }
    val height = if (style == ButtonStyle.Link) 44.dp else 54.dp
    val fontSize = if (style == ButtonStyle.Link) 14 else 15
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(18.dp))
            .background(background)
            .pressable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Image(painterResource(icon), null, Modifier.size(18.dp), colorFilter = ColorFilter.tint(content))
            Spacer(Modifier.width(8.dp))
        }
        OneLine(text, sans(fontSize, FontWeight.Bold, content), fontSize)
    }
}

@Composable
fun OneLine(text: String, style: TextStyle, maxSize: Int, modifier: Modifier = Modifier) {
    BasicText(
        text = text,
        modifier = modifier,
        style = style,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = maxSize.sp, stepSize = 0.5.sp),
    )
}

@Composable
fun ScreenColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Palette.Bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(start = 22.dp, end = 22.dp, top = 8.dp, bottom = 26.dp),
        content = content,
    )
}

@Composable
fun Flower(size: Dp, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "sway")
    val angle by transition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(3000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "angle",
    )
    Image(painterResource(R.drawable.flower), null, modifier.size(size).rotate(angle))
}

@Composable
fun PageDots(selected: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(bottom = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        repeat(3) { index ->
            val on = index == selected
            Box(
                Modifier
                    .size(width = if (on) 20.dp else 6.dp, height = 6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (on) Palette.Cream else Palette.Line),
            )
        }
    }
}

@Composable
fun Title(text: String, modifier: Modifier = Modifier, size: Int = 30) {
    Text(text, modifier, style = serif(size, lineHeight = 1.15f))
}

@Composable
fun Toggle(checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean = true) {
    val knob by animateDpAsState(if (checked) 23.dp else 3.dp, tween(200), label = "knob")
    val track by animateColorAsState(if (checked) Palette.Cream else Palette.ToggleOff, tween(200), label = "track")
    val dot by animateColorAsState(if (checked) Palette.OnCream else Palette.KnobOff, tween(200), label = "dot")
    ToggleShape(
        knob = knob,
        track = track,
        dot = dot,
        modifier = Modifier.pressable(enabled = enabled, role = Role.Switch) { onCheckedChange(!checked) },
        alpha = if (enabled) 1f else 0.4f,
    )
}

@Composable
private fun ToggleShape(knob: Dp, track: Color, dot: Color, modifier: Modifier = Modifier, alpha: Float = 1f) {
    Box(
        modifier
            .size(48.dp, 28.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(track.copy(alpha = track.alpha * alpha)),
    ) {
        Box(
            Modifier
                .offset(x = knob, y = 3.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(dot.copy(alpha = dot.alpha * alpha)),
        )
    }
}

@Composable
fun SquareIconButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Palette.Surface)
            .pressable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(icon), description, Modifier.size(20.dp), colorFilter = ColorFilter.tint(Palette.TextSoft))
    }
}

@Composable
fun BackHeader(title: String, backDescription: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SquareIconButton(R.drawable.ic_arrow_left, backDescription, onBack)
        Text(title, style = serif(26, lineHeight = 1.15f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(text, Modifier.padding(start = 4.dp, end = 4.dp, top = 22.dp, bottom = 10.dp), style = sans(13, FontWeight.Bold, Palette.TextSecondary))
}

@Composable
fun ListCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Palette.Surface),
        content = content,
    )
}

@Composable
fun ListRow(
    title: String,
    leading: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
    divider: Boolean,
    onClick: (() -> Unit)? = null,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Palette.Well),
                contentAlignment = Alignment.Center,
            ) { leading() }
            Text(
                title,
                Modifier.weight(1f),
                style = sans(14, FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            trailing()
        }
        if (divider) Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Line))
    }
}

@Composable
fun RowIcon(@DrawableRes icon: Int) {
    Image(painterResource(icon), null, Modifier.size(19.dp), colorFilter = ColorFilter.tint(Palette.Cream))
}

@Composable
fun Chevron() {
    Image(painterResource(R.drawable.ic_chevron_right), null, Modifier.size(18.dp), colorFilter = ColorFilter.tint(Palette.TextSecondary))
}

@Composable
fun Sheet(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(Palette.Surface)
            .border(1.dp, Palette.Line, RoundedCornerShape(32.dp))
            .padding(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

@Composable
fun SheetActions(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
}

@Composable
fun SheetBody(text: String) {
    Text(text, style = sans(14, FontWeight.SemiBold, Palette.TextSoft, lineHeight = 1.5f))
}
