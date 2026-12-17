package com.example.model

/**
 * The collectible crew of "Spot the Impostor". Characters unlock with the student's profile XP - the same XP that
 * quizzes, mock tests and battles feed - so playing the app normally is what opens them. Plain Kotlin (no Android
 * imports); the drawable for each id lives in the UI layer.
 */
enum class ImpostorCharacter(
    val id: String,
    val nameBn: String,
    val unlockXp: Long,
) {
    PURPLE_KING("purple_king", "রাজা পার্পল", 0L),
    GREEN_SPROUT("green_sprout", "স্প্রাউট", 0L),
    BLUE_DJ("blue_dj", "ডিজে ব্লু", 100L),
    PINK_HEART("pink_heart", "হার্টি", 250L),
    ANGEL_STAR("angel_star", "স্টার এঞ্জেল", 500L),
    TEAL_SCHOLAR("teal_scholar", "পণ্ডিত টিল", 800L),
    ORANGE_WIZARD("orange_wizard", "জাদুকর অরেঞ্জ", 1200L),
    SHADOW_NINJA("shadow_ninja", "শ্যাডো নিনজা", 2000L);

    fun isUnlocked(xp: Long): Boolean = xp >= unlockXp

    companion object {
        val DEFAULT = PURPLE_KING

        fun fromId(id: String?): ImpostorCharacter? = entries.firstOrNull { it.id == id }

        fun unlocked(xp: Long): List<ImpostorCharacter> = entries.filter { it.isUnlocked(xp) }

        /** The saved choice, or the default when it is missing or not unlocked (yet / any more). */
        fun resolve(id: String?, xp: Long): ImpostorCharacter =
            fromId(id)?.takeIf { it.isUnlocked(xp) } ?: DEFAULT

        /** The next character still locked at [xp] (cheapest first), or null when everything is open. */
        fun nextLocked(xp: Long): ImpostorCharacter? =
            entries.filter { !it.isUnlocked(xp) }.minByOrNull { it.unlockXp }

        /** Characters whose unlock XP was crossed by going from [xpBefore] to [xpAfter]. */
        fun newlyUnlocked(xpBefore: Long, xpAfter: Long): List<ImpostorCharacter> =
            entries.filter { it.unlockXp > xpBefore && it.unlockXp <= xpAfter }

        /** The AI crewmates of a Solo game: [count] characters other than the player's, in a random order. */
        fun crewFor(player: ImpostorCharacter, count: Int, random: kotlin.random.Random = kotlin.random.Random.Default): List<ImpostorCharacter> =
            entries.filter { it != player }.shuffled(random).take(count)
    }
}
