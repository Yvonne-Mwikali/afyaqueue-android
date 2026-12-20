package com.afyaqueue.app.data.firebase

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue

/**
 * One-line AfyaDiag description of a Firestore write payload: every field
 * actually written, with its type, so "absent" vs "null" vs wrong type is
 * visible (rules distinguish all three). Personal text (names, phone,
 * notification copy) is reduced to set/empty; ids, times and enums are shown.
 */
internal object WriteDiag {
    private val redacted = setOf("patientName", "patientPhone", "title", "body", "fullName", "phone", "email")

    fun describe(path: String, data: Map<String, Any?>): String =
        "write $path {" + data.entries.sortedBy { it.key }.joinToString(", ") { (k, v) -> "$k=${value(k, v)}" } + "}"

    private fun value(key: String, v: Any?): String = when {
        v == null -> "null"
        key in redacted -> if (v is String) "string:${if (v.isEmpty()) "empty" else "set"}" else "${v.javaClass.simpleName}:set"
        v is String -> "string:\"$v\""
        v is Timestamp -> "timestamp:${v.seconds * 1000 + v.nanoseconds / 1_000_000}"
        v is Int || v is Long -> "int:$v"
        v is Boolean -> "bool:$v"
        v is FieldValue -> "serverTimestamp"
        v is List<*> -> "list:${v.size}"
        else -> "${v.javaClass.simpleName}:?"
    }
}
