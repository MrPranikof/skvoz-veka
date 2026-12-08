package ru.skvozveka

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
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

/** Textured backing continues underneath the system navigation area. */
@Composable
internal fun BattlePanelBacking(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val accent = LocalGameAccent.current
    val isCool = accent.blue > accent.red
    val grain = ImageBitmap.imageResource(R.drawable.tex_grain_fine)
    val brush = remember(grain) { ShaderBrush(ImageShader(grain, TileMode.Repeated, TileMode.Repeated)) }
    Column(modifier.background(Brush.verticalGradient(if (isCool) listOf(Color(0xFF192333), Color(0xFF101621)) else listOf(Color(0xFF302822), Color(0xFF181311))))
        .drawWithCache { onDrawBehind { drawRect(brush, alpha = .08f) } }.navigationBarsPadding(), content = content)
}

@Composable
internal fun CityPanel(game: Game, settings: PlayerSettings, onAction: (String, Int) -> Unit,
    modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(when (game.era) {
                0 -> settings.text("Стоянка", "City")
                eraContent.lastIndex -> settings.text("Колония", "Colony")
                else -> settings.text("Город", "City")
            }, Modifier.weight(1f), fontFamily = GameTitleFont,
                fontSize = 24.sp, color = Bone)
            Image(painterResource(currencyIcons[game.era]), null, Modifier.size(14.dp))
            Text("+${number(game.income)}", color = GameMint, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(settings.text("в секунду", "per second"), color = MutedBone, fontSize = 11.sp)
        }
        Text(settings.text("Промыслы работают и без тебя, даже когда игра закрыта. Новые открываются по мере пути.",
            "Businesses work while you're away, even when the game is closed. New ones unlock along the way."),
            color = MutedBone, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp, bottom = 14.dp))
        val visible = if (game.era == 0) businesses.indices.filter { businesses[it].unlockEra == 0 }
            else businesses.indices.toList()
        LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
            items(visible, key = { it }, contentType = { "stone-business" }) { index ->
                BusinessCard(game, settings, index, onAction)
            }
        }
    }
}

@Composable
private fun BusinessCard(game: Game, settings: PlayerSettings, index: Int,
    onAction: (String, Int) -> Unit, modifier: Modifier = Modifier) {
    val open = game.stage >= businesses[index].unlock
    val cost = game.shopCost(index)
    val enabled = open && game.gold >= cost
    val accent = LocalGameAccent.current
    val icon = when (businesses[index].id) {
        "food" -> R.drawable.ic_stone_business_food
        "craft" -> R.drawable.ic_stone_business_craft
        "exchange" -> R.drawable.ic_stone_business_exchange
        "storage" -> R.drawable.ic_stone_business_storage
        else -> R.drawable.ic_tab_camp
    }
    StonePlate(modifier.fillMaxWidth()) {
        Column {
            Row(Modifier.padding(10.dp).heightIn(min = 58.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(54.dp).clip(RoundedCornerShape(12.dp))
                    .background(Brush.radialGradient(listOf(Color(0xFF4A3F37), Color(0xFF231C18))))
                    .border(1.dp, Color.Black.copy(alpha = .35f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center) {
                    Image(painterResource(icon), null, Modifier.size(40.dp), alpha = if (open) 1f else .35f)
                }
                Column(Modifier.weight(1f)) {
                    val name = if (settings.language == "en") game.businessNameEn(index) else game.businessName(index)
                    Text(name + if (game.shops[index] > 0) " ×${game.shops[index]}" else "",
                        color = Bone, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2,
                        overflow = TextOverflow.Ellipsis)
                    if (open) {
                        val rate = number(game.revenue(index) * (1 + game.perks[3] * .05))
                        Text(settings.text("Приносит +$rate в секунду", "Earns +$rate per second"),
                            color = GameMint, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
                    } else {
                        Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Image(painterResource(R.drawable.ic_lock), null, Modifier.size(12.dp),
                                colorFilter = ColorFilter.tint(Color(0xFFE3B27A)))
                            Text(settings.text("Откроется на этапе ${businesses[index].unlock}",
                                "Unlocks at stage ${businesses[index].unlock}"), color = Color(0xFFE3B27A), fontSize = 11.sp)
                        }
                    }
                }
                StonePlate(Modifier.width(86.dp).heightIn(min = 50.dp)
                    .clickable(enabled = enabled, role = Role.Button) { onAction("invest", index) }
                    .semantics {
                        contentDescription = settings.text("Купить: ${game.businessName(index)}", "Buy: ${game.businessNameEn(index)}")
                    },
                    color = if (enabled) accent else GameStone) {
                    Column(Modifier.align(Alignment.Center).padding(5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        val ink = if (enabled) accentInk(accent) else MutedBone
                        Text(if (game.shops[index] > 0) settings.text("Купить ещё", "Buy more") else settings.text("Купить", "Buy"),
                            color = ink, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        if (open) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Image(painterResource(currencyIcons[game.era]), null, Modifier.size(13.dp))
                            Text(number(cost), color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            if (game.canModernize(index)) {
                val upgradeCost = game.modernizationCost(index)
                GameButton(settings.text("Модернизировать · ${number(upgradeCost)}", "Modernize · ${number(upgradeCost)}"),
                    { onAction("modernize", index) }, Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                    enabled = game.gold >= upgradeCost)
            }
        }
    }
}
