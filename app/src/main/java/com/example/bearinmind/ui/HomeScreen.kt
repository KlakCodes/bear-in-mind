package com.example.bearinmind.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private const val NEW_REMINDER = ""
private const val TAB_REMINDERS = 0
private const val TAB_FRIENDS = 1
private const val TAB_SETTINGS = 2

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: MainViewModel, myUid: String, snackbar: SnackbarHostState) {
    val activity = LocalContext.current.findActivity()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val friends by vm.friends.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableIntStateOf(TAB_REMINDERS) }
    // null = list showing; "" = new reminder; otherwise the ID of the reminder being edited.
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }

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
            // Reminders and Settings have their own big titles; Friends gets one in redesign stage 3.
            if (tab == TAB_FRIENDS) {
                TopAppBar(title = { Text("Friends", style = MaterialTheme.typography.headlineLarge) })
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == TAB_REMINDERS,
                    onClick = { tab = TAB_REMINDERS },
                    icon = { Icon(Icons.Filled.Notifications, contentDescription = null) },
                    label = { Text("Reminders") },
                )
                NavigationBarItem(
                    selected = tab == TAB_FRIENDS,
                    onClick = { tab = TAB_FRIENDS },
                    icon = {
                        BadgedBox(badge = {
                            if (friends.incoming.isNotEmpty()) Badge { Text("${friends.incoming.size}") }
                        }) {
                            Icon(Icons.Filled.Person, contentDescription = null)
                        }
                    },
                    label = { Text("Friends") },
                )
                NavigationBarItem(
                    selected = tab == TAB_SETTINGS,
                    onClick = { tab = TAB_SETTINGS },
                    icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                    label = { Text("Settings") },
                )
            }
        },
        floatingActionButton = {
            if (tab == TAB_REMINDERS) {
                ExtendedFloatingActionButton(
                    onClick = { editingId = NEW_REMINDER },
                    modifier = Modifier.height(64.dp),
                    shape = RoundedCornerShape(22.dp),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("New reminder", style = MaterialTheme.typography.titleLarge)
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (tab) {
                TAB_REMINDERS -> RemindersScreen(
                    reminders = reminders,
                    myUid = myUid,
                    myName = profile?.name,
                    names = names,
                    onToggleDone = { r -> vm.setDone(r.id, !r.done) },
                    onOpen = { r -> editingId = r.id },
                )
                TAB_FRIENDS -> FriendsScreen(
                    profile = profile,
                    state = friends,
                    onAdd = vm::addFriend,
                    onAccept = vm::acceptFriend,
                    onRemove = vm::removeFriendship,
                )
                else -> SettingsScreen(profile = profile, onSignOut = { vm.signOut(activity) })
            }
        }
    }
}
