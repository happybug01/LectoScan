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
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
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
import com.lectoscan.data.BookScope
import com.lectoscan.data.PageSide
import com.lectoscan.data.ScanMode
import com.lectoscan.data.ScanSession
import com.lectoscan.di.AppContainer
import com.lectoscan.scan.ImageProcessor
import com.lectoscan.scan.OcrResult
import com.lectoscan.scan.ScanPipeline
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

private data class PageDraft(val side: PageSide, val analysis: ScanPipeline.PageAnalysis)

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

    var session by remember { mutableStateOf<ScanSession?>(null) }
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
                            var result = try {
                                Tasks.await(container.ocrEngine.recognizeTask(small), 3, TimeUnit.SECONDS)
                                    .let { container.ocrEngine.toResult(it) }
                            } catch (e: Exception) {
                                null
                            }
                            if ((result?.charCount ?: 0) < 15) {
                                try {
                                    val bin = ImageProcessor.cleanDocument(small)
                                    val r2 = Tasks.await(container.ocrEngine.recognizeTask(bin), 3, TimeUnit.SECONDS)
                                        .let { container.ocrEngine.toResult(it) }
                                    if (r2.charCount > (result?.charCount ?: 0)) result = r2
                                } catch (e: Exception) {
                                    // on garde le résultat couleur
                                }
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
                    bitmap = draft.analysis.bitmap,
                    text = draft.analysis.result.text,
                    blocksJson = TextBlockModel.listToJson(draft.analysis.result.blocks),
                    charCount = draft.analysis.result.charCount,
                    blurScore = draft.analysis.blur,
                    qualityOk = draft.analysis.quality.ok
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
            val analysis = ScanPipeline.analyze(container.ocrEngine, raw)
            val drafts = mutableListOf<PageDraft>()
            if (session?.mode == ScanMode.BOOK &&
                SpreadDetector.isSpread(analysis.result.blocks, analysis.bitmap.width)
            ) {
                val gutter = SpreadDetector.findGutterX(analysis.result.blocks, analysis.bitmap.width)!!
                val (leftBmp, rightBmp) = SpreadDetector.splitAt(analysis.bitmap, gutter)
                val left = ScanPipeline.analyze(container.ocrEngine, leftBmp)
                val right = ScanPipeline.analyze(container.ocrEngine, rightBmp)
                drafts += PageDraft(PageSide.LEFT, left)
                drafts += PageDraft(PageSide.RIGHT, right)
            } else {
                drafts += PageDraft(PageSide.SINGLE, analysis)
            }
            drafts
        }

        if (drafts.all { it.analysis.quality.ok }) {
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
            if (res != null && res.charCount >= 15 && res.blocks.size >= 2 && signal.blur >= 45.0) {
                val diff = if (lastChars < 0) Int.MAX_VALUE else abs(res.charCount - lastChars)
                stableCount = if (diff <= max(5, lastChars / 8)) stableCount + 1 else 0
                lastChars = res.charCount
                if (stableCount >= 3) {
                    stableCount = 0
                    scope.launch { captureOnce() }
                }
            } else {
                stableCount = 0
                lastChars = res?.charCount ?: -1
            }
        }
    }

    val isBook = session?.mode == ScanMode.BOOK
    val isWholeBook = isBook && session?.bookScope == BookScope.WHOLE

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
                    SuggestionChip(
                        onClick = {},
                        label = { Text("$pageCount page(s)") },
                        icon = { Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        colors = SuggestionChipDefaults.suggestionChipColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                    Spacer(Modifier.width(4.dp))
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
                CornerFrame(modifier = Modifier.fillMaxSize().padding(28.dp))
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    SuggestionChip(
                        onClick = {},
                        label = {
                            Text(
                                when {
                                    isWholeBook -> "Livre complet — couvertures avant/arrière incluses"
                                    isBook -> "Cadrez la double page du livre"
                                    else -> "Cadrez la page du document"
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        colors = SuggestionChipDefaults.suggestionChipColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                        )
                    )
                    if (scanState == ScanState.SEARCHING) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            modifier = Modifier.width(180.dp),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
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
                            ScanState.SAVED -> Color(0xFF2E7D32)
                            ScanState.ERROR -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                        }
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (scanState == ScanState.SAVED) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(8.dp))
                        }
                        val base = when (scanState) {
                            ScanState.SEARCHING -> when {
                                isWholeBook && pageCount == 0 ->
                                    "Commencez par la couverture avant du livre"
                                isWholeBook ->
                                    "Double page du livre — pensez à la couverture arrière à la fin"
                                isBook -> "Photo automatique dès que la double page est nette"
                                else -> "Photo automatique dès que la page est nette"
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
                                    color = if (scanState == ScanState.SAVED) Color.White.copy(alpha = 0.8f)
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .border(4.dp, MaterialTheme.colorScheme.primary, CircleShape)
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Button(
                        onClick = { scope.launch { captureOnce() } },
                        enabled = hasPermission && scanState != ScanState.CAPTURING,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(
                            Icons.Default.CameraAlt,
                            contentDescription = "Prendre la photo",
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            }
        }
    }

    val pending = pendingDrafts
    if (scanState == ScanState.QUALITY_LOW && pending != null) {
        val messages = pending.flatMap { it.analysis.quality.messages }.distinct()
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
            text = {
                Text(
                    if (isWholeBook)
                        "Les $pageCount page(s) sont enregistrées. Dernière étape pour un livre complet : la couverture arrière. Vous pourrez ensuite exporter depuis l'accueil."
                    else
                        "Les $pageCount page(s) enregistrées sont conservées. Vous pourrez exporter le document depuis l'accueil."
                )
            },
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

@Composable
private fun CornerFrame(modifier: Modifier = Modifier) {
    val color = Color.White.copy(alpha = 0.85f)
    val arm = 36.dp
    val thickness = 3.dp
    Box(modifier = modifier) {
        Box(Modifier.align(Alignment.TopStart)) {
            Box(Modifier.align(Alignment.TopStart).width(arm).height(thickness).background(color))
            Box(Modifier.align(Alignment.TopStart).width(thickness).height(arm).background(color))
        }
        Box(Modifier.align(Alignment.TopEnd)) {
            Box(Modifier.align(Alignment.TopEnd).width(arm).height(thickness).background(color))
            Box(Modifier.align(Alignment.TopEnd).width(thickness).height(arm).background(color))
        }
        Box(Modifier.align(Alignment.BottomStart)) {
            Box(Modifier.align(Alignment.BottomStart).width(arm).height(thickness).background(color))
            Box(Modifier.align(Alignment.BottomStart).width(thickness).height(arm).background(color))
        }
        Box(Modifier.align(Alignment.BottomEnd)) {
            Box(Modifier.align(Alignment.BottomEnd).width(arm).height(thickness).background(color))
            Box(Modifier.align(Alignment.BottomEnd).width(thickness).height(arm).background(color))
        }
    }
}

private fun rotate(src: Bitmap, degrees: Int): Bitmap {
    if (degrees == 0) return src
    val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
    return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
}
