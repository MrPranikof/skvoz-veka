package ru.skvozveka

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.*
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Stable chipped outline: no random edge changes during hits/recomposition. */
private val StoneOutline = GenericShape { size, _ ->
    val w = size.width; val h = size.height
    moveTo(w * .05f, h * .025f)
    lineTo(w * .22f, h * .012f); lineTo(w * .37f, h * .027f)
    lineTo(w * .59f, h * .012f); lineTo(w * .78f, h * .026f)
    lineTo(w * .94f, h * .02f)
    cubicTo(w * .985f, h * .025f, w * .992f, h * .08f, w * .99f, h * .18f)
    lineTo(w * .995f, h * .47f); lineTo(w * .982f, h * .69f)
    cubicTo(w * .997f, h * .88f, w * .984f, h * .96f, w * .94f, h * .975f)
    lineTo(w * .75f, h * .985f); lineTo(w * .57f, h * .973f)
    lineTo(w * .34f, h * .985f); lineTo(w * .18f, h * .973f)
    lineTo(w * .055f, h * .98f)
    cubicTo(w * .018f, h * .97f, w * .009f, h * .94f, w * .012f, h * .85f)
    lineTo(w * .02f, h * .63f); lineTo(w * .007f, h * .4f)
    lineTo(w * .015f, h * .17f)
    cubicTo(w * .016f, h * .08f, w * .025f, h * .035f, w * .05f, h * .025f)
    close()
}

/** Original grain tiles, tiled and cached rather than regenerated on each frame. */
@Composable
internal fun StonePlate(
    modifier: Modifier = Modifier,
    color: Color = GameStone,
    content: @Composable BoxScope.() -> Unit,
) {
    val accent = LocalGameAccent.current
    val isCool = accent.blue > accent.red
    val baseColor = if (isCool && color == GameStone) Color(0xFF202C43) else color
    val edgeColor = if (isCool) accent else Bone
    val fine = ImageBitmap.imageResource(R.drawable.tex_grain_fine)
    val coarse = ImageBitmap.imageResource(R.drawable.tex_grain_coarse)
    val fineBrush = remember(fine) { ShaderBrush(ImageShader(fine, TileMode.Repeated, TileMode.Repeated)) }
    val coarseBrush = remember(coarse) { ShaderBrush(ImageShader(coarse, TileMode.Repeated, TileMode.Repeated)) }
    Box(modifier.shadow(4.dp, StoneOutline).clip(StoneOutline)
        .background(Brush.verticalGradient(listOf(lerp(baseColor, Color.White, .12f), baseColor, lerp(baseColor, Color.Black, .30f))))
        .drawWithCache {
            onDrawBehind {
                drawRect(coarseBrush, alpha = .052f)
                drawRect(fineBrush, alpha = .17f)
                drawLine(edgeColor.copy(alpha = .18f), androidx.compose.ui.geometry.Offset(size.width * .06f, 2.dp.toPx()),
                    androidx.compose.ui.geometry.Offset(size.width * .94f, 2.dp.toPx()), 1.dp.toPx())
                drawLine(Color.Black.copy(alpha = .35f), androidx.compose.ui.geometry.Offset(size.width * .06f, size.height - 3.dp.toPx()),
                    androidx.compose.ui.geometry.Offset(size.width * .94f, size.height - 3.dp.toPx()), 2.dp.toPx())
            }
        }
        .border(1.dp, edgeColor.copy(alpha = if (isCool) .24f else .10f), StoneOutline), content = content)
}

internal val currencyIcons = listOf(
    R.drawable.ic_currency_shell, R.drawable.ic_currency_copper, R.drawable.ic_currency_bronze,
    R.drawable.ic_currency_iron, R.drawable.ic_currency_drachma, R.drawable.ic_currency_florin,
    R.drawable.ic_currency_piastre, R.drawable.ic_currency_banknote, R.drawable.ic_currency_card,
    R.drawable.ic_currency_crystal,
)

@Composable
internal fun BattleHud(
    game: Game, settings: PlayerSettings, enemyName: String,
    onAction: (String, Int) -> Unit, modifier: Modifier = Modifier,
) {
    val accent = LocalGameAccent.current
    val space = game.era == eraContent.lastIndex
    val hudColor = if (space) Color(0xFF172842) else GameStone
    val era = eraContent[game.era]
    val canRetry = game.farming && game.defeated == 10 && !game.boss
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StonePlate(Modifier.weight(1.7f).height(68.dp), color = hudColor) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                    Text(settings.text(era.name, era.nameEn), fontFamily = GameTitleFont,
                        fontSize = 21.sp, color = Bone, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.weight(1f).widthIn(max = 140.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            repeat(10) { i ->
                                Box(Modifier.weight(1f).height(5.dp).background(
                                    if (i <= (game.stage - 1) % 10) accent else Color(0xFF261F1A),
                                    RoundedCornerShape(1.dp)))
                            }
                        }
                        Text(settings.text("Этап ${game.stage}", "Stage ${game.stage}"),
                            color = MutedBone, fontSize = 10.sp, maxLines = 1)
                    }
                }
            }
            StonePlate(Modifier.weight(1f).height(68.dp), color = hudColor) {
                Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Image(painterResource(currencyIcons[game.era]), null, Modifier.size(21.dp))
                        Text(number(game.gold), color = Bone, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(settings.text("Ур. ${game.level}", "Lv. ${game.level}"), color = MutedBone, fontSize = 10.sp)
                        Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFF211A16))) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth((game.xp.toFloat() / game.xpGoal).coerceIn(0f, 1f))
                                .background(Brush.horizontalGradient(listOf(Color(0xFF7FB7A0), Color(0xFFB9E3C9)))))
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            StonePlate(Modifier.size(48.dp).clickable(role = Role.Button) { onAction("settings", 0) }
                .semantics { contentDescription = settings.text("Настройки", "Settings") }) {
                Image(painterResource(R.drawable.ic_settings), null, Modifier.size(24.dp).align(Alignment.Center))
            }
            Row(Modifier.weight(1f).padding(start = 4.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Text(when {
                    game.endless > 0 -> settings.text("Дозор ${game.endless}", "Watch ${game.endless}")
                    game.boss && game.lord -> settings.text("Владыка", "Ruler")
                    game.boss && game.chief -> settings.text("Вожак этапа", "Stage chief")
                    game.boss -> settings.text("Босс", "Boss")
                    else -> settings.text("Волна ${game.wave}", "Wave ${game.wave}")
                },
                    color = Bone, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(Modifier.padding(horizontal = 6.dp).clip(RoundedCornerShape(20.dp))
                    .background(Color(0x6630232C)).padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(10) { i ->
                        Box(Modifier.width(3.dp).height(15.dp).graphicsLayer { rotationZ = 8f }
                            .background(if (i < game.defeated) Bone else Bone.copy(alpha = .2f), RoundedCornerShape(2.dp)))
                    }
                }
                Box(Modifier.size(48.dp).clip(CircleShape)
                    .background(if (canRetry) accent else Color(0x99302428))
                    .border(2.dp, Color(0xFF9B4936), CircleShape)
                    .clickable(enabled = canRetry, role = Role.Button) { onAction("boss", 0) }
                    .semantics { contentDescription = if (canRetry) settings.text("Повторить бой с боссом", "Retry boss") else settings.text("Босс", "Boss") },
                    contentAlignment = Alignment.Center) {
                    Image(painterResource(if (game.boss && game.lord) R.drawable.ic_boss_crown else R.drawable.ic_boss_skull),
                        null, Modifier.size(24.dp))
                }
            }
        }
        Box(Modifier.widthIn(max = 410.dp).fillMaxWidth().padding(top = 18.dp)) {
            Column(Modifier.align(Alignment.Center).fillMaxWidth(if (game.boss) .65f else .72f),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(enemyName, fontFamily = GameTitleFont, color = Bone, fontSize = 20.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Box(Modifier.padding(top = 5.dp).fillMaxWidth().height(17.dp)
                    .clip(RoundedCornerShape(8.dp)).background(Color(0xFF1A1311))
                    .border(1.dp, Bone.copy(alpha = .35f), RoundedCornerShape(8.dp))) {
                    Box(Modifier.padding(2.dp).fillMaxWidth((game.hp / game.hpMax).toFloat().coerceIn(0f, 1f)).fillMaxHeight()
                        .background(Brush.verticalGradient(listOf(Color(0xFFE5634A), Color(0xFFB5321F), Color(0xFF8E2416))), RoundedCornerShape(6.dp)))
                    Text("${number(game.hp)} / ${number(game.hpMax)}", Modifier.align(Alignment.Center),
                        color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (game.boss) {
                val seconds = (game.bossMs + 999) / 1000
                Box(Modifier.align(Alignment.CenterEnd).size(40.dp).clip(CircleShape)
                    .background(Color(0xFF2E211D)).border(2.dp, Color(0xFFE69B57), CircleShape),
                    contentAlignment = Alignment.Center) {
                    Text("${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}",
                        color = Bone, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
internal fun BattleTabs(era: Int, settings: PlayerSettings, tab: Int, onAction: (String, Int) -> Unit,
    modifier: Modifier = Modifier) {
    val city = when (era) {
        0 -> settings.text("Стоянка", "City")
        eraContent.lastIndex -> settings.text("Колония", "Colony")
        else -> settings.text("Город", "City")
    }
    val titles = listOf(settings.text("Арсенал", "Arsenal"), city, settings.text("Герой", "Hero"),
        settings.text("Летопись", "Chronicle"))
    val images = listOf(R.drawable.ic_tab_arsenal, R.drawable.ic_tab_camp,
        R.drawable.ic_tab_hero, R.drawable.ic_tab_chronicle)
    Row(modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val accent = LocalGameAccent.current
        titles.forEachIndexed { index, title ->
            val selected = index == tab
            val ink = if (selected) accentInk(accent) else Bone
            StonePlate(Modifier.weight(1f).height(54.dp)
                .selectable(selected = selected, role = Role.Tab, onClick = { onAction("tab", index) }),
                color = if (selected) accent else GameStone) {
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(painterResource(images[index]), null, Modifier.size(26.dp),
                        colorFilter = ColorFilter.tint(ink))
                    Text(title, fontSize = 11.sp, color = ink, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
internal fun WeaponCard(game: Game, settings: PlayerSettings, index: Int, offer: UpgradeOffer,
    upgradeAmount: Int, onAction: (String, Int) -> Unit, modifier: Modifier = Modifier) {
    val item = weaponContent[index]
    val equipped = game.equipped == index
    val locked = index >= game.stage
    val maxed = game.arms[index] >= game.weaponLevelCap(index)
    val cost = when {
        equipped && maxed -> 0.0
        equipped && offer.levels > 0 -> offer.cost
        equipped -> upgradeCost(index, game.arms[index], game.balance)
        game.arms[index] > 0 -> 0.0
        else -> weaponCost(index, game.balance)
    }
    val label = when {
        locked -> settings.text("Закрыто", "Locked")
        equipped && maxed -> settings.text("Максимальный уровень", "Maximum level")
        equipped -> settings.text("Улучшить +${offer.levels.coerceAtLeast(1)}", "Upgrade +${offer.levels.coerceAtLeast(1)}")
        game.arms[index] > 0 -> settings.text("Взять в руки", "Equip")
        else -> settings.text("Купить", "Buy")
    }
    val enabled = !locked && if (equipped) offer.levels > 0 else game.gold >= cost
    val accent = LocalGameAccent.current
    StonePlate(modifier.fillMaxWidth()) {
        Row(Modifier.padding(10.dp).heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF2B241F)),
                contentAlignment = Alignment.Center) { ArtThumbnail(item.iconArtId, Modifier.size(42.dp)) }
            Column(Modifier.weight(1f)) {
                Text(if (settings.language == "en") item.nameEn else item.name,
                    color = Bone, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (game.arms[index] > 0) Text(settings.text("ур. ${game.arms[index]}/${game.weaponLevelCap(index)}", "lv. ${game.arms[index]}/${game.weaponLevelCap(index)}"),
                    color = MutedBone, fontSize = 10.sp)
                val damage = if (equipped) game.power else weaponPower(index, game.arms[index].coerceAtLeast(1), game.balance)
                val upgradedDamage = if (equipped && offer.levels > 0) game.power *
                    weaponPower(index, game.arms[index] + offer.levels, game.balance) /
                    weaponPower(index, game.arms[index], game.balance) else null
                Text(if (locked) settings.text("Откроется на этапе ${index + 1}", "Unlocks at stage ${index + 1}")
                    else settings.text("Урон ", "Damage ") + number(damage) + (upgradedDamage?.let { " → ${number(it)}" } ?: ""),
                    color = if (locked) Color(0xFFE3B27A) else if (upgradedDamage != null) GameMint else MutedBone,
                    fontSize = 11.sp, maxLines = 2)
            }
            StonePlate(Modifier.width(86.dp).heightIn(min = 50.dp)
                .clickable(enabled = enabled, role = Role.Button) {
                    onAction(if (equipped) "upgrade" else "equip", if (equipped) upgradeAmount else index)
                }, color = if (enabled) accent else GameStone) {
                Column(Modifier.align(Alignment.Center).padding(5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val ink = if (enabled) accentInk(accent) else MutedBone
                    Text(label, color = ink, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    if (!locked && cost > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Image(painterResource(currencyIcons[game.era]), null, Modifier.size(12.dp))
                            Text(number(cost), color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
