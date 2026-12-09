package com.vukos.trening.platform

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Base64
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.vukos.trening.data.KeystoreCrypto
import com.vukos.trening.notion.SyncWorker
import com.vukos.trening.reminders.AndroidReminders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer

/** Android kontekst aplikacije (postavlja se u Application.onCreate i u prijemnicima). */
object AndroidPlatform {
    lateinit var context: Context
        private set

    fun init(c: Context) {
        if (!::context.isInitialized) context = c.applicationContext
    }
}

internal actual val platformIsIos: Boolean = false

actual class Prefs actual constructor(name: String) {
    private val p = AndroidPlatform.context.getSharedPreferences(name, Context.MODE_PRIVATE)
    actual fun getString(key: String, default: String?): String? = p.getString(key, default)
    actual fun putString(key: String, value: String?) { p.edit().apply { if (value == null) remove(key) else putString(key, value) }.apply() }
    actual fun getInt(key: String, default: Int): Int = p.getInt(key, default)
    actual fun putInt(key: String, value: Int) { p.edit().putInt(key, value).apply() }
    actual fun getLong(key: String, default: Long): Long = p.getLong(key, default)
    actual fun putLong(key: String, value: Long) { p.edit().putLong(key, value).apply() }
    actual fun getBoolean(key: String, default: Boolean): Boolean = p.getBoolean(key, default)
    actual fun putBoolean(key: String, value: Boolean) { p.edit().putBoolean(key, value).apply() }
    actual fun remove(key: String) { p.edit().remove(key).apply() }
    actual fun contains(key: String): Boolean = p.contains(key)
}

/** Tajne vrednosti: sifrovane Keystore kljucem, u "settings" (isti format kao ranije, token ostaje). */
actual object SecretStore {
    private val crypto by lazy { KeystoreCrypto("trening_settings") }
    private val prefs get() = AndroidPlatform.context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    actual fun get(key: String): String? = prefs.getString(key, null)?.let {
        runCatching { String(crypto.decrypt(Base64.decode(it, Base64.NO_WRAP))) }.getOrNull()
    }

    actual fun set(key: String, value: String?) {
        prefs.edit().apply {
            if (value.isNullOrBlank()) remove(key)
            else putString(key, Base64.encodeToString(crypto.encrypt(value.toByteArray()), Base64.NO_WRAP))
        }.apply()
    }
}

/**
 * Slike tela:
 *  - cuvaju se SAMO u internom skladistu aplikacije (filesDir/body_photos), koje druge aplikacije
 *    ne mogu da citaju, ne pojavljuju se u galeriji i ne idu u backup (allowBackup=false);
 *  - dodatno su sifrovane AES-256-GCM kljucem iz Android Keystore-a (kljuc ne moze da se izvuce
 *    sa telefona), pa su necitljive cak i ako neko kopira fajlove;
 *  - ne salju se u Notion.
 */
object SecurePhotoStore {
    private const val MAX_SIDE = 1600
    private val crypto by lazy { KeystoreCrypto("trening_body_photos") }

    fun dir(context: Context = AndroidPlatform.context) = File(context.filesDir, "body_photos").apply { mkdirs() }

    /** Dekodira sliku (uz EXIF rotaciju), smanjuje na najvise [maxSide] px. */
    fun decode(bytes: ByteArray, maxSide: Int = MAX_SIDE): Bitmap {
        val src = ImageDecoder.createSource(ByteBuffer.wrap(bytes))
        return ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
            val (w, h) = info.size.width to info.size.height
            val scale = maxSide.toFloat() / maxOf(w, h)
            if (scale < 1f) decoder.setTargetSize((w * scale).toInt(), (h * scale).toInt())
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }

    fun importImage(bytes: ByteArray, id: String): String {
        val bitmap = decode(bytes)
        val jpeg = ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out); out.toByteArray()
        }
        bitmap.recycle()
        val file = File(dir(), "$id.enc")
        file.writeBytes(encrypt(jpeg))
        return file.absolutePath
    }

    fun load(path: String): Bitmap? = runCatching {
        val bytes = decrypt(File(path).readBytes())
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()

    fun encrypt(plain: ByteArray): ByteArray = crypto.encrypt(plain)
    fun decrypt(data: ByteArray): ByteArray = crypto.decrypt(data)
}

actual object PhotoVault {
    actual suspend fun import(bytes: ByteArray, id: String): String = withContext(Dispatchers.IO) { SecurePhotoStore.importImage(bytes, id) }
    actual suspend fun load(path: String): ImageBitmap? = withContext(Dispatchers.IO) { SecurePhotoStore.load(path)?.asImageBitmap() }
    actual fun delete(path: String) { File(path).delete() }
}

actual suspend fun saveExerciseImage(bytes: ByteArray, id: String): String? = withContext(Dispatchers.IO) {
    runCatching {
        val dir = File(AndroidPlatform.context.filesDir, "exercise_images").apply { mkdirs() }
        val out = File(dir, "$id.jpg")
        out.writeBytes(bytes)
        Uri.fromFile(out).toString()
    }.getOrNull()
}

actual suspend fun decodeImage(bytes: ByteArray, maxSide: Int): ImageBitmap? = withContext(Dispatchers.IO) {
    runCatching { SecurePhotoStore.decode(bytes, maxSide).asImageBitmap() }.getOrNull()
}

private fun readUri(context: Context, uri: Uri): ByteArray? =
    runCatching { context.contentResolver.openInputStream(uri)!!.use { it.readBytes() } }.getOrNull()

@Composable
actual fun rememberImagePicker(onResult: (PickedImage?) -> Unit): ImagePicker {
    val context = LocalContext.current
    val callback by rememberUpdatedState(onResult)
    // Kamera upisuje u privremeni fajl u cache/capture, koji se brise cim se procita.
    var pendingFile by remember { mutableStateOf<File?>(null) }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = pendingFile
        pendingFile = null
        val bytes = if (ok && f != null) runCatching { f.readBytes() }.getOrNull() else null
        f?.delete()
        callback(bytes?.let(::PickedImage))
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        callback(uri?.let { readUri(context, it) }?.let(::PickedImage))
    }
    return remember {
        object : ImagePicker {
            override fun gallery() = pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            override fun camera() {
                val dir = File(context.cacheDir, "capture").apply { mkdirs() }
                val file = File(dir, "capture-${System.currentTimeMillis()}.jpg")
                pendingFile = file
                takePicture.launch(FileProvider.getUriForFile(context, "${context.packageName}.files", file))
            }
        }
    }
}

@Composable
actual fun rememberBarcodeScanner(onResult: (String?) -> Unit): (() -> Unit)? {
    val context = LocalContext.current
    val callback by rememberUpdatedState(onResult)
    return remember {
        {
            val opts = com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions.Builder().setBarcodeFormats(
                com.google.mlkit.vision.barcode.common.Barcode.FORMAT_EAN_13, com.google.mlkit.vision.barcode.common.Barcode.FORMAT_EAN_8,
                com.google.mlkit.vision.barcode.common.Barcode.FORMAT_UPC_A, com.google.mlkit.vision.barcode.common.Barcode.FORMAT_UPC_E,
            ).build()
            com.google.mlkit.vision.codescanner.GmsBarcodeScanning.getClient(context, opts).startScan()
                .addOnSuccessListener { callback(it.rawValue) }
                .addOnCanceledListener { callback(null) }
                .addOnFailureListener { callback(null) }
            Unit
        }
    }
}

@Composable
actual fun BackHandler(enabled: Boolean, onBack: () -> Unit) {
    androidx.activity.compose.BackHandler(enabled, onBack)
}

@Composable
actual fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
actual fun SecureScreen() {
    if (AppInfo.allowScreenshots) return
    val activity = LocalContext.current as? Activity ?: return
    DisposableEffect(Unit) {
        activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}

@Composable
actual fun RequestNotificationPermission() {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

@Composable
actual fun OnResume(onResume: () -> Unit) {
    val cb by rememberUpdatedState(onResume)
    LifecycleResumeEffect(Unit) { cb(); onPauseOrDispose { } }
}

@Composable
actual fun SystemBarsTheme(dark: Boolean) {
    val activity = LocalContext.current as? ComponentActivity ?: return
    DisposableEffect(dark) {
        val t = android.graphics.Color.TRANSPARENT
        activity.enableEdgeToEdge(
            statusBarStyle = if (dark) SystemBarStyle.dark(t) else SystemBarStyle.light(t, t),
            navigationBarStyle = if (dark) SystemBarStyle.dark(t) else SystemBarStyle.light(t, t),
        )
        onDispose {}
    }
}

actual object Notifications {
    private val ctx get() = AndroidPlatform.context
    actual fun allowed(): Boolean = AndroidReminders.notificationsAllowed()
    actual fun exactAllowed(): Boolean = AndroidReminders.exactAllowed()
    actual fun batteryRestricted(): Boolean = AndroidReminders.batteryRestricted()
    private fun start(i: Intent) = ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    actual fun openSettings() = start(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
    actual fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= 31) start(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + ctx.packageName)))
    }
    @android.annotation.SuppressLint("BatteryLife")
    actual fun openBatterySettings() {
        runCatching { start(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + ctx.packageName))) }
            .onFailure { start(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
    }
    actual fun rescheduleAll() = AndroidReminders.rescheduleAll()
    actual fun showSupplementNow(id: String, title: String, text: String): Boolean = AndroidReminders.notifySupplement(ctx, id, title, text)
    actual fun cancelSupplement(id: String) = AndroidReminders.cancelSupplement(ctx, id)
    actual fun cancelCheckIn() { AndroidReminders.cancelCheckIn() }
}

@Composable
actual fun rememberNotificationPermissionRequest(onResult: (Boolean) -> Unit): () -> Unit {
    val cb by rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { cb(it) }
    return remember {
        {
            if (Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(
                    AndroidPlatform.context, Manifest.permission.POST_NOTIFICATIONS,
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else Notifications.openSettings()
        }
    }
}

@Composable
actual fun rememberBackupUi(onPicked: (mode: String, target: Any) -> Unit): BackupUi? {
    val cb by rememberUpdatedState(onPicked)
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) cb("export", uri)
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) cb("import", uri)
    }
    return remember {
        object : BackupUi {
            override fun export(fileName: String) = create.launch(fileName)
            override fun import() = open.launch(arrayOf("*/*"))
        }
    }
}

actual object BackupIo {
    actual suspend fun export(target: Any, password: CharArray) = com.vukos.trening.data.Backup.export(AndroidPlatform.context, target as Uri, password)
    actual suspend fun import(source: Any, password: CharArray) = com.vukos.trening.data.Backup.import(AndroidPlatform.context, source as Uri, password)
    actual fun restart() = com.vukos.trening.data.Backup.restartApp(AndroidPlatform.context)
}

actual object SyncScheduler {
    actual fun schedulePeriodic() = SyncWorker.schedulePeriodic()
    actual fun request(delaySeconds: Long) = SyncWorker.request(delaySeconds = delaySeconds)
}
