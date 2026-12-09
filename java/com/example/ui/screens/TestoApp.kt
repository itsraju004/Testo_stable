package com.example.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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

private data class TopLevelTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val topLevelTabs = listOf(
    TopLevelTab(ROUTE_HOME, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    TopLevelTab(ROUTE_PRACTICE, R.string.nav_practice, Icons.Rounded.Quiz, Icons.Outlined.Quiz, "nav_practice"),
    TopLevelTab(ROUTE_MOCK_HUB, R.string.nav_mocks, Icons.Rounded.Timer, Icons.Outlined.Timer, "nav_mocks"),
    TopLevelTab(ROUTE_LEADERBOARD, R.string.nav_leaderboard, Icons.Rounded.EmojiEvents, Icons.Outlined.EmojiEvents, "nav_leaderboard"),
    TopLevelTab(ROUTE_PROGRESS, R.string.nav_progress, Icons.Rounded.Person, Icons.Outlined.Person, "nav_progress"),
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
                    )
                }
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val subjectProgressState by viewModel.subjectProgressState.collectAsStateWithLifecycle()
    val mockAttemptsState by viewModel.mockAttemptsState.collectAsStateWithLifecycle()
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

    // The name / avatar chosen by the user (stored in the profile) always wins over the sign-in name.
    val ownProfile = (profileState as? UiState.Success)?.data
    val effectiveName = ownProfile?.displayName?.takeIf { it.isNotBlank() } ?: displayName
    val myAvatarId = ownProfile?.avatarId

    var showResultReview by remember { mutableStateOf(false) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showAboutScreen by remember { mutableStateOf(false) }
    var showQuestionManager by remember { mutableStateOf(false) }
    var pendingTabRoute by remember { mutableStateOf<String?>(null) }

    // Created before any full-screen overlay (profile, about, mock...) so the selected tab
    // is kept when the user comes back from an overlay.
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
    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBannerMessage()
        }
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
                CircularProgressIndicator(color = com.example.ui.theme.TestoCrimson)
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
        return
    }

    if (showAboutScreen) {
        AboutScreen(onClose = { showAboutScreen = false })
        return
    }

    val viewing = viewedUser
    if (viewing != null) {
        UserProfileScreen(
            entry = viewing,
            progressState = viewedUserProgress,
            onClose = viewModel::closeUserProfile,
        )
        return
    }

    if (showSettingsSheet) {
        val profile = (profileState as? UiState.Success)?.data
        SettingsSheet(
            isGuest = isGuest,
            displayName = effectiveName,
            avatarId = myAvatarId,
            photoUrl = photoUrl,
            activeClass = activeClass,
            activeGroup = activeGroup,
            currentGoal = (profile?.dailyGoal ?: 20L).toInt(),
            onOpenClassGroupSwitcher = viewModel::openClassGroupSwitcher,
            onUpdateDisplayName = viewModel::updateDisplayName,
            onUpdateAvatar = viewModel::updateAvatar,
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

    // Leaving Practice in the middle of a session needs a confirmation.
    val practiceInProgress = practiceState.sessionAnswered > 0 && !practiceState.sessionFinished

    fun onTabSelected(route: String) {
        if (currentRoute == ROUTE_PRACTICE && route != ROUTE_PRACTICE && practiceInProgress) {
            pendingTabRoute = route
        } else {
            navigateTab(route)
        }
    }

    // System back inside a practice session returns to the subject picker
    // (with a confirmation if the session is half-way through).
    BackHandler(enabled = currentRoute == ROUTE_PRACTICE && practiceState.started) {
        if (practiceInProgress) pendingTabRoute = ROUTE_PRACTICE else viewModel.exitPractice()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        // Solid, theme-aware app canvas: no frosted or blurred overlays.
        com.example.ui.components.GlassBackground()

        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = if (com.example.ui.theme.LocalDarkTheme.current) com.example.ui.theme.GlassSurface.copy(alpha = 0.92f) else MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                    ) {
                        topLevelTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(id = tab.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(id = tab.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag),
                            )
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
                                onClick = { navigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(id = tab.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(id = tab.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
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
                                onQuickPractice = { subjectId ->
                                    viewModel.startPractice(subjectId = subjectId, mode = PracticeMode.ALL)
                                    navigateTab(ROUTE_PRACTICE)
                                },
                                onStartMockTemplate = { template ->
                                    viewModel.startMockTemplate(template)
                                },
                                onOpenMockHub = { navigateTab(ROUTE_MOCK_HUB) },
                                onOpenQuestionManager = { showQuestionManager = true },
                                onOpenLeaderboard = { navigateTab(ROUTE_LEADERBOARD) },
                                onPostUpdate = viewModel::postUpdate,
                                onDeleteUpdate = viewModel::deleteUpdate,
                            )
                        }

                        composable(ROUTE_PRACTICE) {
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
                                    )
                                },
                                onGoToMockTests = { navigateTab(ROUTE_MOCK_HUB) },
                            )
                        }

                        composable(ROUTE_MOCK_HUB) {
                            MockTestHubScreen(
                                activeClass = activeClass,
                                activeGroup = activeGroup,
                                mergedQuestions = mergedQuestions,
                                onOpenClassGroupSwitcher = viewModel::openClassGroupSwitcher,
                                onStartMockTemplate = viewModel::startMockTemplate,
                                onStartCustomMock = viewModel::startCustomMock,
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
                                bookmarksState = bookmarksState,
                                onOpenClassGroupSwitcher = viewModel::openClassGroupSwitcher,
                                onOpenBookmarksPractice = {
                                    viewModel.startPractice(subjectId = "all", mode = PracticeMode.BOOKMARKS)
                                    navigateTab(ROUTE_PRACTICE)
                                },
                                onOpenMistakesPractice = {
                                    viewModel.startPractice(subjectId = "all", mode = PracticeMode.MISTAKES)
                                    navigateTab(ROUTE_PRACTICE)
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
            }
        }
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
            onOpenQuestionContributions = { showQuestionManager = true },
            onOpenSettings = { showSettingsSheet = true },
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
                    colors = ButtonDefaults.buttonColors(containerColor = com.example.ui.theme.TestoCrimson),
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
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WorkspacePremium,
                    contentDescription = null,
                    tint = com.example.ui.theme.TestoGold,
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
                    colors = ButtonDefaults.buttonColors(containerColor = com.example.ui.theme.TestoEmerald),
                ) {
                    Text("অসাধারণ!")
                }
            },
        )
    }
}
