package dev.zoltex.reelease.service

import dev.zoltex.reelease.data.TargetApp

object Selectors {
    private const val IG = "com.instagram.android:id/"
    private const val YT = "com.google.android.youtube:id/"
    private const val SNAP = "com.snapchat.android:id/"
    private const val BUTTON = "android.widget.Button"
    private val SHORT_CARD = Regex(".+[ \u00A0]-[ \u00A0](lire le Short|play Short|Short abspielen)", RegexOption.DOT_MATCHES_ALL)
    private val YOUTUBE_NOTICES = listOf("Notifications", "Benachrichtigungen")
    private val TIKTOK_INBOX = listOf("Boîte de réception", "Inbox", "Posteingang")
    private val FACEBOOK_REELS_PROFILE = listOf("Navigate to your Reels profile", "Accédez à votre profil Reels", "Zu deinem Reels-Profil navigieren")

    val instagram = AppSelectors(
        tab = NodeQuery(ids = listOf("${IG}clips_tab")),
        homeTab = NodeQuery(ids = listOf("${IG}feed_tab")),
        freeScreens = NodeQuery(
            ids = listOf(
                "${IG}layout_comment_thread_edittext_multiline",
                "${IG}reel_viewer_root",
                "${IG}reel_item_toolbar_container",
            ),
        ),
        conversation = NodeQuery(
            ids = listOf(
                "${IG}direct_thread_header",
                "${IG}row_thread_composer_edittext",
                "${IG}direct_inbox_action_bar",
            ),
        ),
        dmMarker = NodeQuery(ids = listOf("${IG}reply_bar_edittext", "${IG}reel_viewer_message_composer")),
        storyScreen = NodeQuery(ids = listOf("${IG}reel_viewer_root", "${IG}reel_item_toolbar_container")),
        player = NodeQuery(ids = listOf("${IG}clips_viewer_view_pager", "${IG}root_clips_layout"), fullScreen = true),
        playerPager = NodeQuery(ids = listOf("${IG}clips_viewer_view_pager")),
        playerItem = NodeQuery(ids = listOf("${IG}clips_media_component")),
        playerSignature = NodeQuery(ids = listOf("${IG}clips_author_username")),
        playerLink = Regex("Reel (par|by|von) .+"),
        feedCover = FeedCover(
            homeTab = NodeQuery(ids = listOf("${IG}feed_tab")),
            header = NodeQuery(ids = listOf("${IG}main_feed_action_bar")),
            stories = NodeQuery(ids = listOf("${IG}reels_tray_container")),
            navBar = NodeQuery(ids = listOf("${IG}tab_bar")),
        ),
        exploreScreen = NodeQuery(ids = listOf("${IG}explore_action_bar")),
        inlineVideos = InlineVideos(
            groups = listOf("${IG}video_container", "${IG}carousel_video_media_group", "${IG}media_group"),
            imageMarkers = listOf("${IG}row_feed_photo_imageview", "${IG}carousel_image"),
        ),
        backFirst = true,
        barColorLight = 0xFFFFFFFF.toInt(),
        barColorDark = 0xFF191C1F.toInt(),
        backgroundLight = 0xFFFFFFFF.toInt(),
        backgroundDark = 0xFF0C1014.toInt(),
    )

    val youtube = AppSelectors(
        tab = NodeQuery(descriptions = listOf("Shorts"), classNames = listOf(BUTTON), scope = "${YT}pivot_bar"),
        homeTab = NodeQuery(descriptions = listOf("Accueil", "Home", "Startseite"), classNames = listOf(BUTTON), scope = "${YT}pivot_bar"),
        player = NodeQuery(ids = listOf("${YT}reel_watch_fragment_root", "${YT}shorts_player_container"), fullScreen = true),
        playerPager = NodeQuery(ids = listOf("${YT}reel_recycler", "${YT}reel_player_underlay")),
        playerItem = NodeQuery(ids = listOf("${YT}reel_player_page_container")),
        playerLink = SHORT_CARD,
        searchScreen = NodeQuery(ids = listOf("${YT}search_query")),
        searchInput = NodeQuery(ids = listOf("${YT}search_layout")),
        libraryTab = NodeQuery(ids = listOf("${YT}pivot_bar_thumbnail"), scope = "${YT}pivot_bar"),
        noticeScreen = NodeQuery(texts = YOUTUBE_NOTICES, classNames = listOf("android.widget.TextView"), scope = "${YT}toolbar"),
        channelScreen = NodeQuery(ids = listOf("${YT}collapsing_header_container")),
        browseRoot = NodeQuery(ids = listOf("${YT}youtube_logo")),
        browseList = NodeQuery(ids = listOf("${YT}results")),
        ticketQuota = 5,
        backFirst = true,
        barColorLight = 0xFFFFFFFF.toInt(),
        barColorDark = 0xFF0F0F0F.toInt(),
        backgroundLight = 0xFFFFFFFF.toInt(),
        backgroundDark = 0xFF0F0F0F.toInt(),
    )

    val tiktok = AppSelectors(
        tab = NodeQuery(descriptions = listOf("Accueil", "Home", "Startseite")),
        dmMarker = NodeQuery(descriptions = listOf("Back to chat", "Reply privately")),
        player = NodeQuery(
            ids = listOf("com.zhiliaoapp.musically:id/long_press_layout", "com.ss.android.ugc.trill:id/long_press_layout"),
            fullScreen = true,
        ),
        playerItem = NodeQuery(
            ids = listOf("com.zhiliaoapp.musically:id/long_press_layout", "com.ss.android.ugc.trill:id/long_press_layout"),
        ),
        playerExit = NodeQuery(descriptions = TIKTOK_INBOX),
        silentOnLaunch = true,
        barColorLight = 0xFFFFFFFF.toInt(),
        barColorDark = 0xFF000000.toInt(),
    )

    val snapchat = AppSelectors(
        tab = NodeQuery(ids = listOf("${SNAP}ngs_spotlight_icon_container")),
        homeTab = NodeQuery(ids = listOf("${SNAP}ngs_camera_icon_container")),
        player = NodeQuery(
            ids = listOf("${SNAP}spotlight_container"),
            fullScreen = true,
            alternative = NodeQuery(
                ids = listOf("${SNAP}opera_viewer"),
                fullScreen = true,
                markers = listOf("${SNAP}chrome_subscribe_button", "${SNAP}favorite"),
            ),
        ),
        storiesCover = StoriesCover(
            container = "${SNAP}ptr_container",
            keep = "${SNAP}friend_card_frame",
            discover = "${SNAP}df_large_story",
        ),
        overScreens = NodeQuery(ids = listOf("${SNAP}opera_viewer"), fullScreen = true),
        barColorLight = 0xFFFFFFFF.toInt(),
        barColorDark = 0xFF121212.toInt(),
        backgroundLight = 0xFFFFFFFF.toInt(),
        backgroundDark = 0xFF121212.toInt(),
    )

    val facebook = AppSelectors(
        tab = NodeQuery(descriptionPattern = Regex("Reels, .+", RegexOption.IGNORE_CASE)),
        homeTab = NodeQuery(descriptionPattern = Regex("(Accueil|Home|Startseite), .+", RegexOption.IGNORE_CASE)),
        player = NodeQuery(descriptions = FACEBOOK_REELS_PROFILE),
        backFirst = true,
        evaluateDelayMs = 150L,
        barColorLight = 0xFFFFFFFF.toInt(),
        barColorDark = 0xFF242526.toInt(),
        backgroundLight = 0xFFFFFFFF.toInt(),
        backgroundDark = 0xFF18191A.toInt(),
    )

    fun of(app: TargetApp) = when (app) {
        TargetApp.INSTAGRAM -> instagram
        TargetApp.YOUTUBE -> youtube
        TargetApp.TIKTOK -> tiktok
        TargetApp.SNAPCHAT -> snapchat
        TargetApp.FACEBOOK -> facebook
    }
}
