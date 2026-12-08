package ru.skvozveka

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NativeRuntimeTest {
    @get:Rule val compose = createComposeRule()
    @Test fun nativeAudioPreparesLoopsMutesIndependentlyAndStopsInBackground() {
        compose.setContent { Box(Modifier) }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        lateinit var audio: GameAudio
        fun status() = compose.runOnIdle { JSONObject(audio.debugStatus()) }
        compose.runOnIdle { audio=GameAudio(context); audio.setSettings(0,55);audio.resume() }
        try {
            compose.waitUntil(8000) { status().getBoolean("isPlaying") }
            assertEquals(0.0,status().getDouble("effectiveSoundGain"),0.0)
            assertTrue(status().getDouble("effectiveMusicGain")>0)
            compose.waitUntil(8000) { status().getInt("loadedSounds")==10 }
            compose.runOnIdle { audio.setSettings(70,0); audio.play("hit","metal") }
            assertFalse(status().getBoolean("isPlaying"))
            assertEquals(0.0,status().getDouble("effectiveMusicGain"),0.0)
            assertTrue(status().getDouble("effectiveSoundGain")>0)
            compose.runOnIdle { audio.setSettings(0,55); audio.setEra(9) }
            compose.waitUntil(8000) { status().getBoolean("isPlaying") }
            compose.runOnIdle { audio.pause() }
            assertFalse(status().getBoolean("isPlaying")); assertFalse(status().getBoolean("focused"))
            compose.runOnIdle { audio.resume() }
            compose.waitUntil(8000) { status().getBoolean("isPlaying") }
            compose.runOnIdle { audio.setSettings(0,0) }
            assertFalse(status().getBoolean("isPlaying"));assertFalse(status().getBoolean("focused"))
        } finally { compose.runOnIdle { audio.release() } }
        assertTrue(status().getBoolean("released"))
    }
    @Test fun optedInReminderSchedulesDeliversRealNotificationAndCancels() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        // This test never grants notification permission or overrides the player's choice.
        assumeTrue(context.getSharedPreferences("history",Context.MODE_PRIVATE).getBoolean("notifications",false))
        assumeTrue(GameNotifications.canNotify(context))
        val manager=context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        try {
            assertTrue(GameNotifications.schedule(context,"en"))
            assertTrue(context.getSharedPreferences("offline_reminder",Context.MODE_PRIVATE).getBoolean("scheduled",false))
            // Explicit test delivery, not four hours of waiting or an exported test receiver.
            GameNotifications().onReceive(context,Intent("ru.skvozveka.OFFLINE_REMINDER").putExtra("language","en"))
            compose.waitUntil(3000) { manager.activeNotifications.any { it.id==4303 } }
            val notification=manager.activeNotifications.first{it.id==4303}.notification
            assertEquals("Your city awaits",notification.extras.getString("android.title"))
            assertFalse(context.getSharedPreferences("offline_reminder",Context.MODE_PRIVATE).getBoolean("scheduled",true))
        } finally { GameNotifications.cancel(context) }
        compose.waitUntil(3000) { manager.activeNotifications.none { it.id==4303 } }
        assertFalse(manager.activeNotifications.any{it.id==4303})
    }
}
