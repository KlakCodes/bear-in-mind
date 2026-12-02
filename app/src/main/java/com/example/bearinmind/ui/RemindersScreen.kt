package com.example.bearinmind.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.bearinmind.data.Reminder

@Composable
fun RemindersScreen(
    reminders: List<Reminder>,
    myUid: String,
    names: Map<String, String>,
    onToggleDone: (Reminder) -> Unit,
    onOpen: (Reminder) -> Unit,
) {
    if (reminders.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("No reminders yet", style = MaterialTheme.typography.titleLarge)
            Text(
                "Tap New reminder to add one. Share it with a friend and you'll both get a notification when it's due.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        return
    }

    val now = System.currentTimeMillis()
    val open = reminders.filterNot { it.done }
    val overdue = open.filter { it.dueAt <= now }
    val upcoming = open.filter { it.dueAt > now }
    val done = reminders.filter { it.done }.sortedByDescending { it.dueAt }
    var showDone by rememberSaveable { mutableStateOf(false) }

    LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
        section("Overdue", overdue, myUid, names, onToggleDone, onOpen, overdue = true)
        section("Upcoming", upcoming, myUid, names, onToggleDone, onOpen)
        if (done.isNotEmpty()) {
            item(key = "done-toggle") {
                TextButton(onClick = { showDone = !showDone }, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Text(if (showDone) "Hide done (${done.size})" else "Show done (${done.size})")
                }
            }
            if (showDone) section(null, done, myUid, names, onToggleDone, onOpen)
        }
    }
}

private fun LazyListScope.section(
    title: String?,
    list: List<Reminder>,
    myUid: String,
    names: Map<String, String>,
    onToggleDone: (Reminder) -> Unit,
    onOpen: (Reminder) -> Unit,
    overdue: Boolean = false,
) {
    if (list.isEmpty()) return
    if (title != null) {
        item(key = "header-$title") {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
            )
        }
    }
    items(list, key = { it.id }) { reminder ->
        ReminderRow(reminder, myUid, names, overdue, onToggleDone, onOpen)
    }
}

@Composable
private fun ReminderRow(
    reminder: Reminder,
    myUid: String,
    names: Map<String, String>,
    overdue: Boolean,
    onToggleDone: (Reminder) -> Unit,
    onOpen: (Reminder) -> Unit,
) {
    ListItem(
        modifier = Modifier.clickable { onOpen(reminder) },
        leadingContent = {
            Checkbox(checked = reminder.done, onCheckedChange = { onToggleDone(reminder) })
        },
        headlineContent = {
            Text(
                reminder.title,
                textDecoration = if (reminder.done) TextDecoration.LineThrough else null,
            )
        },
        supportingContent = {
            Column {
                Text(
                    formatDue(reminder.dueAt),
                    color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                sharingLabel(reminder, myUid, names)?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
    )
}

/** "From Sam", "Shared with Sam", or null if it's just yours. */
fun sharingLabel(reminder: Reminder, myUid: String, names: Map<String, String>): String? {
    if (reminder.createdBy != myUid) {
        return "From ${reminder.createdByName.ifBlank { names[reminder.createdBy] ?: "a friend" }}"
    }
    val others = reminder.members.filter { it != myUid }
    if (others.isEmpty()) return null
    return "Shared with " + others.joinToString(", ") { names[it] ?: "a friend" }
}
