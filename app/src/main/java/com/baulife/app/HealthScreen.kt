package com.baulife.app

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val HGreen = Color(0xFF4F9D69)
private val HGreenLight = Color(0xFFE5F3E9)
private val HInk = Color(0xFF55463E)
private val HCream = Color(0xFFFFF7E8)

enum class TreatmentType(val key: String, val title: String) {
    VACCINO("vaccino", "Vaccino"),
    ANTIPARASSITARIO("antiparassitario", "Antiparassitario"),
    SVERMINAZIONE("sverminazione", "Sverminazione")
}

data class Treatment(val type: TreatmentType, val date: LocalDate, val months: Int) {
    val endDate: LocalDate? get() = if (months > 0) date.plusMonths(months.toLong()) else null
}

private val longDate = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ITALIAN)
internal fun mesiTesto(m: Int) = when (m) { 1 -> "1 mese"; else -> "$m mesi" }

internal fun loadTreatments(s: String): List<Treatment> = s.split("|").mapNotNull { e ->
    val p = e.split(";")
    if (p.size != 3) null else runCatching {
        Treatment(TreatmentType.values().first { it.key == p[0] }, LocalDate.parse(p[1]), p[2].toInt())
    }.getOrNull()
}

internal fun serializeTreatments(list: List<Treatment>) =
    list.joinToString("|") { "${it.type.key};${it.date};${it.months}" }

data class WalkEntry(val date: LocalDate, val type: String, val km: Float)

private val shortWalk = DateTimeFormatter.ofPattern("d MMM", Locale.ITALIAN)

internal fun loadWalks(s: String): List<WalkEntry> = s.split("|").mapNotNull { e ->
    val p = e.split(";")
    if (p.size != 3) null else runCatching {
        WalkEntry(LocalDate.parse(p[0]), p[1], p[2].toFloat())
    }.getOrNull()
}

internal fun serializeWalks(list: List<WalkEntry>) =
    list.joinToString("|") { "${it.date};${it.type};${it.km}" }

enum class LifeStage(val title: String, val range: String) {
    CUCCIOLO("Cucciolo", "0-12 mesi"), ADULTO("Adulto", "1-7 anni"), ANZIANO("Anziano", "oltre 7 anni")
}

data class WalkType(val key: String, val title: String, val distance: String, val time: String, val km: Double)

fun walkTypes(stage: LifeStage): List<WalkType> = when (stage) {
    LifeStage.ADULTO -> listOf(
        WalkType("corta", "Corta", "< 1 km", "< 20 min", 0.8),
        WalkType("media", "Media", "1-3 km", "20-45 min", 2.0),
        WalkType("lunga", "Lunga", "> 3 km", "> 45 min", 4.0))
    LifeStage.CUCCIOLO -> listOf(
        WalkType("corta", "Corta", "< 0,5 km", "< 10 min", 0.4),
        WalkType("media", "Media", "0,5-1 km", "10-20 min", 0.8),
        WalkType("lunga", "Lunga", "> 1 km", "> 20 min", 1.3))
    LifeStage.ANZIANO -> listOf(
        WalkType("corta", "Corta", "< 0,8 km", "< 15 min", 0.6),
        WalkType("media", "Media", "0,8-2 km", "15-35 min", 1.4),
        WalkType("lunga", "Lunga", "> 2 km", "> 35 min", 2.5))
}

/** Nuova pagina Salute: contiene SOLO le sezioni A, B, C, E. */
@Composable
fun HealthScreen(dog: Dog, onBack: () -> Unit) {
    val prefs = LocalContext.current.getSharedPreferences("dog_${dog.id}", Context.MODE_PRIVATE)
    // la fase di vita segue l'età scritta nel profilo; se non si capisce, resta quella salvata
    var stage by remember {
        mutableStateOf(stageFromAge(prefs.getString("age", "").orEmpty())
            ?: runCatching { LifeStage.valueOf(prefs.getString("life_stage", "ADULTO")!!) }.getOrDefault(LifeStage.ADULTO))
    }
    // Le passeggiate sono una lista di voci: tu decidi quando registrarle e puoi cancellarle.
    var walks by remember { mutableStateOf(loadWalks(prefs.getString("walks", "") ?: "")) }
    var walkType by remember { mutableStateOf("media") }
    var walkDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var walkKm by remember { mutableStateOf("") }
    var walkError by remember { mutableStateOf<String?>(null) }
    fun saveWalks(lista: List<WalkEntry>) {
        walks = lista.sortedBy { it.date }
        prefs.edit().putString("walks", serializeWalks(walks)).apply()
    }
    val walkTotalKm = walks.sumOf { it.km.toDouble() }
    val walkCounts = mapOf("corta" to walks.count { it.type == "corta" },
        "media" to walks.count { it.type == "media" }, "lunga" to walks.count { it.type == "lunga" })
    var treatments by remember { mutableStateOf(loadTreatments(prefs.getString("treatments", "") ?: "")) }
    var editing by remember { mutableStateOf<Treatment?>(null) }

    Column(Modifier.fillMaxSize().background(HCream).padding(16.dp)) {
        Header("Salute · ${dog.name}", onBack)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            // A. Card benessere settimanale
            item {
                Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text("86", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = HGreen)
                                Text("/100", fontSize = 16.sp, color = HInk, modifier = Modifier.padding(bottom = 6.dp))
                                Spacer(Modifier.width(8.dp))
                                Surface(color = HGreenLight, shape = RoundedCornerShape(50)) {
                                    Text("Ottimo!", color = HGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp))
                                }
                            }
                            Text("Benessere di questa settimana", fontWeight = FontWeight.Bold, color = HInk)
                            Text("Ha completato quasi tutti gli obiettivi di questa settimana", fontSize = 12.sp, color = HInk)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("Passeggiate", "Peso", "Vaccini").forEach { Chip(it) }
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            DogPhoto(dog.id, 0, 84.dp)
                            Text(dog.name, fontWeight = FontWeight.Bold, color = HInk)
                            val breed = prefs.getString("breed", "").orEmpty()
                            val age = prefs.getString("age", "").orEmpty()
                            val info = listOf(breed, age).filter { it.isNotBlank() }.joinToString(", ")
                            if (info.isNotBlank()) Text(info, fontSize = 11.sp, color = HInk)
                        }
                    }
                }
            }
            // B. Fase di vita
            item {
                SectionTitle("Fase di vita", "Seleziona l'età di ${dog.name}")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LifeStage.values().forEach { s ->
                        SelectCard(s == stage, Modifier.weight(1f), onClick = {
                            stage = s; prefs.edit().putString("life_stage", s.name).apply()
                        }) {
                            Text(s.title, fontWeight = FontWeight.Bold, color = HInk)
                            Text(s.range, fontSize = 12.sp, color = HInk)
                        }
                    }
                }
            }
            // C. Passeggiate
            item {
                SectionTitle("Passeggiate", "Scegli il tipo, la data e la distanza percorsa")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    walkTypes(stage).forEach { w ->
                        SelectCard(w.key == walkType, Modifier.weight(1f), onClick = { walkType = w.key }) {
                            Text(w.title, fontWeight = FontWeight.Bold, color = HInk)
                            Text(w.distance, fontSize = 12.sp, color = HInk)
                            Text(w.time, fontSize = 12.sp, color = HInk)
                            val n = walkCounts[w.key] ?: 0
                            if (n > 0) Text(if (n == 1) "1 fatta" else "$n fatte",
                                fontSize = 12.sp, color = HGreen, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(walkDate, { walkDate = it; walkError = null },
                        label = { Text("Data (AAAA-MM-GG)", fontSize = 11.sp) }, singleLine = true,
                        shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1.3f))
                    OutlinedTextField(walkKm, { walkKm = it; walkError = null },
                        label = { Text("km", fontSize = 11.sp) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(6.dp))
                walkError?.let { Text(it, color = Color(0xFFD64545), fontSize = 12.sp) }
                Button(onClick = {
                    val d = runCatching { LocalDate.parse(walkDate.trim()) }.getOrNull()
                    val standard = walkTypes(stage).firstOrNull { it.key == walkType }
                    val km = walkKm.replace(',', '.').toFloatOrNull() ?: standard?.km?.toFloat()
                    when {
                        d == null -> walkError = "Data non valida: usa il formato AAAA-MM-GG."
                        km == null || km <= 0f -> walkError = "Inserisci i km percorsi."
                        else -> {
                            saveWalks(walks + WalkEntry(d, walkType, km))
                            walkKm = ""; walkError = null
                        }
                    }
                }, colors = ButtonDefaults.buttonColors(containerColor = HGreen), modifier = Modifier.fillMaxWidth()) {
                    Text("Registra passeggiata del ${runCatching { LocalDate.parse(walkDate.trim()) }.getOrNull()?.format(shortWalk) ?: walkDate}",
                        fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                Spacer(Modifier.height(12.dp))
                Text("Obiettivo settimanale: 5 passeggiate", fontSize = 13.sp, color = HInk)
                Spacer(Modifier.height(6.dp))
                val total = walks.size
                LinearProgressIndicator(progress = { (total / 5f).coerceAtMost(1f) },
                    modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)),
                    color = HGreen, trackColor = HGreenLight)
                Text("$total di 5 completate, ${String.format("%.1f", walkTotalKm).replace('.', ',')} km totali",
                    fontSize = 13.sp, color = HInk, modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(10.dp))
                if (walks.isEmpty()) Text("Nessuna passeggiata registrata.", fontSize = 13.sp, color = HInk)
                else {
                    Text("Passeggiate registrate", fontWeight = FontWeight.Bold, color = HInk)
                    Spacer(Modifier.height(6.dp))
                    walks.sortedByDescending { it.date }.forEach { w ->
                        val tipo = walkTypes(stage).firstOrNull { it.key == w.type }
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (w.type == "lunga") Icons.Default.DirectionsWalk
                                 else Icons.Default.Pets, null, tint = HGreen, modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(tipo?.title ?: w.type, fontWeight = FontWeight.Bold, color = HInk)
                                Text("${w.date.format(longDate)} · ${String.format("%.1f", w.km).replace('.', ',')} km",
                                    fontSize = 12.sp, color = HInk)
                            }
                            TextButton(onClick = { saveWalks(walks - w) }) {
                                Text("Elimina", fontSize = 12.sp, color = Color(0xFFD64545))
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
            item {
                SectionTitle("Trattamenti","Registra vaccino, antiparassitario e sverminazione: l'app conta la copertura.")
                TreatmentForm(dog, editing) { treatments = it; editing = null }
            }
            // E. Salute: vaccino, antiparassitario, sverminazione, con copertura calcolata
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Promemoria salute", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = HInk)
                    Text("${treatments.size} in archivio", fontSize = 12.sp, color = HInk)
                }
                Spacer(Modifier.height(6.dp))
                if (treatments.isEmpty())
                    Text("Nessun trattamento registrato. Aggiungine uno qui sopra.", fontSize = 13.sp, color = HInk)
                editing?.let { t ->
                    Text("Modifica in corso: ${t.type.title} del ${t.date.format(longDate)} — compila la scheda qui sopra.",
                        fontSize = 12.sp, color = HGreen)
                }
                treatments.sortedBy { it.date }.forEach { t ->
                    val fine = t.endDate
                    val giorni = if (fine != null) ChronoUnit.DAYS.between(LocalDate.now(), fine) else null
                    val scaduto = giorni != null && giorni < 0
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(
                        containerColor = if (scaduto) Color(0xFFFBEAEA) else Color.White)) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (t.type.key == "vaccino") Icons.Default.Vaccines
                                 else if (t.type.key == "antiparassitario") Icons.Default.BugReport
                                 else Icons.Default.Medication,
                                null, tint = if (scaduto) Color(0xFFD64545) else HGreen, modifier = Modifier.size(30.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(t.type.title, fontWeight = FontWeight.Bold, color = HInk)
                                Text("Somministrato il ${t.date.format(longDate)}", fontSize = 12.sp, color = HInk)
                                Text(if (t.months > 0) "Copertura: ${mesiTesto(t.months)}" else "Nessuna copertura indicata",
                                    fontSize = 12.sp, color = HInk)
                                if (fine != null) {
                                    Text("Copre fino al ${fine.format(longDate)}", fontSize = 12.sp, color = HInk)
                                    Text(
                                        when {
                                            giorni!! < 0 -> "Scaduto da ${-giorni} giorni"
                                            giorni == 0L -> "Scade oggi"
                                            else -> "Mancano $giorni giorni"
                                        },
                                        fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                        color = if (scaduto) Color(0xFFD64545) else HGreen)
                                }
                            }
                            TextButton(onClick = { editing = t }) { Text("Modifica", fontSize = 12.sp) }
                            TextButton(onClick = {
                                val lista = treatments - t
                                prefs.edit().putString("treatments", serializeTreatments(lista)).apply()
                                treatments = lista
                            }) { Text("Elimina", fontSize = 12.sp, color = Color(0xFFD64545)) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable private fun Chip(text: String) = Surface(color = HGreenLight, shape = RoundedCornerShape(50)) {
    Text(text, fontSize = 11.sp, color = HGreen, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
}

@Composable private fun SectionTitle(title: String, subtitle: String) {
    Text(title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = HInk)
    Text(subtitle, fontSize = 13.sp, color = HInk, modifier = Modifier.padding(bottom = 8.dp))
}

@Composable private fun SelectCard(selected: Boolean, modifier: Modifier, onClick: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier.clickable { onClick() }, shape = RoundedCornerShape(16.dp),
        border = if (selected) BorderStroke(2.dp, HGreen) else BorderStroke(1.dp, Color(0x22000000)),
        colors = CardDefaults.cardColors(containerColor = if (selected) HGreenLight else Color.White)) {
        Box(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(10.dp), content = content)
            if (selected) Icon(Icons.Default.CheckCircle, "Selezionato", tint = HGreen,
                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(18.dp))
        }
    }
}


/** Form per aggiungere un trattamento; con "Modifica" riempie i campi e salva sopra quello scelto. */
@Composable
private fun TreatmentForm(dog: Dog, editing: Treatment?, onSaved: (List<Treatment>) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = context.getSharedPreferences("dog_${dog.id}", Context.MODE_PRIVATE)
    var type by remember(editing) { mutableStateOf(editing?.type ?: TreatmentType.VACCINO) }
    var date by remember(editing) { mutableStateOf(editing?.date?.toString() ?: LocalDate.now().toString()) }
    var months by remember(editing) { mutableStateOf(editing?.months?.takeIf { it > 0 }?.toString() ?: "") }
    var error by remember(editing) { mutableStateOf<String?>(null) }
    val tutti = loadTreatments(prefs.getString("treatments", "") ?: "")

    fun salva() {
        val d = runCatching { LocalDate.parse(date.trim()) }.getOrNull()
        val m = if (months.isBlank()) 0 else months.trim().toIntOrNull()
        when {
            d == null -> error = "Data non valida: usa il formato AAAA-MM-GG."
            m == null || m < 0 || m > 120 -> error = "Periodo di copertura non valido (0-120 mesi)."
            else -> {
                val nuovo = Treatment(type, d, m)
                val lista = (tutti.filter { it != editing } + nuovo)
                prefs.edit().putString("treatments", serializeTreatments(lista)).apply()
                onSaved(lista)
                months = ""; date = LocalDate.now().toString(); error = null
            }
        }
    }

    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (editing == null) "Aggiungi un trattamento" else "Modifica trattamento",
                fontWeight = FontWeight.Bold, color = HInk)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TreatmentType.values().forEach { t ->
                    FilterChip(selected = t == type, onClick = { type = t },
                        label = { Text(t.title, fontSize = 11.sp) })
                }
            }
            TreatmentField("Data di somministrazione (AAAA-MM-GG)", date) { date = it }
            TreatmentField("Periodo di copertura in mesi (0 se non serve)", months) { months = it }
            val d = runCatching { LocalDate.parse(date.trim()) }.getOrNull()
            val m = months.trim().toIntOrNull()
            if (d != null && m != null && m > 0) {
                val fine = d.plusMonths(m.toLong())
                Text("L'app conta la copertura: fino al ${fine.format(longDate)}", color = HGreen, fontSize = 12.sp)
            }
            error?.let { Text(it, color = Color(0xFFD64545), fontSize = 12.sp) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { salva() }, colors = ButtonDefaults.buttonColors(containerColor = HGreen),
                    modifier = Modifier.weight(1f)) { Text(if (editing == null) "Aggiungi" else "Salva modifica") }
                if (editing != null) TextButton(onClick = {
                    months = ""; date = LocalDate.now().toString(); error = null
                    onSaved(tutti)
                }) { Text("Annulla") }
            }
        }
    }
}

@Composable
private fun TreatmentField(label: String, value: String, onValue: (String) -> Unit) {
    OutlinedTextField(value, onValue, label = { Text(label, fontSize = 12.sp) }, modifier = Modifier.fillMaxWidth(),
        singleLine = true, shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(keyboardType = if (label.startsWith("Periodo")) KeyboardType.Number else KeyboardType.Text))
}
