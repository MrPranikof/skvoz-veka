package ru.skvozveka

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

internal const val GUEST_ACCOUNT = "guest"

internal data class CampaignSnapshot(val json: String, val lastSeen: Long)

internal class ProfileDatabase(context: Context, name: String = "campaign.db") :
    SQLiteOpenHelper(context.applicationContext ?: context, name, null, 2) {

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE accounts (
                id TEXT PRIMARY KEY NOT NULL,
                login TEXT UNIQUE,
                password_hash BLOB,
                salt BLOB,
                admin INTEGER NOT NULL CHECK (admin IN (0, 1))
            )
        """.trimIndent())
        db.execSQL("CREATE UNIQUE INDEX one_admin ON accounts(admin) WHERE admin = 1")
        db.execSQL("INSERT INTO accounts (id, admin) VALUES (?, 0)", arrayOf(GUEST_ACCOUNT))
        db.execSQL("""
            CREATE TABLE campaigns (
                account_id TEXT PRIMARY KEY NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
                snapshot TEXT NOT NULL,
                last_seen INTEGER NOT NULL
            )
        """.trimIndent())
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        check(oldVersion == 1 && newVersion == 2)
        onCreate(db)
        db.execSQL("""
            INSERT INTO campaigns (account_id, snapshot, last_seen)
            SELECT ?, snapshot, last_seen FROM campaign WHERE slot = 1
        """.trimIndent(), arrayOf(GUEST_ACCOUNT))
        db.execSQL("DROP TABLE campaign")
    }

    fun campaign(accountId: String): CampaignSnapshot? =
        readableDatabase.query("campaigns", arrayOf("snapshot", "last_seen"), "account_id = ?",
            arrayOf(accountId), null, null, null)
            .use { if (it.moveToFirst()) CampaignSnapshot(it.getString(0), it.getLong(1)) else null }

    fun saveCampaign(accountId: String, snapshot: CampaignSnapshot) {
        val values = ContentValues().apply {
            put("account_id", accountId)
            put("snapshot", snapshot.json)
            put("last_seen", snapshot.lastSeen)
        }
        writableDatabase.replaceOrThrow("campaigns", null, values)
    }
}
