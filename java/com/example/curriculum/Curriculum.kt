package com.example.curriculum

/**
 * The study curriculum: Track -> Subject -> Part (পত্র / ভাগ) -> Chapter.
 *
 * Source of truth is `curriculum/subs.json`; [CurriculumData] is generated from it by
 * `tools/gen_curriculum.py`. Everything in this file is plain Kotlin (no Android / Compose), so it is
 * unit-testable on the JVM.
 *
 * Tracks line up with the app's study classes: track "hsc" = HSC, track "admission" = Admission.
 */
data class CurriculumChapter(
    val id: String,
    val name: String,
    /** Optional sub-heading inside a part, e.g. "গদ্য" / "পদ্য" / "ব্যাকরণ". */
    val group: String? = null,
)

data class CurriculumPart(
    val id: String,
    val name: String,
    val chapters: List<CurriculumChapter>,
)

data class CurriculumSubject(
    val id: String,
    val name: String,
    /** "common" | "humanities" | "science" | "admission_only". */
    val stream: String,
    val parts: List<CurriculumPart>,
) {
    val chapterCount: Int get() = parts.sumOf { it.chapters.size }
}

data class CurriculumTrack(
    val id: String,
    val title: String,
    val subtitle: String,
    val subjectIds: List<String>,
)

object Curriculum {

    /** Value used in a chapter selection for questions that carry no chapter tag (older questions). */
    const val GENERAL_ID: String = "__general__"

    /**
     * Curriculum subject id -> the subject id the rest of the app (and Firestore) already uses.
     * Only differences are listed; every other id is identical on both sides.
     */
    private val appIdByCurriculumId: Map<String, String> = mapOf(
        "civics" to "civics_governance",
    )
    private val curriculumIdByAppId: Map<String, String> =
        appIdByCurriculumId.entries.associate { (cur, app) -> app to cur }

    val tracks: List<CurriculumTrack> get() = CurriculumData.tracks
    val subjects: List<CurriculumSubject> get() = CurriculumData.subjects

    private val subjectById: Map<String, CurriculumSubject> by lazy { subjects.associateBy { it.id } }
    private val chapterIndex: Map<String, ChapterLocation> by lazy {
        buildMap {
            for (s in subjects) for (p in s.parts) for (c in p.chapters) put(c.id, ChapterLocation(s, p, c))
        }
    }

    data class ChapterLocation(
        val subject: CurriculumSubject,
        val part: CurriculumPart,
        val chapter: CurriculumChapter,
    )

    // ------------------------------------------------------------------ tracks

    /** The track for a study-class id ("HSC" / "Admission", case-insensitive); null for e.g. SSC. */
    fun trackFor(studyClassId: String?): CurriculumTrack? =
        tracks.firstOrNull { it.id.equals(studyClassId, ignoreCase = true) }

    fun isTrack(studyClassId: String?): Boolean = trackFor(studyClassId) != null

    // ------------------------------------------------------------------ subjects

    fun subject(curriculumId: String): CurriculumSubject? = subjectById[curriculumId]

    fun appSubjectId(curriculumId: String): String = appIdByCurriculumId[curriculumId] ?: curriculumId

    fun curriculumSubjectId(appSubjectId: String): String = curriculumIdByAppId[appSubjectId] ?: appSubjectId

    /** The curriculum subject behind an app subject id (e.g. "civics_governance" -> civics); null if none. */
    fun subjectForApp(appSubjectId: String): CurriculumSubject? = subject(curriculumSubjectId(appSubjectId))

    /** "বাংলা ১ম পত্র · বাংলা ২য় পত্র" style one-liner used as a subject subtitle. */
    fun partsSubtitle(subject: CurriculumSubject): String =
        if (subject.parts.size <= 1) "${subject.chapterCount}টি অধ্যায়" else subject.parts.joinToString(" · ") { it.name }

    // ------------------------------------------------------------------ chapters

    fun locate(chapterId: String?): ChapterLocation? = chapterId?.let { chapterIndex[it] }

    fun chapter(chapterId: String?): CurriculumChapter? = locate(chapterId)?.chapter

    fun partOf(chapterId: String?): CurriculumPart? = locate(chapterId)?.part

    /** The *app* subject id a chapter belongs to. */
    fun appSubjectIdOfChapter(chapterId: String?): String? = locate(chapterId)?.let { appSubjectId(it.subject.id) }

    fun chapterIdsOf(subject: CurriculumSubject): Set<String> =
        subject.parts.flatMapTo(LinkedHashSet()) { p -> p.chapters.map { it.id } }

    fun chapterIdsOf(part: CurriculumPart): Set<String> = part.chapters.mapTo(LinkedHashSet()) { it.id }

    /** True when [chapterId] exists and belongs to the given app subject. */
    fun isChapterOfAppSubject(chapterId: String?, appSubjectId: String): Boolean =
        appSubjectIdOfChapter(chapterId) == appSubjectId

    // ------------------------------------------------------------------ selections

    /**
     * Does a question tagged [chapterId] belong to a chapter selection?
     *
     * An empty [selected] set means "no filter": every question matches, tagged or not — this is what keeps
     * all pre-existing behaviour intact. Untagged questions only match an explicit selection that contains
     * [GENERAL_ID].
     */
    fun matches(chapterId: String?, selected: Set<String>): Boolean {
        if (selected.isEmpty()) return true
        val key = chapterId?.takeIf { it.isNotBlank() } ?: GENERAL_ID
        return key in selected
    }

    /**
     * Collapses a selection that is equivalent to "everything" into the empty set, so that picking every
     * chapter by hand doesn't silently drop untagged questions. Unknown ids are discarded, and so are ids of
     * other subjects when [appSubjectId] is given.
     */
    fun normalize(appSubjectId: String?, selected: Set<String>): Set<String> {
        if (selected.isEmpty()) return emptySet()
        val subject = appSubjectId?.takeIf { it != "all" }?.let { subjectForApp(it) }
        val cleaned = selected.filterTo(LinkedHashSet()) { id ->
            id == GENERAL_ID || if (subject != null) id in chapterIdsOf(subject) else chapterIndex.containsKey(id)
        }
        if (cleaned.isEmpty()) return emptySet()
        if (subject != null && GENERAL_ID in cleaned && cleaned.containsAll(chapterIdsOf(subject))) return emptySet()
        return cleaned
    }

    /** Stable short key of a selection (order independent); "" for the empty selection. */
    fun selectionKey(selected: Set<String>): String {
        if (selected.isEmpty()) return ""
        val h = selected.sorted().joinToString("|").hashCode()
        return Integer.toHexString(h)
    }

    /** Round-trips a selection through a plain String (for rememberSaveable / SharedPreferences). */
    fun encode(selected: Set<String>): String = selected.sorted().joinToString(",")

    fun decode(raw: String?): Set<String> =
        raw.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.toCollection(LinkedHashSet())

    /** Human label for a selection, e.g. "সব অধ্যায়", "অপরিচিতা", "৩টি অধ্যায়". */
    fun describe(selected: Set<String>): String {
        if (selected.isEmpty()) return "সব অধ্যায়"
        val named = selected.filter { it != GENERAL_ID }
        val hasGeneral = GENERAL_ID in selected
        if (named.size == 1 && !hasGeneral) {
            chapter(named.first())?.let { return it.name }
        }
        val n = selected.size
        return "${toBn(n)}টি অধ্যায়"
    }

    fun toBn(n: Int): String = n.toString().map { ch -> if (ch in '0'..'9') '০' + (ch - '0') else ch }.joinToString("")
}
