package com.rajatxo.coral.ui.foundation

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.vibrancy
import com.rajatxo.coral.playback.PlaybackConnection
import com.rajatxo.coral.ui.icons.CoralXIcons
import com.rajatxo.coral.ui.screens.LuteaArcHeader
import com.rajatxo.coral.ui.screens.LuteaSearchState
import com.rajatxo.coral.ui.theme.CalSansFamily
import com.rajatxo.coral.ui.util.LuteaTab

private const val TOP_MASK_SOLID = 0.45f
private const val TOP_MASK_STEPS = 24

private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

@Composable
fun CoralXScaffold(
    title: String,
    activeTab: LuteaTab,
    librarySearchState: LuteaSearchState,
    onTabSelected: (LuteaTab) -> Unit,
    onProfileClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onCreatePlaylist: () -> Unit = {},
    onNavBarLongPress: () -> Unit = {},
    miniPlayer: @Composable (() -> Unit) = {},
    onBackdropReady: (com.kyant.backdrop.backdrops.LayerBackdrop) -> Unit = {},
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    // ★ ConsistentNavBarPadding — always at least 48dp (button nav height).
    // This ensures the tab capsule + FAB sit at the same height on gesture-nav
    // phones (thin gesture bar ~16dp) and button-nav phones (~48dp).
    val systemBottom = WindowInsets.navigationBars.getBottom(density)
    val minBottom = with(density) { Dimensions.MinBottomSystemInset.toPx().toInt() }
    val effBottomDp = with(density) { maxOf(systemBottom, minBottom).toDp() }
    val effTopDp = with(density) { WindowInsets.statusBars.getTop(density).toDp() }

    val imeInsets = WindowInsets.ime
    val imeOpen by remember {
        derivedStateOf { imeInsets.getBottom(density) > 0 }
    }

    // ★ Content top padding = status bar + header row height + gap.
    // Matches old Coral: 108dp total from screen top to first content.
    // (statusBar ~24dp + header 56dp + gap 28dp = ~108dp)
    val insets = WindowInsets(
        top = effTopDp + Dimensions.TopBarHeight + Dimensions.ContentTopGap,
        bottom = effBottomDp + Dimensions.MiniPlayerHeight + Dimensions.BottomStackGap
    )

    val graphicsLayer = rememberGraphicsLayer()
    val glassBackdrop = rememberLayerBackdrop(graphicsLayer = graphicsLayer) {
        drawContent()
    }

    // Smoothstep mask for the soft-edged top frost (Koma Detox style).
    val topMask = remember {
        Array(TOP_MASK_STEPS + 1) { i ->
            val t = i / TOP_MASK_STEPS.toFloat()
            t to Color.Black.copy(alpha = 1f - smoothstep(TOP_MASK_SOLID, 1f, t))
        }
    }

    // Local search state shared with the playlist wheel (LuteaArc).
    var searchOpen by remember { mutableStateOf(false) }
    val searchOpenState = remember { derivedStateOf { searchOpen } }
    var showLibraryMenu by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val searchHistoryOverlay = remember { SearchHistoryOverlayState() }
    val searchSoundOverlay = remember(context) {
        SearchSoundOverlayState(
            initialTypingSoundEnabled = loadTypingSoundEnabled(context),
            initialTypingSoundVolume = loadTypingSoundVolume(context),
        )
    }
    val currentSong by PlaybackConnection.currentSong.collectAsState()
    var searchNavHolding by remember { mutableStateOf(false) }
    LaunchedEffect(activeTab) {
        if (activeTab != LuteaTab.Library) {
            searchOpen = false
            showLibraryMenu = false
        }
        if (activeTab != LuteaTab.Search) searchSoundOverlay.expanded = false
    }
    BackHandler(enabled = searchSoundOverlay.expanded || searchOpen) {
        if (searchSoundOverlay.expanded) searchSoundOverlay.expanded = false
        else searchOpen = false
    }

    val clearAllBottom by animateDpAsState(
        targetValue = effBottomDp + if (currentSong != null && !imeOpen) 120.dp else 56.dp,
        animationSpec = tween(320, easing = FastOutSlowInEasing),
        label = "searchClearAllBottom",
    )
    val searchSoundCardBottom =
        effBottomDp + if (currentSong != null && !imeOpen) 132.dp else 70.dp
    val historyClearVisible = searchHistoryOverlay.simpleClearVisible

    // ★ Notify parent that backdrop is ready
    androidx.compose.runtime.LaunchedEffect(glassBackdrop) {
        onBackdropReady(glassBackdrop)
    }

    CompositionLocalProvider(
        LocalCoralXWindowInsets provides insets,
        LocalGlassBackdrop provides glassBackdrop,
        LocalSearchOpen provides searchOpenState,
        LocalSearchTrigger provides { searchOpen = true },
        LocalSearchHistoryOverlay provides searchHistoryOverlay,
        LocalSearchSoundOverlay provides searchSoundOverlay,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            // Content — fills the WHOLE screen (no padding).
            // Each screen reads LocalCoralXWindowInsets to add its own top/bottom
            // padding via LazyColumn's contentPadding. This way content can scroll
            // UNDER the blur header (which is rendered as a sibling below).
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(glassBackdrop)
            ) {
                content()
            }

            // Header blur (Effect and Search draw their own top bars)
            if (activeTab != LuteaTab.Effect && activeTab != LuteaTab.Search) {
                val useRE = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(Dimensions.TopBlurHeight)
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                            clip = true
                            if (useRE) {
                                // 20dp blur — matches old Coral exactly.
                                renderEffect = BlurEffect(20.dp.toPx(), 20.dp.toPx())
                            }
                        }
                        .drawWithContent {
                            if (useRE) {
                                drawLayer(graphicsLayer)
                            } else {
                                drawContent()
                            }
                            // ★ Soft-edged frost: solid behind the header, then a
                            //   smoothstep feather out to the bottom edge.
                            drawRect(
                                brush = Brush.verticalGradient(*topMask),
                                blendMode = BlendMode.DstIn
                            )
                        }
                ) {
                    if (!useRE) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .drawBackdrop(
                                    backdrop = glassBackdrop,
                                    shape = { RectangleShape },
                                    effects = {
                                        vibrancy()
                                        blur(20f.dp.toPx())
                                    }
                                )
                        )
                    }
                }
            }

            // Library playlist title + search capsule — above the top frost
            // so the header text stays sharp instead of being blurred.
            if (activeTab == LuteaTab.Library) {
                LuteaArcHeader(
                    searchState = librarySearchState,
                    titleFontSize = 37,
                )
            }

            // Header row: profile + title + settings.
            // On the Library tab the playlist wheel draws its own title at
            // top-left, so only the settings/close button floats at the end.
            if (activeTab == LuteaTab.Library) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(end = 12.dp, top = 4.dp)
                        .size(Dimensions.TopBarIconTouchSize)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                if (searchOpen) {
                                    searchOpen = false
                                } else {
                                    showLibraryMenu = true
                                }
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (searchOpen) CoralXIcons.Close else CoralXIcons.Cog,
                        contentDescription = if (searchOpen) "Close search" else "Library menu",
                        tint = Color.White,
                        modifier = Modifier.size(Dimensions.TopBarIconSize)
                    )
                }
            } else if (activeTab != LuteaTab.Effect && activeTab != LuteaTab.Search) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(Dimensions.TopBarHeight)
                        .padding(horizontal = Dimensions.NavBarHorizontalPadding),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(Dimensions.TopBarIconTouchSize)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onProfileClick
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = CoralXIcons.CircleUser,
                            contentDescription = "Profile",
                            tint = Color.White,
                            modifier = Modifier.size(Dimensions.TopBarIconSize)
                        )
                    }
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = Dimensions.TitleFontSize.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CalSansFamily,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(Dimensions.TopBarIconTouchSize)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onSettingsClick
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = CoralXIcons.Cog,
                            contentDescription = "Settings",
                            tint = Color.White,
                            modifier = Modifier.size(Dimensions.TopBarIconSize)
                        )
                    }
                }
            }

            // ★ Mini player — sits 10dp ABOVE the tab capsule (like old Coral).
            // Old Coral math: navBarCenterFromBottom + (capsuleHeight/2) + 10dp gap.
            // Here: the tab capsule Row has bottom padding = effBottomDp.
            //   Tab capsule height = 52dp. So tab capsule TOP is at:
            //     effBottomDp + 52dp (from screen bottom)
            //   Mini player bottom = tab capsule top + 10dp gap
            //     = effBottomDp + 52dp + 10dp
            //   But effBottomDp is already applied inside MiniPlayer via
            //   consistentNavBarPadding, so we subtract it here.
            val miniPlayerGapFromNavBar = 6.dp
            val tabCapsuleHeight = 52.dp
            if (!(activeTab == LuteaTab.Search && imeOpen)) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            bottom = effBottomDp + tabCapsuleHeight + miniPlayerGapFromNavBar
                        )
                ) {
                    miniPlayer()
                }
            }

            // Bottom: Lutea's 4-tab fluid nav capsule (Home, Search, Effect, Library).
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = effBottomDp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                com.rajatxo.coral.ui.components.CountdownLongPress(
                    onLongPressComplete = onNavBarLongPress,
                    shouldTrack = { !searchNavHolding },
                ) {
                    LuteaTabCapsule(
                        tabs = LuteaTab.entries.toList(),
                        activeTab = activeTab,
                        onTabSelected = onTabSelected,
                        backdrop = glassBackdrop,
                        onSearchLongPress = {
                            if (activeTab != LuteaTab.Search) onTabSelected(LuteaTab.Search)
                            searchSoundOverlay.expanded = true
                        },
                        onSearchHoldingChange = { searchNavHolding = it },
                    )
                }
            }

            if (activeTab == LuteaTab.Search) {
                SearchClearAllOverlay(
                    visible = historyClearVisible && !imeOpen,
                    backdrop = glassBackdrop,
                    onClearAll = { searchHistoryOverlay.clearAll() },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = clearAllBottom),
                )
            }

            SearchSoundOverlay(
                state = searchSoundOverlay,
                backdrop = glassBackdrop,
                visible = activeTab == LuteaTab.Search && !imeOpen,
                bottomPadding = searchSoundCardBottom,
            )
        }

        if (showLibraryMenu) {
            AlertDialog(
                onDismissRequest = { showLibraryMenu = false },
                title = {
                    Text(
                        text = "Library",
                        color = Color.White,
                        fontFamily = CalSansFamily,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                text = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        LibraryMenuRow("New playlist") {
                            showLibraryMenu = false
                            onCreatePlaylist()
                        }
                        LibraryMenuRow("Settings") {
                            showLibraryMenu = false
                            onSettingsClick()
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showLibraryMenu = false }) { Text("Close") }
                },
            )
        }
    }
}

@Composable
private fun LibraryMenuRow(
    label: String,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        color = Color.White,
        fontSize = 15.sp,
        fontFamily = CalSansFamily,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(vertical = 12.dp),
    )
}
