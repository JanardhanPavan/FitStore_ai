package com.fitstore.app.feature.coach

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.fitstore.app.core.designsystem.Loading
import com.fitstore.app.core.domain.BodyGate
import com.fitstore.app.core.domain.Joint
import com.fitstore.app.core.domain.JointPoint
import com.fitstore.app.core.domain.PersonBox
import com.fitstore.app.core.domain.PoseFrame
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

private val Landmarks = mapOf(
    PoseLandmark.NOSE to Joint.Head,
    PoseLandmark.LEFT_SHOULDER to Joint.ShoulderL, PoseLandmark.RIGHT_SHOULDER to Joint.ShoulderR,
    PoseLandmark.LEFT_ELBOW to Joint.ElbowL, PoseLandmark.RIGHT_ELBOW to Joint.ElbowR,
    PoseLandmark.LEFT_WRIST to Joint.WristL, PoseLandmark.RIGHT_WRIST to Joint.WristR,
    PoseLandmark.LEFT_HIP to Joint.HipL, PoseLandmark.RIGHT_HIP to Joint.HipR,
    PoseLandmark.LEFT_KNEE to Joint.KneeL, PoseLandmark.RIGHT_KNEE to Joint.KneeR,
    PoseLandmark.LEFT_ANKLE to Joint.AnkleL, PoseLandmark.RIGHT_ANKLE to Joint.AnkleR,
)

private fun Pose.toFrame(width: Int, height: Int): PoseFrame? {
    if (allPoseLandmarks.isEmpty()) return null
    val scale = 1f / height
    return PoseFrame(
        allPoseLandmarks.mapNotNull { mark ->
            Landmarks[mark.landmarkType]?.let { it to JointPoint(mark.position.x * scale, mark.position.y * scale, mark.inFrameLikelihood) }
        }.toMap(),
        aspect = width * scale,
    )
}

/** Time between two looks for people. The joints are read far more often. */
private const val LOOK_EVERY_MS = 300L

/**
 * Shows the camera and reports joint positions, or null while no person is in view. Each picture is read on the phone and dropped at
 * once. Nothing is recorded or sent.
 */
@Composable
fun PoseCamera(front: Boolean, onPose: (PoseFrame?, Long) -> Unit, onError: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val report by rememberUpdatedState(onPose)
    val fail by rememberUpdatedState(onError)
    val view = remember {
        PreviewView(context).apply {
            // TextureView, so the glass on top can sample the picture.
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(front, owner) {
        val worker = Executors.newSingleThreadExecutor()
        val main = Handler(Looper.getMainLooper())
        val detector = PoseDetection.getClient(PoseDetectorOptions.Builder().setDetectorMode(PoseDetectorOptions.STREAM_MODE).build())
        val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
        var active = true
        val gate = BodyGate()
        // These three are only touched on the worker thread.
        var finder: PersonFinder? = null
        var finderBroken = false
        var lookedAt = Long.MIN_VALUE / 2
        // Null means this phone can't run the check, and the gate then relies on the joints alone.
        val people = AtomicReference<List<PersonBox>?>(emptyList())
        fun look(picture: Bitmap, turn: Int) {
            runCatching { (finder ?: PersonFinder(context).also { finder = it }).find(picture, turn) }
                .onSuccess { people.set(it) }
                .onFailure {
                    Log.w("PoseCamera", "Person check is off", it)
                    finderBroken = true
                    people.set(null)
                }
        }
        analysis.setAnalyzer(worker) { proxy ->
            val takenAt = proxy.imageInfo.timestamp / 1_000_000
            val turn = proxy.imageInfo.rotationDegrees
            // Copied first, because the picture is gone once the joints are read.
            val copy = if (!finderBroken && takenAt - lookedAt >= LOOK_EVERY_MS) runCatching { proxy.toBitmap() }.getOrNull() else null
            read(proxy, { image -> detector.process(image) }) { pose, w, h ->
                main.post { if (active) report(gate.check(pose?.toFrame(w, h), people.get(), takenAt), takenAt) }
            }
            if (copy != null) {
                lookedAt = takenAt
                look(copy, turn)
            }
        }
        val future = ProcessCameraProvider.getInstance(context)
        val preview = Preview.Builder().build().also { it.surfaceProvider = view.surfaceProvider }
        future.addListener({
            if (!active) return@addListener
            runCatching {
                val provider = future.get()
                val wanted = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                val selector = if (provider.hasCamera(wanted)) wanted else provider.availableCameraInfos.first().cameraSelector
                provider.bindToLifecycle(owner, selector, preview, analysis)
            }.onFailure { fail() }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            active = false
            if (future.isDone) runCatching { future.get().unbind(preview, analysis) }
            analysis.clearAnalyzer()
            detector.close()
            worker.execute { finder?.close() }
            worker.shutdown()
        }
    }
    // The picture takes a moment to start, and again after switching cameras.
    var streaming by remember { mutableStateOf(false) }
    DisposableEffect(owner) {
        val watch = Observer<PreviewView.StreamState> { streaming = it == PreviewView.StreamState.STREAMING }
        view.previewStreamState.observe(owner, watch)
        onDispose { view.previewStreamState.removeObserver(watch) }
    }
    Box(modifier) {
        AndroidView({ view }, Modifier.fillMaxSize())
        if (!streaming) Loading("Starting the camera", Modifier.align(Alignment.Center))
    }
}

@OptIn(ExperimentalGetImage::class)
private fun read(proxy: ImageProxy, detect: (InputImage) -> Task<Pose>, onDone: (Pose?, Int, Int) -> Unit) {
    val media = proxy.image
    if (media == null) {
        proxy.close()
        return
    }
    val turn = proxy.imageInfo.rotationDegrees
    val sideways = turn == 90 || turn == 270
    val w = if (sideways) proxy.height else proxy.width
    val h = if (sideways) proxy.width else proxy.height
    detect(InputImage.fromMediaImage(media, turn)).addOnCompleteListener { task ->
        onDone(if (task.isSuccessful) task.result else null, w, h)
        proxy.close()
    }
}
