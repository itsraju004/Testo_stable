package com.example.data

import com.example.model.Difficulty
import com.example.model.McqQuestion
import com.example.model.StudyClass

internal val coreAndScienceQuestions: List<McqQuestion> = listOf(
    // বাংলা (১ম ও ২য় পত্র)
    McqQuestion(
        "ban_01", "bangla", "বাংলা ব্যাকরণ", Difficulty.EASY,
        "‘সন্ধি’ শব্দের প্রকৃত অর্থ কী?",
        listOf("মিলন", "বিচ্ছেদ", "সংক্ষেপণ", "বিস্তার"), 0,
        "পাশাপাশি অবস্থিত দুটি ধ্বনির মিলনকে সন্ধি বলে; তাই ‘সন্ধি’ শব্দের অর্থ মিলন।"
    ),
    McqQuestion(
        "ban_02", "bangla", "বাংলা সাহিত্য", Difficulty.MEDIUM,
        "রবীন্দ্রনাথ ঠাকুরের ‘গীতাঞ্জলি’ কাব্যগ্রন্থ কত সালে নোবেল পুরস্কার লাভ করে?",
        listOf("১৯১০", "১৯১২", "১৯১৩", "১৯১৫"), 2,
        "১৯১৩ সালে ইংরেজি ‘Song Offerings’ অনুবাদের জন্য রবীন্দ্রনাথ ঠাকুর সাহিত্যে নোবেল পুরস্কার পান।"
    ),
    McqQuestion(
        "ban_03", "bangla", "সমাস", Difficulty.MEDIUM,
        "‘সিংহাসন’ কোন সমাসের উদাহরণ?",
        listOf("দ্বন্দ্ব সমাস", "মধ্যপদলোপী কর্মধারয়", "বহুব্রীহি সমাস", "তৎপুরুষ সমাস"), 1,
        "‘সিংহ চিহ্নিত আসন = সিংহাসন’—মাঝের ‘চিহ্নিত’ পদ লোপ পাওয়ায় এটি মধ্যপদলোপী কর্মধারয় সমাস।"
    ),
    McqQuestion(
        "ban_04", "bangla", "সাহিত্য", Difficulty.EASY,
        "কাজী নজরুল ইসলামের ‘বিদ্রোহী’ কবিতাটি প্রথম কোন পত্রিকায় প্রকাশিত হয়?",
        listOf("সওগাত", "বিজলী", "মোসলেম ভারত", "সবুজপত্র"), 1,
        "১৯২২ সালের জানুয়ারি মাসে সাপ্তাহিক ‘বিজলী’ পত্রিকায় ‘বিদ্রোহী’ কবিতাটি প্রথম প্রকাশিত হয়।"
    ),
    McqQuestion(
        "ban_05", "bangla", "বানান ও শুদ্ধি", Difficulty.HARD,
        "নিচের কোন বানানটি প্রমিত বাংলা বানান অনুযায়ী শুদ্ধ?",
        listOf("মুমুর্ষু", "মুমূর্ষু", "মূমুর্ষু", "মুমুর্ষূ"), 1,
        "‘মুমূর্ষু’ বানানে প্রথম ‘উ’, মাঝে ‘ঊ’ এবং শেষে ‘উ’ কার বসে।"
    ),

    // ইংরেজি (১ম ও ২য় পত্র) - English questions & options
    McqQuestion(
        "eng_01", "english", "Subject-Verb Agreement", Difficulty.EASY,
        "Choose the grammatically correct sentence:",
        listOf(
            "Neither the teacher nor the students was present.",
            "Neither the teacher nor the students were present.",
            "Neither the teacher or the students were present.",
            "Neither the teacher nor the students is present."
        ), 1,
        "'Neither...nor' থাকলে কাছের subject ('students', plural) অনুযায়ী verb ('were') বসে।"
    ),
    McqQuestion(
        "eng_02", "english", "Vocabulary", Difficulty.EASY,
        "Select the closest synonym for 'METICULOUS':",
        listOf("Careless", "Thorough", "Hasty", "Vague"), 1,
        "'Meticulous' অর্থ অত্যন্ত খুঁতখুঁতে বা যত্নশীল (thorough and precise)।"
    ),
    McqQuestion(
        "eng_03", "english", "Prepositions", Difficulty.MEDIUM,
        "She insisted ___ paying for the entire study group's textbooks.",
        listOf("in", "at", "on", "for"), 2,
        "'Insist' verb-এর পর সর্বদা preposition 'on' এবং তারপর gerund বসে।"
    ),
    McqQuestion(
        "eng_04", "english", "Conditionals", Difficulty.MEDIUM,
        "If he had studied consistently, he ___ the scholarship exam.",
        listOf("will pass", "would pass", "would have passed", "passes"), 2,
        "Third Conditional-এ If + past perfect থাকলে মূল অংশে would have + past participle হয়।"
    ),
    McqQuestion(
        "eng_05", "english", "Correlatives", Difficulty.HARD,
        "Hardly had the bell rung ___ the students handed in their scripts.",
        listOf("than", "when", "then", "until"), 1,
        "'Hardly / Scarcely' এর সাথে 'when' এবং 'No sooner' এর সাথে 'than' বসে।"
    ),

    // গণিত (SSC)
    McqQuestion(
        "math_01", "math", "বীজগণিত", Difficulty.EASY,
        "যদি x + 1/x = 4 হয়, তবে x² + 1/x² এর মান কত?",
        listOf("১২", "১৪", "১৬", "১৮"), 1,
        "x² + 1/x² = (x + 1/x)² - 2 = 4² - 2 = 16 - 2 = ১৪।",
        setOf(StudyClass.SSC)
    ),
    McqQuestion(
        "math_02", "math", "ত্রিকোণমিতি", Difficulty.EASY,
        "sin²30° + cos²30° এর মান নিচের কোনটি?",
        listOf("০", "০.৫", "১", "√৩/২"), 2,
        "মৌলিক ত্রিকোণমিতিক অভেদ অনুযায়ী যেকোনো কোণ θ-এর জন্য sin²θ + cos²θ = ১।",
        setOf(StudyClass.SSC)
    ),
    McqQuestion(
        "math_03", "math", "জ্যামিতি", Difficulty.MEDIUM,
        "একটি সমকোণী ত্রিভুজের সূক্ষ্মকোণদ্বয়ের একটি ৪০° হলে অপরটি কত?",
        listOf("৪০°", "৫০°", "৬০°", "৯০°"), 1,
        "সমকোণী ত্রিভুজের দুটি সূক্ষ্মকোণের সমষ্টি ৯০°; তাই অপরটি ৯০° - ৪০° = ৫০°।",
        setOf(StudyClass.SSC)
    ),
    McqQuestion(
        "math_04", "math", "পরিমিতি", Difficulty.MEDIUM,
        "একটি বৃত্তের ব্যাসার্ধ দ্বিগুণ করা হলে এর ক্ষেত্রফল কত গুণ বৃদ্ধি পায়?",
        listOf("২ গুণ", "৩ গুণ", "৪ গুণ", "৮ গুণ"), 2,
        "বৃত্তের ক্ষেত্রফল πr²; r দ্বিগুণ হলে (2r)² = 4r², অর্থাৎ ক্ষেত্রফল ৪ গুণ হয়।",
        setOf(StudyClass.SSC)
    ),
    McqQuestion(
        "math_05", "math", "পরিসংখ্যান", Difficulty.EASY,
        "৪, ৬, ৮, ১০, ১২ সংখ্যাগুলোর গাণিতিক গড় কত?",
        listOf("৭", "৮", "৯", "১০"), 1,
        "যোগফল ৪০ ÷ ৫ = ৮।" ,
        setOf(StudyClass.SSC)
    ),

    // উচ্চতর গণিত
    McqQuestion(
        "hmath_01", "higher_math", "ক্যালকুলাস", Difficulty.EASY,
        "f(x) = 3x⁴ - 5x + 7 হলে f'(x) কত?",
        listOf("12x³ - 5", "12x⁴ - 5", "3x³ - 5", "12x³ + 7"), 0,
        "পাওয়ার রুল অনুযায়ী d/dx(3x⁴) = 12x³, d/dx(-5x) = -5 এবং ধ্রুবকের অন্তরজ ০।"
    ),
    McqQuestion(
        "hmath_02", "higher_math", "ম্যাট্রিক্স", Difficulty.MEDIUM,
        "[[4, 3], [2, 5]] ম্যাট্রিক্সটির নির্ণায়ক (Determinant) মান কত?",
        listOf("১৪", "২৬", "১০", "-১৪"), 0,
        "নির্ণায়ক = (৪ × ৫) - (৩ × ২) = ২০ - ৬ = ১৪।"
    ),
    McqQuestion(
        "hmath_03", "higher_math", "যোগজীকরণ", Difficulty.MEDIUM,
        "∫₀² 3x² dx এর মান কত?",
        listOf("৪", "৬", "৮", "১২"), 2,
        "3x² এর যোগজ x³; [x³]₀² = 2³ - 0³ = ৮।"
    ),
    McqQuestion(
        "hmath_04", "higher_math", "সীমা", Difficulty.HARD,
        "lim (x → 0) [sin(5x) / x] এর মান কত?",
        listOf("০", "১", "৫", "১/৫"), 2,
        "5 · [sin(5x)/(5x)] আকারে লিখলে lim(u→0) sin(u)/u = 1 হওয়ায় মান ৫।"
    ),
    McqQuestion(
        "hmath_05", "higher_math", "বিন্যাস ও সমাবেশ", Difficulty.HARD,
        "৬ জন শিক্ষার্থী থেকে ৩ জনের একটি কমিটি কত উপায়ে গঠন করা যায়?",
        listOf("১৮", "২০", "১২০", "৩৬"), 1,
        "ক্রম গুরুত্বপূর্ণ নয় বলে C(6,3) = (6×5×4)/(3×2×1) = ২০ উপায়ে।"
    ),

    // তথ্য ও যোগাযোগ প্রযুক্তি (ICT)
    McqQuestion(
        "ict_01", "ict", "সংখ্যা পদ্ধতি", Difficulty.EASY,
        "দশমিক সংখ্যা ২৫-এর বাইনারি (Binary) মান কত?",
        listOf("11001", "10111", "11010", "10011"), 0,
        "২৫ = ১৬ + ৮ + ১ = 1×2⁴ + 1×2³ + 0×2² + 0×2¹ + 1×2⁰ = (11001)₂।"
    ),
    McqQuestion(
        "ict_02", "ict", "লজিক গেট", Difficulty.MEDIUM,
        "কোন দুটি গেটকে ‘সার্বজনীন গেট’ (Universal Gate) বলা হয়?",
        listOf("AND ও OR", "NAND ও NOR", "XOR ও XNOR", "NOT ও AND"), 1,
        "শুধু NAND অথবা শুধু NOR গেট ব্যবহার করে যেকোনো মৌলিক ও যৌগিক গেট তৈরি করা যায়।"
    ),
    McqQuestion(
        "ict_03", "ict", "ওয়েব ডিজাইন ও HTML", Difficulty.EASY,
        "HTML-এ হাইপারলিংক (Hyperlink) তৈরি করতে কোন ট্যাগ ব্যবহৃত হয়?",
        listOf("<link>", "<a>", "<href>", "<nav>"), 1,
        "Anchor ট্যাগ <a> এবং এর href অ্যাট্রিবিউট ব্যবহার করে ওয়েবপেজে লিংক তৈরি করা হয়।"
    ),
    McqQuestion(
        "ict_04", "ict", "ডেটাবেজ", Difficulty.MEDIUM,
        "রিলেশনাল ডেটাবেজে প্রতিটি রেকর্ডকে অদ্বিতীয়ভাবে শনাক্ত করে কোন কী (Key)?",
        listOf("Foreign Key", "Primary Key", "Composite Index", "Candidate View"), 1,
        "Primary Key প্রতিটি সারিকে স্বতন্ত্রভাবে চিহ্নিত করে এবং কখনো NULL হতে পারে না।"
    ),
    McqQuestion(
        "ict_05", "ict", "কম্পিউটার নেটওয়ার্ক", Difficulty.MEDIUM,
        "ডোমেইন নেমকে IP অ্যাড্রেসে রূপান্তর করে কোন প্রোটোকল বা সিস্টেম?",
        listOf("HTTP", "FTP", "DNS", "SMTP"), 2,
        "DNS (Domain Name System) মানুষের পাঠযোগ্য ডোমেইন নেমকে সংখ্যাসূচক IP অ্যাড্রেসে রূপান্তর করে।"
    ),

    // পদার্থবিজ্ঞান
    McqQuestion(
        "phy_01", "physics", "গতিবিদ্যা", Difficulty.EASY,
        "একটি বস্তুকে 20 m/s বেগে খাড়া উপরের দিকে নিক্ষেপ করা হলে সর্বোচ্চ কত উচ্চতায় উঠবে? (g = 10 m/s²)",
        listOf("10 m", "20 m", "40 m", "15 m"), 1,
        "v² = u² - 2gh সূত্রে v = 0 বসিয়ে h = u²/(2g) = 400/20 = 20 m।"
    ),
    McqQuestion(
        "phy_02", "physics", "কাজ ও শক্তি", Difficulty.EASY,
        "কোনো গতিশীল বস্তুর বেগ দ্বিগুণ করলে এর গতিশক্তি (Kinetic Energy) কত গুণ হবে?",
        listOf("২ গুণ", "৩ গুণ", "৪ গুণ", "৮ গুণ"), 2,
        "গতিশক্তি E_k = ½mv²; বেগ v দ্বিগুণ হলে v² চারগুণ হয়, তাই গতিশক্তি ৪ গুণ হবে।"
    ),
    McqQuestion(
        "phy_03", "physics", "চলতড়িৎ", Difficulty.MEDIUM,
        "6 Ω ও 3 Ω মানের দুটি রোধ সমান্তরাল (Parallel) সমবায়ে যুক্ত করলে তুল্য রোধ কত?",
        listOf("9 Ω", "4.5 Ω", "2 Ω", "1.5 Ω"), 2,
        "1/R_p = 1/6 + 1/3 = 3/6 = 1/2, সুতরাং R_p = 2 Ω।"
    ),
    McqQuestion(
        "phy_04", "physics", "তাপগতিবিদ্যা", Difficulty.HARD,
        "একটি কার্নো ইঞ্জিন 600 K ও 300 K তাপমাত্রার মধ্যে কাজ করলে এর সর্বোচ্চ কর্মদক্ষতা কত?",
        listOf("২৫%", "৫০%", "৬৬.৭%", "৭৫%"), 1,
        "কর্মদক্ষতা η = (1 - T₂/T₁) × 100% = (1 - 300/600) × 100% = ৫০%।"
    ),
    McqQuestion(
        "phy_05", "physics", "আধুনিক পদার্থবিজ্ঞান", Difficulty.MEDIUM,
        "আলোক-তড়িৎ ক্রিয়ায় আপতিত আলোর কম্পাঙ্ক বাড়ালে নির্গত ফটো-ইলেকট্রনের কী বৃদ্ধি পায়?",
        listOf("কার্যপেক্ষক", "সর্বোচ্চ গতিশক্তি", "সূচন তরঙ্গদৈর্ঘ্য", "প্ল্যাঙ্কের ধ্রুবক"), 1,
        "আইনস্টাইনের সমীকরণ K_max = hf - φ অনুসারে কম্পাঙ্ক f বাড়লে সর্বোচ্চ গতিশক্তি বাড়ে।"
    ),

    // রসায়ন
    McqQuestion(
        "chem_01", "chemistry", "পরমাণুর গঠন", Difficulty.EASY,
        "পরমাণুর M-শক্তিস্তরে (n = 3) সর্বোচ্চ কতটি ইলেকট্রন থাকতে পারে?",
        listOf("৮টি", "১৮টি", "৩২টি", "১০টি"), 1,
        "যেকোনো প্রধান শক্তিস্তরে সর্বোচ্চ ইলেকট্রন ধারণক্ষমতা 2n²; n = 3 হলে 2×3² = ১৮টি।"
    ),
    McqQuestion(
        "chem_02", "chemistry", "অম্ল ও ক্ষার", Difficulty.EASY,
        "25°C তাপমাত্রায় 0.001 M HCl জলীয় দ্রবণের pH মান কত?",
        listOf("১", "২", "৩", "৪"), 2,
        "সবল এসিড HCl সম্পূর্ণ বিয়োজিত হয়ে [H⁺] = 10⁻³ M দেয়; তাই pH = -log(10⁻³) = ৩।"
    ),
    McqQuestion(
        "chem_03", "chemistry", "রাসায়নিক বন্ধন", Difficulty.MEDIUM,
        "ইথাইন (C₂H₂) অণুতে কার্বন পরমাণুর সংকরায়ণ (Hybridization) কী ধরনের?",
        listOf("sp³", "sp²", "sp", "dsp²"), 2,
        "ইথাইনে প্রতিটি কার্বন দুটি সিগমা ও দুটি পাই বন্ধন গঠন করে, যা সরলরৈখিক sp সংকরায়ণ।"
    ),
    McqQuestion(
        "chem_04", "chemistry", "পর্যায় সারণি", Difficulty.MEDIUM,
        "নিচের কোন মৌলটির তড়িৎ ঋণাত্মকতা (Electronegativity) সর্বাধিক?",
        listOf("অক্সিজেন", "ক্লোরিন", "নাইট্রোজেন", "ফ্লোরিন"), 3,
        "পলিং স্কেলে ফ্লোরিনের তড়িৎ ঋণাত্মকতা সর্বোচ্চ (৩.৯৮)।"
    ),
    McqQuestion(
        "chem_05", "chemistry", "রাসায়নিক সাম্যাবস্থা", Difficulty.HARD,
        "N₂(g) + 3H₂(g) ⇌ 2NH₃(g) বিক্রিয়ায় চাপ বৃদ্ধি করলে সাম্যাবস্থা কোন দিকে সরে যাবে?",
        listOf("বিক্রিয়কের দিকে", "উৎপাদ NH₃-এর দিকে", "কোনো পরিবর্তন হবে না", "শুধু Kc বাড়বে"), 1,
        "লা শাতেলিয়ারের নীতি অনুযায়ী চাপ বাড়ালে কম গ্যাসীয় মোলের দিকে অর্থাৎ NH₃ উৎপাদনের দিকে সাম্য সরে যায়।"
    ),

    // জীববিজ্ঞান
    McqQuestion(
        "bio_01", "biology", "কোষবিদ্যা", Difficulty.EASY,
        "কোষের ‘পাওয়ার হাউস’ বা শক্তিঘর বলা হয় কোন অঙ্গাণুকে?",
        listOf("গলগি বডি", "রাইবোসোম", "মাইটোকন্ড্রিয়া", "লাইসোসোম"), 2,
        "মাইটোকন্ড্রিয়ায় ক্রেবস চক্র ও ইলেকট্রন ট্রান্সপোর্ট চেইনের মাধ্যমে কোষীয় শক্তি ATP উৎপন্ন হয়।"
    ),
    McqQuestion(
        "bio_02", "biology", "জিনতত্ত্ব", Difficulty.EASY,
        "DNA অণুতে অ্যাডেনিন (A) সর্বদা কোন ক্ষারকের সাথে দুটি হাইড্রোজেন বন্ধনে যুক্ত হয়?",
        listOf("সাইটোসিন (C)", "গুয়ানিন (G)", "থাইমিন (T)", "ইউরাসিল (U)"), 2,
        "চারগফের নীতি অনুসারে DNA-তে A-এর পরিপূরক হলো T (আর RNA-তে U)।"
    ),
    McqQuestion(
        "bio_03", "biology", "মানব শারীরতত্ত্ব", Difficulty.MEDIUM,
        "ফুসফুস থেকে অক্সিজেনসমৃদ্ধ রক্ত হৃৎপিণ্ডের বাম অলিন্দে নিয়ে আসে কোন রক্তনালী?",
        listOf("পালমোনারি ধমনী", "পালমোনারি শিরা", "সুপিরিয়র ভেনাক্যাভা", "অ্যাওর্টা"), 1,
        "পালমোনারি শিরা হলো একমাত্র শিরা যা অক্সিজেনযুক্ত রক্ত পরিবহন করে বাম অলিন্দে আনে।"
    ),
    McqQuestion(
        "bio_04", "biology", "কোষ বিভাজন", Difficulty.MEDIUM,
        "মিয়োসিস কোষ বিভাজনের কোন উপদশায় ক্রসিং ওভার (Crossing Over) ঘটে?",
        listOf("প্রোফেজ-১", "মেটাফেজ-১", "অ্যানাফেজ-২", "টেলোফেজ-১"), 0,
        "প্রোফেজ-১ এর প্যাকাইটিন উপদশায় সমসংস্থ ক্রোমোসোমের নন-সিস্টার ক্রোমাটিডের মধ্যে অংশ বিনিময় ঘটে।"
    ),
    McqQuestion(
        "bio_05", "biology", "হরমোন ও গ্রন্থি", Difficulty.MEDIUM,
        "অগ্ন্যাশয়ের বিটা কোষ থেকে নিঃসৃত কোন হরমোন রক্তে গ্লুকোজের মাত্রা কমায়?",
        listOf("গ্লুকাগন", "ইনসুলিন", "অ্যাড্রেনালিন", "থাইরক্সিন"), 1,
        "ইনসুলিন কোষে গ্লুকোজ গ্রহণ ও গ্লাইকোজেন সঞ্চয় বাড়িয়ে রক্তের শর্করা নিয়ন্ত্রণ করে।"
    ),

    // ধর্ম ও নৈতিক শিক্ষা (SSC)
    McqQuestion(
        "rel_01", "religion", "নৈতিকতা ও মূল্যবোধ", Difficulty.EASY,
        "ইসলামের মূল ভিত্তি বা স্তম্ভ কয়টি?",
        listOf("৩টি", "৪টি", "৫টি", "৬টি"), 2,
        "ইসলামের মূল স্তম্ভ ৫টি: কালিমা, সালাত, যাকাত, সাওম ও হজ।",
        setOf(StudyClass.SSC)
    ),
    McqQuestion(
        "rel_02", "religion", "আখলাক", Difficulty.EASY,
        "‘আখলাকে হামিদাহ’ বলতে কী বোঝায়?",
        listOf("নিন্দনীয় চরিত্র", "প্রশংসনীয় চরিত্র", "ব্যক্তিগত মত", "সামাজিক প্রথা"), 1,
        "সততা, আমানতদারিতা, পরোপকার ইত্যাদি উত্তম ও প্রশংসনীয় গুণাবলিকে আখলাকে হামিদাহ বলে।",
        setOf(StudyClass.SSC)
    ),
    McqQuestion(
        "rel_03", "religion", "সামাজিক মূল্যবোধ", Difficulty.EASY,
        "কারো গচ্ছিত সম্পদ যথাযথভাবে সংরক্ষণ ও ফেরত দেওয়াকে কী বলে?",
        listOf("আমানত", "তাকওয়া", "ইবাদত", "সবর"), 0,
        "গচ্ছিত ধন-সম্পদ বা দায়িত্বের বিশ্বস্ত রক্ষণাবেক্ষণকে আমানত বলে।",
        setOf(StudyClass.SSC)
    ),
    McqQuestion(
        "rel_04", "religion", "মানবিক গুণাবলি", Difficulty.MEDIUM,
        "নৈতিক শিক্ষার প্রধান উদ্দেশ্য কোনটি?",
        listOf("অর্থ উপার্জন", "সৎ, চরিত্রবান ও দায়িত্বশীল মানুষ হওয়া", "খ্যাতি অর্জন", "প্রতিযোগিতা করা"), 1,
        "মানবিক গুণাবলির বিকাশ ঘটিয়ে সৎ ও কল্যাণকামী নাগরিক তৈরি করাই নৈতিক শিক্ষার মূল লক্ষ্য।",
        setOf(StudyClass.SSC)
    ),
    McqQuestion(
        "rel_05", "religion", "সামাজিক সম্প্রীতি", Difficulty.EASY,
        "সমাজে শান্তি ও শৃঙ্খলা বজায় রাখার অন্যতম পূর্বশর্ত কী?",
        listOf("অসহিষ্ণুতা", "পরমতসহিষ্ণুতা ও ন্যায়বিচার", "স্বার্থপরতা", "বিভেদ সৃষ্টি"), 1,
        "অন্যের মতামতের প্রতি শ্রদ্ধা ও ন্যায়বিচার সমাজে স্থায়ী শান্তি প্রতিষ্ঠা করে।",
        setOf(StudyClass.SSC)
    ),

    // বাংলাদেশ ও বিশ্বপরিচয় (SSC Science)
    McqQuestion(
        "bgs_01", "bgs", "মুক্তিযুদ্ধ", Difficulty.EASY,
        "১৯৭১ সালের কত তারিখে ঐতিহাসিক মুজিবনগর সরকার শপথ গ্রহণ করে?",
        listOf("১০ এপ্রিল", "১৭ এপ্রিল", "২৬ মার্চ", "১৬ ডিসেম্বর"), 1,
        "১০ এপ্রিল ১৯৭১ সরকার গঠিত হয় এবং ১৭ এপ্রিল মেহেরপুরের বৈদ্যনাথতলায় শপথ গ্রহণ অনুষ্ঠিত হয়।",
        setOf(StudyClass.SSC)
    ),
    McqQuestion(
        "bgs_02", "bgs", "ভাষা আন্দোলন", Difficulty.EASY,
        "ইউনেস্কো কত সালে ২১শে ফেব্রুয়ারিকে ‘আন্তর্জাতিক মাতৃভাষা দিবস’ হিসেবে স্বীকৃতি দেয়?",
        listOf("১৯৯৭", "১৯৯৯", "২০০০", "২০০১"), 1,
        "১৭ নভেম্বর ১৯৯৯ ইউনেস্কো ২১শে ফেব্রুয়ারিকে আন্তর্জাতিক মাতৃভাষা দিবস হিসেবে ঘোষণা করে।",
        setOf(StudyClass.SSC)
    ),
    McqQuestion(
        "bgs_03", "bgs", "রাষ্ট্র ও সংবিধান", Difficulty.MEDIUM,
        "বাংলাদেশের সংবিধানের কত অনুচ্ছেদে সকল নাগরিক আইনের দৃষ্টিতে সমান বলা হয়েছে?",
        listOf("২৬ অনুচ্ছেদ", "২৭ অনুচ্ছেদ", "২৮ অনুচ্ছেদ", "৩৯ অনুচ্ছেদ"), 1,
        "বাংলাদেশ সংবিধানের ২৭ নং অনুচ্ছেদে আইনের দৃষ্টিতে সমতা নিশ্চিত করা হয়েছে।",
        setOf(StudyClass.SSC)
    ),
    McqQuestion(
        "bgs_04", "bgs", "অর্থনীতি ও সম্পদ", Difficulty.MEDIUM,
        "বাংলাদেশের জিডিপিতে বর্তমানে কোন খাতের অবদান সর্বাধিক?",
        listOf("কৃষি খাত", "সেবা খাত", "খনিজ খাত", "মৎস্য খাত"), 1,
        "বাংলাদেশের মোট অভ্যন্তরীণ উৎপাদনে (GDP) সেবা খাত সবচেয়ে বড় অবদান রাখে।",
        setOf(StudyClass.SSC)
    ),
    McqQuestion(
        "bgs_05", "bgs", "আন্তর্জাতিক সংস্থা", Difficulty.EASY,
        "জাতিসংঘের সদর দপ্তর কোথায় অবস্থিত?",
        listOf("জেনেভা", "নিউইয়র্ক", "প্যারিস", "লন্ডন"), 1,
        "জাতিসংঘের সদর দপ্তর যুক্তরাষ্ট্রের নিউইয়র্ক শহরে অবস্থিত।",
        setOf(StudyClass.SSC)
    ),

    // সাধারণ বিজ্ঞান (SSC Humanities)
    McqQuestion(
        "gsci_01", "general_science", "খাদ্য ও পুষ্টি", Difficulty.EASY,
        "ভিটামিন সি-এর অভাবে মানুষের দেহে কোন রোগ হয়?",
        listOf("রাতকানা", "স্কার্ভি", "রিকেটস", "গলগণ্ড"), 1,
        "ভিটামিন সি (অ্যাসকরবিক অ্যাসিড)-এর অভাবে মাড়ি ফোলা ও রক্তপাত অর্থাৎ স্কার্ভি রোগ হয়।",
        setOf(StudyClass.SSC)
    ),
    McqQuestion(
        "gsci_02", "general_science", "জৈব অণু", Difficulty.EASY,
        "উদ্ভিদ সালোকসংশ্লেষণ প্রক্রিয়ায় বাতাস থেকে কোন গ্যাস গ্রহণ করে?",
        listOf("অক্সিজেন", "নাইট্রোজেন", "কার্বন ডাই-অক্সাইড", "হাইড্রোজেন"), 2,
        "উদ্ভিদ সূর্যালোকের উপস্থিতিতে CO₂ ও পানি ব্যবহার করে শর্করা ও অক্সিজেন তৈরি করে।",
        setOf(StudyClass.SSC)
    ),
    McqQuestion(
        "gsci_03", "general_science", "রক্ত ও সঞ্চালন", Difficulty.MEDIUM,
        "মানবদেহে কোন রক্তকণিকা রোগজীবাণু ধ্বংস করে দেহকে রক্ষা করে?",
        listOf("লোহিত রক্তকণিকা", "শ্বেত রক্তকণিকা", "অণুচক্রিকা", "প্লাজমা"), 1,
        "শ্বেত রক্তকণিকা (WBC) ফ্যাগোসাইটোসিস ও অ্যান্টিবডি তৈরির মাধ্যমে রোগ প্রতিরোধ করে।",
        setOf(StudyClass.SSC)
    ),
    McqQuestion(
        "gsci_04", "general_science", "তড়িৎ ও শক্তি", Difficulty.MEDIUM,
        "বৈদ্যুতিক ক্ষমতার আন্তর্জাতিক একক (SI Unit) কী?",
        listOf("ভোল্ট", "অ্যাম্পিয়ার", "ওয়াট", "ওহম"), 2,
        "বৈদ্যুতিক ক্ষমতা P = VI, যার একক ওয়াট (Watt)।" ,
        setOf(StudyClass.SSC)
    ),
    McqQuestion(
        "gsci_05", "general_science", "পরিবেশ ও দুর্যোগ", Difficulty.EASY,
        "বায়ুমণ্ডলের ওজোন স্তর সূর্যের কোন ক্ষতিকর রশ্মি শোষণ করে?",
        listOf("অবলোহিত রশ্মি", "অতিবেগুনি রশ্মি (UV)", "বেতার তরঙ্গ", "এক্স-রে"), 1,
        "স্ট্র্যাটোস্ফিয়ারের ওজোন স্তর ক্ষতিকর অতিবেগুনি (UV) রশ্মি থেকে পৃথিবীর জীববৈচিত্র্য রক্ষা করে।",
        setOf(StudyClass.SSC)
    ),
)
