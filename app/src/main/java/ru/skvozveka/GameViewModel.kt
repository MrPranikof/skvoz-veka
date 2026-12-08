package ru.skvozveka

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel

class GameViewModel(application: Application) : AndroidViewModel(application) {
    internal val storage = GameStorage(application.getSharedPreferences("history", Context.MODE_PRIVATE), application)
    var game by mutableStateOf(storage.restore())
        private set
    var demo by mutableStateOf(false)
        private set
    var administrator by mutableStateOf(false)
        private set

    fun signIn(pin: String): Boolean {
        administrator = pin == "862413"
        return administrator
    }

    fun signOut() {
        leaveDemo()
        administrator = false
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

    override fun onCleared() = storage.close()
}
