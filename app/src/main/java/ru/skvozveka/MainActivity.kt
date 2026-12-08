package ru.skvozveka

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random
import androidx.lifecycle.ViewModelProvider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation

/** Native Android host. No browser, HTML renderer, JS bridge or serialized render frames. */
class MainActivity : ComponentActivity() {
    private val model by lazy { ViewModelProvider(this)[GameViewModel::class.java] }
    private val storage get() = model.storage
    private val game get() = model.game
    private val demo get() = model.demo
    private var preferences by mutableStateOf(PlayerSettings())
    private var screen by mutableStateOf("menu")
    private enum class Prompt { EXIT, ABOUT, AUDIO, PROFILE, DEMO, NOTIFICATIONS, ENDLESS }
    private var prompt by mutableStateOf<Prompt?>(null)
    private var active by mutableStateOf(false)
    private var settingsReturn = "menu"
    private var tab by mutableIntStateOf(-1)
    private var offline by mutableDoubleStateOf(0.0)
    private var unlocked by mutableStateOf(false)
    private var hit by mutableStateOf(HitPulse())
    private var tutorial by mutableStateOf(TutorialProgress())
    private var tutorialHint by mutableStateOf<TutorialStep?>(null)
    private var bossNotice by mutableStateOf(false)
    private var bossNoticeUntil = 0L
    private lateinit var audio: GameAudio
    private var lastHaptic = 0L
    private var tapCount = 0L
    private var navigationCount = 0L
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        preferences = preferences.copy(notifications = granted && GameNotifications.canNotify(this))
        storage.saveSettings(preferences)
        if (!preferences.notifications) message("Уведомления не разрешены Android", "Notifications are blocked by Android")
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.navigationBars())
        }
        preferences = storage.settings()
        tutorial = storage.tutorial(game)
        screen = savedInstanceState?.getString("screen") ?: "menu"
        settingsReturn = savedInstanceState?.getString("settingsReturn") ?: "menu"
        tab = savedInstanceState?.getInt("tab", -1) ?: -1
        prompt = Prompt.entries.firstOrNull { it.name == savedInstanceState?.getString("prompt") && (it != Prompt.DEMO || model.administrator) }
        audio = GameAudio(this).also {
            it.setSettings(preferences.soundVolume, preferences.musicVolume)
            it.setEra(game.era)
        }
        GameNotifications.createChannel(this)
        if (storage.restoreError) message("Ошибка сохранения: использована резервная копия, если доступна", "Save error: recovery backup used if available")
        setContent {
            GameTheme {
                BackHandler { back() }
                Box(Modifier.fillMaxSize().background(Color(0xFF100B0B)).safeDrawingPadding()) {
                    ScreenTransition(destination = screen) { destination ->
                        when (destination) {
                            "battle" -> BattleContent(game, preferences, tab, hit, offline, unlocked, demo, ::action,
                                bossNotice = bossNotice, tutorialHint = tutorialHint)
                            "settings" -> SettingsContent(preferences, settingsReturn == "battle", ::action)
                            else -> MenuContent(game, preferences, ::action)
                        }
                    }
                }
                prompt?.let { ActivityPrompt(it) }
                // One lifecycle-scoped loop; navigation does not restart it or accrue boss time.
                LaunchedEffect(active) {
                    if (!active) return@LaunchedEffect
                    var previous = SystemClock.elapsedRealtime()
                    var checkpoint = previous
                    while (true) {
                        delay(100)
                        val now = SystemClock.elapsedRealtime()
                        if (bossNotice && now >= bossNoticeUntil) bossNotice = false
                        val old = game
                        model.update { it.tick(now - previous, screen == "battle" && !unlocked && offline == 0.0 && tutorialHint == null) }
                        progress(old)
                        previous = now
                        if (now - checkpoint >= 5000) { save(); checkpoint = now }
                    }
                }
            }
        }
    }
    private fun navigate(destination: String) {
        if (destination == "settings" && screen != "settings") settingsReturn = screen
        if (destination == "menu") tab = -1
        screen = destination
        save()
        navigationCount++
        Log.i("NativeGame", "navigation=$navigationCount screen=$destination")
    }
    private fun back() = when {
        screen == "menu" -> { prompt = Prompt.EXIT }
        screen == "settings" -> navigate(settingsReturn)
        tutorialHint != null -> { tutorialHint = null }
        unlocked -> { unlocked = false }
        offline > 0 -> { offline = 0.0 }
        tab >= 0 -> { tab = -1 }
        else -> navigate("menu")
    }
    private fun action(name: String, value: Int) {
        when (name) {
            "play" -> { navigate("battle"); offerTutorial(TutorialStep.ATTACK) }
            "tutorialClose" -> tutorialHint = null
            "tutorialSkip" -> {
                tutorialHint = null
                tutorial = tutorial.copy(skipped = true)
                if (!demo) storage.saveTutorial(tutorial)
            }
            "settings" -> navigate("settings")
            "exit" -> finish()
            "back" -> back()
            "menu" -> navigate("menu")
            "tab" -> tab = if (tab == value) -1 else value.coerceIn(-1, 3)
            "hit" -> {
                if (screen != "battle" || unlocked || offline > 0) return
                if (tab >= 0) { tab = -1; return }
                if (tutorialHint != null) { tutorialHint = null; return }
                strike()
            }
            "boss" -> if (!unlocked && offline == 0.0) {
                val next = game.beginBoss()
                if (next != game) { tutorialHint = null; model.update { next }; audio.play("boss"); haptic(true); save() }
            }
            "upgrade", "equip", "invest", "modernize", "learn", "takeWeapon" -> {
                val old = game
                val next = when {
                    name == "upgrade" -> game.upgrade(value)
                    name == "equip" && value in weapons.indices -> game.equip(value)
                    name == "invest" && value in businesses.indices -> game.invest(value)
                    name == "modernize" && value in businesses.indices -> game.modernize(value)
                    name == "learn" && value in talents.indices -> game.learn(value)
                    name == "takeWeapon" -> game.equip(game.stage - 1)
                    else -> game
                }
                model.update { next }
                if (game != old) {
                    audio.play("purchase")
                    tutorialHint = null
                    if (name == "upgrade") offerTutorial(TutorialStep.CITY)
                }
                else message("Не хватает казны или очков", "Not enough funds or talent points")
                if (name == "takeWeapon" && game.equipped == game.stage - 1) unlocked = false
                save()
            }
            "dismissWeapon" -> unlocked = false
            "takeOffline" -> offline = 0.0
            "demoMenu" -> { prompt = Prompt.ABOUT }
            "profile" -> { prompt = Prompt.PROFILE }
            "demo" -> if (model.administrator) { prompt = Prompt.DEMO }
            "endDemo" -> {
                model.leaveDemo(); unlocked = false; offline = 0.0
                audio.setEra(game.era); navigate("battle")
            }
            "reset" -> {
                model.reset(); offline = 0.0; unlocked = false; tab = -1
                tutorialHint = null; tutorial = TutorialProgress(); bossNotice = false
                storage.saveTutorial(tutorial); audio.setEra(0); save()
            }
            "volume" -> updateSettings(preferences.copy(soundVolume = value.coerceIn(0,100)), preview = true)
            "musicVolume" -> updateSettings(preferences.copy(musicVolume = value.coerceIn(0,100)))
            "vibration" -> { updateSettings(preferences.copy(vibration = !preferences.vibration)); haptic(false) }
            "numbers" -> updateSettings(preferences.copy(numbers = !preferences.numbers))
            "effects" -> updateSettings(preferences.copy(effects = value.coerceIn(0,2)))
            "language" -> updateSettings(preferences.copy(language = if (value == 1) "en" else "ru"))
            "notifications" -> toggleNotifications()
        }
    }
    private fun strike() {
        val old = game
        val critical = Random.nextDouble() < game.perks[0] * .01
        val (next, damage) = old.hit(critical)
        model.update { next }
        val killed = next.kills > old.kills
        hit = HitPulse(hit.serial + 1, number(damage), critical, killed)
        tapCount++
        audio.play("hit", when {
            game.equipped < 2 -> "wood"
            game.equipped < 7 -> "stone"
            weaponContent[game.equipped].weaponClass == WeaponClass.FIREARM -> "shot"
            weaponContent[game.equipped].weaponClass == WeaponClass.ENERGY -> "energy"
            else -> "metal"
        })
        if (killed) audio.play("kill")
        haptic(killed)
        progress(old)
        if (tapCount % 100 == 0L) Log.i("NativeGame", "processedTaps=$tapCount stage=${game.stage} kills=${game.kills}")
    }
    private fun haptic(strong: Boolean) {
        if (!preferences.vibration) return
        val now = SystemClock.uptimeMillis()
        if (now - lastHaptic < 85) return
        lastHaptic = now
        window.decorView.performHapticFeedback(if (strong) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.CLOCK_TICK)
    }
    private fun offerTutorial(step: TutorialStep) {
        if (demo || !tutorial.needs(step)) return
        tutorial = tutorial.shown(step)
        tutorialHint = step
        storage.saveTutorial(tutorial)
    }
    private fun progress(old: Game) {
        if (!old.boss && game.boss) {
            bossNotice = true
            bossNoticeUntil = SystemClock.elapsedRealtime() + 1800
            audio.play("boss")
            offerTutorial(TutorialStep.BOSS)
            save()
        }
        if (old.kills == 0L && game.kills > 0) offerTutorial(TutorialStep.UPGRADE)
        if (old.boss && !game.boss) {
            bossNotice = false
            if (game.bosses == old.bosses && game.farming) offerTutorial(TutorialStep.RETRY)
        }
        if (game.stage > old.stage) {
            unlocked = true
            audio.setEra(game.era); audio.play("unlock")
            save()
        }
        if (game.endless == 1 && old.endless == 0) prompt = Prompt.ENDLESS
    }
    private fun updateSettings(next: PlayerSettings, preview: Boolean = false) {
        preferences = next
        storage.saveSettings(next)
        audio.setSettings(next.soundVolume, next.musicVolume)
        if (preview) audio.play("tick")
    }
    private fun toggleNotifications() {
        if (preferences.notifications) {
            updateSettings(preferences.copy(notifications = false)); GameNotifications.cancel(this); return
        }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (GameNotifications.canNotify(this)) updateSettings(preferences.copy(notifications = true))
        else prompt = Prompt.NOTIFICATIONS
    }

    @Composable
    private fun ActivityPrompt(current: Prompt) {
        val dismiss = { prompt = null }
        when (current) {
            Prompt.EXIT -> ExitDialog(preferences.language, dismiss, ::finish)
            Prompt.NOTIFICATIONS -> GameDialog(t("Разрешить уведомления", "Allow notifications"), dismiss,
                confirmLabel = t("Настройки Android", "Android settings"), dismissLabel = t("Отмена", "Cancel"),
                onConfirm = {
                    dismiss()
                    startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
                }) {
                Text(t("Android отключил уведомления игры. Их можно разрешить в системных настройках.",
                    "Android has blocked game notifications. Enable them in system settings."), color = MutedBone)
            }
            Prompt.ENDLESS -> GameDialog(t("Глубокий космос", "Deep space"), dismiss,
                confirmLabel = t("На стену", "To the wall")) {
                Text(t("Последний Владыка повержен. Бесконечный дозор продолжается без сброса прогресса.",
                    "The final ruler is defeated. The endless watch continues without resetting progress."), color = MutedBone)
            }
            Prompt.ABOUT -> GameDialog(t("Сквозь века · 2.0", "Through the Ages · 2.0"), dismiss,
                confirmLabel = t("Закрыть", "Close")) {
                Text(t("Нативная игра на Kotlin и Jetpack Compose\n10 эпох · 100 этапов\nЛР6 · Разработка мобильных приложений",
                    "Native Kotlin and Jetpack Compose game\n10 eras · 100 stages\nMobile development project"), color = MutedBone)
                GameButton(t("Проверка звука", "Audio status"), { prompt = Prompt.AUDIO }, Modifier.fillMaxWidth(), color = GameStone)
            }
            Prompt.AUDIO -> GameDialog(t("Аудиодвижок", "Audio engine"), dismiss, confirmLabel = "OK") {
                Text(remember { audio.debugStatus() }, color = MutedBone)
            }
            Prompt.PROFILE -> {
                var login by remember { mutableStateOf("") }
                var password by remember { mutableStateOf("") }
                var registering by remember { mutableStateOf(false) }
                var error by remember { mutableStateOf<String?>(null) }
                var busy by remember { mutableStateOf(false) }
                val scope = rememberCoroutineScope()
                val account = model.account
                GameDialog(t("Профиль", "Profile"), dismiss, confirmLabel = t("Закрыть", "Close")) {
                    if (account != null) {
                        Text(account.login, color = Bone)
                        Text(if (account.admin) t("Администратор", "Administrator") else t("Игрок", "Player"), color = MutedBone)
                        if (account.admin) {
                            GameButton(t("Демонстрация", "Demonstration"), { action("demo", 0) }, Modifier.fillMaxWidth(), color = GameStone)
                        }
                        GameButton(t("Выйти из профиля", "Sign out"), {
                            model.signOut()
                            refreshProfile()
                        }, Modifier.fillMaxWidth(), color = GameStone)
                    } else {
                        Text(t("Гость", "Guest"), color = MutedBone)
                        OutlinedTextField(
                            value = login,
                            onValueChange = { login = it.take(24); error = null },
                            label = { Text(t("Логин", "Username")) },
                            singleLine = true,
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it.take(128); error = null },
                            label = { Text(t("Пароль", "Password")) },
                            singleLine = true,
                            enabled = !busy,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (registering) {
                            Text(t("Логин: 3–24 латинских символа, цифры или . _ -. Пароль: от 8 символов.",
                                "Username: 3–24 Latin letters, digits or . _ -. Password: at least 8 characters."), color = MutedBone)
                        }
                        error?.let { Text(it, color = MutedBone) }
                        GameButton(
                            if (registering) t("Создать аккаунт", "Create account") else t("Войти", "Sign in"),
                            {
                                busy = true
                                error = null
                                scope.launch {
                                    try {
                                        val success = if (registering) model.register(login, password)
                                            else model.signIn(login, password)
                                        if (success) {
                                            login = ""; password = ""
                                            registering = false
                                            refreshProfile()
                                        } else {
                                            error = if (registering) t("Выберите свободный логин и пароль от 8 символов.", "Choose an available username and a password of at least 8 characters.")
                                                else t("Неверный логин или пароль.", "Incorrect username or password.")
                                        }
                                    } finally {
                                        busy = false
                                    }
                                }
                            },
                            Modifier.fillMaxWidth(), color = GameStone, enabled = !busy,
                        )
                        GameButton(
                            if (registering) t("Уже есть аккаунт", "I already have an account") else t("Регистрация", "Register"),
                            { registering = !registering; error = null },
                            Modifier.fillMaxWidth(), color = GameStone, enabled = !busy,
                        )
                    }
                }
            }
            Prompt.DEMO -> {
                if (!model.administrator) return
                var query by remember { mutableStateOf("") }
                val entries = remember(preferences.language) {
                    weaponContent.mapIndexed { index, weapon ->
                        t("Этап", "Stage") + " ${index + 1} · " + t(weapon.name, weapon.nameEn)
                    } + eraContent.map { t("Владыка", "Ruler") + " · " + t(it.ruler.name, it.ruler.nameEn) }
                }
                GameDialog(t("Демонстрация", "Demonstration"), dismiss, confirmLabel = t("Закрыть", "Close"),
                    scrollContent = false) {
                    Text(t("Отдельно от сохранения", "Separate from your save"), color = MutedBone)
                    GameButton(t("Вернуться к сохранению", "Return to saved game"), {
                        dismiss()
                        action("endDemo", 0)
                    }, Modifier.fillMaxWidth(), color = GameStone)
                    OutlinedTextField(query, { query = it }, label = { Text(t("Поиск по этапам и Владыкам", "Search stages and rulers")) },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    val filtered = entries.withIndex().filter { it.value.contains(query.trim(), ignoreCase = true) }
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 240.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        itemsIndexed(filtered) { _, entry ->
                            GameButton(entry.value, { dismiss(); startDemo(entry.index) }, Modifier.fillMaxWidth(), color = GameStone)
                        }
                    }
                }
            }
        }
    }

    private fun startDemo(selection: Int) {
        if (!model.startDemo(selection)) return
        tutorialHint = null; bossNotice = false
        unlocked = false; offline = 0.0; tab = -1; audio.setEra(game.era); navigate("battle")
    }
    private fun t(ru: String, en: String) = preferences.text(ru,en)
    private fun message(ru: String, en: String) = Toast.makeText(this,t(ru,en),Toast.LENGTH_SHORT).show()
    private fun save() = model.save()
    private fun refreshProfile() {
        GameNotifications.cancel(this)
        preferences = storage.settings()
        tutorial = storage.tutorial(game)
        tutorialHint = null
        bossNotice = false
        unlocked = false
        offline = 0.0
        tab = -1
        audio.setSettings(preferences.soundVolume, preferences.musicVolume)
        audio.setEra(game.era)
        creditOffline()
    }

    private fun creditOffline() {
        if (demo) return
        val seconds = storage.awaySeconds(System.currentTimeMillis())
        val earnings = game.offline(seconds)
        if (earnings > 0) {
            model.update { it.copy(gold = it.gold + earnings) }
            if (seconds >= 60) offline += earnings
        }
        save()
    }

    override fun onResume() {
        super.onResume()
        GameNotifications.cancel(this)
        creditOffline()
        if (preferences.notifications && !GameNotifications.canNotify(this)) updateSettings(preferences.copy(notifications=false))
        if (::audio.isInitialized) audio.resume()
        active = true
    }
    override fun onPause() {
        active = false
        if (::audio.isInitialized) audio.pause()
        save()
        if (!demo && preferences.notifications && game.income>0) GameNotifications.schedule(this,preferences.language)
        super.onPause()
    }
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("prompt", prompt?.name)
        outState.putString("screen",screen); outState.putString("settingsReturn",settingsReturn); outState.putInt("tab",tab)
        super.onSaveInstanceState(outState)
    }
    override fun onDestroy() { if (::audio.isInitialized) audio.release(); super.onDestroy() }
}
