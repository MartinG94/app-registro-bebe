package com.marting94.registrobebe

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.TakePicture
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PhotoField(entry: Sheet.Images, model: JournalModel) {
    val camera = rememberLauncherForActivityResult(TakePicture()) { taken ->
        if (taken) model.attachPhotos() else model.cancelCapture()
    }
    val gallery = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) model.attachPhotos(listOf(uri))
    }
    val multiple = entry.multiple
    val images = if (entry is Sheet.Files) rememberLauncherForActivityResult(OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) model.attachPhotos(uris)
    } else null
    val photos = if (multiple && images == null) rememberLauncherForActivityResult(PickMultipleVisualMedia()) { uris ->
        if (uris.isNotEmpty()) model.attachPhotos(uris)
    } else null
    val enabled = !model.busy && entry.captureId == null
    val id = entry.photoIds.firstOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (multiple && id != null) {
            val ids = entry.photoIds
            Hint(if (ids.size == 1) "1 foto · Tocá para ampliar" else "${ids.size} fotos · Tocá para ampliar")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(ids, key = { _, photo -> photo }) { index, photo ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        PhotoThumbnail(model.photos, photo, Modifier.size(112.dp))
                        TextButton(enabled = enabled, onClick = { model.sheet = entry.withPhotos(ids - photo) },
                            modifier = Modifier.semantics { contentDescription = "Quitar foto ${index + 1}" }) {
                            Text("Quitar", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        } else if (id != null) key(id) {
            var expanded by remember { mutableStateOf(false) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Hint("Foto adjunta", Modifier.weight(1f))
                TextButton(enabled = enabled, onClick = { model.sheet = entry.withPhotos(emptyList()) }) {
                    Text("Quitar foto", color = MaterialTheme.colorScheme.error)
                }
            }
            Box(Modifier.fillMaxWidth().height(155.dp).clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(onClickLabel = "Ampliar foto") { expanded = true },
                contentAlignment = Alignment.Center) {
                PhotoImage(model.photos, id, 640, Modifier.fillMaxSize())
            }
            if (expanded) PhotoDialog(model.photos, id) { expanded = false }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                runCatching { camera.launch(model.prepareCapture()) }.onFailure {
                    model.cancelCapture()
                    model.error = "No se pudo abrir la cámara. Podés elegir una foto de la galería."
                }
            }, enabled = enabled, modifier = Modifier.weight(1f), contentPadding = PaddingValues(8.dp)) {
                Symbol(Glyph.CAMERA, 20)
                Spacer(Modifier.width(6.dp))
                Text("Sacar foto")
            }
            OutlinedButton(onClick = {
                runCatching {
                    val request = PickVisualMediaRequest(PickVisualMedia.ImageOnly)
                    when {
                        images != null -> images.launch(arrayOf("image/*"))
                        photos != null -> photos.launch(request)
                        else -> gallery.launch(request)
                    }
                }
                    .onFailure { model.error = "No se pudo abrir el selector de fotos." }
            }, enabled = enabled, modifier = Modifier.weight(1f), contentPadding = PaddingValues(8.dp)) {
                Symbol(Glyph.PHOTO, 20)
                Spacer(Modifier.width(6.dp))
                Text(if (images != null) "Elegir fotos" else "Galería")
            }
        }
        if (model.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}

@Composable
internal fun PhotoImage(store: PhotoStore, id: String, size: Int, modifier: Modifier) {
    val result by key(store, id, size) {
        produceState<Result<ImageBitmap>?>(null) {
            value = withContext(Dispatchers.IO) { runCatching { store.read(id, size).asImageBitmap() } }
        }
    }
    val bitmap = result?.getOrNull()
    when {
        result == null -> CircularProgressIndicator()
        bitmap == null -> Text("No se pudo abrir la foto.")
        else -> Image(bitmap, "Foto del registro", modifier, contentScale = ContentScale.Fit)
    }
}

@Composable
internal fun PhotoDialog(store: PhotoStore, id: String, dismiss: () -> Unit) {
    ZoomDialog(dismiss) { modifier -> PhotoImage(store, id, 2048, modifier) }
}

@Composable
internal fun ZoomDialog(dismiss: () -> Unit, footer: @Composable () -> Unit = {},
                        content: @Composable (Modifier) -> Unit) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = Color.Black, contentColor = Color.White) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = {
                        offset = Offset.Zero
                        zoom = if (zoom > 1f) 1f else 2f
                    }) { Text(if (zoom > 1f) "Restablecer" else "Ampliar", color = Color.White) }
                    TextButton(onClick = dismiss) { Text("Cerrar", color = Color.White) }
                }
                Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(0.dp))
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, scale, _ ->
                            zoom = (zoom * scale).coerceIn(1f, 5f)
                            val dx = size.width * (zoom - 1f) / 2
                            val dy = size.height * (zoom - 1f) / 2
                            offset = Offset((offset.x + pan.x).coerceIn(-dx, dx), (offset.y + pan.y).coerceIn(-dy, dy))
                        }
                    }, contentAlignment = Alignment.Center) {
                    content(Modifier.fillMaxSize().graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                        translationX = offset.x
                        translationY = offset.y
                    })
                }
                footer()
            }
        }
    }
}
