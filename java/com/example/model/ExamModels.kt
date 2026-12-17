package com.example.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class StudyClass(val id: String, val label: String, val banglaLabel: String, val subtitle: String) {
    SSC("SSC", "SSC", "এসএসসি (SSC)", "Secondary School Certificate · Class 9-10"),
    HSC("HSC", "HSC", "এইচএসসি (HSC)", "একাদশ–দ্বাদশ শ্রেণি"),
    ADMISSION("Admission", "Admission", "ভর্তি পরীক্ষা (Admission)", "বিশ্ববিদ্যালয় ভর্তি প্রস্তুতি"),
    BCS("BCS", "BCS", "বিসিএস (BCS)", "বিসিএস প্রিলিমিনারি · ১০টি বিষয়");

    companion object {
        fun fromId(raw: String?): StudyClass? =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) }
    }
}

/**
 * BCS preparation is not split into Science / Humanities. The rest of the app still carries a [StudyGroup] around,
 * so a BCS student keeps whatever group is stored (default Science) - it just isn't asked for, shown, or used to
 * filter anything.
 */
val StudyClass.usesGroups: Boolean get() = this != StudyClass.BCS

/** "HSC · বিজ্ঞান" for a class with groups, just "BCS" for one without. */
fun studyTrackLabel(studyClass: StudyClass, studyGroup: StudyGroup): String =
    if (studyClass.usesGroups) {
        "${studyClass.label} · ${if (studyGroup == StudyGroup.SCIENCE) "বিজ্ঞান" else "মানবিক"}"
    } else {
        studyClass.label
    }

enum class StudyGroup(val id: String, val label: String, val banglaLabel: String, val subtitle: String) {
    SCIENCE("Science", "Science", "বিজ্ঞান (Science)", "Physics, Chemistry, Biology, Higher Math & ICT"),
    HUMANITIES("Humanities", "Humanities", "মানবিক (Humanities)", "Civics, Economics, History, Logic, Sociology & GK");

    companion object {
        fun fromId(raw: String?): StudyGroup? =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) }
    }
}

enum class SubjectCategory(val title: String) {
    COMPULSORY("আবশ্যিক বিষয়সমূহ"),
    GROUP_SCIENCE("বিভাগীয় (বিজ্ঞান) বিষয়সমূহ"),
    GROUP_HUMANITIES("বিভাগীয় (মানবিক) বিষয়সমূহ"),
    ELECTIVE_SCIENCE("নৈর্বাচনিক ও ঐচ্ছিক (৪র্থ) বিষয়সমূহ"),
    GROUP_ELECTIVE_HUMANITIES("বিভাগীয় ও ঐচ্ছিক বিষয়সমূহ"),
    OPTIONAL("ঐচ্ছিক (৪র্থ) বিষয়সমূহ"),
    GENERAL_KNOWLEDGE("সাধারণ জ্ঞান"),
    BCS_PRELIM("বিসিএস প্রিলিমিনারি বিষয়সমূহ"),
}

enum class Difficulty(val label: String, val banglaLabel: String) {
    EASY("Easy", "সহজ"),
    MEDIUM("Medium", "মাঝারি"),
    HARD("Hard", "কঠিন");

    companion object {
        fun safeValueOf(raw: String?): Difficulty =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MEDIUM
    }
}

data class SubjectInfo(
    val id: String,
    val name: String,
    val subtitle: String,
    val accentColor: Color,
    val badgeLabel: String,
    val category: SubjectCategory = SubjectCategory.COMPULSORY,
    val isEnglishMedium: Boolean = false,
)

object CommunityConfig {
    const val APPROVED_QUESTION_XP_REWARD: Long = XpRules.QUESTION_ADDED_XP
    const val QUIZ_CREATOR_MILESTONE: Long = 100L
    const val BADGE_QUIZ_CREATOR: String = "Quiz Creator"
}

data class McqQuestion(
    val id: String,
    val subjectId: String,
    val topic: String,
    val difficulty: Difficulty,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
    val targetClasses: Set<StudyClass> = setOf(StudyClass.SSC, StudyClass.HSC, StudyClass.ADMISSION),
    val targetGroups: Set<StudyGroup> = setOf(StudyGroup.SCIENCE, StudyGroup.HUMANITIES),
    val isCloudSynced: Boolean = false,
    val createdByUserId: String? = null,
    val authorName: String? = null,
    val cloudStatus: String? = null,
    val rejectionReason: String? = null,
    val xpAwarded: Boolean = false,
    /** Curriculum chapter id (see com.example.curriculum.Curriculum); null = not tagged to a chapter. */
    val chapterId: String? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreQuestion(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val status: String = "published",
    val subjectId: String = "",
    val topic: String = "General",
    val difficulty: String = "MEDIUM",
    val question: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Long = 0L,
    val explanation: String = "",
    val targetClasses: List<String> = listOf("SSC", "HSC", "Admission"),
    val targetGroups: List<String> = listOf("Science", "Humanities"),
    val rejectionReason: String = "",
    val xpAwarded: Boolean = false,
    /** Optional curriculum chapter id; absent on questions written before chapters existed. */
    val chapterId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toMcqQuestionOrNull(): McqQuestion? {
        if (id.isBlank() || subjectId.isBlank() || question.isBlank() || options.size != 4) {
            return null
        }
        val classes = targetClasses.mapNotNull { StudyClass.fromId(it) }.toSet()
            .ifEmpty { StudyClass.entries.toSet() }
        val groups = targetGroups.mapNotNull { StudyGroup.fromId(it) }.toSet()
            .ifEmpty { StudyGroup.entries.toSet() }
        return McqQuestion(
            id = id,
            subjectId = subjectId,
            topic = topic.ifBlank { "General" },
            difficulty = Difficulty.safeValueOf(difficulty),
            question = question,
            options = options,
            correctIndex = correctIndex.toInt().coerceIn(0, 3),
            explanation = explanation,
            targetClasses = classes,
            targetGroups = groups,
            isCloudSynced = true,
            createdByUserId = userId.ifBlank { null },
            authorName = authorName.ifBlank { null },
            cloudStatus = status.ifBlank { "published" },
            rejectionReason = rejectionReason.ifBlank { null },
            xpAwarded = xpAwarded,
            chapterId = chapterId.ifBlank { null },
        )
    }
}

data class MockExamTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val subjectId: String,
    val questionCount: Int,
    val durationMinutes: Int,
    val negativeMarking: Boolean,
    val tag: String,
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val displayName: String = "Student",
    val dailyGoal: Long = 20L,
    val xp: Long = 0L,
    /** Leftover quarter-XP (0..3) on top of [xp]; see [XpRules]. */
    val xpFrac: Long = 0L,
    val totalAnswered: Long = 0L,
    val totalCorrect: Long = 0L,
    val streakDays: Long = 1L,
    val lastStudyDate: String? = null,
    val selectedClass: String? = null,
    val selectedGroup: String? = null,
    val approvedQuestionsCount: Long = 0L,
    val questionsAddedCount: Long = 0L,
    val badges: List<String> = emptyList(),
    val avatarId: String? = null,
    /** School / college / coaching the student studies at (optional, shown on their profile). */
    val institution: String? = null,
    /** Ranking season ("yyyy-MM") the stored [xp] belongs to; null on accounts from before monthly seasons. */
    val xpMonth: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

/** True for the Quiz Creator badge: awarded flag or 100+ approved questions. */
fun UserProfile.hasQuizCreatorBadge(): Boolean =
    CommunityConfig.BADGE_QUIZ_CREATOR in badges || approvedQuestionsCount >= CommunityConfig.QUIZ_CREATOR_MILESTONE

/** "12.25"-style XP text for this profile. */
fun UserProfile.xpLabel(): String = XpRules.format(xp, xpFrac.toInt())

@Keep
@IgnoreExtraProperties
data class SubjectProgress(
    val subjectId: String = "",
    val answered: Long = 0L,
    val correct: Long = 0L,
    val xp: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MockAttempt(
    @DocumentId val id: String = "",
    val examId: String = "",
    val examTitle: String = "",
    val subjectId: String = "",
    val totalQuestions: Long = 0L,
    val correctCount: Long = 0L,
    val wrongCount: Long = 0L,
    val skippedCount: Long = 0L,
    val score: Double = 0.0,
    val maxScore: Double = 0.0,
    val negativeMarking: Boolean = false,
    val durationSeconds: Long = 0L,
    val accuracyPercent: Long = 0L,
    val questionIds: List<String> = emptyList(),
    val selectedOptions: List<Long> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class QuestionBookmark(
    val questionId: String = "",
    val subjectId: String = "",
    val bookmarked: Boolean = false,
    val missed: Boolean = false,
    val wrongCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class LeaderboardEntry(
    val rank: Int,
    val userId: String,
    val displayName: String,
    val xp: Long,
    val approvedQuestionsCount: Long,
    val totalAnswered: Long,
    val streakDays: Long,
    val badges: List<String>,
    val selectedClass: String?,
    val selectedGroup: String?,
    val createdAtMillis: Long,
    val isCurrentUser: Boolean,
    val avatarId: String? = null,
    val totalCorrect: Long = 0L,
    val institution: String? = null,
)

/** Quiz Creator badge for a leaderboard row: awarded flag or 100+ approved questions. */
fun LeaderboardEntry.isQuizCreator(): Boolean =
    CommunityConfig.BADGE_QUIZ_CREATOR in badges || approvedQuestionsCount >= CommunityConfig.QUIZ_CREATOR_MILESTONE

data class LeaderboardData(
    val entries: List<LeaderboardEntry>,
    val currentUserEntry: LeaderboardEntry?,
    val isRankBeyondLimit: Boolean,
)

object LeaderboardSorter {
    /**
     * Ranks [profiles] by the XP they have in the *current* ranking season. A profile whose stored XP
     * still belongs to an earlier month (its owner has not opened the app yet this month) is shown
     * with the carried-over 25 % — exactly what its owner will start with.
     */
    fun rankProfiles(
        profiles: List<UserProfile>,
        currentUserId: String,
        currentMonthKey: String = MonthlyRanking.monthKey(),
    ): List<LeaderboardEntry> {
        fun seasonXp(p: UserProfile): Long =
            MonthlyRanking.effectiveXp(p.xp, p.xpMonth, currentMonthKey)

        val sorted = profiles
            .filter { it.userId.isNotBlank() }
            .distinctBy { it.userId }
            .sortedWith(
                compareByDescending<UserProfile> { seasonXp(it) }
                    .thenByDescending { it.approvedQuestionsCount }
                    .thenBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                    .thenBy { it.displayName.lowercase() }
                    .thenBy { it.userId }
            )

        return sorted.mapIndexed { idx, p ->
            LeaderboardEntry(
                rank = idx + 1,
                userId = p.userId,
                displayName = p.displayName.ifBlank { "Student" },
                xp = seasonXp(p),
                approvedQuestionsCount = p.approvedQuestionsCount.coerceAtLeast(0L),
                totalAnswered = p.totalAnswered.coerceAtLeast(0L),
                streakDays = p.streakDays.coerceAtLeast(0L),
                badges = p.badges,
                selectedClass = p.selectedClass,
                selectedGroup = p.selectedGroup,
                createdAtMillis = p.createdAt?.toDate()?.time ?: Long.MAX_VALUE,
                isCurrentUser = p.userId == currentUserId,
                avatarId = p.avatarId,
                totalCorrect = p.totalCorrect.coerceAtLeast(0L),
                institution = p.institution?.takeIf { it.isNotBlank() },
            )
        }
    }
}

data class AppUpdate(
    val id: String,
    val title: String,
    val body: String,
    val authorName: String,
    val createdAtMillis: Long,
)
