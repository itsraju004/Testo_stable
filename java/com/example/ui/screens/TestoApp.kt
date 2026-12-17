package com.example.ui.screens

import com.example.ui.components.PurpoMilestoneDialog
import com.example.model.hasQuizCreatorBadge
import android.content.Context
import androidx.activity.compose.BackHandler
import com.example.data.SocialRepository
import com.example.data.BattleRepository
import com.example.data.ImpostorRoomRepository
import com.example.data.AdminContentRepository
import com.example.curriculum.Curriculum
import com.example.data.QuestionBank
import com.example.model.mergeMockTemplates
import com.example.ui.components.AvatarAdminActions
import com.example.ui.components.LocalAvatarAdmin
import com.example.ui.components.LocalProfilePhoto
import com.example.ui.components.ProfilePhotoActions
import com.example.model.Difficulty
import com.example.model.PracticeLimits
import com.example.model.UserPhotoRules
import com.example.viewmodel.BattleViewModel
import com.example.viewmodel.ImpostorRoomViewModel
import com.example.viewmodel.ContentViewModel
import androidx.compose.runtime.CompositionLocalProvider
import com.example.model.FriendStatus
import com.example.model.LeaderboardEntry
import com.example.model.NotificationTypes
import com.example.viewmodel.SocialViewModel
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.auth.AuthScreen
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOut
import com.example.data.TestoRepository
import com.example.model.UiState
import com.example.ui.components.GlassBackground
import com.example.ui.theme.SemanticEmerald
import com.example.viewmodel.PracticeMode
import com.example.viewmodel.TestoViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

const val ROUTE_HOME = "home"
const val ROUTE_PRACTICE = "practice"
const val ROUTE_MOCK_HUB = "mock_hub"
const val ROUTE_LEADERBOARD = "leaderboard"
const val ROUTE_PROGRESS = "progress"

/** A practice session the student asked for, waiting for the "how many questions?" answer. */
private data class PracticeRequest(
    val subjectId: String,
    val difficulty: Difficulty?,
    val mode: PracticeMode,
    val chapterIds: Set<String> = emptySet(),
)

private data class TopLevelTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val topLevelTabs = listOf(
    TopLevelTab(ROUTE_HOME, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    TopLevelTab(ROUTE_PRACTICE, R.string.nav_practice, Icons.AutoMirrored.Rounded.MenuBook, Icons.AutoMirrored.Outlined.MenuBook, "nav_practice"),
    TopLevelTab(ROUTE_MOCK_HUB, R.string.nav_mocks, Icons.Rounded.FactCheck, Icons.Outlined.FactCheck, "nav_mocks"),
    TopLevelTab(ROUTE_LEADERBOARD, R.string.nav_leaderboard, Icons.Rounded.WorkspacePremium, Icons.Outlined.WorkspacePremium, "nav_leaderboard"),
    TopLevelTab(ROUTE_PROGRESS, R.string.nav_progress, Icons.Rounded.AccountCircle, Icons.Outlined.AccountCircle, "nav_progress"),
)

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    var currentUser by remember(auth) { mutableStateOf(auth.currentUser) }
    var isGuestMode by remember { mutableStateOf(false) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        currentUser = auth.currentUser
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user != null) {
        LaunchedEffect(user.uid) { isGuestMode = false }
        key(user.uid) {
            TestoMainApp(
                currentUserId = user.uid,
                displayName = user.displayName ?: user.email?.substringBefore("@") ?: "Student",
                email = user.email ?: user.phoneNumber,
                photoUrl = user.photoUrl?.toString(),
                isGuest = false,
                onAuthStateRefresh = { currentUser = auth.currentUser },
            )
        }
    } else if (isGuestMode) {
        key("guest_session") {
            TestoMainApp(
                currentUserId = "guest",
                displayName = "Guest Student",
                email = "Local session (not synced to cloud)",
                photoUrl = null,
                isGuest = true,
                onAuthStateRefresh = { currentUser = auth.currentUser },
            )
        }
    } else {
        AuthScreen(
            onAuthSuccess = {
                currentUser = auth.currentUser
            },
            onContinueAsGuest = { isGuestMode = true },
        )
    }
}

@Composable
private fun TestoMainApp(
    currentUserId: String,
    displayName: String,
    email: String?,
    photoUrl: String?,
    isGuest: Boolean,
    onAuthStateRefresh: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    if (!isGuest) com.example.push.PushSetup(userId = currentUserId)

    val viewModel: TestoViewModel = viewModel(
        key = if (isGuest) "guest_session" else currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val prefs = app.getSharedPreferences("testo_prefs", Context.MODE_PRIVATE)
                if (isGuest) {
                    TestoViewModel(
                        repository = null,
                        currentUserId = "guest",
                        initialDisplayName = displayName,
                        isGuest = true,
                        prefs = prefs,
                    )
                } else {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    TestoViewModel(
                        repository = TestoRepository(db),
                        currentUserId = currentUserId,
                        initialDisplayName = displayName,
                        isGuest = false,
                        prefs = prefs,
                        socialRepository = SocialRepository(db),
                    )
                }
            }
        }
    )

    val social: SocialViewModel = viewModel(
        key = "social_" + (if (isGuest) "guest_session" else currentUserId),
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                if (isGuest) {
                    SocialViewModel(repository = null, currentUserId = "guest")
                } else {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    SocialViewModel(
                        repository = SocialRepository(FirebaseFirestore.getInstance(databaseId)),
                        currentUserId = currentUserId,
                    )
                }
            }
        }
    )

    val battle: BattleViewModel = viewModel(
        key = "battle_" + (if (isGuest) "guest_session" else currentUserId),
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                if (isGuest) {
                    BattleViewModel(battleRepository = null, testoRepository = null, currentUserId = "guest")
                } else {
                    val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                    BattleViewModel(
                        battleRepository = BattleRepository(db),
                        testoRepository = TestoRepository(db),
                        currentUserId = currentUserId,
                    )
                }
            }
        }
    )

    // Spot the Impostor matches (Multiplayer, 2-4 players). Guests only get Solo, so their repository is null.
    val impostorRooms: ImpostorRoomViewModel = viewModel(
        key = "impostor_rooms_" + (if (isGuest) "guest_session" else currentUserId),
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                if (isGuest) {
                    ImpostorRoomViewModel(repository = null, currentUserId = "guest")
                } else {
                    val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                    ImpostorRoomViewModel(repository = ImpostorRoomRepository(db), currentUserId = currentUserId)
                }
            }
        }
    )

    val content: ContentViewModel = viewModel(
        key = "content_" + (if (isGuest) "guest_session" else currentUserId),
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                if (isGuest) {
                    ContentViewModel(repository = null, isAdmin = false)
                } else {
                    val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                    ContentViewModel(
                        repository = AdminContentRepository(db),
                        isAdmin = TestoRepository(db).isCurrentUserAdmin(),
                    )
                }
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val subjectProgressState by viewModel.subjectProgressState.collectAsStateWithLifecycle()
    val mockAttemptsState by viewModel.mockAttemptsState.collectAsStateWithLifecycle()
    val streakData by viewModel.streakData.collectAsStateWithLifecycle()
    val bookmarksState by viewModel.bookmarksState.collectAsStateWithLifecycle()
    val practiceState by viewModel.practiceState.collectAsStateWithLifecycle()
    val activeMock by viewModel.activeMock.collectAsStateWithLifecycle()
    val latestMockResult by viewModel.latestMockResult.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val activeClass by viewModel.activeClass.collectAsStateWithLifecycle()
    val activeGroup by viewModel.activeGroup.collectAsStateWithLifecycle()
    val isInitialProfileLoading by viewModel.isInitialProfileLoading.collectAsStateWithLifecycle()
    val needsOnboarding by viewModel.needsOnboarding.collectAsStateWithLifecycle()
    val isSwitchingClassGroup by viewModel.isSwitchingClassGroup.collectAsStateWithLifecycle()
    val mergedQuestions by viewModel.mergedQuestions.collectAsStateWithLifecycle()
    val mySubmissionsState by viewModel.mySubmissionsState.collectAsStateWithLifecycle()
    val pendingModerationState by viewModel.pendingModerationState.collectAsStateWithLifecycle()
    val newlyUnlockedBadge by viewModel.newlyUnlockedBadge.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val isLeaderboardRefreshing by viewModel.isLeaderboardRefreshing.collectAsStateWithLifecycle()
    val isQuestionActionBusy by viewModel.isQuestionActionBusy.collectAsStateWithLifecycle()
    val updatesState by viewModel.updatesState.collectAsStateWithLifecycle()
    val viewedUser by viewModel.viewedUser.collectAsStateWithLifecycle()
    val viewedUserProgress by viewModel.viewedUserProgress.collectAsStateWithLifecycle()

    val ownProfile = (profileState as? UiState.Success)?.data
    val effectiveName = ownProfile?.displayName?.takeIf { it.isNotBlank() } ?: displayName
    val myAvatarId = ownProfile?.avatarId
    var showResultReview by remember { mutableStateOf(false) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    // Profile-menu shortcuts: which stand-alone profile page is open (calendar / mistakes+accuracy / mock history)
    // and which half of the settings page the next "settings" tap opens. Stored as names so they survive rotation.
    var profileFocusName by rememberSaveable { mutableStateOf<String?>(null) }
    var settingsModeName by rememberSaveable { mutableStateOf(SettingsMode.ALL.name) }
    var showAboutScreen by remember { mutableStateOf(false) }
    var showQuestionManager by remember { mutableStateOf(false) }
    var pendingTabRoute by remember { mutableStateOf<String?>(null) }
    // Friends and the achievement feed are two separate screens, both reached from the Profile tab.
    var showFriends by remember { mutableStateOf(false) }
    var friendsTab by rememberSaveable { mutableStateOf(FRIENDS_TAB_LIST) }
    var showAchievementFeed by remember { mutableStateOf(false) }
    var pendingPractice by remember { mutableStateOf<PracticeRequest?>(null) }
    var showNotifications by remember { mutableStateOf(false) }

    val unreadNotifications by social.unreadNotificationCount.collectAsStateWithLifecycle()
    val incomingFriendRequests by social.incomingRequests.collectAsStateWithLifecycle()
    val socialBanner by social.banner.collectAsStateWithLifecycle()
    val friendIdSet by social.friendIds.collectAsStateWithLifecycle()
    val outgoingFriendRequests by social.outgoingRequests.collectAsStateWithLifecycle()
    val profileSocial by social.profileSocial.collectAsStateWithLifecycle()
    val commentsTarget by social.commentsTarget.collectAsStateWithLifecycle()
    val masteryContext by viewModel.masteryContext.collectAsStateWithLifecycle()
    val masteryPrompt by viewModel.masteryPrompt.collectAsStateWithLifecycle()

    val battleSession by battle.session.collectAsStateWithLifecycle()
    val battleInvites by battle.incomingInvites.collectAsStateWithLifecycle()
    val battleBanner by battle.banner.collectAsStateWithLifecycle()
    val cloudTemplates by content.mockTemplates.collectAsStateWithLifecycle()
    val contentBusy by content.busy.collectAsStateWithLifecycle()
    val contentBanner by content.banner.collectAsStateWithLifecycle()
    val friendList by social.friendList.collectAsStateWithLifecycle()
    var showBattleHub by remember { mutableStateOf(false) }
    // Knowledge Run (the 3-lane study runner): full-screen, opened from Home and from the Practice tab.
    var showKnowledgeRun by remember { mutableStateOf(false) }
    val knowledgeRunStats by viewModel.knowledgeRunStats.collectAsStateWithLifecycle()
    // Spot the Impostor (deduction mini-game): full-screen, opened from Home, the Practice tab or a friend's invitation.
    var showSpotImpostor by remember { mutableStateOf(false) }
    var impostorJoinRoomId by remember { mutableStateOf<String?>(null) }
    val impostorStats by viewModel.impostorStats.collectAsStateWithLifecycle()
    var battleFriendTarget by remember { mutableStateOf<BattleFriendTarget?>(null) }
    // Subject (+ chapters) chosen in Practice → "Battle"; null when the hub is opened any other way.
    var battlePresetSubject by remember { mutableStateOf<String?>(null) }
    var battlePresetChapters by remember { mutableStateOf<Set<String>>(emptySet()) }
    var dismissedInviteIds by remember { mutableStateOf(setOf<String>()) }

    val activeSubjectIds = remember(activeClass, activeGroup) {
        QuestionBank.subjectsFor(activeClass, activeGroup).map { it.id }.toSet()
    }
    val allMockTemplates = remember(activeClass, activeGroup, cloudTemplates, activeSubjectIds) {
        mergeMockTemplates(
            builtIn = QuestionBank.mockTemplatesFor(activeClass, activeGroup),
            cloud = cloudTemplates,
            studyClass = activeClass,
            availableSubjectIds = activeSubjectIds,
        )
    }
    val avatarAdminActions = remember(content) {
        if (content.isAdmin) AvatarAdminActions(onAdd = content::addAvatar, onDelete = content::deleteAvatar) else null
    }
    // Every signed-in student can pick their own picture from the gallery (guests have nowhere to store it).
    val profilePhotoActions = remember(content, currentUserId, isGuest) {
        if (isGuest) {
            null
        } else {
            UserPhotoRules.avatarIdFor(currentUserId)?.let { myPhotoId ->
                ProfilePhotoActions(myAvatarId = myPhotoId, onUpload = content::uploadMyPhoto)
            }
        }
    }

    LaunchedEffect(battleSession != null) {
        if (battleSession != null) {
            showBattleHub = false
            battleFriendTarget = null
        }
    }

    LaunchedEffect(effectiveName, myAvatarId) { social.setSelf(effectiveName, myAvatarId) }

    fun openProfileOf(userId: String, name: String, avatarId: String?) {
        if (userId == currentUserId) return
        social.resolveProfile(userId) { p ->
            viewModel.openUserProfile(
                LeaderboardEntry(
                    rank = 0,
                    userId = userId,
                    displayName = p?.displayName ?: name,
                    xp = p?.xp ?: 0L,
                    approvedQuestionsCount = p?.approvedQuestionsCount ?: 0L,
                    totalAnswered = p?.totalAnswered ?: 0L,
                    streakDays = p?.streakDays ?: 0L,
                    badges = p?.badges ?: emptyList(),
                    selectedClass = p?.selectedClass,
                    selectedGroup = p?.selectedGroup,
                    createdAtMillis = 0L,
                    isCurrentUser = false,
                    avatarId = p?.avatarId ?: avatarId,
                    totalCorrect = p?.totalCorrect ?: 0L,
                    institution = p?.institution?.takeIf { it.isNotBlank() },
                ),
            )
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME
    val snackbarHostState = remember { SnackbarHostState() }

    fun launchGuestGoogleSignIn() {
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthStateRefresh,
            onAuthError = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            },
            scope = scope,
            onAuthCancelled = {
                scope.launch { snackbarHostState.showSnackbar("Google সাইন-ইন সম্পন্ন হয়নি। আবার চেষ্টা করুন।") }
            },
        )
    }

    LaunchedEffect(socialBanner) {
        val msg = socialBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            social.clearBanner()
        }
    }

    LaunchedEffect(viewedUser?.userId) {
        val id = viewedUser?.userId
        if (id != null) social.loadProfile(id) else social.clearProfile()
    }

    // Shared dialogs / sheets: they sit above every full-screen overlay below.
    masteryPrompt?.let { prompt ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = viewModel::dismissMasteryPrompt,
            title = { Text("সব প্রশ্নের সঠিক উত্তর দিয়েছেন!") },
            text = {
                Text("“${prompt.examTitle}” এর ${prompt.totalQuestions} টি প্রশ্নের সবগুলোতেই আপনি সঠিক উত্তর দিয়েছেন। আবার অনুশীলনের জন্য প্রগতি রিসেট করবেন?")
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = viewModel::confirmMasteryReset,
                    modifier = Modifier.testTag("mastery_reset_confirm"),
                ) { Text("রিসেট করে আবার দিন") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = viewModel::dismissMasteryPrompt) { Text("এখন নয়") }
            },
        )
    }
    val openCommentsTarget = commentsTarget
    if (openCommentsTarget != null) {
        CommentsScreen(
            social = social,
            achievement = openCommentsTarget,
            canComment = social.canInteractWith(openCommentsTarget.userId, friendIdSet),
            myName = effectiveName,
            myAvatarId = myAvatarId,
            myHasCreatorBadge = ownProfile?.hasQuizCreatorBadge() == true,
        )
        return
    }

    val pendingInvite = battleInvites.firstOrNull { it.id !in dismissedInviteIds }
    if (!isGuest && pendingInvite != null && battleSession == null && !showBattleHub && activeMock == null) {
        BattleInviteDialog(
            room = pendingInvite,
            onAccept = { battle.acceptInvite(pendingInvite) },
            onDecline = {
                dismissedInviteIds = dismissedInviteIds + pendingInvite.id
                battle.declineInvite(pendingInvite)
            },
            onLater = { dismissedInviteIds = dismissedInviteIds + pendingInvite.id },
        )
    }

    LaunchedEffect(battleBanner) {
        val msg = battleBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            battle.clearBanner()
        }
    }

    LaunchedEffect(contentBanner) {
        val msg = contentBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            content.clearBanner()
        }
    }

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBannerMessage()
        }
    }

    // Purpo celebrates freshly unlocked badges (the snackbar above keeps working as before).
    val unlockedMilestones by viewModel.unlockedMilestones.collectAsStateWithLifecycle()
    if (unlockedMilestones.isNotEmpty()) {
        PurpoMilestoneDialog(
            titles = unlockedMilestones.map { it.titleBn },
            onDismiss = viewModel::clearUnlockedMilestones,
        )
    }

    LaunchedEffect(profileState, subjectProgressState, mockAttemptsState) {
        val err = (profileState as? UiState.Error)?.message
            ?: (subjectProgressState as? UiState.Error)?.message
            ?: (mockAttemptsState as? UiState.Error)?.message
        if (err != null) {
            snackbarHostState.showSnackbar(err)
        }
    }

    if (isInitialProfileLoading) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                Text(
                    text = "প্রোফাইল লোড হচ্ছে...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }

    if (needsOnboarding || isSwitchingClassGroup) {
        CompositionLocalProvider(
            LocalAvatarAdmin provides avatarAdminActions,
            LocalProfilePhoto provides profilePhotoActions,
        ) {
        Box(modifier = Modifier.fillMaxSize()) {
            OnboardingScreen(
                displayName = displayName,
                initialClass = if (isSwitchingClassGroup) activeClass else null,
                initialGroup = if (isSwitchingClassGroup) activeGroup else null,
                isSwitcherMode = isSwitchingClassGroup && !needsOnboarding,
                onConfirmSelection = { studyClass, studyGroup, chosenName, chosenAvatar ->
                    if (isSwitchingClassGroup && !needsOnboarding) {
                        viewModel.saveClassAndGroup(studyClass, studyGroup)
                    } else {
                        viewModel.completeOnboarding(chosenName, chosenAvatar, studyClass, studyGroup)
                    }
                },
                onDismiss = if (isSwitchingClassGroup && !needsOnboarding) {
                    viewModel::dismissClassGroupSwitcher
                } else null,
            )
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp),
            )
        }
        }
        return
    }

    // Battle screens sit above everything else once a battle exists.
    val liveBattle = battleSession
    if (liveBattle != null) {
        BattleFlowScreen(
            session = liveBattle,
            onAnswer = battle::answer,
            onCancelWaiting = battle::cancelWaiting,
            onLeave = battle::leave,
        )
        return
    }

    if (showKnowledgeRun) {
        KnowledgeRunScreen(
            activeClass = activeClass,
            activeGroup = activeGroup,
            displayName = effectiveName,
            avatarId = myAvatarId,
            photoUrl = photoUrl,
            profile = ownProfile,
            stats = knowledgeRunStats,
            poolVersion = mergedQuestions.size,
            subjectsFor = viewModel::knowledgeRunSubjects,
            questionsFor = viewModel::knowledgeRunQuestions,
            onFinishRun = viewModel::finishKnowledgeRun,
            onRefreshStats = viewModel::refreshKnowledgeRunStats,
            onClose = { showKnowledgeRun = false },
        )
        return
    }

    if (showSpotImpostor) {
        SpotImpostorScreen(
            activeClass = activeClass,
            activeGroup = activeGroup,
            displayName = effectiveName,
            avatarId = myAvatarId,
            profile = ownProfile,
            stats = impostorStats,
            poolVersion = mergedQuestions.size,
            friends = friendList,
            roomViewModel = impostorRooms,
            joinRoomId = impostorJoinRoomId,
            subjectsFor = viewModel::knowledgeRunSubjects,
            questionsFor = viewModel::knowledgeRunQuestions,
            onFinishGame = viewModel::finishSpotImpostor,
            onRefreshStats = {
                viewModel.refreshImpostorStats()
                viewModel.refreshKnowledgeRunStats()
            },
            onSelectCharacter = viewModel::setImpostorCharacter,
            onXpSeen = viewModel::noteImpostorXp,
            onClose = {
                showSpotImpostor = false
                impostorJoinRoomId = null
            },
        )
        return
    }

    if (showBattleHub) {
        BattleHubScreen(
            activeClass = activeClass,
            activeGroup = activeGroup,
            mergedQuestions = mergedQuestions,
            friends = friendList,
            presetFriend = battleFriendTarget,
            friendBattlesAvailable = battle.friendBattlesAvailable,
            invites = battleInvites,
            onStartBot = { subjectId, subjectName, subjectQuestions, pool ->
                battle.startBotBattle(subjectId, subjectName, subjectQuestions, pool, effectiveName, myAvatarId)
            },
            onChallengeFriend = { friend, subjectId, subjectName, subjectQuestions, pool ->
                battle.sendFriendBattle(
                    friendId = friend.userId,
                    friendName = friend.name,
                    friendAvatarId = friend.avatarId,
                    subjectId = subjectId,
                    subjectName = subjectName,
                    subjectQuestions = subjectQuestions,
                    pool = pool,
                    myName = effectiveName,
                    myAvatarId = myAvatarId,
                )
            },
            onAcceptInvite = battle::acceptInvite,
            onDeclineInvite = battle::declineInvite,
            onClose = {
                showBattleHub = false
                battleFriendTarget = null
                battlePresetSubject = null
                battlePresetChapters = emptySet()
            },
            initialSubjectId = battlePresetSubject,
            initialChapterIds = battlePresetChapters,
        )
        return
    }

    if (showAboutScreen) {
        AboutScreen(onClose = { showAboutScreen = false })
        return
    }

    val viewing = viewedUser
    if (viewing != null) {
        val status = social.statusOf(viewing.userId, friendIdSet, incomingFriendRequests, outgoingFriendRequests)
        UserProfileScreen(
            entry = viewing,
            progressState = viewedUserProgress,
            onClose = viewModel::closeUserProfile,
            social = profileSocial,
            friendStatus = if (isGuest) FriendStatus.SELF else status,
            currentUserId = currentUserId,
            canInteract = social.canInteractWith(viewing.userId, friendIdSet),
            onAddFriend = { social.sendFriendRequest(viewing.userId) },
            onAcceptFriend = { social.acceptFriendRequest(viewing.userId) },
            onCancelRequest = { social.cancelFriendRequest(viewing.userId) },
            onRemoveFriend = { social.removeFriend(viewing.userId) },
            onLikeAchievement = social::toggleLike,
            onCommentAchievement = social::openComments,
        )
        return
    }

    if (showNotifications) {
        NotificationsScreen(
            social = social,
            isGuest = isGuest,
            onOpenNotification = { n ->
                showNotifications = false
                if ((n.type == NotificationTypes.COMMENT || n.type == NotificationTypes.COMMENT_REPLY ||
                        n.type == NotificationTypes.ACHIEVEMENT_LIKE || n.type == NotificationTypes.COMMENT_LIKE ||
                        n.type == NotificationTypes.ACHIEVEMENT_SHARED) &&
                    !n.achievementId.isNullOrBlank()
                ) {
                    social.openCommentsById(n.achievementId)
                } else if (n.type == NotificationTypes.FRIEND_REQUEST) {
                    friendsTab = FRIENDS_TAB_LIST
                    showFriends = true
                } else if (n.type == NotificationTypes.BATTLE_REQUEST) {
                    battleFriendTarget = null
                    showBattleHub = true
                } else if (n.type == NotificationTypes.IMPOSTOR_INVITE && !n.battleId.isNullOrBlank()) {
                    // The invitation carries the room id; the game screen joins that lobby as it opens.
                    viewModel.refreshImpostorStats()
                    impostorJoinRoomId = n.battleId
                    showSpotImpostor = true
                }
            },
            onClose = { showNotifications = false },
        )
        return
    }

    if (showFriends) {
        FriendsScreen(
            social = social,
            isGuest = isGuest,
            selectedTab = friendsTab,
            onSelectTab = { friendsTab = it },
            onOpenProfile = ::openProfileOf,
            onClose = { showFriends = false },
            onChallengeFriend = { id, name, avatar ->
                battleFriendTarget = BattleFriendTarget(id, name, avatar)
                showFriends = false
                showBattleHub = true
            },
        )
        return
    }

    if (showAchievementFeed) {
        AchievementFeedScreen(
            social = social,
            isGuest = isGuest,
            myName = effectiveName,
            myAvatarId = myAvatarId,
            onOpenProfile = ::openProfileOf,
            onClose = { showAchievementFeed = false },
        )
        return
    }

    if (showSettingsSheet) {
        val profile = (profileState as? UiState.Success)?.data
        CompositionLocalProvider(
            LocalAvatarAdmin provides avatarAdminActions,
            LocalProfilePhoto provides profilePhotoActions,
        ) {
        SettingsSheet(
            isGuest = isGuest,
            displayName = effectiveName,
            avatarId = myAvatarId,
            photoUrl = photoUrl,
            activeClass = activeClass,
            activeGroup = activeGroup,
            currentGoal = (profile?.dailyGoal ?: 20L).toInt(),
            mode = SettingsMode.valueOf(settingsModeName),
            onOpenClassGroupSwitcher = viewModel::openClassGroupSwitcher,
            onUpdateDisplayName = viewModel::updateDisplayName,
            onUpdateAvatar = viewModel::updateAvatar,
            institution = profile?.institution.orEmpty(),
            onUpdateInstitution = viewModel::updateInstitution,
            onUpdateDailyGoal = viewModel::updateDailyGoal,
            onSignInWithGoogle = ::launchGuestGoogleSignIn,
            onSignOut = {
                signOut(
                    credentialManager = credentialManager,
                    scope = scope,
                    onSignOutComplete = onAuthStateRefresh,
                )
            },
            onDismiss = { showSettingsSheet = false },
        )
        }
        return
    }

    if (showQuestionManager) {
        val currentProfile = (profileState as? UiState.Success)?.data
        QuestionManagerScreen(
            activeClass = activeClass,
            activeGroup = activeGroup,
            currentUserId = currentUserId,
            isGuest = isGuest,
            isAdminUser = viewModel.isAdminUser,
            isBusy = isQuestionActionBusy,
            userProfile = currentProfile,
            mergedQuestions = mergedQuestions,
            mySubmissionsState = mySubmissionsState,
            pendingModerationState = pendingModerationState,
            onSignInWithGoogle = ::launchGuestGoogleSignIn,
            onSeedBuiltInQuestions = viewModel::seedBuiltInQuestionsToFirebase,
            onSubmitCommunityQuestion = viewModel::submitCommunityQuestion,
            onApprovePendingQuestion = viewModel::approvePendingQuestion,
            onRejectPendingQuestion = viewModel::rejectPendingQuestion,
            onSaveQuestion = viewModel::saveCloudQuestion,
            onDeleteQuestion = viewModel::deleteCloudQuestion,
            onClose = { showQuestionManager = false },
        )
        return
    }

    val liveMock = activeMock
    val review = latestMockResult
    if (liveMock != null) {
        MockSessionScreen(
            activeClass = activeClass,
            activeGroup = activeGroup,
            session = liveMock,
            onSelectOption = viewModel::selectMockOption,
            onJumpToQuestion = viewModel::jumpToMockQuestion,
            onToggleReview = viewModel::toggleMarkForReview,
            onSubmitExam = {
                viewModel.submitActiveMock(onSubmitted = { showResultReview = true })
            },
            onExitExam = viewModel::abandonActiveMock,
        )
        return
    }

    if (showResultReview && review != null) {
        MockResultScreen(
            review = review,
            onClose = { showResultReview = false },
        )
        return
    }

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    /**
     * Starts a practice session after asking how many questions the student wants. With only a handful of
     * matching questions there is nothing to choose, so those start straight away (all of them).
     */
    fun requestPractice(
        subjectId: String,
        difficulty: Difficulty? = null,
        mode: PracticeMode = PracticeMode.ALL,
        chapterIds: Set<String> = emptySet(),
    ) {
        // Practice always serves 10 questions, so there is no count prompt any more (custom counts: mock tests only).
        viewModel.startPractice(
            subjectId, difficulty, mode,
            questionLimit = PracticeLimits.SESSION_SIZE,
            chapterIds = chapterIds,
        )
        navigateTab(ROUTE_PRACTICE)
    }

    val practiceInProgress = practiceState.sessionAnswered > 0 && !practiceState.sessionFinished
    fun onTabSelected(route: String) {
        if (currentRoute == ROUTE_PRACTICE && route != ROUTE_PRACTICE && practiceInProgress) {
            pendingTabRoute = route
        } else {
            navigateTab(route)
        }
    }

    BackHandler(enabled = currentRoute == ROUTE_PRACTICE && practiceState.started) {
        if (practiceInProgress) pendingTabRoute = ROUTE_PRACTICE else viewModel.exitPractice()
    }

    // Stand-alone pages opened from the profile menu (Calendar / Mistakes + accuracy / Mock-test history).
    val profileFocus = profileFocusName?.let { name -> ProgressFocus.entries.firstOrNull { it.name == name } }
    if (profileFocus != null) {
        BackHandler { profileFocusName = null }
        val pageTitle = when (profileFocus) {
            ProgressFocus.CALENDAR -> "ক্যালেন্ডার"
            ProgressFocus.MISTAKES_ACCURACY -> "ভুল প্রশ্ন ও অ্যাকুরেসি"
            ProgressFocus.MOCK_HISTORY -> "মক টেস্ট হিস্ট্রি"
        }
        androidx.compose.material3.Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize().testTag("profile_focus_page"),
        ) {
            Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.material3.IconButton(
                        onClick = { profileFocusName = null },
                        modifier = Modifier.testTag("profile_focus_back"),
                    ) {
                        Icon(
                            imageVector = androidx.compose.material.icons.Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "ফিরে যান",
                        )
                    }
                    Text(
                        text = pageTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    ProgressScreen(
                        displayName = effectiveName,
                        photoUrl = photoUrl,
                        isGuest = isGuest,
                        activeClass = activeClass,
                        activeGroup = activeGroup,
                        leaderboardState = leaderboardState,
                        profileState = profileState,
                        subjectProgressState = subjectProgressState,
                        mockAttemptsState = mockAttemptsState,
                        streakData = streakData,
                        bookmarksState = bookmarksState,
                        focus = profileFocus,
                        onOpenClassGroupSwitcher = viewModel::openClassGroupSwitcher,
                        onOpenBookmarksPractice = {
                            profileFocusName = null
                            requestPractice("all", mode = PracticeMode.BOOKMARKS)
                        },
                        onOpenMistakesPractice = {
                            profileFocusName = null
                            requestPractice("all", mode = PracticeMode.MISTAKES)
                        },
                        onOpenAttemptReview = { attempt ->
                            viewModel.openAttemptReview(attempt)
                            showResultReview = true
                        },
                        onDeleteAttempt = viewModel::deleteMockAttempt,
                        onOpenProfileSheet = { showProfileSheet = true },
                        onOpenQuestionManager = { showQuestionManager = true },
                    )
                }
            }
        }
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        GlassBackground()
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    Column {
                        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                        ) {
                            topLevelTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { onTabSelected(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(id = tab.labelRes),
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(id = tab.labelRes),
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    modifier = Modifier.testTag(tab.testTag),
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        topLevelTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { onTabSelected(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(id = tab.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(id = tab.labelRes),
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_HOME,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 840.dp),
                    ) {
                        composable(ROUTE_HOME) {
ComicHost(
    activeClass = activeClass,
    activeGroup = activeGroup,
    questions = mergedQuestions,
    userId = currentUserId,
    isGuest = isGuest,
    isAdmin = viewModel.isAdminUser,
    onPractice = { subjectId, chapterIds ->
        requestPractice(subjectId, null, PracticeMode.ALL, chapterIds)
    },
) {
                            HomeScreen(
                                displayName = effectiveName,
                                photoUrl = photoUrl,
                                isGuest = isGuest,
                                activeClass = activeClass,
                                activeGroup = activeGroup,
                                mergedQuestions = mergedQuestions,
                                profileState = profileState,
                                subjectProgressState = subjectProgressState,
                                updatesState = updatesState,
                                isAdminUser = viewModel.isAdminUser,
                                isBusy = isQuestionActionBusy,
                                onOpenProfileSheet = { showProfileSheet = true },
                                onQuickPractice = { subjectId -> requestPractice(subjectId) },
                                onStartMockTemplate = { template ->
                                    viewModel.startMockTemplate(template)
                                },
                                onOpenMockHub = { navigateTab(ROUTE_MOCK_HUB) },
                                onOpenQuestionManager = { showQuestionManager = true },
                                onOpenLeaderboard = { navigateTab(ROUTE_LEADERBOARD) },
                                onPostUpdate = viewModel::postUpdate,
                                onSendPush = viewModel::sendPushToAll,
                                onDeleteUpdate = viewModel::deleteUpdate,
                                unreadNotifications = unreadNotifications,
                                onOpenNotifications = { showNotifications = true },
                                onOpenSocial = {
                                    friendsTab = FRIENDS_TAB_LIST
                                    showFriends = true
                                },
                                mockAttempts = (mockAttemptsState as? UiState.Success)?.data.orEmpty(),
                                bookmarks = (bookmarksState as? UiState.Success)?.data.orEmpty(),
                                pendingBattleInvites = battleInvites.size,
                                onOpenBattle = {
                                    battleFriendTarget = null
                                    battlePresetSubject = null
                                    battlePresetChapters = emptySet()
                                    showBattleHub = true
                                },
                                onOpenKnowledgeRun = {
                                    viewModel.refreshKnowledgeRunStats()
                                    showKnowledgeRun = true
                                },
                                onOpenSpotImpostor = {
                                    viewModel.refreshImpostorStats()
                                    impostorJoinRoomId = null
                                    showSpotImpostor = true
                                },
                                onPracticeMistakes = { requestPractice("all", mode = PracticeMode.MISTAKES) },
                                mockTemplatesOverride = allMockTemplates,
                                achievementFeed = if (isGuest || !social.isAvailable) null else {
                                    {
                                        HomeAchievementFeed(
                                            social = social,
                                            myName = effectiveName,
                                            myAvatarId = myAvatarId,
                                            myHasCreatorBadge = ownProfile?.hasQuizCreatorBadge() == true,
                                            onSeeAll = { showAchievementFeed = true },
                                            onOpenProfile = ::openProfileOf,
                                        )
                                    }
                                },
                            )
}
                        }
                        composable(ROUTE_PRACTICE) {
                            ComicHost(
                                activeClass = activeClass,
                                activeGroup = activeGroup,
                                questions = mergedQuestions,
                                userId = currentUserId,
                                isGuest = isGuest,
                                isAdmin = viewModel.isAdminUser,
                                onPractice = { subjectId, chapterIds ->
                                    requestPractice(subjectId, null, PracticeMode.ALL, chapterIds)
                                },
                            ) {
                            PracticeScreen(
                                activeClass = activeClass,
                                activeGroup = activeGroup,
                                practiceState = practiceState,
                                bookmarksState = bookmarksState,
                                mergedQuestions = mergedQuestions,
                                onBackToSubjects = {
                                    if (practiceInProgress) pendingTabRoute = ROUTE_PRACTICE
                                    else viewModel.exitPractice()
                                },
                                onOpenClassGroupSwitcher = viewModel::openClassGroupSwitcher,
                                onOpenQuestionManager = { showQuestionManager = true },
                                onSelectFilter = { subjectId, difficulty, mode ->
                                    viewModel.startPractice(subjectId, difficulty, mode)
                                },
                                onSelectOption = viewModel::selectPracticeOption,
                                onNextQuestion = viewModel::nextPracticeQuestion,
                                onToggleBookmark = viewModel::toggleBookmark,
                                onRestartSession = {
                                    viewModel.startPractice(
                                        practiceState.subjectFilter,
                                        practiceState.difficultyFilter,
                                        practiceState.mode,
                                        chapterIds = practiceState.chapterFilter,
                                    )
                                },
                                onGoToMockTests = { navigateTab(ROUTE_MOCK_HUB) },
                                onStartPractice = { subjectId, difficulty, mode, chapterIds ->
                                    requestPractice(subjectId, difficulty, mode, chapterIds)
                                },
                                onStartBattle = { subjectId, chapterIds ->
                                    battleFriendTarget = null
                                    battlePresetSubject = subjectId
                                    battlePresetChapters = chapterIds
                                    showBattleHub = true
                                },
                                onOpenKnowledgeRun = {
                                    viewModel.refreshKnowledgeRunStats()
                                    showKnowledgeRun = true
                                },
                                onOpenSpotImpostor = {
                                    viewModel.refreshImpostorStats()
                                    impostorJoinRoomId = null
                                    showSpotImpostor = true
                                },
                            )
                            }
                        }
                        composable(ROUTE_MOCK_HUB) {
                            MockTestHubScreen(
                                activeClass = activeClass,
                                activeGroup = activeGroup,
                                mergedQuestions = mergedQuestions,
                                onOpenClassGroupSwitcher = viewModel::openClassGroupSwitcher,
                                onStartMockTemplate = viewModel::startMockTemplate,
                                onStartCustomMock = viewModel::startCustomMock,
                                masteryContext = masteryContext,
                                onResetExamProgress = { key -> viewModel.resetExamProgress(key) },
                                cloudTemplates = cloudTemplates,
                                isAdmin = content.isAdmin,
                                adminBusy = contentBusy,
                                onAddTemplate = { title, subtitle, subjectId, count, minutes, negative, tag, classes ->
                                    content.addMockTemplate(title, subtitle, subjectId, count, minutes, negative, tag, classes) {}
                                },
                                onDeleteTemplate = content::deleteMockTemplate,
                            )
                        }
                        composable(ROUTE_LEADERBOARD) {
                            LeaderboardScreen(
                                activeClass = activeClass,
                                activeGroup = activeGroup,
                                isGuest = isGuest,
                                isRefreshing = isLeaderboardRefreshing,
                                leaderboardState = leaderboardState,
                                onRefresh = viewModel::refreshLeaderboard,
                                onSignInWithGoogle = ::launchGuestGoogleSignIn,
                                onOpenClassGroupSwitcher = viewModel::openClassGroupSwitcher,
                                onOpenUserProfile = viewModel::openUserProfile,
                            )
                        }
                        composable(ROUTE_PROGRESS) {
                            // Collected here (not at the top) so the feed is only listened to while this tab is open.
                            val feedState by social.feedState.collectAsStateWithLifecycle()
                            val friendsLoadState by social.friendsState.collectAsStateWithLifecycle()
                            val feedProfiles by social.profileCache.collectAsStateWithLifecycle()
                            ProgressScreen(
                                displayName = effectiveName,
                                photoUrl = photoUrl,
                                isGuest = isGuest,
                                activeClass = activeClass,
                                activeGroup = activeGroup,
                                leaderboardState = leaderboardState,
                                profileState = profileState,
                                subjectProgressState = subjectProgressState,
                                mockAttemptsState = mockAttemptsState,
                                streakData = streakData,
                                bookmarksState = bookmarksState,
                                onOpenClassGroupSwitcher = viewModel::openClassGroupSwitcher,
                                onOpenBookmarksPractice = { requestPractice("all", mode = PracticeMode.BOOKMARKS) },
                                onOpenMistakesPractice = { requestPractice("all", mode = PracticeMode.MISTAKES) },
                                onOpenAttemptReview = { attempt ->
                                    viewModel.openAttemptReview(attempt)
                                    showResultReview = true
                                },
                                onDeleteAttempt = viewModel::deleteMockAttempt,
                                onOpenProfileSheet = { showProfileSheet = true },
                                onOpenQuestionManager = { showQuestionManager = true },
                                friendCount = if (friendsLoadState is UiState.Success) friendList.size else null,
                                friends = friendList,
                                pendingFriendRequests = incomingFriendRequests.size,
                                feedState = feedState,
                                feedAuthorNameOf = { achievement ->
                                    if (achievement.userId == currentUserId) {
                                        effectiveName
                                    } else {
                                        feedProfiles[achievement.userId]?.displayName?.takeIf { it.isNotBlank() }
                                            ?: achievement.authorName
                                    }
                                },
                                onOpenFriends = {
                                    friendsTab = FRIENDS_TAB_LIST
                                    showFriends = true
                                },
                                onFindFriends = {
                                    friendsTab = FRIENDS_TAB_FIND
                                    showFriends = true
                                },
                                onOpenAchievementFeed = { showAchievementFeed = true },
                            )
                        }
                    }
                }
            }
        }
    }

    val practiceRequest = pendingPractice
    if (practiceRequest != null) {
        val available = viewModel.availablePracticeCount(
            practiceRequest.subjectId,
            practiceRequest.difficulty,
            practiceRequest.mode,
            practiceRequest.chapterIds,
        )
        val subjectLabel = when (practiceRequest.mode) {
            PracticeMode.BOOKMARKS -> "বুকমার্ক করা প্রশ্ন"
            PracticeMode.MISTAKES -> "ভুল প্রশ্ন"
            PracticeMode.ALL -> if (practiceRequest.subjectId == "all") {
                "সকল বিষয়"
            } else {
                QuestionBank.subjectsFor(activeClass, activeGroup)
                    .firstOrNull { it.id == practiceRequest.subjectId }?.name ?: "অনুশীলন"
            }
        }.let { label ->
            if (practiceRequest.mode == PracticeMode.ALL && practiceRequest.chapterIds.isNotEmpty()) {
                "$label · ${Curriculum.describe(practiceRequest.chapterIds)}"
            } else {
                label
            }
        }
        PracticeCountDialog(
            title = subjectLabel,
            available = available,
            initial = PracticeLimits.initialChoice(available, viewModel.rememberedPracticeCount()),
            onConfirm = { count ->
                pendingPractice = null
                viewModel.rememberPracticeCount(count)
                viewModel.startPractice(
                    subjectId = practiceRequest.subjectId,
                    difficulty = practiceRequest.difficulty,
                    mode = practiceRequest.mode,
                    questionLimit = count,
                    chapterIds = practiceRequest.chapterIds,
                )
                navigateTab(ROUTE_PRACTICE)
            },
            onDismiss = { pendingPractice = null },
        )
    }

    if (showProfileSheet) {
        val profile = (profileState as? UiState.Success)?.data
        ProfileSheet(
            displayName = effectiveName,
            email = email,
            photoUrl = photoUrl,
            avatarId = myAvatarId,
            isGuest = isGuest,
            activeClass = activeClass,
            activeGroup = activeGroup,
            xp = profile?.xp ?: 0L,
            approvedQuestionsCount = profile?.approvedQuestionsCount ?: 0L,
            questionsAddedCount = profile?.questionsAddedCount ?: 0L,
            badges = profile?.badges.orEmpty(),
            streakDays = profile?.streakDays ?: 0L,
            totalCorrect = profile?.totalCorrect ?: 0L,
            examsCompleted = ((mockAttemptsState as? UiState.Success)?.data?.size ?: 0).toLong(),
            onOpenQuestionContributions = { showQuestionManager = true },
            onOpenSettings = {
                settingsModeName = SettingsMode.PROFILE.name
                showSettingsSheet = true
            },
            onOpenAppSettings = {
                settingsModeName = SettingsMode.APP.name
                showSettingsSheet = true
            },
            onOpenFriends = {
                friendsTab = FRIENDS_TAB_LIST
                showFriends = true
            },
            onOpenAchievementFeed = { showAchievementFeed = true },
            onOpenMistakesAccuracy = { profileFocusName = ProgressFocus.MISTAKES_ACCURACY.name },
            onOpenMockHistory = { profileFocusName = ProgressFocus.MOCK_HISTORY.name },
            onOpenCalendar = { profileFocusName = ProgressFocus.CALENDAR.name },
            onOpenAbout = { showAboutScreen = true },
            onSignInWithGoogle = ::launchGuestGoogleSignIn,
            onSignOut = {
                signOut(
                    credentialManager = credentialManager,
                    scope = scope,
                    onSignOutComplete = onAuthStateRefresh,
                )
            },
            onDismiss = { showProfileSheet = false },
        )
    }

    val exitTargetRoute = pendingTabRoute
    if (exitTargetRoute != null) {
        AlertDialog(
            onDismissRequest = { pendingTabRoute = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("প্র্যাকটিস থেকে বের হবেন?") },
            text = {
                Text("আপনি প্র্যাকটিসের মাঝখানে আছেন। এখন বের হলে এই সেশনটি শেষ হয়ে যাবে। আপনি কি নিশ্চিত?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingTabRoute = null
                        viewModel.exitPractice()
                        if (exitTargetRoute != ROUTE_PRACTICE) navigateTab(exitTargetRoute)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("practice_exit_confirm"),
                ) {
                    Text("হ্যাঁ, বের হব")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingTabRoute = null },
                    modifier = Modifier.testTag("practice_exit_cancel"),
                ) {
                    Text("প্র্যাকটিস চালিয়ে যাব")
                }
            },
        )
    }

    if (newlyUnlockedBadge) {
        AlertDialog(
            onDismissRequest = viewModel::dismissBadgeCelebration,
            shape = RoundedCornerShape(24.dp),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WorkspacePremium,
                    contentDescription = null,
                    tint = SemanticEmerald,
                )
            },
            title = {
                Text("অভিনন্দন! 'Quiz Creator' ব্যাজ আনলক হয়েছে!")
            },
            text = {
                Text(
                    "আপনি ১০০টি অনুমোদিত MCQ প্রশ্ন অবদান রেখে 'Quiz Creator' ব্যাজ অর্জন করেছেন! আপনার প্রোফাইল ও প্রগ্রেস পেজে ব্যাজটি যুক্ত হয়েছে।"
                )
            },
            confirmButton = {
                Button(
                    onClick = viewModel::dismissBadgeCelebration,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) {
                    Text("অসাধারণ!")
                }
            },
        )
    }
}
