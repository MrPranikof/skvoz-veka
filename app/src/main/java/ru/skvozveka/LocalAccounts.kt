package ru.skvozveka

import android.content.ContentValues
import android.content.SharedPreferences
import android.database.sqlite.SQLiteDatabase
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

internal data class LocalAccount(val id: String, val login: String, val admin: Boolean)

internal class LocalAccounts(
    private val preferences: SharedPreferences,
    private val database: ProfileDatabase,
) {
    private companion object {
        const val BUILTIN_ADMIN = "built-in-admin"
    }

    private data class Credentials(val account: LocalAccount, val salt: ByteArray, val hash: ByteArray)

    internal fun importLegacy() {
        if (preferences.getBoolean("sqlite_accounts_imported", false)) return
        val oldAdmin = preferences.getString("administrator", null)
        val db = database.writableDatabase
        db.beginTransaction()
        try {
            for ((key, value) in preferences.all) {
                val id = value as? String ?: continue
                if (!key.startsWith("id:")) continue
                val salt = preferences.getString("salt:$id", null) ?: continue
                val hash = preferences.getString("hash:$id", null) ?: continue
                val account = LocalAccount(id, key.removePrefix("id:"), id == oldAdmin)
                db.insertWithOnConflict("accounts", null,
                    values(account, Base64.decode(salt, Base64.NO_WRAP), Base64.decode(hash, Base64.NO_WRAP)),
                    SQLiteDatabase.CONFLICT_IGNORE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        preferences.edit().putBoolean("sqlite_accounts_imported", true).apply()
    }

    private val loginPattern = Regex("[a-z0-9_.-]{3,24}")

    private fun normalize(login: String) = login.trim().lowercase(Locale.ROOT)

    fun validLogin(login: String) = loginPattern.matches(normalize(login))

    fun ensureAdministrator() {
        val db = database.writableDatabase
        db.beginTransaction()
        try {
            if (find("admin")?.account?.id == BUILTIN_ADMIN) {
                db.setTransactionSuccessful()
                return
            }
            // Preserve a previously registered account and its campaign before reserving the login.
            val occupied = find("admin")?.account
            if (occupied != null) {
                val stem = "admin." + occupied.id.take(8)
                var replacement = stem
                var suffix = 1
                while (find(replacement) != null) {
                    replacement = "$stem-${suffix++}"
                }
                check(db.update("accounts", ContentValues().apply { put("login", replacement) },
                    "id = ?", arrayOf(occupied.id)) == 1)
            }
            db.execSQL("UPDATE accounts SET admin = 0 WHERE admin = 1")
            val salt = Base64.decode("0Xd8gZifCp2IjShLqcz52A==", Base64.NO_WRAP)
            val hash = Base64.decode("vLho+CpaHB63K4kTPCb1eD1LFJDtPmd1GylyIE7AVcI=", Base64.NO_WRAP)
            db.insertOrThrow("accounts", null, values(LocalAccount(BUILTIN_ADMIN, "admin", true), salt, hash))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun active(): LocalAccount? {
        val id = preferences.getString("active_id", null)
        if (id == null) return preferences.getString("active", null)?.let(::find)?.account
            ?.takeUnless { it.id == BUILTIN_ADMIN }
        return database.readableDatabase.query("accounts", arrayOf("id", "login", "admin"), "id = ?",
            arrayOf(id), null, null, null).use {
            if (it.moveToFirst()) LocalAccount(it.getString(0), it.getString(1), it.getInt(2) != 0) else null
        }
    }

    fun setActive(account: LocalAccount?) {
        check(preferences.edit().remove("active").putString("active_id", account?.id).commit())
    }

    private fun find(login: String): Credentials? =
        database.readableDatabase.query("accounts", arrayOf("id", "login", "admin", "salt", "password_hash"),
            "login = ?", arrayOf(login), null, null, null).use {
            if (it.moveToFirst()) Credentials(
                LocalAccount(it.getString(0), it.getString(1), it.getInt(2) != 0),
                it.getBlob(3), it.getBlob(4),
            ) else null
        }

    suspend fun authenticate(login: String, password: String): LocalAccount? {
        val credentials = find(normalize(login)) ?: return null
        val actual = if (credentials.account.id == BUILTIN_ADMIN) {
            MessageDigest.getInstance("SHA-256").apply { update(credentials.salt) }.digest(password.toByteArray())
        } else {
            derive(password, credentials.salt)
        }
        return credentials.account.takeIf { MessageDigest.isEqual(actual, credentials.hash) }
    }

    suspend fun register(login: String, password: String): LocalAccount? {
        val name = normalize(login)
        if (name == "admin" || !validLogin(name) || password.length !in 8..128 || find(name) != null) return null

        val account = LocalAccount(UUID.randomUUID().toString(), name, false)
        val salt = ByteArray(16).also(SecureRandom()::nextBytes)
        val hash = derive(password, salt)
        val inserted = database.writableDatabase.insertWithOnConflict(
            "accounts", null, values(account, salt, hash), SQLiteDatabase.CONFLICT_IGNORE,
        )
        return account.takeIf { inserted != -1L }
    }

    private fun values(account: LocalAccount, salt: ByteArray, hash: ByteArray) = ContentValues().apply {
        put("id", account.id)
        put("login", account.login)
        put("admin", if (account.admin) 1 else 0)
        put("salt", salt)
        put("password_hash", hash)
    }

    private suspend fun derive(password: String, salt: ByteArray): ByteArray = withContext(Dispatchers.Default) {
        val spec = PBEKeySpec(password.toCharArray(), salt, 1_300_000, 256)
        try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
