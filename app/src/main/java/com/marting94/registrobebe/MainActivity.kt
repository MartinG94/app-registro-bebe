package com.marting94.registrobebe

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val model by viewModels<JournalModel>()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { DiaryTheme { App(model) } }
    }
}

sealed interface Sheet {
    data class Entry(val kind: Kind, val slot: Slot? = null, val edit: Care? = null) : Sheet
    data class Pick(val slot: Slot) : Sheet
    data object Settings : Sheet
}

class JournalModel(application: Application) : AndroidViewModel(application) {
    private val store = JournalStore(application)
    var journal by mutableStateOf<Journal?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var sheet by mutableStateOf<Sheet?>(null)
    var error by mutableStateOf<String?>(null)
    var notice by mutableStateOf<String?>(null)

    init { load() }

    fun load() {
        viewModelScope.launch {
            busy = true
            runCatching { withContext(Dispatchers.IO) { store.read() } }.onSuccess {
                journal = it
                schedule(it)
            }.onFailure { error = "No se pudo abrir el diario. Tus datos se conservaron." }
            busy = false
        }
    }

    private fun schedule(data: Journal) {
        runCatching { getApplication<Application>().scheduleReminders(data) }
            .onFailure { error = "El diario se guardó, pero no se pudo programar el aviso." }
    }

    fun save(next: Journal, message: String? = null, close: Boolean = true) {
        val previous = journal ?: return
        if (busy) return
        busy = true
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { store.save(previous, next) } }
                .onSuccess {
                    journal = next
                    if (close) sheet = null
                    notice = message
                    schedule(next)
                }
                .onFailure { error = "No se guardaron los cambios. Revisá el espacio disponible y volvé a intentar." }
            busy = false
        }
    }

    fun openEntry(kind: Kind, slot: Slot? = null) {
        if (kind == Kind.BREAST && journal?.timer != null) {
            sheet = null
            error = "Ya hay una toma a pecho en curso. Podés finalizarla desde Hoy."
        } else sheet = Sheet.Entry(kind, slot)
    }
}

enum class Tab(val title: String, val glyph: Glyph) {
    HOME("Hoy", Glyph.HOME), PLAN("Plan", Glyph.CLOCK), HISTORY("Diario", Glyph.BOOK)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun App(model: JournalModel) {
    val data = model.journal
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(data?.timer?.start) {
        if (data?.timer != null) tab = Tab.HOME
    }
    LaunchedEffect(data?.timer) {
        while (true) {
            now = System.currentTimeMillis()
            delay(if (data?.timer?.runningSince != null) 1000 else 10000)
        }
    }
    LaunchedEffect(model.notice) {
        model.notice?.let {
            snackbar.showSnackbar(it, duration = SnackbarDuration.Short)
            model.notice = null
        }
    }
    BackHandler(tab != Tab.HOME && model.sheet == null) { tab = Tab.HOME }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                Tab.entries.forEach { item ->
                    NavigationBarItem(selected = tab == item, onClick = { tab = item },
                        icon = { Symbol(item.glyph) }, label = { Text(item.title) })
                }
            }
        }
    ) { insets ->
        Box(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets), contentAlignment = Alignment.TopCenter) {
            if (data == null) {
                if (model.busy) CircularProgressIndicator(Modifier.align(Alignment.Center))
                else Button(onClick = model::load, modifier = Modifier.align(Alignment.Center)) { Text("Reintentar") }
            } else {
                val plan = remember(data, now.date()) { data.plan() }
                Box(Modifier.widthIn(max = 620.dp).fillMaxSize()) {
                    when (tab) {
                        Tab.HOME -> Home(data, plan, now, model) { tab = it }
                        Tab.PLAN -> PlanScreen(data, plan, now, model)
                        Tab.HISTORY -> History(data, now, model)
                    }
                }
                val sheet = model.sheet
                if (sheet != null) {
                    ModalBottomSheet(
                        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                        onDismissRequest = { if (!model.busy) model.sheet = null },
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        key(sheet) {
                            Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                                .padding(start = 22.dp, end = 22.dp, bottom = 26.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                when (sheet) {
                                    is Sheet.Entry -> EntryForm(sheet, data, model)
                                    is Sheet.Pick -> PickFeed(sheet.slot, data, model)
                                    Sheet.Settings -> SettingsForm(data, model)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    model.error?.let {
        AlertDialog(onDismissRequest = { model.error = null }, text = { Text(it) },
            confirmButton = { TextButton(onClick = { model.error = null }) { Text("Entendido") } })
    }
}
