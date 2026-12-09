package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.QuestionBank
import com.example.model.StudyClass
import com.example.model.StudyGroup
import com.example.ui.components.AvatarImage
import com.example.ui.components.AvatarPicker
import com.example.ui.theme.TestoCrimson
import com.example.ui.theme.TestoEmerald
import com.example.ui.theme.TestoGold

@Composable
fun OnboardingScreen(
    displayName: String,
    initialClass: StudyClass?,
    initialGroup: StudyGroup?,
    isSwitcherMode: Boolean,
    onConfirmSelection: (StudyClass, StudyGroup, String, String?) -> Unit,
    onDismiss: (() -> Unit)? = null,
) {
    if (isSwitcherMode && onDismiss != null) {
        BackHandler(onBack = onDismiss)
    }

    var selectedClass by remember(initialClass, isSwitcherMode) { mutableStateOf(initialClass) }
    var selectedGroup by remember(initialGroup, isSwitcherMode) { mutableStateOf(initialGroup) }

    // Name + avatar are collected together with the class selection on first sign-in.
    var nameInput by remember {
        mutableStateOf(
            displayName.takeUnless { it == "Student" || it == "Guest Student" }.orEmpty()
        )
    }
    var avatarId by remember { mutableStateOf<String?>(null) }
    val stepLabels = listOf("ধাপ ১", "ধাপ ২", "ধাপ ৩")
    val stepOffset = if (isSwitcherMode) 0 else 1
    val greetName = nameInput.trim().substringBefore(" ").ifBlank { "শিক্ষার্থী" }

    val previewCount = remember(selectedClass, selectedGroup) {
        val cls = selectedClass
        val grp = selectedGroup
        if (cls != null && grp != null) QuestionBank.subjectsFor(cls, grp).size else 0
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.background)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Top bar with Testo logo + optional close in switcher mode
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = MaterialTheme.colorScheme.onSurface,
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.testo_logo),
                                contentDescription = stringResource(id = R.string.cd_testo_logo),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .width(74.dp)
                                    .height(38.dp)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (isSwitcherMode) "ক্লাস ও বিভাগ পরিবর্তন" else "স্বাগতম, $greetName!",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "আপনার সিলেবাস অনুযায়ী MCQ সাজাতে নিচের ধাপ সম্পন্ন করুন",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (isSwitcherMode && onDismiss != null) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("close_onboarding_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(id = R.string.cd_back),
                            )
                        }
                    }
                }
            }

            // Name + Avatar (first-time setup only)
            if (!isSwitcherMode) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        StepHeaderPill(
                            stepNumber = stepLabels[0],
                            title = "আপনার নাম লিখুন ও অ্যাভাটার বেছে নিন",
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            AvatarImage(
                                avatarId = avatarId,
                                fallbackName = nameInput,
                                size = 72.dp,
                            )
                            OutlinedTextField(
                                value = nameInput,
                                onValueChange = { nameInput = it.take(40) },
                                label = { Text("আপনার নাম") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("onboarding_name_field"),
                            )
                        }
                        Text(
                            text = "অ্যাভাটার বেছে নিন (ঐচ্ছিক) — পরে সেটিংস থেকেও বদলাতে পারবেন",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        AvatarPicker(
                            selectedId = avatarId,
                            onSelect = { avatarId = it },
                        )
                    }
                }
            }

            // Select Class
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StepHeaderPill(
                        stepNumber = stepLabels[stepOffset],
                        title = "আপনার শ্রেণি / পর্যায় নির্বাচন করুন (Select Class)",
                    )

                    StudyClass.entries.forEach { studyClass ->
                        val isSelected = selectedClass == studyClass
                        val icon: ImageVector = when (studyClass) {
                            StudyClass.SSC -> Icons.Rounded.MenuBook
                            StudyClass.HSC -> Icons.Rounded.School
                            StudyClass.ADMISSION -> Icons.Rounded.WorkspacePremium
                        }
                        val accent: Color = when (studyClass) {
                            StudyClass.SSC -> Color(0xFF2563EB)
                            StudyClass.HSC -> TestoCrimson
                            StudyClass.ADMISSION -> Color(0xFFD97706)
                        }

                        SelectableOnboardingCard(
                            title = studyClass.banglaLabel,
                            subtitle = studyClass.subtitle,
                            icon = icon,
                            accent = accent,
                            selected = isSelected,
                            testTag = "class_card_${studyClass.id}",
                            onClick = { selectedClass = studyClass },
                        )
                    }
                }
            }

            // Step 2: Select Group (revealed once Class is chosen)
            item {
                AnimatedVisibility(
                    visible = selectedClass != null,
                    enter = fadeIn() + expandVertically(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        StepHeaderPill(
                            stepNumber = stepLabels[stepOffset + 1],
                            title = "আপনার বিভাগ নির্বাচন করুন (Select Group)",
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            StudyGroup.entries.forEach { group ->
                                val isSelected = selectedGroup == group
                                val accent = if (group == StudyGroup.SCIENCE) {
                                    Color(0xFF0284C7)
                                } else {
                                    Color(0xFF7C3AED)
                                }
                                val icon = if (group == StudyGroup.SCIENCE) {
                                    Icons.Rounded.Science
                                } else {
                                    Icons.Rounded.AutoStories
                                }

                                SelectableGroupCard(
                                    title = group.banglaLabel,
                                    subtitle = group.subtitle,
                                    icon = icon,
                                    accent = accent,
                                    selected = isSelected,
                                    testTag = "group_card_${group.id}",
                                    onClick = { selectedGroup = group },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            // Summary + Continue Button
            item {
                val chosenClass = selectedClass
                val chosenGroup = selectedGroup
                val canContinue = chosenClass != null && chosenGroup != null &&
                    (isSwitcherMode || nameInput.trim().length >= 2)

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AnimatedVisibility(visible = canContinue) {
                        if (chosenClass != null && chosenGroup != null) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = TestoEmerald.copy(alpha = 0.1f),
                                border = BorderStroke(1.dp, TestoEmerald.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = TestoEmerald,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "${chosenClass.label} • ${chosenGroup.label} প্রস্তুত!",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = buildString {
                                                append("মোট $previewCount টি বিষয়")
                                                if (chosenClass == StudyClass.HSC || chosenClass == StudyClass.ADMISSION) {
                                                    append(" (সাধারণ জ্ঞান / GK সহ)")
                                                }
                                                append(" · বাংলা ও ইংরেজি MCQ")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (chosenClass != null && chosenGroup != null) {
                                onConfirmSelection(chosenClass, chosenGroup, nameInput.trim(), avatarId)
                            }
                        },
                        enabled = canContinue,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = TestoCrimson),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("onboarding_continue_button"),
                    ) {
                        Text(
                            text = if (isSwitcherMode) "পরিবর্তন সেভ করুন (Continue)" else "অনুশীলন শুরু করুন (Start Practicing)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun StepHeaderPill(stepNumber: String, title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            color = TestoCrimson,
            shape = RoundedCornerShape(8.dp),
        ) {
            Text(
                text = stepNumber,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun SelectableOnboardingCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) accent.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) accent else MaterialTheme.colorScheme.outline,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Selected",
                    tint = accent,
                    modifier = Modifier.size(24.dp),
                )
            } else {
                Surface(
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.size(22.dp),
                ) {}
            }
        }
    }
}

@Composable
private fun SelectableGroupCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) accent.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) accent else MaterialTheme.colorScheme.outline,
        ),
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accent.copy(alpha = 0.14f),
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

                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = accent,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    minLines = 2,
                )
            }
        }
    }
}
