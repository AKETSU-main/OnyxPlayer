package com.onyxplayer

import android.content.ComponentName
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil.compose.AsyncImage
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.onyxplayer.data.AudioTrack
import com.onyxplayer.data.ProfileAudioLoadResult
import com.onyxplayer.data.ProfileBanner
import com.onyxplayer.data.ProfileInfo
import com.onyxplayer.data.TdLibEngine
import com.onyxplayer.data.TelegramState
import com.onyxplayer.data.UiStyle
import com.onyxplayer.playback.PlayerService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val Ink = Color(0xFF111318)
private val SurfaceDark = Color(0xFF191C22)
private val SurfaceRaised = Color(0xFF222630)
internal val OnyxAccent = Color(0xFFB8C7FF)
private val Lavender = OnyxAccent
private val Muted = Color(0xFFABB0BE)

class MainActivity : ComponentActivity() {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val controllerState = mutableStateOf<MediaController?>(null)

    override fun onStart() {
        super.onStart()
        val token = SessionToken(this, ComponentName(this, PlayerService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener(
            { controllerState.value = future.get() },
            MoreExecutors.directExecutor()
        )
    }

    override fun onStop() {
        controllerFuture?.let(MediaController::releaseFuture)
        controllerFuture = null
        controllerState.value = null
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as OnyxPlayerApplication
        setContent {
            val uiStyle by app.uiStyle.collectAsState()
            OnyxTheme {
                OnyxApp(app, controllerState.value, uiStyle)
            }
        }
    }
}

@Composable
private fun OnyxTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Lavender,
            onPrimary = Ink,
            background = Ink,
            surface = SurfaceDark,
            surfaceVariant = SurfaceRaised,
            onSurface = Color(0xFFF2F3F8),
            onSurfaceVariant = Muted,
            secondary = OnyxAccent,
            onSecondary = Ink
        ),
        content = content
    )
}

@Composable
private fun OnyxApp(app: OnyxPlayerApplication, controller: MediaController?, uiStyle: UiStyle) {
    val telegramState by app.telegram.state.collectAsState()
    val backgroundError by app.telegram.backgroundError.collectAsState()
    val tracks by app.telegram.tracks.collectAsState()
    val profileAudioLoadResult by app.telegram.profileAudioLoadResult.collectAsState()
    val scope = rememberCoroutineScope()
    var actionError by remember { mutableStateOf<String?>(null) }

    if (telegramState !is TelegramState.Ready) {
        AuthenticationScreen(
            engine = app.telegram,
            state = telegramState,
            actionError = actionError,
            runAction = { action ->
                scope.launch {
                    actionError = null
                    try {
                        action()
                    } catch (error: Exception) {
                        actionError = error.message ?: "Не удалось выполнить запрос"
                    }
                }
            },
            onRetry = app.telegram::retry
        )
    } else {
        LibraryScreen(
            app = app,
            tracks = tracks,
            profileAudioLoadResult = profileAudioLoadResult,
            name = (telegramState as TelegramState.Ready).name,
            controller = controller,
            actionError = actionError,
            backgroundError = backgroundError,
            dismissBackgroundError = app.telegram::dismissBackgroundError,
            setActionError = { actionError = it },
            uiStyle = uiStyle
        )
    }
}

@Composable
private fun AuthenticationScreen(
    engine: TdLibEngine,
    state: TelegramState,
    actionError: String?,
    runAction: (suspend () -> Unit) -> Unit,
    onRetry: () -> Unit
) {
    var apiId by remember { mutableStateOf("") }
    var apiHash by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Surface(Modifier.fillMaxSize(), color = Ink) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Filled.Album,
                contentDescription = null,
                tint = Lavender,
                modifier = Modifier.size(42.dp)
            )
            Spacer(Modifier.height(18.dp))
            Text("Onyx Player", fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text(
                "Твоя музыка из профиля Telegram",
                color = Muted,
                modifier = Modifier.padding(top = 6.dp, bottom = 24.dp)
            )

            when (state) {
                TelegramState.NativeLibraryMissing -> {
                    AuthMessage(
                        title = "Нужно собрать TDLib для Android",
                        body = "Сначала соберите официальную native-библиотеку TDLib для ABI вашего устройства. Команды и зависимости описаны в README."
                    )
                }
                TelegramState.Checking, TelegramState.LoadingProfile -> {
                    CircularProgressIndicator(color = Lavender)
                    Text("Подключаемся к Telegram…", color = Muted, modifier = Modifier.padding(top = 16.dp))
                }
                TelegramState.NeedsApiCredentials -> {
                    AuthMessage(
                        title = "Подключение Telegram",
                        body = "Создайте приложение на my.telegram.org и введите его API ID и API hash. Данные будут зашифрованы и останутся на этом устройстве."
                    )
                    OutlinedTextField(
                        value = apiId,
                        onValueChange = { apiId = it.filter { character -> character in '0'..'9' } },
                        label = { Text("API ID") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = apiHash,
                        onValueChange = { apiHash = it },
                        label = { Text("API hash") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                    )
                    PrimaryAction("Сохранить и продолжить") {
                        runAction { engine.saveApiCredentials(apiId.toInt(), apiHash) }
                    }
                }
                TelegramState.NeedsPhone -> {
                    AuthMessage("Вход в Telegram", "Введите номер телефона, привязанный к аккаунту.")
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Телефон с кодом страны") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                    PrimaryAction("Получить код") {
                        runAction { engine.submitPhone(phone) }
                    }
                }
                TelegramState.NeedsCode -> {
                    AuthMessage("Код подтверждения", "Введите код входа, полученный в Telegram.")
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it },
                        label = { Text("Код из Telegram") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    PrimaryAction("Продолжить") {
                        runAction { engine.submitCode(code) }
                    }
                }
                TelegramState.NeedsPassword -> {
                    AuthMessage("Облачный пароль", "Для аккаунта включена двухэтапная проверка.")
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Пароль Telegram") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    PrimaryAction("Войти") {
                        runAction { engine.submitPassword(password) }
                    }
                }
                is TelegramState.Ready -> Unit
                is TelegramState.Failed -> {
                    AuthMessage("Не удалось подключиться", state.message)
                    OutlinedButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
                        Text("Повторить")
                    }
                }
            }

            actionError?.let {
                Text(it, color = Color(0xFFFFB4AB), modifier = Modifier.padding(top = 12.dp))
            }
        }
    }
}

@Composable
private fun AuthMessage(title: String, body: String) {
    Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
    Text(body, color = Muted, modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))
}

@Composable
private fun PrimaryAction(label: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Text(label)
    }
}

internal enum class LibraryTab(val label: String) {
    Music("Музыка"),
    Favorites("Избранное"),
    Settings("Настройки"),
    Profile("Профиль")
}

internal enum class TrackSort(val label: String) { Title("Название"), Artist("Исполнитель"), Duration("Длительность") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibraryScreen(
    app: OnyxPlayerApplication,
    tracks: List<AudioTrack>,
    profileAudioLoadResult: ProfileAudioLoadResult?,
    name: String,
    controller: MediaController?,
    actionError: String?,
    backgroundError: String?,
    dismissBackgroundError: () -> Unit,
    setActionError: (String?) -> Unit,
    uiStyle: UiStyle
) {
    val scope = rememberCoroutineScope()
    val profile by app.telegram.profile.collectAsState()
    val telegramState by app.telegram.state.collectAsState()
    var tab by remember { mutableStateOf(LibraryTab.Music) }
    var query by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf(TrackSort.Title) }
    var sortMenu by remember { mutableStateOf(false) }
    var favorites by remember { mutableStateOf(app.library.favorites()) }
    var shuffle by remember { mutableStateOf(false) }
    var pendingPlayFileId by remember { mutableIntStateOf(-1) }
    var downloadAllProgress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var nowPlayingOpen by remember { mutableStateOf(false) }

    val visibleTracks = remember(tracks, tab, query, sort, favorites) {
        val source = when (tab) {
            LibraryTab.Music -> tracks
            LibraryTab.Favorites -> tracks.filter { it.fileId in favorites }
            else -> emptyList()
        }
        source.filter {
            query.isBlank() || it.title.contains(query, true) || it.artist.contains(query, true)
        }.let { filtered ->
            when (sort) {
                TrackSort.Title -> filtered.sortedBy { it.displayTitle.lowercase() }
                TrackSort.Artist -> filtered.sortedBy { it.displayArtist.lowercase() }
                TrackSort.Duration -> filtered.sortedBy { it.durationSeconds }
            }
        }
    }

    LaunchedEffect(tab) {
        if (tab == LibraryTab.Profile) app.telegram.ensureAvatarDownloaded()
    }

    LaunchedEffect(pendingPlayFileId, visibleTracks, controller, shuffle) {
        if (pendingPlayFileId < 0 || controller == null) return@LaunchedEffect
        val selectedIndex = visibleTracks.indexOfFirst { it.fileId == pendingPlayFileId }
        if (selectedIndex < 0) {
            pendingPlayFileId = -1
            return@LaunchedEffect
        }
        val selected = visibleTracks[selectedIndex]
        if (selected.localPath?.let(::File)?.isFile == true) {
            playQueue(controller, visibleTracks, selectedIndex, shuffle)
            pendingPlayFileId = -1
        }
    }

    var playback by remember { mutableStateOf(PlaybackUiState()) }
    LaunchedEffect(controller) {
        while (controller != null) {
            playback = PlaybackUiState(
                currentFileId = controller.currentMediaItem?.mediaId?.toIntOrNull() ?: -1,
                positionMs = controller.currentPosition.coerceAtLeast(0L),
                durationMs = controller.duration.coerceAtLeast(0L),
                isPlaying = controller.isPlaying,
                title = controller.mediaMetadata.title?.toString().orEmpty(),
                artist = controller.mediaMetadata.artist?.toString().orEmpty(),
                repeatMode = controller.repeatMode,
                shuffleEnabled = controller.shuffleModeEnabled
            )
            delay(400)
        }
    }

    val refreshMusic: () -> Unit = {
        scope.launch {
            setActionError(null)
            try {
                app.telegram.refreshProfileMusic()
            } catch (error: Exception) {
                setActionError(error.message ?: "Не удалось обновить музыку")
            }
        }
    }
    val downloadAll: () -> Unit = {
        if (visibleTracks.isNotEmpty()) {
            downloadAllProgress = 0 to visibleTracks.size
            scope.launch {
                setActionError(null)
                try {
                    app.telegram.downloadAll(visibleTracks) { completed, total ->
                        downloadAllProgress = completed to total
                    }
                } catch (error: Exception) {
                    setActionError(error.message ?: "Не удалось скачать все треки")
                } finally {
                    downloadAllProgress = null
                }
            }
        }
    }
    val shufflePlay: () -> Unit = {
        val cached = visibleTracks.filter { it.localPath?.let(::File)?.isFile == true }
        shuffle = !shuffle
        val selection = cached.randomOrNull() ?: visibleTracks.randomOrNull()
        if (selection == null) {
            setActionError("В этом списке пока нет треков.")
        } else if (selection.localPath?.let(::File)?.isFile == true) {
            playQueue(controller, visibleTracks, visibleTracks.indexOf(selection), shuffle)
        } else {
            pendingPlayFileId = selection.fileId
            scope.launch {
                setActionError(null)
                try {
                    app.telegram.download(selection)
                } catch (error: Exception) {
                    pendingPlayFileId = -1
                    setActionError(error.message ?: "Не удалось скачать трек")
                }
            }
        }
    }
    val playTrack: (AudioTrack) -> Unit = { track ->
        val path = track.localPath?.takeIf { File(it).isFile }
        if (path != null) {
            playQueue(controller, visibleTracks, visibleTracks.indexOf(track), shuffle)
        } else {
            pendingPlayFileId = track.fileId
            scope.launch {
                setActionError(null)
                try {
                    app.telegram.download(track)
                } catch (error: Exception) {
                    pendingPlayFileId = -1
                    setActionError(error.message ?: "Не удалось скачать трек")
                }
            }
        }
    }

    if (uiStyle == UiStyle.Tiling) {
        Box(Modifier.fillMaxSize()) {
            TilingApp(
                app = app,
                tab = tab,
                onTabChange = { tab = it },
                tracks = tracks,
                visibleTracks = visibleTracks,
                profileAudioLoadResult = profileAudioLoadResult,
                favorites = favorites,
                onToggleFavorite = { fileId -> favorites = app.library.toggleFavorite(fileId) },
                query = query,
                onQueryChange = { query = it },
                sort = sort,
                onSortChange = { sort = it },
                onRefresh = refreshMusic,
                onDownloadAll = downloadAll,
                downloadAllProgress = downloadAllProgress,
                shuffle = shuffle,
                onShuffle = shufflePlay,
                onPlayTrack = playTrack,
                playback = playback,
                controller = controller,
                profile = profile,
                apiOnline = telegramState is TelegramState.Ready,
                actionError = actionError,
                backgroundError = backgroundError,
                dismissBackgroundError = dismissBackgroundError,
                uiStyle = uiStyle,
                onSelectStyle = app::setUiStyle,
                setActionError = setActionError,
                onOpenNowPlaying = { nowPlayingOpen = true }
            )
        }
    } else {
        Scaffold(
            containerColor = Ink,
            bottomBar = {
                Column {
                    PlayerBar(controller, onOpenNowPlaying = { nowPlayingOpen = true })
                    NavigationBar(containerColor = SurfaceDark) {
                        NavigationBarItem(
                            selected = tab == LibraryTab.Music,
                            onClick = { tab = LibraryTab.Music },
                            icon = { Icon(Icons.Filled.LibraryMusic, null) },
                            label = { Text("Музыка") }
                        )
                        NavigationBarItem(
                            selected = tab == LibraryTab.Favorites,
                            onClick = { tab = LibraryTab.Favorites },
                            icon = { Icon(Icons.Filled.Favorite, null) },
                            label = { Text("Избранное") }
                        )
                        NavigationBarItem(
                            selected = tab == LibraryTab.Settings,
                            onClick = { tab = LibraryTab.Settings },
                            icon = { Icon(Icons.Filled.Settings, null) },
                            label = { Text("Настройки") }
                        )
                        NavigationBarItem(
                            selected = tab == LibraryTab.Profile,
                            onClick = { tab = LibraryTab.Profile },
                            icon = { Icon(Icons.Filled.Person, null) },
                            label = { Text("Профиль") }
                        )
                    }
                }
            }
        ) { padding ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Привет, $name", color = Muted, fontSize = 14.sp)
                        Text(
                            when (tab) {
                                LibraryTab.Music -> "Музыка профиля"
                                LibraryTab.Favorites -> "Избранное"
                                LibraryTab.Settings -> "Настройки"
                                LibraryTab.Profile -> "Профиль"
                            },
                            fontSize = 27.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (tab == LibraryTab.Music) {
                        IconButton(onClick = refreshMusic) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Обновить")
                        }
                    }
                }

                if (tab == LibraryTab.Profile) {
                    ProfileContent(
                        app = app,
                        profile = profile,
                        tracks = tracks,
                        setActionError = setActionError
                    )
                } else if (tab == LibraryTab.Settings) {
                    StandardSettingsContent(
                        uiStyle = uiStyle,
                        onSelectStyle = app::setUiStyle
                    )
                } else {
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                        cursorBrush = SolidColor(Lavender),
                        modifier = Modifier.fillMaxWidth().height(42.dp),
                        decorationBox = { inner ->
                            Row(
                                Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SurfaceDark)
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.Search,
                                    null,
                                    tint = Muted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                    if (query.isEmpty()) {
                                        Text("Поиск", color = Muted, fontSize = 14.sp)
                                    }
                                    inner()
                                }
                            }
                        }
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val progress = downloadAllProgress
                        Text(
                            if (progress != null) "Скачано ${progress.first} из ${progress.second}"
                            else "${visibleTracks.size} треков",
                            color = Muted,
                            modifier = Modifier.weight(1f)
                        )
                        if (visibleTracks.isNotEmpty()) {
                            IconButton(
                                onClick = downloadAll,
                                enabled = downloadAllProgress == null
                            ) {
                                if (progress != null) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Filled.Download, contentDescription = "Скачать все", tint = Lavender)
                                }
                            }
                        }
                        Box {
                            IconButton(onClick = { sortMenu = true }) {
                                Icon(Icons.Filled.Sort, contentDescription = "Сортировка", tint = Lavender)
                            }
                            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                                TrackSort.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.label) },
                                        onClick = { sort = option; sortMenu = false }
                                    )
                                }
                            }
                        }
                        IconButton(onClick = shufflePlay) {
                            Icon(
                                Icons.Filled.Shuffle,
                                contentDescription = "Перемешать",
                                tint = if (shuffle) OnyxAccent else Lavender
                            )
                        }
                    }

                    if (tab == LibraryTab.Music && profileAudioLoadResult != null) {
                        val loadResult = profileAudioLoadResult
                        val resultText = when {
                            loadResult.returnedCount == 0 ->
                                "Telegram сообщил: в музыке профиля нет аудио. Треки из чатов и «Избранного» здесь не отображаются."
                            loadResult.parsedCount < loadResult.returnedCount ->
                                "В список музыки профиля Telegram получено ${loadResult.returnedCount} аудио, приложение распознало ${loadResult.parsedCount}. Обновите список; если сообщение повторится, это ошибка разбора ответа."
                            else ->
                                "Загружено из музыки профиля Telegram: ${loadResult.parsedCount} треков."
                        }
                        Text(
                            resultText,
                            color = if (loadResult.parsedCount < loadResult.returnedCount) {
                                Color(0xFFFFB4AB)
                            } else {
                                Muted
                            },
                            fontSize = 12.sp,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }

                    if (visibleTracks.isEmpty()) {
                        EmptyMessage(
                            if (tracks.isEmpty() && tab == LibraryTab.Music &&
                                profileAudioLoadResult?.returnedCount == 0
                            ) "В профиле пока нет музыки" else "Здесь пока пусто",
                            if (tracks.isEmpty() && tab == LibraryTab.Music &&
                                profileAudioLoadResult?.returnedCount == 0
                            ) "Добавь аудио в раздел музыки профиля Telegram и обнови список. Музыка из чатов и «Избранного» сюда не входит."
                            else "Попробуй изменить поиск или добавь треки."
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(visibleTracks, key = { it.fileId }) { track ->
                                TrackRow(
                                    track = track,
                                    favorite = track.fileId in favorites,
                                    onFavorite = {
                                        favorites = app.library.toggleFavorite(track.fileId)
                                    },
                                    onPlay = { playTrack(track) }
                                )
                            }
                        }
                    }
                }

                actionError?.let {
                    Text(it, color = Color(0xFFFFB4AB), modifier = Modifier.padding(vertical = 8.dp))
                }
                backgroundError?.let { message ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(message, color = Color(0xFFFFB4AB), modifier = Modifier.weight(1f))
                        TextButton(onClick = dismissBackgroundError) { Text("Закрыть") }
                    }
                }
            }
        }
    }

    if (nowPlayingOpen) {
        NowPlayingScreen(
            tracks = tracks,
            controller = controller,
            uiStyle = uiStyle,
            onDismiss = { nowPlayingOpen = false }
        )
    }
}

@Composable
private fun StandardSettingsContent(uiStyle: UiStyle, onSelectStyle: (UiStyle) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)
    ) {
        Text("Стиль интерфейса", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Text(
            "Применяется мгновенно и сохраняется между запусками.",
            color = Muted,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
        )
        UiStyle.entries.forEach { style ->
            val selected = uiStyle == style
            Card(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).clickable { onSelectStyle(style) },
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = if (selected) SurfaceRaised else SurfaceDark),
                border = BorderStroke(1.dp, if (selected) Lavender else Color.Transparent)
            ) {
                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                    StylePreview(style = style, modifier = Modifier.fillMaxWidth().height(96.dp))
                    Row(
                        Modifier.fillMaxWidth().padding(top = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(style.title, fontWeight = FontWeight.SemiBold)
                            Text(style.description, color = Muted, fontSize = 12.sp)
                        }
                        if (selected) {
                            Text("Выбрано", color = Lavender, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

private fun playQueue(
    controller: MediaController?,
    tracks: List<AudioTrack>,
    selectedIndex: Int,
    shuffle: Boolean
) {
    val playable = tracks.filter { it.localPath?.let(::File)?.isFile == true }
    val selected = tracks.getOrNull(selectedIndex) ?: return
    val index = playable.indexOfFirst { it.fileId == selected.fileId }
    if (index < 0) return
    val mediaItems = playable.map { track ->
        MediaItem.Builder()
            .setMediaId(track.fileId.toString())
            .setUri(Uri.fromFile(File(track.localPath!!)))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(track.displayTitle)
                    .setArtist(track.displayArtist)
                    .setArtworkUri(track.coverPath?.let { Uri.fromFile(File(it)) })
                    .build()
            )
            .build()
    }
    controller?.apply {
        setMediaItems(mediaItems, index, 0L)
        shuffleModeEnabled = shuffle
        prepare()
        play()
    }
}

@Composable
private fun TrackRow(
    track: AudioTrack,
    favorite: Boolean,
    onFavorite: () -> Unit,
    onPlay: () -> Unit
) {
    val downloaded = track.localPath?.let(::File)?.isFile == true
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onPlay)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (track.coverPath?.let(::File)?.isFile == true) {
            AsyncImage(
                model = Uri.fromFile(File(track.coverPath)),
                contentDescription = "Обложка ${track.displayTitle}",
                modifier = Modifier.size(54.dp).clip(RoundedCornerShape(12.dp))
            )
        } else {
            Box(
                Modifier.size(54.dp).clip(RoundedCornerShape(12.dp)).background(SurfaceRaised),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Album, null, tint = Lavender)
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(track.displayTitle, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            Text(
                if (track.downloadProgress in 1..99) {
                    "Скачивание ${track.downloadProgress}%"
                } else {
                    "${track.displayArtist} · ${formatDuration(track.durationSeconds)}"
                },
                color = Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 13.sp
            )
        }
        IconButton(onClick = onFavorite) {
            Icon(
                if (favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = if (favorite) "Убрать из избранного" else "В избранное",
                tint = if (favorite) Color(0xFFFF8A80) else Muted
            )
        }
        IconButton(onClick = onPlay) {
            Icon(
                when {
                    downloaded -> Icons.Filled.PlayArrow
                    else -> Icons.Filled.Download
                },
                contentDescription = if (downloaded) "Воспроизвести" else "Скачать",
                tint = Lavender
            )
        }
    }
}

@Composable
private fun PlayerBar(controller: MediaController?, onOpenNowPlaying: () -> Unit) {
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var isPlaying by remember { mutableStateOf(false) }
    var currentTitle by remember { mutableStateOf("") }
    var repeatMode by remember { mutableIntStateOf(Player.REPEAT_MODE_OFF) }
    var dragging by remember { mutableStateOf(false) }

    LaunchedEffect(controller) {
        while (controller != null) {
            if (!dragging) position = controller.currentPosition.coerceAtLeast(0L)
            duration = controller.duration.coerceAtLeast(0L)
            isPlaying = controller.isPlaying
            currentTitle = controller.mediaMetadata.title?.toString().orEmpty()
            repeatMode = controller.repeatMode
            delay(500)
        }
    }

    if (controller == null || currentTitle.isBlank()) return
    Column(
        Modifier.fillMaxWidth().background(SurfaceDark).padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable(onClick = onOpenNowPlaying)) {
                Text(currentTitle, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                Text(controller.mediaMetadata.artist?.toString().orEmpty(), color = Muted, fontSize = 12.sp)
            }
            IconButton(onClick = controller::seekToPreviousMediaItem) {
                Icon(Icons.Filled.SkipPrevious, "Предыдущий трек", tint = Muted)
            }
            IconButton(onClick = { if (controller.isPlaying) controller.pause() else controller.play() }) {
                Icon(if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Воспроизведение", tint = Lavender)
            }
            IconButton(onClick = controller::seekToNextMediaItem) {
                Icon(Icons.Filled.SkipNext, "Следующий трек", tint = Muted)
            }
            IconButton(onClick = {
                repeatMode = when (repeatMode) {
                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                    else -> Player.REPEAT_MODE_OFF
                }
                controller.repeatMode = repeatMode
            }) {
                Icon(
                    if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                    "Режим повтора",
                    tint = if (repeatMode == Player.REPEAT_MODE_OFF) Muted else Lavender
                )
            }
        }
        if (duration > 0L) {
            Slider(
                value = position.coerceIn(0L, duration).toFloat(),
                onValueChange = { dragging = true; position = it.toLong() },
                onValueChangeFinished = { controller.seekTo(position); dragging = false },
                valueRange = 0f..duration.toFloat()
            )
        }
    }
}

@Composable
private fun ProfileContent(
    app: OnyxPlayerApplication,
    profile: ProfileInfo,
    tracks: List<AudioTrack>,
    setActionError: (String?) -> Unit
) {
    val scope = rememberCoroutineScope()
    var banner by remember { mutableStateOf(app.library.profileBanner()) }
    var bannerDialog by remember { mutableStateOf(false) }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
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
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp)
    ) {
        Box(Modifier.fillMaxWidth().height(170.dp)) {
            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp))) {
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
                TextButton(
                    onClick = { bannerDialog = true },
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                ) {
                    Icon(Icons.Filled.Image, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Баннер")
                }
            }
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 16.dp, bottom = 14.dp)
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(SurfaceRaised)
                    .border(3.dp, Color.White, CircleShape),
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
                    Icon(Icons.Filled.Person, null, tint = Lavender, modifier = Modifier.size(40.dp))
                }
            }
        }

        Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
            Text(
                profile.name,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (profile.username.isNotBlank()) {
                Text("@${profile.username}", color = Muted, fontSize = 14.sp)
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ProfileStat("Треков в профиле", tracks.size.toString(), Modifier.weight(1f))
            ProfileStat(
                "Скачано",
                tracks.count { it.localPath?.let(::File)?.isFile == true }.toString(),
                Modifier.weight(1f)
            )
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
private fun ProfileStat(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = SurfaceDark)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Lavender)
            Text(label, color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun NowPlayingScreen(
    tracks: List<AudioTrack>,
    controller: MediaController?,
    uiStyle: UiStyle,
    onDismiss: () -> Unit
) {
    if (uiStyle == UiStyle.Tiling) {
        TilingNowPlayingScreen(tracks, controller, onDismiss)
        return
    }
    var currentFileId by remember { mutableIntStateOf(-1) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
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
    val currentTitle = currentTrack?.displayTitle
        ?: controller?.mediaMetadata?.title?.toString().orEmpty().ifBlank { "Ничего не играет" }
    val currentArtist = currentTrack?.displayArtist
        ?: controller?.mediaMetadata?.artist?.toString().orEmpty()
    val artwork = currentTrack?.coverPath?.let { Uri.fromFile(File(it)) }
        ?: controller?.mediaMetadata?.artworkUri

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(Modifier.fillMaxSize(), color = Ink) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.KeyboardArrowDown, "Свернуть плеер", tint = Muted)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Сейчас играет", color = Muted, fontSize = 14.sp)
                        Text("Музыка профиля", fontWeight = FontWeight.SemiBold)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, "Закрыть плеер", tint = Muted)
                    }
                }

                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = 20.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(SurfaceRaised),
                    contentAlignment = Alignment.Center
                ) {
                    if (artwork != null) {
                        AsyncImage(
                            model = artwork,
                            contentDescription = "Обложка $currentTitle",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(Icons.Filled.Album, null, tint = Lavender, modifier = Modifier.size(88.dp))
                    }
                }

                Column {
                    Text(
                        currentTitle,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        currentArtist,
                        color = Muted,
                        fontSize = 18.sp,
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                    )
                }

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
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(formatDuration((position / 1000).toInt()), color = Muted, fontSize = 13.sp)
                    Text(formatDuration((duration / 1000).toInt()), color = Muted, fontSize = 13.sp)
                }
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        shuffleEnabled = !shuffleEnabled
                        controller?.shuffleModeEnabled = shuffleEnabled
                    }) {
                        Icon(
                            Icons.Filled.Shuffle,
                            "Перемешать",
                            tint = if (shuffleEnabled) Lavender else Muted
                        )
                    }
                    IconButton(
                        onClick = { controller?.seekToPreviousMediaItem() },
                        enabled = controller?.hasPreviousMediaItem() == true
                    ) {
                        Icon(Icons.Filled.SkipPrevious, "Предыдущий трек", tint = Lavender)
                    }
                    IconButton(
                        onClick = { if (isPlaying) controller?.pause() else controller?.play() },
                        modifier = Modifier.size(76.dp)
                    ) {
                        Icon(
                            if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            if (isPlaying) "Пауза" else "Воспроизвести",
                            tint = Lavender,
                            modifier = Modifier.size(54.dp)
                        )
                    }
                    IconButton(
                        onClick = { controller?.seekToNextMediaItem() },
                        enabled = controller?.hasNextMediaItem() == true
                    ) {
                        Icon(Icons.Filled.SkipNext, "Следующий трек", tint = Lavender)
                    }
                    IconButton(onClick = {
                        repeatMode = when (repeatMode) {
                            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                            else -> Player.REPEAT_MODE_OFF
                        }
                        controller?.repeatMode = repeatMode
                    }) {
                        Icon(
                            if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                            "Режим повтора",
                            tint = if (repeatMode == Player.REPEAT_MODE_OFF) Muted else Lavender
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyMessage(title: String, body: String) {
    Column(
        Modifier.fillMaxWidth().padding(top = 54.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Filled.Tune, null, tint = Lavender, modifier = Modifier.size(34.dp))
        Text(title, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp))
        Text(body, color = Muted, modifier = Modifier.padding(top = 6.dp), maxLines = 3)
    }
}

internal fun formatDuration(seconds: Int): String =
    "%d:%02d".format(seconds / 60, seconds % 60)
