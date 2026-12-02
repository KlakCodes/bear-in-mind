package com.example.bearinmind.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bearinmind.data.Friend
import com.example.bearinmind.data.FriendsState
import com.example.bearinmind.data.BearInMindRepository
import com.example.bearinmind.data.Profile

@Composable
fun FriendsScreen(
    profile: Profile?,
    state: FriendsState,
    onAdd: (String) -> Unit,
    onAccept: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    var code by rememberSaveable { mutableStateOf("") }
    var removing by remember { mutableStateOf<Friend?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "my-code") { MyCodeCard(profile) }

        item(key = "add") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                Text("Add a friend", style = MaterialTheme.typography.titleMedium)
                val submit = {
                    if (code.length == BearInMindRepository.CODE_LENGTH) {
                        onAdd(code)
                        code = ""
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { input ->
                            code = input.uppercase().filter { it.isLetterOrDigit() }.take(BearInMindRepository.CODE_LENGTH)
                        },
                        label = { Text("Their friend code") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        modifier = Modifier.weight(1f),
                    )
                    Button(onClick = submit, enabled = code.length == BearInMindRepository.CODE_LENGTH) { Text("Add") }
                }
            }
        }

        group("Friend requests", state.incoming) { friend ->
            ListItem(
                headlineContent = { Text(friend.name) },
                supportingContent = { Text("Wants to share reminders with you") },
                trailingContent = {
                    Row {
                        TextButton(onClick = { onRemove(friend.pairId) }) { Text("Decline") }
                        Button(onClick = { onAccept(friend.pairId) }) { Text("Accept") }
                    }
                },
            )
        }

        group("Friends", state.friends) { friend ->
            ListItem(
                headlineContent = { Text(friend.name) },
                trailingContent = {
                    IconButton(onClick = { removing = friend }) {
                        Icon(Icons.Filled.Close, contentDescription = "Remove ${friend.name}")
                    }
                },
            )
        }

        group("Waiting for them to accept", state.outgoing) { friend ->
            ListItem(
                headlineContent = { Text(friend.name) },
                supportingContent = { Text("Request sent") },
                trailingContent = {
                    TextButton(onClick = { onRemove(friend.pairId) }) { Text("Cancel") }
                },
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

private fun LazyListScope.group(title: String, friends: List<Friend>, row: @Composable (Friend) -> Unit) {
    if (friends.isEmpty()) return
    item(key = "header-$title") {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 16.dp),
        )
    }
    items(friends, key = { "$title-${it.pairId}" }) { row(it) }
}

@Composable
private fun MyCodeCard(profile: Profile?) {
    val context = LocalContext.current
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Your friend code", style = MaterialTheme.typography.titleMedium)
            Text(
                profile?.friendCode ?: "······",
                style = MaterialTheme.typography.displaySmall,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 4.sp,
            )
            Text(
                "Give this to a friend. When they add it, you'll get a request to accept.",
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedButton(
                enabled = profile != null,
                onClick = {
                    val send = Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, "Add me on Bear In Mind! My friend code is ${profile?.friendCode}")
                    context.startActivity(Intent.createChooser(send, "Share your code"))
                },
            ) {
                Icon(Icons.Filled.Share, contentDescription = null)
                Text("Share code", modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}
