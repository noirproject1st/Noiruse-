package com.example.browser

import com.example.data.BookmarkEntity
import com.example.data.BrowserGeneralSettings
import com.example.data.BrowserProfileEntity
import com.example.data.DownloadEntity
import com.example.data.HistoryEntryEntity
import com.example.data.OfflinePageEntity
import com.example.data.PrivacySettings
import com.example.data.ProtectedSiteCount
import com.example.data.ReadingListEntity
import com.example.data.RecentlyClosedTabEntity
import com.example.data.SavedLoginEntity
import com.example.data.SearchEngine
import com.example.data.SitePermissionEntity
import com.example.data.StartWallpaper
import com.example.data.TabEntity
import com.example.data.TabGroupEntity
import com.example.data.ThemeMode
import com.example.data.TrackerHostCount
import com.example.util.ConnectionSecurityInfo
import com.example.util.SpeechState
import com.example.util.UrlResolver

enum class LibraryTab {
    BOOKMARKS,
    READING_LIST,
    HISTORY,
    OFFLINE,
}

enum class SitePermissionKind {
    CAMERA,
    MICROPHONE,
    LOCATION,
}

data class PendingSitePermissionRequest(
    val id: String,
    val host: String,
    val kinds: Set<SitePermissionKind>,
    val isPrivate: Boolean,
)

sealed interface WebErrorState {
    val failingUrl: String

    data class Offline(override val failingUrl: String) : WebErrorState

    data class LoadFailed(
        override val failingUrl: String,
        val errorCode: Int,
        val description: String,
    ) : WebErrorState

    data class SslError(override val failingUrl: String) : WebErrorState

    data class FraudulentSite(
        override val failingUrl: String,
        val reason: String,
    ) : WebErrorState
}

data class LinkPreviewTarget(
    val url: String,
    val imageUrl: String? = null,
    val isImageOnly: Boolean = false,
)

data class ClosedTabUndo(
    val tab: TabEntity,
    val wasActive: Boolean,
)

data class BrowserUiState(
    val tabs: List<TabEntity> = emptyList(),
    val privateTabs: List<TabEntity> = emptyList(),
    val groups: List<TabGroupEntity> = emptyList(),
    val activeGroupId: String = TabGroupEntity.DEFAULT_GROUP_ID,
    val recentlyClosedList: List<RecentlyClosedTabEntity> = emptyList(),
    val activeTabId: String? = null,
    val activePrivateTabId: String? = null,
    val isPrivateMode: Boolean = false,
    val isPrivateLocked: Boolean = false,
    val isRestoring: Boolean = true,
    val isAddressEditing: Boolean = false,
    val addressInput: String = "",
    val clipboardText: String? = null,
    val hasClipboardHint: Boolean = false,
    val isTabGridOpen: Boolean = false,
    val isGroupsSheetOpen: Boolean = false,
    val isRecentlyClosedSheetOpen: Boolean = false,
    val isLibrarySheetOpen: Boolean = false,
    val activeLibraryTab: LibraryTab = LibraryTab.BOOKMARKS,
    val isPageActionsOpen: Boolean = false,
    val isCustomizeStartOpen: Boolean = false,
    val isPrivacyReportOpen: Boolean = false,
    val isSitePermissionsOpen: Boolean = false,
    val isClearDataOpen: Boolean = false,
    val pendingSitePermission: PendingSitePermissionRequest? = null,
    val linkPreview: LinkPreviewTarget? = null,
    val isBarCompact: Boolean = false,
    val isOnline: Boolean = true,
    val isLoading: Boolean = false,
    val loadProgress: Float = 0f,
    val isSlowPage: Boolean = false,
    val pageError: WebErrorState? = null,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.AUTO,
    val wallpaper: StartWallpaper = StartWallpaper.DEFAULT,
    val customWallpaperPath: String? = null,
    val showFavorites: Boolean = true,
    val showFrequentlyVisited: Boolean = true,
    val bookmarks: List<BookmarkEntity> = emptyList(),
    val favorites: List<BookmarkEntity> = emptyList(),
    val historyEntries: List<HistoryEntryEntity> = emptyList(),
    val frequentlyVisited: List<HistoryEntryEntity> = emptyList(),
    val readingList: List<ReadingListEntity> = emptyList(),
    val offlinePages: List<OfflinePageEntity> = emptyList(),
    val historySearchQuery: String = "",
    val privacySettings: PrivacySettings = PrivacySettings(),
    val totalTrackersBlocked: Int = 0,
    val privateSessionBlockedCount: Int = 0,
    val topBlockedTrackers: List<TrackerHostCount> = emptyList(),
    val recentProtectedSites: List<ProtectedSiteCount> = emptyList(),
    val sitePermissions: List<SitePermissionEntity> = emptyList(),
    val statusToast: String? = null,
    val recentlyClosed: ClosedTabUndo? = null,
    val thumbnailsVersion: Int = 0,
    val webViewVersion: Int = 0,
    // Phase 5 state
    val generalSettings: BrowserGeneralSettings = BrowserGeneralSettings(),
    val profiles: List<BrowserProfileEntity> = emptyList(),
    val activeProfileId: String = BrowserProfileEntity.DEFAULT_PROFILE_ID,
    val downloads: List<DownloadEntity> = emptyList(),
    val savedLogins: List<SavedLoginEntity> = emptyList(),
    val isDesktopSiteActive: Boolean = false,
    val activeTextZoomPercent: Int = 100,
    val isReaderOpen: Boolean = false,
    val isReaderLoading: Boolean = false,
    val readerArticle: ReaderArticle? = null,
    val speechState: SpeechState = SpeechState(),
    val isFindInPageOpen: Boolean = false,
    val findQuery: String = "",
    val findActiveMatch: Int = 0,
    val findTotalMatches: Int = 0,
    val isTranslateSheetOpen: Boolean = false,
    val isDownloadsSheetOpen: Boolean = false,
    val isProfilesSheetOpen: Boolean = false,
    val isAutofillSheetOpen: Boolean = false,
    val isSettingsSheetOpen: Boolean = false,
    // Noiruse iOS 26 Liquid Glass UI state
    val isMoreMenuOpen: Boolean = false,
    val isQuickPageMenuOpen: Boolean = false,
    val isPageMenuSheetOpen: Boolean = false,
    val isAddBookmarkToOpen: Boolean = false,
    val isHideModeActive: Boolean = false,
    val hiddenSelectorsForCurrentHost: List<String> = emptyList(),
    val isConnectionSecurityOpen: Boolean = false,
    val connectionSecurityInfo: ConnectionSecurityInfo? = null,
    val isReportIssueOpen: Boolean = false,
    val isToolbarManuallyHidden: Boolean = false,
    val sampledPageColorArgb: Int? = null,
    val sampledTopColorArgb: Int? = null,
    val sampledBottomColorArgb: Int? = null,
    val activePageScrollY: Int = 0,
    val currentPageTrackersBlocked: Int = 0,
    val isMultiProfileSupported: Boolean = false,
    val showGoogleSignInBanner: Boolean = false,
    val isTranslatingOnDevice: Boolean = false,
    val downloadProgressBytes: Map<String, Pair<Long, Long>> = emptyMap(),
    val downloadLiveProgress: Map<String, com.example.util.DownloadLiveProgress> = emptyMap(),
) {
    val activeProfile: BrowserProfileEntity?
        get() = profiles.firstOrNull { it.id == activeProfileId } ?: profiles.firstOrNull()

    val effectiveSearchEngine: SearchEngine
        get() = activeProfile?.let { SearchEngine.fromId(it.searchEngineId) } ?: generalSettings.searchEngine

    val savedLoginsForActiveProfile: List<SavedLoginEntity>
        get() = savedLogins.filter { it.profileId == activeProfileId }

    val tabsForActiveProfile: List<TabEntity>
        get() = tabs.filter { it.profileId == activeProfileId }

    val groupsForActiveProfile: List<TabGroupEntity>
        get() = groups.filter { it.profileId == activeProfileId }

    val bookmarksForActiveProfile: List<BookmarkEntity>
        get() = bookmarks.filter { it.profileId == activeProfileId }

    val favoritesForActiveProfile: List<BookmarkEntity>
        get() = favorites.filter { it.profileId == activeProfileId }

    val tabsInActiveGroup: List<TabEntity>
        get() = if (isPrivateMode) privateTabs else tabsForActiveProfile.filter { it.groupId == activeGroupId }

    val pinnedTabsInActiveGroup: List<TabEntity>
        get() = if (isPrivateMode) emptyList() else tabsInActiveGroup.filter { it.isPinned }

    val regularTabsInActiveGroup: List<TabEntity>
        get() = if (isPrivateMode) privateTabs else tabsInActiveGroup.filter { !it.isPinned }

    val activeGroup: TabGroupEntity?
        get() = groupsForActiveProfile.firstOrNull { it.id == activeGroupId } ?: groupsForActiveProfile.firstOrNull()

    val currentActiveTabId: String?
        get() = if (isPrivateMode) activePrivateTabId else activeTabId

    val activeTab: TabEntity?
        get() = if (isPrivateMode) {
            privateTabs.firstOrNull { it.id == activePrivateTabId } ?: privateTabs.firstOrNull()
        } else {
            tabsInActiveGroup.firstOrNull { it.id == activeTabId }
                ?: tabs.firstOrNull { it.id == activeTabId }
                ?: tabsInActiveGroup.firstOrNull()
                ?: tabs.firstOrNull()
        }

    val currentHost: String
        get() {
            val url = activeTab?.url.orEmpty()
            return if (url.isBlank() || UrlResolver.isOfflineFile(url)) "" else UrlResolver.displayHost(url)
        }

    val isOnStartPage: Boolean
        get() = activeTab?.isBlank ?: true

    val tabCount: Int
        get() = tabsInActiveGroup.size

    val isCurrentPageBookmarked: Boolean
        get() {
            val url = activeTab?.url ?: return false
            return url.isNotBlank() && bookmarksForActiveProfile.any { it.url == url }
        }

    val isCurrentPageFavorite: Boolean
        get() {
            val url = activeTab?.url ?: return false
            return url.isNotBlank() && favoritesForActiveProfile.any { it.url == url }
        }

    val isCurrentPageInReadingList: Boolean
        get() {
            val url = activeTab?.url ?: return false
            return url.isNotBlank() && readingList.any { it.url == url }
        }

    val isCurrentPageSavedOffline: Boolean
        get() {
            val url = activeTab?.url ?: return false
            return url.isNotBlank() && offlinePages.any { it.url == url || "file://${it.archivePath}" == url }
        }
}
