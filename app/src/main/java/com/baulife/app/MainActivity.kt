package com.baulife.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.work.*
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

private val Cream = Color(0xFFFFF7E8)
private val Blush = Color(0xFFF3DAD5)
private val Rose = Color(0xFFB85F59)
private val Caramel = Color(0xFFB98252)
private val Sage = Color(0xFF87977A)
private val Ink = Color(0xFF55463E)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createNotificationChannel(this)
        scheduleDailyCheck(this)
        setContent {
            val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            MaterialTheme(colorScheme = lightColorScheme(primary = Rose, secondary = Caramel,
                background = Cream, surface = Color.White, onPrimary = Color.White, onSurface = Ink)) {
                BauLifeApp()
            }
        }
    }
}

private fun createNotificationChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = NotificationChannel("baulife_reminders", "Promemoria BauLife", NotificationManager.IMPORTANCE_HIGH)
        channel.description = "Scadenze sanitarie e scorte alimentari"
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
}
private fun scheduleDailyCheck(context: Context) {
    val request = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
        .setInitialDelay(1, TimeUnit.HOURS).build()
    WorkManager.getInstance(context).enqueueUniquePeriodicWork("baulife_daily_reminders",
        ExistingPeriodicWorkPolicy.UPDATE, request)
}
class ReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val root = applicationContext.getSharedPreferences("baulife", Context.MODE_PRIVATE)
        val today = LocalDate.now()
        root.getStringSet("dog_ids", emptySet()).orEmpty().forEach { id ->
            val p = applicationContext.getSharedPreferences("dog_$id", Context.MODE_PRIVATE)
            val dog = p.getString("name", "Il tuo cane") ?: "Il tuo cane"
            val collarStart = p.getString("collar_start", "") ?: ""
            val collarMonths = p.getInt("collar_months", 0)
            if (collarStart.isNotBlank() && collarMonths > 0) runCatching {
                val due = LocalDate.parse(collarStart).plusMonths(collarMonths.toLong())
                if (!today.isBefore(due.minusDays(3)) && !today.isAfter(due)) {
                    notifyUser(applicationContext, ("collar_$id").hashCode(), "Collare · $dog",
                        if (today.isBefore(due)) "Il collare scade tra 3 giorni o meno." else "Oggi scade il collare antiparassitario.")
                }
            }
            val pills = p.getString("pills", "") ?: ""
            pills.split("|").filter { it.contains(";") }.forEach { item ->
                val parts = item.split(";")
                if (parts.size >= 2) runCatching {
                    val due = LocalDate.parse(parts[1]).plusMonths(1)
                    if (!today.isBefore(due.minusDays(1)) && !today.isAfter(due))
                        notifyUser(applicationContext, ("pill_${id}_${parts[0]}").hashCode(),
                            "Pastiglia · $dog", "${parts[0]}: controlla la somministrazione prevista.")
                }
            }
            val total = p.getFloat("food_total", 0f)
            val daily = p.getFloat("food_daily", 0f)
            val start = p.getString("food_start", "") ?: ""
            if (total > 0 && daily > 0 && start.isNotBlank()) runCatching {
                val elapsed = ChronoUnit.DAYS.between(LocalDate.parse(start), today).coerceAtLeast(0)
                val remaining = (total - elapsed * daily / 1000f).coerceAtLeast(0f)
                if (remaining <= 1f && !p.getBoolean("food_alerted", false)) {
                    notifyUser(applicationContext, ("food_$id").hashCode(), "Crocchette · $dog",
                        "È rimasto 1 kg o meno di alimento.")
                    p.edit().putBoolean("food_alerted", true).apply()
                }
            }
        }
        return Result.success()
    }
}
private fun notifyUser(context: Context, id: Int, title: String, message: String) {
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val builder = if (Build.VERSION.SDK_INT >= 26) android.app.Notification.Builder(context, "baulife_reminders")
                  else android.app.Notification.Builder(context)
    manager.notify(id, builder.setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle(title).setContentText(message).setAutoCancel(true).build())
}

data class Dog(val id: String, val name: String)
@Composable
fun BauLifeApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val root = remember { context.getSharedPreferences("baulife", Context.MODE_PRIVATE) }
    var dogs by remember {
        mutableStateOf(root.getStringSet("dog_ids", emptySet()).orEmpty().mapNotNull { id ->
            val name = context.getSharedPreferences("dog_$id", Context.MODE_PRIVATE).getString("name", null)
            if (name == null) null else Dog(id, name)
        })
    }
    var selected by remember { mutableStateOf<Dog?>(null) }
    var page by remember { mutableStateOf("dogs") }
    fun refreshDogs() {
        dogs = root.getStringSet("dog_ids", emptySet()).orEmpty().mapNotNull { id ->
            context.getSharedPreferences("dog_$id", Context.MODE_PRIVATE).getString("name", null)?.let { Dog(id, it) }
        }
    }
    BackHandler(enabled = page != "dogs") { page = if (page == "home") "dogs" else "home" }
    Surface(Modifier.fillMaxSize().safeDrawingPadding(), color = Cream) {
        when (page) {
            "dogs" -> DogsScreen(dogs, onSelect = { selected = it; page = "home" }, onAdd = { name ->
                val id = java.util.UUID.randomUUID().toString()
                context.getSharedPreferences("dog_$id", Context.MODE_PRIVATE).edit().putString("name", name).apply()
                root.edit().putStringSet("dog_ids", (root.getStringSet("dog_ids", emptySet()).orEmpty() + id).toSet()).apply()
                refreshDogs()
            })
            "home" -> selected?.let { dog ->
                val age = context.getSharedPreferences("dog_${dog.id}", Context.MODE_PRIVATE).getString("age", "").orEmpty()
                HomeScreen(dog, age, { page = "medical" }, { page = "food" }, { page = "dogs" })
            }
            "medical" -> selected?.let { HealthScreen(it, { page = "home" }) }
            "food" -> selected?.let { FoodScreen(it, { page = "home" }) }
        }
    }
}

@Composable
fun DogsScreen(dogs: List<Dog>, onSelect: (Dog) -> Unit, onAdd: (String) -> Unit) {
    var adding by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(20.dp))
        Text("BauLife", fontSize = 36.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text("I miei cani", fontSize = 20.sp, color = Caramel)
        Spacer(Modifier.height(18.dp))
        if (dogs.isEmpty()) Text("Inizia aggiungendo il tuo primo amico a quattro zampe.", color = Ink)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f, fill = false)) {
            items(dogs) { dog ->
                Card(Modifier.fillMaxWidth().clickable { onSelect(dog) },
                    colors = CardDefaults.cardColors(containerColor = Blush), shape = RoundedCornerShape(20.dp)) {
                    Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("🐶", fontSize = 30.sp)
                        Spacer(Modifier.width(14.dp))
                        Column { Text(dog.name, fontWeight = FontWeight.Bold, fontSize = 18.sp); Text("Apri la scheda", color = Ink, fontSize = 12.sp) }
                    }
                }
            }
        }
        if (adding) {
            OutlinedTextField(name, { name = it }, label = { Text("Nome del cane") }, singleLine = true)
            Button(onClick = { if (name.isNotBlank()) { onAdd(name.trim()); name = ""; adding = false } },
                enabled = name.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Crea scheda") }
            TextButton(onClick = { adding = false }) { Text("Annulla") }
        } else {
            Button(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text("Aggiungi un cane")
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Ogni cane ha dati sanitari e alimentari separati.", color = Caramel, fontSize = 12.sp)
    }
}

@Composable
fun HomeScreen(dog: Dog, age: String, onMedical: () -> Unit, onFood: () -> Unit, onDogs: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onDogs) { Text("‹ Tutti i cani") }
            Spacer(Modifier.weight(1f))
            Text(dog.name, fontWeight = FontWeight.Bold, color = Ink)
        }
        Text("BauLife", fontSize = 36.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text("La cura di ${dog.name}, ogni giorno", color = Caramel)
         DogProfileSection(dog)
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onMedical, colors = ButtonDefaults.buttonColors(containerColor = Rose),
                modifier = Modifier.weight(1f)) { Text("Salute", fontSize = 13.sp) }
            Button(onClick = onFood, colors = ButtonDefaults.buttonColors(containerColor = Caramel),
                modifier = Modifier.weight(1f)) { Text("Alimentazione", fontSize = 13.sp) }
        }
        Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF1D2))) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(R.drawable.baulife_dog), null, Modifier.fillMaxWidth().heightIn(max = 360.dp))
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HomeTile("Salute", "Collare e pastiglie", Blush, Rose, Icons.Default.Favorite, onMedical, Modifier.weight(1f))
                    HomeTile("Alimentazione", "Scorta crocchette", Color(0xFFF1E1C7), Caramel, Icons.Default.Restaurant, onFood, Modifier.weight(1f))
                }
            }
        }
    }
}
@Composable
fun HomeTile(title: String, subtitle: String, bg: Color, fg: Color,
             icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, modifier: Modifier) {
    Card(modifier.clickable { onClick() }, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = bg)) {
        Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(30.dp))
            Text(title, fontWeight = FontWeight.Bold, color = Ink)
            Text(subtitle, fontSize = 11.sp, color = Ink)
        }
    }
}
@Composable
fun Header(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onBack) { Icon(Icons.Default.ArrowBack, "Indietro") }
        Text(title, fontSize = 23.sp, fontWeight = FontWeight.Bold, color = Ink)
    }
}
@Composable
fun MedicalScreen(dog: Dog, onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember(dog.id) { context.getSharedPreferences("dog_${dog.id}", Context.MODE_PRIVATE) }
    var start by remember { mutableStateOf(prefs.getString("collar_start", "") ?: "") }
    var months by remember { mutableStateOf(prefs.getInt("collar_months", 6).toString()) }
    var pillName by remember { mutableStateOf("") }
    var pillDate by remember { mutableStateOf("") }
    var pills by remember { mutableStateOf((prefs.getString("pills", "") ?: "").split("|").filter { it.contains(";") }) }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Header("Salute · ${dog.name}", onBack)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                SectionCard("Collare antiparassitario", "Inserisci la data di applicazione e la durata indicata sulla confezione.") {
                    AppField("Data (AAAA-MM-GG)", start) { start = it }
                    AppField("Durata in mesi", months, KeyboardType.Number) { months = it }
                    Button(onClick = { runCatching { LocalDate.parse(start); months.toInt().also { require(it in 1..36) } }
                        .onSuccess { prefs.edit().putString("collar_start", start).putInt("collar_months", months.toInt()).apply() }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Salva collare") }
                    val due = runCatching { LocalDate.parse(start).plusMonths(months.toLong()) }.getOrNull()
                    if (due != null) Text("Scadenza prevista: $due", color = Rose, fontWeight = FontWeight.SemiBold)
                }
            }
            item {
                SectionCard("Pastiglie mensili", "Aggiungi uno o più prodotti per ${dog.name}.") {
                    AppField("Nome prodotto", pillName) { pillName = it }
                    AppField("Ultima somministrazione (AAAA-MM-GG)", pillDate) { pillDate = it }
                    Button(onClick = {
                        if (pillName.isNotBlank() && runCatching { LocalDate.parse(pillDate) }.isSuccess) {
                            pills = pills + "${pillName.replace(';', ' ').replace('|', ' ')};$pillDate"
                            prefs.edit().putString("pills", pills.joinToString("|")).apply()
                            pillName = ""; pillDate = ""
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Aggiungi promemoria") }
                }
            }
            items(pills) { item ->
                val parts = item.split(";")
                Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(parts[0], fontWeight = FontWeight.Bold)
                            Text("Ultima dose: ${parts[1]}")
                            val due = runCatching { LocalDate.parse(parts[1]).plusMonths(1) }.getOrNull()
                            if (due != null) Text("Prossima dose: $due", color = Rose)
                        }
                        TextButton(onClick = { pills = pills - item; prefs.edit().putString("pills", pills.joinToString("|")).apply() }) { Text("Elimina") }
                    }
                }
            }
        }
    }
}
@Composable
fun FoodScreen(dog: Dog, onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember(dog.id) { context.getSharedPreferences("dog_${dog.id}", Context.MODE_PRIVATE) }
    var total by remember { mutableStateOf(prefs.getFloat("food_total", 0f).takeIf { it > 0 }?.toString() ?: "") }
    var daily by remember { mutableStateOf(prefs.getFloat("food_daily", 0f).takeIf { it > 0 }?.toString() ?: "") }
    var start by remember { mutableStateOf(prefs.getString("food_start", LocalDate.now().toString()) ?: LocalDate.now().toString()) }
    var refresh by remember { mutableIntStateOf(0) }
    val remaining = runCatching {
        val t = total.toFloat(); val d = daily.toFloat()
        val days = ChronoUnit.DAYS.between(LocalDate.parse(start), LocalDate.now()).coerceAtLeast(0)
        (t - days * d / 1000f).coerceAtLeast(0f)
    }.getOrNull()
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Header("Cibo · ${dog.name}", onBack)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                SectionCard("Scorta di ${dog.name}", "Il consumo viene calcolato a partire dalla data di apertura.") {
                    AppField("Peso iniziale sacco (kg)", total, KeyboardType.Decimal) { total = it }
                    AppField("Consumo giornaliero (grammi)", daily, KeyboardType.Decimal) { daily = it }
                    AppField("Data apertura (AAAA-MM-GG)", start) { start = it }
                    Button(onClick = { runCatching { require(total.toFloat() > 0 && daily.toFloat() > 0); LocalDate.parse(start) }
                        .onSuccess { prefs.edit().putFloat("food_total", total.toFloat()).putFloat("food_daily", daily.toFloat())
                            .putString("food_start", start).putBoolean("food_alerted", false).apply(); refresh++ }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Aggiorna scorta") }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFF1E1C7)), shape = RoundedCornerShape(24.dp)) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("CROCCHETTE RIMASTE", fontWeight = FontWeight.Bold, color = Ink)
                        Spacer(Modifier.height(10.dp))
                        val fraction = if (total.toFloatOrNull() != null && remaining != null && total.toFloat() > 0)
                            (remaining / total.toFloat()).coerceIn(0f, 1f) else 1f
                        Box(Modifier.fillMaxWidth().height(22.dp).background(Color.White, RoundedCornerShape(20.dp))) {
                            Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(if (fraction <= .2f) Rose else Sage, RoundedCornerShape(20.dp)))
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(remaining?.let { "%.2f kg".format(it) } ?: "Inserisci i dati del sacco",
                            fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Ink)
                        if (remaining != null) Text(if (remaining <= 1f) "Attenzione: è ora di riordinare!" else "La scorta è sotto controllo.",
                            color = if (remaining <= 1f) Rose else Sage)
                    }
                }
            }
            item { WeightSection(dog) }
            item { AppetiteSection(dog) }
        }
    }
}
@Composable
fun SectionCard(title: String, description: String, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
            Text(description, fontSize = 12.sp, color = Color.Gray)
            content()
        }
    }
}
@Composable
fun AppField(label: String, value: String, keyboard: KeyboardType = KeyboardType.Text, onValue: (String) -> Unit) {
    OutlinedTextField(value, onValue, label = { Text(label) }, modifier = Modifier.fillMaxWidth(),
        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = keyboard), shape = RoundedCornerShape(14.dp))
}