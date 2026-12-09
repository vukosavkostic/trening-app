package com.vukos.trening.ui.body

import com.vukos.trening.i18n.tr

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.vukos.trening.TreningApp
import com.vukos.trening.data.BodyPhoto
import com.vukos.trening.data.BodyRepo
import com.vukos.trening.data.CheckInSchedule
import com.vukos.trening.data.Pose
import com.vukos.trening.data.SecurePhotoStore
import com.vukos.trening.platform.Notifications
import com.vukos.trening.platform.PickedImage
import com.vukos.trening.platform.rememberImagePicker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.vukos.trening.time.Instant
import com.vukos.trening.time.LocalDate
import com.vukos.trening.time.ZoneOffset

/** Ekran merenja: kilaza + tri slike (spreda, bok, ledja) za izabrani dan. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckInScreen(initialDay: LocalDate, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val dao = TreningApp.instance.db.body()
    SecureWindow()

    var day by remember { mutableStateOf(initialDay) }
    var weightText by remember { mutableStateOf("") }
    var existingPhotos by remember { mutableStateOf<Map<String, BodyPhoto>>(emptyMap()) }
    val measureText = remember { androidx.compose.runtime.mutableStateListOf("", "", "", "", "") }
    var showMeasures by remember { mutableStateOf(false) }
    val newPhotos = remember { mutableStateMapOf<Pose, PickedImage>() }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showDate by remember { mutableStateOf(false) }
    var actionFor by remember { mutableStateOf<Pose?>(null) }
    var viewing by remember { mutableStateOf<Pose?>(null) }

    // Ucitaj postojece merenje za izabrani dan.
    LaunchedEffect(day) {
        val e = dao.getByDay(day.toEpochDay())
        weightText = e?.weightKg?.let { it.kg().removeSuffix(" kg") } ?: weightText.takeIf { e == null } ?: ""
        existingPhotos = e?.let { dao.photosFor(it.id).associateBy { p -> p.pose } } ?: emptyMap()
        val m = e?.let { com.vukos.trening.data.Measurements.of(it) } ?: com.vukos.trening.data.Measurements()
        com.vukos.trening.data.Measurements.FIELDS.forEachIndexed { i, f -> measureText[i] = f.third(m)?.let { fmtNum(it) } ?: "" }
        if (!m.isEmpty) showMeasures = true
        newPhotos.clear()
    }

    val checkInDay = CheckInSchedule.currentCheckInDay(day)
    val photoWeek = checkInDay != null && CheckInSchedule.isPhotoDay(checkInDay)

    // Kamera ili galerija; slika ostaje samo u memoriji dok se ne sacuva sifrovana.
    var pickFor by remember { mutableStateOf<Pose?>(null) }
    val picker = rememberImagePicker { img ->
        val pose = pickFor
        if (img != null && pose != null) newPhotos[pose] = img
        pickFor = null
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(tr("Merenje", "Check-in")) },
            navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.Filled.Close, tr("Zatvori", "Close")) } },
        )
    }) { pad ->
        Column(
            Modifier.padding(pad).consumeWindowInsets(pad).imePadding().fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .clickable { showDate = true }.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                com.vukos.trening.ui.common.IconBadge(Icons.Filled.CalendarMonth, size = 40.dp)
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Row(Modifier.fillMaxWidth()) {
                        Text(day.srLong().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f).alignByBaseline())
                        Text(tr("Promeni", "Change"), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.alignByBaseline())
                    }
                    Text(day.srRelative(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            OutlinedTextField(
                value = weightText,
                onValueChange = { weightText = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(6) },
                label = { Text(tr("Kilaža", "Weight")) },
                placeholder = { Text(tr("npr. 82,4", "e.g. 82.4"), style = MaterialTheme.typography.headlineMedium) },
                suffix = { Text("kg", style = MaterialTheme.typography.titleLarge) },
                textStyle = MaterialTheme.typography.headlineMedium,
                shape = RoundedCornerShape(20.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // Mere (opciono): obimi u cm i % masti.
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
                    .clickable { showMeasures = !showMeasures }.padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Mere tela", "Body measurements"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text(if (showMeasures) tr("Sakrij", "Hide") else tr("Dodaj (opciono)", "Add (optional)"), color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge)
                }
                if (showMeasures) {
                    Spacer(Modifier.height(10.dp))
                    com.vukos.trening.data.Measurements.FIELDS.chunked(2).forEachIndexed { row, pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                            pair.forEachIndexed { j, f ->
                                val i = row * 2 + j
                                OutlinedTextField(
                                    value = measureText[i],
                                    onValueChange = { v -> measureText[i] = v.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(5) },
                                    label = { Text(f.first) }, suffix = { Text(f.second) }, singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            Column {
                Text(
                    if (photoWeek) tr("Slike (ove sedmice obavezno)", "Photos (due this week)") else tr("Slike (opciono ove sedmice)", "Photos (optional this week)"),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(4.dp))
                com.vukos.trening.ui.common.LockNote(tr("Slike ostaju šifrovane na ovom telefonu", "Photos stay encrypted on this phone"))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Pose.entries.forEach { pose ->
                    PhotoSlot(
                        pose = pose,
                        newImage = newPhotos[pose],
                        existing = existingPhotos[pose.key],
                        modifier = Modifier.weight(1f),
                        onClick = { actionFor = pose },
                    )
                }
            }

            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            Button(
                enabled = !saving,
                onClick = {
                    val kg = parseKg(weightText)
                    if (weightText.isNotBlank() && kg == null) { error = tr("Kilaža nije ispravna.", "Weight is not a valid number."); return@Button }
                    val nums = measureText.map { it.trim().replace(',', '.').takeIf { t -> t.isNotEmpty() }?.toDoubleOrNull() }
                    if (measureText.indices.any { measureText[it].isNotBlank() && nums[it] == null }) {
                        error = tr("Neka mera nije ispravan broj.", "A measurement is not a valid number."); return@Button
                    }
                    val measures = com.vukos.trening.data.Measurements(nums[0], nums[1], nums[2], nums[3], nums[4])
                    if (kg == null && newPhotos.isEmpty() && existingPhotos.isEmpty() && measures.isEmpty) {
                        error = tr("Unesi kilažu, mere ili bar jednu sliku.", "Enter weight, measurements or at least one photo."); return@Button
                    }
                    saving = true
                    scope.launch {
                        runCatching { BodyRepo.save(day, kg, newPhotos.toMap(), measures) }
                            .onSuccess {
                                Notifications.cancelCheckIn()
                                onDone()
                            }
                            .onFailure { error = tr("Greška pri čuvanju: ${it.message}", "Error while saving: ${it.message}"); saving = false }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = androidx.compose.foundation.shape.CircleShape,
            ) { Text(if (saving) tr("Čuvam…", "Saving…") else tr("Sačuvaj merenje", "Save check-in"), style = MaterialTheme.typography.labelLarge) }
        }
    }

    actionFor?.let { pose ->
        val hasPhoto = newPhotos[pose] != null || existingPhotos[pose.key] != null
        AlertDialog(
            onDismissRequest = { actionFor = null },
            title = { Text(tr("Slika: ${pose.label}", "Photo: ${pose.label}")) },
            text = {
                Column {
                    if (hasPhoto) TextButton(onClick = { actionFor = null; viewing = pose }) { Text(tr("Pogledaj", "View")) }
                    TextButton(onClick = {
                        actionFor = null
                        pickFor = pose
                        picker.camera()
                    }) { Text(if (hasPhoto) tr("Slikaj ponovo", "Retake") else tr("Slikaj kamerom", "Take photo")) }
                    TextButton(onClick = {
                        actionFor = null
                        pickFor = pose
                        picker.gallery()
                    }) { Text(tr("Izaberi iz galerije", "Choose from gallery")) }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { actionFor = null }) { Text(tr("Otkaži", "Cancel")) } },
        )
    }

    viewing?.let { pose ->
        Dialog(onDismissRequest = { viewing = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color.Black).clickable { viewing = null }) {
                PhotoContent(newPhotos[pose], existingPhotos[pose.key], ContentScale.Fit, Modifier.fillMaxSize())
            }
        }
    }

    if (showDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        day = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    showDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text(tr("Otkaži", "Cancel")) } },
        ) { DatePicker(state) }
    }
}

@Composable
private fun PhotoSlot(pose: Pose, newImage: PickedImage?, existing: BodyPhoto?, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer).clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            if (newImage == null && existing == null) {
                Icon(Icons.Filled.AddAPhoto, tr("Dodaj sliku", "Add photo"), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                PhotoContent(newImage, existing, ContentScale.Crop, Modifier.fillMaxSize())
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(pose.label, style = MaterialTheme.typography.labelLarge)
    }
}
