package com.solractabmx.solraczip

import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.CompressionLevel
import net.lingala.zip4j.model.enums.CompressionMethod
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SolracZipScreen(
            onCompress = { uris, name, password, level, report ->
                lifecycleScope.launch {
                    val result = runCatching {
                        withContext(Dispatchers.IO) {
                            val work = File(cacheDir, "solrac_zip").apply { mkdirs() }
                            val output = File(work, name).apply { delete() }
                            val archive = if (password.isBlank()) ZipFile(output) else ZipFile(output, password.toCharArray())
                            uris.forEachIndexed { index, uri ->
                                val input = File(work, "source_$index")
                                contentResolver.openInputStream(uri)?.use { stream -> input.outputStream().use { stream.copyTo(it) } }
                                    ?: error("No se pudo leer el archivo seleccionado.")
                                val entryName = displayName(uri) ?: "archivo_$index"
                                val params = ZipParameters().apply {
                                    fileNameInZip = entryName
                                    compressionMethod = CompressionMethod.DEFLATE
                                    compressionLevel = when (level) {
                                        0 -> CompressionLevel.FAST
                                        2 -> CompressionLevel.MAXIMUM
                                        else -> CompressionLevel.NORMAL
                                    }
                                    if (password.isNotBlank()) {
                                        isEncryptFiles = true
                                        encryptionMethod = net.lingala.zip4j.model.enums.EncryptionMethod.AES
                                    }
                                }
                                archive.addFile(input, params)
                            }
                            output
                        }
                    }
                    report(result.fold({ "ZIP creado en caché: ${it.name} · ${it.length()} bytes. La exportación al destino elegido se añadirá en la siguiente iteración." }, { "Error: ${it.message}" }))
                }
            },
            onExtract = { uri, password, report ->
                lifecycleScope.launch {
                    val result = runCatching {
                        withContext(Dispatchers.IO) {
                            val work = File(cacheDir, "solrac_extracted").apply { mkdirs() }
                            val archiveFile = File(cacheDir, "solrac_input.zip")
                            contentResolver.openInputStream(uri)?.use { stream -> archiveFile.outputStream().use { stream.copyTo(it) } }
                                ?: error("No se pudo leer el ZIP.")
                            val archive = if (password.isBlank()) ZipFile(archiveFile) else ZipFile(archiveFile, password.toCharArray())
                            archive.extractAll(work.absolutePath)
                            work
                        }
                    }
                    report(result.fold({ "Extracción completada en caché: ${it.absolutePath}. La selección de destino se añadirá en la siguiente iteración." }, { "Error: ${it.message ?: "ZIP inválido o contraseña incorrecta"}" }))
                }
            }
        ) }
    }

    private fun displayName(uri: Uri): String? = contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (column >= 0 && cursor.moveToFirst()) cursor.getString(column) else null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SolracZipScreen(
    onCompress: (List<Uri>, String, String, Int, (String) -> Unit) -> Unit,
    onExtract: (Uri, String, (String) -> Unit) -> Unit
) {
    var selected by remember { mutableStateOf(emptyList<Uri>()) }
    var name by remember { mutableStateOf("SolracArchive.zip") }
    var password by remember { mutableStateOf("") }
    var level by remember { mutableIntStateOf(1) }
    var status by remember { mutableStateOf("Selecciona archivos para comenzar.") }
    var busy by remember { mutableStateOf(false) }
    val pickMany = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { selected = it; status = "${it.size} archivo(s) seleccionados." }
    val pickZip = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { busy = true; onExtract(uri, password) { status = it; busy = false } }
    }
    MaterialTheme(colorScheme = darkColorScheme()) {
        Scaffold(topBar = { TopAppBar(title = { Text("Solrac ZIP") }, actions = { Icon(Icons.Default.Archive, null, Modifier.padding(end = 16.dp)) }) }) { padding ->
            LazyColumn(Modifier.fillMaxSize().padding(padding).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item { Text("Administrador de archivos", style = MaterialTheme.typography.headlineSmall); Text("Compresión ZIP local · Fase 1", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                item {
                    ElevatedCard {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Crear ZIP", style = MaterialTheme.typography.titleLarge)
                            OutlinedButton(onClick = { pickMany.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.FolderOpen, null); Spacer(Modifier.width(8.dp)); Text("Seleccionar archivos") }
                            Text("${selected.size} archivo(s)")
                            OutlinedTextField(name, { name = it }, label = { Text("Nombre del ZIP") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(password, { password = it }, label = { Text("Contraseña opcional") }, leadingIcon = { Icon(Icons.Default.Lock, null) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Text("Compresión")
                            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                                listOf("Rápida", "Normal", "Máxima").forEachIndexed { i, label ->
                                    SegmentedButton(selected = level == i, onClick = { level = i }, shape = SegmentedButtonDefaults.itemShape(i, 3)) { Text(label) }
                                }
                            }
                            Button(enabled = selected.isNotEmpty() && !busy, onClick = {
                                busy = true
                                val safe = name.trim().let { if (it.endsWith(".zip", true)) it else "$it.zip" }
                                onCompress(selected, safe, password, level) { status = it; busy = false }
                            }, modifier = Modifier.fillMaxWidth()) { Text("Comprimir") }
                        }
                    }
                }
                item {
                    ElevatedCard {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Extraer ZIP", style = MaterialTheme.typography.titleLarge)
                            OutlinedButton(enabled = !busy, onClick = { pickZip.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.Unarchive, null); Spacer(Modifier.width(8.dp)); Text("Seleccionar ZIP")
                            }
                        }
                    }
                }
                item { if (busy) LinearProgressIndicator(Modifier.fillMaxWidth()); Text(status); Text("Los archivos se procesan localmente.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}
