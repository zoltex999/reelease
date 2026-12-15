package dev.zoltex.reelease.service

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo

data class NodeQuery(
    val ids: List<String> = emptyList(),
    val descriptions: List<String> = emptyList(),
    val classNames: List<String> = emptyList(),
    val scope: String? = null,
    val fullScreen: Boolean = false,
    val descriptionPattern: Regex? = null,
    val markers: List<String> = emptyList(),
    val alternative: NodeQuery? = null,
    val texts: List<String> = emptyList(),
) {
    val isEmpty: Boolean
        get() = ids.isEmpty() && descriptions.isEmpty() && descriptionPattern == null && alternative == null && texts.isEmpty()
}

data class StoriesCover(
    val container: String,
    val keep: String,
    val discover: String,
)

data class FeedCover(
    val homeTab: NodeQuery,
    val header: NodeQuery,
    val stories: NodeQuery,
    val navBar: NodeQuery,
)

data class InlineVideos(
    val groups: List<String>,
    val imageMarkers: List<String>,
)

data class AppSelectors(
    val tab: NodeQuery = NodeQuery(),
    val homeTab: NodeQuery = NodeQuery(),
    val freeScreens: NodeQuery = NodeQuery(),
    val conversation: NodeQuery = NodeQuery(),
    val dmMarker: NodeQuery = NodeQuery(),
    val player: NodeQuery = NodeQuery(),
    val playerPager: NodeQuery = NodeQuery(),
    val playerItem: NodeQuery = NodeQuery(),
    val playerSignature: NodeQuery = NodeQuery(),
    val playerExit: NodeQuery? = null,
    val silentOnLaunch: Boolean = false,
    val playerLink: Regex? = null,
    val feedCover: FeedCover? = null,
    val exploreScreen: NodeQuery = NodeQuery(),
    val inlineVideos: InlineVideos? = null,
    val storiesCover: StoriesCover? = null,
    val storyScreen: NodeQuery = NodeQuery(),
    val searchScreen: NodeQuery = NodeQuery(),
    val searchInput: NodeQuery = NodeQuery(),
    val libraryTab: NodeQuery = NodeQuery(),
    val noticeScreen: NodeQuery = NodeQuery(),
    val channelScreen: NodeQuery = NodeQuery(),
    val browseRoot: NodeQuery = NodeQuery(),
    val browseList: NodeQuery = NodeQuery(),
    val ticketQuota: Int = 0,
    val overScreens: NodeQuery = NodeQuery(),
    val backFirst: Boolean = false,
    val evaluateDelayMs: Long = 40L,
    val barColorLight: Int? = null,
    val barColorDark: Int? = null,
    val backgroundLight: Int? = null,
    val backgroundDark: Int? = null,
)

object NodeFinder {
    private const val MAX_NODES = 2500

    fun find(root: AccessibilityNodeInfo, query: NodeQuery): AccessibilityNodeInfo? {
        if (query.isEmpty) return null
        return findOwn(root, query) ?: query.alternative?.let { find(root, it) }
    }

    private fun findOwn(root: AccessibilityNodeInfo, query: NodeQuery): AccessibilityNodeInfo? {
        val base = query.scope?.let { id ->
            root.findAccessibilityNodeInfosByViewId(id).firstOrNull { it.isVisibleToUser } ?: return null
        } ?: root
        val screen = if (query.fullScreen) Rect().apply(root::getBoundsInScreen) else null
        for (id in query.ids) {
            base.findAccessibilityNodeInfosByViewId(id)
                .firstOrNull { it.isVisibleToUser && classMatches(it, query) && coversScreen(it, screen) && hasMarker(it, query) }
                ?.let { return it }
        }
        if (query.descriptions.isEmpty() && query.descriptionPattern == null && query.texts.isEmpty()) return null
        val queue = ArrayDeque<AccessibilityNodeInfo>().apply { add(base) }
        var visited = 0
        while (queue.isNotEmpty() && visited < MAX_NODES) {
            val node = queue.removeFirst()
            visited++
            if (!node.isVisibleToUser) continue
            if (descriptionMatches(node, query) && classMatches(node, query) && coversScreen(node, screen) && hasMarker(node, query)) return node
            for (i in 0 until node.childCount) node.getChild(i)?.let(queue::add)
        }
        return null
    }

    fun inlineVideos(root: AccessibilityNodeInfo, rule: InlineVideos, limit: Int): List<Rect> {
        val rects = mutableListOf<Rect>()
        for (id in rule.groups) {
            for (node in root.findAccessibilityNodeInfosByViewId(id)) {
                if (!node.isVisibleToUser || hasDescendant(node, rule.imageMarkers)) continue
                val rect = Rect().apply(node::getBoundsInScreen)
                if (rect.isEmpty || rects.any { it.contains(rect) }) continue
                rects.removeAll { rect.contains(it) }
                rects.add(rect)
            }
        }
        return rects.sortedBy { it.top }.take(limit)
    }

    fun label(node: AccessibilityNodeInfo): String? =
        (node.contentDescription ?: node.text)?.toString()?.trim()?.takeIf { it.isNotEmpty() }

    fun matches(node: AccessibilityNodeInfo, query: NodeQuery): Boolean {
        if (query.isEmpty) return false
        val own = classMatches(node, query) && hasMarker(node, query) &&
            (node.viewIdResourceName in query.ids || descriptionMatches(node, query))
        return own || query.alternative?.let { matches(node, it) } == true
    }

    fun storiesArea(root: AccessibilityNodeInfo, rule: StoriesCover): Rect? {
        val container = root.findAccessibilityNodeInfosByViewId(rule.container).firstOrNull { it.isVisibleToUser } ?: return null
        val keep = visible(container, rule.keep)
        if (keep.isEmpty() && visible(container, rule.discover).isEmpty()) return null
        val bounds = Rect().apply(container::getBoundsInScreen)
        val listTop = firstScrollable(container)?.let { Rect().apply(it::getBoundsInScreen).top } ?: bounds.top
        val keepBottom = keep.maxOfOrNull { Rect().apply(it::getBoundsInScreen).bottom } ?: listTop
        return Rect(bounds.left, maxOf(listTop, keepBottom), bounds.right, bounds.bottom)
    }

    fun storiesList(root: AccessibilityNodeInfo, rule: StoriesCover): AccessibilityNodeInfo? =
        root.findAccessibilityNodeInfosByViewId(rule.container).firstOrNull { it.isVisibleToUser }?.let(::firstScrollable)

    private fun visible(node: AccessibilityNodeInfo, id: String) =
        node.findAccessibilityNodeInfosByViewId(id).filter { it.isVisibleToUser }

    private fun firstScrollable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>().apply { add(node) }
        var visited = 0
        while (queue.isNotEmpty() && visited < MAX_NODES) {
            val current = queue.removeFirst()
            visited++
            if (current.isScrollable && current.isVisibleToUser) return current
            for (i in 0 until current.childCount) current.getChild(i)?.let(queue::add)
        }
        return null
    }

    fun isSelected(node: AccessibilityNodeInfo?): Boolean =
        node != null && (node.isSelected || (0 until node.childCount).any { node.getChild(it)?.isSelected == true })

    fun clickableAncestor(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = node
        while (current != null && !current.isClickable) current = current.parent
        return current
    }

    fun topOfChildren(node: AccessibilityNodeInfo): Int {
        val tops = (0 until node.childCount).mapNotNull { index ->
            node.getChild(index)?.takeIf { it.isVisibleToUser }?.let { Rect().apply(it::getBoundsInScreen).top }
        }
        return tops.minOrNull() ?: Rect().apply(node::getBoundsInScreen).top
    }

    private fun hasMarker(node: AccessibilityNodeInfo, query: NodeQuery): Boolean =
        query.markers.isEmpty() || query.markers.any { id -> visible(node, id).isNotEmpty() }

    private fun hasDescendant(node: AccessibilityNodeInfo, ids: List<String>): Boolean =
        ids.any { id -> node.findAccessibilityNodeInfosByViewId(id).isNotEmpty() }

    private fun coversScreen(node: AccessibilityNodeInfo, screen: Rect?): Boolean {
        if (screen == null) return true
        val bounds = Rect().apply(node::getBoundsInScreen)
        return bounds.width() * 2 > screen.width() && bounds.height() * 2 > screen.height()
    }

    private fun classMatches(node: AccessibilityNodeInfo, query: NodeQuery) =
        query.classNames.isEmpty() || node.className?.toString() in query.classNames

    private fun descriptionMatches(node: AccessibilityNodeInfo, query: NodeQuery): Boolean {
        if (query.texts.isNotEmpty() && node.text?.toString()?.trim() in query.texts) return true
        val description = node.contentDescription?.toString()?.trim() ?: return false
        return query.descriptions.any { description.equals(it, ignoreCase = true) } || query.descriptionPattern?.matches(description) == true
    }
}
