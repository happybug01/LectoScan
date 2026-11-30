package com.lectoscan.ui.home

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.lectoscan.data.BookScope
import com.lectoscan.data.BookTitles
import com.lectoscan.data.ScanMode
import com.lectoscan.data.ScanSession
import com.lectoscan.data.SessionStatus
import com.lectoscan.di.AppContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(container: AppContainer, navController: NavController) {
    val sessions by container.repository.sessions.collectAsStateWithLifecycle(initialValue = emptyList())
    var showNewDialog by remember { mutableStateOf(false) }
    var showBookScopeDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("LectoScan", style = MaterialTheme.typography.titleLarge) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                actions = {
                    IconButton(onClick = { navController.navigate("trash") }) {
                        Icon(Icons.Default.Delete, contentDescription = "Corbeille")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showNewDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Nouveau scan")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.secondary,
                                MaterialTheme.colorScheme.tertiary
                            )
                        )
                    )
                    .padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AutoStories,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            "LectoScan",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Text(
                            "Scannez, lisez, exportez — le texte propre, pas la photo.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            UpdateCard(updater = container.updater)
            Spacer(Modifier.height(16.dp))
            if (sessions.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DocumentScanner,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                        modifier = Modifier.size(72.dp)
                    )
                    Text(
                        "Aucun scan pour le moment",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        "Appuyez sur + pour scanner un livre ou un document.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Text(
                    "Vos scans (${sessions.size})",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(sessions, key = { it.id }) { session ->
                    SessionCard(
                        session = session,
                        container = container,
                        onResume = { navController.navigate("camera/${session.id}") },
                        onExport = { navController.navigate("export/${session.id}") },
                        onComplete = { scope.launch { container.repository.completeSession(session.id) } },
                        onCancel = { scope.launch { container.repository.moveToTrash(session.id) } }
                    )
                }
            }
        }
    }

    if (showNewDialog) {
        NewScanDialog(
            onDismiss = { showNewDialog = false },
            onChoose = { mode ->
                showNewDialog = false
                if (mode == ScanMode.BOOK) {
                    showBookScopeDialog = true
                } else {
                    scope.launch {
                        val date = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())
                        val session = container.repository.createSession(
                            BookTitles.sessionTitle(mode, null, null, date),
                            mode
                        )
                        navController.navigate("camera/${session.id}")
                    }
                }
            }
        )
    }

    if (showBookScopeDialog) {
        BookScopeDialog(
            onDismiss = { showBookScopeDialog = false },
            onChoose = { bookScope, partName ->
                showBookScopeDialog = false
                scope.launch {
                    val date = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())
                    val session = container.repository.createSession(
                        BookTitles.sessionTitle(ScanMode.BOOK, bookScope, partName, date),
                        ScanMode.BOOK,
                        bookScope
                    )
                    navController.navigate("camera/${session.id}")
                }
            }
        )
    }
}

@Composable
private fun SessionCard(
    session: ScanSession,
    container: AppContainer,
    onResume: () -> Unit,
    onExport: () -> Unit,
    onComplete: () -> Unit,
    onCancel: () -> Unit,
) {
    val pages by container.repository.observePages(session.id)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    var thumbnail by remember { mutableStateOf<Bitmap?>(null) }
    val firstImage = pages.firstOrNull()?.imagePath
    LaunchedEffect(firstImage) {
        thumbnail = firstImage?.let { path ->
            withContext(Dispatchers.IO) {
                runCatching {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
                    BitmapFactory.decodeFile(path, opts)
                }.getOrNull()
            }
        }
    }
    val date = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        .format(Date(session.updatedAt))

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (session.status == SessionStatus.DONE)
                MaterialTheme.colorScheme.surfaceVariant
            else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                thumbnail?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Aperçu de la première page",
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(Modifier.padding(6.dp))
                }
                Icon(
                    imageVector = if (session.mode == ScanMode.BOOK) Icons.Default.Book else Icons.Default.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.padding(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(session.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${if (session.mode == ScanMode.BOOK) "Livre — double page" else "Document — page simple"} · ${pages.size} page(s) · modif. $date",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (session.status == SessionStatus.DONE) {
                    AssistChip(
                        onClick = {},
                        label = { Text("Terminé", style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (session.status == SessionStatus.ACTIVE) {
                    FilledTonalButton(onClick = onResume) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.padding(2.dp))
                        Text(if (pages.isEmpty()) "Commencer" else "Reprendre (${pages.size})")
                    }
                    TextButton(onClick = onComplete) {
                        Icon(Icons.Default.Stop, contentDescription = null)
                        Spacer(Modifier.padding(2.dp))
                        Text("Terminer")
                    }
                }
                OutlinedButton(onClick = onExport, enabled = pages.isNotEmpty()) {
                    Icon(Icons.Default.Download, contentDescription = null)
                    Spacer(Modifier.padding(2.dp))
                    Text("Exporter")
                }
                TextButton(onClick = onCancel) { Text("Annuler") }
            }
        }
    }
}

@Composable
private fun NewScanDialog(
    onDismiss: () -> Unit,
    onChoose: (ScanMode) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nouveau scan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Que voulez-vous scanner ?")
                OutlinedButton(onClick = { onChoose(ScanMode.BOOK) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Book, contentDescription = null)
                    Spacer(Modifier.padding(4.dp))
                    Text("Un livre — je photographie les 2 pages en même temps")
                }
                OutlinedButton(onClick = { onChoose(ScanMode.DOCUMENT) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Description, contentDescription = null)
                    Spacer(Modifier.padding(4.dp))
                    Text("Un document — une page à la fois")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Fermer") }
        }
    )
}

@Composable
private fun BookScopeDialog(
    onDismiss: () -> Unit,
    onChoose: (BookScope, String?) -> Unit,
) {
    var partName by remember { mutableStateOf("") }
    var choosePart by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Quel livre scanner ?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!choosePart) {
                    Text("Scannez le livre en entier ou seulement une partie ?")
                    OutlinedButton(
                        onClick = { onChoose(BookScope.WHOLE, null) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Book, contentDescription = null)
                        Spacer(Modifier.padding(4.dp))
                        Column {
                            Text("Le livre en entier")
                            Text(
                                "Couverture avant + toutes les pages + couverture arrière",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { choosePart = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null)
                        Spacer(Modifier.padding(4.dp))
                        Text("Une partie du livre seulement")
                    }
                } else {
                    Text("Nommez cette partie (ex : « Chapitres 1 à 5 ») :")
                    OutlinedTextField(
                        value = partName,
                        onValueChange = { partName = it },
                        singleLine = true,
                        label = { Text("Nom de la partie") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { onChoose(BookScope.PART, partName) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Scanner cette partie")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}
