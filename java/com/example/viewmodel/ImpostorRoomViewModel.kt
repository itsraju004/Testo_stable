package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ImpostorRoomRepository
import com.example.data.ImpostorRoomState
import com.example.model.ImpostorRound
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/**
 * Holds the live "Spot the Impostor" match room (Multiplayer, 2 to 4 players). Guests get a null repository: they can
 * only play Solo. The game itself (timer, votes, score) runs locally in the screen; this class only creates / joins
 * the room, mirrors it into [room] and writes the player's own progress line.
 */
class ImpostorRoomViewModel(
    private val repository: ImpostorRoomRepository?,
    val currentUserId: String,
) : ViewModel() {

    val multiplayerAvailable: Boolean = repository != null

    private val _room = MutableStateFlow<ImpostorRoomState?>(null)
    val room: StateFlow<ImpostorRoomState?> = _room.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _banner = MutableStateFlow<String?>(null)
    val banner: StateFlow<String?> = _banner.asStateFlow()

    private var observeJob: Job? = null

    fun clearBanner() {
        _banner.value = null
    }

    private fun observe(roomId: String) {
        val repo = repository ?: return
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            repo.observeRoom(roomId)
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "Error observing impostor room", error)
                    _banner.value = "ম্যাচের সাথে সংযোগ হারিয়ে গেছে"
                }
                .collect { state ->
                    _room.value = state
                    if (state == null) _banner.value = "ম্যাচটি আর নেই"
                }
        }
    }

    fun createRoom(hostName: String, hostAvatarId: String?, hostCharacterId: String, subjectName: String, maxPlayers: Int, rounds: List<ImpostorRound>) {
        val repo = repository ?: return
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            repo.createRoom(hostName, hostAvatarId, hostCharacterId, subjectName, maxPlayers, rounds)
                .onSuccess { state ->
                    _room.value = state
                    observe(state.id)
                }
                .onFailure { _banner.value = it.localizedMessage ?: "ম্যাচ খোলা যায়নি" }
            _busy.value = false
        }
    }

    fun joinByCode(code: String, name: String, avatarId: String?, characterId: String) {
        val repo = repository ?: return
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            repo.joinByCode(code, name, avatarId, characterId)
                .onSuccess { id -> observe(id) }
                .onFailure { _banner.value = friendlyJoinError(it) }
            _busy.value = false
        }
    }

    /** From a friend's invitation notification (the room id travels in the notification). */
    fun joinRoom(roomId: String, name: String, avatarId: String?, characterId: String) {
        val repo = repository ?: return
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            repo.joinRoom(roomId, name, avatarId, characterId)
                .onSuccess { observe(roomId) }
                .onFailure { _banner.value = friendlyJoinError(it) }
            _busy.value = false
        }
    }

    fun inviteFriend(friendId: String, hostName: String, hostAvatarId: String?) {
        val repo = repository ?: return
        val r = _room.value ?: return
        viewModelScope.launch {
            repo.inviteFriend(r.id, friendId, hostName, hostAvatarId, r.code)
                .onSuccess { _banner.value = "আমন্ত্রণ পাঠানো হয়েছে ✅" }
                .onFailure { _banner.value = it.localizedMessage ?: "আমন্ত্রণ পাঠানো যায়নি" }
        }
    }

    fun start() {
        val repo = repository ?: return
        val r = _room.value ?: return
        viewModelScope.launch {
            repo.start(r.id).onFailure { _banner.value = it.localizedMessage ?: "ম্যাচ শুরু করা যায়নি" }
        }
    }

    /** Writes my own live line. Failures are ignored on purpose: a hiccup must never break the game. */
    fun pushProgress(score: Int, caught: Int, roundsDone: Int, totalMs: Long, finished: Boolean) {
        val repo = repository ?: return
        val r = _room.value ?: return
        viewModelScope.launch { repo.pushProgress(r.id, score, caught, roundsDone, totalMs, finished) }
    }

    /** Leaves the room screen. A host who leaves an unstarted lobby closes it; a player who leaves mid-match forfeits. */
    fun leave(score: Int = 0, caught: Int = 0, roundsDone: Int = 0, totalMs: Long = 0L) {
        val repo = repository
        val r = _room.value
        if (repo != null && r != null) {
            viewModelScope.launch {
                if (r.isLobby && r.hostId == currentUserId) {
                    repo.cancel(r.id)
                } else if (r.isActive) {
                    repo.pushProgress(r.id, score, caught, roundsDone, totalMs, finished = true)
                }
            }
        }
        observeJob?.cancel()
        _room.value = null
    }

    private fun friendlyJoinError(error: Throwable): String = when (error) {
        is NoSuchElementException -> "এই কোডে কোনো খোলা ম্যাচ পাওয়া যায়নি"
        else -> error.localizedMessage?.takeIf { it.isNotBlank() } ?: "ম্যাচে যোগ দেওয়া যায়নি"
    }

    override fun onCleared() {
        observeJob?.cancel()
        super.onCleared()
    }

    private companion object {
        const val TAG = "ImpostorRoomVM"
    }
}
