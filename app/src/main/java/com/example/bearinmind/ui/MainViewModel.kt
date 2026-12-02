package com.example.bearinmind.ui

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.bearinmind.Graph
import com.example.bearinmind.data.FriendsState
import com.example.bearinmind.data.Profile
import com.example.bearinmind.data.Reminder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel : ViewModel() {

    private val repo = Graph.repository
    private val scheduler = Graph.scheduler

    val uid: StateFlow<String?> = repo.authState
        .stateIn(viewModelScope, SharingStarted.Eagerly, repo.uid)

    val profile: StateFlow<Profile?> = uid
        .flatMapLatest { if (it == null) flowOf(null) else repo.profileFlow(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Live reminders, minus deleted ones. Every update also refreshes this phone's alarms. */
    val reminders: StateFlow<List<Reminder>> = uid
        .flatMapLatest { me ->
            if (me == null) flowOf(emptyList())
            else repo.remindersFlow(me).onEach { scheduler.sync(it, me) }
        }
        .map { list -> list.filterNot { it.deleted }.sortedBy { it.dueAt } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val friends: StateFlow<FriendsState> = uid
        .flatMapLatest { if (it == null) flowOf(FriendsState()) else repo.friendsFlow(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, FriendsState())

    val messages: SharedFlow<String> = repo.messages

    private val _signingIn = MutableStateFlow(false)
    val signingIn: StateFlow<Boolean> = _signingIn.asStateFlow()

    init {
        // Whenever someone signs in: make sure they have a profile + friend code, and register
        // this phone for pushes.
        viewModelScope.launch {
            uid.filterNotNull().collect {
                try {
                    repo.ensureProfile()
                    repo.registerDevice()
                } catch (e: Exception) {
                    repo.post("Setup problem: ${e.localizedMessage}")
                }
            }
        }
    }

    fun signIn(activity: Activity) {
        if (_signingIn.value) return
        _signingIn.value = true
        viewModelScope.launch {
            try {
                signInWithGoogle(activity)?.let { repo.post(it) }
            } finally {
                _signingIn.value = false
            }
        }
    }

    fun signOut(activity: Activity) {
        viewModelScope.launch {
            repo.signOut()
            scheduler.cancelAll()
            clearGoogleCredential(activity)
        }
    }

    fun createReminder(title: String, dueAt: Long, friendUids: List<String>) {
        repo.createReminder(title, dueAt, friendUids)
    }

    fun updateReminder(id: String, title: String, dueAt: Long) {
        repo.updateReminder(id, title, dueAt)
    }

    fun setDone(id: String, done: Boolean) {
        repo.setDone(id, done)
    }

    fun delete(id: String) {
        repo.deleteReminder(id)
    }

    fun addFriend(code: String) = launchWithMessage { repo.addFriendByCode(code) }

    fun acceptFriend(pairId: String) = launchWithMessage { repo.acceptFriend(pairId); null }

    fun removeFriendship(pairId: String) = launchWithMessage { repo.removeFriendship(pairId); null }

    private fun launchWithMessage(block: suspend () -> String?) {
        viewModelScope.launch {
            try {
                block()?.let { repo.post(it) }
            } catch (e: Exception) {
                repo.post("Something went wrong: ${e.localizedMessage ?: "check your connection"}")
            }
        }
    }
}
