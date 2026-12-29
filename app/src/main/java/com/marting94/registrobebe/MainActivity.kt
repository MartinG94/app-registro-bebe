package com.marting94.registrobebe

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

class MainActivity : FragmentActivity() {
    private val model by viewModels<JournalModel>()
    private val access by viewModels<AccessModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val unlock = AndroidUnlock(this, access)
        lifecycle.addObserver(unlock)
        if (savedInstanceState == null) model.quickRequest = intent.quickRequest()
        setContent {
            val protected = access.session.protected
            DisposableEffect(protected) {
                if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(!protected)
                else if (protected) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                onDispose {
                    if (Build.VERSION.SDK_INT < 33 && protected) window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
            DiaryTheme {
                val state = rememberSaveableStateHolder()
                // A bottom sheet has a separate window. Keep its draft outside the locked
                // composition, but discard it as soon as the form closes or changes.
                val form = key(when (val sheet = model.sheet) {
                    is Sheet.Entry -> sheet.kind
                    is Sheet.Files -> sheet.visitId to sheet.result
                    else -> sheet
                }) { rememberSaveableStateHolder() }
                if (access.session.unlocked) {
                    state.SaveableStateProvider("journal") { App(model, access, unlock::request, form) }
                } else LockedDiary(access) { unlock.request(Verification.Open) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.quickRequest()?.let { model.quickRequest = it }
    }
}

sealed interface Sheet {
    sealed interface Images : Sheet {
        val photoIds: List<String>
        val captureId: String?
        val multiple: Boolean
        val attachments get() = photoIds
        fun withPhotos(ids: List<String>): Images
        fun withCapture(id: String?): Images
    }
    @Serializable
    data class Entry(
        val kind: Kind,
        val slot: Slot? = null,
        val edit: Care? = null,
        val photoId: String? = edit?.photoId,
        override val captureId: String? = null,
        val fromMilk: String? = null,
        val additionalPhotos: List<String> = edit?.additionalPhotos.orEmpty(),
        val sleepDay: Long? = null,
        val doseSlot: DoseSlot? = null,
        val omit: Boolean = false,
        val vaccinePlan: VaccinePlan? = null,
        val album: Boolean = false
    ) : Images {
        override val multiple get() = kind.multiplePhotos
        override val photoIds get() = listOfNotNull(photoId) + additionalPhotos
        override fun withPhotos(ids: List<String>) = copy(photoId = ids.firstOrNull(), additionalPhotos = ids.drop(1))
        override fun withCapture(id: String?) = copy(captureId = id)
    }
    @Serializable
    data class Files(
        val visitId: String, val result: Boolean,
        override val photoIds: List<String>, val pdfs: List<MedicalPdf>,
        override val captureId: String? = null
    ) : Images {
        override val multiple get() = true
        override val attachments get() = photoIds + pdfs.map { it.id }
        override fun withPhotos(ids: List<String>) = copy(photoIds = ids)
        override fun withCapture(id: String?) = copy(captureId = id)
    }
    data class Booking(val edit: Appointment? = null, val day: Long? = null) : Sheet
    data class Contact(val edit: Professional? = null) : Sheet
    data class Prepare(val visit: Appointment) : Sheet
    data class Answer(val event: Care) : Sheet
    data object SleepTiming : Sheet
    data class TreatmentForm(val edit: Treatment? = null) : Sheet
    data class VaccinePlanning(val edit: VaccinePlan? = null, val name: String = "") : Sheet
    data class Container(val id: String) : Sheet
    data class Reserve(val id: String? = null) : Sheet
    data class Discard(val id: String) : Sheet
    data class Measurement(val editDay: Long? = null, val atBirth: Boolean = false) : Sheet
    data object GrowthSettings : Sheet
    data class Pick(val slot: Slot, val fromNotice: Boolean = false) : Sheet
    data class Start(val slot: Slot) : Sheet
    data object Settings : Sheet
    data object Security : Sheet
    data object Customize : Sheet
    class Welcome : Sheet {
        internal var draft by mutableStateOf(WelcomeDraft())
    }
    data class Guide(val fromSettings: Boolean) : Sheet
    // Keep unsaved choices for the life of this editor, including Android configuration changes.
    class CustomizeHome(initial: HomeLayout, val fromSettings: Boolean) : Sheet {
        val draft = mutableStateOf(initial)
        val editingFavorites = mutableStateOf(false)
    }
}

class JournalModel(application: Application, private val state: SavedStateHandle) : AndroidViewModel(application) {
    private companion object {
        // Accessed only on updateDispatcher. A later window may open during a capture or restore.
        var recoveredAtStartup = false
    }

    private val store = JournalStore(application)
    val photos = PhotoStore(application)
    val reports = ReportFiles(application)
    private val backupFiles = BackupFiles(application, photos)
    internal val backups = BackupController(this, store, backupFiles)
    internal val updates = UpdateController(viewModelScope, application)
    var journal by mutableStateOf<Journal?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    // The external camera may outlive this process. Restore the form before receiving its result.
    private var activeSheet by mutableStateOf<Sheet?>(
        state.get<String>("entry")?.let { Json.decodeFromString<Sheet.Entry>(it) }
            ?: state.get<String>("files")?.let { Json.decodeFromString<Sheet.Files>(it) }
    )
    var sheet: Sheet?
        get() = activeSheet
        set(value) {
            val before = activeSheet as? Sheet.Images
            if (activeSheet == Sheet.Settings && value != Sheet.Settings) updates.close()
            val after = value as? Sheet.Images
            activeSheet = value
            state["entry"] = (after as? Sheet.Entry)?.let { Json.encodeToString(it) }
            state["files"] = (after as? Sheet.Files)?.let { Json.encodeToString(it) }
            before?.captureId?.takeIf { it != after?.captureId }?.let(photos::discardCapture)
            // Only unfinished imports belong to the sheet. Saved files are detached after COMMIT.
            if (before != null) {
                val removed = before.attachments - after?.attachments.orEmpty().toSet()
                if (removed.isNotEmpty()) journal?.let { (removed - it.attachmentIds()).forEach(photos::discardPhoto) }
            }
        }
    var error by mutableStateOf<String?>(null)
    var notice by mutableStateOf<String?>(null)
    var quickRequest by mutableStateOf<QuickRequest?>(null)
    private var selectedVisit by mutableStateOf(state.get<String>("selectedVisit"))
    var appointmentId: String?
        get() = selectedVisit
        set(value) {
            selectedVisit = value
            state["selectedVisit"] = value
        }

    init { load() }

    internal fun reloadAfterConflict() {
        sheet = null
        appointmentId = null
        journal = null
        error = "El diario cambió en otra ventana. No se guardó este cambio. Revisá los datos y volvé a intentarlo."
        load()
    }

    fun load() {
        viewModelScope.launch {
            busy = true
            val draft = sheet as? Sheet.Images
            runCatching {
                withContext(updateDispatcher) {
                    store.read().also {
                        if (!recoveredAtStartup) {
                            photos.recover(it, draft)
                            reports.removeExpired()
                            backupFiles.clean()
                            runCatching { updates.clean() }
                            recoveredAtStartup = true
                        }
                    } to store.needsWelcome()
                }
            }.onSuccess { (data, welcome) ->
                if (welcome && sheet == null) sheet = Sheet.Welcome()
                journal = data
                schedule(data)
            }.onFailure { error = "No se pudo abrir el diario. Tus datos se conservaron." }
            busy = false
        }
    }

    internal fun openBackups() {
        if (busy || backups.open || (sheet != null && sheet != Sheet.Settings)) return
        sheet = null
        backups.show()
    }

    internal fun restored(data: Journal) {
        if (sheet is Sheet.Welcome) sheet = null
        journal = data
        schedule(data)
        notice = "Diario restaurado"
    }

    fun prepareCapture(): Uri {
        val entry = sheet as Sheet.Images
        val id = UUID.randomUUID().toString()
        sheet = entry.withCapture(id)
        return photos.cameraUri(id)
    }

    fun cancelCapture() {
        val entry = sheet as? Sheet.Images ?: return
        sheet = entry.withCapture(null)
    }

    fun attachPhotos(selected: List<Uri> = emptyList()) {
        val entry = sheet as? Sheet.Images ?: return
        if (busy || (selected.isEmpty() && entry.captureId == null)) return
        busy = true
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { photos.importBatch(entry.captureId, selected) }
            }.onSuccess {
                val ids = if (entry.multiple) entry.photoIds + it else it
                sheet = entry.withPhotos(ids).withCapture(null)
            }.onFailure {
                cancelCapture()
                error = "No se agregaron las fotos. Revisá las imágenes y el espacio disponible."
            }
            busy = false
        }
    }

    internal fun attachPdf(uri: Uri) {
        val draft = sheet as? Sheet.Files ?: return
        if (busy) return
        busy = true
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { photos.importPdf(uri) } }
                .onSuccess { sheet = draft.copy(pdfs = draft.pdfs + it) }
                .onFailure { error = "No se pudo abrir el PDF. Elegí un archivo sin contraseña de hasta 8 MB." }
            busy = false
        }
    }

    private fun schedule(data: Journal) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            withContext(updateDispatcher) {
                app.refreshCare(data)
            }?.let { error = it }
        }
    }

    internal fun notificationsEnabled() {
        journal?.let { schedule(it) }
    }

    fun save(proposed: Journal, message: String? = null, close: Boolean = true, visitId: String? = null,
             showGuide: Boolean = false) {
        val previous = journal ?: return
        if (busy) return
        val finishWelcome = sheet is Sheet.Welcome
        busy = true
        viewModelScope.launch {
            runCatching {
                withContext(updateDispatcher) {
                    val next = proposed.withoutRemovedLinks(previous)
                    val issue = next.changeError(previous)
                    if (issue == null) {
                        store.save(previous, next, finishWelcome)
                        // A cleanup failure after COMMIT can be retried at the next cold start.
                        runCatching { photos.discardDetached(previous, next) }
                    }
                    next to issue
                }
            }.onSuccess { (next, issue) ->
                if (issue != null) {
                    error = issue
                } else {
                    journal = next
                    if (visitId != null || next.appointments.none { it.id == appointmentId }) appointmentId = visitId
                    if (close) sheet = if (finishWelcome && showGuide) Sheet.Guide(fromSettings = false) else null
                    notice = message
                    schedule(next)
                }
            }.onFailure {
                if (it is JournalChanged) {
                    reloadAfterConflict()
                    return@launch
                }
                error = "No se guardaron los cambios. Revisá el espacio disponible y volvé a intentar."
            }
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

internal fun Journal.changeError(previous: Journal): String? {
    if (previous.appointments !== appointments || previous.professionals !== professionals) {
        agendaError()?.let { return it }
    }
    if (previous.growth !== growth || previous.profile != profile) {
        growthError()?.let { return it }
    }
    if (previous.events !== events || previous.existingMilk !== existingMilk) {
        milkChangeError(previous)?.let { return it }
    }
    if (previous.events !== events || previous.sleep != sleep) {
        sleepError()?.let { return it }
    }
    if (previous.events !== events || previous.treatments !== treatments) {
        medicineError()?.let { return it }
    }
    if (previous.events !== events || previous.vaccinePlans !== vaccinePlans) {
        vaccineError()?.let { return it }
    }
    if (previous.events !== events) {
        healthError()?.let { return it }
    }
    return null
}

enum class Tab(val title: String, val glyph: Glyph) {
    HOME("Hoy", Glyph.HOME), PLAN("Plan", Glyph.CLOCK), HISTORY("Diario", Glyph.BOOK),
    CALENDAR("Calendario", Glyph.CALENDAR), STATS("Datos", Glyph.CHART);

    fun visible(features: Features) = when (this) {
        HOME -> true
        PLAN -> features.plan
        HISTORY -> true
        CALENDAR -> features.calendar
        STATS -> features.statistics
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun App(model: JournalModel, access: AccessModel, verify: (Verification) -> Unit,
                form: SaveableStateHolder) {
    val data = model.journal
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var calendarDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var calendarFromStats by rememberSaveable { mutableStateOf(false) }
    var consultation by rememberSaveable { mutableStateOf(false) }
    var milk by rememberSaveable { mutableStateOf(false) }
    var growth by rememberSaveable { mutableStateOf(false) }
    var medication by rememberSaveable { mutableStateOf(false) }
    var vaccination by rememberSaveable { mutableStateOf(false) }
    var agenda by rememberSaveable { mutableStateOf(false) }
    var noticeVisitId by rememberSaveable { mutableStateOf<String?>(null) }
    val visit = data?.appointments?.find { it.id == model.appointmentId }
    var health by rememberSaveable { mutableStateOf(false) }
    var sleepDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var followToday by rememberSaveable { mutableStateOf(false) }
    var sleepLength by rememberSaveable { mutableIntStateOf(7) }
    var sleepRequest by remember { mutableIntStateOf(0) }
    fun openSleep(date: LocalDate) {
        followToday = date == LocalDate.now()
        sleepDay = date.toEpochDay()
    }
    var reportStart by rememberSaveable { mutableStateOf<Long?>(null) }
    var reportEnd by rememberSaveable { mutableStateOf<Long?>(null) }
    fun openConsultation(start: LocalDate? = null, end: LocalDate? = null) {
        reportStart = start?.toEpochDay()
        reportEnd = end?.toEpochDay()
        consultation = true
    }
    val screenState = rememberSaveableStateHolder()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(model.quickRequest, model.busy, data, model.sheet is Sheet.Welcome) {
        val request = model.quickRequest ?: return@LaunchedEffect
        if (data == null || model.busy || model.sheet is Sheet.Welcome) return@LaunchedEffect
        model.quickRequest = null
        if (!data.accepts(request)) return@LaunchedEffect
        if (model.sheet is Sheet.Guide) {
            if (request.shortcut == Shortcut.HOME) return@LaunchedEffect
            model.sheet = null
        }
        if (model.backups.open) {
            if (request.shortcut != Shortcut.BACKUP) model.error = "Cerrá Copias de seguridad antes de usar este acceso."
        } else if (consultation) {
            model.error = "Volvé al diario o a las estadísticas para usar este acceso."
        } else if (model.sheet != null) {
            model.error = "Hay un formulario abierto. Guardalo o cerralo antes de usar otro acceso."
        } else {
            tab = Tab.HOME
            milk = false
            growth = false
            vaccination = Feature.VACCINE in data.features && request.shortcut.isVaccine
            model.appointmentId = null
            agenda = request.shortcut == Shortcut.APPOINTMENT && Feature.AGENDA in data.features
            health = false
            medication = Feature.MEDICINE in data.features &&
                (request.shortcut == Shortcut.MEDICINE || request.shortcut == Shortcut.OMIT_DOSE)
            sleepDay = null
            sleepLength = 7
            if (request.shortcut == Shortcut.SLEEP) {
                sleepRequest++
                openSleep(LocalDate.now())
            }
            model.handleShortcut(request)
            noticeVisitId = model.appointmentId
        }
    }
    LaunchedEffect(data?.timer?.start) {
        if (data?.timer != null) tab = Tab.HOME
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val nursing = data?.timer?.runningSince != null
    val ticking = nursing || data?.sleep?.let { it.savedAt == null } == true
    LaunchedEffect(lifecycle, ticking) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = System.currentTimeMillis()
                delay(if (ticking) 1000 else 10000)
            }
        }
    }
    LaunchedEffect(model.notice) {
        model.notice?.let {
            snackbar.showSnackbar(it, duration = SnackbarDuration.Short)
            model.notice = null
        }
    }
    BackHandler(milk && model.sheet == null) { milk = false }
    BackHandler(growth && model.sheet == null) { growth = false }
    BackHandler(medication && model.sheet == null) { medication = false }
    BackHandler(vaccination && model.sheet == null) { vaccination = false }
    BackHandler(health && model.sheet == null) { health = false }
    BackHandler(sleepDay != null && model.sheet == null) { sleepDay = null }
    fun closeVisit() {
        model.appointmentId = null
        noticeVisitId = null
    }
    BackHandler(agenda && model.sheet == null) { agenda = false }
    BackHandler(visit != null && model.sheet == null, ::closeVisit)
    val tabs = Tab.entries.filter { data != null && it.visible(data.features) }
    val sheet = model.sheet
    val fullScreen = sheet == Sheet.Customize || sheet == Sheet.Security || sheet is Sheet.CustomizeHome ||
        sheet is Sheet.Welcome || sheet is Sheet.Guide
    val showTabs = !consultation && !milk && !growth && !medication && !vaccination && !health && sleepDay == null &&
        !model.backups.open && !fullScreen && !agenda && visit == null
    BackHandler(tab != Tab.HOME && model.sheet == null && showTabs) {
        tab = if (tab == Tab.CALENDAR && calendarFromStats) Tab.STATS else Tab.HOME
        calendarFromStats = false
    }
    Scaffold(
        modifier = if (nursing) Modifier.keepScreenOn() else Modifier,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (showTabs && tabs.size > 1) BoxWithConstraints(Modifier.fillMaxWidth()) {
                val compact = maxWidth.value / LocalDensity.current.fontScale < 380
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                    tabs.forEach { item ->
                        NavigationBarItem(selected = tab == item, onClick = {
                            calendarFromStats = false
                            tab = item
                        },
                            icon = { Symbol(item.glyph) }, label = {
                                if (compact && item == Tab.CALENDAR) {
                                    Text("Mes", Modifier.semantics { contentDescription = item.title })
                                } else Text(item.title)
                            })
                    }
                }
            }
        }
    ) { insets ->
        Box(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets), contentAlignment = Alignment.TopCenter) {
            if (data == null) {
                if (model.busy) CircularProgressIndicator(Modifier.align(Alignment.Center))
                else Button(onClick = model::load, modifier = Modifier.align(Alignment.Center)) { Text("Reintentar") }
            } else {
                val plan = remember(data, now.date(), ZoneId.systemDefault()) { data.plan() }
                Box(Modifier.widthIn(max = 620.dp).fillMaxSize()) {
                    if (model.sheet == Sheet.Security) {
                        SecurityScreen(access, verify) { model.sheet = Sheet.Settings }
                    } else if (model.sheet == Sheet.Customize) {
                        FeatureScreen(data, model)
                    } else if (sheet is Sheet.CustomizeHome) {
                        HomeSettingsScreen(data, model, sheet) {
                            model.sheet = if (sheet.fromSettings) Sheet.Settings else null
                        }
                    } else if (model.backups.open) {
                        BackupScreen(data, model)
                    } else if (sheet is Sheet.Welcome) {
                        WelcomeScreen(sheet, data, model)
                    } else if (sheet is Sheet.Guide) {
                        GuideScreen(tabs, sheet.fromSettings, close = {
                            model.sheet = if (sheet.fromSettings) Sheet.Settings else null
                        }) {
                            calendarFromStats = false
                            tab = it
                            model.sheet = null
                        }
                    } else if (visit != null) {
                        AppointmentDetail(visit, data, model, now, Feature.AGENDA in data.features || noticeVisitId == visit.id, ::closeVisit)
                    } else if (agenda) {
                        screenState.SaveableStateProvider("agenda") {
                            AgendaScreen(data, model, now) { agenda = false }
                        }
                    } else if (milk) {
                        MilkBankScreen(data, model) { milk = false }
                    } else if (consultation) {
                        ConsultationScreen(data, model, now.date(), reportStart, reportEnd) { consultation = false }
                    } else if (growth) {
                        GrowthScreen(data, model) { growth = false }
                    } else if (medication) {
                        MedicationScreen(data, model, now) { medication = false }
                    } else if (vaccination) {
                        VaccinationScreen(data, model, now.date()) { vaccination = false }
                    } else if (health) {
                        HealthScreen(data, model, now.date()) { health = false }
                    } else if (sleepDay != null) {
                        val date = if (followToday) now.date() else LocalDate.ofEpochDay(sleepDay!!)
                        key(sleepRequest) {
                            SleepScreen(data, model, now, date, sleepLength, ::openSleep) { sleepDay = null }
                        }
                    } else when (tab.takeIf { it in tabs } ?: Tab.HOME) {
                        Tab.HOME -> Home(data, plan, now, model, { milk = true }, { openConsultation() },
                            { sleepLength = 7; openSleep(now.date()) }, { medication = true }, { vaccination = true },
                            { health = true }, { agenda = true }, { growth = true },
                            { openConsultation(now.date().minusDays(6), now.date()) }) { tab = it }
                        Tab.PLAN -> PlanScreen(data, plan, now, model)
                        Tab.HISTORY -> screenState.SaveableStateProvider("diary") {
                            History(data, now, model, { health = true }, { agenda = true }) { openConsultation() }
                        }
                        Tab.CALENDAR -> CalendarScreen(data, now.date(), calendarDay, model,
                            { sleepLength = 7; openSleep(it) }) { calendarDay = it }
                        Tab.STATS -> screenState.SaveableStateProvider("statistics") {
                            StatisticsScreen(data, now.date(), ::openConsultation, { growth = true }, { date, length ->
                                sleepLength = length
                                openSleep(date)
                            }) { day ->
                                calendarDay = day.toEpochDay()
                                calendarFromStats = true
                                tab = Tab.CALENDAR
                            }
                        }
                    }
                }
            }
        }
    }
    if (data != null && sheet != null && !fullScreen) {
        ModalBottomSheet(
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            onDismissRequest = { if (!model.busy) model.sheet = null },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            form.SaveableStateProvider("draft") {
                Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                    .padding(start = 22.dp, end = 22.dp, bottom = 26.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    when (sheet) {
                        is Sheet.Entry -> when {
                            sheet.kind.isPediatric -> PediatricForm(sheet, data, model)
                            sheet.kind == Kind.HEALTH -> HealthForm(sheet, data, model)
                            sheet.kind == Kind.MEDICINE -> DoseForm(sheet, data, model)
                            sheet.kind == Kind.VACCINE && sheet.album -> VaccineAlbumForm(sheet, data, model)
                            sheet.kind == Kind.VACCINE -> VaccineForm(sheet, data, model)
                            else -> EntryForm(sheet, data, model)
                        }
                        is Sheet.TreatmentForm -> TreatmentForm(sheet.edit, data, model)
                        is Sheet.Booking -> BookingForm(sheet, data, model)
                        is Sheet.Contact -> ContactForm(sheet.edit, data, model)
                        is Sheet.Prepare -> PrepareForm(sheet.visit, data, model)
                        is Sheet.Files -> VisitFilesForm(sheet, data, model)
                        is Sheet.VaccinePlanning -> VaccinePlanForm(sheet, data, model)
                        is Sheet.Answer -> AnswerForm(sheet.event, data, model)
                        Sheet.SleepTiming -> SleepTimingForm(data, model)
                        is Sheet.Container -> ContainerForm(sheet.id, data, model)
                        is Sheet.Reserve -> ReserveForm(sheet.id, data, model)
                        is Sheet.Discard -> DiscardForm(sheet.id, data, model)
                        is Sheet.Measurement -> MeasurementForm(sheet, data, model)
                        Sheet.GrowthSettings -> GrowthSettingsForm(data, model)
                        is Sheet.Pick -> PickFeed(sheet, data, model)
                        is Sheet.Start -> StartTimer(sheet.slot, data, model)
                        Sheet.Settings -> SettingsForm(data, model)
                        Sheet.Customize, Sheet.Security, is Sheet.CustomizeHome,
                        is Sheet.Welcome, is Sheet.Guide -> Unit // Full screens above.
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
