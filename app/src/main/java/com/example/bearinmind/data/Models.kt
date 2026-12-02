package com.example.bearinmind.data

/** A reminder shared between [members] (user IDs). Everyone in [members] gets an alarm at [dueAt]. */
data class Reminder(
    val id: String,
    val title: String,
    /** Due time in epoch milliseconds. */
    val dueAt: Long,
    val createdBy: String,
    val createdByName: String,
    val members: List<String>,
    val done: Boolean,
    val deleted: Boolean,
)

data class Profile(
    val uid: String,
    val name: String,
    val friendCode: String,
)

data class Friend(
    val uid: String,
    val name: String,
    /** ID of the friendships document, `<smaller uid>_<larger uid>`. */
    val pairId: String,
)

data class FriendsState(
    val friends: List<Friend> = emptyList(),
    /** Requests other people have sent you. */
    val incoming: List<Friend> = emptyList(),
    /** Requests you've sent that haven't been accepted yet. */
    val outgoing: List<Friend> = emptyList(),
)
