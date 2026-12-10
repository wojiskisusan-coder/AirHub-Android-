package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.google.firebase.firestore.PersistentCacheSettings

object FirebaseProvider {
    @Volatile
    private var cachedDb: FirebaseFirestore? = null

    fun db(context: Context): FirebaseFirestore {
        cachedDb?.let { return it }
        synchronized(this) {
            cachedDb?.let { return it }
            val appCtx = context.applicationContext
            val dbId = appCtx.getString(R.string.firestore_database_id)
            val app = FirebaseApp.getInstance()
            val instance = FirebaseFirestore.getInstance(app, dbId)
            try {
                val settings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(
                        PersistentCacheSettings.newBuilder()
                            .setSizeBytes(100L * 1024L * 1024L)
                            .build()
                    )
                    .build()
                instance.firestoreSettings = settings
            } catch (_: IllegalStateException) {
                // Already initialized
            } catch (_: Exception) {
                try {
                    instance.firestoreSettings = FirebaseFirestoreSettings.Builder()
                        .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                        .build()
                } catch (_: Exception) {
                }
            }
            cachedDb = instance
            return instance
        }
    }

    fun makeConversationId(uidA: String, uidB: String): String {
        val sorted = listOf(uidA, uidB).sorted()
        return "${sorted[0]}__${sorted[1]}"
    }

    fun normalizeHandle(raw: String, fallbackName: String): String {
        val stripped = raw.trim().removePrefix("@").replace(Regex("[^a-zA-Z0-9_]"), "").lowercase()
        val fallback = fallbackName.trim().replace(Regex("[^a-zA-Z0-9_]"), "_").lowercase().ifBlank { "airhub_user" }
        val base = (stripped.ifBlank { fallback }).take(BlueprintLimits.HANDLE_MAX - 1)
        return "@$base"
    }

    fun isSuperAdminEmail(email: String?): Boolean {
        return !email.isNullOrBlank() && email.trim().equals(SUPER_ADMIN_EMAIL, ignoreCase = true)
    }

    fun formatAppError(err: Throwable?, fallback: String): String {
        if (err == null) return fallback
        val msg = err.localizedMessage ?: err.message ?: return fallback
        return if (msg.contains("PERMISSION_DENIED", ignoreCase = true)) {
            "Permission denied by Firestore rules. Verify your profile/session is active."
        } else {
            msg
        }
    }
}
