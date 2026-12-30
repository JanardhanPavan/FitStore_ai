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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.material3.Icon
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.toSize
import androidx.compose.animation.core.spring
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
        overlay = overlay,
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
    }
}

/** How far each open sheet of this screen has opened, from 0 to 1. */
private val LocalStageDepth = staticCompositionLocalOf { mutableStateListOf<Animatable<Float, AnimationVector1D>>() }

/** Three layers: [behind] is what glass can see, [front] holds the glass, [overlay] holds the sheets. */
@Composable
fun GlassStage(
    pillar: Pillar,
    behind: @Composable BoxScope.() -> Unit,
    overlay: @Composable BoxScope.() -> Unit = {},
    front: @Composable BoxScope.() -> Unit,
) {
    val backdrop = rememberLayerBackdrop()
    val depth = remember { mutableStateListOf<Animatable<Float, AnimationVector1D>>() }
    val blurs = LocalGlassTier.current == GlassTier.Refract
    CompositionLocalProvider(LocalPillar provides pillar, LocalContentColor provides Fit.colors.text, LocalStageDepth provides depth) {
        Box(Modifier.fillMaxSize()) {
            // The screen goes out of focus while a sheet is open.
            val focus = Modifier.graphicsLayer {
                val far = depth.maxOfOrNull { it.value }?.coerceIn(0f, 1f) ?: 0f
                val radius = 7.dp.toPx() * far
                renderEffect = if (blurs && radius > 0.5f) BlurEffect(radius, radius, TileMode.Clamp) else null
            }
            // Screen readers stay inside the open sheet.
            Box(Modifier.fillMaxSize().then(focus).then(if (depth.isEmpty()) Modifier else Modifier.clearAndSetSemantics { })) {
                Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                    Ambient()
                    behind()
                }
                CompositionLocalProvider(LocalBackdrop provides backdrop) { front() }
            }
            CompositionLocalProvider(LocalBackdrop provides backdrop) { overlay() }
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

/** A main action that hangs under a sheet as its own drop, such as Done. */
class SheetAction(val label: String, val onClick: () -> Unit)

/**
 * A panel of glass that pours out of whatever was tapped and flows back into it. Once it is open,
 * the close button and the [action] drip off it.
 *
 * @param covered another sheet is open on top, so screen readers skip this one
 */
@Composable
fun BoxScope.GlassSheet(
    visible: Boolean,
    title: String,
    onDismiss: () -> Unit,
    action: SheetAction? = null,
    covered: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val overlays = LocalOverlayState.current
    val taps = LocalTaps.current
    val depth = LocalStageDepth.current
    if (visible) {
        DisposableEffect(Unit) {
            overlays.open++
            onDispose { overlays.open-- }
        }
        BackHandler(onBack = onDismiss)
    }
    var composed by remember { mutableStateOf(visible) }
    val open = remember { Animatable(0f) }
    val drip = remember { Animatable(0f) }
    var origin by remember { mutableStateOf<TapOrigin?>(null) }
    var drag by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(visible) {
        if (visible) {
            if (!composed || open.value == 0f) origin = taps.fresh()
            drag = 0f
            composed = true
            launch { open.animateTo(1f, spring(0.76f, 200f)) }
            delay(260)
            drip.animateTo(1f, spring(0.66f, 170f))
        } else if (composed) {
            launch { drip.animateTo(0f, spring(1f, 380f)) }
            delay(110)
            // Ends as soon as the glass is back in the button. A bounce there would only look like a flicker.
            open.animateTo(0f, spring(0.95f, 230f, 0.004f))
            drip.snapTo(0f)
            composed = false
        }
    }
    // Another sheet on top takes the light, so this one pulls its drops back in.
    LaunchedEffect(covered) {
        if (visible && open.value > 0.5f) drip.animateTo(if (covered) 0f else 1f, spring(if (covered) 1f else 0.66f, 200f))
    }
    if (!composed) return
    DisposableEffect(depth) {
        depth.add(open)
        onDispose { depth.remove(open) }
    }

    var stage by remember { mutableStateOf(Rect.Zero) }
    // Final places of the three parts, inside the stage.
    var panel by remember { mutableStateOf(Rect.Zero) }
    var close by remember { mutableStateOf(Rect.Zero) }
    var done by remember { mutableStateOf(Rect.Zero) }
    val c = Fit.colors
    val accent = Fit.accent
    val density = LocalDensity.current
    val shape = remember(density) {
        with(density) {
            SheetShape(card = 26.dp.toPx(), corner = 34.dp.toPx(), inside = 40.dp.toPx())
        }
    }
    val from = {
        val o = origin?.bounds
        if (o != null) o.translate(-stage.left, -stage.top)
        // Opened by something that was not tapped, so it rises from the bottom edge.
        else Rect(Offset(stage.width / 2 - shape.inside * 2, stage.height - shape.inside / 2), Size(shape.inside * 4, shape.inside))
    }
    val start = origin?.color ?: Color.Transparent
    val glass = c.inkRaised.copy(alpha = 0.80f)
    val ready = panel != Rect.Zero && stage != Rect.Zero
    val box = { mix(from(), panel.translate(0f, drag), open.value) }
    // The drops hang on the panel, so they travel with it instead of staying behind.
    val closeAt = { b: Rect -> Offset(b.right - (panel.right - close.center.x), b.top + mix(shape.inside, close.center.y - panel.top, drip.value)) }
    val doneAt = { b: Rect -> Offset(b.center.x + done.center.x - panel.center.x, b.bottom + mix(-shape.inside, done.center.y - panel.bottom, drip.value)) }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = open.value.coerceIn(0f, 1f) }
            .background(c.scrim)
            .clickable(remember { MutableInteractionSource() }, null, enabled = visible, onClick = onDismiss)
            .clearAndSetSemantics { },
    )
    if (ready) {
        LiquidGlass(
            drops = {
                val p = open.value
                val q = drip.value
                val b = box()
                val f = from()
                buildList {
                    add(Drop(b, mix(cornerOf(f, shape.card), shape.corner, p).coerceAtMost(minOf(b.width, b.height) / 2), mix(start, glass, p * 1.6f)))
                    if (q > 0.03f) {
                        val grow = (q * 2.2f).coerceIn(0f, 1f)
                        fun drop(to: Rect, at: Offset, color: Color) {
                            val size = Size(to.width * mix(0.7f, 1f, q.coerceAtMost(1f)) * grow, to.height * grow)
                            add(Drop(Rect(Offset(at.x - size.width / 2, at.y - size.height / 2), size), size.height / 2, color))
                        }
                        drop(close, closeAt(b), glass)
                        if (action != null && done != Rect.Zero) drop(done, doneAt(b), mix(glass, accent.copy(alpha = 0.96f), q * 1.7f))
                    }
                }
            },
            modifier = Modifier.fillMaxSize(),
            alpha = { ease(open.value, 0f, 0.07f) },
        )
    }
    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { stage = it.boundsInRoot() }
            .then(if (covered) Modifier.clearAndSetSemantics { } else Modifier)
            // Nothing in a sheet that is on its way out can be tapped again.
            .then(if (visible) Modifier else Modifier.pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } } }),
        contentAlignment = BiasAlignment(0f, 0.25f),
    ) {
        Column(
            Modifier
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .widthIn(max = ContentMaxWidth)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(15.dp),
        ) {
            fun dropLook(at: () -> Offset, final: () -> Rect) = Modifier.graphicsLayer {
                alpha = ease(drip.value, 0.35f, 0.75f)
                if (ready) (at() - final().center).let { translationX = it.x; translationY = it.y }
            }
            Box(
                Modifier
                    .align(Alignment.End)
                    .onPlaced { close = it.boundsIn(stage) }
                    .springyClick(enabled = visible, onClick = onDismiss)
                    .size(50.dp)
                    .then(dropLook({ closeAt(box()) }, { close })),
                contentAlignment = Alignment.Center,
            ) { Icon(FitIcons.Close, "Close", Modifier.size(21.dp), tint = c.text) }
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .onPlaced { panel = it.boundsIn(stage) }
                    .graphicsLayer {
                        val b = box()
                        val scale = if (panel.width > 0f) b.width / panel.width else 1f
                        transformOrigin = TransformOrigin(0f, 0f)
                        scaleX = scale
                        scaleY = scale
                        translationX = b.left - panel.left
                        translationY = b.top - panel.top
                        alpha = if (ready) ease(open.value, 0.2f, 0.65f) else 0f
                    }
                    .drawWithContent {
                        val b = box()
                        val scale = if (panel.width > 0f) b.width / panel.width else 1f
                        clipRect(bottom = b.height / scale) { this@drawWithContent.drawContent() }
                    }
                    .clickable(remember { MutableInteractionSource() }, null) {}
                    .semantics { paneTitle = title }
                    .padding(horizontal = 20.dp),
            ) {
                Text(
                    title,
                    Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = { if (drag > 90.dp.toPx()) onDismiss() else drag = 0f },
                                onDragCancel = { drag = 0f },
                            ) { _, delta -> drag = (drag + delta).coerceAtLeast(0f) }
                        }
                        .padding(top = 20.dp, bottom = 10.dp)
                        .semantics { heading() },
                    style = Fit.type.headlineSmall, color = c.text,
                )
                Column(
                    Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()).padding(top = 2.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(Space.m),
                    content = content,
                )
            }
            if (action != null) {
                Box(
                    Modifier
                        .onPlaced { done = it.boundsIn(stage) }
                        .springyClick(enabled = visible, onClick = action.onClick)
                        .size(220.dp, 54.dp)
                        .then(dropLook({ doneAt(box()) }, { done })),
                    contentAlignment = Alignment.Center,
                ) { Text(action.label, style = Fit.type.labelLarge, color = c.onAccent) }
            }
        }
    }
}

private class SheetShape(val card: Float, val corner: Float, val inside: Float)

/** Place inside the stage, before any drawing effect of its own. */
private fun LayoutCoordinates.boundsIn(stage: Rect) = Rect(positionInRoot() - stage.topLeft, size.toSize())
