package com.au.launcher.ui.components

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.Disposable
import coil.request.ImageRequest
import coil.size.Scale
import com.au.launcher.BuildConfig
import com.au.launcher.R
import com.au.launcher.api.GameModel
import com.au.launcher.utils.Constants

internal data class CoverSpec(val width: Int, val height: Int, val china: Boolean) {
    fun sources(game: GameModel) = buildList {
        game.localCoverUri?.takeIf { it.isNotBlank() }?.let { add(it) }
        if (game.isLocal) return@buildList
        val path = game.id + ".webp"
        val global = Constants.IMAGE_BASE_URL_GLOBAL + path
        val mirror = Constants.IMAGE_BASE_URL_CN + path
        if (china) {
            add(Constants.IMAGE_BASE_URL_CN_API + path + "?ref=data&access_token=" + BuildConfig.GITCODE_TOKEN)
            add(mirror)
            add(global)
        } else {
            add(global)
            add(mirror)
        }
    }

    fun request(context: Context, url: String?): ImageRequest {
        val builder = ImageRequest.Builder(context).size(width, height).scale(Scale.FILL)
        if (url == null) return builder.data(R.drawable.ic_default_cover).build()
        val key = url.substringBefore('?')
        return builder.data(url).diskCacheKey(key).memoryCacheKey("$key@${width}x$height").build()
    }
}

@Composable
internal fun GameCover(game: GameModel, spec: CoverSpec, name: String, modifier: Modifier) {
    val context = LocalContext.current
    val sources = remember(game, spec) { spec.sources(game) }
    var index by remember(sources) { mutableIntStateOf(0) }
    val url = sources.getOrNull(index)
    val model = remember(context, url, spec) { spec.request(context, url) }
    AsyncImage(
        model = model, contentDescription = name,
        modifier = modifier.background(Color(0xFF16171E)),
        contentScale = ContentScale.Crop,
        onError = { if (index < sources.size) index++ }
    )
}

/** Keep only the next six covers warm. A new query, layout or navigation cancels old work. */
@Composable
internal fun PrefetchCovers(grid: LazyGridState, games: List<GameModel>, spec: CoverSpec) {
    if (LocalInspectionMode.current || games.isEmpty()) return
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(grid, games, spec, lifecycle, context) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val pending = mutableMapOf<Int, Disposable>()
            try {
                snapshotFlow { grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index }.collect { last ->
                    if (last == null) return@collect
                    val window = last + 1 until minOf(games.size, last + 7)
                    for (index in pending.keys.filterNot { it in window }) pending.remove(index)?.dispose()
                    for (index in window) {
                        if (index in pending) continue
                        val url = spec.sources(games[index]).firstOrNull() ?: continue
                        pending[index] = context.imageLoader.enqueue(spec.request(context, url))
                    }
                }
            } finally {
                pending.values.forEach { it.dispose() }
            }
        }
    }
}
