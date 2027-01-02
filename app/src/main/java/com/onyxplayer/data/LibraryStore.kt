package com.onyxplayer.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class LibraryStore(context: Context) {
    private val preferences = context.getSharedPreferences("music_library", Context.MODE_PRIVATE)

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
}
