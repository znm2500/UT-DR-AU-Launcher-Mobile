package com.au.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.au.launcher.R
import com.au.launcher.api.GameModel
import com.au.launcher.ui.theme.*
import com.au.launcher.utils.DownloadState
import com.au.launcher.utils.SoundHelper
import kotlinx.coroutines.flow.StateFlow

@Composable
internal fun GameCard(
    game: GameModel, language: String, compact: Boolean, spec: CoverSpec,
    installed: Boolean, download: StateFlow<DownloadState?>,
    onAction: (GameModel) -> Unit, onRemove: (String) -> Unit
) {
    val name = game.name.get(language)
    val borderWidth = 5.dp
    val localActions = if (game.isLocal) Modifier.combinedClickable(
        onClick = { onAction(game) },
        onLongClick = { SoundHelper.playConfirm(); onRemove(game.id) }
    ) else Modifier
    Column(
        Modifier.fillMaxWidth().border(borderWidth, White).background(CardBg).then(localActions)
    ) {
        if (!compact) {
            GameCover(game, spec, name, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
            HorizontalDivider(thickness = borderWidth, color = White)
        }
        Row(
            Modifier.fillMaxWidth().padding(
                start = 10.dp, end = 10.dp, top = if (compact) 9.dp else 5.dp,
                bottom = if (compact) 9.dp else 5.dp + borderWidth
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (compact) GameCover(game, spec, name, Modifier.size(64.dp).border(2.dp, White))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(name, color = White, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold,
                    fontFamily = FzxsFontFamily, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(game.author.get(language) + "  /  " + game.engine,
                    color = DimText, fontSize = 13.sp, lineHeight = 16.sp, fontFamily = FzxsFontFamily,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            GameAction(installed, download) { onAction(game) }
        }
    }
}

@Composable
private fun GameAction(installed: Boolean, download: StateFlow<DownloadState?>, onClick: () -> Unit) {
    // Only this button subscribes to its game's progress.
    val state = if (installed) null else download.collectAsStateWithLifecycle().value
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val active = state?.isDownloading == true
    val paused = state?.isPaused == true
    val label = when {
        installed -> stringResource(R.string.play)
        paused -> stringResource(R.string.resume)
        state?.error != null -> stringResource(R.string.retry_download)
        active -> if (state.totalBytes > 0) "Ⅱ " + state.progress + "%" else stringResource(R.string.pause)
        else -> stringResource(R.string.get)
    }
    val color = when {
        pressed -> Highlight
        installed -> Playing
        paused -> Color(0xFFFFB55A)
        state?.error != null -> Color(0xFFFF8080)
        else -> White
    }
    val description = if (active && state.totalBytes > 0) stringResource(R.string.pause) + " " + state.progress + "%" else label
    Box(
        Modifier.width(88.dp).heightIn(min = 48.dp)
            .semantics { contentDescription = description }
            .clickable(interactionSource = interactions, indication = null) {
                SoundHelper.playClick()
                onClick()
            }.padding(vertical = 5.dp).border(3.dp, if (pressed) Highlight else White)
            .background(Black).padding(3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = color, fontFamily = FzxsFontFamily, fontWeight = FontWeight.Bold,
            fontSize = 14.sp, lineHeight = 18.sp, modifier = Modifier.padding(vertical = 5.dp))
        if (active || paused) {
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(TabBorder)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth((state?.progress ?: 0) / 100f)
                    .background(if (paused) color else Highlight))
            }
        }
    }
}
