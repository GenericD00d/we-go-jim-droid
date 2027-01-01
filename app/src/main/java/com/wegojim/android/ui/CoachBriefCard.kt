package com.wegojim.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wegojim.android.data.CoachBrief
import com.wegojim.android.data.CoachSignal
import com.wegojim.android.data.SetFactEntity
import com.wegojim.android.data.WeeklyCoach
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val day = DateTimeFormatter.ofPattern("d MMM")
private fun ClosedRange<LocalDate>.label() = "${start.format(day)} – ${endInclusive.format(day)}"
private fun signed(pct: Double) = (if (pct > 0) "+" else "") + formatNumber(pct) + "%"

/** Port of the Coach Brief card; tapping it opens the numbers behind it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoachBriefCard(facts: List<SetFactEntity>) {
    val today = LocalDate.now()
    val brief = remember(facts, today) { WeeklyCoach.build(facts, today) }
    var open by remember { mutableStateOf(false) }
    SectionCard(onClick = { open = true }) {
        Row {
            Text("Coach Brief", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
            Text("Last 7 days", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("${plural(brief.workouts, "strength workout")} logged", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        brief.preview?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    if (open) ModalBottomSheet(onDismissRequest = { open = false }) { CoachBriefDetails(brief) }
}

@Composable
private fun CoachBriefDetails(brief: CoachBrief) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Coach Brief", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(brief.period.label(), fontWeight = FontWeight.SemiBold)
        brief.baseline?.let {
            Text("Baseline · ${it.label()}", color = muted)
            Text("${plural(brief.baselinePeriods, "earlier seven-day period")} with workouts", style = MaterialTheme.typography.bodySmall, color = muted)
        }
        Metric("Strength workouts", brief.workouts.toString(), brief.averageWorkouts?.let { "${formatNumber(Math.round(it * 10) / 10.0)} on average" } ?: "With logged strength sets")
        brief.volumeDelta?.let { Metric("Lifting volume", signed(it), "Compared with your baseline") }

        SectionHeader("Training recap")
        Text(brief.recap)

        if (brief.canCompare) {
            SectionHeader("Exercise breakdown")
            Text(
                "Average work per session, using weight × reps for weighted lifts and reps for bodyweight lifts.",
                style = MaterialTheme.typography.bodySmall,
                color = muted,
            )
            if (brief.rising.isEmpty() && brief.watch.isEmpty()) Text("There were no changes to show for exercises logged in both periods.")
            Signals("More work", brief.rising)
            Signals("Less work", brief.watch)

            SectionHeader("Ask Coach")
            var answer by remember(brief) { mutableStateOf<String?>(null) }
            brief.followUps.forEach { f -> OutlinedButton(onClick = { answer = f.answer }, Modifier.fillMaxWidth()) { Text(f.question) } }
            answer?.let { Text(it, fontWeight = FontWeight.Medium) }
        }
    }
}

@Composable
private fun Metric(title: String, value: String, detail: String) {
    Row {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Signals(title: String, signals: List<CoachSignal>) {
    if (signals.isEmpty()) return
    Text(title, fontWeight = FontWeight.SemiBold)
    signals.forEach { s ->
        Row {
            Text(s.name, Modifier.weight(1f))
            Text(signed(s.deltaPct), fontWeight = FontWeight.SemiBold)
        }
    }
}
