package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AdminContentRules
import com.example.model.StudyClass
import com.example.model.SubjectInfo

/** Admin only: create a ready-made mock test that every student of the chosen classes will see. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddMockTemplateSheet(
    subjects: List<SubjectInfo>,
    busy: Boolean,
    onSubmit: (
        title: String,
        subtitle: String,
        subjectId: String,
        questionCount: Int,
        durationMinutes: Int,
        negativeMarking: Boolean,
        tag: String,
        targetClasses: List<String>,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    var tag by remember { mutableStateOf("Admin") }
    var subjectId by remember { mutableStateOf("all") }
    var count by remember { mutableIntStateOf(10) }
    var minutes by remember { mutableIntStateOf(15) }
    var negative by remember { mutableStateOf(false) }
    var classes by remember { mutableStateOf(StudyClass.entries.map { it.id }.toSet()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("নতুন মক টেস্ট (অ্যাডমিন)", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(AdminContentRules.MAX_TITLE) },
                label = { Text("পরীক্ষার নাম") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_mock_title"),
            )
            OutlinedTextField(
                value = subtitle,
                onValueChange = { subtitle = it.take(AdminContentRules.MAX_SUBTITLE) },
                label = { Text("সংক্ষিপ্ত বিবরণ") },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = tag,
                onValueChange = { tag = it.take(AdminContentRules.MAX_TAG) },
                label = { Text("ট্যাগ (যেমন Model, Weekly)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text("কোন শ্রেণির জন্য", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StudyClass.entries.forEach { c ->
                    FilterChip(
                        selected = c.id in classes,
                        onClick = {
                            classes = if (c.id in classes && classes.size > 1) classes - c.id else classes + c.id
                        },
                        label = { Text(c.label) },
                    )
                }
            }

            Text("বিষয়", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = subjectId == "all", onClick = { subjectId = "all" }, label = { Text("সকল বিষয়") })
                subjects.forEach { subject ->
                    FilterChip(
                        selected = subjectId == subject.id,
                        onClick = { subjectId = subject.id },
                        label = { Text(subject.name) },
                    )
                }
            }

            Text("প্রশ্ন সংখ্যা", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AdminContentRules.questionCountOptions.forEach { n ->
                    FilterChip(selected = count == n, onClick = { count = n }, label = { Text("$n টি") })
                }
            }

            Text("সময়সীমা", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AdminContentRules.durationOptions.forEach { m ->
                    FilterChip(selected = minutes == m, onClick = { minutes = m }, label = { Text("$m মি.") })
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("নেগেটিভ মার্কিং (-০.২৫)", style = MaterialTheme.typography.titleSmall)
                Switch(checked = negative, onCheckedChange = { negative = it })
            }

            Text(
                "প্রশ্ন নেওয়া হবে শিক্ষার্থীর শ্রেণি ও বিষয়ের প্রকাশিত প্রশ্নভান্ডার থেকে; যত প্রশ্ন আছে তার বেশি চাইলে যতটা আছে ততটাই আসবে।",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Button(
                enabled = !busy && title.trim().length >= 3,
                onClick = {
                    onSubmit(
                        title, subtitle, subjectId, count, minutes, negative, tag,
                        StudyClass.entries.map { it.id }.filter { it in classes },
                    )
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("admin_mock_submit"),
            ) { Text(if (busy) "যোগ হচ্ছে…" else "মক টেস্ট যোগ করুন") }
            Spacer(Modifier.height(16.dp))
        }
    }
}
