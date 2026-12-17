package com.example.data

/**
 * Curriculum chapter for each built-in question (question id -> chapter id from curriculum/subs.json).
 *
 * Only questions that clearly belong to one chapter are listed; general-knowledge style ones (e.g. "when did
 * Gitanjali win the Nobel prize?") are deliberately left untagged and stay reachable through "সব অধ্যায়" /
 * the "অধ্যায় নির্ধারিত নেই" row. Subjects that are not in the curriculum have no entries.
 */
internal val builtInChapterTags: Map<String, String> = mapOf(
    // বাংলা
    "ban_01" to "b2_g_shobdo_gothon",   // সন্ধি
    "ban_03" to "b2_g_shobdo_gothon",   // সমাস
    "ban_04" to "b1_p_bidrohi",         // ‘বিদ্রোহী’ কবিতা
    "ban_05" to "b2_g_banan",           // বানান
    // English
    "eng_01" to "e2_verbs",             // subject-verb agreement
    "eng_02" to "e2_synonym_antonym",
    "eng_03" to "e2_prepositions",
    "eng_04" to "e2_verbs",             // conditionals (right form of verb)
    "eng_05" to "e2_connectors",        // correlatives
    // ICT
    "ict_01" to "ict_c3",               // সংখ্যা পদ্ধতি
    "ict_02" to "ict_c3",               // সার্বজনীন গেট
    "ict_03" to "ict_c4",               // HTML
    "ict_04" to "ict_c6",               // ডেটাবেজ
    "ict_05" to "ict_c2",               // DNS / নেটওয়ার্ক
    // পদার্থবিজ্ঞান
    "phy_01" to "p1_c3",
    "phy_02" to "p1_c5",
    "phy_03" to "p2_c3",
    "phy_04" to "p2_c1",
    "phy_05" to "p2_c8",
    // রসায়ন
    "chem_01" to "ch1_c2",
    "chem_02" to "ch2_c3",
    "chem_03" to "ch1_c3",
    "chem_04" to "ch1_c3",
    "chem_05" to "ch1_c4",
    // জীববিজ্ঞান
    "bio_01" to "b_bot_c1",
    "bio_02" to "b_zoo_c11",
    "bio_03" to "b_zoo_c4",
    "bio_04" to "b_bot_c2",
    "bio_05" to "b_zoo_c8",
    // উচ্চতর গণিত
    "hmath_01" to "hm1_c9",
    "hmath_02" to "hm1_c1",
    "hmath_03" to "hm1_c10",
    "hmath_04" to "hm1_c9",
    "hmath_05" to "hm1_c5",
    // ইতিহাস
    "his_01" to "h1_c4",
    "his_02" to "h2_c1",
    "his_03" to "h2_c4",
    "his_05" to "h2_c5",
    // সমাজবিজ্ঞান
    "soc_01" to "s1_c1",
    "soc_02" to "s1_c4",
    "soc_03" to "s1_c5",
    "soc_04" to "s1_c6",
    "soc_05" to "s1_c8",
    // মনোবিজ্ঞান
    "psy_01" to "ps1_c1",
    "psy_02" to "ps1_c5",
    "psy_03" to "ps1_c7",
    "psy_04" to "ps1_c5",
    "psy_05" to "ps1_c4",
    // পৌরনীতি ও সুশাসন
    "civ_gov_01" to "c1_c2",
    "civ_gov_02" to "c1_c1",
    "civ_gov_03" to "c1_c6",
    "civ_gov_04" to "c1_c2",
    "civ_gov_05" to "c2_c3",
    // GK
    "gk_01" to "gk_bd_culture",
    "gk_02" to "gk_int_orgs",
    "gk_03" to "gk_bd_economy",
    "gk_04" to "gk_int_sci",
    "gk_05" to "gk_bd_geo",
)
