package com.lectoscan.ui.export

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.lectoscan.data.ScannedPage
import com.lectoscan.di.AppContainer
import com.lectoscan.export.ExportFormat
import com.lectoscan.export.Exporters
import com.lectoscan.util.ExportTarget
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportScreen(
    container: AppContainer,
    sessionId: String,
    navController: NavController,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var pages by remember { mutableStateOf<List<ScannedPage>>(emptyList()) }
    var sessionTitle by remember { mutableStateOf("Scan") }
    var format by remember { mutableStateOf(ExportFormat.PDF) }
    var fileName by remember { mutableStateOf("") }
    var exporting by remember { mutableStateOf(false) }
    var resultMessage by remember { mutableStateOf<String?>(null) }

    var storageGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val storageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        storageGranted = granted
    }

    LaunchedEffect(sessionId) {
        sessionTitle = container.repository.getSession(sessionId)?.title ?: "Scan"
        pages = container.repository.getPages(sessionId)
        if (fileName.isEmpty()) {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
            fileName = "lectoscan_$stamp"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Exporter") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Retour")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(sessionTitle, style = MaterialTheme.typography.titleLarge)
            Text("${pages.size} page(s) scannée(s) — le texte extrait est nettoyé et remis en page.")

            Text("Format d'export :", style = MaterialTheme.typography.titleMedium)
            Column(Modifier.selectableGroup()) {
                ExportFormat.entries.forEach { f ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = format == f,
                                onClick = { format = f },
                                role = Role.RadioButton
                            )
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = format == f, onClick = { format = f })
                        Column(Modifier.padding(start = 8.dp)) {
                            Text(f.name + " (." + f.extension + ")")
                            Text(f.label, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            OutlinedTextField(
                value = fileName,
                onValueChange = { fileName = it.filter { c -> c.isLetterOrDigit() || c in "-_ " } },
                label = { Text("Nom du fichier") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = { Text(".${format.extension}") }
            )

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    if (!storageGranted) {
                        storageLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        return@Button
                    }
                    scope.launch {
                        exporting = true
                        resultMessage = null
                        try {
                            val name = (fileName.ifBlank { "lectoscan" }) + "." + format.extension
                            val target = withContext(Dispatchers.IO) {
                                ExportTarget.create(context, name, format.mimeType)
                            }
                            if (target == null) {
                                resultMessage = "Impossible de créer le fichier d'export"
                            } else {
                                withContext(Dispatchers.IO) {
                                    target.stream.use { out ->
                                        when (format) {
                                            ExportFormat.TXT -> Exporters.exportTxt(pages, out)
                                            ExportFormat.PDF -> Exporters.exportPdf(pages, out)
                                            ExportFormat.DOCX -> Exporters.exportDocx(pages, sessionTitle, out)
                                        }
                                    }
                                    ExportTarget.finalize(context, target.uri)
                                }
                                resultMessage = "Exporté : Téléchargements/LectoScan/$name"
                                snackbarHostState.showSnackbar("Fichier exporté dans Téléchargements/LectoScan")
                            }
                        } catch (e: Exception) {
                            resultMessage = "Erreur pendant l'export : ${e.message}"
                        } finally {
                            exporting = false
                        }
                    }
                },
                enabled = !exporting && pages.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (exporting) {
                    CircularProgressIndicator(modifier = Modifier.height(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.padding(4.dp))
                    Text("Export en cours…")
                } else {
                    Icon(Icons.Default.Download, contentDescription = null)
                    Spacer(Modifier.padding(4.dp))
                    Text("Exporter en .${format.extension}")
                }
            }

            resultMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
