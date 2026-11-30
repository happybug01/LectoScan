package com.lectoscan.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lectoscan.update.ReleaseInfo
import com.lectoscan.update.UpdateVersion
import com.lectoscan.update.Updater
import java.io.File
import kotlinx.coroutines.launch

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data object UpToDate : UpdateUiState
    data class Available(val release: ReleaseInfo) : UpdateUiState
    data class Downloading(val progress: Float) : UpdateUiState
    data class ReadyToInstall(val file: File) : UpdateUiState
    data class Error(val message: String) : UpdateUiState
}

private fun formatSize(bytes: Long): String = when {
    bytes >= 1_000_000_000 -> "%.1f Go".format(bytes / 1e9)
    bytes >= 1_000_000 -> "%.0f Mo".format(bytes / 1e6)
    bytes >= 1_000 -> "%.0f Ko".format(bytes / 1e3)
    else -> "$bytes o"
}

@Composable
fun UpdateCard(updater: Updater) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<UpdateUiState>(UpdateUiState.Idle) }
    val currentVersion = remember { updater.currentVersion() }

    fun check() {
        scope.launch {
            state = UpdateUiState.Checking
            val release = updater.checker.fetchLatestRelease()
            state = when {
                release == null -> UpdateUiState.Error("Vérification impossible (connexion Internet ?)")
                !UpdateVersion.isNewer(release.tag, currentVersion) -> UpdateUiState.UpToDate
                else -> UpdateUiState.Available(release)
            }
        }
    }

    fun download() {
        val release = (state as? UpdateUiState.Available)?.release ?: return
        scope.launch {
            val id = updater.startDownload(release)
            state = UpdateUiState.Downloading(0f)
            val file = updater.awaitDownload(id, release) { progress ->
                state = UpdateUiState.Downloading(progress)
            }
            state = if (file != null) {
                UpdateUiState.ReadyToInstall(file)
            } else {
                UpdateUiState.Error("Échec du téléchargement, réessayez.")
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.SystemUpdateAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    "Mise à jour",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "v$currentVersion",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            when (val s = state) {
                is UpdateUiState.Idle ->
                    Text(
                        "Appuyez sur le bouton pour vérifier si une nouvelle version est disponible.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                is UpdateUiState.Checking ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Vérification de la dernière version…", style = MaterialTheme.typography.bodyMedium)
                    }
                is UpdateUiState.UpToDate ->
                    Text(
                        "✓ Vous avez déjà la dernière version (v$currentVersion).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                is UpdateUiState.Available ->
                    Text(
                        "Nouvelle version ${s.release.tag} disponible (${formatSize(s.release.sizeBytes)}). Un seul appui pour mettre à jour.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                is UpdateUiState.Downloading -> {
                    Text(
                        "Téléchargement de la mise à jour… ${(s.progress * 100).toInt()} %",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    LinearProgressIndicator(
                        progress = { s.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp),
                    )
                }
                is UpdateUiState.ReadyToInstall ->
                    Text(
                        "Mise à jour téléchargée. Appuyez sur « Installer » pour lancer la mise à jour.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                is UpdateUiState.Error ->
                    Text(
                        s.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (val s = state) {
                    is UpdateUiState.Idle, is UpdateUiState.UpToDate, is UpdateUiState.Error ->
                        Button(onClick = { check() }) {
                            Text(if (s is UpdateUiState.UpToDate) "Revérifier" else "Vérifier les mises à jour")
                        }
                    is UpdateUiState.Available ->
                        Button(onClick = { download() }) {
                            Icon(Icons.Default.Download, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Mettre à jour (${s.release.tag})")
                        }
                    is UpdateUiState.ReadyToInstall ->
                        Button(onClick = { context.startActivity(updater.installIntent(s.file)) }) {
                            Icon(Icons.Default.DownloadDone, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Installer la mise à jour")
                        }
                    is UpdateUiState.Checking, is UpdateUiState.Downloading -> {}
                }
            }
        }
    }
}
