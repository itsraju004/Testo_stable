package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PurpoReaction
import com.example.model.PurpoReactions
import com.example.model.PurpoState
import com.example.ui.components.PurpoSays
import com.example.audio.SoundEffects
import com.example.data.ImpostorRoomState
import com.example.model.CrewmateVote
import com.example.model.Crewmates
import com.example.model.FriendWithProfile
import com.example.model.ImpostorCharacter
import com.example.model.ImpostorConfig
import com.example.model.ImpostorEnd
import com.example.model.ImpostorLifetimeStats
import com.example.model.ImpostorMiss
import com.example.model.ImpostorPlayerState
import com.example.model.ImpostorRankRow
import com.example.model.ImpostorRanking
import com.example.model.ImpostorResult
import com.example.model.ImpostorRound
import com.example.model.ImpostorRoundBuilder
import com.example.model.ImpostorSource
import com.example.model.ImpostorXpSettlement
import com.example.model.KnowledgeRunConfig
import com.example.model.KnowledgeRunXp
import com.example.model.McqQuestion
import com.example.model.MonthlyRanking
import com.example.model.RoundOutcome
import com.example.model.RoundResult
import com.example.model.RunCategory
import com.example.model.SpotImpostorEngine
import com.example.model.StudyClass
import com.example.model.StudyGroup
import com.example.model.SubjectInfo
import com.example.model.UserProfile
import com.example.model.XpRules
import com.example.ui.components.AvatarImage
import com.example.ui.components.CharacterSprite
import com.example.ui.components.ImpostorSplash
import com.example.ui.components.Reaction
import com.example.ui.components.HazardStripe
import com.example.ui.components.SpaceStationBackdrop
import com.example.ui.components.TimerRing
import com.example.ui.components.VoteButton
import com.example.ui.components.stationPanel
import com.example.viewmodel.ImpostorRoomViewModel
import kotlinx.coroutines.delay

// ---------------------------------------------------------------------------------------------------- palette

// Station panels stay dark in BOTH themes (white text on them is always legible); the cards below them follow the
// theme (tinted surface + coloured border + normal text colour).
private val SpaceTop = Color(0xFF0B1426)
private val SpaceBottom = Color(0xFF1B2A47)
private val Alert = Color(0xFFEF4444)
private val Gold = Color(0xFFF5B301)
private val Mint = Color(0xFF22C55E)

/** Blue, gold, red, green - the four "crewmate" colours the statements and players use. */
private val CrewColors = listOf(Color(0xFF3B82F6), Color(0xFFF5B301), Color(0xFFEF4444), Color(0xFF22C55E))

private const val ALL_SUBJECTS = "all"

private enum class ImpMode { SOLO, MULTI }

private sealed interface ImpStage {
    /** The full-screen opening artwork. */
    data object Splash : ImpStage

    data object Setup : ImpStage

    /** The 2-second briefing, then the game. */
    data class Briefing(val rounds: List<ImpostorRound>, val mode: ImpMode, val source: List<ImpostorSource>?) : ImpStage

    data class Playing(val rounds: List<ImpostorRound>, val mode: ImpMode, val source: List<ImpostorSource>?) : ImpStage

    /** Multiplayer: I finished, waiting for the others (live standings). */
    data class Waiting(val engine: SpotImpostorEngine, val source: List<ImpostorSource>?) : ImpStage

    data class Over(
        val result: ImpostorResult,
        val settlement: ImpostorXpSettlement,
        val mode: ImpMode,
        val ranking: List<ImpostorRankRow>?,
        val source: List<ImpostorSource>?,
        /** Characters this game's XP just unlocked. */
        val unlocked: List<ImpostorCharacter> = emptyList(),
    ) : ImpStage
}

/**
 * "Spot the Impostor": setup (Solo or Multiplayer, group / category, subject) -> briefing -> rounds -> summary.
 * Opened full screen from the Home screen and the Practice tab. It never changes the student's own class / group.
 */
@Composable
fun SpotImpostorScreen(
    activeClass: StudyClass,
    activeGroup: StudyGroup,
    displayName: String,
    avatarId: String?,
    profile: UserProfile?,
    stats: ImpostorLifetimeStats,
    poolVersion: Int,
    friends: List<FriendWithProfile>,
    roomViewModel: ImpostorRoomViewModel,
    /** A room id from a friend's invitation notification; joins it as soon as the screen opens. */
    joinRoomId: String?,
    subjectsFor: (RunCategory) -> List<SubjectInfo>,
    questionsFor: (RunCategory, String) -> List<McqQuestion>,
    onFinishGame: (ImpostorResult) -> ImpostorXpSettlement,
    onRefreshStats: () -> Unit,
    onSelectCharacter: (String) -> Unit,
    onXpSeen: (Long) -> Unit,
    onClose: () -> Unit,
) {
    var stage by remember { mutableStateOf<ImpStage>(ImpStage.Splash) }
    val xp = maxOf(profile?.xp ?: 0L, stats.peakXp)
    LaunchedEffect(profile?.xp) { onXpSeen(profile?.xp ?: 0L) }
    val myChar = ImpostorCharacter.resolve(stats.characterId, xp)
    fun unlockedBy(s: ImpostorXpSettlement) = ImpostorCharacter.newlyUnlocked(xp, xp + s.awardedQuarters / 4L)
    var mode by rememberSaveable { mutableStateOf(ImpMode.SOLO.name) }
    var categoryId by rememberSaveable { mutableStateOf(RunCategory.forSelection(activeClass, activeGroup).id) }
    var subjectId by rememberSaveable { mutableStateOf(ALL_SUBJECTS) }
    var maxPlayers by rememberSaveable { mutableStateOf(2) }
    var notEnough by remember { mutableStateOf(false) }
    val category = RunCategory.fromId(categoryId) ?: RunCategory.forSelection(activeClass, activeGroup)
    val impMode = ImpMode.valueOf(mode)

    val room by roomViewModel.room.collectAsState()
    val banner by roomViewModel.banner.collectAsState()
    val busy by roomViewModel.busy.collectAsState()

    // A friend's invitation: join that lobby right away.
    LaunchedEffect(joinRoomId) {
        if (!joinRoomId.isNullOrBlank() && roomViewModel.multiplayerAvailable) {
            mode = ImpMode.MULTI.name
            roomViewModel.joinRoom(joinRoomId, displayName, avatarId, myChar.id)
        }
    }

    // The host pressed Start (the room turned active): everybody gets the same briefing and rounds.
    LaunchedEffect(room?.id, room?.status) {
        val r = room
        if (r != null && r.isActive && stage !is ImpStage.Playing && stage !is ImpStage.Briefing &&
            stage !is ImpStage.Waiting && stage !is ImpStage.Over && r.rounds.size >= ImpostorConfig.MIN_ROUNDS
        ) {
            onRefreshStats()
            stage = ImpStage.Briefing(r.rounds, ImpMode.MULTI, null)
        }
    }

    fun leaveRoom(engine: SpotImpostorEngine? = null) {
        val res = engine?.result()
        roomViewModel.leave(
            score = res?.score ?: 0,
            caught = res?.caught ?: 0,
            roundsDone = res?.roundsPlayed ?: 0,
            totalMs = res?.totalVoteMillis ?: 0L,
        )
    }

    when (val current = stage) {
        ImpStage.Splash -> {
            BackHandler(onBack = onClose)
            ImpostorSplash(onDone = { if (stage is ImpStage.Splash) stage = ImpStage.Setup })
        }

        ImpStage.Setup -> {
            val lobbyRoom = room
            if (lobbyRoom != null && lobbyRoom.isLobby) {
                BackHandler { leaveRoom() }
                ImpLobby(
                    room = lobbyRoom,
                    myId = roomViewModel.currentUserId,
                    friends = friends,
                    banner = banner,
                    onDismissBanner = roomViewModel::clearBanner,
                    onInvite = { roomViewModel.inviteFriend(it.userId, displayName, avatarId) },
                    onStart = roomViewModel::start,
                    onLeave = { leaveRoom() },
                )
            } else {
                BackHandler(onBack = onClose)
                ImpSetup(
                    myChar = myChar,
                    xp = xp,
                    onCharacter = onSelectCharacter,
                    mode = impMode,
                    onMode = { mode = it.name; notEnough = false },
                    multiplayerAvailable = roomViewModel.multiplayerAvailable,
                    category = category,
                    onCategory = { categoryId = it.id; subjectId = ALL_SUBJECTS; notEnough = false },
                    subjectId = subjectId,
                    onSubject = { subjectId = it; notEnough = false },
                    maxPlayers = maxPlayers,
                    onMaxPlayers = { maxPlayers = it },
                    poolVersion = poolVersion,
                    subjectsFor = subjectsFor,
                    questionsFor = questionsFor,
                    stats = stats,
                    notEnough = notEnough,
                    busy = busy,
                    banner = banner,
                    onDismissBanner = roomViewModel::clearBanner,
                    onJoinCode = { code -> roomViewModel.joinByCode(code, displayName, avatarId, myChar.id) },
                    onStart = {
                        val source = questionsFor(category, subjectId).map {
                            ImpostorSource(
                                id = it.id,
                                subjectId = it.subjectId,
                                topic = it.topic,
                                prompt = it.question,
                                options = it.options,
                                correctIndex = it.correctIndex,
                                explanation = it.explanation,
                            )
                        }
                        val usable = source.count { ImpostorRoundBuilder.isUsable(it) }
                        val wanted = ImpostorRoundBuilder.roundsFor(usable)
                        val rounds = if (wanted == 0) emptyList() else ImpostorRoundBuilder.buildRounds(source, wanted)
                        if (rounds.size < ImpostorConfig.MIN_ROUNDS) {
                            notEnough = true
                        } else if (impMode == ImpMode.SOLO) {
                            onRefreshStats()
                            stage = ImpStage.Briefing(rounds, ImpMode.SOLO, source)
                        } else {
                            val subjectName = if (category.isGeneralKnowledge || subjectId == ALL_SUBJECTS) {
                                category.label
                            } else {
                                subjectsFor(category).firstOrNull { it.id == subjectId }?.name ?: category.label
                            }
                            roomViewModel.createRoom(displayName, avatarId, myChar.id, subjectName, maxPlayers, rounds)
                        }
                    },
                    onClose = onClose,
                )
            }
        }

        is ImpStage.Briefing -> {
            BackHandler { /* the briefing is only two seconds long */ }
            ImpBriefing(
                rounds = current.rounds.size,
                multi = current.mode == ImpMode.MULTI,
                myChar = myChar,
                crew = remember(current) { ImpostorCharacter.crewFor(myChar, 2) },
            )
            LaunchedEffect(current) {
                delay(ImpostorConfig.BRIEFING_MILLIS)
                stage = ImpStage.Playing(current.rounds, current.mode, current.source)
            }
        }

        is ImpStage.Playing -> {
            val engine = remember(current) { SpotImpostorEngine(current.rounds, soloShields = current.mode == ImpMode.SOLO) }
            val crew = remember(current) { Crewmates.pick() }
            val crewChars = remember(current) { ImpostorCharacter.crewFor(myChar, Crewmates.COUNT) }
            ImpPlayScreen(
                engine = engine,
                multi = current.mode == ImpMode.MULTI,
                crew = crew,
                crewChars = crewChars,
                myChar = myChar,
                players = room?.players.orEmpty(),
                myId = roomViewModel.currentUserId,
                dailyGoal = profile?.dailyGoal ?: 20L,
                answeredBefore = profile?.totalAnswered ?: 0L,
                onProgress = { e, finished ->
                    if (current.mode == ImpMode.MULTI) {
                        val r = e.result()
                        roomViewModel.pushProgress(r.score, r.caught, r.roundsPlayed, r.totalVoteMillis, finished)
                    }
                },
                onLeave = { e ->
                    e.quit()
                    if (current.mode == ImpMode.MULTI) leaveRoom(e)
                    val result = e.result()
                    val settlement = onFinishGame(result)
                    stage = ImpStage.Over(result, settlement, current.mode, null, current.source, unlockedBy(settlement))
                },
                onFinished = { e ->
                    if (current.mode == ImpMode.SOLO) {
                        val result = e.result()
                        val settlement = onFinishGame(result)
                        stage = ImpStage.Over(result, settlement, ImpMode.SOLO, null, current.source, unlockedBy(settlement))
                    } else {
                        stage = ImpStage.Waiting(e, current.source)
                    }
                },
            )
        }

        is ImpStage.Waiting -> {
            BackHandler { /* settle first - leaving now would forfeit the match bonus */ }
            val players = room?.players.orEmpty()
            val expected = room?.players?.size ?: 1
            val final = ImpostorRanking.isFinal(players, expected)
            var waited by remember { mutableIntStateOf(0) }
            LaunchedEffect(Unit) {
                while (waited < WAIT_FOR_OTHERS_SECONDS) {
                    delay(1000)
                    waited++
                }
            }
            val giveUp = waited >= WAIT_FOR_OTHERS_SECONDS
            LaunchedEffect(final, giveUp) {
                if (final || giveUp) {
                    val ranking = ImpostorRanking.rank(players)
                    val won = final && roomViewModel.currentUserId in ImpostorRanking.winners(players)
                    val result = current.engine.result(matchWinner = won)
                    val settlement = onFinishGame(result)
                    roomViewModel.leave()
                    stage = ImpStage.Over(result, settlement, ImpMode.MULTI, ranking, current.source, unlockedBy(settlement))
                }
            }
            ImpWaiting(players = players, myId = roomViewModel.currentUserId, myChar = myChar, secondsLeft = WAIT_FOR_OTHERS_SECONDS - waited)
        }

        is ImpStage.Over -> {
            BackHandler(onBack = onClose)
            ImpSummary(
                result = current.result,
                settlement = current.settlement,
                mode = current.mode,
                ranking = current.ranking,
                myId = roomViewModel.currentUserId,
                myChar = myChar,
                unlocked = current.unlocked,
                stats = stats,
                onPlayAgain = {
                    val src = current.source
                    val rebuilt = if (current.mode == ImpMode.SOLO && src != null) {
                        val wanted = ImpostorRoundBuilder.roundsFor(src.count { ImpostorRoundBuilder.isUsable(it) })
                        if (wanted == 0) emptyList() else ImpostorRoundBuilder.buildRounds(src, wanted)
                    } else emptyList()
                    if (rebuilt.size >= ImpostorConfig.MIN_ROUNDS) {
                        onRefreshStats()
                        stage = ImpStage.Briefing(rebuilt, ImpMode.SOLO, src)
                    } else {
                        stage = ImpStage.Setup
                    }
                },
                onChangeSetup = { stage = ImpStage.Setup },
                onClose = onClose,
            )
        }
    }
}

private const val WAIT_FOR_OTHERS_SECONDS = 75

/** The character a player chose; falls back to a stable pick by seat so nobody is ever blank. */
private fun charOf(p: ImpostorPlayerState, index: Int): ImpostorCharacter =
    ImpostorCharacter.fromId(p.characterId) ?: ImpostorCharacter.entries[index % ImpostorCharacter.entries.size]

// ---------------------------------------------------------------------------------------------------- setup

@Composable
private fun ImpSetup(
    myChar: ImpostorCharacter,
    xp: Long,
    onCharacter: (String) -> Unit,
    mode: ImpMode,
    onMode: (ImpMode) -> Unit,
    multiplayerAvailable: Boolean,
    category: RunCategory,
    onCategory: (RunCategory) -> Unit,
    subjectId: String,
    onSubject: (String) -> Unit,
    maxPlayers: Int,
    onMaxPlayers: (Int) -> Unit,
    poolVersion: Int,
    subjectsFor: (RunCategory) -> List<SubjectInfo>,
    questionsFor: (RunCategory, String) -> List<McqQuestion>,
    stats: ImpostorLifetimeStats,
    notEnough: Boolean,
    busy: Boolean,
    banner: String?,
    onDismissBanner: () -> Unit,
    onJoinCode: (String) -> Unit,
    onStart: () -> Unit,
    onClose: () -> Unit,
) {
    val subjects = remember(category, poolVersion) { subjectsFor(category) }
    // Only questions that read as a standalone true / false statement can be used, so count those.
    val counts = remember(category, poolVersion) {
        fun usable(id: String) = questionsFor(category, id).count { q ->
            ImpostorRoundBuilder.isUsable(
                ImpostorSource(q.id, q.subjectId, q.topic, q.question, q.options, q.correctIndex, q.explanation),
            )
        }
        subjects.associate { it.id to usable(it.id) } + (ALL_SUBJECTS to usable(ALL_SUBJECTS))
    }
    val available = counts[if (subjectId == ALL_SUBJECTS || category.isGeneralKnowledge) ALL_SUBJECTS else subjectId] ?: 0
    val canStart = ImpostorRoundBuilder.roundsFor(available) > 0
    val capQuarters = KnowledgeRunConfig.DAILY_XP_CAP_QUARTERS
    var code by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .testTag("spot_impostor_setup"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose, modifier = Modifier.testTag("impostor_setup_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "ফিরে যান")
            }
            Text("স্পট দ্য ইম্পোস্টর", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Hero
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .stationPanel(Gold, 20.dp)
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.align(Alignment.TopEnd),
                    horizontalArrangement = Arrangement.spacedBy((-14).dp),
                ) {
                    CharacterSprite(myChar, 64.dp)
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp, end = 70.dp)) {
                    HazardStripe(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)))
                    Text("Spot the Impostor", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                    Text(
                        "প্রতি রাউন্ডে ৪টি তথ্য — ৩টি সত্য, ১টি ইম্পোস্টর (ভুল তথ্য)। সময় শেষ হওয়ার আগে ভুলটি খুঁজে বের করে ভোট দাও!",
                        color = Color.White,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        HeroStat("🏆", "সেরা স্কোর", stats.bestScore.toString())
                        HeroStat("🪙", "মোট কয়েন", stats.totalCoins.toString())
                        HeroStat(
                            "⭐",
                            "আজকের গেম-XP",
                            "${XpRules.formatQuarters(stats.xpTodayQuarters.coerceAtMost(capQuarters))}/${XpRules.formatQuarters(capQuarters)}",
                        )
                    }
                }
            }

            // Character picker (unlocks with profile XP)
            SectionLabel("তোমার ক্যারেক্টার")
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ImpostorCharacter.entries.forEachIndexed { i, c ->
                    CharacterCard(
                        character = c,
                        open = c.isUnlocked(xp),
                        selected = c == myChar,
                        accent = CrewColors[i % CrewColors.size],
                        modifier = Modifier.testTag("impostor_character_${c.id}"),
                        onClick = { if (c.isUnlocked(xp)) onCharacter(c.id) },
                    )
                }
            }
            ImpostorCharacter.nextLocked(xp)?.let { next ->
                Text(
                    "পরের আনলক: ${next.nameBn} — ${next.unlockXp} XP (আর ${next.unlockXp - xp} XP বাকি)। কুইজ, মক টেস্ট ও ব্যাটলের XP-ই এগুলো খুলে দেয়।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (banner != null) {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                ) {
                    Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            banner,
                            modifier = Modifier.weight(1f).padding(vertical = 10.dp),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontSize = 13.sp,
                        )
                        TextButton(onClick = onDismissBanner) { Text("ঠিক আছে") }
                    }
                }
            }

            // Mode
            SectionLabel("কীভাবে খেলবে?")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModeCard(
                    emoji = "🧑‍🚀",
                    title = "সোলো",
                    subtitle = "AI ক্রুমেটসহ, অপেক্ষা ছাড়াই শুরু",
                    selected = mode == ImpMode.SOLO,
                    enabled = true,
                    modifier = Modifier.weight(1f).testTag("impostor_mode_solo"),
                    onClick = { onMode(ImpMode.SOLO) },
                )
                ModeCard(
                    emoji = "👥",
                    title = "মাল্টিপ্লেয়ার",
                    subtitle = if (multiplayerAvailable) "২–৪ জন, একই রাউন্ডে লড়াই" else "সাইন-ইন করলে চালু হবে",
                    selected = mode == ImpMode.MULTI,
                    enabled = multiplayerAvailable,
                    modifier = Modifier.weight(1f).testTag("impostor_mode_multi"),
                    onClick = { onMode(ImpMode.MULTI) },
                )
            }

            if (mode == ImpMode.MULTI) {
                SectionLabel("কতজন খেলবে? (তোমাসহ)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (ImpostorConfig.MIN_PLAYERS..ImpostorConfig.MAX_PLAYERS).forEach { n ->
                        Pill(
                            text = "$n জন",
                            selected = maxPlayers == n,
                            modifier = Modifier.weight(1f).testTag("impostor_players_$n"),
                            onClick = { onMaxPlayers(n) },
                        )
                    }
                }
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("বন্ধুর কোড আছে?", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = code,
                                onValueChange = { code = ImpostorRanking.normaliseCode(it) },
                                singleLine = true,
                                placeholder = { Text("৫ অক্ষরের কোড") },
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                modifier = Modifier.weight(1f).testTag("impostor_join_code"),
                            )
                            Button(
                                onClick = { onJoinCode(code) },
                                enabled = !busy && ImpostorRanking.isValidCode(code),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("impostor_join_button"),
                            ) { Text("যোগ দাও") }
                        }
                    }
                }
            }

            // Category
            SectionLabel("গ্রুপ / ক্যাটাগরি")
            TwoColumnGrid(RunCategory.entries.toList()) { item, modifier ->
                Pill(
                    text = item.label,
                    selected = item == category,
                    modifier = modifier.testTag("impostor_category_${item.id}"),
                    onClick = { onCategory(item) },
                )
            }

            // Subject / topic
            if (!category.isGeneralKnowledge) {
                SectionLabel("বিষয় / টপিক")
                TwoColumnGrid(listOf<SubjectInfo?>(null) + subjects) { item, modifier ->
                    if (item == null) {
                        Pill(
                            text = "🎲 মিশ্র (সব বিষয়)",
                            subtitle = "${counts[ALL_SUBJECTS] ?: 0} টি তথ্য",
                            selected = subjectId == ALL_SUBJECTS,
                            modifier = modifier.testTag("impostor_subject_all"),
                            onClick = { onSubject(ALL_SUBJECTS) },
                        )
                    } else {
                        Pill(
                            text = item.name,
                            subtitle = "${counts[item.id] ?: 0} টি তথ্য",
                            selected = subjectId == item.id,
                            modifier = modifier.testTag("impostor_subject_${item.id}"),
                            onClick = { onSubject(item.id) },
                        )
                    }
                }
            } else {
                Text(
                    "সব ট্র্যাকের সাধারণ জ্ঞান (HSC, ভর্তি ও BCS) থেকে মিশ্র তথ্য আসবে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("কীভাবে XP মেলে?", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text(
                        "ইম্পোস্টর ধরলে বেস XP + টানা ধরার বোনাস + সব রাউন্ড খেলার ছোট বোনাস (মাল্টিপ্লেয়ারে বিজয়ী বাড়তি পাবে)। " +
                            "ভুল ভোটে আগে পাওয়া XP কাটা যায় না। নলেজ রানের সাথে মিলিয়ে গেম থেকে দিনে সর্বোচ্চ " +
                            "${XpRules.formatQuarters(capQuarters)} XP — নিয়মিত কুইজ ও মক টেস্টই মূল XP-র উৎস।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 17.sp,
                    )
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (notEnough || !canStart) {
                Text(
                    "এই নির্বাচনে খেলার মতো যথেষ্ট তথ্য নেই (কমপক্ষে ${ImpostorConfig.MIN_QUESTIONS}টি লাগবে)। অন্য বিষয় বা মিশ্র বেছে নিন।",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Button(
                onClick = onStart,
                enabled = canStart && !busy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("impostor_start"),
            ) {
                Text(
                    if (mode == ImpMode.SOLO) "সোলো শুরু করুন" else "ম্যাচ খুলুন (রুম তৈরি)",
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun CharacterCard(
    character: ImpostorCharacter,
    open: Boolean,
    selected: Boolean,
    accent: Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier.size(width = 92.dp, height = 128.dp)
            .stationPanel(accent, 14.dp, lit = selected, dim = !open)
            .clickable(enabled = open, onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        CharacterSprite(character, 70.dp, locked = !open)
        Text(character.nameBn, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(
            if (!open) "🔒 ${character.unlockXp} XP" else if (selected) "✔ নির্বাচিত" else "খোলা",
            color = if (selected) Gold else Color(0xB3FFFFFF),
            fontSize = 10.sp,
        )
    }
}

@Composable
private fun ModeCard(
    emoji: String,
    title: String,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
            .border(1.5.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        val tint = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
        Text("$emoji  $title", fontWeight = FontWeight.Bold, color = tint)
        Text(subtitle, fontSize = 11.sp, lineHeight = 15.sp, color = tint.copy(alpha = if (enabled) 0.75f else 0.6f))
    }
}

// ---------------------------------------------------------------------------------------------------- lobby

@Composable
private fun ImpLobby(
    room: ImpostorRoomState,
    myId: String,
    friends: List<FriendWithProfile>,
    banner: String?,
    onDismissBanner: () -> Unit,
    onInvite: (FriendWithProfile) -> Unit,
    onStart: () -> Unit,
    onLeave: () -> Unit,
) {
    val iAmHost = room.hostId == myId
    val inRoom = room.players.map { it.userId }.toSet()
    var invited by remember { mutableStateOf(setOf<String>()) }
    val canStart = iAmHost && room.players.size >= ImpostorConfig.MIN_PLAYERS

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()
            .testTag("spot_impostor_lobby"),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onLeave, modifier = Modifier.testTag("impostor_lobby_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "রুম ছেড়ে যান")
            }
            Text("ম্যাচ লবি", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier.fillMaxWidth().stationPanel(Gold, 20.dp).padding(16.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text("রুম কোড", color = Color(0xCCFFFFFF), fontSize = 12.sp)
                    Text(
                        room.code,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 38.sp,
                        letterSpacing = 6.sp,
                        modifier = Modifier.testTag("impostor_room_code"),
                    )
                    Text(
                        "${room.subjectName}  •  ${room.rounds.size} রাউন্ড  •  ${room.players.size}/${room.maxPlayers} জন",
                        color = Color.White,
                        fontSize = 13.sp,
                    )
                }
            }
            if (banner != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(banner, modifier = Modifier.weight(1f), fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                    TextButton(onClick = onDismissBanner) { Text("ঠিক আছে") }
                }
            }

            SectionLabel("ক্রু (${room.players.size}/${room.maxPlayers})")
            room.players.forEachIndexed { i, p ->
                PlayerRow(p, charOf(p, i), CrewColors[i % CrewColors.size], highlight = p.userId == myId, trailing = if (p.userId == room.hostId) "👑 হোস্ট" else "")
            }
            repeat((room.maxPlayers - room.players.size).coerceAtLeast(0)) {
                Text(
                    "⏳ খালি আসন — বন্ধুর জন্য অপেক্ষা…",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)).padding(12.dp),
                )
            }

            if (iAmHost && !room.isFull && friends.isNotEmpty()) {
                SectionLabel("বন্ধুকে ডাকো")
                friends.filter { it.userId !in inRoom }.take(12).forEach { f ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AvatarImage(avatarId = f.avatarId, fallbackName = f.displayName, size = 36.dp)
                        Text(f.displayName, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        val sent = f.userId in invited
                        OutlinedButton(
                            onClick = { invited = invited + f.userId; onInvite(f) },
                            enabled = !sent,
                            shape = RoundedCornerShape(10.dp),
                        ) { Text(if (sent) "পাঠানো হয়েছে" else "আমন্ত্রণ") }
                    }
                }
            }
            Text(
                "বন্ধুরা অ্যাপে “মাল্টিপ্লেয়ার → বন্ধুর কোড” এ এই কোড লিখে যোগ দিতে পারবে।",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (iAmHost) {
                Button(
                    onClick = onStart,
                    enabled = canStart,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("impostor_lobby_start"),
                ) { Text(if (canStart) "ম্যাচ শুরু করুন" else "কমপক্ষে ২ জন লাগবে", fontWeight = FontWeight.Bold) }
            } else {
                Text(
                    "হোস্ট ম্যাচ শুরু করার অপেক্ষায়…",
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PlayerRow(p: ImpostorPlayerState, character: ImpostorCharacter, color: Color, highlight: Boolean, trailing: String) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier.fillMaxWidth().clip(shape)
            .background(color.copy(alpha = if (highlight) 0.22f else 0.12f))
            .border(1.5.dp, color, shape).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CharacterSprite(character, 44.dp)
        Text(p.name + if (highlight) " (তুমি)" else "", modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
        if (trailing.isNotEmpty()) Text(trailing, fontSize = 12.sp)
    }
}

// ---------------------------------------------------------------------------------------------------- briefing / waiting

@Composable
private fun ImpBriefing(rounds: Int, multi: Boolean, myChar: ImpostorCharacter, crew: List<ImpostorCharacter>) {
    Box(Modifier.fillMaxSize().testTag("spot_impostor_briefing")) {
        SpaceStationBackdrop()
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                crew.getOrNull(0)?.let { CharacterSprite(it, 84.dp, phaseMillis = 200) }
                CharacterSprite(myChar, 112.dp, reaction = Reaction.SUSPECT)
                crew.getOrNull(1)?.let { CharacterSprite(it, 84.dp, phaseMillis = 500) }
            }
            HazardStripe(Modifier.fillMaxWidth(0.7f).height(8.dp).clip(RoundedCornerShape(4.dp)))
            Text("মিশন ব্রিফিং", color = Gold, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, letterSpacing = 3.sp)
            Column(
                modifier = Modifier.fillMaxWidth().stationPanel(Gold, 16.dp).padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "৩টি তথ্য সত্য, ১টি ইম্পোস্টর —\nভুল তথ্যটিকে ভোট দিয়ে বের করো!",
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    lineHeight = 27.sp,
                )
                Text(
                    "$rounds টি রাউন্ড • প্রতি রাউন্ডে ${ImpostorConfig.ROUND_SECONDS} সেকেন্ড" + if (multi) " • সবাই একই রাউন্ড খেলছে" else "",
                    color = Color(0xCCFFFFFF),
                    fontSize = 12.sp,
                )
            }
            PurpoSays(
                reaction = PurpoReaction(PurpoState.STUDY, "মন দিয়ে পড়ো — ভুল তথ্যটা ঠিক ধরে ফেলবে! 🕵️"),
                mascotSize = 72.dp,
                containerColor = Color(0x2EFFFFFF),
                contentColor = Color.White,
            )
        }
    }
}

@Composable
private fun ImpWaiting(players: List<ImpostorPlayerState>, myId: String, myChar: ImpostorCharacter, secondsLeft: Int) {
    Box(Modifier.fillMaxSize().testTag("spot_impostor_waiting")) {
        SpaceStationBackdrop()
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CharacterSprite(myChar, 96.dp, reaction = Reaction.CHEER)
            Text("তোমার খেলা শেষ!", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
            Text("অন্যদের শেষ হওয়ার অপেক্ষা… ($secondsLeft সেকেন্ড পর্যন্ত)", color = Color(0xCCFFFFFF), fontSize = 12.sp)
            ImpostorRanking.rank(players).forEachIndexed { i, row ->
                val p = row.player
                val color = CrewColors[i % CrewColors.size]
                Row(
                    modifier = Modifier.fillMaxWidth().stationPanel(color, 12.dp, lit = p.userId == myId).padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("#${row.rank}", color = Gold, fontWeight = FontWeight.ExtraBold)
                    CharacterSprite(charOf(p, i), 34.dp)
                    Text(p.name + if (p.userId == myId) " (তুমি)" else "", color = Color.White, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text(if (p.finished) "✅ ${p.score}" else "⏳ ${p.roundsDone} রাউন্ড", color = Color.White, fontSize = 13.sp)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------- play

@Composable
private fun ImpPlayScreen(
    engine: SpotImpostorEngine,
    multi: Boolean,
    crew: List<com.example.model.BotProfile>,
    crewChars: List<ImpostorCharacter>,
    myChar: ImpostorCharacter,
    players: List<ImpostorPlayerState>,
    myId: String,
    dailyGoal: Long,
    answeredBefore: Long,
    onProgress: (SpotImpostorEngine, Boolean) -> Unit,
    onLeave: (SpotImpostorEngine) -> Unit,
    onFinished: (SpotImpostorEngine) -> Unit,
) {
    // The engine is plain Kotlin, so `tick` tells Compose when to redraw after it changed.
    var tick by remember { mutableIntStateOf(0) }
    var roundKey by remember { mutableIntStateOf(0) }
    var secondsLeft by remember { mutableIntStateOf(ImpostorConfig.ROUND_SECONDS) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var outcome by remember { mutableStateOf<RoundOutcome?>(null) }
    var crewVotes by remember { mutableStateOf<List<CrewmateVote>>(emptyList()) }
    var confirmLeave by remember { mutableStateOf(false) }
    @Suppress("UNUSED_VARIABLE") val redrawToken = tick

    val round = engine.current

    BackHandler { confirmLeave = true }

    fun resolved(o: RoundOutcome?) {
        outcome = o
        tick++
        if (o != null) {
            when (o) {
                is RoundOutcome.Caught -> SoundEffects.playAnswer(true)
                is RoundOutcome.Wrong -> SoundEffects.playAnswer(false)
                is RoundOutcome.Skipped -> Unit
            }
            onProgress(engine, false)
        }
    }

    fun proceed() {
        if (outcome == null) return
        engine.advance()
        outcome = null
        selected = null
        crewVotes = emptyList()
        if (engine.isOver) {
            onProgress(engine, true)
            onFinished(engine)
        } else {
            roundKey++
        }
        tick++
    }

    // The round timer. Running out of time counts as a missed round (one shield, streak reset).
    LaunchedEffect(roundKey) {
        secondsLeft = ImpostorConfig.ROUND_SECONDS
        while (secondsLeft > 0 && !engine.roundResolved) {
            delay(1000)
            if (engine.roundResolved) break
            secondsLeft--
        }
        if (!engine.roundResolved && !engine.isOver) resolved(engine.timeout())
    }

    // After the reveal the game moves on by itself (wrong answers wait for the player in Solo so the explanation can be read).
    LaunchedEffect(outcome) {
        val o = outcome ?: return@LaunchedEffect
        val wait: Long? = when {
            o is RoundOutcome.Skipped -> 700L
            multi -> 3200L
            o is RoundOutcome.Caught -> 1900L
            else -> null
        }
        if (wait != null) {
            delay(wait)
            proceed()
        }
    }

    if (round == null) return

    val goalFraction = KnowledgeRunXp.goalFraction(answeredBefore + engine.answered, dailyGoal)

    Box(Modifier.fillMaxSize().testTag("spot_impostor_play")) {
        SpaceStationBackdrop()
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            // ---- station HUD
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
                    .stationPanel(Color(0xFF38BDF8), 16.dp).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(onClick = { confirmLeave = true }, modifier = Modifier.size(36.dp).testTag("impostor_play_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "বের হও", tint = Color.White)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("SPOT THE IMPOSTOR", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, letterSpacing = 1.sp)
                        Text(
                            "রাউন্ড ${MonthlyRanking.toBn(engine.index + 1)}/${MonthlyRanking.toBn(engine.total)}  •  ${round.topic}",
                            color = Color(0xCCFFFFFF),
                            fontSize = 11.sp,
                        )
                    }
                    TimerRing(
                        secondsLeft = if (outcome == null) secondsLeft else 0,
                        totalSeconds = ImpostorConfig.ROUND_SECONDS,
                        label = if (outcome == null) secondsLeft.toString() else "–",
                        modifier = Modifier.size(52.dp).testTag("impostor_timer"),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                    HudStat("🏆", "স্কোর", engine.score.toString())
                    HudStat("🪙", "কয়েন", engine.coins.toString())
                    HudStat("🛡", "শিল্ড", if (multi && engine.shields == 0) "০" else MonthlyRanking.toBn(engine.shields))
                    HudStat("🔥", "স্ট্রিক", MonthlyRanking.toBn(engine.streak))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinearProgressIndicator(
                        progress = { goalFraction },
                        modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = Mint,
                        trackColor = Color(0x33FFFFFF),
                    )
                    Text("দৈনিক লক্ষ্য ${(goalFraction * 100f).toInt()}%", color = Color(0xCCFFFFFF), fontSize = 10.sp)
                }
            }

            // ---- crew strip: AI crewmates (Solo) or the other players (Multiplayer)
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                if (multi) {
                    players.forEachIndexed { i, p ->
                        val me = p.userId == myId
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            CharacterSprite(charOf(p, i), 44.dp, reaction = if (!me && p.finished) Reaction.CHEER else Reaction.IDLE, phaseMillis = i * 130)
                            Text(
                                "${p.name.take(7)}${if (me) "★" else ""} ${if (me) engine.score else p.score}",
                                color = Color.White,
                                fontSize = 10.sp,
                                maxLines = 1,
                            )
                        }
                    }
                } else {
                    crew.take(Crewmates.COUNT).forEachIndexed { i, bot ->
                        val suspect = crewVotes.any { it.name == bot.name }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            CharacterSprite(
                                crewChars.getOrElse(i) { ImpostorCharacter.entries[i] },
                                48.dp,
                                reaction = if (suspect) Reaction.SUSPECT else Reaction.IDLE,
                                phaseMillis = i * 170,
                            )
                            Text(bot.name, color = Color(0xCCFFFFFF), fontSize = 10.sp, maxLines = 1)
                        }
                    }
                }
            }

            // ---- statements
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("কোনটি ইম্পোস্টর (ভুল তথ্য)?", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                round.statements.forEachIndexed { i, s ->
                    val reveal = outcome != null
                    StatementCard(
                        number = i + 1,
                        text = s.text,
                        color = CrewColors[i % CrewColors.size],
                        greyed = i in engine.eliminated,
                        selected = selected == i && !reveal,
                        revealImpostor = reveal && i == round.impostorIndex,
                        revealWrongVote = reveal && selected == i && i != round.impostorIndex,
                        crewPoints = crewVotes.filter { it.suspectIndex == i },
                        modifier = Modifier.testTag("impostor_statement_$i"),
                        enabled = !reveal && i !in engine.eliminated,
                        onClick = { selected = i },
                    )
                }
                val o = outcome
                if (o != null) {
                    RevealPanel(o, round, myChar, onNext = ::proceed, showNext = !multi && o !is RoundOutcome.Skipped && o !is RoundOutcome.Caught)
                }
            }

            // ---- actions
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HazardStripe(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)))
                val sel = selected
                VoteButton(
                    text = if (sel == null) "একটি তথ্য বেছে নাও" else "ইম্পোস্টরকে ভোট দাও — #${sel + 1}",
                    enabled = outcome == null && sel != null,
                    modifier = Modifier.fillMaxWidth().height(54.dp).testTag("impostor_vote"),
                    onClick = {
                        if (sel != null) resolved(engine.vote(sel, secondsLeft, (ImpostorConfig.ROUND_SECONDS - secondsLeft) * 1000L))
                    },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (!multi) {
                        StationButton(
                            text = "💬 আলোচনা",
                            enabled = outcome == null && !engine.discussedThisRound,
                            modifier = Modifier.weight(1f).testTag("impostor_discuss"),
                        ) {
                            crewVotes = Crewmates.discuss(round, crew)
                            engine.markDiscussed()
                            tick++
                        }
                    }
                    StationButton(
                        text = "💡 হিন্ট (${ImpostorConfig.HINT_COST} কয়েন)",
                        enabled = outcome == null && engine.canHint,
                        modifier = Modifier.weight(1f).testTag("impostor_hint"),
                    ) {
                        engine.useHint()
                        if (selected in engine.eliminated) selected = null
                        tick++
                    }
                    StationButton(
                        text = "⏭ স্কিপ (${MonthlyRanking.toBn(engine.skipsLeft)})",
                        enabled = outcome == null && engine.canSkip,
                        modifier = Modifier.weight(1f).testTag("impostor_skip"),
                    ) { resolved(engine.skip()) }
                }
                if (crewVotes.isNotEmpty()) {
                    Text(
                        "ক্রুমেটদের সন্দেহ ওপরে দেখানো হয়েছে — তারা সবসময় ঠিক বলে না, নিজে ভেবে ভোট দাও!",
                        fontSize = 11.sp,
                        color = Color(0xCCFFFFFF),
                    )
                }
            }
        }
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("মিশন ছেড়ে যাবে?") },
            text = {
                Text(
                    if (multi) "এখন বের হলে ম্যাচ থেকে তুমি বাদ পড়বে এবং বিজয়ী বোনাস পাবে না। এ পর্যন্ত ধরা ইম্পোস্টরের XP জমা হবে।"
                    else "এ পর্যন্ত যা ধরেছ তার XP ও কয়েন জমা হবে।",
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmLeave = false; onLeave(engine) }) { Text("বের হও") }
            },
            dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("খেলতে থাকো") } },
        )
    }
}

@Composable
private fun StationButton(text: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier.height(40.dp)
            .stationPanel(Color(0xFF38BDF8), 12.dp, dim = !enabled)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (enabled) Color.White else Color(0x80FFFFFF),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun StatementCard(
    number: Int,
    text: String,
    color: Color,
    greyed: Boolean,
    selected: Boolean,
    revealImpostor: Boolean,
    revealWrongVote: Boolean,
    crewPoints: List<CrewmateVote>,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val accent = if (revealImpostor) Alert else color
    Column(
        modifier = modifier.fillMaxWidth()
            .stationPanel(accent, 14.dp, lit = selected || revealImpostor, dim = greyed || revealWrongVote)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier.size(28.dp).clip(RoundedCornerShape(50))
                    .background(Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0.55f)))),
                contentAlignment = Alignment.Center,
            ) {
                Text(MonthlyRanking.toBn(number), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
            }
            Text(
                text,
                modifier = Modifier.weight(1f),
                fontSize = 15.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.Medium,
                color = if (greyed) Color(0x66FFFFFF) else Color.White,
                textDecoration = if (greyed) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
            )
        }
        if (revealImpostor) Text("🕵️ ইম্পোস্টর!", color = Color(0xFFFF8A8A), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
        if (greyed) Text("হিন্ট: এটি সত্য তথ্য", fontSize = 11.sp, color = Color(0x99FFFFFF))
        if (crewPoints.isNotEmpty()) {
            Text(
                "🧑‍🚀 " + crewPoints.joinToString("  ") { "${it.name} (${MonthlyRanking.toBn(it.accuracyPercent)}%)" } + " সন্দেহ করছে",
                fontSize = 11.sp,
                color = Color(0xCCFFFFFF),
            )
        }
    }
}

@Composable
private fun RevealPanel(outcome: RoundOutcome, round: ImpostorRound, myChar: ImpostorCharacter, onNext: () -> Unit, showNext: Boolean) {
    val (title, color) = when (outcome) {
        is RoundOutcome.Caught -> "ইম্পোস্টর ধরা পড়েছে! +${outcome.points} পয়েন্ট • +${outcome.coins} 🪙" to Mint
        is RoundOutcome.Wrong ->
            (if (outcome.timedOut) "⏰ সময় শেষ!" else "ওটা সত্য তথ্য ছিল!") +
                (if (outcome.lifeLost) " ১টি 🛡 গেল" else "") to Alert
        is RoundOutcome.Skipped -> "রাউন্ড স্কিপ করা হলো" to Gold
    }
    val mood = when (outcome) {
        is RoundOutcome.Caught -> Reaction.CHEER
        is RoundOutcome.Wrong -> Reaction.HURT
        is RoundOutcome.Skipped -> Reaction.IDLE
    }
    Row(
        modifier = Modifier.fillMaxWidth().stationPanel(color, 14.dp, lit = true).padding(12.dp).testTag("impostor_reveal"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CharacterSprite(myChar, 64.dp, reaction = mood)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
            Text("ইম্পোস্টর ছিল #${round.impostorIndex + 1} — ${round.explanation}", color = Color(0xE6FFFFFF), fontSize = 13.sp, lineHeight = 18.sp)
            if (showNext) {
                Button(onClick = onNext, shape = RoundedCornerShape(12.dp), modifier = Modifier.padding(top = 4.dp).testTag("impostor_next")) {
                    Text("পরের রাউন্ড")
                    Spacer(Modifier.size(6.dp))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun HudStat(emoji: String, label: String, value: String) {
    Column {
        Text("$emoji $value", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Text(label, color = Color(0xCCFFFFFF), fontSize = 10.sp)
    }
}

// ---------------------------------------------------------------------------------------------------- summary

@Composable
private fun ImpSummary(
    result: ImpostorResult,
    settlement: ImpostorXpSettlement,
    mode: ImpMode,
    ranking: List<ImpostorRankRow>?,
    myId: String,
    myChar: ImpostorCharacter,
    unlocked: List<ImpostorCharacter>,
    stats: ImpostorLifetimeStats,
    onPlayAgain: () -> Unit,
    onChangeSetup: () -> Unit,
    onClose: () -> Unit,
) {
    val title = when (result.end) {
        ImpostorEnd.OUT_OF_SHIELDS -> "শিল্ড শেষ — মিশন ব্যর্থ"
        ImpostorEnd.ALL_ROUNDS -> if (result.caught == result.roundsTotal) "নিখুঁত মিশন! 🎖" else "মিশন সম্পন্ন!"
        ImpostorEnd.QUIT -> "মিশন শেষ"
    }
    val xp = settlement.breakdown
    val myRank = ranking?.firstOrNull { it.player.userId == myId }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()
            .testTag("spot_impostor_summary"),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose, modifier = Modifier.testTag("impostor_summary_close")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "বন্ধ করুন")
            }
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Score hero
            Box(
                modifier = Modifier.fillMaxWidth().stationPanel(Gold, 20.dp, lit = true).padding(16.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    CharacterSprite(
                        myChar,
                        88.dp,
                        reaction = if (result.caught * 2 >= result.roundsTotal.coerceAtLeast(1)) Reaction.CHEER else Reaction.HURT,
                    )
                    Text("মোট স্কোর", color = Color(0xCCFFFFFF), fontSize = 12.sp)
                    Text(result.score.toString(), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 40.sp)
                    if (myRank != null) {
                        Text(
                            if (myRank.rank == 1) "🥇 তুমি বিজয়ী!" else "🏅 তোমার র‍্যাংক: #${myRank.rank}",
                            color = Gold,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            PurpoSays(
                reaction = PurpoReactions.impostor(
                    caught = result.caught,
                    total = result.roundsTotal,
                    shieldsOut = result.end == ImpostorEnd.OUT_OF_SHIELDS,
                ),
                mascotSize = 76.dp,
                containerColor = Color(0x2EFFFFFF),
                contentColor = Color.White,
            )

            if (unlocked.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().stationPanel(Gold, 16.dp, lit = true).padding(12.dp).testTag("impostor_unlocked"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    unlocked.forEach { CharacterSprite(it, 52.dp, reaction = Reaction.CHEER) }
                    Column(Modifier.weight(1f)) {
                        Text("🎉 নতুন ক্যারেক্টার আনলক!", color = Gold, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        Text(unlocked.joinToString(", ") { it.nameBn }, color = Color.White, fontSize = 12.sp)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("🎯", "ধরা রাউন্ড", "${result.caught}/${result.roundsTotal}", Modifier.weight(1f))
                StatTile("📈", "নির্ভুলতা", "${result.accuracyPercent}%", Modifier.weight(1f))
                StatTile("🔥", "সেরা স্ট্রিক", result.bestStreak.toString(), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("🪙", "কয়েন", "+${result.netCoins}", Modifier.weight(1f))
                StatTile("🛡", "বাকি শিল্ড", result.shieldsLeft.toString(), Modifier.weight(1f))
                StatTile("🏆", "সেরা স্কোর", maxOf(stats.bestScore, result.score).toString(), Modifier.weight(1f))
            }

            // Multiplayer standings
            if (ranking != null) {
                SectionLabel("ফাইনাল র‍্যাংকিং")
                ranking.forEachIndexed { i, row ->
                    PlayerRow(
                        row.player,
                        charOf(row.player, i),
                        CrewColors[i % CrewColors.size],
                        highlight = row.player.userId == myId,
                        trailing = "#${row.rank} • ${row.player.score} পয়েন্ট",
                    )
                }
            }

            // XP breakdown
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("⭐ XP হিসাব", fontWeight = FontWeight.Bold)
                    XpLine("ইম্পোস্টর ধরার বেস XP", xp.baseQuarters)
                    XpLine("টানা ধরার (স্ট্রিক) বোনাস", xp.streakQuarters)
                    XpLine("সব রাউন্ড খেলার বোনাস", xp.roundsQuarters)
                    if (mode == ImpMode.MULTI) XpLine("ম্যাচ বিজয়ী বোনাস", xp.matchQuarters)
                    HorizontalDivider()
                    XpLine("মোট অর্জিত", xp.totalQuarters, bold = true)
                    XpLine("প্রোফাইলে যোগ হয়েছে", settlement.awardedQuarters, bold = true, plus = true)
                    if (settlement.lostToCapQuarters > 0L) {
                        Text(
                            "আজকের গেম-XP সীমা (${XpRules.formatQuarters(KnowledgeRunConfig.DAILY_XP_CAP_QUARTERS)} XP) পূর্ণ হওয়ায় " +
                                "${XpRules.formatQuarters(settlement.lostToCapQuarters)} XP যোগ হয়নি। কুইজ ও মক টেস্টে XP-র কোনো দৈনিক সীমা নেই।",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 17.sp,
                        )
                    } else if (settlement.capReached) {
                        Text("আজকের গেম-XP সীমায় পৌঁছে গেছ — কাল আবার নতুন করে পাবে।", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (result.answered > 0) {
                        Text(
                            "${result.answered} টি রাউন্ড তোমার দৈনিক স্টাডি গোলে যোগ হয়েছে।",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Review
            if (result.misses.isNotEmpty()) {
                SectionLabel("রিভিউ — যে রাউন্ডগুলো ধরা হয়নি")
                result.misses.forEach { MissedRound(it) }
            }
        }

        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (mode == ImpMode.SOLO) {
                Button(
                    onClick = onPlayAgain,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("impostor_play_again"),
                ) { Text("আবার খেলুন", fontWeight = FontWeight.Bold) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onChangeSetup, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)) { Text("সেটআপ বদলাও") }
                OutlinedButton(onClick = onClose, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)) { Text("বন্ধ করো") }
            }
        }
    }
}

@Composable
private fun MissedRound(miss: ImpostorMiss) {
    val reason = when (miss.result) {
        RoundResult.WRONG_VOTE -> "❌ ভুল ভোট"
        RoundResult.TIMEOUT -> "⏰ সময় শেষ"
        RoundResult.SKIPPED -> "⏭ স্কিপ"
        RoundResult.CAUGHT -> "✅"
    }
    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("$reason • ${miss.round.topic}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text("🕵️ ইম্পোস্টর: ${miss.round.impostor.text}", fontSize = 13.sp, color = Alert, lineHeight = 18.sp)
            miss.votedIndex?.let {
                Text("তুমি ভোট দিয়েছিলে: ${miss.round.statements[it].text}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp)
            }
            Text("✔ ${miss.round.explanation}", fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun XpLine(label: String, quarters: Long, bold: Boolean = false, plus: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 13.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(
            (if (plus && quarters > 0) "+" else "") + XpRules.formatQuarters(quarters) + " XP",
            fontSize = 13.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@Composable
private fun StatTile(emoji: String, label: String, value: String, modifier: Modifier) {
    Column(
        modifier = modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(emoji, fontSize = 18.sp)
        Text(value, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------------------------------------------------------------------------------------------------- shared bits

@Composable
private fun HeroStat(emoji: String, label: String, value: String) {
    Column {
        Text("$emoji $value", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text(label, color = Color(0xCCFFFFFF), fontSize = 10.sp)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun <T> TwoColumnGrid(items: List<T>, content: @Composable (T, Modifier) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(2).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowItems.forEach { item -> content(item, Modifier.weight(1f)) }
                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Pill(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier.clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
            .border(1.5.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, shape)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        if (subtitle != null) Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------------------------------------------------------------------------------------------------- entry card

/** The "Spot the Impostor" card shown on the Home screen and at the top of the Practice tab. */
@Composable
fun SpotImpostorEntryCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String = "spot_impostor_entry",
) {
    Card(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).testTag(tag),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CharacterSprite(ImpostorCharacter.PURPLE_KING, 48.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "স্পট দ্য ইম্পোস্টর",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = "৪টির মধ্যে ১টি ভুল তথ্য খুঁজে বের করো — সোলো অথবা ২–৪ জনের মাল্টিপ্লেয়ার",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}
