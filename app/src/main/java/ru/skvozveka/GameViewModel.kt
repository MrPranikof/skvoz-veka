package ru.skvozveka

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val profiles = ProfileRepository(application)
    internal var account by mutableStateOf(profiles.active())
        private set
    internal var storage = profiles.storageFor(account)
        private set
    var game by mutableStateOf(storage.restore())
        private set
    var demo by mutableStateOf(false)
        private set
    val administrator get() = account?.admin == true

    suspend fun signIn(login: String, password: String): Boolean {
        val next = profiles.authenticate(login, password) ?: return false
        switchAccount(next)
        return true
    }

    suspend fun register(login: String, password: String): Boolean {
        val next = profiles.register(login, password) ?: return false
        switchAccount(next)
        return true
    }

    fun signOut() = switchAccount(null)

    private fun switchAccount(next: LocalAccount?) {
        save()
        val nextStorage = profiles.storageFor(next)
        val nextGame = nextStorage.restore()
        profiles.setActive(next)
        storage = nextStorage
        account = next
        demo = false
        game = nextGame
    }

    fun update(operation: (Game) -> Game) {
        game = operation(game)
    }

    fun save() {
        if (!demo) storage.save(game)
    }

    fun startDemo(selection: Int): Boolean {
        if (!administrator) return false
        save()
        game = demoGame(selection)
        demo = true
        return true
    }

    fun leaveDemo() {
        if (!demo) return
        game = storage.restore()
        demo = false
    }

    fun reset() {
        demo = false
        game = Game()
    }

    override fun onCleared() = profiles.close()
}
