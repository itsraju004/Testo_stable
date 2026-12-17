package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AppUpdate
import com.example.model.UiState
import com.example.ui.theme.SemanticEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val NEW_UPDATE_WINDOW_MILLIS = 3L * 24L * 60L * 60L * 1000L

/**
 * "আপডেট" section shown on Home above the dashboard card.
 * Only the admin can post / delete updates. Everyone else can read them.
 */
@Composable
fun UpdatesSection(
    isGuest: Boolean,
    isAdminUser: Boolean,
    isBusy: Boolean,
    updatesState: UiState<List<AppUpdate>>,
    onPostUpdate: (title: String, body: String, onSuccess: () -> Unit) -> Unit,
    onDeleteUpdate: (String) -> Unit,
    onSendPush: ((title: String, body: String, onSuccess: () -> Unit) -> Unit)? = null,
) {
    var showPushComposer by remember { mutableStateOf(false) }
    var pushTitle by remember { mutableStateOf("") }
    var pushBody by remember { mutableStateOf("") }
    var showComposer by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<AppUpdate?>(null) }
    var titleInput by remember { mutableStateOf("") }
    var bodyInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("updates_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (isAdminUser) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(30.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Campaign,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Text(
                        text = "আপডেট ও ঘোষণা",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                FilledTonalButton(
                    onClick = { showComposer = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("post_update_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("নতুন আপডেট")
                }
            }
        }

        if (isAdminUser && onSendPush != null) {
            FilledTonalButton(
                onClick = { showPushComposer = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("send_push_button"),
            ) {
                Text("🔔 সবাইকে পুশ নোটিফিকেশন পাঠান")
            }
        }

        when {
            isGuest -> {
                UpdatesInfoCard("সাইন-ইন করলে নতুন আপডেট ও নোটিশ এখানে দেখতে পাবেন।")
            }

            updatesState is UiState.Loading -> {
                UpdatesInfoCard("আপডেট লোড হচ্ছে...")
            }

            updatesState is UiState.Error -> {
                UpdatesInfoCard("আপডেট লোড করা যায়নি।")
            }

            updatesState is UiState.Success -> {
                val list = updatesState.data
                if (list.isEmpty()) {
                    UpdatesInfoCard("এখনো কোনো আপডেট নেই।")
                } else {
                    val visible = if (expanded) list else list.take(2)
                    visible.forEach { update ->
                        UpdateCard(
                            update = update,
                            isAdminUser = isAdminUser,
                            onDelete = { pendingDelete = update },
                        )
                    }
                    if (list.size > 2) {
                        TextButton(
                            onClick = { expanded = !expanded },
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        ) {
                            Text(if (expanded) "কম দেখান" else "সব আপডেট দেখুন (${list.size})")
                        }
                    }
                }
            }
        }
    }

    if (showComposer) {
        AlertDialog(
            onDismissRequest = { if (!isBusy) showComposer = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("নতুন আপডেট দিন") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it.take(120) },
                        label = { Text("শিরোনাম") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("update_title_field"),
                    )
                    OutlinedTextField(
                        value = bodyInput,
                        onValueChange = { bodyInput = it.take(2000) },
                        label = { Text("বিবরণ") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("update_body_field"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onPostUpdate(titleInput.trim(), bodyInput.trim()) {
                            showComposer = false
                            titleInput = ""
                            bodyInput = ""
                        }
                    },
                    enabled = !isBusy && titleInput.isNotBlank() && bodyInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.testTag("publish_update_button"),
                ) {
                    Text("প্রকাশ করুন")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showComposer = false },
                    enabled = !isBusy,
                ) {
                    Text("বাতিল")
                }
            },
        )
    }

    if (showPushComposer && onSendPush != null) {
        AlertDialog(
            onDismissRequest = { if (!isBusy) showPushComposer = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("সবাইকে নোটিফিকেশন পাঠান") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "এটি সব ইউজারের ফোনের নোটিফিকেশনে পৌঁছাবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = pushTitle,
                        onValueChange = { pushTitle = it.take(80) },
                        label = { Text("শিরোনাম") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("push_title_field"),
                    )
                    OutlinedTextField(
                        value = pushBody,
                        onValueChange = { pushBody = it.take(240) },
                        label = { Text("বার্তা") },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth().testTag("push_body_field"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSendPush(pushTitle.trim(), pushBody.trim()) {
                            showPushComposer = false
                            pushTitle = ""
                            pushBody = ""
                        }
                    },
                    enabled = !isBusy && pushTitle.isNotBlank() && pushBody.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.testTag("confirm_send_push_button"),
                ) { Text("পাঠান") }
            },
            dismissButton = {
                TextButton(onClick = { showPushComposer = false }, enabled = !isBusy) { Text("বাতিল") }
            },
        )
    }

    val deleteTarget = pendingDelete
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("আপডেটটি মুছে ফেলবেন?") },
            text = { Text("\"${deleteTarget.title}\" আপডেটটি সবার কাছ থেকে মুছে যাবে।") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteUpdate(deleteTarget.id)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("মুছে ফেলুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("বাতিল")
                }
            },
        )
    }
}

@Composable
private fun UpdatesInfoCard(message: String) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(32.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Campaign,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun UpdateCard(
    update: AppUpdate,
    isAdminUser: Boolean,
    onDelete: () -> Unit,
) {
    val dateLabel = remember(update.createdAtMillis) {
        SimpleDateFormat("d MMM yyyy, h:mm a", Locale.US).format(Date(update.createdAtMillis))
    }
    val isNew = System.currentTimeMillis() - update.createdAtMillis < NEW_UPDATE_WINDOW_MILLIS

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("update_card_${update.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Campaign,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (isNew) {
                            Text(
                                text = "নতুন",
                                style = MaterialTheme.typography.labelSmall,
                                color = SemanticEmerald,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "·",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (isAdminUser) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "আপডেট মুছুন",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                Text(
                    text = update.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = update.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
