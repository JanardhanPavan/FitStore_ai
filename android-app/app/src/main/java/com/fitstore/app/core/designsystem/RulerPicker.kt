package com.fitstore.app.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * A ruler you swipe sideways to pick a number. It moves sideways so that scrolling the page past it
 * never changes a value by accident. Marks with a [label] are drawn taller.
 */
@Composable
fun RulerPicker(
    value: Int,
    range: IntRange,
    what: String,
    spoken: (Int) -> String,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    spacing: Dp = 12.dp,
    label: (Int) -> String?,
) {
    val state = rememberLazyListState((value - range.first).coerceIn(0, range.last - range.first))
    val half = with(LocalDensity.current) { spacing.toPx() / 2 }
    val centered by remember(range, half) {
        derivedStateOf { (range.first + state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > half) 1 else 0).coerceIn(range) }
    }
    val current by rememberUpdatedState(value)
    val change by rememberUpdatedState(onChange)
    val haptics = LocalHapticFeedback.current

    // Only a finger moves the value. Opening the screen, or switching units, never does.
    LaunchedEffect(state, range) {
        snapshotFlow { centered to state.isScrollInProgress }.collect { (at, moving) ->
            if (moving && at != current) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                change(at)
            }
        }
    }
    LaunchedEffect(value) {
        if (!state.isScrollInProgress && centered != value) state.scrollToItem((value - range.first).coerceIn(0, range.last - range.first))
    }

    val c = Fit.colors
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(58.dp)
            // A stop of its own for screen readers. Inside a sheet it would otherwise melt into the sheet.
            .semantics(mergeDescendants = true) {}
            .clearAndSetSemantics {
                contentDescription = what
                stateDescription = spoken(value)
                progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), range.first.toFloat()..range.last.toFloat(), range.last - range.first - 1)
                setProgress { target -> change(target.roundToInt().coerceIn(range)); true }
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        val edge = (maxWidth - spacing) / 2
        LazyRow(
            Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(Brush.horizontalGradient(0f to Color.Transparent, 0.22f to Color.Black, 0.78f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
                },
            state = state,
            contentPadding = PaddingValues(horizontal = edge),
            flingBehavior = rememberSnapFlingBehavior(state, SnapPosition.Start),
        ) {
            items(range.last - range.first + 1, key = { range.first + it }) { i ->
                val number = range.first + i
                val text = label(number)
                Column(Modifier.width(spacing).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.height(30.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(2.dp, if (text != null) 24.dp else 13.dp).clip(PillShape).background(c.textMuted.copy(alpha = if (text != null) 0.9f else 0.45f)))
                    }
                    if (text != null) {
                        Text(text, Modifier.wrapContentWidth(unbounded = true), style = Fit.type.labelMedium, color = if (number == centered) c.text else c.textMuted, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
        Box(Modifier.size(4.dp, 32.dp).clip(PillShape).background(Fit.accent))
    }
}
