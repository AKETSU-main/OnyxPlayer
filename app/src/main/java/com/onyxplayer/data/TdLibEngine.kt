package com.onyxplayer.data

import android.content.Context
import android.os.Build
import android.util.Base64
import com.onyxplayer.BuildConfig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.drinkless.tdlib.JsonClient
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class TdLibEngine(context: Context) {
    private val appContext = context.applicationContext
    private val secretStore = SecretStore(appContext)
    private val libraryStore = LibraryStore(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val requests = ConcurrentHashMap<String, CompletableDeferred<JSONObject>>()
    private val outgoing = Channel<String>(Channel.UNLIMITED)
    private val authorizationUpdates = Channel<JSONObject>(Channel.UNLIMITED)
    private val cacheOptimizer = Mutex()
    private val bulkDownloadLock = Mutex()

    private val _state = MutableStateFlow<TelegramState>(TelegramState.Checking)
    val state: StateFlow<TelegramState> = _state.asStateFlow()

    private val _backgroundError = MutableStateFlow<String?>(null)
    val backgroundError: StateFlow<String?> = _backgroundError.asStateFlow()

    private val _tracks = MutableStateFlow<List<AudioTrack>>(emptyList())
    val tracks: StateFlow<List<AudioTrack>> = _tracks.asStateFlow()

    private val _profileAudioLoadResult = MutableStateFlow<ProfileAudioLoadResult?>(null)
    val profileAudioLoadResult: StateFlow<ProfileAudioLoadResult?> = _profileAudioLoadResult.asStateFlow()

    private val _profile = MutableStateFlow(ProfileInfo())
    val profile: StateFlow<ProfileInfo> = _profile.asStateFlow()

    @Volatile
    private var clientId = 0

    @Volatile
    private var profileUserId = 0L

    @Volatile
    private var profileName = "Telegram"

    private var lastAuthorizationState: String? = null

    @Volatile
    private var initialized = false

    @Volatile
    private var bulkDownloadInProgress = false

    fun start() {
        if (initialized) return
        initialized = true
        if (!JsonClient.isNativeAvailable()) {
            _state.value = TelegramState.NativeLibraryMissing
            return
        }

        try {
            clientId = JsonClient.createClientId()
        } catch (error: UnsatisfiedLinkError) {
            _state.value = TelegramState.NativeLibraryMissing
            return
        }

        scope.launch {
            for (request in outgoing) {
                try {
                    JsonClient.send(clientId, request)
                } catch (error: UnsatisfiedLinkError) {
                    _state.value = TelegramState.Failed("TDLib native library is unavailable: ${error.message}")
                }
            }
        }
        scope.launch {
            receiveUpdates()
        }
        scope.launch {
            for (update in authorizationUpdates) {
                try {
                    handleAuthorizationState(update)
                } catch (error: TdLibRequestException) {
                    _state.value = TelegramState.Failed(error.message ?: "Telegram authorization failed")
                } catch (error: TimeoutCancellationException) {
                    _state.value = TelegramState.Failed("Timed out while waiting for Telegram")
                } catch (error: JSONException) {
                    _state.value = TelegramState.Failed("Telegram returned an invalid authorization response")
                } catch (error: SecurityException) {
                    _state.value = TelegramState.Failed("Unable to access encrypted Telegram session: ${error.message}")
                } catch (error: GeneralSecurityException) {
                    _state.value = TelegramState.Failed("Unable to decrypt Telegram session: ${error.message}")
                } catch (error: IllegalStateException) {
                    _state.value = TelegramState.Failed(error.message ?: "Telegram client initialization failed")
                }
            }
        }
        send(JSONObject().put("@type", "getAuthorizationState"), authorizationRequest = true)
    }

    fun retry() {
        if (clientId <= 0) {
            start()
        } else {
            _state.value = TelegramState.Checking
            send(JSONObject().put("@type", "getAuthorizationState"), authorizationRequest = true)
        }
    }

    fun dismissBackgroundError() {
        _backgroundError.value = null
    }

    suspend fun saveApiCredentials(apiId: Int, apiHash: String) {
        require(apiId > 0) { "API ID must be a positive number" }
        require(apiHash.matches(Regex("[a-fA-F0-9]{32}"))) { "API hash must contain 32 hexadecimal characters" }
        withContext(Dispatchers.IO) {
            secretStore.put("api_id", apiId.toString())
            secretStore.put("api_hash", apiHash)
        }
        configureTdLib(apiId, apiHash)
    }

    suspend fun submitPhone(phone: String) {
        val normalized = phone.filterIndexed { index, character ->
            character in '0'..'9' || (index == 0 && character == '+')
        }
        require(normalized.startsWith("+") && normalized.count { it in '0'..'9' } >= 8) {
            "Enter a phone number with country code, for example +1234567890"
        }
        call(
            JSONObject()
                .put("@type", "setAuthenticationPhoneNumber")
                .put("phone_number", normalized)
                .put(
                    "settings",
                    JSONObject()
                        .put("@type", "phoneNumberAuthenticationSettings")
                        .put("allow_flash_call", false)
                        .put("allow_missed_call", false)
                        .put("is_current_phone_number", false)
                        .put("has_unknown_phone_number", false)
                        .put("allow_sms_retriever_api", false)
                        .put(
                            "firebase_authentication_settings",
                            JSONObject().put("@type", "firebaseAuthenticationSettingsAndroid")
                        )
                        .put("authentication_tokens", JSONArray())
                )
        )
    }

    suspend fun submitCode(code: String) {
        require(code.isNotBlank()) { "Enter the login code from Telegram" }
        call(JSONObject().put("@type", "checkAuthenticationCode").put("code", code.trim()))
    }

    suspend fun submitPassword(password: String) {
        require(password.isNotBlank()) { "Enter your Telegram two-step verification password" }
        call(JSONObject().put("@type", "checkAuthenticationPassword").put("password", password))
    }

    suspend fun refreshProfileMusic() {
        check(profileUserId > 0) { "Telegram profile is not ready" }
        _profileAudioLoadResult.value = null
        if (_state.value !is TelegramState.Ready) {
            _state.value = TelegramState.LoadingProfile
        }
        val result = call(
            JSONObject()
                .put("@type", "getUserProfileAudios")
                .put("user_id", profileUserId)
                .put("offset", 0)
                .put("limit", PROFILE_AUDIO_PAGE_SIZE)
        )
        val all = mutableListOf<JSONObject>()
        val firstPage = result.getJSONArray("audios")
        for (index in 0 until firstPage.length()) all += firstPage.getJSONObject(index)

        var offset = firstPage.length()
        var pageLength = firstPage.length()
        while (pageLength == PROFILE_AUDIO_PAGE_SIZE) {
            val page = call(
                JSONObject()
                    .put("@type", "getUserProfileAudios")
                    .put("user_id", profileUserId)
                    .put("offset", offset)
                    .put("limit", PROFILE_AUDIO_PAGE_SIZE)
            ).getJSONArray("audios")
            for (index in 0 until page.length()) all += page.getJSONObject(index)
            offset += page.length()
            pageLength = page.length()
        }
        val cachedCovers = _tracks.value.mapNotNull { track ->
            track.coverFileId?.let { fileId ->
                track.coverPath
                    ?.takeIf { File(it).isFile }
                    ?.let { fileId to it }
            }
        }.toMap()
        val parsedTracks = all.mapNotNull(::toAudioTrack).map { track ->
            val cachedPath = track.coverFileId?.let(cachedCovers::get)
            if (track.coverPath == null && cachedPath != null) {
                track.copy(coverPath = cachedPath)
            } else {
                track
            }
        }
        _tracks.value = parsedTracks
        _profileAudioLoadResult.value = ProfileAudioLoadResult(all.size, parsedTracks.size)
        _state.value = TelegramState.Ready(profileName)
        requestCovers(_tracks.value)
    }

    suspend fun download(track: AudioTrack) {
        if (track.localPath?.let(::File)?.isFile == true) return
        val file = call(
            JSONObject()
                .put("@type", "downloadFile")
                .put("file_id", track.fileId)
                .put("priority", 16)
                .put("offset", 0)
                .put("limit", 0)
                .put("synchronous", false)
        )
        handleFileUpdate(file)
    }

    suspend fun downloadAll(tracks: List<AudioTrack>, onProgress: (Int, Int) -> Unit) {
        bulkDownloadLock.withLock {
            bulkDownloadInProgress = true
            try {
                val requestedTracks = tracks.distinctBy(AudioTrack::fileId)
                if (requestedTracks.isEmpty()) {
                    onProgress(0, 0)
                    return
                }
                onProgress(0, requestedTracks.size)
                requestedTracks.forEach { track ->
                    if (track.localPath?.let(::File)?.isFile != true) download(track)
                }
                withTimeout(BULK_DOWNLOAD_TIMEOUT_MILLIS) {
                    this@TdLibEngine.tracks.first { currentTracks ->
                        val tracksById = currentTracks.associateBy(AudioTrack::fileId)
                        val completed = requestedTracks.count { track ->
                            tracksById[track.fileId]?.localPath?.let(::File)?.isFile == true
                        }
                        onProgress(completed, requestedTracks.size)
                        completed == requestedTracks.size
                    }
                }
            } finally {
                bulkDownloadInProgress = false
            }
        }
    }

    suspend fun optimizeCache(maxBytes: Long = DEFAULT_AUDIO_CACHE_BYTES) {
        cacheOptimizer.withLock {
            if (bulkDownloadInProgress) return@withLock
            call(
                JSONObject()
                    .put("@type", "optimizeStorage")
                    .put("size", maxBytes)
                    .put("ttl", CACHE_TTL_SECONDS)
                    .put("count", 10_000)
                    .put("immunity_delay", CACHE_IMMUNITY_SECONDS)
                    .put(
                        "file_types",
                        JSONArray()
                            .put(JSONObject().put("@type", "fileTypeAudio"))
                            .put(JSONObject().put("@type", "fileTypeThumbnail"))
                    )
                    .put("chat_ids", JSONArray())
                    .put("exclude_chat_ids", JSONArray())
                    .put("return_deleted_file_statistics", false)
                    .put("chat_limit", 0)
            )
        }
    }

    private suspend fun configureTdLib(apiId: Int, apiHash: String) = withContext(Dispatchers.IO) {
        val database = File(appContext.filesDir, "telegram/database").apply { mkdirs() }
        val files = File(appContext.cacheDir, "telegram/files").apply { mkdirs() }
        val encryptionKey = secretStore.getOrCreateDatabaseKey()
        call(
            JSONObject()
                .put("@type", "setTdlibParameters")
                .put("use_test_dc", false)
                .put("database_directory", database.absolutePath)
                .put("files_directory", files.absolutePath)
                .put("database_encryption_key", Base64.encodeToString(encryptionKey, Base64.NO_WRAP))
                .put("use_file_database", true)
                .put("use_chat_info_database", false)
                .put("use_message_database", false)
                .put("use_secret_chats", false)
                .put("api_id", apiId)
                .put("api_hash", apiHash)
                .put("system_language_code", appContext.resources.configuration.locales[0].language)
                .put("device_model", Build.MODEL ?: "Android")
                .put("system_version", Build.VERSION.RELEASE ?: "Android")
                .put("application_version", BuildConfig.VERSION_NAME)
        )
    }

    private suspend fun receiveUpdates() {
        while (true) {
            val raw = try {
                JsonClient.receive(1.0)
            } catch (error: UnsatisfiedLinkError) {
                _state.value = TelegramState.Failed("TDLib native library failed: ${error.message}")
                return
            } ?: continue
            val update = try {
                JSONObject(raw)
            } catch (error: JSONException) {
                _state.value = TelegramState.Failed("TDLib returned an invalid response")
                return
            }
            val extra = update.optString("@extra")
            if (extra.isNotEmpty()) {
                if (update.optString("@type").startsWith("authorizationState")) {
                    authorizationUpdates.send(update)
                }
                requests.remove(extra)?.complete(update)
            } else {
                try {
                    when (update.optString("@type")) {
                        "updateAuthorizationState" -> authorizationUpdates.send(
                            update.getJSONObject("authorization_state")
                        )
                        "updateFile" -> handleFileUpdate(update.getJSONObject("file"))
                    }
                } catch (error: JSONException) {
                    _backgroundError.value = "TDLib returned an incomplete update"
                }
            }
        }
    }

    private suspend fun handleAuthorizationState(value: JSONObject) {
        val stateType = value.optString("@type")
        if (stateType == lastAuthorizationState && stateType in setOf(
                "authorizationStateWaitTdlibParameters",
                "authorizationStateWaitEncryptionKey",
                "authorizationStateReady"
            )
        ) {
            return
        }
        lastAuthorizationState = stateType
        when (stateType) {
            "authorizationStateWaitTdlibParameters" -> {
                val apiId = secretStore.get("api_id")?.toIntOrNull()
                val apiHash = secretStore.get("api_hash")
                if (apiId == null || apiHash == null) {
                    _state.value = TelegramState.NeedsApiCredentials
                } else {
                    configureTdLib(apiId, apiHash)
                }
            }
            "authorizationStateWaitEncryptionKey" -> {
                call(
                    JSONObject()
                        .put("@type", "checkDatabaseEncryptionKey")
                        .put("encryption_key", Base64.encodeToString(secretStore.getOrCreateDatabaseKey(), Base64.NO_WRAP))
                )
            }
            "authorizationStateWaitPhoneNumber" -> _state.value = TelegramState.NeedsPhone
            "authorizationStateWaitCode" -> _state.value = TelegramState.NeedsCode
            "authorizationStateWaitPassword" -> _state.value = TelegramState.NeedsPassword
            "authorizationStateReady" -> loadCurrentUser()
            "authorizationStateLoggingOut", "authorizationStateClosing" -> _state.value = TelegramState.Checking
            "authorizationStateClosed" -> _state.value = TelegramState.Failed("Telegram connection closed. Restart the app to reconnect.")
        }
    }

    private suspend fun loadCurrentUser() {
        val user = call(JSONObject().put("@type", "getMe"))
        profileUserId = user.getLong("id")
        val firstName = user.optString("first_name")
        val lastName = user.optString("last_name")
        val displayName = listOf(firstName, lastName).filter(String::isNotBlank).joinToString(" ")
        profileName = displayName.ifBlank { "Telegram" }
        val avatarFile = user.optJSONObject("profile_photo")
            ?.optJSONObject("small")
            ?.let { small ->
                if (small.has("local") || small.has("id")) small
                else small.optJSONObject("photo") ?: small.optJSONObject("file")
            }
        val avatarId = avatarFile?.optInt("id")?.takeIf { it > 0 }
        val avatarLocal = avatarFile?.optJSONObject("local")
        val tdlibPath = if (avatarLocal?.optBoolean("is_downloading_completed") == true) {
            avatarLocal.optString("path").takeIf { it.isNotBlank() && File(it).isFile }
        } else {
            null
        }
        val cachedPath = avatarId?.let { libraryStore.avatarCachePath(it) }
        val resolvedPath = when {
            cachedPath != null -> cachedPath
            avatarId != null && tdlibPath != null -> runCatching {
                libraryStore.saveAvatarCache(avatarId, tdlibPath)
            }.getOrNull() ?: tdlibPath
            else -> null
        }
        _profile.value = ProfileInfo(
            name = profileName,
            username = user.optString("username"),
            avatarFileId = avatarId,
            avatarPath = resolvedPath
        )
        if (avatarId != null && resolvedPath == null) {
            requestAvatarDownload(avatarId)
        }
        _state.value = TelegramState.LoadingProfile
        refreshProfileMusic()
    }

    fun ensureAvatarDownloaded() {
        val current = _profile.value
        val avatarId = current.avatarFileId ?: return
        if (current.avatarPath?.let(::File)?.isFile == true) return
        val cached = libraryStore.avatarCachePath(avatarId)
        if (cached != null) {
            _profile.value = current.copy(avatarPath = cached)
            return
        }
        requestAvatarDownload(avatarId)
    }

    private fun requestAvatarDownload(avatarId: Int) {
        scope.launch {
            try {
                val file = call(
                    JSONObject()
                        .put("@type", "downloadFile")
                        .put("file_id", avatarId)
                        .put("priority", 32)
                        .put("offset", 0)
                        .put("limit", 0)
                        .put("synchronous", false)
                )
                val local = file.optJSONObject("local")
                val path = local?.optString("path")?.takeIf {
                    local.optBoolean("is_downloading_completed") && it.isNotBlank() && File(it).isFile
                }
                if (path != null) cacheAvatar(avatarId, path)
            } catch (error: TdLibRequestException) {
                _backgroundError.value = error.message
            } catch (error: TimeoutCancellationException) {
                _backgroundError.value = "Timed out while downloading profile photo"
            }
        }
    }

    private fun cacheAvatar(fileId: Int, sourcePath: String) {
        val current = _profile.value
        if (current.avatarFileId != fileId) return
        val cached = libraryStore.avatarCachePath(fileId)
        val resolved = cached ?: runCatching {
            libraryStore.saveAvatarCache(fileId, sourcePath)
        }.getOrNull() ?: sourcePath
        if (current.avatarPath != resolved) {
            _profile.value = current.copy(avatarPath = resolved)
        }
    }

    private suspend fun requestCovers(tracks: List<AudioTrack>) {
        tracks.filterNot { track ->
            track.coverPath?.let(::File)?.isFile == true
        }.mapNotNull(AudioTrack::coverFileId).distinct().forEach { fileId ->
            send(
                JSONObject()
                    .put("@type", "downloadFile")
                    .put("file_id", fileId)
                    .put("priority", 1)
                    .put("offset", 0)
                    .put("limit", 0)
                    .put("synchronous", false)
            )
        }
    }

    private fun handleFileUpdate(file: JSONObject) {
        val id = file.optInt("id", -1)
        if (id < 0) return
        val local = file.optJSONObject("local") ?: return
        val path = local.optString("path").takeIf { local.optBoolean("is_downloading_completed") && it.isNotBlank() }
        if (id == _profile.value.avatarFileId && path != null) {
            cacheAvatar(id, path)
        }
        var completedAudio = false
        _tracks.value = _tracks.value.map { track ->
            when {
                track.fileId == id -> {
                    if (path != null && track.localPath != path) completedAudio = true
                    val size = file.optLong("size")
                    val downloadedSize = local.optLong("downloaded_size")
                    val progress = if (path != null) 100 else if (size > 0L) {
                        ((downloadedSize * 100L) / size).toInt().coerceIn(0, 99)
                    } else {
                        0
                    }
                    track.copy(localPath = path, downloadProgress = progress)
                }
                track.coverFileId == id -> track.copy(coverPath = path ?: track.coverPath)
                else -> track
            }
        }
        if (completedAudio && !bulkDownloadInProgress) {
            scope.launch {
                try {
                    optimizeCache()
                } catch (error: TdLibRequestException) {
                    _backgroundError.value = error.message
                } catch (error: TimeoutCancellationException) {
                    _backgroundError.value = "Timed out while optimizing audio cache"
                }
            }
        }
    }

    private fun toAudioTrack(audio: JSONObject): AudioTrack? {
        val file = audio.optJSONObject("audio") ?: return null
        val fileId = file.optInt("id", -1)
        if (fileId < 0) return null
        val remoteId = file.optJSONObject("remote")?.optString("id").orEmpty()
        val coverFile = audio.optJSONObject("album_cover_thumbnail")?.optJSONObject("file")
        val coverFileId = coverFile?.optInt("id")?.takeIf { it > 0 }
        val coverLocal = coverFile?.optJSONObject("local")
        val coverPath = coverLocal?.optString("path")
            ?.takeIf { coverLocal.optBoolean("is_downloading_completed") && it.isNotBlank() }
            ?.takeIf { File(it).isFile }
        val local = file.optJSONObject("local")
        val path = local?.optString("path")
            ?.takeIf { local.optBoolean("is_downloading_completed") && it.isNotBlank() }
        return AudioTrack(
            fileId = fileId,
            remoteId = remoteId,
            title = audio.optString("title"),
            artist = audio.optString("performer"),
            durationSeconds = audio.optInt("duration"),
            localPath = path,
            coverFileId = coverFileId,
            coverPath = coverPath,
            downloadProgress = if (path == null) 0 else 100
        )
    }

    private suspend fun call(request: JSONObject): JSONObject {
        val id = UUID.randomUUID().toString()
        val response = CompletableDeferred<JSONObject>()
        requests[id] = response
        request.put("@extra", id)
        outgoing.send(request.toString())
        val result = try {
            withTimeout(60_000) { response.await() }
        } finally {
            requests.remove(id)
        }
        if (result.optString("@type") == "error") {
            val code = result.optInt("code")
            val message = result.optString("message", "Telegram request failed")
            throw TdLibRequestException("Telegram error $code: $message")
        }
        return result
    }

    private fun send(request: JSONObject, authorizationRequest: Boolean = false) {
        scope.launch {
            try {
                call(request)
            } catch (error: TdLibRequestException) {
                if (authorizationRequest) {
                    _state.value = TelegramState.Failed(error.message ?: "Telegram authorization failed")
                } else {
                    _backgroundError.value = error.message
                }
            } catch (error: TimeoutCancellationException) {
                if (authorizationRequest) {
                    _state.value = TelegramState.Failed("Timed out while checking Telegram authorization")
                } else {
                    _backgroundError.value = "Timed out while requesting a Telegram file"
                }
            }
        }
    }

    fun close() {
        scope.cancel()
    }

    companion object {
        const val DEFAULT_AUDIO_CACHE_BYTES = 512L * 1024L * 1024L
        private const val PROFILE_AUDIO_PAGE_SIZE = 100
        private const val BULK_DOWNLOAD_TIMEOUT_MILLIS = 6 * 60 * 60 * 1000L
        private const val CACHE_TTL_SECONDS = 30 * 24 * 60 * 60
        private const val CACHE_IMMUNITY_SECONDS = 5 * 60
    }
}

private class TdLibRequestException(message: String) : IllegalStateException(message)

private fun SecretStore.getOrCreateDatabaseKey(): ByteArray {
    val encoded = get("database_key")
    if (encoded != null) return Base64.decode(encoded, Base64.NO_WRAP)
    val value = ByteArray(32).also(SecureRandom()::nextBytes)
    put("database_key", Base64.encodeToString(value, Base64.NO_WRAP))
    return value
}
