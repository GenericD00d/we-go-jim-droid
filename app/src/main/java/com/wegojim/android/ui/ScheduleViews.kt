package com.wegojim.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.wegojim.android.data.ScheduleStep
import com.wegojim.android.data.TemplateEntity
import com.wegojim.android.data.TemplateFolderEntity
import com.wegojim.android.data.WorkoutSchedule
import com.wegojim.android.data.moved

private const val UNAVAILABLE = "Template unavailable"

private fun List<TemplateEntity>.nameOf(step: ScheduleStep?): String = firstOrNull { it.id == step?.templateId }?.name ?: UNAVAILABLE

/** What's next in the schedule, on the Start screen. */
@Composable
fun ScheduleCard(schedule: WorkoutSchedule, templates: List<TemplateEntity>, onStart: (TemplateEntity) -> Unit, onView: () -> Unit) {
    val next = templates.firstOrNull { it.id == schedule.nextStep?.templateId }
    val loops = schedule.steps.size > 1
    SectionCard {
        Row {
            Text("Next Up", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(schedule.name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(next?.name ?: UNAVAILABLE, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(
            when {
                next == null && loops -> "Replace or skip this step in your schedule."
                next == null -> "Replace the template or remove the schedule."
                loops -> "Day ${schedule.nextIndex + 1} of ${schedule.steps.size} · Then ${templates.nameOf(schedule.followingStep)}"
                else -> "Day 1 of 1"
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (next != null) Button(onClick = { onStart(next) }, Modifier.weight(1f)) { Icon(Icons.Default.PlayArrow, null); Text(" Start") }
            OutlinedButton(onClick = onView, Modifier.weight(1f)) { Text("View Schedule") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleSheet(
    schedule: WorkoutSchedule,
    templates: List<TemplateEntity>,
    onUpdate: ((WorkoutSchedule) -> WorkoutSchedule) -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    var confirmRemove by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(schedule.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            SectionHeader("Workout order")
            schedule.steps.forEachIndexed { index, step ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Day ${index + 1}", Modifier.padding(end = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(templates.nameOf(step), Modifier.weight(1f).padding(vertical = 12.dp), fontWeight = FontWeight.Medium)
                    if (step.id == schedule.nextStepId) {
                        Text("Next Up", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    } else if (templates.any { it.id == step.templateId }) {
                        TextButton(onClick = { onUpdate { it.selecting(step.id) } }) { Text("Set as Next") }
                    }
                }
            }
            Text(
                "Saving a workout started from this schedule advances to the next step. The last step loops back to the first.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (schedule.steps.size > 1) {
                // A second tap before the list refreshes must not skip two steps.
                OutlinedButton(onClick = { onUpdate { if (it.turnId == schedule.turnId) it.advanced() else it } }, Modifier.fillMaxWidth()) { Text("Skip This Step") }
            }
            OutlinedButton(onClick = onEdit, Modifier.fillMaxWidth()) { Text("Edit Schedule") }
            TextButton(onClick = { confirmRemove = true }, Modifier.fillMaxWidth()) { Text("Remove Schedule", color = MaterialTheme.colorScheme.error) }
        }
    }
    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("Remove this schedule?") },
            text = { Text("Your templates and workout history are kept.") },
            confirmButton = { TextButton(onClick = onRemove) { Text("Remove", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancel") } },
        )
    }
}

private val stepsSaver = listSaver<List<ScheduleStep>, String>(
    save = { steps -> steps.flatMap { listOf(it.id, it.templateId) } },
    restore = { flat -> flat.chunked(2) { (id, template) -> ScheduleStep(id, template) } },
)

/** Creates a schedule, or edits [schedule] when there is one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleEditorDialog(
    schedule: WorkoutSchedule?,
    templates: List<TemplateEntity>,
    folders: List<TemplateFolderEntity>,
    onSave: (name: String, steps: List<ScheduleStep>, startingStepId: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(schedule?.name ?: "My Schedule") }
    var steps by rememberSaveable(stateSaver = stepsSaver) { mutableStateOf(schedule?.steps.orEmpty()) }
    var startAt by rememberSaveable { mutableStateOf<String?>(null) }
    /** The step being replaced, or "" to add one. */
    var picking by rememberSaveable { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Scaffold(
            Modifier.imePadding(),
            topBar = {
                TopAppBar(
                    title = { Text(if (schedule == null) "New Schedule" else "Edit Schedule") },
                    navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Cancel") } },
                    actions = {
                        TextButton(onClick = { onSave(name, steps, startAt) }, enabled = name.isNotBlank() && steps.isNotEmpty()) { Text("Save") }
                    },
                )
            },
        ) { padding ->
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true) }
                item { SectionHeader("Workout order") }
                itemsIndexed(steps, key = { _, step -> step.id }) { index, step ->
                    StepRow(
                        index = index,
                        name = templates.nameOf(step),
                        isLast = index == steps.lastIndex,
                        onMove = { delta -> steps = steps.moved(step.id, delta) { it.id } },
                        onReplace = { picking = step.id },
                        onRemove = { steps = steps - step },
                    )
                }
                item {
                    OutlinedButton(onClick = { picking = "" }, Modifier.fillMaxWidth()) { Icon(Icons.Default.Add, null); Text(" Add Template") }
                }
                if (schedule == null && steps.size > 1) {
                    item {
                        var open by remember { mutableStateOf(false) }
                        val label = { step: ScheduleStep -> "Day ${steps.indexOf(step) + 1} · ${templates.nameOf(step)}" }
                        Box {
                            OutlinedButton(onClick = { open = true }, Modifier.fillMaxWidth()) {
                                Text("Start at: " + label(steps.firstOrNull { it.id == startAt } ?: steps.first()))
                            }
                            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                                steps.forEach { step -> DropdownMenuItem(text = { Text(label(step)) }, onClick = { open = false; startAt = step.id }) }
                            }
                        }
                    }
                }
            }
        }
    }

    picking?.let { target ->
        TemplatePicker(templates, folders, onDismiss = { picking = null }) { template ->
            picking = null
            steps = if (target.isEmpty()) steps + ScheduleStep(templateId = template.id)
            else steps.map { if (it.id == target) it.copy(templateId = template.id) else it }
        }
    }
}

@Composable
private fun StepRow(index: Int, name: String, isLast: Boolean, onMove: (Int) -> Unit, onReplace: () -> Unit, onRemove: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Day ${index + 1}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(name, fontWeight = FontWeight.Medium)
        }
        IconButton(onClick = { onMove(-1) }, enabled = index > 0) { Icon(Icons.Default.KeyboardArrowUp, "Move day ${index + 1} up") }
        IconButton(onClick = { onMove(1) }, enabled = !isLast) { Icon(Icons.Default.KeyboardArrowDown, "Move day ${index + 1} down") }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Day ${index + 1} actions") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Replace Template") }, onClick = { menu = false; onReplace() })
                DropdownMenuItem(text = { Text("Remove Step", color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; onRemove() })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TemplatePicker(templates: List<TemplateEntity>, folders: List<TemplateFolderEntity>, onDismiss: () -> Unit, onPick: (TemplateEntity) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val matches = templates.filter { it.name.contains(query.trim(), ignoreCase = true) }
    val byFolder = matches.groupBy { t -> folders.firstOrNull { it.id == t.folderId } }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(Modifier.imePadding(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp)) {
            item {
                Text("Choose Template", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(vertical = 8.dp), placeholder = { Text("Find a template") }, singleLine = true)
                if (matches.isEmpty()) Text("No templates found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            (folders + null).forEach { folder ->
                val list = byFolder[folder] ?: return@forEach
                if (folders.isNotEmpty()) item(key = "folder-${folder?.id}") { SectionHeader(folder?.name ?: "No folder") }
                items(list, key = { it.id }) { t -> TextButton(onClick = { onPick(t) }, Modifier.fillMaxWidth()) { Text(t.name, Modifier.fillMaxWidth()) } }
            }
        }
    }
}
