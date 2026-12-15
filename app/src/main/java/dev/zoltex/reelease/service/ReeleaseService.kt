package dev.zoltex.reelease.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.res.Configuration
import android.view.accessibility.AccessibilityEvent
import dev.zoltex.reelease.R
import dev.zoltex.reelease.app
import dev.zoltex.reelease.data.BlockType
import dev.zoltex.reelease.data.Formats
import dev.zoltex.reelease.data.Locales
import dev.zoltex.reelease.data.Settings
import dev.zoltex.reelease.data.Stats
import dev.zoltex.reelease.pause.Notifications
import dev.zoltex.reelease.widget.Widgets
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ReeleaseService : AccessibilityService() {
    private val scope = MainScope()
    private var guard: Guard? = null
    private var overlay: BlockOverlay? = null
    private var covers: List<Cover> = emptyList()
    private var settings: Settings? = null
    private var stats: Stats? = null
    private var knownTotal = 0
    private var lastQuote = -1

    override fun onServiceConnected() {
        val store = app.settings
        val colors = BarColors(this, store, scope)
        val tabCover = Cover(this, withLogo = false) { guard?.onTabTap() }
        val feedCover = Cover(this, withLogo = false, onPull = { guard?.onCoverPull() }) {}
        val shortCovers = List(SHORT_COVERS) { Cover(this, withLogo = true) { guard?.onTabTap() } }
        val blockOverlay = BlockOverlay(this) { guard?.onOverlayDismissed() }
        covers = listOf(tabCover, feedCover) + shortCovers
        overlay = blockOverlay
        guard = Guard(this, blockOverlay, tabCover, feedCover, shortCovers, FeedMuter(this), AppHealth(this, scope), colors, { settings }, ::record, ::overlayTexts)
        scope.launch { colors.load() }
        scope.launch {
            store.settings.collect {
                settings = it
                guard?.evaluateNow()
            }
        }
        scope.launch {
            app.stats.observe().collect {
                stats = it
                knownTotal = maxOf(knownTotal, it.totalBlocked)
            }
        }
        Notifications.cancelServiceOff(this)
        running.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        guard?.onEvent(event)
    }

    override fun onInterrupt() = Unit

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        guard?.evaluateNow()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        teardown()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        teardown()
        super.onDestroy()
    }

    private fun record(packageName: String, type: BlockType) {
        knownTotal++
        scope.launch {
            app.stats.record(packageName, type)
            Widgets.updateAll(this@ReeleaseService)
        }
    }

    private fun overlayTexts(): OverlayTexts {
        val localized = Locales.wrap(this, settings?.language)
        val quotes = localized.resources.getStringArray(R.array.overlay_quotes)
        lastQuote = (quotes.indices - lastQuote).random()
        return OverlayTexts(
            streak = Formats.streak(localized, stats?.streakDays ?: 0),
            count = Formats.blockCount(localized, knownTotal),
            quote = quotes[lastQuote],
            resume = localized.getString(R.string.overlay_resume),
        )
    }

    private fun teardown() {
        if (guard == null) return
        guard?.release()
        guard = null
        overlay?.remove()
        covers.forEach(Cover::remove)
        overlay = null
        covers = emptyList()
        scope.cancel()
        running.value = false
    }

    companion object {
        private const val SHORT_COVERS = 6
        private val running = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = running.asStateFlow()
    }
}
