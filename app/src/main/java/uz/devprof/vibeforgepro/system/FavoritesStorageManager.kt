package uz.devprof.vibeforgepro.system

import android.content.Context

class FavoritesStorageManager(context: Context) {

    private val prefs = context.getSharedPreferences("vibeforge_favorites_prefs", Context.MODE_PRIVATE)

    fun loadFavoriteUris(): Set<String> {
        return prefs.getStringSet("liked_track_uris", emptySet()) ?: emptySet()
    }

    fun toggleFavorite(uriString: String): Set<String> {
        val current = loadFavoriteUris().toMutableSet()
        if (uriString in current) {
            current.remove(uriString)
        } else {
            current.add(uriString)
        }
        prefs.edit().putStringSet("liked_track_uris", current).apply()
        return current
    }
}
