package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.browser.LibraryTab
import com.example.data.BookmarkEntity
import com.example.data.HistoryEntryEntity
import com.example.data.OfflinePageEntity
import com.example.data.ReadingListEntity
import com.example.ui.theme.NoiruseThemeTokens
import com.example.util.UrlResolver
import java.util.Calendar

@Composable
fun LibrarySheet(
    activeTab: LibraryTab,
    bookmarks: List<BookmarkEntity>,
    readingList: List<ReadingListEntity>,
    historyEntries: List<HistoryEntryEntity>,
    offlinePages: List<OfflinePageEntity>,
    historySearchQuery: String,
    onSelectTab: (LibraryTab) -> Unit,
    onOpenUrl: (String) -> Unit,
    onAddBookmark: (url: String, title: String, isFavorite: Boolean) -> Unit,
    onToggleBookmarkFavorite: (String, Boolean) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onToggleReadingRead: (String, Boolean) -> Unit,
    onDeleteReadingItem: (String) -> Unit,
    onHistorySearchChange: (String) -> Unit,
    onDeleteHistoryEntry: (String) -> Unit,
    onClearHistory: () -> Unit,
    onOpenOfflinePage: (OfflinePageEntity) -> Unit,
    onDeleteOfflinePage: (OfflinePageEntity) -> Unit,
    onClearOfflinePages: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = NoiruseThemeTokens.glass
    var showAddBookmarkDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var showClearOfflineDialog by remember { mutableStateOf(false) }
    var readingUnreadOnly by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .background(glass.glassScrim)
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .clickable(enabled = false, onClick = {})
                .testTag("library_sheet"),
            shape = RoundedCornerShape(30.dp),
            strong = true,
            elevation = 22.dp,
        ) {
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.library_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    when (activeTab) {
                        LibraryTab.BOOKMARKS -> IconButton(
                            onClick = { showAddBookmarkDialog = true },
                            modifier = Modifier.testTag("library_add_bookmark_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.bookmark_add),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }

                        LibraryTab.HISTORY -> if (historyEntries.isNotEmpty() || historySearchQuery.isNotBlank()) {
                            TextButton(
                                onClick = { showClearHistoryDialog = true },
                                modifier = Modifier.testTag("library_clear_history_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.action_clear_all),
                                    color = glass.dangerTint,
                                )
                            }
                        }

                        LibraryTab.OFFLINE -> if (offlinePages.isNotEmpty()) {
                            TextButton(
                                onClick = { showClearOfflineDialog = true },
                                modifier = Modifier.testTag("library_clear_offline_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.action_clear_all),
                                    color = glass.dangerTint,
                                )
                            }
                        }

                        LibraryTab.READING_LIST -> Unit
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("library_sheet_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Segmented 4-tab bar
                LibrarySegmentedTabs(
                    activeTab = activeTab,
                    onSelectTab = onSelectTab,
                )

                Spacer(modifier = Modifier.height(14.dp))

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (activeTab) {
                        LibraryTab.BOOKMARKS -> BookmarksTabContent(
                            bookmarks = bookmarks,
                            onOpenUrl = onOpenUrl,
                            onToggleFavorite = onToggleBookmarkFavorite,
                            onDelete = onDeleteBookmark,
                        )

                        LibraryTab.READING_LIST -> ReadingListTabContent(
                            items = readingList,
                            unreadOnly = readingUnreadOnly,
                            onToggleFilter = { readingUnreadOnly = it },
                            onOpenUrl = onOpenUrl,
                            onToggleRead = onToggleReadingRead,
                            onDelete = onDeleteReadingItem,
                        )

                        LibraryTab.HISTORY -> HistoryTabContent(
                            entries = historyEntries,
                            searchQuery = historySearchQuery,
                            onSearchChange = onHistorySearchChange,
                            onOpenUrl = onOpenUrl,
                            onDelete = onDeleteHistoryEntry,
                        )

                        LibraryTab.OFFLINE -> OfflineTabContent(
                            pages = offlinePages,
                            onOpen = onOpenOfflinePage,
                            onDelete = onDeleteOfflinePage,
                        )
                    }
                }
            }
        }
    }

    if (showAddBookmarkDialog) {
        AddBookmarkDialog(
            defaultFavorite = false,
            onConfirm = { url, title, fav ->
                showAddBookmarkDialog = false
                onAddBookmark(url, title, fav)
            },
            onDismiss = { showAddBookmarkDialog = false },
        )
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text(stringResource(R.string.history_clear_title)) },
            text = { Text(stringResource(R.string.history_clear_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearHistoryDialog = false
                        onClearHistory()
                    },
                ) {
                    Text(stringResource(R.string.action_clear_all), color = glass.dangerTint)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showClearOfflineDialog) {
        AlertDialog(
            onDismissRequest = { showClearOfflineDialog = false },
            title = { Text(stringResource(R.string.offline_clear_confirm_title)) },
            text = { Text(stringResource(R.string.offline_clear_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearOfflineDialog = false
                        onClearOfflinePages()
                    },
                ) {
                    Text(stringResource(R.string.action_delete), color = glass.dangerTint)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearOfflineDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun LibrarySegmentedTabs(
    activeTab: LibraryTab,
    onSelectTab: (LibraryTab) -> Unit,
) {
    val glass = NoiruseThemeTokens.glass
    val tabs = listOf(
        Triple(LibraryTab.BOOKMARKS, stringResource(R.string.library_tab_bookmarks), Icons.Rounded.Bookmark),
        Triple(LibraryTab.READING_LIST, stringResource(R.string.library_tab_reading_list), Icons.Rounded.MenuBook),
        Triple(LibraryTab.HISTORY, stringResource(R.string.library_tab_history), Icons.Rounded.History),
        Triple(LibraryTab.OFFLINE, stringResource(R.string.library_tab_offline), Icons.Rounded.DownloadDone),
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(glass.glassFillInput.copy(alpha = 0.7f))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        tabs.forEach { (tab, label, icon) ->
            val selected = tab == activeTab
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) MaterialTheme.colorScheme.primary else glass.glassFillInput.copy(alpha = 0f))
                    .clickable { onSelectTab(tab) }
                    .testTag("library_tab_${tab.name.lowercase()}"),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun BookmarksTabContent(
    bookmarks: List<BookmarkEntity>,
    onOpenUrl: (String) -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit,
) {
    val glass = NoiruseThemeTokens.glass
    var searchQuery by remember { mutableStateOf("") }
    val filtered = remember(bookmarks, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            bookmarks
        } else {
            bookmarks.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.url.contains(q, ignoreCase = true) ||
                    it.folder.contains(q, ignoreCase = true)
            }
        }
    }

    if (bookmarks.isEmpty()) {
        LibraryEmptyState(
            icon = Icons.Rounded.Bookmark,
            title = stringResource(R.string.bookmarks_empty_title),
            body = stringResource(R.string.bookmarks_empty_body),
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            singleLine = true,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { searchQuery = "" },
                        modifier = Modifier.testTag("bookmarks_search_clear"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.search_field_clear),
                        )
                    }
                }
            },
            placeholder = { Text(stringResource(R.string.history_search_hint)) },
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bookmarks_search_input"),
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filtered, key = { it.id }) { item ->
                val host = UrlResolver.displayHost(item.url)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(glass.glassFillInput.copy(alpha = 0.55f))
                        .clickable { onOpenUrl(item.url) }
                        .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                        .testTag("bookmark_row_${item.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                Icon(
                    imageVector = if (UrlResolver.isSecure(item.url)) Icons.Rounded.Lock else Icons.Rounded.Public,
                    contentDescription = null,
                    tint = if (UrlResolver.isSecure(item.url)) glass.secureTint else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title.ifBlank { host },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = host,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = { onToggleFavorite(item.id, !item.isFavorite) },
                    modifier = Modifier.testTag("bookmark_fav_${item.id}"),
                ) {
                    Icon(
                        imageVector = if (item.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = stringResource(
                            if (item.isFavorite) R.string.bookmark_remove_favorite else R.string.bookmark_add_favorite,
                        ),
                        tint = if (item.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = { onDelete(item.id) },
                    modifier = Modifier.testTag("bookmark_delete_${item.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun ReadingListTabContent(
    items: List<ReadingListEntity>,
    unreadOnly: Boolean,
    onToggleFilter: (Boolean) -> Unit,
    onOpenUrl: (String) -> Unit,
    onToggleRead: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit,
) {
    val glass = NoiruseThemeTokens.glass
    val visibleItems = remember(items, unreadOnly) {
        if (unreadOnly) items.filter { !it.isRead } else items
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !unreadOnly,
                onClick = { onToggleFilter(false) },
                label = { Text(stringResource(R.string.reading_list_filter_all)) },
                modifier = Modifier.testTag("reading_filter_all"),
            )
            FilterChip(
                selected = unreadOnly,
                onClick = { onToggleFilter(true) },
                label = { Text(stringResource(R.string.reading_list_filter_unread)) },
                modifier = Modifier.testTag("reading_filter_unread"),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))

        if (visibleItems.isEmpty()) {
            LibraryEmptyState(
                icon = Icons.Rounded.MenuBook,
                title = stringResource(R.string.reading_list_empty_title),
                body = stringResource(R.string.reading_list_empty_body),
            )
            return
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(visibleItems, key = { it.id }) { item ->
                val host = UrlResolver.displayHost(item.url)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(glass.glassFillInput.copy(alpha = 0.55f))
                        .clickable { onOpenUrl(item.url) }
                        .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                        .testTag("reading_row_${item.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = { onToggleRead(item.id, !item.isRead) },
                        modifier = Modifier.testTag("reading_toggle_${item.id}"),
                    ) {
                        Icon(
                            imageVector = if (item.isRead) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = stringResource(
                                if (item.isRead) R.string.reading_list_mark_unread else R.string.reading_list_mark_read,
                            ),
                            tint = if (item.isRead) glass.secureTint else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title.ifBlank { host },
                            style = MaterialTheme.typography.titleSmall,
                            color = if (item.isRead) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = host,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = { onDelete(item.id) },
                        modifier = Modifier.testTag("reading_delete_${item.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryTabContent(
    entries: List<HistoryEntryEntity>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    val glass = NoiruseThemeTokens.glass
    val todayLabel = stringResource(R.string.history_today)
    val yesterdayLabel = stringResource(R.string.history_yesterday)
    val earlierLabel = stringResource(R.string.history_earlier)

    val grouped = remember(entries, todayLabel, yesterdayLabel, earlierLabel) {
        val startOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val startOfYesterday = startOfToday - 86_400_000L
        entries.groupBy { entry ->
            when {
                entry.lastVisitedAt >= startOfToday -> todayLabel
                entry.lastVisitedAt >= startOfYesterday -> yesterdayLabel
                else -> earlierLabel
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            singleLine = true,
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.search_field_clear),
                        )
                    }
                }
            },
            placeholder = { Text(stringResource(R.string.history_search_hint)) },
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("history_search_input"),
        )
        Spacer(modifier = Modifier.height(12.dp))

        if (entries.isEmpty()) {
            LibraryEmptyState(
                icon = Icons.Rounded.History,
                title = stringResource(
                    if (searchQuery.isBlank()) R.string.history_empty_title else R.string.history_no_matches,
                ),
                body = if (searchQuery.isBlank()) stringResource(R.string.history_empty_body) else "",
            )
            return
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            grouped.forEach { (section, sectionEntries) ->
                item(key = "header_$section") {
                    Text(
                        text = section,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp, start = 4.dp),
                    )
                }
                items(sectionEntries, key = { it.id }) { entry ->
                    val host = UrlResolver.displayHost(entry.url)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(glass.glassFillInput.copy(alpha = 0.55f))
                            .clickable { onOpenUrl(entry.url) }
                            .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                            .testTag("history_row_${entry.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.title.ifBlank { host },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = host,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = { onDelete(entry.id) },
                            modifier = Modifier.testTag("history_delete_${entry.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineTabContent(
    pages: List<OfflinePageEntity>,
    onOpen: (OfflinePageEntity) -> Unit,
    onDelete: (OfflinePageEntity) -> Unit,
) {
    val glass = NoiruseThemeTokens.glass
    if (pages.isEmpty()) {
        LibraryEmptyState(
            icon = Icons.Rounded.DownloadDone,
            title = stringResource(R.string.offline_empty_title),
            body = stringResource(R.string.offline_empty_body),
        )
        return
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(pages, key = { it.id }) { page ->
            val host = UrlResolver.displayHost(page.url)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(glass.glassFillInput.copy(alpha = 0.55f))
                    .clickable { onOpen(page) }
                    .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                    .testTag("offline_row_${page.id}"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.DownloadDone,
                    contentDescription = null,
                    tint = glass.secureTint,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = page.title.ifBlank { host },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "$host · ${formatBytes(page.sizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = { onDelete(page) },
                    modifier = Modifier.testTag("offline_delete_${page.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryEmptyState(
    icon: ImageVector,
    title: String,
    body: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(38.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        if (body.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun AddBookmarkDialog(
    defaultFavorite: Boolean,
    onConfirm: (url: String, title: String, isFavorite: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (defaultFavorite) R.string.bookmark_add_favorite else R.string.bookmark_add,
                ),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.bookmark_add_title_hint)) },
                    modifier = Modifier.fillMaxWidth().testTag("add_bookmark_title_input"),
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.bookmark_add_url_hint)) },
                    modifier = Modifier.fillMaxWidth().testTag("add_bookmark_url_input"),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = url.isNotBlank(),
                onClick = { onConfirm(url.trim(), title.trim(), defaultFavorite) },
                modifier = Modifier.testTag("add_bookmark_confirm_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

private fun formatBytes(bytes: Long): String = when {
    bytes <= 0L -> "Saved"
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> String.format("%.1f MB", bytes / (1024f * 1024f))
}
