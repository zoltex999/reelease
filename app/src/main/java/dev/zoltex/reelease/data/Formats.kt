package dev.zoltex.reelease.data

import android.content.Context
import android.content.res.Configuration
import android.icu.text.MessageFormat
import android.icu.text.NumberFormat
import android.os.LocaleList
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.style.RelativeSizeSpan
import android.text.style.SuperscriptSpan
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import dev.zoltex.reelease.R
import java.util.Locale

object Locales {
    val supported = listOf("fr", "en", "de")

    fun deviceDefault(): String = Locale.getDefault().language.takeIf { it in supported } ?: "fr"

    fun apply(tag: String) = AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))

    fun wrap(context: Context, tag: String?): Context {
        if (tag == null) return context
        val config = Configuration(context.resources.configuration)
        config.setLocales(LocaleList.forLanguageTags(tag))
        return context.createConfigurationContext(config)
    }
}

object Formats {
    fun savedTime(context: Context, minutes: Int): String =
        if (minutes < 60) {
            context.getString(R.string.duration_minutes, minutes)
        } else {
            context.getString(R.string.duration_hours, minutes / 60, minutes % 60)
        }

    fun pauseLength(context: Context, minutes: Int): String =
        if (minutes == 60) context.getString(R.string.duration_one_hour) else context.getString(R.string.duration_minutes, minutes)

    fun clock(context: Context, remainingMs: Long): String {
        val seconds = (remainingMs / 1000).coerceAtLeast(0)
        return context.getString(R.string.home_paused_clock, seconds / 60, seconds % 60)
    }

    fun number(context: Context, value: Int): String =
        NumberFormat.getIntegerInstance(context.resources.configuration.locales[0]).format(value)

    fun streak(context: Context, days: Int): String =
        context.resources.getQuantityString(R.plurals.streak_days, days, days)

    fun blockCount(context: Context, count: Int): CharSequence {
        val number = number(context, count)
        val suffix = MessageFormat(context.getString(R.string.block_ordinal), context.resources.configuration.locales[0])
            .format(arrayOf<Any>(count))
        val ordinal = SpannableString(number + suffix)
        if (context.resources.getBoolean(R.bool.ordinal_superscript)) {
            ordinal.setSpan(SuperscriptSpan(), number.length, ordinal.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            ordinal.setSpan(RelativeSizeSpan(0.7f), number.length, ordinal.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return TextUtils.expandTemplate(context.getText(R.string.block_count), ordinal)
    }
}
