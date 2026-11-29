package com.lectoscan.ui.camera

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.google.android.gms.tasks.Tasks
import com.lectoscan.data.PageSide
import com.lectoscan.data.ScanMode
import com.lectoscan.di.AppContainer
import com.lectoscan.scan.ImageProcessor
import com.lectoscan.scan.OcrResult
import com.lectoscan.scan.QualityChecker
import com.lectoscan.scan.QualityReport
import com.lectoscan.scan.SpreadDetector
import com.lectoscan.scan.TextBlockModel
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ScanState { SEARCHING, CAPTURING, SAVED, QUALITY_LOW, ERROR }

private data class FrameSignal(val result: OcrResult?, val blur: Double)

private data class PageDraft(
    val side: PageSide,
    val bitmap: Bitmap,
    val result: OcrResult,
    val blur: Double,
    val quality: QualityReport,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraScanScreen(
    container: AppContainer,
    sessionId: String,
    navController: NavController,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var session by remember { mutableStateOf<com.lectoscan.data.ScanSession?>(null) }
    LaunchedEffect(sessionId) {
        session = container.repository.getSession(sessionId)
    }

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
    }
    LaunchedEffect(Unit) {
        if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    var scanState by remember { mutableStateOf(ScanState.SEARCHING) }
    var statusMessage by remember { mutableStateOf("") }
    var pageCount by remember { mutableStateOf(0) }
    var detectedChars by remember { mutableStateOf(0) }
    var pendingDrafts by remember { mutableStateOf<List<PageDraft>?>(null) }
    var showFinishDialog by remember { mutableStateOf(false) }

    val frameSignal = remember { MutableStateFlow<FrameSignal?>(null) }
    val executor = remember { Executors.newSingleThreadExecutor() }
    val previewView = remember { PreviewView(context) }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    var lastAnalysisMs by remember { mutableStateOf(0L) }
    val imageAnalysis = remember {
        ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
            .apply {
                setAnalyzer(executor) { proxy ->
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastAnalysisMs >= 350) {
                        lastAnalysisMs = now
                        try {
                            val raw = proxy.toBitmap()
                            val rotated = rotate(raw, proxy.imageInfo.rotationDegrees)
                            if (rotated !== raw) raw.recycle()
                            val small = ImageProcessor.downscale(rotated, 640)
                            if (small !== rotated) rotated.recycle()
                            val blur = ImageProcessor.blurScore(small)
                            val result = try {
                                val task = container.ocrEngine.recognizeTask(small)
                                val text = Tasks.await(task, 3, TimeUnit.SECONDS)
                                OcrResult(
                                    text.text,
                                    runCatching {
                                        text.textBlocks.map { b ->
                                            TextBlockModel(
                                                b.boundingBox ?: android.graphics.Rect(),
                                                b.text,
                                                b.lines.map { l ->
                                                    com.lectoscan.scan.LineModel(
                                                        l.boundingBox ?: android.graphics.Rect(),
                                                        l.text
                                                    )
                                                }
                                            )
                                        }
                                    }.getOrElse { emptyList() },
                                    text.text.length
                                )
                            } catch (e: Exception) {
                                null
                            }
                            frameSignal.value = FrameSignal(result, blur)
                        } catch (e: Exception) {
                            // trame ignorée
                        } finally {
                            proxy.close()
                        }
                    } else {
                        proxy.close()
                    }
                }
            }
    }

    LaunchedEffect(hasPermission) {
        if (!hasPermission) return@LaunchedEffect
        val provider = ProcessCameraProvider.getInstance(context).get()
        val preview = Preview.Builder().build().also {
            it.setSurfaceProvider(previewView.surfaceProvider)
        }
        val display = (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay
        imageCapture.targetRotation = display.rotation
        provider.unbindAll()
        provider.bindToLifecycle(
            lifecycleOwner,
            CameraSelector.DEFAULT_BACK_CAMERA,
            preview,
            imageCapture,
            imageAnalysis
        )
        pageCount = container.repository.pageCount(sessionId)
    }

    DisposableEffect(Unit) {
        onDispose { executor.shutdown() }
    }

    suspend fun saveDrafts(drafts: List<PageDraft>) {
        scanState = ScanState.CAPTURING
        statusMessage = "Enregistrement…"
        withContext(Dispatchers.IO) {
            drafts.forEach { draft ->
                container.repository.savePage(
                    sessionId = sessionId,
                    side = draft.side,
                    bitmap = draft.bitmap,
                    text = draft.result.text,
                    blocksJson = TextBlockModel.listToJson(draft.result.blocks),
                    charCount = draft.result.charCount,
                    blurScore = draft.blur,
                    qualityOk = draft.quality.ok
                )
            }
            pageCount = container.repository.pageCount(sessionId)
        }
        val label = if (drafts.size == 2) "Double page" else "Page"
        statusMessage = "✓ $label enregistrée ($pageCount au total) — vous pouvez tourner la page"
        scanState = ScanState.SAVED
        delay(1800)
        if (scanState == ScanState.SAVED) {
            scanState = ScanState.SEARCHING
            statusMessage = ""
        }
    }

    suspend fun captureOnce() {
        if (scanState == ScanState.CAPTURING) return
        scanState = ScanState.CAPTURING
        statusMessage = "Capture…"
        val latch = CompletableDeferred<ImageProxy?>()
        imageCapture.takePicture(
            executor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    scope.launch { latch.complete(image) }
                }

                override fun onError(exception: ImageCaptureException) {
                    scope.launch { latch.complete(null) }
                }
            }
        )
        val proxy = latch.await()
        if (proxy == null) {
            scanState = ScanState.ERROR
            statusMessage = "Échec de la capture, réessayez"
            return
        }
        val raw = proxy.toBitmap()
        proxy.close()

        val drafts = withContext(Dispatchers.Default) {
            val enhanced = ImageProcessor.enhanceForOcr(raw)
            val cropped = ImageProcessor.autoCrop(enhanced)
            val blur = ImageProcessor.blurScore(cropped)
            val result = container.ocrEngine.recognize(cropped)
            val quality = QualityChecker.evaluate(result, blur)

            val drafts = mutableListOf<PageDraft>()
            if (session?.mode == ScanMode.BOOK && SpreadDetector.isSpread(result.blocks, cropped.width)) {
                val gutter = SpreadDetector.findGutterX(result.blocks, cropped.width)!!
                val (leftBmp, rightBmp) = SpreadDetector.splitAt(cropped, gutter)
                val leftResult = container.ocrEngine.recognize(leftBmp)
                val rightResult = container.ocrEngine.recognize(rightBmp)
                val leftBlur = ImageProcessor.blurScore(leftBmp)
                val rightBlur = ImageProcessor.blurScore(rightBmp)
                drafts += PageDraft(PageSide.LEFT, leftBmp, leftResult, leftBlur, QualityChecker.evaluate(leftResult, leftBlur))
                drafts += PageDraft(PageSide.RIGHT, rightBmp, rightResult, rightBlur, QualityChecker.evaluate(rightResult, rightBlur))
            } else {
                drafts += PageDraft(PageSide.SINGLE, cropped, result, blur, quality)
            }
            drafts
        }

        if (drafts.all { it.quality.ok }) {
            saveDrafts(drafts)
        } else {
            pendingDrafts = drafts
            scanState = ScanState.QUALITY_LOW
        }
    }

    LaunchedEffect(Unit) {
        var lastChars = -1
        var stableCount = 0
        frameSignal.collect { signal ->
            if (signal == null) return@collect
            detectedChars = signal.result?.charCount ?: 0
            if (scanState != ScanState.SEARCHING) return@collect
            val res = signal.result
            if (res != null && res.charCount >= 15 && res.blocks.size >= 2 && signal.blur >= 35.0) {
                val diff = if (lastChars < 0) Int.MAX_VALUE else abs(res.charCount - lastChars)
                stableCount = if (diff <= max(5, lastChars / 8)) stableCount + 1 else 0
                lastChars = res.charCount
                if (stableCount >= 2) {
                    stableCount = 0
                    scope.launch { captureOnce() }
                }
            } else {
                stableCount = 0
                lastChars = res?.charCount ?: -1
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(session?.title ?: "Scan en cours") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Retour")
                    }
                },
                actions = {
                    Text("$pageCount page(s)", modifier = Modifier.padding(end = 8.dp))
                    IconButton(onClick = { showFinishDialog = true }) {
                        Icon(Icons.Default.Stop, contentDescription = "Terminer le scan")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (hasPermission) {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp)
                        .border(2.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                )
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("Autorisez l'accès à la caméra pour scanner.")
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                        Text("Autoriser la caméra")
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = when (scanState) {
                            ScanState.SAVED -> Color(0xFF1B5E20)
                            ScanState.ERROR -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (scanState == ScanState.SAVED) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.White)
                        }
                        Spacer(Modifier.padding(4.dp))
                        val base = when (scanState) {
                            ScanState.SEARCHING -> if (session?.mode == ScanMode.BOOK) {
                                "Cadrez la double page du livre — la photo se prend toute seule"
                            } else {
                                "Cadrez la page — la photo se prend toute seule"
                            }
                            ScanState.CAPTURING -> statusMessage.ifEmpty { "Analyse de la page…" }
                            ScanState.SAVED -> statusMessage
                            ScanState.QUALITY_LOW -> "Qualité insuffisante sur cette photo"
                            ScanState.ERROR -> statusMessage
                        }
                        Column {
                            Text(
                                base,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (scanState == ScanState.SAVED || scanState == ScanState.ERROR) Color.White
                                else MaterialTheme.colorScheme.onSurface
                            )
                            if (scanState == ScanState.SEARCHING && detectedChars > 0) {
                                Text(
                                    "Texte détecté : $detectedChars caractères",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { scope.launch { captureOnce() } },
                    enabled = hasPermission && scanState != ScanState.CAPTURING,
                    shape = CircleShape,
                    modifier = Modifier.size(72.dp)
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = "Prendre la photo", modifier = Modifier.size(32.dp))
                }
            }
        }
    }

    val pending = pendingDrafts
    if (scanState == ScanState.QUALITY_LOW && pending != null) {
        val messages = pending.flatMap { it.quality.messages }.distinct()
        AlertDialog(
            onDismissRequest = {
                pendingDrafts = null
                scanState = ScanState.SEARCHING
            },
            title = { Text("Qualité insuffisante") },
            text = {
                Column {
                    Text("Le texte extrait de cette photo risque d'être incomplet :")
                    messages.forEach { Text("• $it") }
                    Spacer(Modifier.height(8.dp))
                    Text("Vous pouvez reprendre la photo, ou garder cette page quand même.")
                }
            },
            confirmButton = {
                Button(onClick = {
                    val drafts = pending
                    pendingDrafts = null
                    scope.launch { saveDrafts(drafts) }
                }) { Text("Garder quand même") }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingDrafts = null
                    scanState = ScanState.SEARCHING
                    statusMessage = ""
                }) { Text("Reprendre la photo") }
            }
        )
    }

    if (showFinishDialog) {
        AlertDialog(
            onDismissRequest = { showFinishDialog = false },
            title = { Text("Terminer le scan ?") },
            text = { Text("Les $pageCount page(s) enregistrées sont conservées. Vous pourrez exporter le document depuis l'accueil.") },
            confirmButton = {
                Button(onClick = {
                    showFinishDialog = false
                    scope.launch {
                        container.repository.completeSession(sessionId)
                        navController.popBackStack()
                    }
                }) { Text("Terminer") }
            },
            dismissButton = {
                TextButton(onClick = { showFinishDialog = false }) { Text("Continuer le scan") }
            }
        )
    }
}

private fun rotate(src: Bitmap, degrees: Int): Bitmap {
    if (degrees == 0) return src
    val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
    return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
}
