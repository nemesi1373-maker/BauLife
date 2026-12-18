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

private val HGreen = Color(0xFF4F9D69)
private val HGreenLight = Color(0xFFE5F3E9)
private val HInk = Color(0xFF55463E)
private val HCream = Color(0xFFFFF7E8)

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

data class HealthReminder(val key: String, val icon: ImageVector, val name: String, val desc: String, val inDays: String, val date: String)

private val reminders = listOf(
    HealthReminder("vaccini", Icons.Default.Vaccines, "Vaccini", "Richiamo annuale", "Tra 12 giorni", "21 mag"),
    HealthReminder("antiparassitario", Icons.Default.BugReport, "Antiparassitario", "Trattamento mensile", "Tra 5 giorni", "14 mag"),
    HealthReminder("sverminazione", Icons.Default.Medication, "Sverminazione", "Trattamento trimestrale", "Tra 24 giorni", "2 giu"))

/** Nuova pagina Salute: contiene SOLO le sezioni A, B, C, E. */
@Composable
fun HealthScreen(dog: Dog, onBack: () -> Unit) {
    val prefs = LocalContext.current.getSharedPreferences("dog_${dog.id}", Context.MODE_PRIVATE)
    // la fase di vita segue l'età scritta nel profilo; se non si capisce, resta quella salvata
    var stage by remember {
        mutableStateOf(stageFromAge(prefs.getString("age", "").orEmpty())
            ?: runCatching { LifeStage.valueOf(prefs.getString("life_stage", "ADULTO")!!) }.getOrDefault(LifeStage.ADULTO))
    }
    // Valori iniziali come da specifica (2 corte, 1 media, 1 lunga = 4 di 5, 12,6 km)
    var walkCounts by remember { mutableStateOf(mapOf(
        "corta" to prefs.getInt("walk_corta", 2), "media" to prefs.getInt("walk_media", 1), "lunga" to prefs.getInt("walk_lunga", 1))) }
    var totalKm by remember { mutableStateOf(prefs.getFloat("walk_km", 12.6f)) }
    var selectedWalk by remember { mutableStateOf("media") }
    var done by remember { mutableStateOf(reminders.filter { prefs.getBoolean("rem_done_${it.key}", false) }.map { it.key }.toSet()) }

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
                SectionTitle("Passeggiate", "Obiettivo settimanale: 5 passeggiate")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    walkTypes(stage).forEach { w ->
                        SelectCard(w.key == selectedWalk, Modifier.weight(1f), onClick = { selectedWalk = w.key }) {
                            Text(w.title, fontWeight = FontWeight.Bold, color = HInk)
                            Text(w.distance, fontSize = 12.sp, color = HInk)
                            Text(w.time, fontSize = 12.sp, color = HInk)
                            val n = walkCounts[w.key] ?: 0
                            if (stage == LifeStage.ADULTO || n > 0)
                                Text(if (n == 1) "1 fatta" else "$n fatte", fontSize = 12.sp, color = HGreen, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                val total = walkCounts.values.sum()
                LinearProgressIndicator(progress = { (total / 5f).coerceAtMost(1f) },
                    modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)),
                    color = HGreen, trackColor = HGreenLight)
                Text("$total di 5 completate, ${String.format("%.1f", totalKm).replace('.', ',')} km totali",
                    fontSize = 13.sp, color = HInk, modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(8.dp))
                Button(onClick = {
                    val w = walkTypes(stage).first { it.key == selectedWalk }
                    walkCounts = walkCounts + (w.key to (walkCounts[w.key] ?: 0) + 1)
                    totalKm += w.km.toFloat()
                    prefs.edit().putInt("walk_${w.key}", walkCounts[w.key]!!).putFloat("walk_km", totalKm).apply()
                }, colors = ButtonDefaults.buttonColors(containerColor = HGreen), modifier = Modifier.fillMaxWidth()) {
                    Text("+ Registra passeggiata", fontWeight = FontWeight.Bold)
                }
            }
            // E. Promemoria salute
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Promemoria salute", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = HInk)
                    TextButton(onClick = { }) { Text("Tutti", color = HGreen) }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    reminders.forEach { r ->
                        val isDone = r.key in done
                        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(
                            containerColor = if (isDone) HGreenLight else Color.White)) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(if (isDone) Icons.Default.CheckCircle else r.icon, null,
                                    tint = HGreen, modifier = Modifier.size(32.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(r.name, fontWeight = FontWeight.Bold, color = HInk)
                                    Text(r.desc, fontSize = 12.sp, color = HInk)
                                    Text(if (isDone) "Completato" else "${r.inDays}, ${r.date}", fontSize = 12.sp,
                                        color = if (isDone) HGreen else Color(0xFFB85F59))
                                }
                                if (!isDone) OutlinedButton(onClick = {
                                    done = done + r.key; prefs.edit().putBoolean("rem_done_${r.key}", true).apply()
                                }) { Text("Segna come fatto", fontSize = 11.sp, color = HGreen) }
                            }
                        }
                    }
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
