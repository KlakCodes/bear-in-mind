package com.example.bearinmind.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private const val NEW_REMINDER = ""

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: MainViewModel, myUid: String, snackbar: SnackbarHostState) {
    val activity = LocalContext.current.findActivity()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val friends by vm.friends.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableIntStateOf(0) }
    // null = list showing; "" = new reminder; otherwise the ID of the reminder being edited.
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmSignOut by remember { mutableStateOf(false) }

    // Names for everyone you've ever been friends with, used for "Shared with ..." labels.
    val names = (friends.friends + friends.incoming + friends.outgoing).associate { it.uid to it.name }

    val editing = editingId
    if (editing != null) {
        val existing = reminders.firstOrNull { it.id == editing }
        if (editing != NEW_REMINDER && existing == null) {
            // Deleted (maybe by a friend) while open.
            LaunchedEffect(editing) { editingId = null }
        } else {
            BackHandler { editingId = null }
            EditorScreen(
                existing = existing,
                friends = friends.friends,
                names = names,
                myUid = myUid,
                onClose = { editingId = null },
                onCreate = vm::createReminder,
                onUpdate = vm::updateReminder,
                onDelete = vm::delete,
                snackbar = snackbar,
            )
            return
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (tab == 0) "Reminders" else "Friends") },
                actions = {
                    IconButton(onClick = { confirmSignOut = true }) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Sign out")
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                    label = { Text("Reminders") },
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = {
                        BadgedBox(badge = {
                            if (friends.incoming.isNotEmpty()) Badge { Text("${friends.incoming.size}") }
                        }) {
                            Icon(Icons.Filled.Person, contentDescription = null)
                        }
                    },
                    label = { Text("Friends") },
                )
            }
        },
        floatingActionButton = {
            if (tab == 0) {
                ExtendedFloatingActionButton(
                    onClick = { editingId = NEW_REMINDER },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text("New reminder") },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            if (tab == 0) {
                RemindersScreen(
                    reminders = reminders,
                    myUid = myUid,
                    names = names,
                    onToggleDone = { r -> vm.setDone(r.id, !r.done) },
                    onOpen = { r -> editingId = r.id },
                )
            } else {
                FriendsScreen(
                    profile = profile,
                    state = friends,
                    onAdd = vm::addFriend,
                    onAccept = vm::acceptFriend,
                    onRemove = vm::removeFriendship,
                )
            }
        }
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Sign out?") },
            text = { Text("This phone will stop getting reminders until you sign in again.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmSignOut = false
                    vm.signOut(activity)
                }) { Text("Sign out") }
            },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") } },
        )
    }
}
