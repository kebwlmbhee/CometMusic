package com.example.cometmusic.ui.songlist

import androidx.core.net.toUri
import android.net.Uri
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.filled.Check
import androidx.compose.animation.animateColorAsState
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.ui.res.stringResource
import android.content.ComponentName
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.cometmusic.ui.toMediaItem
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil.compose.AsyncImage
import com.example.cometmusic.R
import com.example.cometmusic.data.SharedData
import com.example.cometmusic.model.Song
import com.example.cometmusic.service.PlaybackService
import com.example.cometmusic.ui.PlayerViewModel
import com.example.cometmusic.ui.theme.Gray
import com.example.cometmusic.ui.theme.LightGreen
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import java.text.DecimalFormat
import java.util.Locale
import kotlin.math.pow

@OptIn(ExperimentalMaterial3Api::class)
@UnstableApi
@Composable
fun SongListScreen(
    playerViewModel: PlayerViewModel,
    onNavigateToPlayer: () -> Unit
) {
    val context = LocalContext.current
    val sharedData = remember { SharedData(context) }
    val songs by playerViewModel.songsFlow.collectAsStateWithLifecycle()
    val searchQuery by playerViewModel.searchQueryFlow.collectAsStateWithLifecycle()
    val filteredSongs by playerViewModel.filteredSongsFlow.collectAsStateWithLifecycle()
    val player by playerViewModel.playerFlow.collectAsStateWithLifecycle()
    val isPlaying by playerViewModel.isPlayingFlow.collectAsStateWithLifecycle()
    val currentSongName by playerViewModel.currentSongNameFlow.collectAsStateWithLifecycle()
    val currentMediaId by playerViewModel.currentMediaIdFlow.collectAsStateWithLifecycle()

    var isSearchActive by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showSortDialog by remember { mutableStateOf(false) }
    var isBackPressedOnce by remember { mutableStateOf(false) }
    var pendingFullListScrollIndex by remember { mutableStateOf<Int?>(null) }

    val listState = rememberLazyListState()
    val displayedSongs = if (searchQuery.isBlank()) songs.orEmpty() else filteredSongs

    // Scroll to the saved (current) song once on initial load. The loading spinner covers the
    // list until this is done, so the user never sees the list jump from the top.
    // Saveable: coming back from PlayerScreen should not show the spinner again.
    val initialScrollDone = rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val loaded = snapshotFlow { songs }.first { it != null }.orEmpty()
        if (loaded.isNotEmpty()) {
            // ponytail: 1 s cap so a player that never reports a current item can't leave the
            // spinner up forever; the list then simply opens at the player's index (or the top).
            withTimeoutOrNull(1_000) { snapshotFlow { currentMediaId }.first { it != null } }
            val targetIndex = playerViewModel.getPlayerCurrentIndex().coerceIn(0, loaded.size - 1)
            snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it > targetIndex }
            listState.scrollToItem(targetIndex)
        }
        initialScrollDone.value = true
    }

    // Scroll requests: current song (notification tap → onResume, folder reload) or top of the
    // list (sort change). The request is only recorded here; the scroll runs in the effect
    // below, keyed on `songs`, so it happens after the LazyColumn has the new list. Scrolling
    // straight from the collector raced a re-sort: it scrolled the old order, then LazyColumn
    // kept that (wrong) item on screen by key once the new order arrived.
    // Holds how to compute the target index; null = nothing pending.
    var pendingScrollTarget by remember { mutableStateOf<(() -> Int)?>(null) }
    LaunchedEffect(Unit) {
        launch {
            playerViewModel.scrollToCurrentSong.collect {
                pendingScrollTarget = { playerViewModel.getPlayerCurrentIndex() }
            }
        }
        playerViewModel.scrollToTop.collect { pendingScrollTarget = { 0 } }
    }
    LaunchedEffect(pendingScrollTarget, songs) {
        // songs == null: still loading; this re-runs when the list arrives.
        val target = pendingScrollTarget ?: return@LaunchedEffect
        if (songs == null) return@LaunchedEffect
        val targetIndex = target()
        // Without this, scrollToItem(targetIndex) may run while the list still has the
        // old (smaller) song count and the index gets clamped to the old last item.
        snapshotFlow { listState.layoutInfo.totalItemsCount }
            .first { count -> count > targetIndex }
        listState.scrollToItem(targetIndex)
        pendingScrollTarget = null
    }

    LaunchedEffect(isSearchActive, searchQuery, displayedSongs.size) {
        if (isSearchActive && searchQuery.isNotBlank() && displayedSongs.isNotEmpty()) {
            listState.scrollToItem(0)
        }
    }

    fun closeSearchAndScrollTo(index: Int = playerViewModel.getPlayerCurrentIndex()) {
        val songCount = songs?.size ?: 0
        pendingFullListScrollIndex = if (songCount > 0) {
            index.coerceIn(0, songCount - 1)
        } else {
            null
        }
        isSearchActive = false
        playerViewModel.setSearchQuery("")
    }

    LaunchedEffect(isSearchActive, searchQuery, songs?.size, pendingFullListScrollIndex) {
        val targetIndex = pendingFullListScrollIndex ?: return@LaunchedEffect
        val songCount = songs?.size ?: return@LaunchedEffect
        if (isSearchActive || searchQuery.isNotEmpty() || songCount == 0) return@LaunchedEffect

        snapshotFlow { listState.layoutInfo.totalItemsCount }
            .first { count -> count >= songCount && count > targetIndex }
        listState.scrollToItem(targetIndex)
        pendingFullListScrollIndex = null
    }

    // Back press double-tap to exit
    BackHandler {
        if (isSearchActive) {
            closeSearchAndScrollTo()
        } else if (isBackPressedOnce) {
            (context as? android.app.Activity)?.finish()
        } else {
            isBackPressedOnce = true
            Toast.makeText(context, R.string.click_double_back_message, Toast.LENGTH_SHORT).show()
            kotlinx.coroutines.MainScope().launch {
                kotlinx.coroutines.delay(2000)
                isBackPressedOnce = false
            }
        }
    }

    // Initialize player/session and fetch songs
    LaunchedEffect(Unit) {
        // This effect runs again on cold start (twice within ~100 ms) and on every return from
        // PlayerScreen. Build the controller only once; a second build leaks a binding that
        // keeps PlaybackService alive after it is closed.
        val existing = playerViewModel.controllerFuture
        if (existing != null) {
            // Still connecting: the first run's listener will fetch songs.
            if (existing.isDone) fetchAndSetupSongs(playerViewModel, sharedData)
            return@LaunchedEffect
        }

        val sessionToken = playerViewModel.sessionTokenFlow.value
            ?: SessionToken(context, ComponentName(context, PlaybackService::class.java)).also {
                playerViewModel.setSessionToken(it)
            }

        // Bind with the application context: the controller lives in the ViewModel and is
        // released in onCleared(). Binding with the Activity makes the system force-unbind on
        // Activity destroy, and media3's later unbindService() then crashes with
        // "Service not registered".
        val future = MediaController.Builder(context.applicationContext, sessionToken).buildAsync()
        playerViewModel.controllerFuture = future
        future.addListener({
            try {
                val mediaController = future.get()
                playerViewModel.setPlayer(mediaController)
                playerViewModel.updateIsPlaying(mediaController.isPlaying)
                fetchAndSetupSongs(playerViewModel, sharedData)
                mediaController.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        playerViewModel.updateIsPlaying(isPlaying)
                    }
                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        playerViewModel.setCurrentSongNameFromItem(mediaItem)
                    }
                })
            } catch (e: Exception) {
                Toast.makeText(context, e.message, Toast.LENGTH_SHORT).show()
            }
        }, MoreExecutors.directExecutor())
    }

    // Folder picker launcher
    val folderPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            val uriString = uri.toString()
            if (uriString == sharedData.chooseDir) {
                Toast.makeText(context, R.string.same_as_current_music_folder, Toast.LENGTH_SHORT).show()
            } else {
                sharedData.chooseDir = uriString
                reloadFolder(playerViewModel, sharedData)
            }
        }
    }

    if (showSortDialog) {
        SortOrderDialog(
            initialByName = sharedData.sortByName,
            initialReversed = sharedData.sortReversed,
            onChange = { byName, reversed -> playerViewModel.setSortOrder(byName, reversed) },
            onDismiss = { showSortDialog = false }
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (isSearchActive) {
                val focusRequester = remember { FocusRequester() }
                LaunchedEffect(Unit) { focusRequester.requestFocus() }
                TopAppBar(
                    title = {
                        TextField(
                            value = searchQuery,
                            onValueChange = playerViewModel::setSearchQuery,
                            placeholder = { Text(context.getString(R.string.toolbar_search)) },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            closeSearchAndScrollTo()
                        }) {
                            Icon(Icons.Default.Close, contentDescription = context.getString(R.string.toolbar_search))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            } else {
                TopAppBar(
                    title = {
                        // Current folder + song count instead of the app name. Re-read on every
                        // recomposition; a folder change reloads `songs`, which recomposes this.
                        val folderName = sharedData.chooseDir?.let(::folderDisplayName)
                            ?: stringResource(R.string.all_music)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(24.dp))
                            Text(
                                text = folderName,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                // fill = false: a long folder name ellipsizes but the count stays visible.
                                modifier = Modifier.padding(start = 8.dp).weight(1f, fill = false)
                            )
                            songs?.let {
                                Icon(
                                    Icons.Default.Audiotrack,
                                    contentDescription = stringResource(R.string.song_count),
                                    modifier = Modifier.padding(start = 16.dp).size(24.dp)
                                )
                                Text(
                                    text = it.size.toString(),
                                    style = MaterialTheme.typography.titleLarge,
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { isSearchActive = true }) {
                            Icon(Icons.Default.Search, contentDescription = context.getString(R.string.toolbar_search))
                        }
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = context.getString(R.string.toolbar_more))
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text(context.getString(R.string.choose_music_folder)) },
                                leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    folderPickerLauncher.launch(null)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(context.getString(R.string.show_all_music)) },
                                leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    // Same as the old Java reloadAll(null): clear the chosen folder
                                    // so the scan covers all music again.
                                    if (sharedData.chooseDir == null) {
                                        Toast.makeText(context, R.string.already_showing_all_music, Toast.LENGTH_SHORT).show()
                                    } else {
                                        sharedData.chooseDir = null
                                        reloadFolder(playerViewModel, sharedData)
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.sort_order)) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    showSortDialog = true
                                }
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            }
        },
        bottomBar = {
            if (songs?.isNotEmpty() == true) {
                val displayName = currentSongName
                    ?: player?.currentMediaItem?.mediaMetadata?.title?.toString()
                    ?: songs?.firstOrNull()?.title
                    ?: ""
                MiniPlayer(
                    songName = displayName,
                    isPlaying = isPlaying,
                    onPlayPause = { playerViewModel.clickPlayPauseBtn() },
                    onSkipPrev = { playerViewModel.skipToPreviousSong() },
                    onSkipNext = { playerViewModel.skipToNextSong() },
                    onOpenPlayer = onNavigateToPlayer
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (songs == null) {
                // Nothing to show yet; the loading overlay below covers this.
            } else if (displayedSongs.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    val emptyMessage = if (searchQuery.isNotBlank() && songs?.isNotEmpty() == true) {
                        R.string.no_search_results
                    } else {
                        R.string.no_songs
                    }
                    Text(context.getString(emptyMessage))
                }
            } else {
                LazyColumnWithFastScroll(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    popupTextProvider = { index ->
                        // Same as the old Java fast scroller: "position / total", showing total once the last song is visible.
                        val total = displayedSongs.size
                        val atBottom = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index == total - 1
                        "${if (atBottom) total else index + 1} / $total"
                    }
                ) {
                    itemsIndexed(displayedSongs, key = { _, song -> song.id }) { _, song ->
                        val isCurrent = currentMediaId == song.uri?.toString()
                        SongListItem(
                            song = song,
                            isCurrent = isCurrent,
                            onClick = {
                                if (isCurrent) {
                                    if (!playerViewModel.getIsPlaying()) playerViewModel.clickPlayPauseBtn()
                                    if (isSearchActive) closeSearchAndScrollTo(song.playlistPosition)
                                    onNavigateToPlayer()
                                } else {
                                    player?.seekTo(song.playlistPosition, 0)
                                    player?.prepare()
                                    player?.play()
                                    // Update name and media ID immediately — onMediaItemTransition
                                    // is async (IPC) and may lag after setMediaItems+stop.
                                    playerViewModel.setCurrentSongNameFromTitle(song.title)
                                    playerViewModel.setCurrentMediaId(song.uri?.toString())
                                    if (isSearchActive) closeSearchAndScrollTo(song.playlistPosition)
                                }
                            }
                        )
                    }
                }
            }

            // songs stays null until the controller connects and the scan finishes (also during
            // a folder reload). On first load the list stays composed underneath so it can be
            // scrolled to the saved song before it is revealed.
            if (songs == null || !initialScrollDone.value) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

/**
 * Four fixed orders with the direction written out, so nothing has to be inferred from an arrow.
 * Each maps to the two saved flags: (byName, reversed). Tapping one applies it right away;
 * the selected one is filled with the dark primary color, the rest stay light.
 */
@Composable
private fun SortOrderDialog(
    initialByName: Boolean,
    initialReversed: Boolean,
    onChange: (byName: Boolean, reversed: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var selected by remember { mutableStateOf(initialByName to initialReversed) }
    val options = listOf(
        (false to false) to R.string.sort_date_newest_first,
        (false to true) to R.string.sort_date_oldest_first,
        (true to false) to R.string.sort_name_a_to_z,
        (true to true) to R.string.sort_name_z_to_a,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(stringResource(R.string.sort_order)) },
        text = {
            // ponytail: one grouped block, no dividers; selected row uses the inverted neutral (onSurface) instead of the red primary
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp))
                    .padding(4.dp)
            ) {
                options.forEach { (order, label) ->
                    val isSelected = selected == order
                    val bg by animateColorAsState(
                        if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                        label = "sortBg"
                    )
                    val fg by animateColorAsState(
                        if (isSelected) MaterialTheme.colorScheme.surface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        label = "sortFg"
                    )
                    Surface(
                        selected = isSelected,
                        onClick = {
                            if (!isSelected) {
                                selected = order
                                onChange(order.first, order.second)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = bg,
                        contentColor = fg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                stringResource(label),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.weight(1f)
                            )
                            if (isSelected) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {}
    )
}

@Composable
private fun SongListItem(
    song: Song,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clickable(onClick = onClick),
        border = if (isCurrent) androidx.compose.foundation.BorderStroke(2.dp, Color(0xFF5AB35C)) else null,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = song.artworkUrl,
                contentDescription = null,
                // Same icon while loading as on failure, so fast scrolling never shows a blank slot.
                placeholder = painterResource(R.drawable.ic_music_artwork),
                error = painterResource(R.drawable.ic_music_artwork),
                modifier = Modifier
                    .size(48.dp)
                    .clip(MaterialTheme.shapes.small)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title ?: "",
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = getReadableDuration(song.duration),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    Text(
                        text = getSize(song.size.toLong()),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniPlayer(
    songName: String,
    isPlaying: Boolean,
    onPlayPause: () -> Unit,
    onSkipPrev: () -> Unit,
    onSkipNext: () -> Unit,
    onOpenPlayer: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .height(56.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .drawBehind {
                drawLine(
                    color = Color(0xFFAAAAAA),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .clickable(onClick = onOpenPlayer)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Audiotrack,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = songName,
            modifier = Modifier.weight(1f).basicMarquee(),
            maxLines = 1,
            style = MaterialTheme.typography.bodyMedium
        )
        IconButton(onClick = onSkipPrev) {
            Icon(Icons.Default.SkipPrevious, contentDescription = stringResource(R.string.skip_previous))
        }
        IconButton(onClick = onPlayPause) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = stringResource(if (isPlaying) R.string.pause else R.string.play)
            )
        }
        IconButton(onClick = onSkipNext) {
            Icon(Icons.Default.SkipNext, contentDescription = stringResource(R.string.skip_next))
        }
    }
}

@UnstableApi
private fun fetchAndSetupSongs(
    playerViewModel: PlayerViewModel,
    sharedData: SharedData,
    forceSetMediaItems: Boolean = false
) = playerViewModel.viewModelScope.launch {
    // viewModelScope, not the composable's scope: on cold start the first SongListScreen is
    // disposed within ~100 ms and its scope would cancel the scan halfway.
    // forceSetMediaItems is only true on folder changes, which also need a real rescan.
    playerViewModel.loadSongs(force = forceSetMediaItems)
    val songs = playerViewModel.songsFlow.value ?: return@launch
    val savedIndex = playerViewModel.getSavedMediaItemIndex()

    val mediaItems = songs.map { it.toMediaItem() }

    // forceSetMediaItems is true on folder changes: clearMediaItems() is async (IPC) so
    // isPlayerExistMediaItem() may still return true even after clearPlayer() was called.
    // Without the force flag the new folder's media items would never be loaded.
    if (forceSetMediaItems || !playerViewModel.isPlayerExistMediaItem()) {
        playerViewModel.setPlayerMediaItems(mediaItems)
        val savedPosition = if (playerViewModel.getSavedSongNotFound().value == false) {
            sharedData.songPosition
        } else 0
        playerViewModel.seekToSongIndexAndPosition(savedIndex, savedPosition * 1000L)
        // Set the song name only on first load / folder change. On navigation back the
        // ViewModel's _currentSongName already holds the correct value — overwriting it
        // here with savedIndex would revert to the old song.
        playerViewModel.setCurrentSongNameFromItem(mediaItems.getOrNull(savedIndex))
    } else {
        // Player already has media items (e.g., process restarted but service survived).
        // ViewModel StateFlows are fresh — sync them from the live player state so that
        // currentMediaId becomes non-null and the initial scroll can fire.
        playerViewModel.syncCurrentSongFromPlayer()
    }
    playerViewModel.preparePlayer()

    val mode = playerViewModel.getPlayerMode().value ?: 1
    playerViewModel.setPlayerMode(mode)
}

/** "content://…/tree/9C33-6BBD%3AMusic%2Fpop" → "pop"; the volume root falls back to the volume id. */
private fun folderDisplayName(treeUri: String): String {
    val docId = Uri.decode(treeUri.toUri().lastPathSegment ?: return treeUri)
    val path = docId.substringAfter(':', docId)
    return path.substringAfterLast('/').ifBlank { docId.substringBefore(':') }
}

@UnstableApi
private fun reloadFolder(
    playerViewModel: PlayerViewModel,
    sharedData: SharedData
) {
    playerViewModel.saveCurrentSongStatus()
    playerViewModel.clearPlayer()
    playerViewModel.setSongs(null)
    val player = playerViewModel.playerFlow.value
    if (player != null) {
        // Force-reset media items because clearMediaItems() is async – the IPC may not have
        // completed by the time fetchAndSetupSongs runs, leaving the old playlist in place.
        fetchAndSetupSongs(playerViewModel, sharedData, forceSetMediaItems = true)
    }
    // Scroll to the current song after folder reload. triggerScrollToCurrentSong() is
    // collected in LaunchedEffect which waits for songs to be non-null before scrolling,
    // ensuring the LazyList has items at scroll time.
    playerViewModel.triggerScrollToCurrentSong()
}

private fun getReadableDuration(durationMs: Long): String {
    val totalSec = (durationMs / 1000).toInt()
    val oneHr = 60 * 60
    val oneMin = 60
    val hrs = totalSec / oneHr
    val mins = (totalSec % oneHr) / oneMin
    val secs = maxOf(totalSec % oneMin, 1)
    return buildString {
        if (hrs >= 1) append(String.format(Locale.getDefault(), "%02d:", hrs))
        append(String.format(Locale.getDefault(), "%02d:%02d", mins, secs))
    }
}

private fun getSize(bytes: Long): String {
    val dec = DecimalFormat("0.00")
    val kb = bytes / 1024.0
    val mb = bytes / 1024.0.pow(2)
    val gb = bytes / 1024.0.pow(3)
    return when {
        gb > 0.8 -> "${dec.format(gb)} GB"
        mb > 0.8 -> "${dec.format(mb)} MB"
        kb > 0.8 -> "${dec.format(kb)} KB"
        else -> "${dec.format(bytes)} Bytes"
    }
}

@Composable
private fun LazyColumnWithFastScroll(
    state: LazyListState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    popupTextProvider: ((Int) -> String)? = null,
    content: LazyListScope.() -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var isDragging by remember { mutableStateOf(false) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var containerHeightPx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current

    Box(modifier = modifier.onSizeChanged { containerHeightPx = it.height.toFloat() }) {
        LazyColumn(state = state, modifier = Modifier.fillMaxSize(), contentPadding = contentPadding) {
            content()
        }

        // Derive scroll metrics inside derivedStateOf so reads of layoutInfo don't cause
        // the whole composable to recompose on every scroll frame.
        val totalItems by remember { derivedStateOf { state.layoutInfo.totalItemsCount } }
        val visibleItems by remember { derivedStateOf { state.layoutInfo.visibleItemsInfo.size } }
        val scrollFraction by remember {
            derivedStateOf {
                val firstItemFraction = state.layoutInfo.visibleItemsInfo.firstOrNull()?.let { item ->
                    if (item.size > 0) state.firstVisibleItemScrollOffset.toFloat() / item.size else 0f
                } ?: 0f
                ((state.firstVisibleItemIndex + firstItemFraction) / (totalItems - visibleItems).coerceAtLeast(1))
                    .coerceIn(0f, 1f)
            }
        }

        if (totalItems > visibleItems && containerHeightPx > 0f) {
            val thumbHeightDp = if (isDragging) 52.dp else 60.dp
            val thumbWidthDp = if (isDragging) 8.dp else 12.dp
            val thumbColor = if (isDragging) LightGreen else Gray

            val thumbHeightPx = with(density) { thumbHeightDp.toPx() }
            val availableHeightPx = (containerHeightPx - thumbHeightPx).coerceAtLeast(1f)
            val thumbOffsetPx by remember(isDragging) {
                derivedStateOf { if (isDragging) dragOffsetY else scrollFraction * availableHeightPx }
            }

            // Capture latest values to avoid stale closures inside pointerInput
            val latestAvailableHeightPx by rememberUpdatedState(availableHeightPx)
            val latestTotalItems by rememberUpdatedState(totalItems)
            val latestVisibleItems by rememberUpdatedState(visibleItems)
            val latestScrollFraction by rememberUpdatedState(scrollFraction)

            // Track (visual only, no touch handling – touches fall through to LazyColumn)
            Box(
                modifier = Modifier
                    .width(12.dp)
                    .fillMaxHeight()
                    .align(Alignment.CenterEnd)
                    .background(Color(0x266C6363), RoundedCornerShape(8.dp))
            )

            // Thumb (interactive)
            Box(
                modifier = Modifier
                    .width(thumbWidthDp)
                    .height(thumbHeightDp)
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(0, thumbOffsetPx.toInt()) }
                    .background(thumbColor, RoundedCornerShape(8.dp))
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = {
                                isDragging = true
                                dragOffsetY = latestScrollFraction * latestAvailableHeightPx
                            },
                            onDragEnd = { isDragging = false },
                            onDragCancel = { isDragging = false },
                            onVerticalDrag = { _, delta ->
                                if (latestAvailableHeightPx > 0f) {
                                    dragOffsetY =
                                        (dragOffsetY + delta).coerceIn(0f, latestAvailableHeightPx)
                                    val fraction = dragOffsetY / latestAvailableHeightPx
                                    val targetIndex =
                                        (fraction * (latestTotalItems - latestVisibleItems))
                                            .toInt().coerceIn(0, latestTotalItems - 1)
                                    coroutineScope.launch { state.scrollToItem(targetIndex) }
                                }
                            }
                        )
                    }
            )

            // Popup text shown while dragging
            if (isDragging && popupTextProvider != null) {
                val fraction =
                    if (availableHeightPx > 0f) dragOffsetY / availableHeightPx else 0f
                val popupIndex = (fraction * (totalItems - visibleItems))
                    .toInt().coerceIn(0, totalItems - 1)
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset {
                            IntOffset(
                                x = -with(density) { 72.dp.roundToPx() },
                                y = (thumbOffsetPx - with(density) { 8.dp.toPx() }).toInt()
                            )
                        }
                        .widthIn(max = 200.dp)
                        .wrapContentSize(),
                    // Same green as the dragging thumb so the label stands apart from list titles.
                    color = LightGreen,
                    contentColor = Color.Black,
                    shape = RoundedCornerShape(4.dp),
                    shadowElevation = 4.dp
                ) {
                    Text(
                        text = popupTextProvider(popupIndex),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

// ─── Preview ──────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@androidx.compose.ui.tooling.preview.Preview(showBackground = true, showSystemUi = true)
@Composable
private fun SongListPreview() {
    com.example.cometmusic.ui.theme.CometMusicTheme {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                TopAppBar(title = { Text("CometMusic - 5") })
            },
            bottomBar = {
                MiniPlayer(
                    songName = "preview song name",
                    isPlaying = false,
                    onPlayPause = {},
                    onSkipPrev = {},
                    onSkipNext = {},
                    onOpenPlayer = {}
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                repeat(8) { i ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Song $i",
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
        }
    }
}
