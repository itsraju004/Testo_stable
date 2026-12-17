package com.example.model

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * A profile picture a student chose from their own gallery.
 *
 * It is stored the same way as the admin's special avatars: a small (256 x 256) JPEG encoded in Base64,
 * in `userPhotos/{u_<uid>}`, so no Firebase Storage bucket is needed. The profile itself only keeps the
 * short id (`u_<uid>`) in its existing `avatarId` field, so leaderboard / friend lists stay light — the
 * picture is fetched on demand, one document at a time, and cached for the session.
 */
object UserPhotoRules {
    const val PREFIX = "u_"
    private const val MAX_AVATAR_ID_LENGTH = 40 // the profile rules cap avatarId at 40 characters

    /** The avatar id (and `userPhotos` document id) of [uid]'s own picture, or null if it would not fit. */
    fun avatarIdFor(uid: String): String? {
        if (uid.isBlank() || !uid.all { it.isLetterOrDigit() || it == '_' || it == '-' }) return null
        val id = PREFIX + uid
        return id.takeIf { it.length <= MAX_AVATAR_ID_LENGTH }
    }

    fun isUserPhotoId(id: String?): Boolean = id != null && id.startsWith(PREFIX)
}

/** Process-wide cache of user pictures (avatar id -> Base64 JPEG) so every AvatarImage can resolve "u_…" ids. */
object UserPhotoStore {
    private val _photos = MutableStateFlow<Map<String, String>>(emptyMap())
    val photos: StateFlow<Map<String, String>> = _photos.asStateFlow()

    /** Reads one picture from the cloud; null = the user has none. Throws on network / permission errors. */
    @Volatile
    var loader: (suspend (avatarId: String) -> String?)? = null

    private val requested = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    /** Remembers a picture we just uploaded (or loaded) so it shows up everywhere immediately. */
    fun put(avatarId: String, imageBase64: String) {
        requested.add(avatarId)
        _photos.update { it + (avatarId to imageBase64) }
    }

    /** Fetches [avatarId] once per session. A failed read may be retried later; a missing picture is not re-read. */
    suspend fun ensureLoaded(avatarId: String) {
        if (_photos.value.containsKey(avatarId)) return
        val load = loader ?: return
        if (!requested.add(avatarId)) return
        try {
            val data = load(avatarId)
            if (!data.isNullOrBlank()) _photos.update { it + (avatarId to data) }
        } catch (e: CancellationException) {
            requested.remove(avatarId)
            throw e
        } catch (e: Exception) {
            requested.remove(avatarId)
        }
    }

    fun clear() {
        loader = null
        requested.clear()
        _photos.value = emptyMap()
    }
}
