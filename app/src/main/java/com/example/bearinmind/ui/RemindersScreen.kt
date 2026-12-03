package com.example.bearinmind.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.bearinmind.R
import com.example.bearinmind.data.Reminder
import com.example.bearinmind.ui.theme.BearInMindTheme
import com.example.bearinmind.ui.theme.BearShapes
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun RemindersScreen(
    reminders: List<Reminder>,
    myUid: String,
    myName: String?,
    names: Map<String, String>,
    onToggleDone: (Reminder) -> Unit,
    onOpen: (Reminder) -> Unit,
) {
    // Ticks every minute so "in 3 h", the greeting and the overdue/today split stay current.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000 - now % 60_000)
            now = System.currentTimeMillis()
        }
    }

    val endOfToday = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val open = reminders.filterNot { it.done }
    val overdue = open.filter { it.dueAt <= now }
    val upcoming = open.filter { it.dueAt > now }
    val nextUp = upcoming.firstOrNull()
    val rest = upcoming.drop(1)
    val today = rest.filter { it.dueAt < endOfToday }
    val comingUp = rest.filter { it.dueAt >= endOfToday }
    val done = reminders.filter { it.done }.sortedByDescending { it.dueAt }
    var showDone by rememberSaveable { mutableStateOf(false) }

    val summary = listOfNotNull(
        upcoming.count { it.dueAt < endOfToday }.takeIf { it > 0 }?.let { "$it today" },
        overdue.size.takeIf { it > 0 }?.let { "$it overdue" },
        upcoming.count { it.dueAt >= endOfToday }.takeIf { it > 0 }?.let { "$it coming up" },
    ).joinToString(" · ").ifEmpty { "All clear" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        // Room at the bottom so the FAB never covers the last row
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "header") { Header(greeting(now, myName)) }
        item(key = "summary") {
            Text(
                summary,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 2.dp),
            )
        }

        if (reminders.isEmpty()) {
            item(key = "empty") { EmptyReminders() }
            return@LazyColumn
        }

        if (nextUp != null) {
            item(key = "next-up") {
                NextUpCard(
                    reminder = nextUp,
                    now = now,
                    withLabel = sharedWith(nextUp, myUid, names),
                    onOpen = { onOpen(nextUp) },
                    onDone = { onToggleDone(nextUp) },
                    modifier = Modifier.animateItem(),
                )
            }
        }

        section("Overdue", overdue, myUid, names, onToggleDone, onOpen, overdue = true)
        section("Today", today, myUid, names, onToggleDone, onOpen)
        section("Coming up", comingUp, myUid, names, onToggleDone, onOpen)

        if (done.isNotEmpty()) {
            item(key = "done-toggle") {
                TextButton(onClick = { showDone = !showDone }, modifier = Modifier.animateItem()) {
                    Text(
                        if (showDone) "Hide done (${done.size})" else "Show done (${done.size})",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            if (showDone) section(null, done, myUid, names, onToggleDone, onOpen)
        }
    }
}

private fun greeting(now: Long, name: String?): String {
    val hour = now.toLocalDateTime().hour
    val part = when (hour) {
        in 5..11 -> "Good morning"
        in 12..17 -> "Good afternoon"
        else -> "Good evening"
    }
    val first = name?.trim()?.substringBefore(' ')?.takeIf { it.isNotEmpty() }
    return if (first != null) "$part, $first" else part
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Header(greeting: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                greeting,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text("Bear In Mind", style = MaterialTheme.typography.displayMedium)
        }
        DecorShape(
            polygon = MaterialShapes.Sunny,
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.size(64.dp),
        ) {
            Image(painterResource(R.drawable.ic_bear), contentDescription = null, modifier = Modifier.size(38.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NextUpCard(
    reminder: Reminder,
    now: Long,
    withLabel: Pair<String, String>?,
    onOpen: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onOpen,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        shape = BearShapes.Hero,
        color = colors.secondaryContainer,
        contentColor = colors.onSecondaryContainer,
    ) {
        Box {
            DecorShape(
                polygon = MaterialShapes.Cookie9Sided,
                // A tint of secondary over the container: a stronger honey in light and dark
                color = colors.secondary.copy(alpha = 0.22f),
                rotation = 12f,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 34.dp, y = (-38).dp)
                    .size(150.dp),
            )
            Column(
                modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Notifications, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        "NEXT UP · ${formatTimeUntil(reminder.dueAt, now).uppercase()}",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .weight(1f),
                    )
                    TonalIconButton(
                        icon = Icons.Filled.Check,
                        contentDescription = "Mark ${reminder.title} done",
                        onClick = onDone,
                        containerColor = colors.surface,
                        contentColor = colors.onSurface,
                    )
                }
                Text(
                    reminder.title,
                    style = MaterialTheme.typography.headlineMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "${formatDay(reminder.dueAt)} · ${formatTime(reminder.dueAt)}",
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f),
                    )
                    if (withLabel != null) WithChip(withLabel.first, withLabel.second)
                }
            }
        }
    }
}

/** "With Alex" pill with the first friend's initial. */
@Composable
private fun WithChip(firstName: String, label: String) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            InitialDot(firstName, size = 22.dp, style = MaterialTheme.typography.labelSmall)
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                style = MaterialTheme.typography.headlineSmall,
                color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .animateItem()
                    .padding(start = 4.dp, top = 10.dp),
            )
        }
    }
    items(list, key = { it.id }) { reminder ->
        ReminderRow(
            reminder = reminder,
            subtitle = listOfNotNull(formatDay(reminder.dueAt), sharingLabel(reminder, myUid, names))
                .joinToString(" · "),
            overdue = overdue,
            onToggleDone = { onToggleDone(reminder) },
            onOpen = { onOpen(reminder) },
            modifier = Modifier.animateItem(),
        )
    }
}

@Composable
private fun ReminderRow(
    reminder: Reminder,
    subtitle: String,
    overdue: Boolean,
    onToggleDone: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val accent = when {
        reminder.done -> colors.onSurfaceVariant
        overdue -> colors.error
        else -> colors.primary
    }
    Surface(
        onClick = onOpen,
        modifier = modifier.fillMaxWidth(),
        shape = BearShapes.Row,
        color = colors.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 18.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
                Checkbox(
                    checked = reminder.done,
                    onCheckedChange = { onToggleDone() },
                    colors = CheckboxDefaults.colors(uncheckedColor = colors.outline),
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        reminder.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (reminder.done) colors.onSurfaceVariant else colors.onSurface,
                        textDecoration = if (reminder.done) TextDecoration.LineThrough else null,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (overdue) colors.error else colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(formatTime(reminder.dueAt), style = MaterialTheme.typography.titleSmall, color = accent)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EmptyReminders() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 48.dp, start = 12.dp, end = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DecorShape(
            polygon = MaterialShapes.Cookie9Sided,
            color = MaterialTheme.colorScheme.tertiaryContainer,
            modifier = Modifier
                .padding(bottom = 16.dp)
                .size(144.dp),
        ) {
            Image(painterResource(R.drawable.ic_bear), contentDescription = null, modifier = Modifier.size(72.dp))
        }
        Text("No reminders yet", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Text(
            "Tap New reminder to add one. Share it with a friend and you'll both get a notification when it's due.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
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

/** Everyone else on a shared reminder: the first name (for the initial) and "With Alex" / "With Alex +1". */
private fun sharedWith(reminder: Reminder, myUid: String, names: Map<String, String>): Pair<String, String>? {
    val others = reminder.members.filter { it != myUid }.map { uid ->
        if (uid == reminder.createdBy) reminder.createdByName.ifBlank { names[uid] ?: "a friend" }
        else names[uid] ?: "a friend"
    }
    if (others.isEmpty()) return null
    val first = others.first()
    val label = if (others.size == 1) "With $first" else "With $first +${others.size - 1}"
    return first to label
}

@Preview(showBackground = true)
@Composable
private fun RemindersPreview() {
    val now = System.currentTimeMillis()
    val hour = 3_600_000L
    BearInMindTheme {
        Surface {
            RemindersScreen(
                reminders = listOf(
                    Reminder("1", "Renew car insurance", now - 20 * hour, "me", "", listOf("me"), false, false),
                    Reminder("2", "Book an eye test", now + 2 * hour, "me", "", listOf("me", "alex"), false, false),
                    Reminder("3", "Put the bins out", now + 30 * hour, "alex", "Alex", listOf("me", "alex"), false, false),
                    Reminder("4", "Birthday dinner booking", now + 70 * hour, "me", "", listOf("me"), false, false),
                ),
                myUid = "me",
                myName = "Harrison Clark",
                names = mapOf("alex" to "Alex"),
                onToggleDone = {},
                onOpen = {},
            )
        }
    }
}
