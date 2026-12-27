package com.au.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.au.launcher.R
import com.au.launcher.ui.theme.*

@Composable
fun TopSearchBar(
    query: String,
    viewMode: String = "GRID",
    onQueryChange: (String) -> Unit,
    onViewModeToggle: () -> Unit = {},
    onSettingsClick: () -> Unit,
    onUploadClick: () -> Unit,
    onImportClick: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val menuInteractionSource = remember { MutableInteractionSource() }
    val isMenuPressed by menuInteractionSource.collectIsPressedAsState()
    val triggerColor = if (isMenuPressed || expanded) Highlight else White

    val viewModeInteractionSource = remember { MutableInteractionSource() }
    val isViewModePressed by viewModeInteractionSource.collectIsPressedAsState()
    val viewModeColor = if (isViewModePressed) Highlight else White

    val focusManager = LocalFocusManager.current
    val clearLabel = stringResource(R.string.clear_search)
    val menuLabel = stringResource(R.string.more_actions)
    val toggleLabel = stringResource(if (viewMode == "GRID") R.string.view_mode_list else R.string.view_mode_grid)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Search Box
        Box(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .border(5.dp, White, RectangleShape)
                .background(Black)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_hint),
                            color = DimText,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            fontSize = 14.sp,
                            fontFamily = FzxsFontFamily
                        )
                    }
                    
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = TextStyle(
                            color = White,
                            fontSize = 14.sp,
                            fontFamily = FzxsFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        cursorBrush = SolidColor(Highlight),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            focusManager.clearFocus()
                        })
                    )
                }

                if (query.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .semantics { contentDescription = clearLabel }
                            .clickable {
                                com.au.launcher.utils.SoundHelper.playClick()
                                onQueryChange("")
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "✕",
                            color = Highlight,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FzxsFontFamily
                        )
                    }
                }
            }
        }

        // View Mode Toggle Button
        Box(
            modifier = Modifier
                .size(48.dp)
                .semantics { contentDescription = toggleLabel }
                .border(5.dp, viewModeColor, RectangleShape)
                .background(Black)
                .clickable(
                    interactionSource = viewModeInteractionSource,
                    indication = null
                ) { 
                    com.au.launcher.utils.SoundHelper.playClick()
                    onViewModeToggle() 
                },
            contentAlignment = Alignment.Center
        ) {
            if (viewMode == "GRID") {
                // Grid icon: 2x2 blocks
                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(modifier = Modifier.size(5.dp).background(viewModeColor))
                        Box(modifier = Modifier.size(5.dp).background(viewModeColor))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(modifier = Modifier.size(5.dp).background(viewModeColor))
                        Box(modifier = Modifier.size(5.dp).background(viewModeColor))
                    }
                }
            } else {
                // List icon: 3 horizontal bars
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    repeat(3) {
                        Box(modifier = Modifier.size(width = 15.dp, height = 3.dp).background(viewModeColor))
                    }
                }
            }
        }

        // Menu Trigger
        Box(
            modifier = Modifier
                .size(48.dp)
                .semantics { contentDescription = menuLabel }
                .border(5.dp, triggerColor, RectangleShape)
                .background(Black)
                .clickable(
                    interactionSource = menuInteractionSource,
                    indication = null
                ) { 
                    com.au.launcher.utils.SoundHelper.playClick()
                    expanded = true 
                },
            contentAlignment = Alignment.Center
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .background(triggerColor)
                    )
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier
                    .background(PanelBg)
                    .border(5.dp, White, RectangleShape)
                    .width(160.dp)
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.menu_settings), color = White, fontFamily = FzxsFontFamily) },
                    onClick = {
                        com.au.launcher.utils.SoundHelper.playClick()
                        expanded = false
                        onSettingsClick()
                    }
                )
                HorizontalDivider(color = Color(0xFF333333))
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.menu_upload), color = White, fontFamily = FzxsFontFamily) },
                    onClick = {
                        com.au.launcher.utils.SoundHelper.playClick()
                        expanded = false
                        onUploadClick()
                    }
                )
                HorizontalDivider(color = Color(0xFF333333))
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.menu_import), color = White, fontFamily = FzxsFontFamily) },
                    onClick = {
                        com.au.launcher.utils.SoundHelper.playClick()
                        expanded = false
                        onImportClick()
                    }
                )
            }
        }
    }
}
