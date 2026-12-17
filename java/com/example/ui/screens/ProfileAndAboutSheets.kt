package com.example.ui.screens

import com.example.ui.components.NextMilestoneBlock
import com.example.ui.components.QuizCreatorBadge
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.CommunityConfig
import com.example.model.StudyClass
import com.example.model.StudyGroup
import com.example.ui.components.AvatarImage
import com.example.ui.components.AvatarPicker
import com.example.ui.theme.LocalSetThemeMode
import com.example.ui.theme.LocalThemeMode
import com.example.ui.theme.SemanticEmerald
import com.example.ui.theme.SemanticAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSheet(
    displayName: String,
    email: String?,
    photoUrl: String?,
    avatarId: String?,
    isGuest: Boolean,
    activeClass: StudyClass,
    activeGroup: StudyGroup,
    xp: Long,
    approvedQuestionsCount: Long,
    questionsAddedCount: Long,
    badges: List<String>,
    onOpenQuestionContributions: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    // Used to pick the next upcoming milestone (all optional so existing callers keep working).
    streakDays: Long = 0L,
    totalCorrect: Long = 0L,
    examsCompleted: Long = 0L,
    // Shortcuts of the profile menu (all optional so existing callers keep working).
    onOpenFriends: () -> Unit = {},
    onOpenAchievementFeed: () -> Unit = {},
    onOpenMistakesAccuracy: () -> Unit = {},
    onOpenMockHistory: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
    onOpenAppSettings: () -> Unit = {},
    onSignInWithGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit,
) {
    val hasQuizCreatorBadge = CommunityConfig.BADGE_QUIZ_CREATOR in badges ||
        approvedQuestionsCount >= CommunityConfig.QUIZ_CREATOR_MILESTONE
    val contributionProgress = (approvedQuestionsCount.toFloat() / CommunityConfig.QUIZ_CREATOR_MILESTONE.toFloat())
        .coerceIn(0f, 1f)

    // Opens fully and scrolls, so nothing is cut off when the screen is short (landscape / small phones).
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarImage(
                    avatarId = avatarId,
                    fallbackName = displayName,
                    size = 56.dp,
                    photoUrl = photoUrl,
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(text = displayName, style = MaterialTheme.typography.titleLarge)
                        if (hasQuizCreatorBadge) {
                            QuizCreatorBadge()
                        }
                    }
                    if (!email.isNullOrBlank()) {
                        Text(
                            text = email,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.WorkspacePremium,
                            contentDescription = null,
                            tint = SemanticAmber,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "$xp XP · ${activeClass.banglaLabel} (${activeGroup.banglaLabel})",
                            style = MaterialTheme.typography.labelMedium,
                            color = SemanticAmber,
                        )
                    }
                }
            }

            // Quiz Creator Badge & Contribution Progress Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        onDismiss()
                        onOpenQuestionContributions()
                    }
                    .testTag("profile_quiz_creator_card"),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NextMilestoneBlock(
                        streakDays = streakDays,
                        totalCorrect = totalCorrect,
                        examsCompleted = examsCompleted,
                        approvedQuestions = approvedQuestionsCount,
                        hasQuizCreatorBadge = hasQuizCreatorBadge,
                    )
                    Text(
                        text = if (isGuest) {
                            "প্রশ্ন জমা ও +${CommunityConfig.APPROVED_QUESTION_XP_REWARD} XP পেতে Google সাইন-ইন করুন।"
                        } else {
                            "মোট জমা: $questionsAddedCount · অনুমোদিত: $approvedQuestionsCount (+${CommunityConfig.APPROVED_QUESTION_XP_REWARD} XP/প্রশ্ন)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            ProfileMenuOptionCard(
                icon = Icons.Rounded.People,
                accent = MaterialTheme.colorScheme.primary,
                title = "বন্ধু",
                subtitle = "বন্ধুতালিকা, অনুরোধ ও বন্ধু খোঁজা",
                testTag = "profile_menu_friends",
                onClick = {
                    onDismiss()
                    onOpenFriends()
                },
            )

            ProfileMenuOptionCard(
                icon = Icons.Rounded.EmojiEvents,
                accent = SemanticAmber,
                title = "অ্যাচিভমেন্ট ফিড",
                subtitle = "বন্ধুদের অর্জন, লাইক ও মন্তব্য",
                testTag = "profile_menu_achievement_feed",
                onClick = {
                    onDismiss()
                    onOpenAchievementFeed()
                },
            )

            ProfileMenuOptionCard(
                icon = Icons.Rounded.BarChart,
                accent = MaterialTheme.colorScheme.error,
                title = "ভুল প্রশ্ন ও অ্যাকুরেসি",
                subtitle = "বুকমার্ক, ভুল প্রশ্ন ও বিষয়ভিত্তিক সঠিকতা",
                testTag = "profile_menu_mistakes_accuracy",
                onClick = {
                    onDismiss()
                    onOpenMistakesAccuracy()
                },
            )

            ProfileMenuOptionCard(
                icon = Icons.Rounded.History,
                accent = MaterialTheme.colorScheme.primary,
                title = "মক টেস্ট হিস্ট্রি",
                subtitle = "আগের সব মক টেস্ট ও রিভিউ",
                testTag = "profile_menu_mock_history",
                onClick = {
                    onDismiss()
                    onOpenMockHistory()
                },
            )

            ProfileMenuOptionCard(
                icon = Icons.Rounded.CalendarMonth,
                accent = SemanticEmerald,
                title = "ক্যালেন্ডার",
                subtitle = "স্ট্রিক ক্যালেন্ডার ও স্ট্রিক ফ্রিজ",
                testTag = "profile_menu_calendar",
                onClick = {
                    onDismiss()
                    onOpenCalendar()
                },
            )

            ProfileMenuOptionCard(
                icon = Icons.Rounded.Palette,
                accent = MaterialTheme.colorScheme.primary,
                title = "অ্যাপ সেটিংস",
                subtitle = "থিম (সিস্টেম / লাইট / ডার্ক)",
                testTag = "profile_menu_app_settings",
                onClick = {
                    onDismiss()
                    onOpenAppSettings()
                },
            )

            ProfileMenuOptionCard(
                icon = Icons.Rounded.Settings,
                accent = MaterialTheme.colorScheme.primary,
                title = stringResource(id = R.string.profile_settings),
                subtitle = "নাম, অ্যাভাটার, শ্রেণি ও বিভাগ, দৈনিক লক্ষ্য",
                testTag = "profile_settings_button",
                onClick = {
                    onDismiss()
                    onOpenSettings()
                },
            )

            ProfileMenuOptionCard(
                icon = Icons.Rounded.Info,
                accent = MaterialTheme.colorScheme.primary,
                title = stringResource(id = R.string.profile_about),
                subtitle = "Testo সম্পর্কে",
                testTag = "profile_about_button",
                onClick = {
                    onDismiss()
                    onOpenAbout()
                },
            )

            if (isGuest) {
                Button(
                    onClick = {
                        onDismiss()
                        onSignInWithGoogle()
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("guest_sign_in_button"),
                ) {
                    Text(stringResource(id = R.string.sign_in_with_google))
                }
            } else {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onSignOut()
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(id = R.string.sign_out))
                }
            }

            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Text("Close")
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun ProfileMenuOptionCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.12f),
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Which part of the settings page is shown: everything, only the profile part, or only the app (theme) part. */
enum class SettingsMode { ALL, PROFILE, APP }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    isGuest: Boolean,
    displayName: String,
    avatarId: String?,
    photoUrl: String? = null,
    activeClass: StudyClass,
    activeGroup: StudyGroup,
    currentGoal: Int,
    mode: SettingsMode = SettingsMode.ALL,
    onOpenClassGroupSwitcher: () -> Unit,
    onUpdateDisplayName: (String) -> Unit,
    onUpdateAvatar: (String) -> Unit,
    onUpdateDailyGoal: (Int) -> Unit,
    onSignInWithGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit,
    institution: String = "",
    onUpdateInstitution: (String) -> Unit = {},
) {
    var nameDraft by remember(displayName) { mutableStateOf(displayName) }
    var institutionDraft by remember(institution) { mutableStateOf(institution) }
    val themeMode = LocalThemeMode.current
    val setThemeMode = LocalSetThemeMode.current

    // Full-screen page (not a bottom sheet) so it can't be swiped away by accident.
    BackHandler(onBack = onDismiss)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("settings_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(id = R.string.cd_back),
                        )
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (mode == SettingsMode.APP) "অ্যাপ সেটিংস" else stringResource(id = R.string.profile_settings),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {

            if (mode != SettingsMode.PROFILE) {
            // App appearance: system, light and dark are available from Settings.
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("অ্যাপের থিম", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "আপনার পছন্দমতো Light, Dark অথবা ফোনের System theme ব্যবহার করুন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (mode, label) ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { setThemeMode(mode) },
                                label = { Text(label) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("🔊 সাউন্ড ইফেক্ট", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "সঠিক/ভুল উত্তর ও বিড়ালে ট্যাপ করলে শব্দ হবে",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    androidx.compose.material3.Switch(
                        checked = com.example.audio.SoundEffects.enabled,
                        onCheckedChange = { com.example.audio.SoundEffects.updateEnabled(it) },
                        modifier = Modifier.testTag("settings_sound_switch"),
                    )
                }
            }

            }

            if (mode != SettingsMode.APP) {
            // Name + avatar
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("আপনার Avatar ও নাম", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "নিচের গ্যালারি থেকে যেকোনো Avatar বেছে নিন। নির্বাচন করলেই প্রোফাইলে সেভ হবে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AvatarImage(
                        avatarId = avatarId,
                        fallbackName = nameDraft.ifBlank { displayName },
                        size = 64.dp,
                        photoUrl = photoUrl,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = nameDraft,
                            onValueChange = { nameDraft = it.take(40) },
                            label = { Text("আপনার নাম") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_name_field"),
                        )
                        Button(
                            onClick = { onUpdateDisplayName(nameDraft) },
                            enabled = nameDraft.trim().length >= 2 && nameDraft.trim() != displayName.trim(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.testTag("settings_save_name_button"),
                        ) {
                            Text("নাম সেভ করুন")
                        }
                    }
                }
                AvatarPicker(
                    selectedId = avatarId,
                    onSelect = onUpdateAvatar,
                )
            }

            // Institution: shown on the profile everyone can open.
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("প্রতিষ্ঠান", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "আপনার স্কুল/কলেজ/কোচিংয়ের নাম। এটি আপনার প্রোফাইলে সবাই দেখতে পাবে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = institutionDraft,
                    onValueChange = { institutionDraft = it.take(80) },
                    label = { Text("প্রতিষ্ঠানের নাম") },
                    placeholder = { Text("যেমন: ঢাকা কলেজ") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_institution_field"),
                )
                Button(
                    onClick = { onUpdateInstitution(institutionDraft) },
                    enabled = institutionDraft.trim() != institution.trim(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.testTag("settings_save_institution_button"),
                ) {
                    Text(if (institutionDraft.isBlank() && institution.isNotBlank()) "মুছে ফেলুন" else "প্রতিষ্ঠান সেভ করুন")
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "বর্তমান শ্রেণি ও বিভাগ",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${activeClass.banglaLabel} · ${activeGroup.banglaLabel}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenClassGroupSwitcher()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("profile_change_class_group_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(id = R.string.change_class_group))
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Daily Study Target", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(10, 20, 30, 50).forEach { goal ->
                        FilterChip(
                            selected = currentGoal == goal,
                            onClick = { onUpdateDailyGoal(goal) },
                            label = { Text("$goal Qs") },
                        )
                    }
                }
            }

            }

            if (mode == SettingsMode.ALL) {
            if (isGuest) {
                Button(
                    onClick = {
                        onDismiss()
                        onSignInWithGoogle()
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("settings_sign_in_button"),
                ) {
                    Text(stringResource(id = R.string.sign_in_with_google))
                }
            } else {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onSignOut()
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("settings_sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(id = R.string.sign_out))
                }
            }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
fun AboutScreen(
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .testTag("about_screen"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
        ) {
            Image(
                painter = painterResource(id = R.drawable.about_owner_testo),
                contentDescription = stringResource(id = R.string.cd_about_owner),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("about_owner_image"),
            )

            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(48.dp)
                    .testTag("about_close_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(id = R.string.cd_back),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
