package com.example.data

import androidx.compose.ui.graphics.Color
import com.example.model.McqQuestion
import com.example.model.MockExamTemplate
import com.example.model.StudyClass
import com.example.model.StudyGroup
import com.example.model.SubjectCategory
import com.example.model.SubjectInfo

object QuestionBank {

    val allQuestions: List<McqQuestion> = coreAndScienceQuestions + humanitiesElectiveAndGkQuestions

    private val subjectCatalog: Map<String, SubjectInfo> = mapOf(
        "bangla" to SubjectInfo(
            "bangla", "বাংলা (১ম ও ২য় পত্র)", "গদ্য, পদ্য, ব্যাকরণ ও নির্মিতি",
            Color(0xFFD91E2A), "বাংলা", SubjectCategory.COMPULSORY
        ),
        "english" to SubjectInfo(
            "english", "ইংরেজি (১ম ও ২য় পত্র)", "Grammar, Vocab & Usage (English)",
            Color(0xFF0891B2), "ENG", SubjectCategory.COMPULSORY, isEnglishMedium = true
        ),
        "math" to SubjectInfo(
            "math", "গণিত", "বীজগণিত, জ্যামিতি ও ত্রিকোণমিতি",
            Color(0xFF2563EB), "গণিত", SubjectCategory.COMPULSORY
        ),
        "ict" to SubjectInfo(
            "ict", "তথ্য ও যোগাযোগ প্রযুক্তি (ICT)", "সংখ্যা পদ্ধতি, লজিক গেট ও নেটওয়ার্ক",
            Color(0xFF7C3AED), "ICT", SubjectCategory.COMPULSORY
        ),
        "religion" to SubjectInfo(
            "religion", "ধর্ম ও নৈতিক শিক্ষা", "নৈতিক মূল্যবোধ, আখলাক ও সম্প্রীতি",
            Color(0xFF0D9488), "ধর্ম", SubjectCategory.COMPULSORY
        ),
        "bgs" to SubjectInfo(
            "bgs", "বাংলাদেশ ও বিশ্বপরিচয়", "মুক্তিযুদ্ধ, সংবিধান ও অর্থনীতি",
            Color(0xFF16A34A), "বাবিপ্র", SubjectCategory.GROUP_SCIENCE
        ),
        "physics" to SubjectInfo(
            "physics", "পদার্থবিজ্ঞান", "গতি, চলতড়িৎ, তাপগতিবিদ্যা ও আধুনিক পদার্থ",
            Color(0xFF2563EB), "পদার্থ", SubjectCategory.GROUP_SCIENCE
        ),
        "chemistry" to SubjectInfo(
            "chemistry", "রসায়ন", "পরমাণু, বন্ধন, অম্ল-ক্ষার ও সাম্যাবস্থা",
            Color(0xFF9333EA), "রসায়ন", SubjectCategory.GROUP_SCIENCE
        ),
        "biology" to SubjectInfo(
            "biology", "জীববিজ্ঞান", "কোষবিদ্যা, জিনতত্ত্ব ও শারীরতত্ত্ব",
            Color(0xFF16A34A), "জীব", SubjectCategory.GROUP_SCIENCE
        ),
        "higher_math" to SubjectInfo(
            "higher_math", "উচ্চতর গণিত", "ক্যালকুলাস, ম্যাট্রিক্স ও বিন্যাস",
            Color(0xFFE11D48), "উ.গণিত", SubjectCategory.GROUP_SCIENCE
        ),
        "general_science" to SubjectInfo(
            "general_science", "সাধারণ বিজ্ঞান", "পুষ্টি, রক্ত, বিদ্যুৎ ও পরিবেশ",
            Color(0xFF0284C7), "বিজ্ঞান", SubjectCategory.GROUP_HUMANITIES
        ),
        "bd_history_civ" to SubjectInfo(
            "bd_history_civ", "বাংলাদেশের ইতিহাস ও বিশ্বসভ্যতা", "প্রাচীন বাংলা, সুলতানি আমল ও মুক্তিযুদ্ধ",
            Color(0xFFB45309), "ইতিহাস", SubjectCategory.GROUP_HUMANITIES
        ),
        "geography_env" to SubjectInfo(
            "geography_env", "ভূগোল ও পরিবেশ", "সৌরজগৎ, নদ-নদী ও জলবায়ু",
            Color(0xFF059669), "ভূগোল", SubjectCategory.GROUP_HUMANITIES
        ),
        "civics_citizenship" to SubjectInfo(
            "civics_citizenship", "পৌরনীতি ও নাগরিকতা", "রাষ্ট্র, সার্বভৌমত্ব ও স্থানীয় সরকার",
            Color(0xFF4F46E5), "পৌর", SubjectCategory.GROUP_HUMANITIES
        ),
        "economics" to SubjectInfo(
            "economics", "অর্থনীতি", "চাহিদা, জোগান, উৎপাদন ও জাতীয় আয়",
            Color(0xFF0D9488), "অর্থ", SubjectCategory.GROUP_HUMANITIES
        ),
        "agriculture" to SubjectInfo(
            "agriculture", "কৃষিশিক্ষা", "মৃত্তিকা, ফসল, মৎস্য ও মৌসুম",
            Color(0xFF15803D), "কৃষি", SubjectCategory.OPTIONAL
        ),
        "home_science" to SubjectInfo(
            "home_science", "গার্হস্থ্য বিজ্ঞান", "পুষ্টি, শিশু বিকাশ ও গৃহ ব্যবস্থাপনা",
            Color(0xFFDB2777), "গার্হস্থ্য", SubjectCategory.OPTIONAL
        ),
        "statistics" to SubjectInfo(
            "statistics", "পরিসংখ্যান", "গড়, বিস্তার, সম্ভাবনা ও সংশ্লেষ",
            Color(0xFF0284C7), "পরিসং.", SubjectCategory.ELECTIVE_SCIENCE
        ),
        "psychology" to SubjectInfo(
            "psychology", "মনোবিজ্ঞান", "শিক্ষণ, বুদ্ধি, স্মৃতি ও প্রত্যক্ষণ",
            Color(0xFF9333EA), "মনো.", SubjectCategory.ELECTIVE_SCIENCE
        ),
        "gk" to SubjectInfo(
            "gk", "সাধারণ জ্ঞান (General Knowledge / GK)", "বাংলাদেশ, আন্তর্জাতিক ও সাম্প্রতিক বিশ্ব",
            Color(0xFFD97706), "GK", SubjectCategory.GENERAL_KNOWLEDGE
        ),
        "civics_governance" to SubjectInfo(
            "civics_governance", "পৌরনীতি ও সুশাসন", "সুশাসন, সংবিধান ও তথ্য অধিকার",
            Color(0xFF4F46E5), "পৌর", SubjectCategory.GROUP_ELECTIVE_HUMANITIES
        ),
        "logic" to SubjectInfo(
            "logic", "যুক্তিবিদ্যা", "যুক্তিবাক্য, আরোহ-অবরোহ ও সহানুমান",
            Color(0xFF7C3AED), "যুক্তি", SubjectCategory.GROUP_ELECTIVE_HUMANITIES
        ),
        "sociology" to SubjectInfo(
            "sociology", "সমাজবিজ্ঞান", "সংস্কৃতি, সামাজিকীকরণ ও স্তরবিন্যাস",
            Color(0xFF0891B2), "সমাজ", SubjectCategory.GROUP_ELECTIVE_HUMANITIES
        ),
        "social_work" to SubjectInfo(
            "social_work", "সমাজকর্ম", "পদ্ধতি, সমাজকল্যাণ ও উন্নয়ন",
            Color(0xFF059669), "স.কর্ম", SubjectCategory.GROUP_ELECTIVE_HUMANITIES
        ),
        "history" to SubjectInfo(
            "history", "ইতিহাস", "পলাশী, বঙ্গভঙ্গ, ৬-দফা ও মুক্তিযুদ্ধ",
            Color(0xFFB45309), "ইতিহাস", SubjectCategory.GROUP_ELECTIVE_HUMANITIES
        ),
        "islamic_history" to SubjectInfo(
            "islamic_history", "ইসলামের ইতিহাস ও সংস্কৃতি", "খিলাফত, বাইতুল হিকমাহ ও মুঘল যুগ",
            Color(0xFF15803D), "ই.ইতিহাস", SubjectCategory.GROUP_ELECTIVE_HUMANITIES
        ),
        "geography" to SubjectInfo(
            "geography", "ভূগোল", "অক্ষাংশ, ব-দ্বীপ, বায়ুমণ্ডল ও মানচিত্র",
            Color(0xFF0D9488), "ভূগোল", SubjectCategory.GROUP_ELECTIVE_HUMANITIES
        ),
        "islamic_studies" to SubjectInfo(
            "islamic_studies", "ইসলাম শিক্ষা", "কুরআন, হাদিস, ফিকহ ও আকাইদ",
            Color(0xFF16A34A), "ইসলাম", SubjectCategory.GROUP_ELECTIVE_HUMANITIES
        ),
    )

    fun subjectsFor(studyClass: StudyClass, studyGroup: StudyGroup): List<SubjectInfo> {
        fun item(
            id: String,
            category: SubjectCategory,
            overrideName: String? = null,
        ): SubjectInfo {
            val base = subjectCatalog.getValue(id)
            return base.copy(
                name = overrideName ?: base.name,
                category = category,
            )
        }

        return when {
            studyClass == StudyClass.SSC && studyGroup == StudyGroup.SCIENCE -> listOf(
                item("bangla", SubjectCategory.COMPULSORY),
                item("english", SubjectCategory.COMPULSORY),
                item("math", SubjectCategory.COMPULSORY),
                item("ict", SubjectCategory.COMPULSORY),
                item("religion", SubjectCategory.COMPULSORY),
                item("bgs", SubjectCategory.GROUP_SCIENCE),
                item("physics", SubjectCategory.GROUP_SCIENCE, "পদার্থবিজ্ঞান"),
                item("chemistry", SubjectCategory.GROUP_SCIENCE, "রসায়ন"),
                item("biology", SubjectCategory.GROUP_SCIENCE, "জীববিজ্ঞান"),
                item("higher_math", SubjectCategory.GROUP_SCIENCE, "উচ্চতর গণিত"),
            )

            studyClass == StudyClass.SSC && studyGroup == StudyGroup.HUMANITIES -> listOf(
                item("bangla", SubjectCategory.COMPULSORY),
                item("english", SubjectCategory.COMPULSORY),
                item("math", SubjectCategory.COMPULSORY),
                item("ict", SubjectCategory.COMPULSORY),
                item("religion", SubjectCategory.COMPULSORY),
                item("general_science", SubjectCategory.GROUP_HUMANITIES),
                item("bd_history_civ", SubjectCategory.GROUP_HUMANITIES),
                item("geography_env", SubjectCategory.GROUP_HUMANITIES),
                item("civics_citizenship", SubjectCategory.GROUP_HUMANITIES),
                item("economics", SubjectCategory.GROUP_HUMANITIES),
                item("agriculture", SubjectCategory.OPTIONAL, "কৃষিশিক্ষা"),
                item("home_science", SubjectCategory.OPTIONAL, "গার্হস্থ্য বিজ্ঞান"),
            )

            studyGroup == StudyGroup.SCIENCE -> listOf( // HSC + Science & Admission + Science
                item("bangla", SubjectCategory.COMPULSORY),
                item("english", SubjectCategory.COMPULSORY),
                item("ict", SubjectCategory.COMPULSORY),
                item("physics", SubjectCategory.GROUP_SCIENCE, "পদার্থবিজ্ঞান (১ম ও ২য় পত্র)"),
                item("chemistry", SubjectCategory.GROUP_SCIENCE, "রসায়ন (১ম ও ২য় পত্র)"),
                item("higher_math", SubjectCategory.ELECTIVE_SCIENCE, "উচ্চতর গণিত (১ম ও ২য় পত্র)"),
                item("biology", SubjectCategory.ELECTIVE_SCIENCE, "জীববিজ্ঞান (১ম ও ২য় পত্র)"),
                item("statistics", SubjectCategory.ELECTIVE_SCIENCE, "পরিসংখ্যান (১ম ও ২য় পত্র)"),
                item("psychology", SubjectCategory.ELECTIVE_SCIENCE, "মনোবিজ্ঞান (১ম ও ২য় পত্র)"),
                item("agriculture", SubjectCategory.ELECTIVE_SCIENCE, "কৃষিশিক্ষা (১ম ও ২য় পত্র)"),
                item("gk", SubjectCategory.GENERAL_KNOWLEDGE),
            )

            else -> listOf( // HSC + Humanities & Admission + Humanities
                item("bangla", SubjectCategory.COMPULSORY),
                item("english", SubjectCategory.COMPULSORY),
                item("ict", SubjectCategory.COMPULSORY),
                item("civics_governance", SubjectCategory.GROUP_ELECTIVE_HUMANITIES),
                item("economics", SubjectCategory.GROUP_ELECTIVE_HUMANITIES),
                item("logic", SubjectCategory.GROUP_ELECTIVE_HUMANITIES),
                item("sociology", SubjectCategory.GROUP_ELECTIVE_HUMANITIES),
                item("social_work", SubjectCategory.GROUP_ELECTIVE_HUMANITIES),
                item("history", SubjectCategory.GROUP_ELECTIVE_HUMANITIES),
                item("islamic_history", SubjectCategory.GROUP_ELECTIVE_HUMANITIES),
                item("geography", SubjectCategory.GROUP_ELECTIVE_HUMANITIES),
                item("psychology", SubjectCategory.GROUP_ELECTIVE_HUMANITIES, "মনোবিজ্ঞান"),
                item("islamic_studies", SubjectCategory.GROUP_ELECTIVE_HUMANITIES),
                item("statistics", SubjectCategory.GROUP_ELECTIVE_HUMANITIES, "পরিসংখ্যান"),
                item("agriculture", SubjectCategory.GROUP_ELECTIVE_HUMANITIES, "কৃষিশিক্ষা"),
                item("home_science", SubjectCategory.GROUP_ELECTIVE_HUMANITIES, "গার্হস্থ্য বিজ্ঞান"),
                item("gk", SubjectCategory.GENERAL_KNOWLEDGE),
            )
        }
    }

    fun subjectById(
        id: String,
        studyClass: StudyClass = StudyClass.HSC,
        studyGroup: StudyGroup = StudyGroup.SCIENCE,
    ): SubjectInfo {
        return subjectsFor(studyClass, studyGroup).firstOrNull { it.id == id }
            ?: subjectCatalog[id]
            ?: SubjectInfo("all", "সকল বিষয়", "মিশ্র পূর্ণাঙ্গ সিলেবাস", Color(0xFFD91E2A), "ALL")
    }

    fun questionsForSubject(
        subjectId: String,
        studyClass: StudyClass,
        studyGroup: StudyGroup,
        pool: List<McqQuestion> = allQuestions,
    ): List<McqQuestion> {
        val allowedIds = subjectsFor(studyClass, studyGroup).map { it.id }.toSet()
        val classFiltered = pool.filter { q ->
            q.subjectId in allowedIds &&
                studyClass in q.targetClasses &&
                studyGroup in q.targetGroups
        }
        return if (subjectId == "all") {
            classFiltered
        } else {
            classFiltered.filter { it.subjectId == subjectId }
        }
    }

    fun buildMockQuestions(
        subjectId: String,
        count: Int,
        studyClass: StudyClass,
        studyGroup: StudyGroup,
        pool: List<McqQuestion> = allQuestions,
    ): List<McqQuestion> {
        val filtered = questionsForSubject(subjectId, studyClass, studyGroup, pool)
        return filtered.shuffled().take(count.coerceIn(1, filtered.size.coerceAtLeast(1)))
    }

    fun mergeWithCloudQuestions(cloudQuestions: List<McqQuestion>): List<McqQuestion> {
        if (cloudQuestions.isEmpty()) return allQuestions
        val cloudById = cloudQuestions.associateBy { it.id }
        val builtInIds = allQuestions.map { it.id }.toSet()
        val newCloudQuestions = cloudQuestions.filter { it.id !in builtInIds }
        val mergedBuiltIn = allQuestions.map { local -> cloudById[local.id] ?: local }
        return newCloudQuestions + mergedBuiltIn
    }

    fun mockTemplatesFor(studyClass: StudyClass, studyGroup: StudyGroup): List<MockExamTemplate> {
        val prefix = "${studyClass.label} · ${studyGroup.label}"
        val templates = mutableListOf(
            MockExamTemplate(
                id = "full_model_${studyClass.id.lowercase()}_${studyGroup.id.lowercase()}",
                title = "${studyClass.label} ${if (studyGroup == StudyGroup.SCIENCE) "বিজ্ঞান" else "মানবিক"} মেগা মডেল টেস্ট",
                subtitle = "$prefix পূর্ণাঙ্গ সিলেবাসের সমন্বিত পরীক্ষা",
                subjectId = "all",
                questionCount = 20,
                durationMinutes = 15,
                negativeMarking = studyClass == StudyClass.ADMISSION || studyClass == StudyClass.HSC,
                tag = "Full Model",
            ),
            MockExamTemplate(
                id = "bangla_english_ict_${studyClass.id.lowercase()}",
                title = "বাংলা ও ICT স্পেশাল কুইজ",
                subtitle = "আবশ্যিক বাংলা ব্যাকরণ, সাহিত্য ও তথ্যপ্রযুক্তি",
                subjectId = "bangla",
                questionCount = 5,
                durationMinutes = 5,
                negativeMarking = false,
                tag = "Compulsory",
            ),
            MockExamTemplate(
                id = "english_precision_${studyClass.id.lowercase()}",
                title = "English Grammar & Vocab Test",
                subtitle = "1st & 2nd Paper core grammar and usage drill",
                subjectId = "english",
                questionCount = 5,
                durationMinutes = 5,
                negativeMarking = studyClass == StudyClass.ADMISSION,
                tag = "English",
            ),
        )

        if (studyGroup == StudyGroup.SCIENCE) {
            templates.add(
                MockExamTemplate(
                    id = "physics_sprint_${studyClass.id.lowercase()}",
                    title = "পদার্থবিজ্ঞান র‍্যাপিড টেস্ট",
                    subtitle = "গতি, তড়িৎ, তাপগতিবিদ্যা ও আধুনিক পদার্থবিজ্ঞান",
                    subjectId = "physics",
                    questionCount = 5,
                    durationMinutes = 6,
                    negativeMarking = true,
                    tag = "Science",
                )
            )
            templates.add(
                MockExamTemplate(
                    id = "chemistry_bio_${studyClass.id.lowercase()}",
                    title = "রসায়ন মাস্টারি টেস্ট",
                    subtitle = "পরমাণুর গঠন, বন্ধন, অম্ল-ক্ষার ও সাম্যাবস্থা",
                    subjectId = "chemistry",
                    questionCount = 5,
                    durationMinutes = 6,
                    negativeMarking = false,
                    tag = "Science",
                )
            )
        } else {
            templates.add(
                MockExamTemplate(
                    id = "economics_civics_${studyClass.id.lowercase()}",
                    title = "অর্থনীতি ও নাগরিক জ্ঞান টেস্ট",
                    subtitle = "চাহিদা, জোগান, জিডিপি ও রাষ্ট্রবিজ্ঞানের প্রশ্ন",
                    subjectId = "economics",
                    questionCount = 5,
                    durationMinutes = 5,
                    negativeMarking = false,
                    tag = "Humanities",
                )
            )
        }

        if (studyClass == StudyClass.HSC || studyClass == StudyClass.ADMISSION) {
            templates.add(
                MockExamTemplate(
                    id = "gk_admission_${studyClass.id.lowercase()}",
                    title = "সাধারণ জ্ঞান (GK) মডেল টেস্ট",
                    subtitle = "বাংলাদেশ, আন্তর্জাতিক ও সমসাময়িক বিশ্ব",
                    subjectId = "gk",
                    questionCount = 5,
                    durationMinutes = 5,
                    negativeMarking = studyClass == StudyClass.ADMISSION,
                    tag = "GK",
                )
            )
        }

        return templates
    }

    fun questionById(id: String, pool: List<McqQuestion> = allQuestions): McqQuestion? =
        pool.firstOrNull { it.id == id } ?: allQuestions.firstOrNull { it.id == id }
}
