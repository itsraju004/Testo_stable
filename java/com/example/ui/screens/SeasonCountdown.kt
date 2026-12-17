package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.MonthlyRanking
import kotlinx.coroutines.delay

private val SeasonIndigo = Color(0xFF4F46E5)
private val SeasonViolet = Color(0xFF8B5CF6)
private val SeasonShadow = Color(0x405B4BE6)

/** Live countdown to the end of the monthly ranking season (Bangladesh time). */
@Composable
fun SeasonCountdownCard(modifier: Modifier = Modifier) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            now = System.currentTimeMillis()
        }
    }
    val countdown = MonthlyRanking.countdown(now)
    val season = MonthlyRanking.monthTitleBn(MonthlyRanking.monthKey(now))
    val shape = RoundedCornerShape(20.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("season_countdown_card")
            .shadow(10.dp, shape, ambientColor = SeasonShadow, spotColor = SeasonShadow)
            .clip(shape)
            .background(Brush.linearGradient(listOf(SeasonIndigo, SeasonViolet)))
            .drawBehind {
                // Soft decorative disc peeking in from the top-right corner.
                drawCircle(
                    color = Color.White.copy(alpha = 0.10f),
                    radius = 90.dp.toPx(),
                    center = Offset(size.width - 35.dp.toPx(), 25.dp.toPx()),
                )
            },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "⏳ $season র‍্যাংকিং",
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Text(
                    text = "মাস শেষ হতে বাকি",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.78f),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimeBox(MonthlyRanking.toBn(countdown.days), "দিন", Modifier.weight(1f))
                TimeBox(MonthlyRanking.toBn(countdown.hours), "ঘণ্টা", Modifier.weight(1f))
                TimeBox(MonthlyRanking.toBn(countdown.minutes), "মিনিট", Modifier.weight(1f))
                TimeBox(MonthlyRanking.toBn(countdown.seconds), "সেকেন্ড", Modifier.weight(1f), highlighted = true)
            }
            Text(
                text = "মাস শেষে র‍্যাংকিং রিসেট হবে। সবাই আগের XP-র ${MonthlyRanking.toBn(MonthlyRanking.CARRY_PERCENT)}% নিয়ে নতুন মাস শুরু করবে।",
                style = MaterialTheme.typography.bodySmall,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = Color.White.copy(alpha = 0.9f),
            )
        }
    }
}

@Composable
private fun TimeBox(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = if (highlighted) 0.28f else 0.16f))
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 11.sp,
            color = Color.White.copy(alpha = 0.78f),
            maxLines = 1,
        )
    }
}
