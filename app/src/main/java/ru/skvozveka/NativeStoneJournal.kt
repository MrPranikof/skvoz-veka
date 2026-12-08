package ru.skvozveka

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private val talentIcons = listOf(
    R.drawable.ic_stone_talent_0, R.drawable.ic_stone_talent_1, R.drawable.ic_stone_talent_2,
    R.drawable.ic_stone_talent_3, R.drawable.ic_stone_talent_4, R.drawable.ic_stone_talent_5,
    R.drawable.ic_stone_talent_6,
)
private val talentNamesEn = listOf("Accuracy", "Crushing blow", "Scavenger", "Economy", "Endurance", "Militia", "Long watch")
private val talentEffectsEn = listOf(
    "+1% critical chance", "+20% critical power", "+5% combat reward", "+5% city income",
    "+1 second for bosses", "+1% tap damage per second", "+1 hour offline capacity",
)

@Composable
internal fun HeroPanel(game: Game, settings: PlayerSettings, onAction: (String, Int) -> Unit, modifier: Modifier) {
    Column(modifier.verticalScroll(rememberScrollState()).padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StonePlate(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Image(painterResource(R.drawable.ic_stone_portrait), null, Modifier.size(58.dp)
                    .clip(CircleShape).background(Color(0xFF493E36)).border(2.dp, Color(0xFF9E7847), CircleShape))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(when (game.era) {
                        0 -> settings.text("Защитник стоянки", "Camp defender")
                        eraContent.lastIndex -> settings.text("Защитник колонии", "Colony defender")
                        else -> settings.text("Защитник города", "City defender")
                    }, color = Bone, fontFamily = GameTitleFont, fontSize = 21.sp)
                    val bonus = (game.level * game.balance.heroPowerPerLevel * 100).roundToInt()
                    Text(settings.text("Ур. ${game.level} · +$bonus% к урону от уровней", "Lv. ${game.level} · +$bonus% level damage"),
                        color = MutedBone, fontSize = 11.sp)
                    Box(Modifier.fillMaxWidth().height(15.dp).clip(CircleShape).background(Color(0xFF241C18))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth((game.xp.toFloat() / game.xpGoal).coerceIn(0f, 1f))
                            .background(Brush.horizontalGradient(listOf(Color(0xFF7FB7A0), Color(0xFFB9E3C9))), CircleShape))
                        Text("${number(game.xp.toDouble())} / ${number(game.xpGoal.toDouble())}", Modifier.align(Alignment.Center),
                            color = Color.White, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val next = (game.level / 5 + 1) * 5
            Text(settings.text("Очки талантов: ${game.points}", "Talent points: ${game.points}"), color = Bone, fontSize = 11.sp)
            Text(settings.text("Следующее на $next уровне", "Next at level $next"), color = MutedBone, fontSize = 11.sp)
        }
        repeat(4) { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(2) { column ->
                    val index = row * 2 + column
                    val card = Modifier.weight(1f).fillMaxHeight()
                    if (index == talents.size) {
                        StonePlate(card) {
                            Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                StoneDetail(settings.text("Убито врагов", "Kills"), game.kills.toString())
                                StoneDetail(settings.text("Боссов", "Bosses"), game.bosses.toString())
                                StoneDetail(settings.text("Лучший удар", "Best hit"), number(game.highest))
                            }
                        }
                    } else {
                        val talent = talents[index]
                        val level = game.perks[index]
                        val canLearn = game.points > 0 && level < talent.limit
                        StonePlate(card.clickable(enabled = canLearn, role = Role.Button,
                            onClickLabel = settings.text("Изучить за 1 очко", "Learn for 1 point")) { onAction("learn", index) }) {
                            Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Image(painterResource(talentIcons[index]), null, Modifier.size(23.dp)
                                        .background(Color(0xFF29211C), RoundedCornerShape(6.dp)).padding(3.dp))
                                    Text(settings.text(talent.name, talentNamesEn[index]), Modifier.weight(1f),
                                        color = Bone, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Text(if (talent.limit == Int.MAX_VALUE) "$level" else "$level/${talent.limit}",
                                        color = if (canLearn) Color(0xFFE7AF61) else MutedBone, fontSize = 10.sp)
                                }
                                Text(settings.text(talent.effect, talentEffectsEn[index]), color = MutedBone, fontSize = 11.sp, lineHeight = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ChroniclePanel(game: Game, settings: PlayerSettings, modifier: Modifier) {
    var selected by rememberSaveable { mutableIntStateOf(game.stage) }
    val cleared = if (game.endless > 0) LAST_STAGE else game.stage - 1
    val era = eraContent[(selected - 1) / 10]
    val eraName = settings.text(era.name, era.nameEn)
    Column(modifier.verticalScroll(rememberScrollState()).padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(settings.text("Летопись", "Chronicle"), fontFamily = GameTitleFont, color = Bone, fontSize = 23.sp)
            Text(settings.text("Пройдено $cleared из $LAST_STAGE", "$cleared of $LAST_STAGE cleared"), color = MutedBone, fontSize = 11.sp)
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            eraContent.forEachIndexed { index, content ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(settings.text(content.name, content.nameEn), Modifier.weight(3.5f),
                        color = if (index <= game.era) Bone else MutedBone.copy(alpha = .7f), fontSize = 10.sp, lineHeight = 11.sp)
                    repeat(10) { cell ->
                        val stage = index * 10 + cell + 1
                        val shape = RoundedCornerShape(3.dp)
                        val accent = stagePalette(stage).accent
                        Box(Modifier.weight(1f).height(25.dp).clip(shape)
                            .background(accent.copy(alpha = if (stage <= game.stage) .85f else .12f))
                            .then(if (selected == stage) Modifier.border(1.dp, Bone, shape) else Modifier)
                            .selectable(selected = selected == stage, role = Role.Button) { selected = stage }
                            .semantics { contentDescription = settings.text("Этап $stage", "Stage $stage") },
                            contentAlignment = Alignment.Center) {
                            if (stage == game.stage) Text("•", color = Color(0xFF241A11), fontSize = 13.sp)
                        }
                    }
                }
            }
        }
        StonePlate(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val unlocked = selected <= game.stage
                val weapon = weaponContent[selected - 1]
                val title = settings.text("Этап $selected", "Stage $selected")
                Text(if (unlocked) "$title · ${settings.text(weapon.name, weapon.nameEn)}" else title,
                    fontFamily = GameTitleFont, color = Bone, fontSize = 18.sp)
                StoneDetail(settings.text("Эпоха", "Era"), eraName)
                if (unlocked) {
                    val chief = Game(stage = selected, wave = 10, bossMs = 1).enemy()
                    StoneDetail(settings.text("Вожак этапа", "Stage boss"), settings.text(chief.name, chief.nameEn))
                    StoneDetail(settings.text("Статус", "Status"), if (selected <= cleared)
                        settings.text("Пройден", "Cleared") else settings.text("Идёт сейчас", "In progress"))
                } else {
                    Text(settings.text("Скрыто туманом до этапа $selected", "Hidden in mist until stage $selected"),
                        color = MutedBone, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun StoneDetail(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, Modifier.weight(1f), color = MutedBone, fontSize = 11.sp)
        Text(value, color = Bone, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}
