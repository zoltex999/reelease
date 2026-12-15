package dev.zoltex.reelease.service

import android.accessibilityservice.AccessibilityService
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import dev.zoltex.reelease.data.BlockType
import dev.zoltex.reelease.data.DmMode
import dev.zoltex.reelease.data.Settings
import dev.zoltex.reelease.data.TargetApp
import kotlin.math.abs

class Guard(
    private val service: AccessibilityService,
    private val overlay: BlockOverlay,
    private val tabCover: Cover,
    private val feedCover: Cover,
    private val shortCovers: List<Cover>,
    private val muter: FeedMuter,
    private val health: AppHealth,
    private val colors: BarColors,
    private val settings: () -> Settings?,
    private val record: (packageName: String, type: BlockType) -> Unit,
    private val overlayTexts: () -> OverlayTexts,
) {
    private enum class Kind { NONE, CONVERSATION, PLAYER, OTHER }

    private enum class Entry { CONVERSATION, OTHER_APP, NOTIFICATION, STORY, INSIDE }

    private sealed interface Screen {
        data object Conversation : Screen
        data object Player : Screen
        data object Free : Screen
        data object Other : Screen
    }

    private class Exit(val click: NodeQuery?, val verify: NodeQuery, val player: Boolean)

    private class Watch(val app: TargetApp, val startedAt: Long, val ticket: Boolean = false) {
        var baseline: Int? = null
        var item: AccessibilityNodeInfo? = null
        var signature: String? = null
        var toleratedChanges = 0
        var scrolled = 0
        var graceScrolled = 0
        var lastScrollAt = 0L
    }

    private val handler = Handler(Looper.getMainLooper())
    private val evaluateLater = Runnable { pending = false; evaluate(stateChange = false) }
    private var pending = false
    private var lastEvaluatedAt = -CONTENT_DELAY_MS
    private var armedExit: Exit? = null

    private var foreground: String? = null
    private var target: TargetApp? = null
    private var enteredAt = 0L
    private var lastKind = Kind.NONE
    private var inConversation = false
    private var otherSince = 0L
    private var otherSawTab = false
    private var watch: Watch? = null
    private var lastBlockAt = -DEBOUNCE_MS
    private var lastRedirectAt = -DEBOUNCE_MS
    private var repeats = 0
    private val recentActions = ArrayDeque<Long>()
    private val windowBounds = Rect()
    private var exploreSeenAt = -EXPLORE_CONTEXT_MS
    private var fromIntentScreen = false
    private var intentTrail = false
    private var strayedAt = 0L
    private var fromStory = false
    private var systemTapAt = -NOTIFICATION_WINDOW_MS
    private var lastTicketAt = -TICKET_RESET_MS
    private var ticketsUsed = 0
    private var coverVerifyPending = false

    fun onEvent(event: AccessibilityEvent) {
        when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_CLICKED -> onClick(event)
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
                onScroll(event)
                followScroll(event)
                evaluateSoon(event)
            }
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, AccessibilityEvent.TYPE_WINDOWS_CHANGED -> evaluateNow()
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> evaluateSoon(event)
        }
    }

    fun onOverlayDismissed() {
        armedExit = null
        evaluateNow()
    }

    private fun evaluateSoon(event: AccessibilityEvent) {
        if (pending || (target == null && TargetApp.of(event.packageName) == null)) return
        val delay = target?.let { Selectors.of(it).evaluateDelayMs } ?: CONTENT_DELAY_MS
        val wait = lastEvaluatedAt + delay - SystemClock.uptimeMillis()
        if (wait <= 0) {
            evaluate(stateChange = false)
        } else {
            pending = true
            handler.postDelayed(evaluateLater, wait)
        }
    }

    fun evaluateNow() {
        handler.removeCallbacks(evaluateLater)
        pending = false
        evaluate(stateChange = true)
    }

    fun onTabTap() {
        val packageName = foreground ?: return
        val now = SystemClock.elapsedRealtime()
        val counted = now - lastBlockAt >= DEBOUNCE_MS
        lastBlockAt = now
        if (counted) record(packageName, BlockType.TAB_TAP)
    }

    fun onCoverPull() {
        val rule = target?.let { Selectors.of(it).storiesCover } ?: return
        val root = service.rootInActiveWindow ?: return
        NodeFinder.storiesList(root, rule)?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
    }

    fun release() {
        handler.removeCallbacksAndMessages(null)
        muter.set(false)
    }

    private fun followScroll(event: AccessibilityEvent) {
        if (target == null || TargetApp.of(event.packageName) != target) return
        if (abs(event.scrollDeltaX) > abs(event.scrollDeltaY)) return
        shortCovers.forEach { it.shift(event.scrollDeltaY, windowBounds) }
    }

    private fun evaluate(stateChange: Boolean) {
        lastEvaluatedAt = SystemClock.uptimeMillis()
        val root = service.rootInActiveWindow
        val windows = service.windows
        val active = windows.firstOrNull { it.isActive }
        if (root == null || active == null) {
            hideCovers()
            muter.set(false)
            return
        }
        active.getBoundsInScreen(windowBounds)
        val packageName = root.packageName?.toString()
        if (active.type == AccessibilityWindowInfo.TYPE_APPLICATION && packageName != foreground) {
            onForegroundChanged(packageName)
        }
        val app = target
        val current = settings()
        if (app == null || current == null || packageName != foreground) {
            hideCovers()
            muter.set(false)
            return
        }
        if (current.isPaused(System.currentTimeMillis()) || !current.protects(app)) {
            hideCovers()
            muter.set(false)
            watch = null
            return
        }
        val selectors = Selectors.of(app)
        if (overlay.isShowing) {
            fireArmedExit(app, selectors, root)
            return
        }
        health.onChecked()
        val screen = classify(root, selectors)
        trackIntent(selectors, root, screen)
        if (screen != Screen.Player) fromStory = NodeFinder.find(root, selectors.storyScreen) != null
        val tab = NodeFinder.find(root, selectors.tab)
        if (health.needsAnchor && (tab != null || screen == Screen.Player || NodeFinder.find(root, selectors.homeTab) != null)) {
            health.onRecognized()
        }
        when (screen) {
            Screen.Other -> {
                if (NodeFinder.find(root, selectors.exploreScreen) != null) exploreSeenAt = SystemClock.elapsedRealtime()
                onOther(tab != null)
            }
            Screen.Free -> onOther(tabVisible = false)
            Screen.Conversation -> {
                settle()
                watch = null
                repeats = 0
                inConversation = true
                lastKind = Kind.CONVERSATION
            }
            Screen.Player -> onPlayer(app, selectors, root, tab, current)
        }
        val covered = NodeFinder.find(root, selectors.overScreens) != null
        updateTabCover(app, selectors, tab.takeUnless { covered }, windows, active, current, stateChange)
        val onPlayer = screen == Screen.Player
        val onHome = !onPlayer && onFeedHome(app, selectors, root, current)
        muter.set(onHome)
        updateAreaCover(selectors, root, onHome, onPlayer || covered, windows, active, current)
        updateMediaCovers(selectors, root, onPlayer, onHome, windows, active, current)
    }

    private fun trackIntent(selectors: AppSelectors, root: AccessibilityNodeInfo, screen: Screen) {
        if (selectors.ticketQuota <= 0 || screen == Screen.Player) return
        if (NodeFinder.find(root, selectors.searchInput) != null) {
            fromIntentScreen = false
            intentTrail = false
            ticketsUsed = 0
            return
        }
        val intent = isIntentScreen(selectors, root)
        if (intent) {
            intentTrail = true
            strayedAt = 0L
        } else {
            followTrail(selectors, root)
        }
        fromIntentScreen = intent || onTrailedChannel(selectors, root)
        if (fromIntentScreen) watch = null
    }

    private fun followTrail(selectors: AppSelectors, root: AccessibilityNodeInfo) {
        if (!intentTrail) return
        val now = SystemClock.elapsedRealtime()
        if (NodeFinder.find(root, selectors.browseRoot) != null || (strayedAt != 0L && now - strayedAt >= TRAIL_GRACE_MS)) {
            intentTrail = false
            return
        }
        val stray = NodeFinder.find(root, selectors.channelScreen) == null && NodeFinder.find(root, selectors.browseList) != null
        strayedAt = if (!stray) 0L else if (strayedAt == 0L) now else strayedAt
    }

    private fun onTrailedChannel(selectors: AppSelectors, root: AccessibilityNodeInfo): Boolean =
        intentTrail && NodeFinder.find(root, selectors.channelScreen) != null

    private fun isIntentScreen(selectors: AppSelectors, root: AccessibilityNodeInfo): Boolean =
        NodeFinder.find(root, selectors.searchScreen) != null ||
            NodeFinder.find(root, selectors.noticeScreen) != null ||
            NodeFinder.isSelected(NodeFinder.find(root, selectors.libraryTab))

    private fun onIntentScreen(selectors: AppSelectors): Boolean {
        if (selectors.ticketQuota <= 0) return false
        val root = service.rootInActiveWindow ?: return false
        return NodeFinder.find(root, selectors.player) == null && (isIntentScreen(selectors, root) || onTrailedChannel(selectors, root))
    }

    private fun useTicket(selectors: AppSelectors): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (selectors.ticketQuota <= 0 || !fromIntentScreen) return false
        fromIntentScreen = false
        if (now - lastTicketAt >= TICKET_RESET_MS) ticketsUsed = 0
        if (ticketsUsed >= selectors.ticketQuota) return false
        ticketsUsed++
        lastTicketAt = now
        return true
    }


    private fun onFeedHome(app: TargetApp, selectors: AppSelectors, root: AccessibilityNodeInfo, current: Settings): Boolean {
        val feed = selectors.feedCover ?: return false
        return feedEnabled(app, current) && NodeFinder.isSelected(NodeFinder.find(root, feed.homeTab))
    }

    private fun barTop(root: AccessibilityNodeInfo, navBar: NodeQuery): Int? =
        NodeFinder.find(root, navBar)?.let(NodeFinder::topOfChildren)

    private fun hideCovers() {
        tabCover.hide()
        feedCover.hide()
        shortCovers.forEach(Cover::hide)
    }

    private fun background(selectors: AppSelectors): Int =
        if (isNight()) selectors.backgroundDark ?: Color.BLACK else selectors.backgroundLight ?: Color.WHITE

    private fun isNight() =
        (service.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    private fun updateAreaCover(
        selectors: AppSelectors,
        root: AccessibilityNodeInfo,
        onHome: Boolean,
        covered: Boolean,
        windows: List<AccessibilityWindowInfo>,
        active: AccessibilityWindowInfo,
        current: Settings,
    ) {
        val stories = selectors.storiesCover
        val area = when {
            onHome -> if (current.igFeedVideosOnly) null else feedArea(selectors, root, active)
            stories != null && !covered -> NodeFinder.storiesArea(root, stories)
            else -> null
        }
        if (area == null || area.height() <= 0 || !coverAllowed(windows, active, area)) {
            feedCover.hide()
            return
        }
        feedCover.show(area, background(selectors))
    }

    private fun feedArea(selectors: AppSelectors, root: AccessibilityNodeInfo, active: AccessibilityWindowInfo): Rect? {
        val feed = selectors.feedCover ?: return null
        val window = Rect().apply(active::getBoundsInScreen)
        val header = NodeFinder.find(root, feed.header)?.let { Rect().apply(it::getBoundsInScreen) }
        val stories = NodeFinder.find(root, feed.stories)?.let { Rect().apply(it::getBoundsInScreen) }
        val top = maxOf(header?.bottom ?: window.top, stories?.bottom ?: window.top)
        return Rect(window.left, top, window.right, barTop(root, feed.navBar) ?: window.bottom)
    }

    private fun updateMediaCovers(
        selectors: AppSelectors,
        root: AccessibilityNodeInfo,
        onPlayer: Boolean,
        onHome: Boolean,
        windows: List<AccessibilityWindowInfo>,
        active: AccessibilityWindowInfo,
        current: Settings,
    ) {
        val rects = if (!onPlayer && onHome && current.igFeedVideosOnly) inlineVideoRects(selectors, root) else emptyList()
        shortCovers.forEachIndexed { index, cover ->
            val bounds = rects.getOrNull(index)
            if (bounds == null || bounds.height() < MIN_CARD_PX || !coverAllowed(windows, active, bounds)) {
                cover.hide()
            } else {
                cover.show(bounds, background(selectors))
            }
        }
    }

    private fun inlineVideoRects(selectors: AppSelectors, root: AccessibilityNodeInfo): List<Rect> {
        val rule = selectors.inlineVideos ?: return emptyList()
        val feed = selectors.feedCover ?: return emptyList()
        val header = NodeFinder.find(root, feed.header)?.let { Rect().apply(it::getBoundsInScreen) }
        val bottomLimit = barTop(root, feed.navBar)
        return NodeFinder.inlineVideos(root, rule, shortCovers.size).mapNotNull { rect ->
            val top = maxOf(rect.top, header?.bottom ?: rect.top)
            val bottom = minOf(rect.bottom, bottomLimit ?: rect.bottom)
            Rect(rect.left, top, rect.right, bottom).takeIf { bottom > top }
        }
    }

    private fun onClick(event: AccessibilityEvent) {
        if (event.packageName?.toString() == SYSTEM_UI) {
            if (event.className?.contains("Navigation") != true && event.className?.contains("KeyButton") != true) {
                systemTapAt = SystemClock.elapsedRealtime()
            }
            return
        }
        val app = target ?: return
        if (feedCover.isVisible && TargetApp.of(event.packageName) == app) leaveHomeEarly(app, event)
        if (overlay.isShowing || inConversation || TargetApp.of(event.packageName) != app) return
        val link = Selectors.of(app).playerLink ?: return
        val current = settings() ?: return
        if (current.isPaused(System.currentTimeMillis()) || !current.protects(app)) return
        if (app == TargetApp.INSTAGRAM && !instagramBlocksOpenedReel(current)) return
        if (onIntentScreen(Selectors.of(app))) return
        val description = event.contentDescription?.toString() ?: return
        if (!link.matches(description)) return
        settle()
        watch = null
        repeats = 0
        lastKind = Kind.PLAYER
        block(app, playerType(app), playerExit(Selectors.of(app)), armed = true)
    }

    private fun leaveHomeEarly(app: TargetApp, event: AccessibilityEvent) {
        val home = Selectors.of(app).feedCover?.homeTab ?: return
        if (event.source?.viewIdResourceName in home.ids) return
        feedCover.hide()
    }

    private fun instagramBlocksOpenedReel(current: Settings): Boolean =
        if (SystemClock.elapsedRealtime() - exploreSeenAt < EXPLORE_CONTEXT_MS) current.igExplore else current.igFeedReels

    private fun fireArmedExit(app: TargetApp, selectors: AppSelectors, root: AccessibilityNodeInfo) {
        val exit = armedExit ?: return
        if (NodeFinder.find(root, selectors.player) == null) return
        armedExit = null
        performExit(app, exit)
        handler.postDelayed({ verifyExit(app, exit) }, VERIFY_DELAY_MS)
    }

    private fun onForegroundChanged(packageName: String?) {
        armedExit = null
        exploreSeenAt = -EXPLORE_CONTEXT_MS
        fromIntentScreen = false
        fromStory = false
        foreground = packageName
        target = TargetApp.of(packageName)
        health.onForeground(target, packageName)
        overlay.hide(animated = false)
        hideCovers()
        watch = null
        lastKind = Kind.NONE
        inConversation = false
        otherSince = 0L
        otherSawTab = false
        repeats = 0
        enteredAt = SystemClock.elapsedRealtime()
        coverVerifyPending = target != null
    }

    private fun classify(root: AccessibilityNodeInfo, selectors: AppSelectors): Screen {
        if (NodeFinder.find(root, selectors.freeScreens) != null) return Screen.Free
        if (NodeFinder.find(root, selectors.player) != null) return Screen.Player
        if (NodeFinder.find(root, selectors.conversation) != null) return Screen.Conversation
        return Screen.Other
    }

    private fun onOther(tabVisible: Boolean) {
        if (otherSince == 0L) {
            otherSince = SystemClock.elapsedRealtime()
            otherSawTab = false
        }
        if (tabVisible) otherSawTab = true
        repeats = 0
    }

    private fun settle() {
        if (otherSince != 0L && SystemClock.elapsedRealtime() - otherSince >= OTHER_SETTLE_MS) {
            watch = null
            if (otherSawTab || !inConversation) {
                inConversation = false
                lastKind = Kind.OTHER
            }
        }
        otherSince = 0L
        otherSawTab = false
    }

    private fun isFirstScreen(): Boolean =
        lastKind == Kind.NONE || (lastKind == Kind.OTHER && SystemClock.elapsedRealtime() - enteredAt < LAUNCH_WINDOW_MS)

    private fun onPlayer(app: TargetApp, selectors: AppSelectors, root: AccessibilityNodeInfo, tab: AccessibilityNodeInfo?, current: Settings) {
        settle()
        val tabVisible = tab != null
        val active = watch
        if (active != null && active.app == app) {
            checkItem(active, selectors, root)
            return
        }
        val fromDm = NodeFinder.find(root, selectors.dmMarker) != null
        val entry = when {
            SystemClock.elapsedRealtime() - systemTapAt < NOTIFICATION_WINDOW_MS -> Entry.NOTIFICATION
            fromStory -> Entry.STORY
            NodeFinder.isSelected(tab) || (tabVisible && app == TargetApp.INSTAGRAM) -> Entry.INSIDE
            inConversation || fromDm -> Entry.CONVERSATION
            lastKind == Kind.PLAYER -> Entry.INSIDE
            isFirstScreen() -> Entry.OTHER_APP
            else -> Entry.INSIDE
        }
        systemTapAt = -NOTIFICATION_WINDOW_MS
        fromStory = false
        if (lastKind != Kind.PLAYER) repeats = 0
        lastKind = Kind.PLAYER
        val exitClick = selectors.playerExit
        when {
            allowsSingle(app, entry, current) -> watch = Watch(app, SystemClock.elapsedRealtime()).also { checkItem(it, selectors, root) }
            useTicket(selectors) -> watch = Watch(app, SystemClock.elapsedRealtime(), ticket = true).also { checkItem(it, selectors, root) }
            entry == Entry.OTHER_APP && selectors.silentOnLaunch && exitClick != null -> redirectSilently(exitClick)
            blocksPlayer(app, entry, tabVisible, current) -> block(app, playerType(app), playerExit(selectors))
        }
    }

    private fun playerExit(selectors: AppSelectors) =
        Exit(selectors.playerExit, selectors.player, player = selectors.playerExit == null)

    private fun redirectSilently(exitClick: NodeQuery) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastRedirectAt < DEBOUNCE_MS || rateLimited(now)) return
        lastRedirectAt = now
        recentActions.addLast(now)
        click(exitClick)
    }

    private fun checkItem(active: Watch, selectors: AppSelectors, root: AccessibilityNodeInfo) {
        val item = NodeFinder.find(root, selectors.playerItem)
        val signature = NodeFinder.find(root, selectors.playerSignature)?.let(NodeFinder::label)
        val itemChanged = item != null && active.item != null && item != active.item &&
            (!active.ticket || active.scrolled + active.graceScrolled > 0)
        val signatureChanged = signature != null && active.signature != null && signature != active.signature
        if ((itemChanged || signatureChanged) && !tolerate(active)) {
            onSwipe(active)
            return
        }
        if (item != null) active.item = item
        if (signature != null) active.signature = signature
    }

    private fun tolerate(active: Watch): Boolean {
        val window = if (active.ticket) TICKET_TOLERANCE_MS else SWIPE_TOLERANCE_MS
        val young = SystemClock.elapsedRealtime() - active.startedAt < window
        if (!young || active.toleratedChanges > 0) return false
        active.toleratedChanges++
        return true
    }

    private fun onScroll(event: AccessibilityEvent) {
        val active = watch ?: return
        if (overlay.isShowing || TargetApp.of(event.packageName) != active.app) return
        val source = event.source ?: return
        if (!NodeFinder.matches(source, Selectors.of(active.app).playerPager)) return
        val now = SystemClock.elapsedRealtime()
        val inGrace = now - active.startedAt < SWIPE_GRACE_MS
        val index = event.fromIndex.takeIf { it >= 0 }
        if (index != null) {
            val baseline = active.baseline
            if (inGrace || baseline == null) {
                active.baseline = index
            } else if (index != baseline) {
                onSwipe(active)
                return
            }
        }
        if (abs(event.scrollDeltaX) > abs(event.scrollDeltaY)) return
        val height = Rect().apply(source::getBoundsInScreen).height()
        if (inGrace) {
            if (!active.ticket) return
            active.graceScrolled += abs(event.scrollDeltaY)
            if (height > 0 && active.graceScrolled * 100 >= height * SWIPE_GRACE_PERCENT) onSwipe(active)
            return
        }
        if (now - active.lastScrollAt > SCROLL_RESET_MS) active.scrolled = 0
        active.lastScrollAt = now
        active.scrolled += abs(event.scrollDeltaY)
        if (height > 0 && active.scrolled * 100 >= height * SWIPE_SCROLL_PERCENT) onSwipe(active)
    }

    private fun onSwipe(active: Watch) {
        watch = null
        repeats = 0
        if (active.ticket && SystemClock.elapsedRealtime() - active.startedAt >= LONG_WATCH_MS) {
            leaveQuietly()
            return
        }
        val selectors = Selectors.of(active.app)
        block(active.app, swipeType(active.app) ?: playerType(active.app), playerExit(selectors))
    }

    private fun block(app: TargetApp, type: BlockType, exit: Exit, armed: Boolean = false) {
        if (overlay.isShowing || repeats >= MAX_REPEATS) return
        val packageName = foreground ?: return
        val now = SystemClock.elapsedRealtime()
        if (repeats > 0 && now - lastBlockAt < DEBOUNCE_MS) return
        if (rateLimited(now)) return
        recentActions.addLast(now)
        val counted = now - lastBlockAt >= DEBOUNCE_MS
        lastBlockAt = now
        repeats++
        if (counted) record(packageName, type)
        overlay.show(overlayTexts())
        if (armed) {
            armedExit = exit
        } else {
            performExit(app, exit)
            handler.postDelayed({ verifyExit(app, exit) }, VERIFY_DELAY_MS)
        }
    }

    private fun leaveQuietly() {
        val now = SystemClock.elapsedRealtime()
        if (rateLimited(now)) return
        recentActions.addLast(now)
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
    }

    private fun rateLimited(now: Long): Boolean {
        while (recentActions.isNotEmpty() && now - recentActions.first() > RATE_WINDOW_MS) recentActions.removeFirst()
        return recentActions.size >= RATE_MAX_ACTIONS
    }

    private fun verifyExit(app: TargetApp, exit: Exit) {
        if (!overlay.isShowing || target != app) return
        val root = service.rootInActiveWindow ?: return
        if (root.packageName?.toString() != foreground || NodeFinder.find(root, exit.verify) == null) return
        if (exit.player) {
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        } else {
            performExit(app, exit)
        }
    }

    private fun performExit(app: TargetApp, exit: Exit) {
        val click = if (exit.player) playerExitClick(app) else exit.click
        if (click == null || !click(click)) service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
    }

    private fun playerExitClick(app: TargetApp): NodeQuery? {
        val selectors = Selectors.of(app)
        val root = service.rootInActiveWindow ?: return null
        if (selectors.player.alternative?.let { NodeFinder.find(root, it) } != null) return null
        if (!selectors.backFirst) return selectors.homeTab
        return selectors.homeTab.takeIf { NodeFinder.isSelected(NodeFinder.find(root, selectors.tab)) }
    }

    private fun click(query: NodeQuery): Boolean {
        val root = service.rootInActiveWindow ?: return false
        val node = NodeFinder.find(root, query) ?: return false
        return NodeFinder.clickableAncestor(node)?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
    }

    private fun updateTabCover(
        app: TargetApp,
        selectors: AppSelectors,
        tab: AccessibilityNodeInfo?,
        windows: List<AccessibilityWindowInfo>,
        active: AccessibilityWindowInfo,
        current: Settings,
        stateChange: Boolean,
    ) {
        val inset = (TAB_TOP_INSET_DP * service.resources.displayMetrics.density).toInt()
        val bounds = tab?.takeIf { tabEnabled(app, current) }?.let { node -> Rect().apply { node.getBoundsInScreen(this); top += inset } }
        if (bounds == null || bounds.isEmpty || !coverAllowed(windows, active, bounds)) {
            if (tabCover.isVisible) coverVerifyPending = true
            tabCover.hide()
            return
        }
        val night = isNight()
        val packageName = foreground ?: return
        val key = colors.key(packageName, night)
        val fallback = if (night) selectors.barColorDark ?: Color.BLACK else selectors.barColorLight ?: Color.WHITE
        tabCover.show(bounds, colors.cached(key) ?: fallback)
        if (!overlay.isVisible && (coverVerifyPending || stateChange || colors.cached(key) == null)) {
            val force = coverVerifyPending
            coverVerifyPending = false
            colors.refresh(key, bounds, active, force) { color -> if (tabCover.isVisible && foreground == packageName) tabCover.setColor(color) }
        }
    }

    private fun coverAllowed(windows: List<AccessibilityWindowInfo>, active: AccessibilityWindowInfo, bounds: Rect): Boolean {
        if (service.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) return false
        if (active.isInPictureInPictureMode) return false
        if (windows.any { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD || it.type == AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER }) return false
        val window = Rect().apply(active::getBoundsInScreen)
        val display = service.resources.displayMetrics
        if (window.height() < display.heightPixels * 0.85f) return false
        return window.contains(bounds)
    }

    private fun feedEnabled(app: TargetApp, current: Settings) = app != TargetApp.INSTAGRAM || current.igFeedReels

    private fun tabEnabled(app: TargetApp, current: Settings) =
        if (app == TargetApp.INSTAGRAM) current.igReelsTab else current.protects(app)

    private fun allowsSingle(app: TargetApp, entry: Entry, current: Settings) = when {
        entry == Entry.NOTIFICATION || entry == Entry.STORY -> true
        else -> allowsSingleFor(app, entry, current)
    }

    private fun allowsSingleFor(app: TargetApp, entry: Entry, current: Settings) = when (app) {
        TargetApp.INSTAGRAM -> entry == Entry.CONVERSATION && current.igDmMode == DmMode.SINGLE
        TargetApp.YOUTUBE -> entry == Entry.OTHER_APP
        TargetApp.TIKTOK -> entry == Entry.CONVERSATION
        TargetApp.SNAPCHAT, TargetApp.FACEBOOK -> false
    }

    private fun blocksPlayer(app: TargetApp, entry: Entry, tabVisible: Boolean, current: Settings) = when {
        app != TargetApp.INSTAGRAM -> true
        entry == Entry.CONVERSATION -> true
        tabVisible -> current.igReelsTab
        else -> instagramBlocksOpenedReel(current)
    }

    private fun playerType(app: TargetApp) = when (app) {
        TargetApp.INSTAGRAM -> BlockType.IG_FEED_REEL
        TargetApp.YOUTUBE -> BlockType.YT_SHORT
        TargetApp.TIKTOK -> BlockType.TT_FEED
        TargetApp.SNAPCHAT -> BlockType.SNAP_SPOTLIGHT
        TargetApp.FACEBOOK -> BlockType.FB_REEL
    }

    private fun swipeType(app: TargetApp) = when (app) {
        TargetApp.INSTAGRAM -> BlockType.IG_DM_SWIPE
        TargetApp.YOUTUBE -> BlockType.YT_SWIPE
        TargetApp.TIKTOK -> BlockType.TT_DM_SWIPE
        TargetApp.SNAPCHAT, TargetApp.FACEBOOK -> null
    }

    private companion object {
        const val DEBOUNCE_MS = 1500L
        const val CONTENT_DELAY_MS = 40L
        const val EXPLORE_CONTEXT_MS = 3000L
        const val VERIFY_DELAY_MS = 350L
        const val MIN_CARD_PX = 24
        const val TAB_TOP_INSET_DP = 2
        const val OTHER_SETTLE_MS = 800L
        const val LAUNCH_WINDOW_MS = 2500L
        const val SWIPE_GRACE_MS = 700L
        const val SWIPE_TOLERANCE_MS = 1500L
        const val SWIPE_SCROLL_PERCENT = 12
        const val SWIPE_GRACE_PERCENT = 50
        const val TICKET_TOLERANCE_MS = 500L
        const val NOTIFICATION_WINDOW_MS = 4000L
        const val SYSTEM_UI = "com.android.systemui"
        const val TRAIL_GRACE_MS = 3000L
        const val TICKET_RESET_MS = 15 * 60_000L
        const val LONG_WATCH_MS = 20_000L
        const val SCROLL_RESET_MS = 1000L
        const val RATE_WINDOW_MS = 10_000L
        const val RATE_MAX_ACTIONS = 6
        const val MAX_REPEATS = 3
    }
}
