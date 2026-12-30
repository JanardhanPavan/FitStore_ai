package com.fitstore.app.core.designsystem

import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/** Counts open sheets so the tab bar can move out of their way. */
@Stable
class OverlayState {
    var open by mutableIntStateOf(0)
}

val LocalOverlayState = staticCompositionLocalOf { OverlayState() }

/** Space the floating tab bar covers at the bottom of a tab screen. */
val TabBarClearance = 96.dp

/** Widest a column of content gets, so tablets and landscape stay readable. */
val ContentMaxWidth = 640.dp

/**
 * Every screen starts here. Content is captured into a backdrop, so the header buttons, the bottom
 * action and any sheet blur what is really behind them.
 */
/** What pulling a tab down does: reads the watch, Health Connect and the rest again. Null turns pulling off. */
val LocalRefresh = staticCompositionLocalOf<(() -> Unit)?> { null }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Pullable(enabled: Boolean, top: Dp, content: @Composable BoxScope.() -> Unit) {
    val refresh = LocalRefresh.current
    if (!enabled || refresh == null) return Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter, content = content)
    var refreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val state = rememberPullToRefreshState()
    PullToRefreshBox(
        refreshing,
        {
            refreshing = true
            refresh()
            // The readings arrive on their own. The spinner shows long enough to see that something happened.
            scope.launch { delay(900); refreshing = false }
        },
        Modifier.fillMaxSize(),
        state = state,
        contentAlignment = Alignment.TopCenter,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = state, isRefreshing = refreshing, modifier = Modifier.align(Alignment.TopCenter).padding(top = top),
                containerColor = Fit.colors.inkRaised, color = Fit.accent,
            )
        },
        content = content,
    )
}

@Composable
fun FitScreen(
    pillar: Pillar,
    title: String,
    onBack: (() -> Unit)? = null,
    tab: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
    bottomAction: (@Composable RowScope.() -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    spacing: Dp = Space.m,
    overlay: @Composable BoxScope.() -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    GlassStage(
        pillar = pillar,
        behind = {
            val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val bottom = nav + when {
                bottomAction != null -> 104.dp
                tab -> TabBarClearance + 12.dp
                else -> 28.dp
            }
            Pullable(tab, status + 72.dp) {
                LazyColumn(
                    Modifier.imePadding().widthIn(max = ContentMaxWidth).fillMaxSize(),
                    state = listState,
                    contentPadding = PaddingValues(Space.gutter, status + 76.dp, Space.gutter, bottom),
                    verticalArrangement = Arrangement.spacedBy(spacing),
                    content = content,
                )
            }
            EdgeFade(Modifier.align(Alignment.TopCenter), status + 104.dp, top = true)
            if (tab || bottomAction != null) EdgeFade(Modifier.align(Alignment.BottomCenter), nav + 110.dp, top = false)
        },
    ) {
        FitHeader(title, onBack, actions, Modifier.align(Alignment.TopCenter))
        if (bottomAction != null) {
            Row(
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = Space.gutter, vertical = Space.l)
                    .widthIn(max = ContentMaxWidth)
                    .fillMaxWidth()
                    .floatingGlass(RoundedCornerShape(36.dp))
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(Space.s),
                verticalAlignment = Alignment.CenterVertically,
                content = bottomAction,
            )
        }
        overlay()
    }
}

/** Two layers: [behind] is what glass can see, [front] holds the glass. */
@Composable
fun GlassStage(
    pillar: Pillar,
    behind: @Composable BoxScope.() -> Unit,
    front: @Composable BoxScope.() -> Unit,
) {
    val backdrop = rememberLayerBackdrop()
    CompositionLocalProvider(LocalPillar provides pillar, LocalContentColor provides Fit.colors.text) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                Ambient()
                behind()
            }
            CompositionLocalProvider(LocalBackdrop provides backdrop) { front() }
        }
    }
}

@Composable
private fun EdgeFade(modifier: Modifier, height: Dp, top: Boolean) {
    val ink = Fit.colors.ink
    val stops = listOf(0f to 1f, 0.34f to 0.88f, 0.58f to 0.58f, 0.80f to 0.20f, 1f to 0f)
        .map { (at, alpha) -> (if (top) at else 1f - at) to ink.copy(alpha = alpha) }
        .sortedBy { it.first }
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .background(Brush.verticalGradient(*stops.toTypedArray())),
    )
}

@Composable
fun FitHeader(
    title: String,
    onBack: (() -> Unit)?,
    actions: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .statusBarsPadding()
            .widthIn(max = ContentMaxWidth)
            .fillMaxWidth()
            .padding(horizontal = if (onBack == null) Space.gutter else 14.dp, vertical = Space.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (onBack != null) GlassIconButton(FitIcons.Back, "Go back", onBack)
        Text(
            title,
            Modifier.weight(1f).semantics { heading() },
            style = if (onBack == null) Fit.type.headlineLarge else Fit.type.titleLarge,
            color = Fit.colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        actions()
    }
}

/** Bottom sheet drawn in the same window, so it can refract the screen under it. */
@Composable
fun BoxScope.GlassSheet(
    visible: Boolean,
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val overlays = LocalOverlayState.current
    if (visible) {
        DisposableEffect(Unit) {
            overlays.open++
            onDispose { overlays.open-- }
        }
        BackHandler(onBack = onDismiss)
    }
    AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Fit.colors.scrim)
                .clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss)
                .clearAndSetSemantics { },
        )
    }
    AnimatedVisibility(
        visible,
        Modifier.align(Alignment.BottomCenter),
        enter = slideInVertically(spring(0.85f, 420f)) { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
    ) {
        var drag by remember { mutableFloatStateOf(0f) }
        val shape = RoundedCornerShape(34.dp)
        Column(
            Modifier
                .graphicsLayer { translationY = drag.coerceAtLeast(0f) }
                .navigationBarsPadding()
                .imePadding()
                .padding(10.dp)
                .widthIn(max = ContentMaxWidth)
                .fillMaxWidth()
                .floatingGlass(shape, solidity = 0.84f)
                .clickable(remember { MutableInteractionSource() }, null) {}
                .semantics { paneTitle = title }
                .padding(horizontal = 20.dp),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragEnd = { if (drag > 90.dp.toPx()) onDismiss() else drag = 0f },
                            onDragCancel = { drag = 0f },
                        ) { _, delta -> drag += delta }
                    }
                    .padding(top = 10.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(38.dp, 4.dp).clip(PillShape).background(Fit.colors.textMuted.copy(alpha = 0.5f)))
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, Modifier.weight(1f).semantics { heading() }, style = Fit.type.headlineSmall, color = Fit.colors.text)
                    GlassIconButton(FitIcons.Close, "Close", onDismiss, size = 44.dp, floating = false)
                }
            }
            Column(
                Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()).padding(top = 4.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(Space.m),
                content = content,
            )
        }
    }
}
