package dev.zoltex.reelease.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.zoltex.reelease.R
import dev.zoltex.reelease.data.DmMode
import dev.zoltex.reelease.data.Settings
import dev.zoltex.reelease.data.TargetApp
import dev.zoltex.reelease.ui.components.AppIcon
import dev.zoltex.reelease.ui.components.BackHeader
import dev.zoltex.reelease.ui.components.ButtonStyle
import dev.zoltex.reelease.ui.components.Chevron
import dev.zoltex.reelease.ui.components.ListCard
import dev.zoltex.reelease.ui.components.ListRow
import dev.zoltex.reelease.ui.components.OneLine
import dev.zoltex.reelease.ui.components.ReeleaseButton
import dev.zoltex.reelease.ui.components.RowIcon
import dev.zoltex.reelease.ui.components.ScreenColumn
import dev.zoltex.reelease.ui.components.SectionLabel
import dev.zoltex.reelease.ui.components.Toggle
import dev.zoltex.reelease.ui.components.pressable
import dev.zoltex.reelease.ui.theme.Palette
import dev.zoltex.reelease.ui.theme.sans

@Composable
fun SettingsScreen(
    settings: Settings,
    installed: Map<TargetApp, String?>,
    paused: Boolean,
    onBack: () -> Unit,
    onInstagram: () -> Unit,
    onToggleApp: (TargetApp, Boolean) -> Unit,
    onLanguage: () -> Unit,
    onPause: () -> Unit,
) {
    ScreenColumn {
        BackHeader(stringResource(R.string.settings_title), stringResource(R.string.action_back), onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            ListCard {
                TargetApp.entries.forEachIndexed { index, app ->
                    val packageName = installed[app]
                    val divider = index < TargetApp.entries.lastIndex
                    if (app == TargetApp.INSTAGRAM) {
                        ListRow(
                            title = stringResource(app.label),
                            leading = { AppIcon(app, 26.dp, active = packageName != null) },
                            trailing = { Chevron() },
                            divider = divider,
                            onClick = onInstagram.takeIf { packageName != null },
                        )
                    } else {
                        ListRow(
                            title = stringResource(app.label),
                            leading = { AppIcon(app, 26.dp, active = packageName != null) },
                            trailing = {
                                Toggle(packageName != null && settings.protects(app), { onToggleApp(app, it) }, enabled = packageName != null)
                            },
                            divider = divider,
                        )
                    }
                }
            }
            SectionLabel(stringResource(R.string.settings_general))
            ListCard {
                ListRow(
                    title = stringResource(R.string.settings_language),
                    leading = { RowIcon(R.drawable.ic_languages) },
                    trailing = { Chevron() },
                    divider = false,
                    onClick = onLanguage,
                )
            }
        }
        if (!paused) ReeleaseButton(stringResource(R.string.settings_pause), onPause, style = ButtonStyle.Link)
    }
}

@Composable
fun InstagramScreen(
    settings: Settings,
    onBack: () -> Unit,
    onReelsTab: (Boolean) -> Unit,
    onExplore: (Boolean) -> Unit,
    onFeedReels: (Boolean) -> Unit,
    onFeedVideosOnly: (Boolean) -> Unit,
    onDmMode: (DmMode) -> Unit,
) {
    ScreenColumn {
        BackHeader(stringResource(R.string.app_instagram), stringResource(R.string.action_back), onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            ListCard {
                ListRow(
                    title = stringResource(R.string.instagram_reels_tab),
                    leading = { RowIcon(R.drawable.ic_clapperboard) },
                    trailing = { Toggle(settings.igReelsTab, onReelsTab) },
                    divider = true,
                )
                ListRow(
                    title = stringResource(R.string.instagram_explore),
                    leading = { RowIcon(R.drawable.ic_compass) },
                    trailing = { Toggle(settings.igExplore, onExplore) },
                    divider = true,
                )
                ListRow(
                    title = stringResource(R.string.instagram_feed_reels),
                    leading = { RowIcon(R.drawable.ic_layout_list) },
                    trailing = { Toggle(settings.igFeedReels, onFeedReels) },
                    divider = false,
                )
            }
            SectionLabel(stringResource(R.string.instagram_feed_section))
            SegmentedChoice(
                first = stringResource(R.string.instagram_feed_all),
                second = stringResource(R.string.instagram_feed_videos),
                firstSelected = !settings.igFeedVideosOnly,
                onFirst = { onFeedVideosOnly(false) },
                onSecond = { onFeedVideosOnly(true) },
            )
            SectionLabel(stringResource(R.string.instagram_dm_section))
            SegmentedChoice(
                first = stringResource(R.string.instagram_dm_single),
                second = stringResource(R.string.instagram_dm_block),
                firstSelected = settings.igDmMode == DmMode.SINGLE,
                onFirst = { onDmMode(DmMode.SINGLE) },
                onSecond = { onDmMode(DmMode.BLOCK) },
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SegmentedChoice(first: String, second: String, firstSelected: Boolean, onFirst: () -> Unit, onSecond: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Palette.Surface)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Segment(first, firstSelected, Modifier.weight(1f), onFirst)
        Segment(second, !firstSelected, Modifier.weight(1f), onSecond)
    }
}

@Composable
private fun Segment(text: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(shape)
            .background(if (on) Palette.SurfaceActive else Color.Transparent)
            .border(1.dp, if (on) Palette.Line else Color.Transparent, shape)
            .pressable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        OneLine(text, sans(13, FontWeight.Bold, if (on) Palette.Cream else Palette.TextSecondary), 13)
    }
}
