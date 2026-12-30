package com.fitstore.app.feature.run

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.fitstore.app.core.designsystem.Fit
import com.fitstore.app.core.designsystem.FitIcons
import com.fitstore.app.core.designsystem.FitScreen
import com.fitstore.app.core.designsystem.GlassButton
import com.fitstore.app.core.designsystem.GlassChip
import com.fitstore.app.core.designsystem.Loading
import com.fitstore.app.core.designsystem.MessageState
import com.fitstore.app.core.designsystem.Pillar
import com.fitstore.app.core.designsystem.SectionHeader
import com.fitstore.app.core.designsystem.Space
import com.fitstore.app.navigation.Navigator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Turns a finished run into a story picture, the way running apps do: the person picks a photo or a plain background,
 * which numbers to show and how to lay them out, then shares it straight to Instagram, WhatsApp or anywhere else.
 */
@Composable
fun RunShareScreen(go: Navigator, vm: RunSummaryViewModel = hiltViewModel()) {
    val run = vm.run
    val context = LocalContext.current
    var stats by rememberSaveable { mutableStateOf(listOf(RunStat.Distance, RunStat.Pace, RunStat.Time)) }
    var layout by rememberSaveable { mutableStateOf(CardLayout.Stacked) }
    var background by rememberSaveable { mutableStateOf(CardBackground.Dark) }
    var photoUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val photo by produceState<Bitmap?>(null, photoUri) { value = photoUri?.let { withContext(Dispatchers.IO) { RunCard.loadPhoto(context, it) } } }
    // The photo picker needs no permission and shows only the pictures the person chooses.
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) { photoUri = uri; background = CardBackground.Photo } }
    val card by produceState<Bitmap?>(null, run, stats, layout, background, photo) {
        value = run?.let { r -> withContext(Dispatchers.Default) { RunCard.draw(context, r, stats, layout, background, photo) } }
    }
    fun share() {
        val picture = card ?: return
        val uri = RunCard.forSharing(context, picture)
        val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runCatching { context.startActivity(Intent.createChooser(send, "Share your run")) }
    }
    FitScreen(
        Pillar.Run, "Share your ${run?.sport?.verb ?: "run"}", onBack = go::back,
        bottomAction = { if (run != null) GlassButton("Share", ::share, Modifier.weight(1f), icon = FitIcons.Share) },
    ) {
        if (run == null) {
            item { MessageState(FitIcons.Route, "Run not found", "It may have been removed.") }
            return@FitScreen
        }
        item(key = "preview") {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.widthIn(max = 300.dp).fillMaxWidth().aspectRatio(RunCard.WIDTH / RunCard.HEIGHT.toFloat()).clip(RoundedCornerShape(22.dp))
                        // Grey behind a see-through picture, so the white numbers still show here.
                        .background(if (background == CardBackground.Clear) Color(0xFF6B7288) else Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    card?.let { Image(it.asImageBitmap(), "Preview of your run picture", Modifier.fillMaxWidth()) } ?: Loading("Drawing your run")
                }
            }
        }
        item(key = "bg-title") { SectionHeader("Background") }
        item(key = "bg") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                GlassChip(if (photoUri == null) "Pick a photo" else "My photo", background == CardBackground.Photo, {
                    if (photoUri == null || background == CardBackground.Photo) pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) else background = CardBackground.Photo
                }, icon = FitIcons.Camera)
                GlassChip(CardBackground.Dark.label, background == CardBackground.Dark, { background = CardBackground.Dark })
                GlassChip(CardBackground.Clear.label, background == CardBackground.Clear, { background = CardBackground.Clear })
            }
        }
        if (background == CardBackground.Clear) item(key = "clear-note") {
            Text("A see-through picture works as a sticker: add it on top of your own photo in an Instagram story.", style = Fit.type.bodySmall, color = Fit.colors.textMuted)
        }
        item(key = "stats-title") { SectionHeader("Show") }
        item(key = "stats") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                RunStat.entries.filter { RunCard.value(run, it) != null }.forEach { s ->
                    GlassChip(RunCard.label(run, s), s in stats, {
                        // Kept in the same order as the chips, and at least one number stays on.
                        stats = if (s in stats) (stats - s).ifEmpty { stats } else RunStat.entries.filter { it in stats || it == s }
                    })
                }
            }
        }
        item(key = "layout-title") { SectionHeader("Layout") }
        item(key = "layout") {
            FlowRow(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                CardLayout.entries.forEach { l -> GlassChip(l.label, l == layout, { layout = l }) }
            }
        }
    }
}
