package com.example.tools

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.ContactsContract
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.model.ToolKind
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.Tool
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

private const val TAG = "DeviceToolExecutor"

data class ToolExecutionResult(
    val kind: ToolKind,
    val badgeLabel: String,
    val success: Boolean,
    val payload: JsonObject,
)

class DeviceToolExecutor(private val context: Context) {

    fun buildTools(): List<Tool> {
        val openApp = FunctionDeclaration(
            name = "openApp",
            description = "Launch an installed Android app on the user's phone by package name or common app name (e.g., YouTube, Instagram, Calculator, Spotify, Gmail, WhatsApp, Camera, Settings).",
            parameters = mapOf(
                "packageName" to Schema.string(
                    description = "Android package name (like com.google.android.youtube) or app name if package is uncertain."
                )
            )
        )

        val searchAndCallContact = FunctionDeclaration(
            name = "searchAndCallContact",
            description = "Search the user's Android Contacts by name and immediately initiate a phone call.",
            parameters = mapOf(
                "contactName" to Schema.string(
                    description = "Full or first name of the contact to call."
                )
            )
        )

        val sendWhatsAppMessage = FunctionDeclaration(
            name = "sendWhatsAppMessage",
            description = "Find a contact by name (or accept a phone number) and open WhatsApp with a pre-filled text message ready to send.",
            parameters = mapOf(
                "contactName" to Schema.string(
                    description = "Contact name from Android Contacts or phone number with country code."
                ),
                "message" to Schema.string(
                    description = "The message body text to pre-fill in WhatsApp."
                )
            )
        )

        val sendGmail = FunctionDeclaration(
            name = "sendGmail",
            description = "Open Gmail (or the default email app) with a pre-filled recipient email, subject, and body ready to send.",
            parameters = mapOf(
                "recipientEmail" to Schema.string(
                    description = "Recipient email address, or a contact name if email should be looked up in Contacts."
                ),
                "subject" to Schema.string(
                    description = "Short clear email subject line."
                ),
                "body" to Schema.string(
                    description = "Email message body."
                )
            )
        )

        return listOf(
            Tool.functionDeclarations(
                listOf(openApp, searchAndCallContact, sendWhatsAppMessage, sendGmail)
            )
        )
    }

    fun execute(name: String, args: Map<String, kotlinx.serialization.json.JsonElement>): ToolExecutionResult {
        triggerHaptic()
        return when (name) {
            "openApp" -> {
                val pkg = args["packageName"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
                executeOpenApp(pkg)
            }
            "searchAndCallContact" -> {
                val contact = args["contactName"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
                executeSearchAndCall(contact)
            }
            "sendWhatsAppMessage" -> {
                val contact = args["contactName"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
                val message = args["message"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
                executeSendWhatsApp(contact, message)
            }
            "sendGmail" -> {
                val recipient = args["recipientEmail"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
                val subject = args["subject"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
                val body = args["body"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
                executeSendGmail(recipient, subject, body)
            }
            else -> ToolExecutionResult(
                kind = ToolKind.OPEN_APP,
                badgeLabel = name,
                success = false,
                payload = buildJsonObject {
                    put("status", JsonPrimitive("error"))
                    put("message", JsonPrimitive("Unknown tool: $name"))
                }
            )
        }
    }

    private fun executeOpenApp(rawInput: String): ToolExecutionResult {
        if (rawInput.isBlank()) {
            return errorResult(ToolKind.OPEN_APP, "Open App", "No app name or package was provided.")
        }

        val pm = context.packageManager
        val normalized = rawInput.lowercase()

        // 1. Direct package match
        var launchIntent = pm.getLaunchIntentForPackage(rawInput)
        var resolvedLabel = APP_ALIASES.entries.firstOrNull { it.value == rawInput }?.key ?: rawInput

        // 2. Common alias lookup
        if (launchIntent == null) {
            val aliasPackage = APP_ALIASES[normalized]
                ?: APP_ALIASES.entries.firstOrNull { normalized.contains(it.key) }?.value
            if (aliasPackage != null) {
                launchIntent = pm.getLaunchIntentForPackage(aliasPackage)
                resolvedLabel = aliasPackage.substringAfterLast('.').replaceFirstChar { it.uppercase() }
            }
        }

        // 3. Installed launcher label search (Play-compliant via <queries> MAIN/LAUNCHER)
        if (launchIntent == null) {
            val queryIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val apps = pm.queryIntentActivities(queryIntent, 0)
            val match = apps.firstOrNull { resolveInfo ->
                val label = resolveInfo.loadLabel(pm).toString().lowercase()
                val pkg = resolveInfo.activityInfo.packageName.lowercase()
                label == normalized || label.contains(normalized) || pkg.contains(normalized)
            }
            if (match != null) {
                resolvedLabel = match.loadLabel(pm).toString()
                launchIntent = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
            }
        }

        if (launchIntent == null) {
            // Try Settings shortcut gracefully
            if (normalized.contains("setting")) {
                val settingsIntent = Intent(android.provider.Settings.ACTION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                return startActivitySafe(settingsIntent, ToolKind.OPEN_APP, "Settings")
            }
            return errorResult(
                ToolKind.OPEN_APP,
                rawInput.take(18),
                "Could not find an installed app matching '$rawInput'."
            )
        }

        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return startActivitySafe(launchIntent, ToolKind.OPEN_APP, resolvedLabel.take(18))
    }

    private fun executeSearchAndCall(contactName: String): ToolExecutionResult {
        if (contactName.isBlank()) {
            return errorResult(ToolKind.CALL_CONTACT, "Call", "No contact name provided.")
        }

        // Allow direct phone number input
        val digitsOnly = contactName.filter { it.isDigit() || it == '+' }
        val resolvedContact: Pair<String, String>? = if (digitsOnly.length >= 7) {
            contactName to digitsOnly
        } else {
            if (!hasPermission(Manifest.permission.READ_CONTACTS)) {
                return errorResult(
                    ToolKind.CALL_CONTACT,
                    "Contacts Off",
                    "READ_CONTACTS permission is not granted. Ask the user to enable Contacts in Voice & Guardrails."
                )
            }
            findPhoneContact(contactName)
        }

        if (resolvedContact == null) {
            return errorResult(
                ToolKind.CALL_CONTACT,
                "Not Found",
                "No contact named '$contactName' with a phone number was found."
            )
        }

        val (displayName, phoneNumber) = resolvedContact
        val hasCallPerm = hasPermission(Manifest.permission.CALL_PHONE)
        val action = if (hasCallPerm) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(action, Uri.parse("tel:${Uri.encode(phoneNumber)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.startActivity(intent)
            ToolExecutionResult(
                kind = ToolKind.CALL_CONTACT,
                badgeLabel = if (hasCallPerm) "Calling $displayName" else "Dialing $displayName",
                success = true,
                payload = buildJsonObject {
                    put("status", JsonPrimitive("success"))
                    put("contactName", JsonPrimitive(displayName))
                    put("action", JsonPrimitive(if (hasCallPerm) "ACTION_CALL" else "ACTION_DIAL"))
                    put(
                        "note",
                        JsonPrimitive(
                            if (hasCallPerm) "Call started directly."
                            else "Opened dialer because CALL_PHONE permission is not granted yet."
                        )
                    )
                }
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to place call", e)
            errorResult(ToolKind.CALL_CONTACT, "Call Failed", e.localizedMessage ?: "Unable to open phone call.")
        }
    }

    private fun executeSendWhatsApp(contactName: String, message: String): ToolExecutionResult {
        if (contactName.isBlank()) {
            return errorResult(ToolKind.WHATSAPP, "WhatsApp", "No contact name or phone number provided.")
        }

        val directDigits = contactName.filter { it.isDigit() }
        val resolved: Pair<String, String>? = if (directDigits.length >= 8) {
            contactName to directDigits
        } else {
            if (!hasPermission(Manifest.permission.READ_CONTACTS)) {
                return errorResult(
                    ToolKind.WHATSAPP,
                    "Contacts Off",
                    "READ_CONTACTS permission is required to find $contactName for WhatsApp."
                )
            }
            findPhoneContact(contactName)?.let { (name, phone) ->
                name to phone.filter { it.isDigit() }
            }
        }

        if (resolved == null || resolved.second.isBlank()) {
            return errorResult(
                ToolKind.WHATSAPP,
                "Not Found",
                "Could not find a phone number for '$contactName'."
            )
        }

        val (displayName, cleanDigits) = resolved
        val encodedMsg = URLEncoder.encode(message, StandardCharsets.UTF_8.name())
        val waUri = Uri.parse("https://wa.me/$cleanDigits?text=$encodedMsg")

        val pm = context.packageManager
        val targetPackage = when {
            isPackageInstalled(pm, "com.whatsapp") -> "com.whatsapp"
            isPackageInstalled(pm, "com.whatsapp.w4b") -> "com.whatsapp.w4b"
            else -> null
        }

        val intent = Intent(Intent.ACTION_VIEW, waUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (targetPackage != null) {
                setPackage(targetPackage)
            }
        }

        return try {
            context.startActivity(intent)
            ToolExecutionResult(
                kind = ToolKind.WHATSAPP,
                badgeLabel = "WhatsApp · $displayName",
                success = true,
                payload = buildJsonObject {
                    put("status", JsonPrimitive("success"))
                    put("contactName", JsonPrimitive(displayName))
                    put("appOpened", JsonPrimitive(targetPackage ?: "web_wa_me"))
                    put("message", JsonPrimitive("WhatsApp opened with pre-filled message ready to tap send."))
                }
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to open WhatsApp", e)
            errorResult(ToolKind.WHATSAPP, "WhatsApp Error", e.localizedMessage ?: "WhatsApp could not be opened.")
        }
    }

    private fun executeSendGmail(recipientInput: String, subject: String, body: String): ToolExecutionResult {
        var resolvedEmail = recipientInput
        if (!recipientInput.contains("@") && hasPermission(Manifest.permission.READ_CONTACTS)) {
            resolvedEmail = findEmailContact(recipientInput) ?: recipientInput
        }

        if (!resolvedEmail.contains("@")) {
            return errorResult(
                ToolKind.GMAIL,
                "No Email",
                "Could not find a valid email address for '$recipientInput'."
            )
        }

        val mailtoUri = Uri.parse("mailto:${Uri.encode(resolvedEmail)}")
        val intent = Intent(Intent.ACTION_SENDTO, mailtoUri).apply {
            putExtra(Intent.EXTRA_EMAIL, arrayOf(resolvedEmail))
            if (subject.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, subject)
            if (body.isNotBlank()) putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (isPackageInstalled(context.packageManager, "com.google.android.gm")) {
                setPackage("com.google.android.gm")
            }
        }

        return try {
            context.startActivity(intent)
            ToolExecutionResult(
                kind = ToolKind.GMAIL,
                badgeLabel = "Gmail · ${resolvedEmail.substringBefore('@')}",
                success = true,
                payload = buildJsonObject {
                    put("status", JsonPrimitive("success"))
                    put("recipientEmail", JsonPrimitive(resolvedEmail))
                    put("message", JsonPrimitive("Email draft opened in Gmail ready to send."))
                }
            )
        } catch (e: Exception) {
            // Retry without package restriction if Gmail rejects direct launch
            return try {
                val fallback = Intent(Intent.ACTION_SENDTO, mailtoUri).apply {
                    putExtra(Intent.EXTRA_EMAIL, arrayOf(resolvedEmail))
                    putExtra(Intent.EXTRA_SUBJECT, subject)
                    putExtra(Intent.EXTRA_TEXT, body)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                ToolExecutionResult(
                    kind = ToolKind.GMAIL,
                    badgeLabel = "Mail · ${resolvedEmail.substringBefore('@')}",
                    success = true,
                    payload = buildJsonObject {
                        put("status", JsonPrimitive("success"))
                        put("recipientEmail", JsonPrimitive(resolvedEmail))
                        put("message", JsonPrimitive("Opened email composer ready to send."))
                    }
                )
            } catch (ex: Exception) {
                Log.e(TAG, "Failed to launch email intent", ex)
                errorResult(ToolKind.GMAIL, "Mail Error", ex.localizedMessage ?: "No email app available.")
            }
        }
    }

    private fun findPhoneContact(query: String): Pair<String, String>? {
        val normalized = query.lowercase()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
        )
        val selection = "LOWER(${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME}) LIKE ?"
        val args = arrayOf("%$normalized%")

        var bestMatch: Pair<String, String>? = null
        return try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                args,
                null
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else continue
                    val number = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else continue
                    if (number.isBlank()) continue
                    if (name.equals(query, ignoreCase = true)) {
                        return name to number
                    }
                    if (bestMatch == null) {
                        bestMatch = name to number
                    }
                }
            }
            bestMatch
        } catch (e: Exception) {
            Log.e(TAG, "Contacts phone query failed", e)
            null
        }
    }

    private fun findEmailContact(query: String): String? {
        val normalized = query.lowercase()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Email.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Email.ADDRESS,
        )
        val selection = "LOWER(${ContactsContract.CommonDataKinds.Email.DISPLAY_NAME}) LIKE ?"
        val args = arrayOf("%$normalized%")

        return try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Email.CONTENT_URI,
                projection,
                selection,
                args,
                null
            )?.use { cursor ->
                val addrIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Email.ADDRESS)
                if (cursor.moveToFirst() && addrIdx >= 0) {
                    cursor.getString(addrIdx)?.takeIf { it.contains("@") }
                } else {
                    null
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Contacts email query failed", e)
            null
        }
    }

    private fun startActivitySafe(intent: Intent, kind: ToolKind, label: String): ToolExecutionResult {
        return try {
            context.startActivity(intent)
            ToolExecutionResult(
                kind = kind,
                badgeLabel = "Opened $label",
                success = true,
                payload = buildJsonObject {
                    put("status", JsonPrimitive("success"))
                    put("app", JsonPrimitive(label))
                    put("message", JsonPrimitive("$label launched successfully."))
                }
            )
        } catch (e: Exception) {
            Log.e(TAG, "Unable to launch $label", e)
            errorResult(kind, label, e.localizedMessage ?: "Failed to launch $label.")
        }
    }

    private fun errorResult(kind: ToolKind, label: String, reason: String): ToolExecutionResult =
        ToolExecutionResult(
            kind = kind,
            badgeLabel = label,
            success = false,
            payload = buildJsonObject {
                put("status", JsonPrimitive("error"))
                put("message", JsonPrimitive(reason))
            }
        )

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun isPackageInstalled(pm: PackageManager, pkg: String): Boolean =
        try {
            pm.getPackageInfo(pkg, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }

    private fun triggerHaptic() {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(45L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(45L)
            }
        } catch (_: Exception) {
            // Optional tactile polish
        }
    }

    companion object {
        private val APP_ALIASES = mapOf(
            "youtube" to "com.google.android.youtube",
            "instagram" to "com.instagram.android",
            "calculator" to "com.google.android.calculator",
            "whatsapp" to "com.whatsapp",
            "gmail" to "com.google.android.gm",
            "spotify" to "com.spotify.music",
            "chrome" to "com.android.chrome",
            "maps" to "com.google.android.apps.maps",
            "camera" to "com.android.camera",
            "clock" to "com.google.android.deskclock",
            "calendar" to "com.google.android.calendar",
            "photos" to "com.google.android.apps.photos",
            "messages" to "com.google.android.apps.messaging",
        )
    }
}
