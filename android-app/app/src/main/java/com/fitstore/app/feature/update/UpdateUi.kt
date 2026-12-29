package com.fitstore.app.feature.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import com.fitstore.app.core.data.UpdateRepository
import com.fitstore.app.core.data.UpdateState
import com.fitstore.app.core.data.UpdateStep
import com.fitstore.app.core.designsystem.ButtonKind
import com.fitstore.app.core.designsystem.Chevron
import com.fitstore.app.core.designsystem.Fit
import com.fitstore.app.core.designsystem.FitIcons
import com.fitstore.app.core.designsystem.GlassButton
import com.fitstore.app.core.designsystem.GlassCard
import com.fitstore.app.core.designsystem.GlassChip
import com.fitstore.app.core.designsystem.GlassSheet
import com.fitstore.app.core.designsystem.IconBadge
import com.fitstore.app.core.designsystem.ListRow
import com.fitstore.app.core.designsystem.LoadingDots
import com.fitstore.app.core.designsystem.ProgressLine
import com.fitstore.app.core.designsystem.Space
import com.fitstore.app.core.domain.Releases
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

@HiltViewModel
class UpdateViewModel @Inject constructor(private val repo: UpdateRepository) : ViewModel() {
    val state: StateFlow<UpdateState> = repo.state
    val current = "${repo.current}"
    fun check() = repo.check(byHand = true)
    fun download() = repo.download()
    fun postpone() = repo.postpone()
}

/** Shown on Home when a newer version is out. */
@Composable
fun UpdateCard(s: UpdateState, onOpen: () -> Unit) {
    val update = s.update ?: return
    GlassCard(onClick = onOpen, tint = Fit.accent.copy(alpha = 0.12f)) {
        ListRow(
            "FitStore ${update.version} is out",
            detail = when (s.step) {
                UpdateStep.Downloading -> "Downloading, ${(s.progress * 100).toInt()}%"
                UpdateStep.Ready -> "Ready to install"
                else -> "See what's new and update"
            },
            leading = { IconBadge(FitIcons.Download, Fit.accent) },
            trailing = { if (s.step == UpdateStep.Downloading) LoadingDots(size = 32.dp) else Chevron() },
        )
    }
}

/** The version row in Settings. */
@Composable
fun VersionCard(s: UpdateState, current: String, onCheck: () -> Unit, onOpen: () -> Unit) {
    GlassCard {
        ListRow(
            "Version $current",
            detail = when {
                s.step == UpdateStep.Checking -> "Checking for updates"
                s.update != null -> "FitStore ${s.update.version} is out"
                s.problem != null -> s.problem
                s.checked -> "You have the newest version"
                else -> "Looks for new versions on GitHub when you open the app"
            },
            leading = { IconBadge(FitIcons.Download, Fit.accent, size = 40.dp) },
            trailing = { if (s.step == UpdateStep.Checking) LoadingDots(size = 32.dp) else if (s.update != null) GlassChip("Update", true, onOpen) else GlassChip("Check", false, onCheck) },
        )
    }
}

@Composable
fun BoxScope.UpdateSheet(visible: Boolean, s: UpdateState, onDownload: () -> Unit, onLater: () -> Unit, onClose: () -> Unit) {
    val update = s.update
    val context = LocalContext.current
    GlassSheet(visible && update != null, "FitStore ${update?.version ?: ""}", onClose) {
        if (update == null) return@GlassSheet
        // Long notes scroll on their own, so the buttons stay in view.
        Column(Modifier.fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            Releases.notes(update.notes).forEach { line ->
                when (line.kind) {
                    Releases.NoteKind.Heading -> Text(line.text, Modifier.padding(top = 6.dp), style = Fit.type.titleMedium, color = Fit.colors.text)
                    Releases.NoteKind.Text -> Text(line.text, style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
                    Releases.NoteKind.Bullet -> Row {
                        Text("•", Modifier.padding(end = 10.dp), style = Fit.type.bodyMedium, color = Fit.accent)
                        Text(line.text, style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
                    }
                }
            }
        }
        s.problem?.let { Text(it, style = Fit.type.bodyMedium, color = Fit.colors.danger) }
        when (s.step) {
            UpdateStep.Downloading -> {
                LoadingDots(Modifier.align(Alignment.CenterHorizontally).padding(vertical = Space.s))
                Text("Downloading, ${(s.progress * 100).toInt()}%", style = Fit.type.titleSmall, color = Fit.colors.text)
                ProgressLine(s.progress)
                Text("You can close this and keep using the app.", style = Fit.type.bodySmall, color = Fit.colors.textMuted)
            }
            UpdateStep.Ready -> {
                Text("The first time, Android asks you to allow installs from FitStore.", style = Fit.type.bodySmall, color = Fit.colors.textMuted)
                GlassButton("Install now", { s.file?.let { install(context, it) } }, Modifier.fillMaxWidth())
            }
            else -> {
                val size = if (update.bytes > 0) " (${update.bytes / 1_000_000} MB)" else ""
                GlassButton("Download update$size", onDownload, Modifier.fillMaxWidth(), icon = FitIcons.Download)
                GlassButton("Later", onLater, Modifier.fillMaxWidth(), ButtonKind.Glass)
            }
        }
    }
}

/** Hands the file to Android, which checks that it is signed by the same developer and asks before installing. */
private fun install(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
    val open = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, "application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(open)
    } catch (_: ActivityNotFoundException) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, "https://github.com/${Releases.REPO}/releases".toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
