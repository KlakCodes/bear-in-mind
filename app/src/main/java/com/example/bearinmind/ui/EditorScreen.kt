package com.example.bearinmind.ui

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bearinmind.data.Friend
import com.example.bearinmind.data.Reminder
import com.example.bearinmind.ui.theme.BearInMindTheme
import com.example.bearinmind.ui.theme.BearShapes
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** A reminder can have up to 5 members: you and 4 friends. */
private const val MAX_FRIENDS = 4

/** The quick-pick chips: a label and the date and time it sets, or null if it's already passed. */
private data class QuickPick(val label: String, val at: LocalDateTime?)

private fun quickPicks(now: LocalDateTime): List<QuickPick> {
    val today = now.toLocalDate()
    val tonight = today.atTime(19, 0)
    var saturday = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY)).atTime(10, 0)
    if (!saturday.isAfter(now)) saturday = saturday.plusWeeks(1)
    return listOf(
        QuickPick("In 1 hour", now.truncatedTo(ChronoUnit.MINUTES).plusHours(1)),
        QuickPick("Tonight 19:00", tonight.takeIf { it.isAfter(now) }),
        QuickPick("Tomorrow 09:00", today.plusDays(1).atTime(9, 0)),
        QuickPick("Sat 10:00", saturday),
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(
    existing: Reminder?,
    friends: List<Friend>,
    names: Map<String, String>,
    myUid: String,
    onClose: () -> Unit,
    onCreate: (title: String, dueAt: Long, friendUids: List<String>) -> Unit,
    onUpdate: (id: String, title: String, dueAt: Long) -> Unit,
    onDelete: (id: String) -> Unit,
    snackbar: SnackbarHostState,
) {
    val context = LocalContext.current
    // New reminders default to tomorrow at 9am.
    val initial = remember(existing?.id) {
        existing?.dueAt?.toLocalDateTime() ?: LocalDate.now().plusDays(1).atTime(9, 0)
    }
    var title by rememberSaveable { mutableStateOf(existing?.title ?: "") }
    var epochDay by rememberSaveable { mutableLongStateOf(initial.toLocalDate().toEpochDay()) }
    var hour by rememberSaveable { mutableIntStateOf(initial.hour) }
    var minute by rememberSaveable { mutableIntStateOf(initial.minute) }
    // Selected friend IDs, comma-separated so it survives rotation. With one friend, share by default.
    var selectedCsv by rememberSaveable { mutableStateOf(if (friends.size == 1) friends[0].uid else "") }
    val selected = selectedCsv.split(',').filter { it.isNotEmpty() }.toSet()
    // Which quick-pick chip set the current date and time (-1: none, or changed since).
    var picked by rememberSaveable { mutableIntStateOf(-1) }

    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val date = LocalDate.ofEpochDay(epochDay)
    val dueAt = date.atTime(hour, minute).toEpochMillis()
    val inPast = dueAt <= System.currentTimeMillis()
    val colors = MaterialTheme.colorScheme

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Button(
                onClick = {
                    if (existing == null) {
                        onCreate(title, dueAt, selected.toList())
                    } else {
                        onUpdate(existing.id, title, dueAt)
                    }
                    onClose()
                },
                enabled = title.isNotBlank() && !inPast,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp)
                    .height(60.dp),
            ) {
                Icon(Icons.Filled.Check, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text("Save reminder", style = MaterialTheme.typography.titleLarge)
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                TonalIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClose)
                Text(
                    if (existing == null) "New reminder" else "Edit reminder",
                    style = MaterialTheme.typography.displaySmall,
                    modifier = Modifier.weight(1f),
                )
                if (existing != null) {
                    TonalIconButton(
                        icon = Icons.Filled.Delete,
                        contentDescription = "Delete",
                        onClick = { confirmDelete = true },
                        contentColor = colors.error,
                    )
                }
            }

            TextField(
                value = title,
                onValueChange = { if (it.length <= 200) title = it },
                label = { Text("Remind me to…") },
                placeholder = { Text("Book an eye test") },
                textStyle = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp, lineHeight = 30.sp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = BearShapes.Card,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = colors.surfaceContainerHigh,
                    unfocusedContainerColor = colors.surfaceContainerHigh,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                    focusedLabelColor = colors.primary,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            SectionTitle("When")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                quickPicks(LocalDateTime.now()).forEachIndexed { i, pick ->
                    FilterChip(
                        selected = picked == i,
                        onClick = {
                            val at = pick.at ?: return@FilterChip
                            epochDay = at.toLocalDate().toEpochDay()
                            hour = at.hour
                            minute = at.minute
                            picked = i
                        },
                        enabled = pick.at != null,
                        label = { Text(pick.label, style = MaterialTheme.typography.labelLarge) },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.secondaryContainer,
                            selectedLabelColor = colors.onSecondaryContainer,
                        ),
                        modifier = Modifier.height(40.dp),
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val (dayLabel, dayText) = dateCardText(date)
                PickerCard(
                    label = dayLabel,
                    icon = { Icon(Icons.Filled.DateRange, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    value = dayText,
                    valueStyle = MaterialTheme.typography.headlineLarge,
                    container = colors.tertiaryContainer,
                    content = colors.onTertiaryContainer,
                    onClick = { showDate = true },
                    modifier = Modifier.weight(1f),
                )
                PickerCard(
                    label = "Time",
                    icon = { Icon(Icons.Filled.Notifications, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    value = formatTime(hour, minute),
                    // displayLarge has tabular figures, so the card doesn't jump as the time changes
                    valueStyle = MaterialTheme.typography.displayLarge.copy(fontSize = 36.sp, lineHeight = 40.sp),
                    container = if (inPast) colors.errorContainer else colors.primaryContainer,
                    content = if (inPast) colors.onErrorContainer else colors.onPrimaryContainer,
                    onClick = { showTime = true },
                    modifier = Modifier.weight(1f),
                )
            }
            if (inPast) {
                Text(
                    "That time has already passed.",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.error,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }

            SectionTitle("Share with")
            if (existing == null) {
                if (friends.isEmpty()) {
                    Hint("Add friends in the Friends tab to share reminders with them.")
                } else {
                    friends.withIndex().chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            pair.forEach { (index, friend) ->
                                val on = friend.uid in selected
                                FriendTile(
                                    friend = friend,
                                    index = index,
                                    on = on,
                                    enabled = on || selected.size < MAX_FRIENDS,
                                    onToggle = {
                                        val next = if (on) selected - friend.uid else selected + friend.uid
                                        selectedCsv = next.joinToString(",")
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            // Keep a lone last tile half-width
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                    Hint(
                        if (friends.size > MAX_FRIENDS) {
                            "Share with up to $MAX_FRIENDS friends. Everyone gets a notification at the same time, and can tick it off for everyone."
                        } else {
                            "Everyone you share with gets a notification at the same time, and can tick it off for everyone."
                        },
                    )
                }
            } else {
                Text(sharingLabel(existing, myUid, names) ?: "Just you", style = MaterialTheme.typography.titleMedium)
                Hint("Who a reminder is shared with can't be changed after it's created.")
            }
        }
    }

    if (showDate) {
        val todayUtc = LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= todayUtc
            },
        )
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        // The date picker works in UTC midnights.
                        epochDay = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                        picked = -1
                    }
                    showDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Cancel") } },
        ) {
            DatePicker(state = state)
        }
    }

    if (showTime) {
        val state = rememberTimePickerState(
            initialHour = hour,
            initialMinute = minute,
            is24Hour = DateFormat.is24HourFormat(context),
        )
        AlertDialog(
            onDismissRequest = { showTime = false },
            confirmButton = {
                TextButton(onClick = {
                    hour = state.hour
                    minute = state.minute
                    picked = -1
                    showTime = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showTime = false }) { Text("Cancel") } },
            text = { TimePicker(state = state) },
        )
    }

    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete reminder?") },
            text = {
                Text(
                    if (existing.members.size > 1) "It will be removed for everyone it's shared with."
                    else "This can't be undone.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete(existing.id)
                    onClose()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

/** The big tappable date and time cards. */
@Composable
private fun PickerCard(
    label: String,
    icon: @Composable () -> Unit,
    value: String,
    valueStyle: androidx.compose.ui.text.TextStyle,
    container: Color,
    content: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = BearShapes.Card,
        color = container,
        contentColor = content,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                icon()
                Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(value, style = valueStyle, maxLines = 1)
        }
    }
}

/** Polygon-avatar tile that toggles sharing with one friend. */
@Composable
private fun FriendTile(
    friend: Friend,
    index: Int,
    on: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.toggleable(value = on, enabled = enabled, role = Role.Checkbox, onValueChange = { onToggle() }),
        shape = BearShapes.Card,
        color = colors.surfaceContainerLow,
        border = BorderStroke(2.dp, if (on) colors.tertiary else Color.Transparent),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PolygonAvatar(
                name = friend.name,
                index = index,
                containerColor = if (on) colors.tertiaryContainer else colors.surfaceContainerHigh,
                contentColor = if (on) colors.onTertiaryContainer else colors.onSurfaceVariant,
                size = 48.dp,
                style = MaterialTheme.typography.headlineSmall,
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(friend.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    when {
                        on -> "Sharing"
                        enabled -> "Tap to share"
                        else -> "Limit reached"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun EditorPreview() {
    BearInMindTheme {
        EditorScreen(
            existing = null,
            friends = listOf(Friend("alex", "Alex", "a_b"), Friend("jamie", "Jamie", "a_c")),
            names = emptyMap(),
            myUid = "me",
            onClose = {},
            onCreate = { _, _, _ -> },
            onUpdate = { _, _, _ -> },
            onDelete = {},
            snackbar = remember { SnackbarHostState() },
        )
    }
}
