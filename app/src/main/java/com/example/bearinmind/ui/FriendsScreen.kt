package com.example.bearinmind.ui

import android.content.ClipData
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bearinmind.data.BearInMindRepository
import com.example.bearinmind.data.Friend
import com.example.bearinmind.data.FriendsState
import com.example.bearinmind.data.Profile
import com.example.bearinmind.data.Reminder
import com.example.bearinmind.ui.theme.BearInMindTheme
import com.example.bearinmind.ui.theme.BearShapes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun FriendsScreen(
    profile: Profile?,
    state: FriendsState,
    reminders: List<Reminder>,
    onAdd: (String) -> Unit,
    onAccept: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    var removing by remember { mutableStateOf<Friend?>(null) }
    // Friends first, then requests you've sent; the index picks each person's avatar polygon.
    val people = state.friends.map { it to false } + state.outgoing.map { it to true }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "title") { Text("Friends", style = MaterialTheme.typography.displayMedium) }
        item(key = "my-code") { FriendCodeCard(profile) }
        item(key = "add") { AddFriendField(onAdd) }

        if (state.incoming.isNotEmpty()) {
            item(key = "requests-title") { SectionHeading("Requests", Modifier.animateItem()) }
            item(key = "requests") {
                RequestsCard(state.incoming, onAccept, onDecline = onRemove, modifier = Modifier.animateItem())
            }
        }

        item(key = "friends-title") { SectionHeading("Your friends", Modifier.animateItem()) }
        if (people.isEmpty()) {
            item(key = "friends-empty") {
                Text(
                    "No friends yet. Share your code, or add theirs above, to start sharing reminders.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .animateItem()
                        .padding(horizontal = 4.dp),
                )
            }
        }
        items(people, key = { (friend, _) -> friend.pairId }) { (friend, pending) ->
            val index = people.indexOfFirst { it.first.pairId == friend.pairId }
            FriendRow(
                friend = friend,
                index = index,
                pending = pending,
                sharedCount = if (pending) 0 else reminders.count { !it.done && friend.uid in it.members },
                onRemove = { if (pending) onRemove(friend.pairId) else removing = friend },
                modifier = Modifier.animateItem(),
            )
        }
    }

    removing?.let { friend ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove ${friend.name}?") },
            text = { Text("You won't be able to share new reminders with each other. Reminders you've already shared stay as they are.") },
            confirmButton = {
                TextButton(onClick = {
                    onRemove(friend.pairId)
                    removing = null
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SectionHeading(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.headlineSmall, modifier = modifier.padding(start = 4.dp, top = 6.dp))
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FriendCodeCard(profile: Profile?) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val code = profile?.friendCode
    var copied by remember { mutableStateOf(false) }
    if (copied) {
        LaunchedEffect(Unit) {
            delay(2_000)
            copied = false
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = BearShapes.Hero,
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
    ) {
        Box {
            DecorShape(
                polygon = MaterialShapes.Clover4Leaf,
                color = colors.primary.copy(alpha = 0.18f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 30.dp, y = 40.dp)
                    .size(130.dp),
            )
            Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("YOUR FRIEND CODE", style = MaterialTheme.typography.labelMedium)
                Text(
                    code ?: "······",
                    // displayLarge has tabular figures, so every code lines up the same
                    style = MaterialTheme.typography.displayLarge.copy(letterSpacing = 6.sp),
                )
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        enabled = code != null,
                        onClick = {
                            val send = Intent(Intent.ACTION_SEND)
                                .setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, "Add me on Bear In Mind! My friend code is $code")
                            context.startActivity(Intent.createChooser(send, "Share your code"))
                        },
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Share", style = MaterialTheme.typography.titleMedium)
                    }
                    Button(
                        enabled = code != null,
                        onClick = {
                            scope.launch {
                                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Friend code", code)))
                                copied = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.surface,
                            contentColor = colors.onSurface,
                        ),
                        modifier = Modifier.height(48.dp),
                    ) {
                        if (copied) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (copied) "Copied" else "Copy", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun AddFriendField(onAdd: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    var code by rememberSaveable { mutableStateOf("") }
    val ready = code.length == BearInMindRepository.CODE_LENGTH
    val submit = {
        if (ready) {
            onAdd(code)
            code = ""
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TextField(
            value = code,
            onValueChange = { input ->
                code = input.uppercase().filter { it.isLetterOrDigit() }.take(BearInMindRepository.CODE_LENGTH)
            },
            label = { Text("Add a friend") },
            placeholder = { Text("Their ${BearInMindRepository.CODE_LENGTH}-letter code") },
            singleLine = true,
            textStyle = MaterialTheme.typography.titleLarge.copy(letterSpacing = 2.sp),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            shape = RoundedCornerShape(24.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = colors.surfaceContainerHigh,
                unfocusedContainerColor = colors.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                focusedLabelColor = colors.primary,
                unfocusedLabelColor = colors.primary,
            ),
            modifier = Modifier.weight(1f),
        )
        FilledIconButton(
            onClick = submit,
            enabled = ready,
            shape = RoundedCornerShape(24.dp),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = colors.secondaryContainer,
                contentColor = colors.onSecondaryContainer,
            ),
            modifier = Modifier
                .width(64.dp)
                .fillMaxHeight(),
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Add friend", modifier = Modifier.size(26.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RequestsCard(
    incoming: List<Friend>,
    onAccept: (String) -> Unit,
    onDecline: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = BearShapes.Card,
        color = colors.tertiaryContainer,
        contentColor = colors.onTertiaryContainer,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            incoming.forEach { friend ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        DecorShape(
                            polygon = MaterialShapes.Sunny,
                            color = colors.surface,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Text(initialOf(friend.name), style = MaterialTheme.typography.titleLarge)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(friend.name, style = MaterialTheme.typography.titleMedium)
                            Text("Wants to share reminders with you", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    ) {
                        OutlinedButton(
                            onClick = { onDecline(friend.pairId) },
                            border = BorderStroke(1.5.dp, colors.onTertiaryContainer),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onTertiaryContainer),
                            modifier = Modifier.height(48.dp),
                        ) { Text("Decline", style = MaterialTheme.typography.titleMedium) }
                        Button(
                            onClick = { onAccept(friend.pairId) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.tertiary,
                                contentColor = colors.onTertiary,
                            ),
                            modifier = Modifier.height(48.dp),
                        ) { Text("Accept", style = MaterialTheme.typography.titleMedium) }
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendRow(
    friend: Friend,
    index: Int,
    pending: Boolean,
    sharedCount: Int,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    Surface(modifier = modifier.fillMaxWidth(), shape = BearShapes.Row, color = colors.surfaceContainerLow) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            PolygonAvatar(
                name = friend.name,
                index = index,
                containerColor = if (pending) colors.surfaceContainerHighest else colors.tertiaryContainer,
                contentColor = if (pending) colors.onSurfaceVariant else colors.onTertiaryContainer,
                size = 48.dp,
                style = MaterialTheme.typography.headlineSmall,
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(friend.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    when {
                        pending -> "Request sent · waiting"
                        sharedCount == 0 -> "No shared reminders"
                        sharedCount == 1 -> "1 shared reminder"
                        else -> "$sharedCount shared reminders"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = "More options for ${friend.name}",
                        tint = colors.onSurfaceVariant,
                    )
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(if (pending) "Cancel request" else "Remove friend") },
                        onClick = {
                            menu = false
                            onRemove()
                        },
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun FriendsPreview() {
    BearInMindTheme {
        Surface {
            FriendsScreen(
                profile = Profile("me", "Harrison", "K7Q2XP"),
                state = FriendsState(
                    friends = listOf(Friend("alex", "Alex", "a_m")),
                    incoming = listOf(Friend("sam", "Sam", "m_s")),
                    outgoing = listOf(Friend("jamie", "Jamie", "j_m")),
                ),
                reminders = listOf(Reminder("1", "Bins", 0, "alex", "Alex", listOf("me", "alex"), false, false)),
                onAdd = {},
                onAccept = {},
                onRemove = {},
            )
        }
    }
}
