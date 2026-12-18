package com.baulife.app

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.IsoFields
import java.util.Locale

private val WInk = Color(0xFF55463E)
private val WCaramel = Color(0xFFB98252)
private val shortFmt = DateTimeFormatter.ofPattern("d MMM", Locale.ITALIAN)
private val longFmt = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ITALIAN)
private fun kg(v: Float) = String.format(Locale.ITALIAN, "%.1f kg", v)

// ---------------------------------------------------------------------------
// 2. CONTROLLO SETTIMANALE DEL PESO
// Salvataggio: prefs "dog_<id>" chiave "weights" = "AAAA-MM-GG;kg|AAAA-MM-GG;kg"
// ---------------------------------------------------------------------------
data class WeightEntry(val date: LocalDate, val kg: Float)

private fun loadWeights(s: String) = s.split("|").mapNotNull { e ->
    val p = e.split(";"); if (p.size != 2) null
    else runCatching { WeightEntry(LocalDate.parse(p[0]), p[1].toFloat()) }.getOrNull()
}.sortedBy { it.date }

private fun weekKey(d: LocalDate) = d.get(IsoFields.WEEK_BASED_YEAR) * 100 + d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)

@Composable
fun WeightSection(dog: Dog) {
    val prefs = LocalContext.current.getSharedPreferences("dog_${dog.id}", Context.MODE_PRIVATE)
    var entries by remember { mutableStateOf(loadWeights(prefs.getString("weights", "") ?: "")) }
    fun save(list: List<WeightEntry>) {
        entries = list.sortedBy { it.date }
        prefs.edit().putString("weights", entries.joinToString("|") { "${it.date};${it.kg}" }).apply()
    }
    var input by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<WeightEntry?>(null) }
    var range by remember { mutableStateOf("Complessivo") }
    val thisWeekDone = entries.any { weekKey(it.date) == weekKey(LocalDate.now()) }

    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Controllo settimanale del peso", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = WInk)
            Text(if (thisWeekDone) "Pesata di questa settimana già registrata ✓" else "Registra la pesata di questa settimana",
                fontSize = 13.sp, color = WInk)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(input, { input = it }, label = { Text("Peso (kg)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                Button(onClick = {
                    val v = input.replace(',', '.').toFloatOrNull()
                    when {
                        v == null || v <= 0f || v > 120f -> message = "Inserisci un peso valido."
                        thisWeekDone -> message = "Questa settimana hai già pesato ${dog.name}: modifica la pesata nello storico."
                        else -> { save(entries + WeightEntry(LocalDate.now(), v)); input = ""; message = "Pesata salvata." }
                    }
                }, colors = ButtonDefaults.buttonColors(containerColor = WCaramel)) { Text("Salva") }
            }
            message?.let { Text(it, fontSize = 12.sp, color = WCaramel) }

            if (entries.isNotEmpty()) {
                RangeTabs(listOf("Settimanale", "Mensile", "Complessivo"), range) { range = it }
                val points = when (range) {
                    // ultime 8 settimane, un punto per pesata
                    "Settimanale" -> entries.filter { it.date >= LocalDate.now().minusWeeks(8) }
                        .map { ChartPoint("S${it.date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)}\n", it.kg, kg(it.kg), WCaramel) }
                        .let { list -> list.mapIndexed { i, p -> p.copy(xLabel = "S" + entries.filter { it.date >= LocalDate.now().minusWeeks(8) }[i].let { e -> "${e.date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)} · ${e.date.format(shortFmt)}" }) } }
                    // media per mese
                    "Mensile" -> entries.groupBy { it.date.withDayOfMonth(1) }.toSortedMap().map { (m, l) ->
                        val avg = l.map { it.kg }.average().toFloat()
                        ChartPoint(m.format(DateTimeFormatter.ofPattern("MMM yy", Locale.ITALIAN)), avg, kg(avg), WCaramel) }
                    else -> entries.map { ChartPoint(it.date.format(shortFmt), it.kg, kg(it.kg), WCaramel) }
                }
                if (points.isEmpty()) Text("Nessuna pesata nelle ultime 8 settimane.", fontSize = 12.sp, color = WInk)
                else LineChart(points, WCaramel, yUnit = " kg")
                if (entries.size >= 2) {
                    val diff = entries.last().kg - entries[entries.size - 2].kg
                    Text("Variazione dall'ultima pesata: ${if (diff >= 0) "+" else ""}${kg(diff)}", fontSize = 13.sp, color = WInk)
                }
                Text("Storico pesate", fontWeight = FontWeight.Bold, color = WInk)
                entries.reversed().forEach { e ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(kg(e.kg), fontWeight = FontWeight.Bold, color = WInk)
                            Text("Settimana ${e.date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)} · ${e.date.format(longFmt)}", fontSize = 12.sp, color = WInk)
                        }
                        TextButton(onClick = { editing = e }) { Text("Modifica") }
                        TextButton(onClick = { save(entries - e) }) { Text("Elimina", color = Color(0xFFB85F59)) }
                    }
                    HorizontalDivider()
                }
            }
        }
    }

    editing?.let { e ->
        var newKg by remember(e) { mutableStateOf(e.kg.toString().replace('.', ',')) }
        var newDate by remember(e) { mutableStateOf(e.date.toString()) }
        AlertDialog(onDismissRequest = { editing = null },
            title = { Text("Modifica pesata") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(newKg, { newKg = it }, label = { Text("Peso (kg)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(newDate, { newDate = it }, label = { Text("Data (AAAA-MM-GG)") }, singleLine = true)
            } },
            confirmButton = { TextButton(onClick = {
                val v = newKg.replace(',', '.').toFloatOrNull()
                val d = runCatching { LocalDate.parse(newDate) }.getOrNull()
                if (v != null && v > 0f && d != null) { save(entries - e + WeightEntry(d, v)); editing = null }
            }) { Text("Salva") } },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Annulla") } })
    }
}

// ---------------------------------------------------------------------------
// 3. MONITORAGGIO DEL GRADO DI APPETITO
// Salvataggio: chiave "appetite" = "AAAA-MM-GG;livello;note" separati da "\n"
// ---------------------------------------------------------------------------
enum class Appetite(val level: Int, val emoji: String, val title: String, val desc: String, val color: Color) {
    SCARSO(1, "🔴", "Scarso", "Mangia poco o rifiuta il cibo", Color(0xFFD64545)),
    RIDOTTO(2, "🟠", "Ridotto", "Mangia meno del solito", Color(0xFFEE8A2E)),
    NORMALE(3, "🟡", "Normale", "Mangia regolarmente", Color(0xFFE3B900)),
    OTTIMO(4, "🟢", "Ottimo", "Mangia con entusiasmo e termina la razione", Color(0xFF4F9D69));
    companion object { fun of(l: Int) = values().first { it.level == l } }
}

data class AppetiteEntry(val date: LocalDate, val appetite: Appetite, val note: String)

private fun loadAppetite(s: String) = s.split("\n").mapNotNull { line ->
    val p = line.split(";", limit = 3); if (p.size < 2) null
    else runCatching { AppetiteEntry(LocalDate.parse(p[0]), Appetite.of(p[1].toInt()), p.getOrElse(2) { "" }) }.getOrNull()
}.sortedBy { it.date }

@Composable
fun AppetiteSection(dog: Dog) {
    val prefs = LocalContext.current.getSharedPreferences("dog_${dog.id}", Context.MODE_PRIVATE)
    var entries by remember { mutableStateOf(loadAppetite(prefs.getString("appetite", "") ?: "")) }
    fun save(list: List<AppetiteEntry>) {
        entries = list.sortedBy { it.date }
        prefs.edit().putString("appetite", entries.joinToString("\n") {
            "${it.date};${it.appetite.level};${it.note.replace("\n", " ")}" }).apply()
    }
    val today = LocalDate.now()
    val todayEntry = entries.firstOrNull { it.date == today }
    var chosen by remember { mutableStateOf(todayEntry?.appetite) }
    var note by remember { mutableStateOf(todayEntry?.note ?: "") }
    var range by remember { mutableStateOf("7 giorni") }

    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Appetito di oggi", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = WInk)
            Text("Come ha mangiato ${dog.name} oggi?", fontSize = 13.sp, color = WInk)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Appetite.values().forEach { a ->
                    val sel = chosen == a
                    Card(Modifier.weight(1f).clickable { chosen = a }, shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(if (sel) 3.dp else 1.dp, if (sel) a.color else Color(0x22000000)),
                        colors = CardDefaults.cardColors(containerColor = if (sel) a.color.copy(alpha = 0.15f) else Color.White)) {
                        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(28.dp).clip(CircleShape).background(a.color))
                            Text(a.title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = WInk, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
            chosen?.let { Text("${it.emoji} ${it.title}: ${it.desc}", fontSize = 13.sp, color = WInk) }
            OutlinedTextField(note, { note = it }, label = { Text("Note (facoltative)") }, modifier = Modifier.fillMaxWidth())
            Button(onClick = {
                chosen?.let { a -> save(entries.filter { it.date != today } + AppetiteEntry(today, a, note.trim())) }
            }, enabled = chosen != null, colors = ButtonDefaults.buttonColors(containerColor = WCaramel),
                modifier = Modifier.fillMaxWidth()) {
                Text(if (todayEntry == null) "Salva rilevazione di oggi" else "Aggiorna rilevazione di oggi")
            }

            if (entries.isNotEmpty()) {
                Text("Andamento dell'appetito", fontWeight = FontWeight.Bold, color = WInk)
                RangeTabs(listOf("7 giorni", "30 giorni", "Tutto"), range) { range = it }
                val from = when (range) { "7 giorni" -> today.minusDays(6); "30 giorni" -> today.minusDays(29); else -> LocalDate.MIN }
                val shown = entries.filter { it.date >= from }
                if (shown.isEmpty()) Text("Nessuna rilevazione nel periodo.", fontSize = 12.sp, color = WInk)
                else {
                    LineChart(shown.map { ChartPoint(it.date.format(shortFmt), it.appetite.level.toFloat(), it.appetite.emoji, it.appetite.color) },
                        Color(0xFF9E9E9E), yFixed = 0.5f to 4.5f,
                        yTickLabels = mapOf(1f to "Scarso", 2f to "Ridotto", 3f to "Normale", 4f to "Ottimo"))
                    // Riepilogo per colore nel periodo
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Appetite.values().forEach { a -> Text("${a.emoji} ${shown.count { it.appetite == a }}", fontSize = 13.sp, color = WInk) }
                    }
                }
                Text("Storico rilevazioni", fontWeight = FontWeight.Bold, color = WInk)
                entries.reversed().forEach { e ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(14.dp).clip(CircleShape).background(e.appetite.color))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text("${e.date.format(longFmt)} · ${e.appetite.title}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = WInk)
                            if (e.note.isNotBlank()) Text(e.note, fontSize = 12.sp, color = WInk)
                        }
                        TextButton(onClick = { save(entries - e) }) { Text("Elimina", color = Color(0xFFB85F59)) }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun RangeTabs(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { o ->
            FilterChip(selected = o == selected, onClick = { onSelect(o) }, label = { Text(o, fontSize = 12.sp) })
        }
    }
}
