package dev.zoltex.reelease.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.annotation.FontRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import dev.zoltex.reelease.MainActivity
import dev.zoltex.reelease.R
import dev.zoltex.reelease.app
import dev.zoltex.reelease.data.Formats
import dev.zoltex.reelease.data.Locales
import dev.zoltex.reelease.data.Stats
import kotlin.math.ceil
import kotlin.math.roundToInt

object Widgets {
    suspend fun updateAll(context: Context) {
        StreakWidget().updateAll(context)
        SavedWidget().updateAll(context)
        SummaryWidget().updateAll(context)
        WeekWidget().updateAll(context)
    }
}

private const val TEXT = 0xFFFAF9F5.toInt()
private const val MUTED = 0xFF9C9A92.toInt()

abstract class StatsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.app
        val localized = Locales.wrap(context, app.settings.current().language)
        val initial = app.stats.current()
        provideContent {
            val flow = remember { app.stats.observe() }
            val stats by flow.collectAsState(initial)
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ImageProvider(R.drawable.widget_bg))
                    .clickable(actionStartActivity<MainActivity>()),
            ) {
                Content(localized, stats)
            }
        }
    }

    @Composable
    abstract fun Content(context: Context, stats: Stats)
}

class StreakWidget : StatsWidget() {
    @Composable
    override fun Content(context: Context, stats: Stats) {
        Column(
            modifier = GlanceModifier.fillMaxSize().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(ImageProvider(R.drawable.flower), null, GlanceModifier.size(58.dp))
            Spacer(GlanceModifier.height(10.dp))
            TextImage(context.resources.getQuantityString(R.plurals.widget_days, stats.streakDays, stats.streakDays), R.font.lora_medium, 18f, TEXT, 32.dp)
        }
    }
}

class SavedWidget : StatsWidget() {
    @Composable
    override fun Content(context: Context, stats: Stats) {
        Column(
            modifier = GlanceModifier.fillMaxSize().padding(16.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalAlignment = Alignment.Start,
        ) {
            TextImage(Formats.savedTime(context, stats.savedMinutes), R.font.lora_medium, 32f, TEXT, 32.dp)
            Spacer(GlanceModifier.height(4.dp))
            TextImage(context.getString(R.string.widget_saved), R.font.manrope_semibold, 13f, MUTED, 32.dp)
        }
    }
}

class SummaryWidget : StatsWidget() {
    @Composable
    override fun Content(context: Context, stats: Stats) {
        Row(
            modifier = GlanceModifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(ImageProvider(R.drawable.flower), null, GlanceModifier.size(72.dp))
            Spacer(GlanceModifier.width(18.dp))
            Column {
                TextImage(Formats.streak(context, stats.streakDays), R.font.lora_medium, 18f, TEXT, 130.dp)
                Spacer(GlanceModifier.height(4.dp))
                TextImage(
                    context.resources.getQuantityString(R.plurals.widget_passed, stats.totalBlocked, Formats.number(context, stats.totalBlocked)),
                    R.font.manrope_semibold,
                    13f,
                    MUTED,
                    130.dp,
                )
            }
        }
    }
}

class WeekWidget : StatsWidget() {
    @Composable
    override fun Content(context: Context, stats: Stats) {
        val initials = context.resources.getStringArray(R.array.week_initials)
        val barArea = (LocalSize.current.height.value - 90).coerceAtLeast(8f)
        val max = stats.week.max().coerceAtLeast(1)
        Column(modifier = GlanceModifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 16.dp)) {
            Box(GlanceModifier.padding(horizontal = 4.dp)) {
                TextImage(context.getString(R.string.widget_week), R.font.manrope_semibold, 13f, MUTED, 32.dp)
            }
            Spacer(GlanceModifier.height(8.dp))
            Row(modifier = GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.Bottom) {
                stats.week.forEachIndexed { index, count ->
                    Column(
                        modifier = GlanceModifier.defaultWeight().fillMaxHeight().padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val bar = if (index == stats.todayIndex) R.drawable.widget_bar_today else R.drawable.widget_bar
                        Box(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .height((barArea * count / max).coerceAtLeast(4f).dp)
                                .background(ImageProvider(bar)),
                        ) {}
                        Spacer(GlanceModifier.height(6.dp))
                        TextImage(initials[index], R.font.manrope_bold, 12f, MUTED, 32.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun TextImage(text: String, @FontRes font: Int, sizeSp: Float, color: Int, margin: Dp) {
    val context = LocalContext.current
    val density = context.resources.displayMetrics.density
    val maxWidth = (LocalSize.current.width.value - margin.value) * density
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = ResourcesCompat.getFont(context, font)
        textSize = sizeSp * density
        this.color = color
    }
    val measured = paint.measureText(text)
    if (measured > maxWidth && maxWidth > 0) paint.textSize *= maxWidth / measured
    val metrics = paint.fontMetricsInt
    val width = ceil(paint.measureText(text)).toInt().coerceAtLeast(1)
    val height = (metrics.bottom - metrics.top).coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    Canvas(bitmap).drawText(text, 0f, -metrics.top.toFloat(), paint)
    Image(
        provider = ImageProvider(bitmap),
        contentDescription = text,
        modifier = GlanceModifier.size((width / density).roundToInt().dp, (height / density).roundToInt().dp),
    )
}

class StreakWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StreakWidget()
}

class SavedWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SavedWidget()
}

class SummaryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SummaryWidget()
}

class WeekWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeekWidget()
}
