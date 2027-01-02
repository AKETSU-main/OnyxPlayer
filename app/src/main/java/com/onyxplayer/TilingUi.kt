package com.onyxplayer

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import coil.compose.AsyncImage
import com.onyxplayer.data.AudioTrack
import com.onyxplayer.data.ProfileAudioLoadResult
import com.onyxplayer.data.ProfileBanner
import com.onyxplayer.data.ProfileInfo
import com.onyxplayer.data.UiStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin

internal val TilingBgTop = Color(0xFF090C10)
internal val TilingBgBottom = Color(0xFF0E151B)
internal val TilingTile = Color(0xB8151A21)
internal val TilingTileSolid = Color(0xFF12171E)
internal val TilingBorder = Color(0x24FFFFFF)
internal val TilingMint = OnyxAccent
internal val TilingIce = Color(0xFF8FD0F5)
internal val TilingPink = Color(0xFFE6A3B5)
internal val TilingAmber = Color(0xFFF2D28B)
internal val TilingText = Color(0xFFE9EEF2)
internal val TilingMuted = Color(0xFF8A96A3)

internal val BannerColors = listOf(
    0xFF2A3245, 0xFF3A4A7A, 0xFF4A3A6A, 0xFF2E5A5A, 0xFF6A3E4E, 0xFF805A2E
).map { it.toInt() }

internal data class PlaybackUiState(
    val currentFileId: Int = -1,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isPlaying: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val shuffleEnabled: Boolean = false
)

internal fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

internal fun libraryCacheBytes(tracks: List<AudioTrack>): Long = tracks.sumOf { track ->
    listOfNotNull(track.localPath, track.coverPath).sumOf { path ->
        File(path).takeIf { it.isFile }?.length() ?: 0L
    }
}

private val TilingTabOrder = listOf(
    LibraryTab.Music, LibraryTab.Favorites, LibraryTab.Profile, LibraryTab.Settings
)

@Composable
internal fun TilingApp(
    app: OnyxPlayerApplication,
    tab: LibraryTab,
    onTabChange: (LibraryTab) -> Unit,
    tracks: List<AudioTrack>,
    visibleTracks: List<AudioTrack>,
    profileAudioLoadResult: ProfileAudioLoadResult?,
    favorites: Set<Int>,
    onToggleFavorite: (Int) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    sort: TrackSort,
    onSortChange: (TrackSort) -> Unit,
    onRefresh: () -> Unit,
    onDownloadAll: () -> Unit,
    downloadAllProgress: Pair<Int, Int>?,
    shuffle: Boolean,
    onShuffle: () -> Unit,
    onPlayTrack: (AudioTrack) -> Unit,
    playback: PlaybackUiState,
    controller: MediaController?,
    profile: ProfileInfo,
    apiOnline: Boolean,
    actionError: String?,
    backgroundError: String?,
    dismissBackgroundError: () -> Unit,
    uiStyle: UiStyle,
    onSelectStyle: (UiStyle) -> Unit,
    setActionError: (String?) -> Unit,
    onOpenNowPlaying: () -> Unit
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(TilingBgTop, TilingBgBottom)))
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(320.dp)
                .align(Alignment.TopEnd)
                .background(
                    Brush.radialGradient(
                        listOf(TilingMint.copy(alpha = 0.10f), Color.Transparent),
                        radius = 620f
                    )
                )
        )
        Box(
            Modifier
                .size(280.dp)
                .align(Alignment.BottomStart)
                .background(
                    Brush.radialGradient(
                        listOf(TilingIce.copy(alpha = 0.08f), Color.Transparent),
                        radius = 520f
                    )
                )
        )
        Column(
            Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TilingWaybar(
                tab = tab,
                onTabChange = onTabChange,
                tracks = tracks,
                playback = playback,
                apiOnline = apiOnline
            )
            Box(Modifier.fillMaxWidth().weight(1f)) {
                Crossfade(
                    targetState = tab,
                    animationSpec = tween(200),
                    label = "tilingTab"
                ) { currentTab ->
                    when (currentTab) {
                        LibraryTab.Music, LibraryTab.Favorites -> TilingMusicScreen(
                            tab = currentTab,
                        tracks = tracks,
                        visibleTracks = visibleTracks,
                        profileAudioLoadResult = profileAudioLoadResult,
                        favorites = favorites,
                        onToggleFavorite = onToggleFavorite,
                        query = query,
                        onQueryChange = onQueryChange,
                        sort = sort,
                        onSortChange = onSortChange,
                        onRefresh = onRefresh,
                        onDownloadAll = onDownloadAll,
                        downloadAllProgress = downloadAllProgress,
                        shuffle = shuffle,
                        onShuffle = onShuffle,
                        onPlayTrack = onPlayTrack,
                        playback = playback,
                        controller = controller,
                        onOpenNowPlaying = onOpenNowPlaying
                    )
                        LibraryTab.Profile -> TilingProfileScreen(
                            app = app,
                            profile = profile,
                            tracks = tracks,
                            apiOnline = apiOnline,
                            setActionError = setActionError
                        )
                        LibraryTab.Settings -> TilingSettingsScreen(
                            uiStyle = uiStyle,
                            onSelectStyle = onSelectStyle
                        )
                    }
                }
            }
            AnimatedVisibility(
                visible = actionError != null,
                enter = fadeIn(tween(180)) + expandVertically(tween(200)),
                exit = fadeOut(tween(140)) + shrinkVertically(tween(160))
            ) {
                TilingMessageLine(actionError.orEmpty(), TilingPink, Modifier.fillMaxWidth())
            }
            AnimatedVisibility(
                visible = backgroundError != null,
                enter = fadeIn(tween(180)) + expandVertically(tween(200)),
                exit = fadeOut(tween(140)) + shrinkVertically(tween(160))
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TilingMessageLine(backgroundError.orEmpty(), TilingPink, Modifier.weight(1f))
                    TextButton(onClick = dismissBackgroundError) {
                        Text("Закрыть", color = TilingMint, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun TilingMessageLine(message: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text = "! $message",
        color = color,
        fontFamily = FontFamily.Monospace,
        fontSize = 10.sp,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0x99151A21))
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    )
}

@Composable
private fun TilingWaybar(
    tab: LibraryTab,
    onTabChange: (LibraryTab) -> Unit,
    tracks: List<AudioTrack>,
    playback: PlaybackUiState,
    apiOnline: Boolean
) {
    val cacheBytes = remember(tracks) { libraryCacheBytes(tracks) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(TilingTile)
            .border(1.dp, TilingBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TilingTabOrder.forEach { item ->
                val selected = item == tab
                val tabBg by animateColorAsState(
                    if (selected) TilingMint else Color(0x14FFFFFF),
                    tween(180),
                    label = "waybarTabBg"
                )
                val tabBorder by animateColorAsState(
                    if (selected) TilingMint else Color(0x1FFFFFFF),
                    tween(180),
                    label = "waybarTabBorder"
                )
                val tabText by animateColorAsState(
                    if (selected) TilingBgTop else TilingMuted,
                    tween(180),
                    label = "waybarTabText"
                )
                Text(
                    text = item.label,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    color = tabText,
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(tabBg)
                        .border(1.dp, tabBorder, RoundedCornerShape(7.dp))
                        .clickable { onTabChange(item) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val apiColor by animateColorAsState(
                if (apiOnline) TilingMint else TilingPink,
                tween(250),
                label = "waybarApiColor"
            )
            TilingStatusPill(if (apiOnline) "● api" else "○ api", apiColor)
            TilingStatusPill("▤ ${formatBytes(cacheBytes)}", TilingIce)
            val nowText = when {
                playback.title.isBlank() -> "⏹ idle"
                playback.isPlaying -> "▶ ${playback.title}"
                else -> "⏸ ${playback.title}"
            }
            val nowColor by animateColorAsState(
                if (playback.isPlaying) TilingMint else TilingMuted,
                tween(250),
                label = "waybarNowColor"
            )
            Text(
                text = nowText,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = nowColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun TilingStatusPill(text: String, color: Color) {
    Text(
        text = text,
        fontFamily = FontFamily.Monospace,
        fontSize = 9.sp,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0x660A0D11))
            .border(1.dp, color.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp)
    )
}

@Composable
private fun TilingMusicScreen(
    tab: LibraryTab,
    tracks: List<AudioTrack>,
    visibleTracks: List<AudioTrack>,
    profileAudioLoadResult: ProfileAudioLoadResult?,
    favorites: Set<Int>,
    onToggleFavorite: (Int) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    sort: TrackSort,
    onSortChange: (TrackSort) -> Unit,
    onRefresh: () -> Unit,
    onDownloadAll: () -> Unit,
    downloadAllProgress: Pair<Int, Int>?,
    shuffle: Boolean,
    onShuffle: () -> Unit,
    onPlayTrack: (AudioTrack) -> Unit,
    playback: PlaybackUiState,
    controller: MediaController?,
    onOpenNowPlaying: () -> Unit
) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TilingPlayerTile(
            tracks = tracks,
            playback = playback,
            controller = controller,
            onOpenNowPlaying = onOpenNowPlaying
        )
        TilingTrackListTile(
            modifier = Modifier.fillMaxWidth().weight(1f),
            tab = tab,
            tracks = tracks,
            visibleTracks = visibleTracks,
            profileAudioLoadResult = profileAudioLoadResult,
            favorites = favorites,
            onToggleFavorite = onToggleFavorite,
            query = query,
            onQueryChange = onQueryChange,
            sort = sort,
            onSortChange = onSortChange,
            onRefresh = onRefresh,
            onDownloadAll = onDownloadAll,
            downloadAllProgress = downloadAllProgress,
            shuffle = shuffle,
            onShuffle = onShuffle,
            onPlayTrack = onPlayTrack,
            playback = playback
        )
    }
}

@Composable
private fun TilingPlayerTile(
    tracks: List<AudioTrack>,
    playback: PlaybackUiState,
    controller: MediaController?,
    onOpenNowPlaying: () -> Unit
) {
    val currentTrack = tracks.firstOrNull { it.fileId == playback.currentFileId }
    val title = currentTrack?.displayTitle ?: playback.title.ifBlank { "Нет активного трека" }
    val artist = currentTrack?.displayArtist ?: playback.artist.ifBlank { "выбери трек из списка" }
    val cover = currentTrack?.coverPath?.let { File(it).takeIf(File::isFile) }
    val progress = if (playback.durationMs > 0L) {
        (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(400, easing = LinearEasing),
        label = "playerProgress"
    )
    val playerBorder by animateColorAsState(
        if (playback.isPlaying) TilingMint.copy(alpha = 0.65f) else TilingBorder,
        tween(300),
        label = "playerBorder"
    )
    val shape = RoundedCornerShape(12.dp)

    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(TilingTile)
            .border(
                1.dp,
                playerBorder,
                shape
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onOpenNowPlaying),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(TilingTileSolid)
                    .border(1.dp, TilingBorder, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (cover != null) {
                    AsyncImage(
                        model = Uri.fromFile(cover),
                        contentDescription = "Обложка $title",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Filled.Album, null, tint = TilingMint, modifier = Modifier.size(30.dp))
                }
            }
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(
                    text = title,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TilingText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = artist,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = TilingMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0x22FFFFFF))
                ) {
                    if (animatedProgress > 0f) {
                        Box(
                            Modifier
                                .fillMaxWidth(animatedProgress)
                                .height(4.dp)
                                .background(OnyxAccent)
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        formatDuration((playback.positionMs / 1000L).toInt()),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        color = TilingMuted
                    )
                    Text(
                        formatDuration((playback.durationMs / 1000L).toInt()),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        color = TilingMuted
                    )
                }
            }
        }

        CavaVisualizer(
            isPlaying = playback.isPlaying,
            modifier = Modifier.fillMaxWidth().height(24.dp)
        )

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { controller?.shuffleModeEnabled = !playback.shuffleEnabled },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    Icons.Filled.Shuffle,
                    "Перемешать",
                    tint = if (playback.shuffleEnabled) TilingMint else TilingMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = { controller?.seekToPreviousMediaItem() },
                enabled = controller?.hasPreviousMediaItem() == true,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    Icons.Filled.SkipPrevious,
                    "Предыдущий трек",
                    tint = if (controller?.hasPreviousMediaItem() == true) TilingIce else TilingMuted.copy(alpha = 0.4f),
                    modifier = Modifier.size(24.dp)
                )
            }
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(TilingMint)
                    .clickable {
                        controller?.let { if (playback.isPlaying) it.pause() else it.play() }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    if (playback.isPlaying) "Пауза" else "Воспроизвести",
                    tint = TilingBgTop,
                    modifier = Modifier.size(28.dp)
                )
            }
            IconButton(
                onClick = { controller?.seekToNextMediaItem() },
                enabled = controller?.hasNextMediaItem() == true,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    Icons.Filled.SkipNext,
                    "Следующий трек",
                    tint = if (controller?.hasNextMediaItem() == true) TilingIce else TilingMuted.copy(alpha = 0.4f),
                    modifier = Modifier.size(24.dp)
                )
            }
            IconButton(
                onClick = {
                    val next = when (playback.repeatMode) {
                        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                        else -> Player.REPEAT_MODE_OFF
                    }
                    controller?.repeatMode = next
                },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    if (playback.repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                    "Режим повтора",
                    tint = if (playback.repeatMode == Player.REPEAT_MODE_OFF) TilingMuted else TilingMint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun CavaVisualizer(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    bars: Int = 24
) {
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            tick += 1
            delay(90)
        }
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        repeat(bars) { index ->
            val level = if (!isPlaying) {
                0.12f
            } else {
                val wave = abs(sin((tick * 0.45 + index * 0.7).toDouble())).toFloat()
                val wave2 = abs(sin((tick * 0.27 + index * 1.3).toDouble())).toFloat()
                (0.25f + 0.55f * wave + 0.2f * wave2).coerceIn(0.1f, 1f)
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight(level)
                    .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                    .background(if (level > 0.6f) TilingMint else TilingIce.copy(alpha = 0.75f))
            )
        }
    }
}

@Composable
private fun TilingTrackListTile(
    modifier: Modifier = Modifier,
    tab: LibraryTab,
    tracks: List<AudioTrack>,
    visibleTracks: List<AudioTrack>,
    profileAudioLoadResult: ProfileAudioLoadResult?,
    favorites: Set<Int>,
    onToggleFavorite: (Int) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    sort: TrackSort,
    onSortChange: (TrackSort) -> Unit,
    onRefresh: () -> Unit,
    onDownloadAll: () -> Unit,
    downloadAllProgress: Pair<Int, Int>?,
    shuffle: Boolean,
    onShuffle: () -> Unit,
    onPlayTrack: (AudioTrack) -> Unit,
    playback: PlaybackUiState
) {
    var sortMenu by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier
            .clip(shape)
            .background(TilingTile)
            .border(1.dp, TilingBorder, shape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TilingSearchField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f)
            )
            if (tab == LibraryTab.Music) {
                IconButton(onClick = onRefresh, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.Refresh, "Обновить", tint = TilingIce, modifier = Modifier.size(18.dp))
                }
            }
            Box {
                IconButton(onClick = { sortMenu = true }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.Sort, "Сортировка", tint = TilingMint, modifier = Modifier.size(18.dp))
                }
                DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                    TrackSort.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = { onSortChange(option); sortMenu = false }
                        )
                    }
                }
            }
            IconButton(
                onClick = onDownloadAll,
                enabled = visibleTracks.isNotEmpty() && downloadAllProgress == null,
                modifier = Modifier.size(32.dp)
            ) {
                if (downloadAllProgress != null) {
                    Text("…", fontFamily = FontFamily.Monospace, color = TilingMint, fontSize = 14.sp)
                } else {
                    Icon(
                        Icons.Filled.Download,
                        "Скачать все",
                        tint = if (visibleTracks.isNotEmpty()) TilingIce else TilingMuted.copy(alpha = 0.4f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            IconButton(onClick = onShuffle, modifier = Modifier.size(32.dp)) {
                Icon(
                    Icons.Filled.Shuffle,
                    "Перемешать",
                    tint = if (shuffle) TilingMint else TilingMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        val progress = downloadAllProgress
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "// ${if (tab == LibraryTab.Favorites) "favorites" else "music"} · ${visibleTracks.size} tracks",
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                color = TilingMuted
            )
            if (progress != null) {
                Text(
                    text = "dl ${progress.first}/${progress.second}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    color = TilingMint
                )
            }
        }

        if (tab == LibraryTab.Music && profileAudioLoadResult != null) {
            val resultText = when {
                profileAudioLoadResult.returnedCount == 0 ->
                    "telegram: в музыке профиля нет аудио"
                profileAudioLoadResult.parsedCount < profileAudioLoadResult.returnedCount ->
                    "telegram: получено ${profileAudioLoadResult.returnedCount}, распознано ${profileAudioLoadResult.parsedCount}"
                else ->
                    "telegram: загружено ${profileAudioLoadResult.parsedCount} треков"
            }
            Text(
                text = "// $resultText",
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                color = if (profileAudioLoadResult.parsedCount < profileAudioLoadResult.returnedCount) TilingAmber else TilingMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (visibleTracks.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (tracks.isEmpty() && tab == LibraryTab.Music) "// нет треков" else "// пусто",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    color = TilingMint
                )
                Text(
                    text = if (tracks.isEmpty() && tab == LibraryTab.Music) {
                        "добавь аудио в музыку профиля Telegram и обнови список"
                    } else {
                        "измени поиск или добавь треки"
                    },
                    fontSize = 11.sp,
                    color = TilingMuted,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                itemsIndexed(visibleTracks, key = { _, track -> track.fileId }) { index, track ->
                    TilingTrackRow(
                        index = index,
                        track = track,
                        favorite = track.fileId in favorites,
                        current = track.fileId == playback.currentFileId,
                        playing = playback.isPlaying,
                        onFavorite = { onToggleFavorite(track.fileId) },
                        onPlay = { onPlayTrack(track) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TilingSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(
            color = TilingText,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace
        ),
        cursorBrush = SolidColor(TilingMint),
        modifier = modifier.height(34.dp),
        decorationBox = { inner ->
            Row(
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x990A0D11))
                    .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Search, null, tint = TilingMint, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            "поиск / фильтр",
                            color = TilingMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        )
                    }
                    inner()
                }
            }
        }
    )
}

@Composable
private fun TilingTrackRow(
    index: Int,
    track: AudioTrack,
    favorite: Boolean,
    current: Boolean,
    playing: Boolean,
    onFavorite: () -> Unit,
    onPlay: () -> Unit
) {
    val downloaded = track.localPath?.let(::File)?.isFile == true
    val shape = RoundedCornerShape(7.dp)
    val rowBg by animateColorAsState(
        if (current) TilingMint.copy(alpha = 0.16f) else Color.Transparent,
        tween(200),
        label = "trackRowBg"
    )
    val rowBorder by animateColorAsState(
        if (current) TilingMint.copy(alpha = 0.5f) else Color.Transparent,
        tween(200),
        label = "trackRowBorder"
    )
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(rowBg)
            .border(
                if (current) 1.dp else 0.dp,
                rowBorder,
                shape
            )
            .clickable(onClick = onPlay)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (current) (if (playing) "▸" else "▮") else " ",
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            color = TilingMint,
            modifier = Modifier.width(14.dp)
        )
        Text(
            text = "%02d".format(index + 1),
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            color = if (current) TilingMint else TilingMuted,
            modifier = Modifier.width(22.dp)
        )
        Box(
            Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(TilingTileSolid)
                .border(1.dp, if (current) TilingMint.copy(alpha = 0.5f) else TilingBorder, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (track.coverPath?.let(::File)?.isFile == true) {
                AsyncImage(
                    model = Uri.fromFile(File(track.coverPath)),
                    contentDescription = "Обложка ${track.displayTitle}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(Icons.Filled.Album, null, tint = TilingMint, modifier = Modifier.size(16.dp))
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Text(
                text = track.displayTitle,
                fontFamily = FontFamily.SansSerif,
                fontSize = 12.5.sp,
                fontWeight = if (current) FontWeight.SemiBold else FontWeight.Medium,
                color = if (current) TilingMint else TilingText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (track.downloadProgress in 1..99) {
                    "dl ${track.downloadProgress}%"
                } else {
                    "${track.displayArtist} · ${formatDuration(track.durationSeconds)}"
                },
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                color = if (current) TilingMint.copy(alpha = 0.8f) else TilingMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (current) {
            Text(
                text = "PLAY",
                fontFamily = FontFamily.Monospace,
                fontSize = 7.5.sp,
                color = TilingBgTop,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(TilingMint)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
        IconButton(onClick = onFavorite, modifier = Modifier.size(30.dp)) {
            Icon(
                if (favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = if (favorite) "Убрать из избранного" else "В избранное",
                tint = if (favorite) TilingPink else TilingMuted,
                modifier = Modifier.size(16.dp)
            )
        }
        IconButton(onClick = onPlay, modifier = Modifier.size(30.dp)) {
            Icon(
                if (downloaded) Icons.Filled.PlayArrow else Icons.Filled.Download,
                contentDescription = if (downloaded) "Воспроизвести" else "Скачать",
                tint = TilingMint,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun TilingProfileScreen(
    app: OnyxPlayerApplication,
    profile: ProfileInfo,
    tracks: List<AudioTrack>,
    apiOnline: Boolean,
    setActionError: (String?) -> Unit
) {
    var banner by remember { mutableStateOf(app.library.profileBanner()) }
    var bannerDialog by remember { mutableStateOf(false) }
    val cacheBytes = remember(tracks) { libraryCacheBytes(tracks) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val shape = RoundedCornerShape(12.dp)
    val pickImage = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                setActionError(null)
                try {
                    banner = withContext(Dispatchers.IO) {
                        val stream = app.contentResolver.openInputStream(uri)
                            ?: error("Не удалось открыть изображение")
                        stream.use { app.library.saveBannerImage(it) }
                    }
                } catch (error: Exception) {
                    setActionError(error.message ?: "Не удалось сохранить баннер")
                }
            }
        }
    }

    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1.15f)
                .clip(shape)
                .background(TilingTile)
                .border(1.dp, TilingBorder, shape)
                .padding(10.dp)
        ) {
            Box(Modifier.fillMaxWidth().weight(1f)) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(9.dp))
                        .border(1.dp, TilingBorder, RoundedCornerShape(9.dp))
                ) {
                    when (val current = banner) {
                        is ProfileBanner.Image -> AsyncImage(
                            model = Uri.fromFile(File(current.path)),
                            contentDescription = "Баннер профиля",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        is ProfileBanner.Color -> Box(
                            Modifier.fillMaxSize().background(Color(current.argb))
                        )
                    }
                }
                Text(
                    text = "▣ БАННЕР",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = TilingMint,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xAA0B0F14))
                        .border(1.dp, TilingMint.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                        .clickable { bannerDialog = true }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 16.dp, bottom = 14.dp)
                        .size(92.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(TilingTileSolid)
                        .border(2.dp, TilingMint, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    val avatarPath = profile.avatarPath
                    if (avatarPath != null && File(avatarPath).isFile) {
                        AsyncImage(
                            model = Uri.fromFile(File(avatarPath)),
                            contentDescription = "Аватар профиля",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(Icons.Filled.Person, null, tint = TilingMint, modifier = Modifier.size(42.dp))
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp, start = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        profile.name,
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = TilingText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (profile.username.isNotBlank()) {
                        Text(
                            "@${profile.username}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            color = TilingMint
                        )
                    }
                }
                Text(
                    "PROFILE // 01",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    color = TilingMuted
                )
            }
        }

        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(shape)
                .background(TilingTile)
                .border(1.dp, TilingBorder, shape)
                .padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${profile.username.ifBlank { "onyx" }}@telegram",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = TilingMint
                )
                Text(
                    "  ──────────",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    color = TilingMuted
                )
            }
            Column(
                Modifier.fillMaxWidth().weight(1f).padding(top = 6.dp),
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                FastfetchRow("НИК", profile.name.ifBlank { "—" })
                if (profile.username.isNotBlank()) FastfetchRow("ЛОГИН", "@${profile.username}")
                FastfetchRow("ТРЕКОВ", "${tracks.size}")
                FastfetchRow("КЭШ", formatBytes(cacheBytes), TilingIce)
                FastfetchRow(
                    "API",
                    if (apiOnline) "ONLINE" else "OFFLINE",
                    if (apiOnline) TilingMint else TilingPink
                )
                FastfetchRow("ТЕМА", "Modern Tiling WM", TilingAmber)
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    0xFF111318, 0xFFB8C7FF, 0xFF8FD0F5, 0xFFE6A3B5,
                    0xFFF2D28B, 0xFFE9EEF2, 0xFF8A96A3
                ).forEach { argb ->
                    Box(
                        Modifier
                            .weight(1f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(argb))
                    )
                }
            }
        }
    }

    if (bannerDialog) {
        ProfileBannerDialog(
            onDismiss = { bannerDialog = false },
            onSelectColor = { argb ->
                banner = app.library.setBannerColor(argb)
                bannerDialog = false
            },
            onPickImage = {
                bannerDialog = false
                pickImage.launch("image/*")
            }
        )
    }
}

@Composable
private fun FastfetchRow(
    key: String,
    value: String,
    valueColor: Color = TilingText
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = key,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = TilingMint,
            modifier = Modifier.width(80.dp)
        )
        Text(
            text = "›",
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            color = TilingMuted,
            modifier = Modifier.width(16.dp)
        )
        Text(
            text = value,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.5.sp,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
internal fun TilingNowPlayingScreen(
    tracks: List<AudioTrack>,
    controller: MediaController?,
    onDismiss: () -> Unit
) {
    var currentFileId by remember { mutableIntStateOf(-1) }
    var position by remember { mutableStateOf(0L) }
    var duration by remember { mutableStateOf(0L) }
    var isPlaying by remember { mutableStateOf(false) }
    var shuffleEnabled by remember { mutableStateOf(false) }
    var repeatMode by remember { mutableIntStateOf(Player.REPEAT_MODE_OFF) }
    var dragging by remember { mutableStateOf(false) }

    LaunchedEffect(controller) {
        while (controller != null) {
            currentFileId = controller.currentMediaItem?.mediaId?.toIntOrNull() ?: -1
            if (!dragging) position = controller.currentPosition.coerceAtLeast(0L)
            duration = controller.duration.coerceAtLeast(0L)
            isPlaying = controller.isPlaying
            shuffleEnabled = controller.shuffleModeEnabled
            repeatMode = controller.repeatMode
            delay(400)
        }
    }

    val currentTrack = tracks.firstOrNull { it.fileId == currentFileId }
    val title = currentTrack?.displayTitle
        ?: controller?.mediaMetadata?.title?.toString().orEmpty().ifBlank { "Ничего не играет" }
    val artist = currentTrack?.displayArtist
        ?: controller?.mediaMetadata?.artist?.toString().orEmpty()
    val artwork = currentTrack?.coverPath?.let { Uri.fromFile(File(it)) }
        ?: controller?.mediaMetadata?.artworkUri
    val shape = RoundedCornerShape(14.dp)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(TilingBgTop, TilingBgBottom)))
                .padding(10.dp)
        ) {
            Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(TilingTile)
                        .border(1.dp, TilingBorder, RoundedCornerShape(12.dp))
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "NOW PLAYING // ONYX",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = TilingMint,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Filled.Close,
                            "Закрыть плеер",
                            tint = TilingMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(shape)
                        .background(TilingTile)
                        .border(1.dp, TilingMint.copy(alpha = 0.6f), shape)
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(TilingTileSolid)
                            .border(1.dp, TilingBorder, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Crossfade(
                            targetState = artwork,
                            animationSpec = tween(260),
                            label = "nowPlayingArtwork"
                        ) { art ->
                            if (art != null) {
                                AsyncImage(
                                    model = art,
                                    contentDescription = "Обложка $title",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    Icons.Filled.Album,
                                    null,
                                    tint = TilingMint,
                                    modifier = Modifier.size(96.dp)
                                )
                            }
                        }
                    }
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(TilingTile)
                        .border(1.dp, TilingBorder, shape)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        title,
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = TilingText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        artist,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = TilingMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Slider(
                        value = if (duration > 0L) position.coerceIn(0L, duration).toFloat() else 0f,
                        onValueChange = {
                            dragging = true
                            position = it.toLong()
                        },
                        onValueChangeFinished = {
                            controller?.seekTo(position)
                            dragging = false
                        },
                        valueRange = 0f..duration.coerceAtLeast(1L).toFloat(),
                        enabled = controller != null && duration > 0L
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            formatDuration((position / 1000).toInt()),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = TilingMint
                        )
                        Text(
                            formatDuration((duration / 1000).toInt()),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = TilingMuted
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                shuffleEnabled = !shuffleEnabled
                                controller?.shuffleModeEnabled = shuffleEnabled
                            },
                            modifier = Modifier.size(42.dp)
                        ) {
                            Icon(
                                Icons.Filled.Shuffle,
                                "Перемешать",
                                tint = if (shuffleEnabled) OnyxAccent else TilingMuted,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(
                            onClick = { controller?.seekToPreviousMediaItem() },
                            enabled = controller?.hasPreviousMediaItem() == true,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Icon(
                                Icons.Filled.SkipPrevious,
                                "Предыдущий трек",
                                tint = if (controller?.hasPreviousMediaItem() == true) TilingText else TilingMuted.copy(alpha = 0.4f),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Box(
                            Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(OnyxAccent)
                                .clickable {
                                    controller?.let { if (isPlaying) it.pause() else it.play() }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                if (isPlaying) "Пауза" else "Воспроизвести",
                                tint = TilingBgTop,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        IconButton(
                            onClick = { controller?.seekToNextMediaItem() },
                            enabled = controller?.hasNextMediaItem() == true,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Icon(
                                Icons.Filled.SkipNext,
                                "Следующий трек",
                                tint = if (controller?.hasNextMediaItem() == true) TilingText else TilingMuted.copy(alpha = 0.4f),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                repeatMode = when (repeatMode) {
                                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                                    else -> Player.REPEAT_MODE_OFF
                                }
                                controller?.repeatMode = repeatMode
                            },
                            modifier = Modifier.size(42.dp)
                        ) {
                            Icon(
                                if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                                "Режим повтора",
                                tint = if (repeatMode == Player.REPEAT_MODE_OFF) TilingMuted else OnyxAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ProfileBannerDialog(
    onDismiss: () -> Unit,
    onSelectColor: (Int) -> Unit,
    onPickImage: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Баннер профиля") },
        text = {
            Column {
                Text("Цвет баннера", color = TilingMuted, fontSize = 13.sp)
                Row(
                    Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BannerColors.forEach { argb ->
                        Box(
                            Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .clickable { onSelectColor(argb) }
                        )
                    }
                }
                OutlinedButton(
                    onClick = onPickImage,
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
                ) {
                    Icon(Icons.Filled.Image, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Выбрать из галереи")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        }
    )
}

@Composable
private fun TilingSettingsScreen(
    uiStyle: UiStyle,
    onSelectStyle: (UiStyle) -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(shape)
                .background(TilingTile)
                .border(1.dp, TilingBorder, shape)
                .padding(14.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "[ ui.style ]",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = TilingMint
                )
                Text(
                    "config://onyx/ui",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.5.sp,
                    color = TilingMuted
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TilingStyleOption(
                    style = UiStyle.Standard,
                    selected = uiStyle == UiStyle.Standard,
                    onSelect = { onSelectStyle(UiStyle.Standard) },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                TilingStyleOption(
                    style = UiStyle.Tiling,
                    selected = uiStyle == UiStyle.Tiling,
                    onSelect = { onSelectStyle(UiStyle.Tiling) },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }

        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(TilingTile)
                .border(1.dp, TilingBorder, shape)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                "// стиль применяется мгновенно и сохраняется между запусками",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = TilingMuted
            )
            Text(
                "// active: ${uiStyle.storageKey}",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = TilingMint
            )
        }
    }
}

@Composable
private fun TilingStyleOption(
    style: UiStyle,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    val optionBg by animateColorAsState(
        if (selected) TilingMint.copy(alpha = 0.12f) else Color(0x660A0D11),
        tween(200),
        label = "styleOptionBg"
    )
    val optionBorder by animateColorAsState(
        if (selected) TilingMint else TilingBorder,
        tween(200),
        label = "styleOptionBorder"
    )
    Column(
        modifier
            .clip(shape)
            .background(optionBg)
            .border(1.dp, optionBorder, shape)
            .clickable(onClick = onSelect)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StylePreview(style = style, modifier = Modifier.fillMaxWidth().weight(1f))
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = style.title,
                fontFamily = FontFamily.SansSerif,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) TilingMint else TilingText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Text(
                    "ACTIVE",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    color = TilingBgTop,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(TilingMint)
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }
        Text(
            text = style.description,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            color = TilingMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun StylePreview(
    style: UiStyle,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(9.dp)
    Box(
        modifier
            .clip(shape)
            .background(if (style == UiStyle.Tiling) Color(0xFF0B0F14) else Color(0xFF111318))
            .border(1.dp, Color(0x22FFFFFF), shape)
            .padding(7.dp)
    ) {
        if (style == UiStyle.Standard) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF222630))
                    )
                    Box(
                        Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFFB8C7FF))
                    )
                }
                Box(
                    Modifier.fillMaxWidth().weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF191C22))
                )
                Box(
                    Modifier.fillMaxWidth().height(9.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFF222630))
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    repeat(4) { index ->
                        Box(
                            Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (index == 0) Color(0xFFB8C7FF)
                                    else Color(0xFFB8C7FF).copy(alpha = 0.3f)
                                )
                        )
                    }
                }
            }
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xCC151A21))
                        .border(0.5.dp, TilingMint.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(3) { index ->
                        Box(
                            Modifier
                                .size(width = 10.dp, height = 4.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(if (index == 0) TilingMint else Color(0x33FFFFFF))
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Column(
                        Modifier.weight(1.4f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xCC151A21))
                                .border(0.5.dp, TilingMint.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                        )
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color(0x33FFFFFF))
                        )
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xCC151A21))
                            .border(0.5.dp, Color(0x33FFFFFF), RoundedCornerShape(4.dp))
                    )
                }
            }
        }
    }
}
