package ru.skvozveka

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private fun settingsText(language: String, ru: String, en: String) = if (language == "en") en else ru

/** Plain native content: persistence, permission prompts and game mutations belong to its owner. */
@Composable
fun SettingsContent(
    settings: PlayerSettings,
    returnsToBattle: Boolean,
    onAction: (String, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val language = settings.language
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var chooseLanguage by rememberSaveable { mutableStateOf(false) }
    Box(modifier.fillMaxSize().background(GameInk)) {
        Image(painterResource(R.drawable.style_cave), null, Modifier.matchParentSize(), contentScale = ContentScale.FillBounds)
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            val wide = maxWidth >= 720.dp
            Column(Modifier.widthIn(max = 860.dp).fillMaxHeight().fillMaxWidth().padding(horizontal = if (wide) 28.dp else 16.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StonePlate(Modifier.size(48.dp).clickable(role = Role.Button) { onAction("back", 0) }) {
                        Icon(
                            painterResource(R.drawable.ic_settings_back),
                            contentDescription = settingsText(language, "Назад", "Back"),
                            modifier = Modifier.align(Alignment.Center).size(24.dp),
                            tint = Bone,
                        )
                    }
                    Text(
                        settingsText(language, "Настройки", "Settings"),
                        modifier = Modifier.weight(1f).semantics { heading() },
                        fontFamily = GameTitleFont, fontSize = 30.sp,
                        color = Bone,
                    )
                    if (returnsToBattle) GameButton(settingsText(language, "В меню", "Main menu"), { onAction("menu", 0) },
                        color = GameStone)
                }
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    if (wide) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                                AudioSettings(settings, onAction)
                                OtherSettings(settings, onLanguage = { chooseLanguage = true })
                            }
                            GameSettings(settings, onAction, Modifier.weight(1f))
                        }
                    } else {
                        AudioSettings(settings, onAction)
                        GameSettings(settings, onAction)
                        OtherSettings(settings, onLanguage = { chooseLanguage = true })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GameButton(settingsText(language, "Профиль", "Profile"), { onAction("profile", 0) },
                            Modifier.fillMaxWidth(), color = GameStone)
                        GameButton(settingsText(language, "Об игре", "About the game"), { onAction("demoMenu", 0) },
                            Modifier.weight(1f), color = GameStone)
                        GameButton(settingsText(language, "Сброс прогресса", "Reset progress"), { confirmReset = true },
                            Modifier.weight(1f), color = GameDanger)
                    }
                    Text(
                        settingsText(language, "Сквозь века", "Through the Ages") + " · " + BuildConfig.VERSION_NAME,
                        Modifier.fillMaxWidth(), color = MutedBone, textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
        if (confirmReset) GameDialog(
            title = settingsText(language, "Начать с нуля?", "Start over?"),
            onDismissRequest = { confirmReset = false },
            confirmLabel = settingsText(language, "Сбросить", "Reset"),
            dismissLabel = settingsText(language, "Отмена", "Cancel"),
            confirmColor = GameDanger,
            onConfirm = { confirmReset = false; onAction("reset", 0) },
        ) {
            Text(settingsText(language,
                "Пропадут этапы, оружие, город и уровень героя. Вернуть их будет нельзя.",
                "Your stages, weapons, city and hero level will be lost. This cannot be undone."), color = MutedBone)
        }
        if (chooseLanguage) GameDialog(
            title = settingsText(language, "Язык", "Language"),
            onDismissRequest = { chooseLanguage = false },
            confirmLabel = settingsText(language, "Закрыть", "Close"),
        ) {
            Column(Modifier.fillMaxWidth().selectableGroup()) {
                listOf("Русский", "English").forEachIndexed { index, title ->
                    val selected = (language == "en") == (index == 1)
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp)
                            .selectable(selected, role = Role.RadioButton, onClick = {
                                chooseLanguage = false
                                onAction("language", index)
                            }).padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(selected = selected, onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = GameGold, unselectedColor = MutedBone))
                        Text(title, color = Bone)
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioSettings(settings: PlayerSettings, onAction: (String, Int) -> Unit) {
    SettingsSection(settingsText(settings.language, "ЗВУК", "AUDIO")) {
        VolumeSetting(R.drawable.ic_setting_music, settingsText(settings.language, "Музыка", "Music"), settings.musicVolume) { onAction("musicVolume", it) }
        SettingsDivider()
        VolumeSetting(R.drawable.ic_setting_sound, settingsText(settings.language, "Звуки", "Sound effects"), settings.soundVolume) { onAction("volume", it) }
    }
}

@Composable
private fun GameSettings(settings: PlayerSettings, onAction: (String, Int) -> Unit, modifier: Modifier = Modifier) {
    val language = settings.language
    SettingsSection(settingsText(language, "ИГРА", "GAME"), modifier) {
        ToggleSetting(R.drawable.ic_setting_vibration, settingsText(language, "Вибрация", "Vibration"),
            settingsText(language, "При ударе и появлении босса", "On hits and boss encounters"), settings.vibration) { onAction("vibration", 0) }
        SettingsDivider()
        ToggleSetting(null, settingsText(language, "Числа урона", "Damage numbers"),
            settingsText(language, "Всплывают над врагом", "Appear above the enemy"), settings.numbers) { onAction("numbers", 0) }
        SettingsDivider()
        ToggleSetting(R.drawable.ic_setting_notifications, settingsText(language, "Уведомления", "Notifications"),
            settingsText(language, "Напоминание об офлайн-доходе через 4 часа", "An offline earnings reminder after 4 hours"), settings.notifications) {
            onAction("notifications", 0)
        }
        SettingsDivider()
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingIcon(R.drawable.ic_setting_effects)
                Text(settingsText(language, "Эффекты", "Effects"), color = Bone, fontWeight = FontWeight.Bold)
            }
            Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val labels = listOf(settingsText(language, "Мало", "Low"), settingsText(language, "Норм.", "Normal"), settingsText(language, "Много", "High"))
                labels.forEachIndexed { index, label ->
                    val selected = settings.effects == index
                    StonePlate(Modifier.weight(1f).heightIn(min = 48.dp)
                        .selectable(selected, role = Role.RadioButton) { onAction("effects", index) },
                        color = if (selected) GameGold else GameStone) {
                        Text(label, Modifier.align(Alignment.Center).padding(5.dp), color = if (selected) GameInk else Bone,
                            fontSize = 13.sp, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
private fun OtherSettings(settings: PlayerSettings, onLanguage: () -> Unit) {
    SettingsSection(settingsText(settings.language, "ПРОЧЕЕ", "OTHER")) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onLanguage),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingIcon(R.drawable.ic_setting_language)
            Text(settingsText(settings.language, "Язык", "Language"), color = Bone, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text(if (settings.language == "en") "English" else "Русский", color = MutedBone)
            Text("›", color = MutedBone, fontSize = 25.sp)
        }
    }
}

@Composable
private fun SettingsSection(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = GameGold, style = MaterialTheme.typography.labelMedium,
            letterSpacing = 1.5.sp, modifier = Modifier.padding(start = 8.dp).semantics { heading() })
        StonePanel(Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
private fun SettingsDivider() = HorizontalDivider(color = MutedBone.copy(alpha = .18f))

@Composable
private fun VolumeSetting(icon: Int, label: String, value: Int, onValue: (Int) -> Unit) {
    // The owner remains authoritative; only the unfinished thumb drag is local.
    var pending by remember(value) { mutableFloatStateOf(value.coerceIn(0, 100).toFloat()) }
    Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingIcon(icon)
            Text(label, Modifier.weight(1f), color = Bone, fontWeight = FontWeight.Bold)
            Text("${pending.roundToInt()}%", color = GameGold)
        }
        Slider(value = pending, onValueChange = { pending = it },
            onValueChangeFinished = { onValue(pending.roundToInt().coerceIn(0, 100)) },
            valueRange = 0f..100f,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { contentDescription = label },
            colors = SliderDefaults.colors(thumbColor = Bone, activeTrackColor = GameGold, inactiveTrackColor = GameInk),
        )
    }
}

@Composable
private fun ToggleSetting(icon: Int?, title: String, subtitle: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 76.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = { onToggle() })
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingIcon(icon)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = Bone, fontWeight = FontWeight.Medium)
            Text(subtitle, color = MutedBone, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = null,
            colors = SwitchDefaults.colors(checkedThumbColor = Bone, checkedTrackColor = GameGold,
                uncheckedThumbColor = MutedBone, uncheckedTrackColor = GameInk, uncheckedBorderColor = MutedBone),
        )
    }
}

@Composable
private fun SettingIcon(icon: Int?) {
    Box(Modifier.size(29.dp).clip(RoundedCornerShape(6.dp)).background(GameInk),
        contentAlignment = Alignment.Center) {
        if (icon == null) Text("99", color = GameGold, fontFamily = GameTitleFont, fontSize = 13.sp)
        else Image(painterResource(icon), null, Modifier.size(19.dp))
    }
}

@Composable
private fun StonePanel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    StonePlate(modifier) {
        Column(Modifier.padding(12.dp), content = content)
    }
}

/** Native menu using the approved twilight, campfire, stone and ochre composition. */
@Composable
fun MenuContent(
    game: Game,
    settings: PlayerSettings,
    onAction: (String, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val language = settings.language
    var confirmExit by rememberSaveable { mutableStateOf(false) }
    Box(modifier.fillMaxSize().background(GameInk)) {
        MenuLandscape(Modifier.matchParentSize())
        Campfire(CampfireScene.MENU, settings.effects, Modifier.matchParentSize())
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            val availableHeight = maxHeight
            Column(
                Modifier.widthIn(max = 440.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                    .heightIn(min = availableHeight).padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(painterResource(R.drawable.game_emblem), null, Modifier.size(64.dp))
                    Text(settingsText(language, "СКВОЗЬ", "THROUGH"), color = Bone,
                        fontSize = 26.sp, letterSpacing = 7.sp, fontFamily = GameTitleFont)
                    Text(settingsText(language, "ВЕКА", "THE AGES"), color = GameGold,
                        fontSize = if (language == "en") 47.sp else 76.sp, lineHeight = 80.sp,
                        fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
                        fontFamily = GameTitleFont)
                    Spacer(Modifier.height(12.dp))
                    MenuEraRibbon(game.era, language)
                }
                Spacer(Modifier.height(124.dp))
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    StonePlate(Modifier.fillMaxWidth().clickable(role = Role.Button) { onAction("play", 0) },
                        color = GameGold) {
                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                            Text(settingsText(language, "Играть", "Play"), Modifier.align(Alignment.CenterHorizontally),
                                color = GameInk, fontSize = 32.sp, fontWeight = FontWeight.Black,
                                fontFamily = GameTitleFont)
                            Text(menuEraName(game.era, language) + " · " + settingsText(language, "этап ", "stage ") + game.stage,
                                Modifier.fillMaxWidth().padding(top = 2.dp), color = Color(0xFF4A2A0D),
                                textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    MenuButton(settingsText(language, "Настройки", "Settings"), R.drawable.ic_settings) { onAction("settings", 0) }
                    MenuButton(settingsText(language, "Выход", "Exit"), R.drawable.ic_menu_exit) { confirmExit = true }
                    Text(settingsText(language, "версия 2.0 · Каменный век — Космос", "version 2.0 · Stone Age to Space"),
                        Modifier.fillMaxWidth().padding(top = 8.dp), textAlign = TextAlign.Center,
                        color = MutedBone, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        if (confirmExit) ExitDialog(language, { confirmExit = false }) {
            confirmExit = false
            onAction("exit", 0)
        }
    }
}

@Composable
internal fun ExitDialog(language: String, onDismiss: () -> Unit, onExit: () -> Unit) {
    GameDialog(
        settingsText(language, "Уже уходишь?", "Leaving already?"), onDismiss,
        confirmLabel = settingsText(language, "Выйти", "Exit"),
        dismissLabel = settingsText(language, "Остаться", "Stay"), onConfirm = onExit,
    ) {
        Text(settingsText(language, "Прогресс сохранится. Город продолжит зарабатывать без вас.",
            "Your progress will be saved. Your city will keep earning while you are away."), color = MutedBone)
    }
}

@Composable
private fun MenuButton(label: String, icon: Int, onClick: () -> Unit) {
    StonePlate(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button, onClick = onClick)) {
        Row(Modifier.align(Alignment.Center).padding(10.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Image(painterResource(icon), null, Modifier.size(21.dp), colorFilter = ColorFilter.tint(MutedBone))
            Text(label, color = Bone, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private val menuEraIcons = listOf(
    R.drawable.ic_menu_era_0, R.drawable.ic_menu_era_1, R.drawable.ic_menu_era_2, R.drawable.ic_menu_era_3,
    R.drawable.ic_menu_era_4, R.drawable.ic_menu_era_5, R.drawable.ic_menu_era_6, R.drawable.ic_menu_era_7,
    R.drawable.ic_menu_era_8, R.drawable.ic_menu_era_9,
)

@Composable
private fun MenuEraRibbon(currentEra: Int, language: String) {
    Column(Modifier.fillMaxWidth()) {
        Box(contentAlignment = Alignment.Center) {
            Spacer(Modifier.fillMaxWidth().padding(horizontal = 10.dp).height(2.dp).background(Color(0xFF635248)))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                menuEraIcons.forEachIndexed { index, icon ->
                    val current = index == currentEra
                    val tint = when {
                        current -> GameGold
                        index < currentEra -> MutedBone
                        else -> Color(0xFF554944)
                    }
                    Box(Modifier.weight(1f).aspectRatio(1f).clip(CircleShape).background(GameInk)
                        .border(if (current) 2.dp else 1.dp, tint, CircleShape)
                        .semantics { contentDescription = menuEraName(index, language) },
                        contentAlignment = Alignment.Center) {
                        Image(painterResource(icon), null, Modifier.fillMaxSize(.6f), colorFilter = ColorFilter.tint(tint))
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(menuEraName(0, language), color = MutedBone, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(settingsText(language, "Космос", "Space"), color = MutedBone, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private fun menuEraName(era: Int, language: String): String = if (language == "en") {
    listOf("Stone Age", "Copper Age", "Bronze Age", "Iron Age", "Antiquity", "Middle Ages",
        "Gunpowder Age", "Industrial Age", "Modern Age", "Space Age")[era.coerceIn(0, 9)]
} else {
    listOf("Каменный век", "Медный век", "Бронзовый век", "Железный век", "Античность", "Средневековье",
        "Эпоха пороха", "Индустриальная эпоха", "Современность", "Космическая эра")[era.coerceIn(0, 9)]
}

@Composable
private fun MenuLandscape(modifier: Modifier = Modifier) {
    Image(
        painterResource(R.drawable.menu_landscape), contentDescription = null, modifier = modifier,
        alignment = Alignment.BottomCenter, contentScale = ContentScale.Crop,
    )
}
