package dev.zoltex.reelease.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.zoltex.reelease.R
import dev.zoltex.reelease.data.Formats
import dev.zoltex.reelease.data.Stats
import dev.zoltex.reelease.data.TargetApp
import dev.zoltex.reelease.ui.components.AppIcon
import dev.zoltex.reelease.ui.components.Flower
import dev.zoltex.reelease.ui.components.OneLine
import dev.zoltex.reelease.ui.components.ScreenColumn
import dev.zoltex.reelease.ui.components.SquareIconButton
import dev.zoltex.reelease.ui.components.pressable
import dev.zoltex.reelease.ui.theme.Palette
import dev.zoltex.reelease.ui.theme.sans
import dev.zoltex.reelease.ui.theme.serif
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    stats: Stats,
    serviceActive: Boolean,
    notices: List<TargetApp>,
    onSettings: () -> Unit,
    onEnableService: () -> Unit,
    onDismissNotice: (TargetApp) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val now by produceState(System.currentTimeMillis(), stats.pauseUntil) {
        while (value < stats.pauseUntil) {
            delay(1000)
            value = System.currentTimeMillis()
        }
    }
    val paused = now < stats.pauseUntil
    ScreenColumn(modifier) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stringResource(R.string.app_name), style = serif(24, color = Palette.Cream))
                SquareIconButton(R.drawable.ic_settings, stringResource(R.string.settings_title), onSettings)
            }
            if (!serviceActive) ServiceBanner(onEnableService)
            notices.forEach { app -> ChangedAppBanner(app) { onDismissNotice(app) } }
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Flower(92.dp, Modifier.padding(bottom = 18.dp))
                val state = if (paused) {
                    stringResource(R.string.home_paused, Formats.clock(context, stats.pauseUntil - now))
                } else {
                    Formats.streak(context, stats.streakDays)
                }
                Text(state, style = serif(22, FontWeight.Medium), textAlign = TextAlign.Center)
                Text(
                    pluralStringResource(R.plurals.home_longest, stats.longestStreak, stats.longestStreak),
                    Modifier.padding(top = 6.dp),
                    style = sans(13, FontWeight.SemiBold, Palette.TextSecondary),
                    textAlign = TextAlign.Center,
                )
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard(Formats.savedTime(context, stats.savedMinutes), stringResource(R.string.home_time_saved), Modifier.weight(1f))
                StatCard(
                    Formats.number(context, stats.totalBlocked),
                    pluralStringResource(R.plurals.home_reels_passed, stats.totalBlocked),
                    Modifier.weight(1f),
                )
            }
            WeekChart(stats)
            if (stats.byHour.any { it > 0 }) HourChart(stats.byHour)
            if (stats.byApp.isNotEmpty()) AppBreakdown(stats.byApp)
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ServiceBanner(onEnable: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Palette.Surface)
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.home_service_off), Modifier.weight(1f), style = sans(14, FontWeight.SemiBold, Palette.TextSoft))
        Box(
            modifier = Modifier
                .weight(1f, fill = false)
                .height(40.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Palette.SurfaceActive)
                .pressable(onClick = onEnable)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            OneLine(stringResource(R.string.home_service_on), sans(13, FontWeight.Bold, Palette.Cream), 13)
        }
    }
}

@Composable
private fun StatCard(value: String, label: String, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Palette.Surface)
            .padding(16.dp),
    ) {
        OneLine(value, serif(26, FontWeight.Medium, lineHeight = 1.1f), 26)
        Text(label, Modifier.padding(top = 4.dp), style = sans(13, FontWeight.SemiBold, Palette.TextSecondary))
    }
}

@Composable
private fun WeekChart(stats: Stats) {
    val initials = stringArrayResource(R.array.week_initials)
    val max = stats.week.max().coerceAtLeast(1)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Palette.Surface)
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
    ) {
        Text(stringResource(R.string.home_week), Modifier.padding(bottom = 12.dp), style = sans(13, FontWeight.Bold, Palette.TextSecondary))
        Row(Modifier.fillMaxWidth().height(96.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            stats.week.forEachIndexed { index, count ->
                Column(
                    Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 4.dp)
                                .fillMaxHeight(count.toFloat() / max)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (index == stats.todayIndex) Palette.Cream else Palette.Bar),
                        )
                    }
                    Text(initials[index], style = sans(12, FontWeight.Bold, Palette.TextSecondary), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun ChangedAppBanner(app: TargetApp, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Palette.Surface)
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.home_app_changed, stringResource(app.label)),
            Modifier.weight(1f),
            style = sans(14, FontWeight.SemiBold, Palette.TextSoft),
        )
        Box(
            modifier = Modifier
                .height(40.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Palette.SurfaceActive)
                .pressable(onClick = onDismiss)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            OneLine(stringResource(R.string.home_app_changed_ok), sans(13, FontWeight.Bold, Palette.Cream), 13)
        }
    }
}

@Composable
private fun BreakdownCard(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Palette.Surface)
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 14.dp),
    ) {
        Text(title, Modifier.padding(bottom = 12.dp), style = sans(13, FontWeight.Bold, Palette.TextSecondary))
        content()
    }
}

@Composable
private fun HourChart(hours: List<Int>) {
    val max = hours.max().coerceAtLeast(1)
    val peak = hours.indexOf(hours.max())
    BreakdownCard(stringResource(R.string.home_hours)) {
        Row(Modifier.fillMaxWidth().height(72.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            hours.forEachIndexed { hour, count ->
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 3.dp)
                            .fillMaxHeight(count.toFloat() / max)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (hour == peak) Palette.Cream else Palette.Bar),
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            listOf(0, 6, 12, 18).forEach { hour ->
                Text(
                    stringResource(R.string.home_hour_label, hour),
                    Modifier.weight(1f),
                    style = sans(12, FontWeight.Bold, Palette.TextSecondary),
                    maxLines = 1,
                )
            }
        }
        Text(
            stringResource(R.string.home_hours_peak, peak),
            Modifier.padding(top = 10.dp),
            style = sans(14, FontWeight.SemiBold, Palette.TextSoft),
        )
    }
}

@Composable
private fun AppBreakdown(apps: List<Pair<TargetApp, Int>>) {
    val context = LocalContext.current
    val max = apps.maxOf { it.second }.coerceAtLeast(1)
    BreakdownCard(stringResource(R.string.home_apps)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            apps.forEach { (app, count) ->
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(30.dp)) { AppIcon(app, 20.dp) }
                        Text(stringResource(app.label), Modifier.weight(1f), style = sans(14, FontWeight.SemiBold), maxLines = 1)
                        Text(Formats.number(context, count), style = sans(14, FontWeight.Bold, Palette.TextSecondary), maxLines = 1)
                    }
                    Box(
                        Modifier
                            .padding(top = 6.dp)
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Palette.Bg),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(count.toFloat() / max)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(3.dp))
                                .background(Palette.Bar),
                        )
                    }
                }
            }
        }
    }
}

