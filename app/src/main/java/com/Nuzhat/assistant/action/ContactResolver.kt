package com.Nuzhat.assistant.action

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

sealed class ContactResult {
    data class Found(val displayName: String, val number: String) : ContactResult()
    object NoPermission : ContactResult()
    object NotFound : ContactResult()
}

object ContactResolver {

    fun lookup(context: Context, nameOrNumber: String): ContactResult {
        val q = nameOrNumber.trim()
        if (q.isEmpty()) return ContactResult.NotFound
        // If it looks like a phone number, use it directly.
        val digits = q.filter { it.isDigit() }
        val looksLikeNumber = digits.length >= 5 && q.all { it.isDigit() || it == '+' || it == ' ' || it == '-' || it == '(' || it == ')' }
        if (looksLikeNumber) return ContactResult.Found(q, q)

        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        if (!granted) return ContactResult.NoPermission

        val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} LIKE ?"
        val args = arrayOf("%$q%")
        val candidates = mutableListOf<Pair<String, String>>()
        try {
            context.contentResolver.query(uri, projection, selection, args, null)?.use { c ->
                val nameIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                var count = 0
                while (c.moveToNext() && count < 20) {
                    val name = if (nameIdx >= 0) c.getString(nameIdx) ?: "" else ""
                    val num = if (numIdx >= 0) c.getString(numIdx) ?: "" else ""
                    if (name.isNotBlank() && num.isNotBlank()) {
                        candidates.add(name to num)
                        count++
                    }
                }
            }
        } catch (_: SecurityException) {
            return ContactResult.NoPermission
        } catch (_: Exception) {
            return ContactResult.NotFound
        }
        if (candidates.isEmpty()) return ContactResult.NotFound
        val qLower = q.lowercase()
        val ranked = candidates.sortedWith(compareBy(
            { (n, _) -> if (n.equals(q, ignoreCase = true)) 0 else 1 },
            { (n, _) -> if (n.lowercase().startsWith(qLower)) 0 else 1 },
            { (n, _) -> if (n.lowercase().contains(qLower)) 0 else 1 },
            { (n, _) -> n.length }
        ))
        val best = ranked.first()
        return ContactResult.Found(best.first, best.second)
    }
}

object CommIntents {
    fun dialIntent(number: String): Intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(number)}")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun callIntent(number: String): Intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:${Uri.encode(number)}")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun smsIntent(number: String, body: String): Intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(number)}")).apply {
        putExtra("sms_body", body)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun whatsappIntent(numberDigits: String, body: String): Intent {
        val uri = Uri.parse("https://wa.me/$numberDigits?text=${Uri.encode(body)}")
        return Intent(Intent.ACTION_VIEW, uri).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    }

    fun digitsOnly(number: String): String = number.filter { it.isDigit() }
}
