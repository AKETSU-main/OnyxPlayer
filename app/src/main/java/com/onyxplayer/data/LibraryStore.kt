package com.onyxplayer.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream

sealed interface ProfileBanner {
    data class Image(val path: String) : ProfileBanner
    data class Color(val argb: Int) : ProfileBanner
}

class LibraryStore(context: Context) {
    private val preferences = context.getSharedPreferences("music_library", Context.MODE_PRIVATE)
    private val filesDir = context.applicationContext.filesDir

    @Synchronized
    fun profileBanner(): ProfileBanner {
        val path = preferences.getString("banner_image", null)
        if (path != null && File(path).isFile) return ProfileBanner.Image(path)
        return ProfileBanner.Color(preferences.getInt("banner_color", DEFAULT_BANNER_COLOR))
    }

    @Synchronized
    fun setBannerColor(argb: Int): ProfileBanner {
        preferences.getString("banner_image", null)?.let { path ->
            File(path).delete()
        }
        File(filesDir, "profile_banner").delete()
        check(
            preferences.edit()
                .putInt("banner_color", argb)
                .remove("banner_image")
                .commit()
        ) { "Unable to persist banner color" }
        return ProfileBanner.Color(argb)
    }

    @Synchronized
    fun saveBannerImage(input: InputStream): ProfileBanner {
        val previous = preferences.getString("banner_image", null)
        val file = File(filesDir, "profile_banner_${System.currentTimeMillis()}")
        val temp = File(filesDir, "profile_banner.tmp")
        temp.outputStream().use { output -> input.copyTo(output) }
        if (file.exists()) file.delete()
        check(temp.renameTo(file)) { "Unable to persist banner image" }
        check(preferences.edit().putString("banner_image", file.absolutePath).commit()) {
            "Unable to persist banner image"
        }
        if (previous != null && previous != file.absolutePath) {
            File(previous).delete()
        }
        return ProfileBanner.Image(file.absolutePath)
    }

    @Synchronized
    fun avatarCachePath(fileId: Int?): String? {
        val path = preferences.getString("avatar_cache_path", null) ?: return null
        val cachedId = preferences.getInt("avatar_file_id", 0)
        if (fileId != null && cachedId != fileId) return null
        return path.takeIf { File(it).isFile }
    }

    @Synchronized
    fun saveAvatarCache(fileId: Int, sourcePath: String): String? {
        val source = File(sourcePath)
        if (!source.isFile) return null
        val previous = preferences.getString("avatar_cache_path", null)
        val target = File(filesDir, "profile_avatar_${System.currentTimeMillis()}")
        val temp = File(filesDir, "profile_avatar.tmp")
        try {
            source.inputStream().use { input ->
                temp.outputStream().use { output -> input.copyTo(output) }
            }
            if (target.exists()) target.delete()
            check(temp.renameTo(target)) { "Unable to persist avatar image" }
            check(
                preferences.edit()
                    .putString("avatar_cache_path", target.absolutePath)
                    .putInt("avatar_file_id", fileId)
                    .commit()
            ) { "Unable to persist avatar image" }
        } catch (error: Exception) {
            temp.delete()
            target.delete()
            throw error
        }
        if (previous != null && previous != target.absolutePath) {
            File(previous).delete()
        }
        return target.absolutePath
    }

    @Synchronized
    fun favorites(): Set<Int> =
        readIntArray("favorites").toSet()

    @Synchronized
    fun toggleFavorite(fileId: Int): Set<Int> {
        val updated = favorites().toMutableSet().apply {
            if (!add(fileId)) remove(fileId)
        }
        writeIntArray("favorites", updated)
        return updated
    }

    @Synchronized
    fun playlists(): Map<String, List<Int>> {
        val json = preferences.getString("playlists", "{}") ?: "{}"
        val objectValue = JSONObject(json)
        return objectValue.keys().asSequence().associateWith { name ->
            val values = objectValue.getJSONArray(name)
            List(values.length()) { index -> values.getInt(index) }
        }
    }

    @Synchronized
    fun createPlaylist(name: String): Map<String, List<Int>> {
        val normalized = name.trim()
        require(normalized.isNotEmpty()) { "Playlist name cannot be empty" }
        val current = playlists().toMutableMap()
        require(!current.containsKey(normalized)) { "A playlist with that name already exists" }
        current[normalized] = emptyList()
        writePlaylists(current)
        return current
    }

    @Synchronized
    fun renamePlaylist(name: String, newName: String): Map<String, List<Int>> {
        val normalized = newName.trim()
        require(normalized.isNotEmpty()) { "Playlist name cannot be empty" }
        val current = playlists()
        check(current.containsKey(name)) { "Playlist does not exist" }
        if (normalized == name) return current
        require(!current.containsKey(normalized)) { "A playlist with that name already exists" }
        val updated = linkedMapOf<String, List<Int>>()
        current.forEach { (playlistName, tracks) ->
            updated[if (playlistName == name) normalized else playlistName] = tracks
        }
        writePlaylists(updated)
        return updated
    }

    @Synchronized
    fun deletePlaylist(name: String): Map<String, List<Int>> {
        val current = playlists().toMutableMap()
        check(current.remove(name) != null) { "Playlist does not exist" }
        writePlaylists(current)
        return current
    }

    @Synchronized
    fun addToPlaylist(name: String, fileId: Int): Map<String, List<Int>> {
        val current = playlists().toMutableMap()
        val entries = current[name] ?: error("Playlist does not exist")
        current[name] = (entries + fileId).distinct()
        writePlaylists(current)
        return current
    }

    @Synchronized
    fun removeFromPlaylist(name: String, fileId: Int): Map<String, List<Int>> {
        val current = playlists().toMutableMap()
        val entries = current[name] ?: error("Playlist does not exist")
        current[name] = entries.filterNot { it == fileId }
        writePlaylists(current)
        return current
    }

    private fun readIntArray(key: String): List<Int> {
        val json = JSONArray(preferences.getString(key, "[]") ?: "[]")
        return List(json.length()) { index -> json.getInt(index) }
    }

    private fun writeIntArray(key: String, values: Collection<Int>) {
        val json = JSONArray()
        values.sorted().forEach(json::put)
        check(preferences.edit().putString(key, json.toString()).commit()) {
            "Unable to persist $key"
        }
    }

    private fun writePlaylists(playlists: Map<String, List<Int>>) {
        val json = JSONObject()
        playlists.forEach { (name, entries) ->
            json.put(name, JSONArray().apply { entries.forEach { put(it) } })
        }
        check(preferences.edit().putString("playlists", json.toString()).commit()) {
            "Unable to persist playlists"
        }
    }

    companion object {
        val DEFAULT_BANNER_COLOR: Int = 0xFF2A3245.toInt()
    }
}
