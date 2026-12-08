package ru.skvozveka

import android.content.Context
import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ProfileDefenseTest {
    @Test
    fun accountsAuthenticateAndKeepSeparateCampaigns() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefix = "account-test-${UUID.randomUUID()}"
        val preferences = context.getSharedPreferences(prefix, Context.MODE_PRIVATE)
        val name = "$prefix.db"
        val database = ProfileDatabase(context, name)
        val accounts = LocalAccounts(preferences, database)
        try {
            val player = requireNotNull(accounts.register("player_one", "first-password"))
            accounts.ensureAdministrator()
            val admin = requireNotNull(accounts.authenticate("admin", "admin"))
            assertFalse(player.admin)
            assertTrue(admin.admin)
            assertNull(accounts.register("PLAYER_ONE", "another-password"))
            assertNull(accounts.register("admin", "second-password"))
            assertNull(accounts.authenticate("player_one", "wrong-password"))
            assertEquals(player, accounts.authenticate("PLAYER_ONE", "first-password"))
            assertEquals(admin, accounts.authenticate("admin", "admin"))
            assertTrue(preferences.all.values.none { it == "first-password" || it == "admin-password" })

            val first = GameStorage(preferences, database, player.id)
            val second = GameStorage(preferences, database, admin.id)
            val playerGame = Game(stage = 4, gold = 12345.0, kills = 200)
            val adminGame = Game(stage = 7, gold = 98765.0, kills = 500)
            first.save(playerGame)
            assertEquals(Game(), second.restore())
            second.save(adminGame)
            assertEquals(playerGame, first.restore())
            assertEquals(adminGame, second.restore())
            accounts.setActive(player)
            assertEquals(player, LocalAccounts(preferences, database).active())
            accounts.setActive(null)
            assertNull(accounts.active())
        } finally {
            database.close()
            context.deleteDatabase(name)
            context.deleteSharedPreferences(prefix)
        }
    }

    @Test
    fun upgradesVersionOneDatabaseWithGuestProgressAndTimestamp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "guest-upgrade-${UUID.randomUUID()}.db"
        val snapshot = GameStorage.encode(Game(stage = 6, gold = 843.0)).toString()
        val lastSeen = 1_700_000_000_000L
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { old ->
            old.execSQL("CREATE TABLE campaign (slot INTEGER PRIMARY KEY, snapshot TEXT NOT NULL, last_seen INTEGER NOT NULL)")
            old.execSQL("INSERT INTO campaign VALUES (1, ?, ?)", arrayOf(snapshot, lastSeen))
            old.version = 1
        }
        val database = ProfileDatabase(context, name)
        try {
            assertEquals(CampaignSnapshot(snapshot, lastSeen), database.campaign(GUEST_ACCOUNT))
            assertEquals(2, database.readableDatabase.version)
            database.readableDatabase.rawQuery("PRAGMA foreign_key_check", null).use { assertFalse(it.moveToFirst()) }
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun importsLegacyAccountCampaignOnce() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefix = "legacy-profile-${UUID.randomUUID()}-"
        val id = UUID.randomUUID().toString()
        val legacyName = "campaign-$id.db"
        val isolated = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this
            override fun getDatabasePath(name: String) = context.getDatabasePath(prefix + name)
            override fun getSharedPreferences(name: String, mode: Int) =
                context.getSharedPreferences(prefix + name, mode)
        }
        val preferences = isolated.getSharedPreferences("accounts", Context.MODE_PRIVATE)
        val snapshot = GameStorage.encode(Game(stage = 9, gold = 750.0)).toString()
        val lastSeen = 1_700_000_000_000L
        preferences.edit().putString("id:old_player", id).putString("active", "old_player")
            .putString("salt:$id", "AQID").putString("hash:$id", "BAUG").commit()
        context.openOrCreateDatabase(prefix + legacyName, Context.MODE_PRIVATE, null).use { old ->
            old.execSQL("CREATE TABLE campaign (slot INTEGER PRIMARY KEY, snapshot TEXT, last_seen INTEGER)")
            old.execSQL("INSERT INTO campaign VALUES (1, ?, ?)", arrayOf(snapshot, lastSeen))
        }
        val profiles = ProfileRepository(isolated)
        try {
            val account = requireNotNull(profiles.active())
            assertEquals(id, account.id)
            val storage = profiles.storageFor(account)
            assertEquals(9, storage.restore().stage)
            assertEquals(1.0, storage.awaySeconds(lastSeen + 1000), 0.0)
            val guest = profiles.storageFor(null)
            guest.save(Game(stage = 2))
            storage.save(Game(stage = 11))
            assertEquals(11, profiles.storageFor(account).restore().stage)
            assertEquals(2, profiles.storageFor(null).restore().stage)
        } finally {
            profiles.close()
            context.deleteDatabase(prefix + legacyName)
            context.deleteDatabase(prefix + "campaign.db")
            context.deleteSharedPreferences(prefix + "accounts")
            context.deleteSharedPreferences(prefix + "history")
            context.deleteSharedPreferences(prefix + "profile-$id")
        }
    }

    @Test
    fun builtInAdministratorCanSignInAndCannotRegisterAgain() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "built-in-admin-${UUID.randomUUID()}"
        val database = ProfileDatabase(context, "$name.db")
        val accounts = LocalAccounts(context.getSharedPreferences(name, Context.MODE_PRIVATE), database)
        try {
            accounts.ensureAdministrator()
            accounts.ensureAdministrator()
            assertTrue(requireNotNull(accounts.authenticate("admin", "admin")).admin)
            assertNull(accounts.authenticate("admin", "wrong"))
            assertNull(accounts.register("ADMIN", "another-password"))
        } finally {
            database.close()
            context.deleteDatabase("$name.db")
            context.deleteSharedPreferences(name)
        }
    }
}
