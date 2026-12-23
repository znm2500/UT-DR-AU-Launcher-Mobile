package com.au.launcher.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.au.launcher.R
import com.au.launcher.ui.theme.*
import com.au.launcher.utils.Constants
import com.au.launcher.utils.DownloadState

enum class GameStatus {
    INSTALLED, DOWNLOADABLE, DOWNLOADING
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GameCard(
    id: String,
    name: String,
    author: String,
    engine: String,
    status: GameStatus,
    coverUrl: String? = null,
    downloadState: DownloadState? = null,
    isLocal: Boolean = false,
    onActionClick: () -> Unit,
    onRemoveClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val contentColor = if (isPressed) Highlight else White

    val fallbackUrls = remember(id, coverUrl, Constants.isChinaRegion) {
        val list = mutableListOf<String>()
        if (!coverUrl.isNullOrEmpty()) {
            list.add(coverUrl)
        }
        
        if (Constants.isChinaRegion) {
            val token = com.au.launcher.BuildConfig.GITCODE_TOKEN
            list.add("${Constants.IMAGE_BASE_URL_CN_API}${id}.webp?ref=data&access_token=$token")
            list.add("${Constants.IMAGE_BASE_URL_CN}${id}.webp")
            list.add("${Constants.IMAGE_BASE_URL_GLOBAL}${id}.webp")
        } else {
            list.add("${Constants.IMAGE_BASE_URL_GLOBAL}${id}.webp")
            list.add("${Constants.IMAGE_BASE_URL_CN}${id}.webp")
        }
        list
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .border(4.dp, White)
            .background(CardBg)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
                onLongClick = if (isLocal) { {
                    com.au.launcher.utils.SoundHelper.playConfirm()
                    onRemoveClick?.invoke()
                } } else null
            )
    ) {
        // Cover Image: Height 130dp for high readability in single-column layout
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
        ) {
            FallbackImage(
                urls = fallbackUrls,
                defaultResId = R.drawable.ic_default_cover,
                modifier = Modifier.fillMaxSize(),
                contentDescription = name,
                contentScale = ContentScale.Crop
            )
        }

        HorizontalDivider(thickness = 4.dp, color = White)

        // Info & Action Container
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    color = White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FzxsFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = "by $author [$engine]",
                    color = DimText,
                    fontSize = 12.sp,
                    fontFamily = FzxsFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val buttonText = when {
                status == GameStatus.INSTALLED -> stringResource(R.string.play)
                status == GameStatus.DOWNLOADING -> {
                    if (downloadState?.isPaused == true) stringResource(R.string.resume)
                    else "${downloadState?.progress ?: 0}%"
                }
                else -> stringResource(R.string.get)
            }

            Box(
                modifier = Modifier
                    .width(80.dp)
                    .height(36.dp)
                    .border(3.dp, contentColor)
                    .background(Black)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null
                    ) { 
                        com.au.launcher.utils.SoundHelper.playClick()
                        onActionClick() 
                    },
                contentAlignment = Alignment.Center
            ) {
                if (status == GameStatus.DOWNLOADING && downloadState != null) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .padding(2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(fraction = (downloadState.progress / 100f).coerceIn(0f, 1f))
                                .background(Highlight.copy(alpha = 0.5f))
                        )
                    }
                }

                Text(
                    text = buttonText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FzxsFontFamily,
                    color = contentColor
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GameListItem(
    id: String,
    name: String,
    author: String,
    engine: String,
    status: GameStatus,
    coverUrl: String? = null,
    downloadState: DownloadState? = null,
    isLocal: Boolean = false,
    onActionClick: () -> Unit,
    onRemoveClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val contentColor = if (isPressed) Highlight else White

    val fallbackUrls = remember(id, coverUrl, Constants.isChinaRegion) {
        val list = mutableListOf<String>()
        if (!coverUrl.isNullOrEmpty()) {
            list.add(coverUrl)
        }
        
        if (Constants.isChinaRegion) {
            val token = com.au.launcher.BuildConfig.GITCODE_TOKEN
            list.add("${Constants.IMAGE_BASE_URL_CN_API}${id}.webp?ref=data&access_token=$token")
            list.add("${Constants.IMAGE_BASE_URL_CN}${id}.webp")
            list.add("${Constants.IMAGE_BASE_URL_GLOBAL}${id}.webp")
        } else {
            list.add("${Constants.IMAGE_BASE_URL_GLOBAL}${id}.webp")
            list.add("${Constants.IMAGE_BASE_URL_CN}${id}.webp")
        }
        list
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .border(4.dp, White)
            .background(CardBg)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
                onLongClick = if (isLocal) { {
                    com.au.launcher.utils.SoundHelper.playConfirm()
                    onRemoveClick?.invoke()
                } } else null
            )
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Thumbnail Image (Square 64x64dp)
        Box(
            modifier = Modifier
                .size(64.dp)
                .border(2.dp, White)
        ) {
            FallbackImage(
                urls = fallbackUrls,
                defaultResId = R.drawable.ic_default_cover,
                modifier = Modifier.fillMaxSize(),
                contentDescription = name,
                contentScale = ContentScale.Crop
            )
        }

        // Info Section
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = name,
                color = White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FzxsFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = "by $author [$engine]",
                color = DimText,
                fontSize = 12.sp,
                fontFamily = FzxsFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        val buttonText = when {
            status == GameStatus.INSTALLED -> stringResource(R.string.play)
            status == GameStatus.DOWNLOADING -> {
                if (downloadState?.isPaused == true) stringResource(R.string.resume)
                else "${downloadState?.progress ?: 0}%"
            }
            else -> stringResource(R.string.get)
        }

        // Action Button
        Box(
            modifier = Modifier
                .width(80.dp)
                .height(36.dp)
                .border(3.dp, contentColor)
                .background(Black)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null
                ) { 
                    com.au.launcher.utils.SoundHelper.playClick()
                    onActionClick() 
                },
            contentAlignment = Alignment.Center
        ) {
            if (status == GameStatus.DOWNLOADING && downloadState != null) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fraction = (downloadState.progress / 100f).coerceIn(0f, 1f))
                            .background(Highlight.copy(alpha = 0.5f))
                    )
                }
            }

            Text(
                text = buttonText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FzxsFontFamily,
                color = contentColor
            )
        }
    }
}

/**
 * 支持多 URL 自动回退的图片组件
 * @param urls 图片地址列表（按优先级排序）
 * @param defaultResId 所有地址都失败时显示的本地资源 ID
 */
@Composable
private fun FallbackImage(
    urls: List<String>,
    defaultResId: Int,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    contentScale: ContentScale = ContentScale.Fit,
) {
    val context = LocalContext.current
    var currentIndex by remember(urls) { mutableIntStateOf(0) }
    val currentUrl = urls.getOrNull(currentIndex)

    if (currentUrl == null) {
        androidx.compose.foundation.Image(
            painter = painterResource(defaultResId),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale
        )
    } else {
        val cacheKey = remember(currentUrl) { currentUrl.substringBefore("?") }
        val model = remember(currentUrl) {
            ImageRequest.Builder(context)
                .data(currentUrl)
                .diskCacheKey(cacheKey)
                .memoryCacheKey(cacheKey)
                .placeholderMemoryCacheKey(cacheKey)
                .allowHardware(false)
                .listener(
                    onError = { _, _ ->
                        if (currentIndex < urls.size - 1) {
                            currentIndex++
                        }
                    }
                )
                .build()
        }

        AsyncImage(
            model = model,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale,
            placeholder = painterResource(R.drawable.ic_default_cover),
            error = painterResource(defaultResId),
            filterQuality = androidx.compose.ui.graphics.FilterQuality.Low
        )
    }
}
