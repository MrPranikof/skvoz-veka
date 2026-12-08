package ru.skvozveka

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex

@Composable
fun BattleContent(
    game: Game, settings: PlayerSettings, tab: Int, hit: HitPulse, offline: Double,
    unlocked: Boolean, demo: Boolean, onAction: (String, Int) -> Unit, modifier: Modifier = Modifier,
    bossNotice: Boolean = false, tutorialHint: TutorialStep? = null,
) {
    val foe = remember(game.stage, game.wave, game.kills, game.boss) { game.enemy() }
    val palette = remember(game.stage, game.endless > 0) { stagePalette(game.stage, game.endless > 0) }
    val accent = if (game.era == 0) GameGold else palette.accent
    var upgradeAmount by rememberSaveable { mutableIntStateOf(1) }
    CompositionLocalProvider(LocalGameAccent provides accent) {
        BoxWithConstraints(modifier.fillMaxSize().background(palette.ground)) {
            val panelHeight = (maxHeight * .57f).coerceAtMost((maxHeight - 278.dp).coerceAtLeast(0.dp))
            SceneCanvas(game.stage, game.endless > 0, foe.artId, weaponContent[game.equipped], hit, settings,
                { onAction("hit", 0) }, Modifier.padding(bottom = 70.dp), showActors = tab < 0)

            if (game.era in 1 until eraContent.lastIndex) {
                Box(Modifier.fillMaxWidth().height(270.dp)
                    .background(Brush.verticalGradient(listOf(Color(0xA01A1319), Color.Transparent))))
            }
            Column(Modifier.align(Alignment.TopCenter).zIndex(1f).widthIn(max = 860.dp).fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                BattleHud(game, settings, settings.text(foe.name, foe.nameEn), onAction)
                if (game.farming && game.defeated == 10 && !game.boss) {
                    Text(settings.text("Прокачайся и вызови босса снова через череп", "Upgrade and tap the skull to retry the boss"),
                        fontSize = 12.sp, color = Bone, modifier = Modifier.padding(top = 8.dp))
                }
                if (game.boss && bossNotice && tutorialHint != TutorialStep.BOSS) {
                    Text(settings.text("Босс появился!", "The boss is here!"), fontSize = 14.sp,
                        color = Bone, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                }
                if (tutorialHint != null) TutorialHint(tutorialHint, settings, onAction, Modifier.padding(top = 8.dp).widthIn(max = 410.dp))
                if (demo) TextButton(onClick = { onAction("endDemo", 0) }) {
                    Text(settings.text("Демонстрация · вернуться к сохранению", "Demonstration · return to saved game"),
                        color = Bone, fontSize = 12.sp)
                }
            }

            // Fill the bottom width with the same material; keep cards at a readable width on Fold.
            BattlePanelBacking(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }) {
                Column(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 860.dp).fillMaxWidth()) {
                    BattleTabs(game.era, settings, tab, onAction)
                    if (tab >= 0) {
                        val panel = Modifier.fillMaxWidth().height(panelHeight).padding(horizontal = 14.dp, vertical = 6.dp)
                        when (tab) {
                            1 -> CityPanel(game, settings, onAction, panel)
                            2 -> HeroPanel(game, settings, onAction, panel)
                            3 -> ChroniclePanel(game, settings, panel)
                            else -> ArsenalPanel(game, settings, upgradeAmount, { upgradeAmount = it }, onAction, panel)
                        }
                    }
                }
            }

            if (offline > 0) {
                GameDialog(settings.text("С возвращением!", "Welcome back!"), { onAction("takeOffline", 0) },
                    confirmLabel = settings.text("Забрать", "Collect")) {
                    Text(settings.text("Пока тебя не было, промыслы принесли:", "While you were away, your businesses earned:"),
                        color = MutedBone)
                    Row(Modifier.align(Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Image(painterResource(currencyIcons[game.era]), null, Modifier.size(28.dp))
                        Text("+${number(offline)}", fontFamily = GameTitleFont, fontSize = 30.sp, color = Bone)
                    }
                    businesses.indices.filter { game.shops[it] > 0 }.forEach { index ->
                        Text(settings.text(game.businessName(index), game.businessNameEn(index)) + " ×${game.shops[index]}",
                            fontSize = 13.sp, color = MutedBone)
                    }
                }
            }
            if (unlocked) {
                val weapon = weaponContent[game.stage - 1]
                GameDialog(settings.text("Этап ${game.stage} открыт", "Stage ${game.stage} unlocked"),
                    { onAction("dismissWeapon", 0) }, confirmLabel = settings.text("Взять в руки", "Equip"),
                    dismissLabel = settings.text("Позже", "Later"), onConfirm = { onAction("takeWeapon", 0) }) {
                    ArtThumbnail(weapon.iconArtId, Modifier.size(110.dp).align(Alignment.CenterHorizontally))
                    Text(settings.text(weapon.name, weapon.nameEn), Modifier.fillMaxWidth(),
                        fontSize = 20.sp, textAlign = TextAlign.Center)
                    Text(settings.text("Цена ", "Price ") + number(weaponCost(game.stage - 1, game.balance)),
                        Modifier.align(Alignment.CenterHorizontally), color = MutedBone)
                }
            }
        }
    }
}

@Composable
private fun ArsenalPanel(
    game: Game, settings: PlayerSettings, upgradeAmount: Int, onUpgradeAmount: (Int) -> Unit,
    onAction: (String, Int) -> Unit, modifier: Modifier,
) {
    Column(modifier) {
        val accent = LocalGameAccent.current
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1, 10, UPGRADE_MAX).forEach { amount ->
                val label = if (amount == UPGRADE_MAX) settings.text("Макс", "Max") else "×$amount"
                val selected = upgradeAmount == amount
                StonePlate(Modifier.weight(1f).heightIn(min = 45.dp).selectable(selected, role = Role.RadioButton) {
                    onUpgradeAmount(amount)
                }, color = if (selected) accent else GameStone) {
                    Text(label, Modifier.align(Alignment.Center).padding(8.dp), fontWeight = FontWeight.Bold,
                        color = if (selected) accentInk(accent) else Bone)
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        val offer = remember(game.equipped, game.arms[game.equipped], game.gold, game.balance, upgradeAmount) {
            game.upgradeOffer(upgradeAmount)
        }
        val order = remember(game.stage, game.equipped) {
            listOf(game.equipped) + (0..minOf(game.stage, weapons.lastIndex)).filter { it != game.equipped }.reversed()
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 10.dp)) {
            items(order, key = { it }) { index ->
                WeaponCard(game, settings, index, offer, upgradeAmount, onAction)
            }
        }
    }
}

@Composable
private fun TutorialHint(step: TutorialStep, settings: PlayerSettings, onAction: (String, Int) -> Unit,
    modifier: Modifier = Modifier) {
    val title = when(step) {
        TutorialStep.ATTACK -> settings.text("Защищай город", "Defend your city")
        TutorialStep.UPGRADE -> settings.text("Усиль оружие", "Upgrade your weapon")
        TutorialStep.CITY -> settings.text("Город приносит доход", "Your city earns money")
        TutorialStep.BOSS -> settings.text("Бой с боссом", "Boss fight")
        TutorialStep.RETRY -> settings.text("Ничего страшного!", "No worries!")
    }
    val body = when(step) {
        TutorialStep.ATTACK -> settings.text("Нажимай на врага: за победы ты получаешь казну и опыт.",
            "Tap the enemy to earn money and experience from victories.")
        TutorialStep.UPGRADE -> settings.text("Открой Арсенал. Можно купить один уровень, до десяти или максимум на всю казну — в пределах лимита оружия.",
            "Open Arsenal. Buy one level, up to ten, or the most you can afford, up to the weapon's level cap.")
        TutorialStep.CITY -> settings.text("Вложи часть казны в промыслы города: они работают даже без тапов и пока игра закрыта.",
            "Invest some money in city businesses. They earn money without tapping, even while the game is closed.")
        TutorialStep.BOSS -> settings.text("Победи босса до конца таймера. Пока читаешь эту подсказку, бой на паузе.",
            "Defeat the boss before the timer runs out. Combat is paused while you read this hint.")
        TutorialStep.RETRY -> settings.text("Прокачай оружие или город. Когда будешь готов, нажми на череп, чтобы вызвать босса снова. Накопления не потеряны.",
            "Upgrade your weapon or city. When ready, tap the skull to challenge the boss again. You haven't lost your savings.")
    }
    StonePlate(modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp)) {
            Text(title, color = Bone, fontWeight=FontWeight.Bold, fontSize=14.sp)
            Text(body, color = MutedBone, fontSize=12.sp, modifier=Modifier.padding(top=4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.End) {
                TextButton(onClick={onAction("tutorialSkip",0)}) { Text(settings.text("Пропустить обучение", "Skip tutorial"), color=MutedBone, fontSize=11.sp) }
                TextButton(onClick={onAction("tutorialClose",0)}) { Text(settings.text("Понятно", "Got it"), color=Bone, fontSize=12.sp) }
            }
        }
    }
}

@Composable
internal fun ArtThumbnail(art:String,modifier:Modifier=Modifier) {
    val context=LocalContext.current
    val resource=remember(art){context.resources.getIdentifier("art_$art","drawable",context.packageName).takeIf{it!=0}?:R.drawable.icon_stick}
    Image(painterResource(resource),null,modifier)
}
