package com.example.model

/**
 * The "group / category" choices on the Knowledge Run setup screen. A category is just a (class, group) pair the
 * existing question bank already understands - choosing one here does NOT change the student's own class / group.
 * [GENERAL_KNOWLEDGE] pulls the General Knowledge questions of every track (HSC / Admission "gk" and the BCS
 * affairs / geography subjects).
 */
enum class RunCategory(
    val id: String,
    val label: String,
    val studyClass: StudyClass,
    val studyGroup: StudyGroup,
    val isGeneralKnowledge: Boolean = false,
) {
    SSC_SCIENCE("ssc_science", "SSC বিজ্ঞান", StudyClass.SSC, StudyGroup.SCIENCE),
    SSC_ARTS("ssc_arts", "SSC মানবিক (Arts)", StudyClass.SSC, StudyGroup.HUMANITIES),
    HSC_SCIENCE("hsc_science", "HSC বিজ্ঞান", StudyClass.HSC, StudyGroup.SCIENCE),
    HSC_ARTS("hsc_arts", "HSC মানবিক (Arts)", StudyClass.HSC, StudyGroup.HUMANITIES),
    ADMISSION_SCIENCE("adm_science", "ভর্তি বিজ্ঞান", StudyClass.ADMISSION, StudyGroup.SCIENCE),
    ADMISSION_ARTS("adm_arts", "ভর্তি মানবিক", StudyClass.ADMISSION, StudyGroup.HUMANITIES),
    BCS("bcs", "BCS", StudyClass.BCS, StudyGroup.SCIENCE),
    GENERAL_KNOWLEDGE("gk", "সাধারণ জ্ঞান (GK)", StudyClass.HSC, StudyGroup.HUMANITIES, isGeneralKnowledge = true);

    companion object {
        /** The category that matches the student's own class / group (the default selection). */
        fun forSelection(studyClass: StudyClass, studyGroup: StudyGroup): RunCategory =
            entries.firstOrNull {
                !it.isGeneralKnowledge && it.studyClass == studyClass &&
                    (!studyClass.usesGroups || it.studyGroup == studyGroup)
            } ?: HSC_SCIENCE

        fun fromId(id: String?): RunCategory? = entries.firstOrNull { it.id == id }

        /** BCS subjects that count as General Knowledge for the GK category. */
        val bcsGkSubjectIds: List<String> = listOf("bcs_bd_affairs", "bcs_intl_affairs", "bcs_geo_env")
    }
}
