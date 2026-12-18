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
 * Scheda profilo: foto (tocca per cambiarla), razza ed età.
 * Salva in prefs "dog_<id>": "breed", "age".
 * onChanged viene chiamato dopo ogni salvataggio, per aggiornare le altre schermate.
 */
@Composable
fun DogProfileSection(dog: Dog, onChanged: () -> Unit = {}) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("dog_${dog.id}", Context.MODE_PRIVATE)
    var photoVersion by remember { mutableStateOf(0) }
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
            Button(onClick = {
                prefs.edit().putString("breed", breed.trim()).putString("age", age.trim()).apply()
                saved = true; onChanged()
            }, colors = ButtonDefaults.buttonColors(containerColor = PGreen), modifier = Modifier.fillMaxWidth()) {
                Text("Salva profilo")
            }
            if (saved) Text("Profilo salvato ✓", color = PGreen, fontSize = 12.sp)
        }
    }
}
