package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminContentRepository
import com.example.model.CloudMockTemplate
import com.example.model.CustomAvatar
import com.example.model.CustomAvatarStore
import com.example.model.UserPhotoStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/** Admin-managed avatars and mock tests. Everyone reads them; only the admin writes. */
class ContentViewModel(
    private val repository: AdminContentRepository?,
    val isAdmin: Boolean,
) : ViewModel() {

    private val _avatars = MutableStateFlow<List<CustomAvatar>>(emptyList())
    val avatars: StateFlow<List<CustomAvatar>> = _avatars.asStateFlow()

    private val _templates = MutableStateFlow<List<CloudMockTemplate>>(emptyList())
    val mockTemplates: StateFlow<List<CloudMockTemplate>> = _templates.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _banner = MutableStateFlow<String?>(null)
    val banner: StateFlow<String?> = _banner.asStateFlow()

    init {
        if (repository != null) {
            // Lets every AvatarImage resolve "u_<uid>" ids (students' own gallery pictures) on demand.
            UserPhotoStore.loader = { avatarId -> repository.fetchUserPhoto(avatarId) }
            viewModelScope.launch {
                repository.observeAvatars()
                    .catch { e -> if (e is CancellationException) throw e; Log.w(TAG, "avatars", e) }
                    .collect {
                        _avatars.value = it
                        CustomAvatarStore.set(it)
                    }
            }
            viewModelScope.launch {
                repository.observeMockTemplates()
                    .catch { e -> if (e is CancellationException) throw e; Log.w(TAG, "mockTemplates", e) }
                    .collect { _templates.value = it }
            }
        }
    }

    fun clearBanner() {
        _banner.value = null
    }

    fun addAvatar(name: String, imageBase64: String) {
        val repo = repository ?: return
        if (!isAdmin) return
        viewModelScope.launch {
            _busy.value = true
            repo.addAvatar(name, imageBase64)
                .onSuccess { _banner.value = "নতুন Avatar যোগ হয়েছে।" }
                .onFailure { _banner.value = it.localizedMessage ?: "Avatar যোগ করা যায়নি।" }
            _busy.value = false
        }
    }

    /**
     * Uploads the signed-in student's own gallery picture. [onResult] gets the avatar id to select on
     * success, or null when it failed (a message is shown through the banner).
     */
    fun uploadMyPhoto(imageBase64: String, onResult: (avatarId: String?) -> Unit) {
        val repo = repository
        if (repo == null) {
            _banner.value = "ছবি আপলোড করতে Google দিয়ে সাইন-ইন করুন।"
            onResult(null)
            return
        }
        viewModelScope.launch {
            repo.uploadMyPhoto(imageBase64)
                .onSuccess { id ->
                    UserPhotoStore.put(id, imageBase64)
                    _banner.value = "প্রোফাইল ছবি আপলোড হয়েছে।"
                    onResult(id)
                }
                .onFailure {
                    _banner.value = it.localizedMessage ?: "ছবি আপলোড করা যায়নি।"
                    onResult(null)
                }
        }
    }

    fun deleteAvatar(id: String) {
        val repo = repository ?: return
        if (!isAdmin) return
        viewModelScope.launch {
            repo.deleteAvatar(id)
                .onSuccess { _banner.value = "Avatar মুছে ফেলা হয়েছে।" }
                .onFailure { _banner.value = it.localizedMessage ?: "মোছা যায়নি।" }
        }
    }

    fun addMockTemplate(
        title: String,
        subtitle: String,
        subjectId: String,
        questionCount: Int,
        durationMinutes: Int,
        negativeMarking: Boolean,
        tag: String,
        targetClasses: List<String>,
        onDone: () -> Unit,
    ) {
        val repo = repository ?: return
        if (!isAdmin) return
        viewModelScope.launch {
            _busy.value = true
            repo.addMockTemplate(title, subtitle, subjectId, questionCount, durationMinutes, negativeMarking, tag, targetClasses)
                .onSuccess {
                    _banner.value = "নতুন মক টেস্ট যোগ হয়েছে।"
                    onDone()
                }
                .onFailure { _banner.value = it.localizedMessage ?: "মক টেস্ট যোগ করা যায়নি।" }
            _busy.value = false
        }
    }

    fun deleteMockTemplate(cloudId: String) {
        val repo = repository ?: return
        if (!isAdmin) return
        viewModelScope.launch {
            repo.deleteMockTemplate(cloudId.removePrefix(CloudMockTemplate.CLOUD_PREFIX))
                .onSuccess { _banner.value = "মক টেস্ট মুছে ফেলা হয়েছে।" }
                .onFailure { _banner.value = it.localizedMessage ?: "মোছা যায়নি।" }
        }
    }

    override fun onCleared() {
        super.onCleared()
        CustomAvatarStore.clear()
        UserPhotoStore.clear()
    }

    private companion object {
        const val TAG = "ContentViewModel"
    }
}
