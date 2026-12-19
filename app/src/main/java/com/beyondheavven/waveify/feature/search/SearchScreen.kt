package com.beyondheavven.waveify.feature.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.beyondheavven.waveify.core.model.TrackUiModel
import com.beyondheavven.waveify.core.search.SearchSource
import com.beyondheavven.waveify.core.ui.component.TrackItem
import com.beyondheavven.waveify.data.repository.LibraryFilter
import com.beyondheavven.waveify.feature.library.LibraryEmptyState
import com.beyondheavven.waveify.feature.library.LibraryViewModel
import com.beyondheavven.waveify.feature.library.components.LibraryFilterChip
import com.beyondheavven.waveify.feature.library.components.LibrarySearchBar
import com.beyondheavven.waveify.feature.player.waveify.WaveifyPlayer
import com.beyondheavven.waveify.theme.WaveifyColors

/**
 * Searches the whole Spotify and SoundCloud catalogs as you type. Matches from the user's own
 * library come first, then catalog results from both services, with more loaded on scroll.
 */
@Composable
fun SearchScreen(
    padding: PaddingValues,
    onNavigateToProfile: () -> Unit = {},
    viewModel: SearchViewModel = viewModel(),
    libraryViewModel: LibraryViewModel = viewModel()
) {
    val context = LocalContext.current
    val palette = WaveifyColors.current

    LaunchedEffect(Unit) {
        libraryViewModel.syncLibrary()
    }

    val library = libraryViewModel.allTracks
    val sections = remember(
        library, viewModel.spotifyResults, viewModel.soundCloudResults, viewModel.source, viewModel.resultsQuery
    ) { viewModel.sections(library) }
    val playQueue = remember(sections) { sections.library + sections.catalog }

    val listState = rememberLazyListState()
    val nearEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && last >= info.totalItemsCount - 6
        }
    }
    LaunchedEffect(listState) {
        snapshotFlow { nearEnd }.collect { if (it) viewModel.loadMore() }
    }
    // New results start from the top.
    LaunchedEffect(viewModel.resultsQuery, viewModel.source) {
        if (listState.firstVisibleItemIndex > 0) listState.scrollToItem(0)
    }

    val play: (TrackUiModel) -> Unit = { track ->
        viewModel.onResultPlayed()
        WaveifyPlayer.play(track, playQueue, context)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = padding.calculateTopPadding())
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            Spacer(modifier = Modifier.height(28.dp))
            Text(
                text = "Search",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Spotify and SoundCloud in one place",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted
            )
            Spacer(modifier = Modifier.height(20.dp))

            LibrarySearchBar(
                query = viewModel.query,
                onQueryChange = viewModel::onQueryChange,
                placeholder = "Artists, tracks, mixes",
                onSearch = { viewModel.submit() }
            )

            Box(modifier = Modifier.fillMaxWidth().height(3.dp)) {
                if (viewModel.isSearching) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .height(2.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = palette.subtleBorder
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            LibraryFilterChip(
                selectedFilter = viewModel.source.toFilter(),
                onFilterSelected = { viewModel.onSourceSelected(it.toSource()) }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        val bottomPadding = padding.calculateBottomPadding() + 24.dp
        when {
            viewModel.query.isBlank() -> RecentSearchesList(
                recent = viewModel.recentSearches,
                onPick = { viewModel.submit(it) },
                onRemove = viewModel::removeRecent,
                onClear = viewModel::clearRecent,
                bottomPadding = bottomPadding
            )

            sections.isEmpty && viewModel.resultsQuery.isNotBlank() && !viewModel.isSearching -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    LibraryEmptyState(message = "Nothing found for \"${viewModel.resultsQuery}\"")
                    SearchNotices(viewModel, onNavigateToProfile)
                }
            }

            else -> LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomPadding)
            ) {
                item(key = "notices") { SearchNotices(viewModel, onNavigateToProfile) }

                if (sections.library.isNotEmpty()) {
                    item(key = "h_library") { SectionHeader("In your library") }
                    trackRows(sections.library, keyPrefix = "lib_", onPlay = play)
                }
                if (sections.catalog.isNotEmpty()) {
                    item(key = "h_catalog") {
                        SectionHeader(
                            when (viewModel.source) {
                                SearchSource.ALL -> "Spotify and SoundCloud"
                                SearchSource.SPOTIFY -> "Spotify"
                                SearchSource.SOUNDCLOUD -> "SoundCloud"
                            }
                        )
                    }
                    trackRows(sections.catalog, keyPrefix = "cat_", onPlay = play)
                }
                if (viewModel.isLoadingMore) {
                    item(key = "more") {
                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun LazyListScope.trackRows(
    tracks: List<TrackUiModel>,
    keyPrefix: String,
    onPlay: (TrackUiModel) -> Unit
) {
    items(tracks, key = { keyPrefix + it.id }, contentType = { "track" }) { track ->
        val palette = WaveifyColors.current
        Column(modifier = Modifier.animateItem()) {
            TrackItem(track = track, onClick = { onPlay(track) })
            HorizontalDivider(
                modifier = Modifier.padding(start = 80.dp),
                thickness = 1.dp,
                color = palette.subtleBorder
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = WaveifyColors.current.muted,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp)
    )
}

/** Why a service is missing from the results: not connected, or its request failed. */
@Composable
private fun SearchNotices(viewModel: SearchViewModel, onNavigateToProfile: () -> Unit) {
    val palette = WaveifyColors.current
    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
        if (viewModel.source != SearchSource.SOUNDCLOUD && !viewModel.canSearchSpotify) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Spotify isn't connected, so only SoundCloud is searched.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onNavigateToProfile) { Text("Connect") }
            }
        }
        listOfNotNull(
            viewModel.spotifyError?.takeIf { viewModel.source != SearchSource.SOUNDCLOUD }?.let { "Spotify: $it" },
            viewModel.soundCloudError?.takeIf { viewModel.source != SearchSource.SPOTIFY }?.let { "SoundCloud: $it" }
        ).forEach { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun RecentSearchesList(
    recent: List<String>,
    onPick: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp
) {
    val palette = WaveifyColors.current
    if (recent.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LibraryEmptyState(message = "Type an artist or track to search Spotify and SoundCloud")
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding)
    ) {
        item(key = "recent_header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Recent searches",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.muted
                )
                TextButton(onClick = onClear) { Text("Clear") }
            }
        }
        items(recent, key = { "recent_$it" }) { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .clickable { onPick(item) }
                    .padding(start = 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Rounded.History,
                    contentDescription = null,
                    tint = palette.muted,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = item,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 14.dp)
                )
                IconButton(onClick = { onRemove(item) }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = palette.muted)
                }
            }
        }
    }
}

private fun SearchSource.toFilter(): LibraryFilter = when (this) {
    SearchSource.ALL -> LibraryFilter.ALL
    SearchSource.SPOTIFY -> LibraryFilter.SPOTIFY
    SearchSource.SOUNDCLOUD -> LibraryFilter.SOUNDCLOUD
}

private fun LibraryFilter.toSource(): SearchSource = when (this) {
    LibraryFilter.ALL -> SearchSource.ALL
    LibraryFilter.SPOTIFY -> SearchSource.SPOTIFY
    LibraryFilter.SOUNDCLOUD -> SearchSource.SOUNDCLOUD
}
