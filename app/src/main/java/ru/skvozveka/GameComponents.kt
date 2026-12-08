package ru.skvozveka

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

internal val GameInk = Color(0xFF21160E)
internal val GameStone = Color(0xFF47403A)
internal val GameGold = Color(0xFFE0A24A)
internal val GameDanger = Color(0xFFB3432C)
internal val GameMint = Color(0xFF9FD9B9)
internal val LocalGameAccent = staticCompositionLocalOf { GameGold }

internal fun accentInk(color: Color) = if (color.luminance() >= .24f) GameInk else Bone

@Composable
internal fun GameButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = LocalGameAccent.current,
    enabled: Boolean = true,
) {
    StonePlate(
        modifier.heightIn(min = 48.dp).clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        color = if (enabled) color else GameStone,
    ) {
        Text(label, Modifier.align(Alignment.Center).padding(horizontal = 10.dp, vertical = 9.dp),
            color = if (!enabled) MutedBone else if (color == GameStone) Bone else accentInk(color),
            textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
internal fun GameDialog(
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    confirmLabel: String? = null,
    dismissLabel: String? = null,
    confirmColor: Color = LocalGameAccent.current,
    onConfirm: () -> Unit = onDismissRequest,
    scrollContent: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest) {
        StonePlate(modifier.fillMaxWidth()) {
            CompositionLocalProvider(LocalContentColor provides Bone) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(title, Modifier.fillMaxWidth().semantics { heading() }, fontFamily = GameTitleFont,
                        fontSize = 24.sp, lineHeight = 26.sp, color = Bone, textAlign = TextAlign.Center)
                    val body = Modifier.fillMaxWidth().weight(1f, fill = false)
                    Column(if (scrollContent) body.verticalScroll(rememberScrollState()) else body,
                        verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
                    if (dismissLabel != null || confirmLabel != null) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (dismissLabel != null) GameButton(dismissLabel, onDismissRequest, Modifier.weight(1f), color = GameStone)
                            if (confirmLabel != null) GameButton(confirmLabel, onConfirm, Modifier.weight(1f), color = confirmColor)
                        }
                    }
                }
            }
        }
    }
}
