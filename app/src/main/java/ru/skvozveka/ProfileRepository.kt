package ru.skvozveka

import android.content.Context
import android.database.sqlite.SQLiteDatabase

internal class ProfileRepository(private val context: Context) {
    private val database = ProfileDatabase(context)
    private val accounts = LocalAccounts(context.getSharedPreferences("accounts", Context.MODE_PRIVATE), database)
        .also { it.importLegacy(); it.ensureAdministrator() }

    fun active() = accounts.active()
    fun setActive(account: LocalAccount?) = accounts.setActive(account)
    suspend fun authenticate(login: String, password: String) = accounts.authenticate(login, password)
    suspend fun register(login: String, password: String) =
        accounts.register(login, password)

    fun storageFor(account: LocalAccount?): GameStorage {
        val preferences = context.getSharedPreferences(
            account?.let { "profile-${it.id}" } ?: "history", Context.MODE_PRIVATE,
        )
        if (account != null) importCampaign(account.id)
        return GameStorage(preferences, database, account?.id ?: GUEST_ACCOUNT)
    }

    private fun importCampaign(accountId: String) {
        if (database.campaign(accountId) != null) return
        val oldFile = context.getDatabasePath("campaign-$accountId.db")
        if (!oldFile.isFile) return
        val snapshot = SQLiteDatabase.openDatabase(oldFile.path, null, SQLiteDatabase.OPEN_READONLY).use { old ->
            old.rawQuery("SELECT snapshot, last_seen FROM campaign WHERE slot = 1", null).use {
                if (it.moveToFirst()) CampaignSnapshot(it.getString(0), it.getLong(1)) else null
            }
        }
        if (snapshot != null) database.saveCampaign(accountId, snapshot)
    }

    fun close() = database.close()
}
