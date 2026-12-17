package com.marting94.registrobebe

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
private fun MeasureField(label: String, value: String, decimal: Boolean, example: String, update: (String) -> Unit) {
    OutlinedTextField(value, update, Modifier.fillMaxWidth(), singleLine = true,
        label = { Text(label) }, placeholder = { Text(example) },
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number))
}

@Composable
internal fun MeasurementForm(sheet: Sheet.Measurement, data: Journal, model: JournalModel) {
    val original = sheet.editDay?.let { day -> data.growth.find { it.day == day } ?: return }
    val born = data.profile.birthDate
    var date by rememberSaveable { mutableStateOf(original?.date ?: if (sheet.atBirth && born != null) born else LocalDate.now()) }
    var weight by rememberSaveable { mutableStateOf(original?.grams?.toString().orEmpty()) }
    var height by rememberSaveable { mutableStateOf(original?.heightMm?.let(::cmInput).orEmpty()) }
    var head by rememberSaveable { mutableStateOf(original?.headMm?.let(::cmInput).orEmpty()) }
    var posture by rememberSaveable { mutableStateOf(original?.posture) }
    var delete by remember { mutableStateOf(false) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    val check = GrowthCheck(date.toEpochDay(), parseGrams(weight), parseMm(height), parseMm(head),
        posture.takeIf { height.isNotBlank() })
    val duplicate = data.growth.find { it.day == check.day && it.day != sheet.editDay }
    val error = when {
        date > LocalDate.now() -> "Elegí una fecha que ya haya pasado."
        date < (born ?: date) -> "La fecha del control es anterior al nacimiento."
        duplicate != null -> "Ya hay un control en esta fecha. Podés editarlo desde el historial."
        weight.isNotBlank() && check.grams == null -> "Ingresá el peso en gramos enteros, por ejemplo 3250."
        height.isNotBlank() && check.heightMm == null -> "Ingresá la talla en cm con hasta un decimal, por ejemplo 50,5."
        head.isNotBlank() && check.headMm == null -> "Ingresá el perímetro en cm con hasta un decimal, por ejemplo 34,5."
        else -> check.error()
    }
    Heading(when {
        original != null -> "Editar control"
        sheet.atBirth -> "Medidas al nacer"
        else -> "Nuevo control"
    })
    if (sheet.atBirth && born != null) Hint("Nacimiento · ${date.format(reportDate)}")
    else {
        Hint(if (sheet.atBirth) "Fecha de nacimiento · Se guardará también en el perfil." else "Fecha del control")
        DayButton(date, date.format(reportDate), Modifier.fillMaxWidth().heightIn(min = 48.dp)) { date = it }
    }
    if (born == date && !sheet.atBirth) Hint("Se mostrará como control al nacer.")
    Hint("Completá solo las medidas que tengas.")
    MeasureField("Peso (g)", weight, false, "3250") { weight = it }
    check.grams?.let { Hint(kilos(it)) }
    MeasureField("Talla (cm)", height, true, "50,5") { height = it }
    if (height.isNotBlank()) {
        Hint("Posición al medir la talla")
        Options(Posture.entries.map { it.label } + "No sé", posture?.label ?: "No sé") { selected ->
            posture = Posture.entries.find { it.label == selected }
        }
    }
    MeasureField("Perímetro cefálico (cm)", head, true, "34,5") { head = it }
    if (error != null && (attempted || duplicate != null)) Text(error, color = MaterialTheme.colorScheme.error)
    Primary(if (original == null) "Guardar control" else "Guardar cambios", enabled = !model.busy) {
        attempted = true
        if (error == null) model.save(data.withCheck(check, sheet.editDay, sheet.atBirth), "Control guardado")
    }
    if (original != null) {
        TextButton(onClick = { delete = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Eliminar control", color = MaterialTheme.colorScheme.error)
        }
        if (delete) Confirm("¿Eliminar este control?", "Se quitarán las medidas del ${original.date.format(reportDate)} y se actualizarán las variaciones.",
            "Eliminar", { delete = false }) {
            delete = false
            model.save(data.copy(growth = data.growth - original), "Control eliminado")
        }
    }
}

@Composable
internal fun GrowthSettingsForm(data: Journal, model: JournalModel) {
    val profile = data.profile
    var birth by rememberSaveable { mutableStateOf(profile.birthDate) }
    var term by rememberSaveable { mutableStateOf(profile.growthTable != null) }
    var table by rememberSaveable { mutableStateOf(profile.growthTable) }
    val valid = !term || (birth != null && table != null)
    Heading("Curvas de la OMS")
    Hint("Son opcionales. Usan la edad en días desde el nacimiento. Podés registrar y consultar las medidas sin activarlas.")
    Hint("Fecha de nacimiento del perfil")
    DayButton(birth, birth?.format(reportDate) ?: "Elegir fecha", Modifier.fillMaxWidth().heightIn(min = 48.dp)) { birth = it }
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).toggleable(term, role = Role.Checkbox) { term = it },
        verticalAlignment = Alignment.CenterVertically) {
        Checkbox(term, onCheckedChange = null)
        Spacer(Modifier.width(10.dp))
        Text("Nació a término y quiero ver las curvas")
    }
    if (term) {
        Hint("Elegí la tabla de referencia")
        Options(GrowthTable.entries.map { it.label }, table?.label) { name ->
            table = GrowthTable.entries.first { it.label == name }
        }
        if (!valid) Hint("Completá la fecha de nacimiento y elegí una tabla para activar las curvas.")
    }
    Hint("Se muestran referencias del nacimiento a los 5 años. La app no calcula la edad corregida por prematuridad.")
    Hint("Un percentil indica la posición respecto de la tabla para esa edad. Consultá la evolución con pediatría.")
    Primary("Guardar preferencias", enabled = valid && !model.busy) {
        model.save(data.copy(profile = profile.copy(birth = birth?.toString().orEmpty(), growthTable = table.takeIf { term })),
            "Preferencias guardadas")
    }
    Hint("Fuente · OMS, Patrones de crecimiento infantil (2006 y 2007). Tablas diarias consultadas el 17/12/2026. Cálculos de Registro Bebé.")
}
