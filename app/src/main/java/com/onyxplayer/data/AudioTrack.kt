package com.onyxplayer.data

data class AudioTrack(
    val fileId: Int,
    val remoteId: String,
    val title: String,
    val artist: String,
    val durationSeconds: Int,
    val localPath: String?,
    val coverFileId: Int?,
    val coverPath: String?,
    val downloadProgress: Int
) {
    val displayTitle: String
        get() = title.ifBlank { "Без названия" }

    val displayArtist: String
        get() = artist.ifBlank { "Неизвестный исполнитель" }
}

data class ProfileAudioLoadResult(
    val returnedCount: Int,
    val parsedCount: Int
)

data class ProfileInfo(
    val name: String = "Telegram",
    val username: String = "",
    val avatarFileId: Int? = null,
    val avatarPath: String? = null
)

sealed interface TelegramState {
    data object Checking : TelegramState
    data object NativeLibraryMissing : TelegramState
    data object NeedsApiCredentials : TelegramState
    data object NeedsPhone : TelegramState
    data object NeedsCode : TelegramState
    data object NeedsPassword : TelegramState
    data object LoadingProfile : TelegramState
    data class Ready(val name: String) : TelegramState
    data class Failed(val message: String) : TelegramState
}
