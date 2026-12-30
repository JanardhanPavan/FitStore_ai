package com.fitstore.app.core.designsystem

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.fitstore.app.core.domain.Camera
import com.fitstore.app.core.domain.OpenMaps
import com.fitstore.app.core.domain.cameraFor
import com.fitstore.app.core.domain.project
import com.fitstore.app.core.domain.unproject
import com.fitstore.app.core.model.Fix
import com.fitstore.app.core.model.GeoPoint
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory as P
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource

/** A labelled pin, such as A for the start, B for the destination, or a friend's initials. */
@Immutable
data class MapPin(val at: GeoPoint, val label: String, val color: Color)

/** What the map should show. A new value moves the map there; the same value leaves it where the person dragged it. */
@Immutable
data class MapFocus(val points: List<GeoPoint>, val closest: Double = 16.0, val request: Int = 0)

private val MeBlue = Color(0xFF2E7BFF)

/** False on the few devices the map engine has no code for. They get a plain drawing of the route. */
private val engineReady: Boolean by lazy {
    try {
        System.loadLibrary("maplibre")
        true
    } catch (e: LinkageError) {
        Log.w("FitMap", "No map engine here", e)
        false
    }
}

/**
 * The real map: OpenStreetMap streets, a route, the way already run, pins and the blue dot. [covered] is how much of the
 * top and bottom sits under panels.
 */
@Composable
fun FitMap(
    description: String,
    focus: MapFocus?,
    modifier: Modifier = Modifier,
    route: List<GeoPoint> = emptyList(),
    track: List<GeoPoint> = emptyList(),
    pins: List<MapPin> = emptyList(),
    me: Fix? = null,
    covered: Pair<Dp, Dp> = 0.dp to 0.dp,
    gestures: Boolean = true,
    onMoved: () -> Unit = {},
    onTap: ((GeoPoint) -> Unit)? = null,
) {
    BoxWithConstraints(modifier.fillMaxSize().semantics { contentDescription = description }) {
        val w = maxWidth.value
        val h = maxHeight.value
        val camera = remember(focus, w, h, covered) { focus?.let { cameraFor(it.points, w, h, covered.first.value, covered.second.value, closest = it.closest) } }
        if (engineReady) {
            StreetMap(camera, route, track, pins, me, gestures, onMoved, onTap, covered.first)
        } else {
            RouteDrawing(camera, route, track, pins, me, Modifier.fillMaxSize().pointerInput(camera, onTap) {
                detectTapGestures { if (camera != null && onTap != null) onTap(camera.unproject(it.x / density, it.y / density, w, h)) }
            })
        }
    }
}

/** Sizes and colors of what FitStore draws on the map, for either way of drawing it. */
private class MapLook(val dark: Boolean, val accent: Color, val casing: Color, val land: Color)

@Composable
private fun look(): MapLook = MapLook(Fit.colors.isDark, Fit.accent, if (Fit.colors.isDark) Color(0xFF0A0C13) else Color.White, if (Fit.colors.isDark) Color(0xFF1B2232) else Color(0xFFF8F4F0))

@Composable
private fun StreetMap(
    camera: Camera?, route: List<GeoPoint>, track: List<GeoPoint>, pins: List<MapPin>, me: Fix?,
    gestures: Boolean, onMoved: () -> Unit, onTap: ((GeoPoint) -> Unit)?, top: Dp,
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val density = LocalDensity.current.density
    val look = look()
    val tapped by rememberUpdatedState(onTap)
    val moved by rememberUpdatedState(onMoved)
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    var failed by remember { mutableStateOf(false) }
    var attempt by remember { mutableStateOf(0) }
    val view = remember {
        MapLibre.getInstance(context)
        MapView(
            context,
            MapLibreMapOptions.createFromAttributes(context)
                // TextureView, so the glass on top can sample the map.
                .textureMode(true)
                .foregroundLoadColor(look.land.toArgb())
                // The credits are written next to the map, see MapCredits.
                .attributionEnabled(false).logoEnabled(false).compassEnabled(false)
                .rotateGesturesEnabled(false).tiltGesturesEnabled(false)
                .scrollGesturesEnabled(gestures).zoomGesturesEnabled(gestures).doubleTapGesturesEnabled(gestures).quickZoomGesturesEnabled(gestures)
                .camera(camera?.position() ?: CameraPosition.Builder().target(LatLng(20.6, 78.9)).zoom(3.4).build()),
        ).apply {
            onCreate(null)
            addOnDidFailLoadingMapListener { failed = true }
            getMapAsync { ready ->
                ready.addOnMapClickListener { at -> tapped?.invoke(GeoPoint(at.latitude, at.longitude)); tapped != null }
                ready.addOnCameraMoveStartedListener { reason -> if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) moved() }
                map = ready
            }
        }
    }

    DisposableEffect(owner, view) {
        // Kept by hand, because the map must see every step in order, also when it leaves the screen early.
        var level = 0
        fun up(to: Int) { if (level < 1 && to >= 1) { view.onStart(); level = 1 }; if (level < 2 && to >= 2) { view.onResume(); level = 2 } }
        fun down(to: Int) { if (level > 1 && to <= 1) { view.onPause(); level = 1 }; if (level > 0 && to <= 0) { view.onStop(); level = 0 } }
        val watcher = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> up(1)
                Lifecycle.Event.ON_RESUME -> up(2)
                Lifecycle.Event.ON_PAUSE -> down(1)
                Lifecycle.Event.ON_STOP -> down(0)
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(watcher)
        onDispose {
            owner.lifecycle.removeObserver(watcher)
            down(0)
            map = null
            style = null
            view.onDestroy()
        }
    }

    LaunchedEffect(map, look.dark, attempt) {
        failed = false
        map?.setStyle(if (look.dark) OpenMaps.DARK_STYLE else OpenMaps.LIGHT_STYLE) { fresh ->
            failed = false
            fresh.addFitLayers(look)
            style = fresh
        }
    }
    LaunchedEffect(style, route) { style?.fill(ROUTE, line(route)) }
    LaunchedEffect(style, track) { style?.fill(TRACK, line(track)) }
    LaunchedEffect(style, me?.at) { style?.fill(ME, if (me == null) EMPTY else """{"type":"Point","coordinates":[${me.at.lon},${me.at.lat}]}""") }
    LaunchedEffect(style, pins) {
        val s = style ?: return@LaunchedEffect
        pins.forEach { s.addImage(it.image, pinBitmap(it, density)) }
        s.fill(PINS, pins.joinToString(",", """{"type":"FeatureCollection","features":[""", "]}") {
            """{"type":"Feature","properties":{"image":"${it.image}","color":"${hex(it.color)}"},"geometry":{"type":"Point","coordinates":[${it.at.lon},${it.at.lat}]}}"""
        })
    }
    var placed by remember { mutableStateOf(camera != null) }
    LaunchedEffect(map, camera) {
        val m = map ?: return@LaunchedEffect
        val target = camera ?: return@LaunchedEffect
        val update = CameraUpdateFactory.newCameraPosition(target.position())
        if (placed) m.easeCamera(update, 700) else m.moveCamera(update)
        placed = true
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView({ view }, Modifier.fillMaxSize())
        if (failed) {
            Text(
                "The map needs internet. Tap to try again.",
                Modifier.align(Alignment.TopCenter).padding(top = top + 12.dp).clip(PillShape).background(Fit.colors.inkRaised).clickable { attempt++ }.padding(horizontal = 16.dp, vertical = 14.dp),
                style = Fit.type.labelMedium, color = Fit.colors.text,
            )
        }
    }
}

private fun Camera.position(): CameraPosition = CameraPosition.Builder().target(LatLng(center.lat, center.lon)).zoom(zoom).build()

private const val ROUTE = "fitstore-route"
private const val TRACK = "fitstore-track"
private const val PINS = "fitstore-pins"
private const val ME = "fitstore-me"
private const val EMPTY = """{"type":"FeatureCollection","features":[]}"""

private val MapPin.image get() = "fitstore-pin-$label-${color.toArgb()}"

private fun hex(c: Color) = String.format("#%06X", c.toArgb() and 0xFFFFFF)

private fun line(path: List<GeoPoint>) =
    if (path.size < 2) EMPTY else path.joinToString(",", """{"type":"LineString","coordinates":[""", "]}") { "[${it.lon},${it.lat}]" }

private fun Style.fill(source: String, json: String) {
    // A style that was just replaced throws when touched. The new one gets the same data right after.
    if (isFullyLoaded) getSourceAs<GeoJsonSource>(source)?.setGeoJson(json)
}

private fun Style.addFitLayers(look: MapLook) {
    for (id in listOf(ROUTE, TRACK, ME, PINS)) addSource(GeoJsonSource(id))
    fun stroke(id: String, source: String, color: Color, width: Float, alpha: Float) = addLayer(
        LineLayer(id, source).withProperties(P.lineColor(color.toArgb()), P.lineWidth(width), P.lineOpacity(alpha), P.lineCap(Property.LINE_CAP_ROUND), P.lineJoin(Property.LINE_JOIN_ROUND)),
    )
    stroke("$ROUTE-edge", ROUTE, look.casing, 10f, 0.8f)
    stroke("$ROUTE-line", ROUTE, look.accent, 5f, 0.6f)
    stroke("$TRACK-edge", TRACK, look.casing, 10f, 0.9f)
    stroke("$TRACK-line", TRACK, look.accent, 6f, 1f)
    addLayer(CircleLayer("$ME-glow", ME).withProperties(P.circleRadius(20f), P.circleColor(MeBlue.toArgb()), P.circleOpacity(0.22f)))
    addLayer(CircleLayer("$ME-dot", ME).withProperties(P.circleRadius(7f), P.circleColor(MeBlue.toArgb()), P.circleStrokeColor(Color.White.toArgb()), P.circleStrokeWidth(2.5f)))
    // The head of each pin as a plain circle under the picture, so a pin still shows where a phone can't draw pictures on the map.
    addLayer(CircleLayer("$PINS-head", PINS).withProperties(P.circleRadius(13.5f), P.circleColor(Expression.get("color")), P.circleStrokeColor(Color.White.toArgb()), P.circleStrokeWidth(2.5f), P.circleTranslate(arrayOf(0f, -27f))))
    addLayer(SymbolLayer("$PINS-pin", PINS).withProperties(P.iconImage(Expression.get("image")), P.iconAnchor(Property.ICON_ANCHOR_BOTTOM), P.iconAllowOverlap(true), P.iconIgnorePlacement(true)))
}

/** A drop shaped pin, 34 by 44 dp, with its point at the bottom. */
private fun pinBitmap(pin: MapPin, density: Float): Bitmap {
    val bitmap = Bitmap.createBitmap((34 * density).toInt(), (44 * density).toInt(), Bitmap.Config.ARGB_8888)
    bitmap.density = (density * 160).toInt()
    val canvas = android.graphics.Canvas(bitmap)
    canvas.scale(density, density)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    fun drop(inset: Float, color: Int) {
        paint.color = color
        canvas.drawPath(android.graphics.Path().apply {
            addCircle(17f, 17f, 16f - inset, android.graphics.Path.Direction.CW)
            moveTo(6f + inset, 27f - inset)
            lineTo(17f, 43f - inset * 1.6f)
            lineTo(28f - inset, 27f - inset)
            close()
        }, paint)
    }
    drop(0f, android.graphics.Color.WHITE)
    drop(2.5f, pin.color.toArgb())
    paint.color = 0xFF14110F.toInt()
    paint.textAlign = Paint.Align.CENTER
    paint.typeface = Typeface.DEFAULT_BOLD
    paint.textSize = if (pin.label.length > 1) 12f else 16f
    canvas.drawText(pin.label, 17f, 17f - (paint.ascent() + paint.descent()) / 2, paint)
    return bitmap
}

/** The same lines and pins without streets. */
@Composable
private fun RouteDrawing(camera: Camera?, route: List<GeoPoint>, track: List<GeoPoint>, pins: List<MapPin>, me: Fix?, modifier: Modifier) {
    val look = look()
    val measurer = rememberTextMeasurer()
    val label = Fit.type.labelMedium.copy(color = Color(0xFF14110F))
    Canvas(modifier.background(look.land)) {
        if (camera == null) return@Canvas
        fun at(p: GeoPoint) = camera.project(p, size.width / density, size.height / density).let { (x, y) -> Offset(x * density, y * density) }
        path(route.map(::at), look, if (track.isEmpty()) 1f else 0.5f)
        path(track.map(::at), look, 1f)
        me?.let {
            drawCircle(MeBlue.copy(alpha = 0.22f), 20.dp.toPx(), at(it.at))
            drawCircle(Color.White, 9.5.dp.toPx(), at(it.at))
            drawCircle(MeBlue, 7.dp.toPx(), at(it.at))
        }
        pins.forEach { pin ->
            val tip = at(pin.at)
            val middle = tip - Offset(0f, 26.dp.toPx())
            drawLine(Color.White, tip, middle, 3.dp.toPx())
            drawCircle(Color.White, 16.dp.toPx(), middle)
            drawCircle(pin.color, 13.5.dp.toPx(), middle)
            val text = measurer.measure(pin.label, label)
            drawText(text, topLeft = middle - Offset(text.size.width / 2f, text.size.height / 2f))
        }
    }
}

private fun DrawScope.path(points: List<Offset>, look: MapLook, alpha: Float, width: Dp = 6.dp) {
    if (points.size < 2) return
    val path = Path().apply { moveTo(points[0].x, points[0].y); points.drop(1).forEach { lineTo(it.x, it.y) } }
    drawPath(path, look.casing.copy(alpha = 0.8f * alpha), style = Stroke((width + 4.dp).toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, look.accent.copy(alpha = alpha), style = Stroke(width.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** The shape of a route, small enough for a list. */
@Composable
fun RouteShape(path: List<GeoPoint>, modifier: Modifier = Modifier) {
    val look = look()
    Canvas(modifier.fillMaxSize().clearAndSetSemantics { }) {
        val w = size.width / density
        val h = size.height / density
        val camera = cameraFor(path, w, h, side = 12f, closest = 18.0) ?: return@Canvas
        path(path.map { p -> camera.project(p, w, h).let { (x, y) -> Offset(x * density, y * density) } }, look, 1f, 3.dp)
    }
}

/** The credits the map's makers ask for, with a way to report a mistake on the map. */
@Composable
fun MapCredits(modifier: Modifier = Modifier) {
    val uri = LocalUriHandler.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "© OpenMapTiles © OpenStreetMap", Modifier.weight(1f, fill = false).clickable { runCatching { uri.openUri("https://www.openstreetmap.org/copyright") } }.padding(vertical = 6.dp),
            style = Fit.type.labelSmall, color = Fit.colors.textMuted, maxLines = 1,
        )
        Text("Fix the map", Modifier.clickable { runCatching { uri.openUri("https://www.openstreetmap.org/fixthemap") } }.padding(vertical = 6.dp), style = Fit.type.labelSmall, color = Fit.accent, maxLines = 1)
    }
}
