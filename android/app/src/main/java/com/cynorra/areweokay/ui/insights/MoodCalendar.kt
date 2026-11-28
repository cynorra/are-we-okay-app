package com.cynorra.areweokay.ui.insights

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cynorra.areweokay.R
import com.cynorra.areweokay.data.LocalDataRepository
import com.cynorra.areweokay.data.MoodScale
import com.cynorra.areweokay.theme.OkBeige
import com.cynorra.areweokay.theme.OkBlack
import com.cynorra.areweokay.theme.OkBorder
import com.cynorra.areweokay.theme.OkMuted
import com.cynorra.areweokay.theme.OkOrange
import com.cynorra.areweokay.theme.OkSurface
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// Level 1..5, red to green.
private val levelColors = listOf(
    Color(0xFFF4B4AE), Color(0xFFF8CFA8), Color(0xFFF6E7A6), Color(0xFFCDE8B0), Color(0xFFA8DDB5)
)

/** Month grid coloured by mood. Tapping a day shows its mood and diary entry count. */
@Composable
fun MoodCalendar() {
    val repo = LocalDataRepository.current
    val journal by repo.local.journal.collectAsState()
    val moods = repo.moodByDay()
    val keyFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val entryDays = remember(journal) { journal.groupingBy { keyFormat.format(Date(it.created_at)) }.eachCount() }

    var monthOffset by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<String?>(null) }

    val month = Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1)
        add(Calendar.MONTH, monthOffset)
    }
    val daysInMonth = month.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstDow = month.firstDayOfWeek
    val leading = (month.get(Calendar.DAY_OF_WEEK) - firstDow + 7) % 7
    val weekdayNames = java.text.DateFormatSymbols.getInstance().shortWeekdays
    val today = keyFormat.format(Date())
    val previousLabel = stringResource(R.string.calendar_prev)
    val nextLabel = stringResource(R.string.calendar_next)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = OkSurface),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, OkBorder)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(stringResource(R.string.calendar_title), fontWeight = FontWeight.Bold, fontSize = 15.sp, color = OkBlack)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = { monthOffset--; selected = null },
                    modifier = Modifier.semantics { contentDescription = previousLabel }
                ) { Text("‹", fontSize = 22.sp, color = OkBlack) }
                Text(
                    SimpleDateFormat("LLLL yyyy", Locale.getDefault()).format(month.time),
                    modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold, color = OkBlack
                )
                TextButton(
                    onClick = { monthOffset++; selected = null },
                    enabled = monthOffset < 0,
                    modifier = Modifier.semantics { contentDescription = nextLabel }
                ) { Text("›", fontSize = 22.sp, color = if (monthOffset < 0) OkBlack else OkBorder) }
            }
            Row(Modifier.fillMaxWidth()) {
                for (i in 0..6) {
                    val dow = (firstDow - 1 + i) % 7 + 1
                    Text(weekdayNames[dow], Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 10.sp, color = OkMuted, maxLines = 1)
                }
            }
            val cells = List(leading) { 0 } + (1..daysInMonth).toList()
            cells.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth()) {
                    for (i in 0..6) {
                        val day = week.getOrElse(i) { 0 }
                        if (day == 0) {
                            Spacer(Modifier.weight(1f))
                        } else {
                            val key = keyFormat.format((month.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, day) }.time)
                            val level = moods[key]
                            val shape = RoundedCornerShape(10.dp)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .padding(2.dp)
                                    .clip(shape)
                                    .background(level?.let { levelColors[it - 1] } ?: OkBeige)
                                    .border(
                                        if (key == selected || key == today) 2.dp else 0.dp,
                                        when (key) { selected -> OkBlack; today -> OkOrange; else -> Color.Transparent },
                                        shape
                                    )
                                    .clickable { selected = key },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    if (entryDays.containsKey(key)) "$day•" else "$day",
                                    fontSize = 12.sp, color = OkBlack
                                )
                            }
                        }
                    }
                }
            }
            selected?.let { key ->
                Spacer(Modifier.height(8.dp))
                val level = moods[key]
                val names = listOf(R.string.mood_1, R.string.mood_2, R.string.mood_3, R.string.mood_4, R.string.mood_5)
                Text(
                    if (level == null) stringResource(R.string.calendar_none)
                    else MoodScale.emojis[level - 1] + " " + stringResource(names[level - 1]),
                    fontWeight = FontWeight.Bold, color = OkBlack, fontSize = 14.sp
                )
                entryDays[key]?.let { Text(stringResource(R.string.calendar_entries, it), fontSize = 12.sp, color = OkMuted) }
            }
        }
    }
}
