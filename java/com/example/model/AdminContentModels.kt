package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * avatars/{avatarId} — an avatar uploaded by the admin. The picture is stored as a small
 * (256 x 256) JPEG encoded in Base64, so no Firebase Storage bucket is needed.
 */
@Keep
@IgnoreExtraProperties
data class CustomAvatar(
    @DocumentId val id: String = "",
    val name: String = "",
    val imageData: String = "",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

/** mockTemplates/{id} — a ready-made mock test added by the admin; shown to every student. */
@Keep
@IgnoreExtraProperties
data class CloudMockTemplate(
    @DocumentId val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val subjectId: String = "all",
    val questionCount: Long = 10L,
    val durationMinutes: Long = 10L,
    val negativeMarking: Boolean = false,
    val tag: String = "Admin",
    val targetClasses: List<String> = emptyList(),
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun toTemplate(): MockExamTemplate = MockExamTemplate(
        id = "$CLOUD_PREFIX$id",
        title = title,
        subtitle = subtitle,
        subjectId = subjectId.ifBlank { "all" },
        questionCount = questionCount.toInt().coerceIn(1, MAX_QUESTIONS),
        durationMinutes = durationMinutes.toInt().coerceIn(1, MAX_MINUTES),
        negativeMarking = negativeMarking,
        tag = tag.ifBlank { "Admin" },
    )

    fun isForClass(studyClass: StudyClass): Boolean {
        val classes = targetClasses.mapNotNull { StudyClass.fromId(it) }
        return classes.isEmpty() || studyClass in classes
    }

    companion object {
        const val CLOUD_PREFIX = "cloud_"
        const val MAX_QUESTIONS = 50
        const val MAX_MINUTES = 180
    }
}

object AdminContentRules {
    const val MAX_AVATAR_NAME = 40
    const val AVATAR_PIXELS = 256
    const val MAX_AVATAR_BASE64_CHARS = 150_000

    const val MAX_TITLE = 100
    const val MAX_SUBTITLE = 160
    const val MAX_TAG = 24

    val questionCountOptions = listOf(5, 10, 15, 20, 25, 30, 40, 50)
    val durationOptions = listOf(5, 10, 15, 20, 30, 45, 60, 90, 120)

    /** Avatar ids of uploaded avatars: "c_" + 12 random characters (<= 40, as the profile rules require). */
    fun newAvatarId(): String {
        val alphabet = "abcdefghijklmnopqrstuvwxyz0123456789"
        return "c_" + (1..12).map { alphabet.random() }.joinToString("")
    }

    fun newTemplateId(): String {
        val alphabet = "abcdefghijklmnopqrstuvwxyz0123456789"
        return "t" + (1..12).map { alphabet.random() }.joinToString("")
    }

    fun isCustomAvatarId(id: String?): Boolean = id != null && id.startsWith("c_")
}

/** Merges the built-in ready-made tests with the admin's tests that fit the student's class and subjects. */
fun mergeMockTemplates(
    builtIn: List<MockExamTemplate>,
    cloud: List<CloudMockTemplate>,
    studyClass: StudyClass,
    availableSubjectIds: Set<String>,
): List<MockExamTemplate> {
    val extra = cloud
        .filter { it.isForClass(studyClass) }
        .filter { it.subjectId == "all" || it.subjectId in availableSubjectIds }
        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        .map { it.toTemplate() }
    return extra + builtIn
}

/** Process-wide list of admin-uploaded avatars, so every AvatarImage can resolve ids like "c_ab12…". */
object CustomAvatarStore {
    private val _avatars = kotlinx.coroutines.flow.MutableStateFlow<List<CustomAvatar>>(emptyList())
    val avatars: kotlinx.coroutines.flow.StateFlow<List<CustomAvatar>> = _avatars

    fun set(list: List<CustomAvatar>) {
        _avatars.value = list
    }

    fun clear() {
        _avatars.value = emptyList()
    }
}
