package com.example.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow

/**
 * "যোগ করেছেন: <name>" — credits the student who contributed an MCQ.
 * Renders nothing for built-in questions (blank / null name), so existing questions look unchanged.
 */
@Composable
fun ContributorLabel(authorName: String?, modifier: Modifier = Modifier) {
    val name = authorName?.trim().orEmpty()
    if (name.isEmpty()) return
    Text(
        text = "✍️ যোগ করেছেন: $name",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}
