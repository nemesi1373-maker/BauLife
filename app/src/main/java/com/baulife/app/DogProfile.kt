package com.baulife.app

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import kotlin.math.roundToInt

private val PInk = Color(0xFF55463E)
private val PGreen = Color(0xFF4F9D69)

/** File della foto del cane, salvata nella memoria interna dell'app (una per cane). */
fun dogPhotoFile(context: Context, dogId: String) = File(context.filesDir, "dog_photo_$dogId.jpg")

/** Copia la foto scelta nella memoria dell'app, ridimensionandola per non occupare troppo spazio. */
private fun saveDogPhoto(context: Context, dogId: String, uri: Uri): Boolean = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1200) sample *= 2
    val bmp = context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: return false
    dogPhotoFile(context, dogId).outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, it) }
    true
}.getOrDefault(false)

/** Foto rotonda del cane: usa quella scelta dall'utente, altrimenti l'immagine predefinita. */
@Composable
fun DogPhoto(dogId: String, version: Int, size: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap = remember(dogId, version) {
        val f = dogPhotoFile(context, dogId)
        if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
    }
    val m = modifier.size(size).clip(CircleShape)
    if (bitmap != null) Image(bitmap, "Foto del cane", m, contentScale = ContentScale.Crop)
    else Image(painterResource(R.drawable.baulife_dog), "Foto del cane", m, contentScale = ContentScale.Crop)
}

/**
 * Converte l'età scritta a mano nella fase di vita.
 * Accetta: "8 mesi", "mesi 8", "8m", "2 anni", "18 mesi", "1,5 anni",
 * "2 anni e 6 mesi", "3", "24". Restituisce null se non riesce a capire.
 */
fun stageFromAge(text: String): LifeStage? {
    val t = text.trim().lowercase()
    if (t.isEmpty()) return null
    fun numero(prima: Boolean): Float? {
        val m = if (prima) Regex("(\\d+(?:[.,]\\d+)?)\\s*(?:anni?|anno|mesi?|mese|m\\b|a\\b)")
                  .find(t)
                else Regex("(?:anni?|anno|mesi?|mese)\\s*(\\d+(?:[.,]\\d+)?)").find(t)
        return m?.groupValues?.get(1)?.replace(',', '.')?.toFloatOrNull()
    }
    val valore: Float; val inMesi: Boolean
    when {
        t.contains("mes") || t.endsWith(" m") || t.endsWith("m") -> {
            val v = numero(true) ?: numero(false) ?: return null
            // "2 anni e 6 mesi": se ci sono anche gli anni, si somma
            val anni = Regex("(\\d+(?:[.,]\\d+)?)\\s*anni?").find(t)?.groupValues?.get(1)?.replace(',', '.')?.toFloatOrNull()
            valore = (anni ?: 0f) + v; inMesi = true
        }
        t.contains("ann") || t.endsWith(" a") -> {
            valore = numero(true) ?: numero(false) ?: return null; inMesi = false
        }
        else -> {
            val v = Regex("(\\d+(?:[.,]\\d+)?)").find(t)?.groupValues?.get(1)?.replace(',', '.')?.toFloatOrNull()
                ?: return null
            // numero senza unità: oltre 7 sono mesi (cucciolo), altrimenti anni
            valore = v; inMesi = v <= 16f
        }
    }
    if (valore <= 0f) return null
    val mesi = if (inMesi) valore.roundToInt() else (valore * 12f).roundToInt()
    return when {
        mesi <= 12 -> LifeStage.CUCCIOLO
        mesi < 84 -> LifeStage.ADULTO
        else -> LifeStage.ANZIANO
    }
}

/**
 * Scheda profilo: foto (tocca per cambiarla), razza ed età.
 * Salvando l'età, la fase di vita si seleziona da sola.
 * Salva in prefs "dog_<id>": "breed", "age" e "life_stage".
 * onChanged viene chiamato dopo ogni salvataggio, per aggiornare le altre schermate.
 */
@Composable
fun DogProfileSection(dog: Dog, version: Int = 0, onChanged: () -> Unit = {}) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("dog_${dog.id}", Context.MODE_PRIVATE)
    var photoVersion by remember { mutableStateOf(version) }
    var breed by remember { mutableStateOf(prefs.getString("breed", "") ?: "") }
    var age by remember { mutableStateOf(prefs.getString("age", "") ?: "") }
    var saved by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            if (saveDogPhoto(context, dog.id, uri)) { photoVersion++; error = null; onChanged() }
            else error = "Non sono riuscito a caricare la foto."
        }
    }
    fun pick() = picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Profilo di ${dog.name}", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = PInk)
            Box(Modifier.clickable { pick() }) {
                DogPhoto(dog.id, photoVersion, 120.dp)
                Box(Modifier.align(Alignment.BottomEnd).size(36.dp).clip(CircleShape).background(PGreen),
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.PhotoCamera, "Cambia foto", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
            TextButton(onClick = { pick() }) {
                Text(if (dogPhotoFile(context, dog.id).exists() || photoVersion > 0) "Cambia foto" else "Aggiungi foto", color = PGreen)
            }
            error?.let { Text(it, color = Color(0xFFB85F59), fontSize = 12.sp) }
            OutlinedTextField(breed, { breed = it; saved = false }, label = { Text("Razza") },
                placeholder = { Text("Es. Jack Russell, meticcio…") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(age, { age = it; saved = false }, label = { Text("Età") },
                placeholder = { Text("Es. 2 anni") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            val stage = stageFromAge(age)
            if (age.isNotBlank() && stage == null)
                Text("Non riesco a leggere l'età: scrivi ad esempio \"8 mesi\" o \"2 anni\".",
                    color = Color(0xFFB85F59), fontSize = 12.sp)
            Button(onClick = {
                prefs.edit().putString("breed", breed.trim()).putString("age", age.trim()).apply()
                stage?.let { prefs.edit().putString("life_stage", it.name).apply() }
                saved = true; onChanged()
            }, enabled = age.isBlank() || stage != null,
                colors = ButtonDefaults.buttonColors(containerColor = PGreen), modifier = Modifier.fillMaxWidth()) {
                Text("Salva profilo")
            }
            if (saved) {
                Text("Profilo salvato ✓", color = PGreen, fontSize = 12.sp)
                stage?.let { Text("Fase di vita aggiornata: ${it.title} (${it.range})", color = PGreen, fontSize = 12.sp) }
            }
        }
    }
}
