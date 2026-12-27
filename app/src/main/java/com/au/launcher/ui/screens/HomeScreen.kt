package com.au.launcher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.au.launcher.ui.components.CoverSpec
import com.au.launcher.ui.components.PrefetchCovers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import com.au.launcher.R
import com.au.launcher.api.GameModel
import com.au.launcher.api.LocalizedString
import com.au.launcher.ui.components.GameCard
import com.au.launcher.ui.components.TopSearchBar
import com.au.launcher.ui.theme.*
import com.au.launcher.utils.Constants
import com.au.launcher.utils.DownloadState
import com.au.launcher.viewmodel.GameViewModel
import com.au.launcher.viewmodel.SettingsViewModel
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    viewModel: GameViewModel = viewModel(),
    settingsViewModel: SettingsViewModel = viewModel(),
    onNavigateToSettings: () -> Unit,
    onNavigateToUpload: () -> Unit,
    onNavigateToImport: () -> Unit
) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshIfStale() }
    val result by viewModel.results.collectAsStateWithLifecycle()
    val currentCategory by viewModel.currentCategory.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val viewMode by settingsViewModel.viewMode.collectAsStateWithLifecycle()
    val announcementToShow by viewModel.announcementToShow.collectAsStateWithLifecycle()
    val updateToShow by viewModel.updateToShow.collectAsStateWithLifecycle()
    var gameIdToRemove by remember { mutableStateOf<String?>(null) }
    val detected by settingsViewModel.isRegionDetected.collectAsStateWithLifecycle()
    val china = remember(detected) { Constants.isChinaRegion }
    val language by settingsViewModel.language.collectAsStateWithLifecycle()
    val context = LocalContext.current

    if (announcementToShow != null) {
        PixelDialog(
            title = stringResource(R.string.announcement_title),
            content = announcementToShow!!.get(language),
            confirmText = stringResource(R.string.ok),
            onConfirm = { viewModel.dismissAnnouncement() }
        )
    }

    if (updateToShow != null) {
        PixelDialog(
            title = stringResource(R.string.update_title) + " " + updateToShow!!.newestVersion,
            content = updateToShow!!.updateLog.get(language),
            confirmText = stringResource(R.string.ok),
            secondaryText = stringResource(R.string.download),
            onConfirm = { viewModel.dismissUpdate() },
            onSecondary = {
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(Constants.UPDATE_PAGE_URL))
                context.startActivity(intent)
            }
        )
    }

    if (gameIdToRemove != null) {
        PixelDialog(
            title = stringResource(R.string.remove_confirm_title),
            content = stringResource(R.string.remove_confirm_msg),
            confirmText = stringResource(R.string.ok),
            secondaryText = stringResource(R.string.cancel),
            onConfirm = {
                com.au.launcher.utils.SoundHelper.playConfirm()
                viewModel.removeLocalGame(gameIdToRemove!!)
                gameIdToRemove = null
            },
            onSecondary = {
                com.au.launcher.utils.SoundHelper.playCancel()
                gameIdToRemove = null
            }
        )
    }

    HomeScreenContent(
        games = result.games,
        isLoading = result.loading,
        currentCategory = currentCategory,
        searchQuery = searchQuery,
        installedCount = result.installedCount,
        viewMode = viewMode,
        language = language,
        china = china,
        downloadState = viewModel::downloadState,
        onSearchQueryChange = { viewModel.setSearchQuery(it) },
        onCategorySelect = { viewModel.setCategory(it) },
        onViewModeToggle = {
            val nextMode = if (viewMode == "GRID") "LIST" else "GRID"
            settingsViewModel.setViewMode(nextMode)
        },
        isInstalled = { it in result.installedIds },
        onGameAction = viewModel::handleGameAction,
        onRemoveLocal = { id -> gameIdToRemove = id },
        onSettingsClick = onNavigateToSettings,
        onUploadClick = onNavigateToUpload,
        onImportClick = onNavigateToImport
    )
}

@Composable
fun PixelDialog(
    title: String,
    content: String,
    confirmText: String,
    secondaryText: String? = null,
    dismissText: String? = null,
    onConfirm: () -> Unit,
    onSecondary: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null
) {
    Dialog(onDismissRequest = {}) {
        PixelDialogContent(
            title = title,
            content = content,
            confirmText = confirmText,
            secondaryText = secondaryText,
            dismissText = dismissText,
            onConfirm = onConfirm,
            onSecondary = onSecondary,
            onDismiss = onDismiss
        )
    }
}

@Composable
fun PixelDialogContent(
    title: String,
    content: String,
    confirmText: String,
    secondaryText: String? = null,
    dismissText: String? = null,
    onConfirm: () -> Unit,
    onSecondary: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .border(5.dp, White, RectangleShape)
            .background(Color(0xFF1A1A1A))
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                text = title.uppercase(),
                color = Highlight,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FzxsFontFamily
            )
            
            Text(
                text = content,
                color = White,
                fontSize = 14.sp,
                fontFamily = FzxsFontFamily,
                lineHeight = 20.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
            ) {
                if (dismissText != null && onDismiss != null) {
                    PixelDialogButton(text = dismissText, onClick = onDismiss)
                }
                if (secondaryText != null && onSecondary != null) {
                    PixelDialogButton(text = secondaryText, onClick = onSecondary)
                }
                PixelDialogButton(text = confirmText, onClick = onConfirm)
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Composable
fun PixelAnnouncementDialogPreview() {
    AULauncherTheme {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Gray),
            contentAlignment = Alignment.Center
        ) {
            PixelDialogContent(
                title = "ANNOUNCEMENT",
                content = "Attention players!\n\nThe server will undergo maintenance tonight from 2:00 AM to 4:00 AM UTC. Please save your progress.\n\nThank you for your cooperation!",
                confirmText = "OK",
                secondaryText = null,
                onConfirm = {},
                onSecondary = null
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Composable
fun PixelUpdateDialogPreview() {
    AULauncherTheme {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Gray),
            contentAlignment = Alignment.Center
        ) {
            PixelDialogContent(
                title = "UPDATE AVAILABLE 0.2.6",
                content = "What's new:\n- Added game list auto-refresh\n- Fixed cover image loading issues\n- Improved UI responsiveness\n- Support multi-line game names",
                confirmText = "OK",
                secondaryText = "DOWNLOAD",
                dismissText = null,
                onConfirm = {},
                onSecondary = {},
                onDismiss = null
            )
        }
    }
}

@Composable
fun PixelDialogButton(text: String, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val color = if (isPressed) Highlight else White

    Box(
        modifier = Modifier
            .border(5.dp, color, RectangleShape)
            .background(Black)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    com.au.launcher.utils.SoundHelper.playClick()
                    onClick()
                }
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text.uppercase(),
            color = color,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FzxsFontFamily
        )
    }
}

@Composable
fun HomeScreenContent(
    games: List<GameModel>,
    isLoading: Boolean,
    currentCategory: String,
    searchQuery: String,
    installedCount: Int,
    viewMode: String,
    language: String,
    china: Boolean = false,
    downloadState: (String) -> StateFlow<DownloadState?>,
    onSearchQueryChange: (String) -> Unit,
    onCategorySelect: (String) -> Unit,
    onViewModeToggle: () -> Unit = {},
    isInstalled: (String) -> Boolean,
    onGameAction: (GameModel) -> Unit,
    onRemoveLocal: (String) -> Unit,
    onSettingsClick: () -> Unit,
    onUploadClick: () -> Unit,
    onImportClick: () -> Unit
) {
    val tabs = listOf(
        "ALL" to stringResource(R.string.tab_all),
        "INSTALLED" to stringResource(R.string.tab_installed),
        "HOT" to stringResource(R.string.tab_hot),
        "NEW" to stringResource(R.string.tab_new)
    )
    
    val listState = rememberLazyGridState()
    val coroutineScope = rememberCoroutineScope()
    val showScrollToTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 2 }
    }

    var lastCategory by rememberSaveable { mutableStateOf(currentCategory) }
    var lastQuery by rememberSaveable { mutableStateOf(searchQuery) }
    LaunchedEffect(currentCategory, searchQuery) {
        if (currentCategory != lastCategory || searchQuery != lastQuery) {
            lastCategory = currentCategory
            lastQuery = searchQuery
            listState.scrollToItem(0)
        }
    }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val compact = viewMode != "GRID"
        val columns = if (compact) 1 else ((maxWidth - 14.dp) / 280.dp).toInt().coerceAtLeast(1)
        val width = if (compact) 64.dp else (maxWidth - 24.dp - 10.dp * (columns - 1)) / columns
        val density = LocalDensity.current
        val spec = remember(width, density, compact, china) {
            val px = with(density) { width.roundToPx().coerceAtLeast(1) }
            CoverSpec(px, if (compact) px else (px * 9 / 16).coerceAtLeast(1), china)
        }
        PrefetchCovers(listState, games, spec)
        Scaffold(
            topBar = {
                TopSearchBar(
                    query = searchQuery,
                    viewMode = viewMode,
                    onQueryChange = onSearchQueryChange,
                    onViewModeToggle = onViewModeToggle,
                    onSettingsClick = onSettingsClick,
                    onUploadClick = onUploadClick,
                    onImportClick = onImportClick
                )
            },
            containerColor = Color.Transparent
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        tabs.forEach { (id, label) ->
                            val selected = currentCategory == id
                            val interactions = remember { MutableInteractionSource() }
                            val pressed by interactions.collectIsPressedAsState()
                            val tabColor = if (selected || pressed) Highlight else White
                            val title = if (id == "INSTALLED") "$label $installedCount" else label
                            Box(
                                Modifier.weight(if (id == "INSTALLED") 2f else 1f)
                                    .heightIn(min = 48.dp)
                                    .border(4.dp, tabColor, RectangleShape)
                                    .background(Black.copy(alpha = 0.85f))
                                    .selectable(
                                        selected = selected, role = Role.Tab,
                                        interactionSource = interactions, indication = null
                                    ) {
                                        com.au.launcher.utils.SoundHelper.playSwitch()
                                        onCategorySelect(id)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(title, color = tabColor, fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp, lineHeight = 17.sp, fontFamily = FzxsFontFamily,
                                    textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp))
                            }
                        }
                    }

                    // Game Grid / List
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        if (isLoading && games.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 40.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(R.string.loading),
                                        color = Highlight,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FzxsFontFamily
                                    )
                                }
                            }
                        }

                        if (!isLoading && games.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 40.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(R.string.no_games_found),
                                        color = DimText,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FzxsFontFamily
                                    )
                                }
                            }
                        }

                        items(games, key = { it.id }) { game ->
                            val download = remember(game.id, downloadState) { downloadState(game.id) }
                            GameCard(
                                game = game, language = language, compact = compact, spec = spec,
                                installed = isInstalled(game.id), download = download,
                                onAction = onGameAction, onRemove = onRemoveLocal
                            )
                        }

                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Spacer(modifier = Modifier.height(20.dp))
                        }
                    }
                }

                // Scroll to Top Floating Action Button
                if (showScrollToTop) {
                    val fabInteractionSource = remember { MutableInteractionSource() }
                    val isFabPressed by fabInteractionSource.collectIsPressedAsState()
                    val fabColor = if (isFabPressed) Highlight else White

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 24.dp)
                            .border(4.dp, fabColor, RectangleShape)
                            .background(Black.copy(alpha = 0.9f))
                            .clickable(
                                interactionSource = fabInteractionSource,
                                indication = null
                            ) {
                                com.au.launcher.utils.SoundHelper.playClick()
                                coroutineScope.launch {
                                    listState.animateScrollToItem(0)
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.back_to_top),
                            color = fabColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FzxsFontFamily
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun HomeScreenGridViewPreview() {
    val mockGames = (1..16).map { i ->
        GameModel(
            id = "game_$i",
            name = LocalizedString("Game $i", "游戏 $i"),
            author = LocalizedString("Author $i", "作者 $i"),
            engine = "Engine",
            hotScore = 100,
            version = "1.0.0",
            publishTime = ""
        )
    }

    AULauncherTheme {
        HomeScreenContent(
            games = mockGames.take(8),
            isLoading = false,
            currentCategory = "ALL",
            searchQuery = "",
            installedCount = 2,
            viewMode = "GRID",
            language = "zh",
            downloadState = { MutableStateFlow(null) },
            onSearchQueryChange = {},
            onCategorySelect = {},
            onViewModeToggle = {},
            isInstalled = { id -> id == "game_1" || id == "game_3" },
            onGameAction = {},
            onRemoveLocal = {},
            onSettingsClick = {},
            onUploadClick = {},
            onImportClick = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun HomeScreenListViewPreview() {
    val mockGames = (1..16).map { i ->
        GameModel(
            id = "game_$i",
            name = LocalizedString("Game $i", "游戏 $i"),
            author = LocalizedString("Author $i", "作者 $i"),
            engine = "Engine",
            hotScore = 100,
            version = "1.0.0",
            publishTime = ""
        )
    }

    AULauncherTheme {
        HomeScreenContent(
            games = mockGames.take(8),
            isLoading = false,
            currentCategory = "ALL",
            searchQuery = "",
            installedCount = 2,
            viewMode = "LIST",
            language = "zh",
            downloadState = { MutableStateFlow(null) },
            onSearchQueryChange = {},
            onCategorySelect = {},
            onViewModeToggle = {},
            isInstalled = { id -> id == "game_1" || id == "game_3" },
            onGameAction = {},
            onRemoveLocal = {},
            onSettingsClick = {},
            onUploadClick = {},
            onImportClick = {}
        )
    }
}
