package com.marting94.registrobebe

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ReportPreview(model: JournalModel, id: String, filename: String, pages: Int, close: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var page by rememberSaveable(id) { mutableIntStateOf(0) }
    var shared by rememberSaveable(id) { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val save = rememberLauncherForActivityResult(CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            saving = true
            scope.launch {
                runCatching { withContext(Dispatchers.IO) { model.reports.save(id, uri) } }
                    .onSuccess { model.notice = "PDF guardado" }
                    .onFailure { model.error = "No se pudo guardar el PDF. Probá con otra ubicación." }
                saving = false
            }
        }
    }
    fun leave() {
        if (saving) return
        // A receiving app may read the shared file after the chooser closes.
        if (!shared) model.reports.discard(id)
        close()
    }
    BackHandler { leave() }
    Column(Modifier.fillMaxSize()) {
        ConsultationHeader("Vista previa", ::leave)
        key(page) {
            val result by produceState<Result<ImageBitmap>?>(null, id, page) {
                value = withContext(Dispatchers.IO) {
                    runCatching { model.reports.page(id, page).asImageBitmap() }
                }
            }
            var zoom by remember { mutableFloatStateOf(1f) }
            var position by remember { mutableStateOf(Offset.Zero) }
            val image = result?.getOrNull()
            Box(Modifier.fillMaxWidth().weight(1f).background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(10.dp).clipToBounds(), contentAlignment = Alignment.Center) {
                when {
                    result == null -> CircularProgressIndicator()
                    image == null -> Text("No se pudo abrir la vista previa. Volvé a generar el informe.")
                    else -> Image(image, "Página ${page + 1} de $pages",
                        Modifier.fillMaxSize().pointerInput(Unit) {
                            detectTransformGestures { _, pan, scale, _ ->
                                zoom = (zoom * scale).coerceIn(1f, 5f)
                                val x = size.width * (zoom - 1) / 2
                                val y = size.height * (zoom - 1) / 2
                                position = Offset((position.x + pan.x).coerceIn(-x, x),
                                    (position.y + pan.y).coerceIn(-y, y))
                            }
                        }.graphicsLayer {
                            scaleX = zoom; scaleY = zoom
                            translationX = position.x; translationY = position.y
                        }, contentScale = ContentScale.Fit)
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(onClick = { page-- }, enabled = page > 0,
                    modifier = Modifier.semantics { contentDescription = "Página anterior" }) { Symbol(Glyph.PREVIOUS) }
                Text("${page + 1} / $pages", Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                TextButton(onClick = { position = Offset.Zero; zoom = if (zoom > 1) 1f else 2f }) {
                    Text(if (zoom > 1) "Restablecer" else "Ampliar")
                }
                IconButton(onClick = { page++ }, enabled = page + 1 < pages,
                    modifier = Modifier.semantics { contentDescription = "Página siguiente" }) { Symbol(Glyph.NEXT) }
            }
            if (saving) LinearProgressIndicator(Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val button = Modifier.weight(1f).heightIn(min = 52.dp)
                OutlinedButton(onClick = {
                    runCatching { context.startActivity(model.reports.shareIntent(id, filename)) }
                        .onSuccess { shared = true }
                        .onFailure { model.error = "No se pudo compartir. Guardá el PDF y abrilo desde Archivos." }
                }, enabled = !saving && image != null, modifier = button, contentPadding = PaddingValues(6.dp)) {
                    Symbol(Glyph.SHARE, 18)
                    Spacer(Modifier.width(6.dp))
                    Text("Compartir")
                }
                Button(onClick = {
                    runCatching { save.launch(filename) }
                        .onFailure { model.error = "No se pudo abrir el selector de archivos." }
                }, enabled = !saving && image != null, modifier = button, contentPadding = PaddingValues(6.dp)) {
                    Text("Guardar PDF")
                }
            }
        }
    }
}
