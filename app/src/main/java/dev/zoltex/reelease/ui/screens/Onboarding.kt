package dev.zoltex.reelease.ui.screens

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.zoltex.reelease.R
import dev.zoltex.reelease.data.TargetApp
import dev.zoltex.reelease.ui.components.AppIcon
import dev.zoltex.reelease.ui.components.Flower
import dev.zoltex.reelease.ui.components.PageDots
import dev.zoltex.reelease.ui.components.ReeleaseButton
import dev.zoltex.reelease.ui.components.ScreenColumn
import dev.zoltex.reelease.ui.components.Title
import dev.zoltex.reelease.ui.components.pressable
import dev.zoltex.reelease.ui.theme.Palette
import dev.zoltex.reelease.ui.theme.sans
import dev.zoltex.reelease.ui.theme.serif

private data class Language(val tag: String, @StringRes val name: Int, @DrawableRes val flag: Int)

private val languages = listOf(
    Language("fr", R.string.language_fr, R.drawable.flag_fr),
    Language("en", R.string.language_en, R.drawable.flag_gb),
    Language("de", R.string.language_de, R.drawable.flag_de),
)

@Composable
fun LanguageScreen(selected: String, onSelect: (String) -> Unit, onContinue: () -> Unit) {
    ScreenColumn {
        Title(stringResource(R.string.language_title), Modifier.padding(top = 18.dp, bottom = 26.dp))
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        ) {
            languages.forEach { language ->
                val on = language.tag == selected
                val shape = RoundedCornerShape(20.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .clip(shape)
                        .background(if (on) Palette.SurfaceActive else Palette.Surface)
                        .border(1.dp, if (on) Palette.Cream else Palette.Line, shape)
                        .pressable(role = Role.RadioButton) { onSelect(language.tag) }
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Image(painterResource(language.flag), null, Modifier.size(34.dp))
                    Text(stringResource(language.name), style = sans(15, FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Box(Modifier.padding(top = 18.dp)) {
            ReeleaseButton(stringResource(R.string.action_continue), onContinue)
        }
    }
}

@Composable
fun WelcomeScreen(onStart: () -> Unit) {
    ScreenColumn {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Flower(96.dp)
            Text(
                stringResource(R.string.app_name),
                style = serif(52, FontWeight.Medium, Palette.Cream, lineHeight = 1.05f),
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
        PageDots(0)
        ReeleaseButton(stringResource(R.string.welcome_start), onStart)
    }
}

@Composable
fun AppsScreen(
    installed: Map<TargetApp, String?>,
    selected: Set<TargetApp>,
    onToggle: (TargetApp) -> Unit,
    onContinue: () -> Unit,
) {
    ScreenColumn {
        Title(stringResource(R.string.apps_title), Modifier.padding(top = 18.dp, bottom = 26.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TargetApp.entries.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { app ->
                        AppTile(app, installed[app], app in selected, Modifier.weight(1f)) { onToggle(app) }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        PageDots(1)
        ReeleaseButton(stringResource(R.string.action_continue), onContinue, enabled = selected.isNotEmpty())
    }
}

@Composable
private fun AppTile(app: TargetApp, packageName: String?, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val available = packageName != null
    val on = selected && available
    val shape = RoundedCornerShape(28.dp)
    val label = stringResource(app.label)
    val state = stringResource(
        when {
            !available -> R.string.app_state_missing
            on -> R.string.app_state_selected
            else -> R.string.app_state_unselected
        },
    )
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .alpha(if (available) 1f else 0.4f)
            .clip(shape)
            .background(if (on) Palette.SurfaceActive else Palette.Surface)
            .border(1.dp, if (on) Palette.Cream else Palette.Line, shape)
            .pressable(enabled = available, role = Role.Checkbox, onClick = onClick)
            .semantics {
                contentDescription = label
                stateDescription = state
            },
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(app, 46.dp, active = on)
        if (available) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(14.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (on) Palette.Cream else Palette.Surface)
                    .border(1.5.dp, if (on) Palette.Cream else Palette.Line, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (on) {
                    Image(painterResource(R.drawable.ic_check), null, Modifier.size(14.dp), colorFilter = ColorFilter.tint(Palette.OnCream))
                }
            }
        }
    }
}

@Composable
fun PermissionScreen(onOpenSettings: () -> Unit) {
    ScreenColumn {
        Title(stringResource(R.string.permission_title), Modifier.padding(top = 18.dp, bottom = 22.dp))
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
        ) {
            GuideStep(1, stringResource(R.string.permission_step_1), R.drawable.guide_installed)
            GuideStep(2, stringResource(R.string.permission_step_2), R.drawable.guide_service)
            GuideStep(3, stringResource(R.string.permission_step_3), R.drawable.guide_switch)
        }
        PageDots(2)
        ReeleaseButton(stringResource(R.string.permission_open), onOpenSettings, icon = R.drawable.ic_external_link)
    }
}

@Composable
private fun GuideStep(number: Int, text: String, @DrawableRes image: Int) {
    val shape = RoundedCornerShape(18.dp)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Step(number, text)
        Image(
            painterResource(image),
            null,
            Modifier.fillMaxWidth().clip(shape).border(1.dp, Palette.Line, shape),
            contentScale = ContentScale.FillWidth,
        )
    }
}

@Composable
private fun Step(number: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(
            Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(Palette.Surface),
            contentAlignment = Alignment.Center,
        ) {
            Text(number.toString(), style = sans(13, FontWeight.Bold, Palette.Cream))
        }
        Text(text, style = sans(14, FontWeight.SemiBold, Palette.TextSoft))
    }
}
