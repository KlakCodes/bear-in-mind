package com.example.bearinmind.data

import android.content.Context
import android.util.Log
import com.example.bearinmind.BuildConfig
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.firestore
import com.google.firebase.messaging.messaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import java.util.Date
import java.util.UUID

/**
 * Everything that talks to Firebase and to the Cloudflare Worker.
 *
 * Firestore layout:
 *  - users/{uid}            name, email, friendCode, devices {installId: fcmToken}   (private to that user)
 *  - friendCodes/{code}     uid, name                                                (lookup only)
 *  - friendships/{a_b}      members [a, b], requestedBy, status pending|accepted, names {uid: name}
 *  - reminders/{id}         title, dueAt, createdBy, createdByName, members [...], done, deleted
 */
class BearInMindRepository(context: Context) {

    private val auth = Firebase.auth
    private val db = Firebase.firestore
    private val prefs = context.getSharedPreferences("bearinmind", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    /** Short messages for the user (errors, confirmations), shown as snackbars. */
    val messages: SharedFlow<String> = _messages

    fun post(message: String) {
        _messages.tryEmit(message)
    }

    val uid: String? get() = auth.currentUser?.uid

    val authState: Flow<String?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.uid) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }.distinctUntilChanged()

    /** Random ID for this install, so each phone keeps its own push token in the user doc. */
    private val installId: String
        get() = prefs.getString(KEY_INSTALL_ID, null)
            ?: UUID.randomUUID().toString().also { prefs.edit().putString(KEY_INSTALL_ID, it).apply() }

    private val myName: String
        get() = prefs.getString(KEY_NAME, null) ?: auth.currentUser?.displayName ?: "A friend"

    // ---------------------------------------------------------------- profile

    /** Makes sure users/{uid} exists with a friend code. Safe to call on every launch. */
    suspend fun ensureProfile(): Profile {
        val user = auth.currentUser ?: error("Not signed in")
        val userRef = db.collection("users").document(user.uid)
        val snap = userRef.get().await()
        val existingCode = snap.getString("friendCode")
        if (existingCode != null) {
            val profile = Profile(user.uid, snap.getString("name") ?: myName, existingCode)
            prefs.edit().putString(KEY_NAME, profile.name).apply()
            return profile
        }

        val name = user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore('@')
            ?: "Friend"
        repeat(5) {
            val code = newFriendCode()
            val codeRef = db.collection("friendCodes").document(code)
            val claimed = db.runTransaction { tx ->
                if (tx.get(codeRef).exists()) {
                    false
                } else {
                    tx.set(codeRef, mapOf("uid" to user.uid, "name" to name))
                    tx.set(
                        userRef,
                        mapOf("name" to name, "email" to (user.email ?: ""), "friendCode" to code),
                        SetOptions.merge(),
                    )
                    true
                }
            }.await()
            if (claimed) {
                prefs.edit().putString(KEY_NAME, name).apply()
                return Profile(user.uid, name, code)
            }
        }
        error("Couldn't create a friend code. Please try again.")
    }

    fun profileFlow(uid: String): Flow<Profile?> = callbackFlow {
        val reg = db.collection("users").document(uid).addSnapshotListener { snap, err ->
            if (err != null) {
                Log.w(TAG, "profile listener", err)
                return@addSnapshotListener
            }
            val code = snap?.getString("friendCode")
            trySend(if (code == null) null else Profile(uid, snap?.getString("name") ?: "", code))
        }
        awaitClose { reg.remove() }
    }

    // ---------------------------------------------------------------- push tokens

    suspend fun registerDevice() {
        val uid = uid ?: return
        val token = Firebase.messaging.token.await()
        saveDeviceToken(uid, token)
    }

    fun onNewToken(token: String) {
        val uid = uid ?: return
        scope.launch {
            runCatching { saveDeviceToken(uid, token) }.onFailure { Log.w(TAG, "save token", it) }
        }
    }

    private suspend fun saveDeviceToken(uid: String, token: String) {
        db.collection("users").document(uid)
            .set(mapOf("devices" to mapOf(installId to token)), SetOptions.merge())
            .await()
    }

    suspend fun signOut() {
        val uid = uid
        if (uid != null) {
            // Stop pushes to this phone. Best effort: don't block sign-out if we're offline.
            withTimeoutOrNull(5_000) {
                runCatching {
                    db.collection("users").document(uid)
                        .update(FieldPath.of("devices", installId), FieldValue.delete())
                        .await()
                }
            }
        }
        auth.signOut()
        prefs.edit().remove(KEY_NAME).apply()
    }

    // ---------------------------------------------------------------- reminders

    private fun remindersQuery(uid: String): Query =
        db.collection("reminders").whereArrayContains("members", uid)

    /** Live list of every reminder you're a member of, including done and deleted ones. */
    fun remindersFlow(uid: String): Flow<List<Reminder>> =
        remindersQuery(uid).observe { snap -> snap.documents.mapNotNull { it.toReminder() } }

    /** One-off fetch for background sync. Uses the server if it can, otherwise the offline cache. */
    suspend fun fetchReminders(): List<Reminder> {
        val uid = uid ?: return emptyList()
        val query = remindersQuery(uid)
        val snap = try {
            query.get(Source.SERVER).await()
        } catch (e: Exception) {
            Log.i(TAG, "server fetch failed, using cache", e)
            query.get(Source.CACHE).await()
        }
        return snap.documents.mapNotNull { it.toReminder() }
    }

    fun createReminder(title: String, dueAt: Long, friendUids: List<String>): Job {
        val me = uid ?: return Job().apply { complete() }
        val ref = db.collection("reminders").document()
        val data = mapOf(
            "title" to title.trim(),
            "dueAt" to Timestamp(Date(dueAt)),
            "createdBy" to me,
            "createdByName" to myName,
            "members" to (listOf(me) + friendUids).distinct(),
            "done" to false,
            "deleted" to false,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        return writeThenNotify(ref.id, ref.set(data), "Couldn't save the reminder")
    }

    fun updateReminder(id: String, title: String, dueAt: Long): Job {
        val task = db.collection("reminders").document(id).update(
            mapOf(
                "title" to title.trim(),
                "dueAt" to Timestamp(Date(dueAt)),
                "done" to false,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )
        return writeThenNotify(id, task, "Couldn't update the reminder")
    }

    fun setDone(id: String, done: Boolean): Job {
        val task = db.collection("reminders").document(id).update(
            mapOf("done" to done, "updatedAt" to FieldValue.serverTimestamp()),
        )
        return writeThenNotify(id, task, "Couldn't update the reminder")
    }

    /**
     * Deleting is a soft delete (deleted = true) so the Worker can still read who the reminder was
     * shared with and tell their phones to cancel the alarm.
     */
    fun deleteReminder(id: String): Job {
        val task = db.collection("reminders").document(id).update(
            mapOf("deleted" to true, "updatedAt" to FieldValue.serverTimestamp()),
        )
        return writeThenNotify(id, task, "Couldn't delete the reminder")
    }

    /**
     * Firestore applies writes locally straight away (so the UI updates instantly) and sends them
     * when it can. Once the server has the change, ask the Worker to alert everyone's phones.
     */
    private fun writeThenNotify(reminderId: String, write: Task<Void>, failureMessage: String): Job =
        scope.launch {
            try {
                write.await()
            } catch (e: Exception) {
                Log.w(TAG, failureMessage, e)
                post("$failureMessage: ${e.localizedMessage}")
                return@launch
            }
            notifyMembers(reminderId)
        }

    /** POST {reminderId} to the Cloudflare Worker, which pushes a "sync" message to every member. */
    private suspend fun notifyMembers(reminderId: String) = withContext(Dispatchers.IO) {
        val base = BuildConfig.NOTIFY_URL
        if (base.isBlank()) return@withContext
        try {
            val idToken = auth.currentUser?.getIdToken(false)?.await()?.token ?: return@withContext
            val conn = URL(base.trimEnd('/') + "/notify").openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Authorization", "Bearer $idToken")
            conn.outputStream.use {
                it.write(JSONObject().put("reminderId", reminderId).toString().toByteArray())
            }
            val code = conn.responseCode
            if (code !in 200..299) Log.w(TAG, "notify returned HTTP $code")
            conn.disconnect()
        } catch (e: Exception) {
            // Not fatal: friends' phones still pick the change up on their next periodic sync.
            Log.w(TAG, "notify failed", e)
        }
    }

    // ---------------------------------------------------------------- friends

    fun friendsFlow(uid: String): Flow<FriendsState> =
        db.collection("friendships").whereArrayContains("members", uid).observe { snap ->
            val friends = mutableListOf<Friend>()
            val incoming = mutableListOf<Friend>()
            val outgoing = mutableListOf<Friend>()
            for (doc in snap.documents) {
                val members = doc.stringList("members")
                val other = members.firstOrNull { it != uid } ?: continue
                val names = doc.get("names") as? Map<*, *>
                val friend = Friend(other, names?.get(other) as? String ?: "Friend", doc.id)
                when {
                    doc.getString("status") == "accepted" -> friends += friend
                    doc.getString("requestedBy") == uid -> outgoing += friend
                    else -> incoming += friend
                }
            }
            FriendsState(
                friends.sortedBy { it.name.lowercase() },
                incoming.sortedBy { it.name.lowercase() },
                outgoing.sortedBy { it.name.lowercase() },
            )
        }

    /** Sends a friend request to whoever owns [rawCode]. Returns a message to show the user. */
    suspend fun addFriendByCode(rawCode: String): String {
        val me = uid ?: return "You're not signed in."
        val code = rawCode.uppercase().filter { it.isLetterOrDigit() }
        if (code.length != CODE_LENGTH) return "Friend codes are $CODE_LENGTH characters long."

        val codeSnap = db.collection("friendCodes").document(code).get(Source.SERVER).await()
        val otherUid = codeSnap.getString("uid") ?: return "No one has the code $code."
        if (otherUid == me) return "That's your own code!"
        val otherName = codeSnap.getString("name") ?: "your friend"

        val pair = listOf(me, otherUid).sorted()
        val ref = db.collection("friendships").document(pair.joinToString("_"))
        val existing = ref.get(Source.SERVER).await()
        if (existing.exists()) {
            return when {
                existing.getString("status") == "accepted" -> "You're already friends with $otherName."
                existing.getString("requestedBy") == otherUid -> {
                    // They already asked us, so adding their code accepts it.
                    ref.update("status", "accepted").await()
                    "You're now friends with $otherName."
                }
                else -> "You've already sent $otherName a request."
            }
        }
        ref.set(
            mapOf(
                "members" to pair,
                "requestedBy" to me,
                "status" to "pending",
                "names" to mapOf(me to myName, otherUid to otherName),
                "createdAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        return "Request sent. $otherName will see it in their Friends tab."
    }

    suspend fun acceptFriend(pairId: String) {
        db.collection("friendships").document(pairId).update("status", "accepted").await()
    }

    /** Declines a request, cancels one you sent, or removes a friend. */
    suspend fun removeFriendship(pairId: String) {
        db.collection("friendships").document(pairId).delete().await()
    }

    // ---------------------------------------------------------------- helpers

    private fun <T> Query.observe(map: (QuerySnapshot) -> T): Flow<T> = callbackFlow {
        val reg = addSnapshotListener { snap, err ->
            if (err != null) {
                // Usually PERMISSION_DENIED just after signing out. Keep the last value.
                Log.w(TAG, "listener", err)
                return@addSnapshotListener
            }
            if (snap != null) trySend(map(snap))
        }
        awaitClose { reg.remove() }
    }

    private fun DocumentSnapshot.stringList(field: String): List<String> =
        (get(field) as? List<*>)?.filterIsInstance<String>() ?: emptyList()

    private fun DocumentSnapshot.toReminder(): Reminder? {
        val title = getString("title") ?: return null
        val due = getTimestamp("dueAt") ?: return null
        return Reminder(
            id = id,
            title = title,
            dueAt = due.toDate().time,
            createdBy = getString("createdBy") ?: "",
            createdByName = getString("createdByName") ?: "",
            members = stringList("members"),
            done = getBoolean("done") == true,
            deleted = getBoolean("deleted") == true,
        )
    }

    private fun newFriendCode(): String {
        val random = SecureRandom()
        return (1..CODE_LENGTH).map { CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)] }.joinToString("")
    }

    companion object {
        private const val TAG = "BearInMindRepository"
        private const val KEY_INSTALL_ID = "install_id"
        private const val KEY_NAME = "my_name"
        const val CODE_LENGTH = 6
        // No 0/O, 1/I/L, so codes are easy to read out loud.
        private const val CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
    }
}
