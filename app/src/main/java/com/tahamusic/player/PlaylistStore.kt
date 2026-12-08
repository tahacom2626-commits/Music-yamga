package com.tahamusic.player

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class PlaylistStore(context: Context) {

    private val prefs = context.getSharedPreferences(
        "taha_music_playlists",
        Context.MODE_PRIVATE
    )

    fun getPlaylists(): Map<String, List<Long>> {
        val result = mutableMapOf<String, List<Long>>()
        val json = prefs.getString("playlists", "{}") ?: "{}"

        val root = JSONObject(json)

        val keys = root.keys()
        while (keys.hasNext()) {
            val name = keys.next()
            val array = root.getJSONArray(name)
            val ids = mutableListOf<Long>()

            for (i in 0 until array.length()) {
                ids.add(array.getLong(i))
            }

            result[name] = ids
        }

        return result
    }

    fun savePlaylist(name: String, ids: List<Long>) {
        val playlists = getPlaylists().toMutableMap()
        playlists[name] = ids
        saveAll(playlists)
    }

    fun deletePlaylist(name: String) {
        val playlists = getPlaylists().toMutableMap()
        playlists.remove(name)
        saveAll(playlists)
    }

    private fun saveAll(playlists: Map<String, List<Long>>) {
        val root = JSONObject()

        playlists.forEach { (name, ids) ->
            val array = JSONArray()
            ids.forEach { array.put(it) }
            root.put(name, array)
        }

        prefs.edit()
            .putString("playlists", root.toString())
            .apply()
    }
}
