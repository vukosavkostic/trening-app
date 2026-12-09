@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package com.vukos.trening.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.vukos.trening.TreningApp
import com.vukos.trening.notion.SyncOutcome
import com.vukos.trening.notion.runNotionSync
import com.vukos.trening.reminders.IosReminders
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.useContents
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileProtectionComplete
import platform.Foundation.NSFileProtectionKey
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUserDefaults
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.writeToFile
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnData
import platform.Security.kSecValueData
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIGraphicsImageRendererFormat
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIImagePickerController
import platform.UIKit.UIImagePickerControllerDelegateProtocol
import platform.UIKit.UIImagePickerControllerOriginalImage
import platform.UIKit.UIImagePickerControllerSourceType
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.UIKit.UIUserInterfaceStyle
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.darwin.NSObject
import platform.posix.memcpy

internal actual val platformIsIos: Boolean = true

/* ---------- pomocne ---------- */

internal fun ByteArray.toNSData(): NSData = if (isEmpty()) NSData() else usePinned {
    NSData.create(bytes = it.addressOf(0), length = size.toULong())
}

internal fun NSData.toByteArray(): ByteArray {
    val n = length.toInt()
    val out = ByteArray(n)
    if (n > 0) out.usePinned { memcpy(it.addressOf(0), bytes, length) }
    return out
}

/** Folder u Application Support (ne vidi ga korisnik, ne deli se sa drugim aplikacijama). */
internal fun appDir(name: String): String {
    val base = NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true).first() as String
    val path = "$base/$name"
    NSFileManager.defaultManager.createDirectoryAtPath(path, true, null, null)
    // Folder se ne kopira u iCloud/iTunes backup.
    NSURL.fileURLWithPath(path).setResourceValue(true, platform.Foundation.NSURLIsExcludedFromBackupKey, null)
    return path
}

/** Glavni prozor i ekran koji je trenutno na vrhu (za prikaz izbora slike, deljenja...). */
@Suppress("DEPRECATION")
internal fun keyWindow(): UIWindow? = UIApplication.sharedApplication.keyWindow
    ?: UIApplication.sharedApplication.windows.firstOrNull() as? UIWindow

internal fun topViewController(): UIViewController? {
    var vc = keyWindow()?.rootViewController
    while (vc?.presentedViewController != null) vc = vc.presentedViewController
    return vc
}

/** Crta sliku (uz ispravnu orijentaciju) smanjenu na [maxSide] i vraca JPEG. */
internal fun UIImage.scaledJpeg(maxSide: Double, quality: Double): ByteArray? {
    val (w, h) = size.useContents { width to height }
    if (w <= 0.0 || h <= 0.0) return null
    val s = minOf(1.0, maxSide / maxOf(w, h))
    val tw = w * s
    val th = h * s
    val format = UIGraphicsImageRendererFormat.defaultFormat()
    format.scale = 1.0
    val renderer = UIGraphicsImageRenderer(size = CGSizeMake(tw, th), format = format)
    val img = renderer.imageWithActions { drawInRect(CGRectMake(0.0, 0.0, tw, th)) }
    return UIImageJPEGRepresentation(img, quality)?.toByteArray()
}

/* ---------- podesavanja ---------- */

actual class Prefs actual constructor(name: String) {
    private val d = NSUserDefaults.standardUserDefaults
    private val p = "$name."
    actual fun getString(key: String, default: String?): String? = d.stringForKey(p + key) ?: default
    actual fun putString(key: String, value: String?) { if (value == null) d.removeObjectForKey(p + key) else d.setObject(value, p + key) }
    actual fun getInt(key: String, default: Int): Int = if (contains(key)) d.integerForKey(p + key).toInt() else default
    actual fun putInt(key: String, value: Int) = d.setInteger(value.toLong(), p + key)
    actual fun getLong(key: String, default: Long): Long = if (contains(key)) d.integerForKey(p + key) else default
    actual fun putLong(key: String, value: Long) = d.setInteger(value, p + key)
    actual fun getBoolean(key: String, default: Boolean): Boolean = if (contains(key)) d.boolForKey(p + key) else default
    actual fun putBoolean(key: String, value: Boolean) = d.setBool(value, p + key)
    actual fun remove(key: String) = d.removeObjectForKey(p + key)
    actual fun contains(key: String): Boolean = d.objectForKey(p + key) != null
}

/** Keychain (generic password), dostupan posle prvog otkljucavanja, samo na ovom uredjaju. */
actual object SecretStore {
    private const val SERVICE = "com.vukos.trening"

    private fun query(key: String): CFMutableDictionaryRef? {
        val q = CFDictionaryCreateMutable(null, 0, kCFTypeDictionaryKeyCallBacks.ptr, kCFTypeDictionaryValueCallBacks.ptr)
        CFDictionaryAddValue(q, kSecClass, kSecClassGenericPassword)
        CFDictionaryAddValue(q, kSecAttrService, CFBridgingRetain(SERVICE))
        CFDictionaryAddValue(q, kSecAttrAccount, CFBridgingRetain(key))
        return q
    }

    actual fun get(key: String): String? {
        val q = query(key)
        CFDictionaryAddValue(q, kSecReturnData, kCFBooleanTrue)
        CFDictionaryAddValue(q, kSecMatchLimit, kSecMatchLimitOne)
        val result = memScoped {
            val out = alloc<CFTypeRefVar>()
            val status = SecItemCopyMatching(q, out.ptr)
            if (status == errSecSuccess) CFBridgingRelease(out.value) as? NSData else null
        }
        CFRelease(q)
        return result?.toByteArray()?.decodeToString()
    }

    actual fun set(key: String, value: String?) {
        val del = query(key)
        SecItemDelete(del)
        CFRelease(del)
        if (value.isNullOrBlank()) return
        val add = query(key)
        CFDictionaryAddValue(add, kSecValueData, CFBridgingRetain(value.encodeToByteArray().toNSData()))
        CFDictionaryAddValue(add, kSecAttrAccessible, kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly)
        SecItemAdd(add, null)
        CFRelease(add)
    }
}

/**
 * Slike tela na iOS-u: samo u skladistu aplikacije (Application Support/body_photos), van backup-a,
 * sa iOS zastitom podataka "Complete" (fajl je sifrovan dok je telefon zakljucan). Ne salju se u Notion.
 */
actual object PhotoVault {
    private fun dir() = appDir("body_photos")

    /** Putanja iz baze moze biti iz ranije instalacije; uzima se ime fajla u trenutnom folderu. */
    private fun current(path: String) = "${dir()}/${path.substringAfterLast('/')}"

    actual suspend fun import(bytes: ByteArray, id: String): String = withContext(Dispatchers.IO) {
        val jpeg = UIImage.imageWithData(bytes.toNSData())?.scaledJpeg(1600.0, 0.88) ?: bytes
        val path = "${dir()}/$id.jpg"
        jpeg.toNSData().writeToFile(path, true)
        NSFileManager.defaultManager.setAttributes(mapOf<Any?, Any?>(NSFileProtectionKey to NSFileProtectionComplete), path, null)
        path
    }

    actual suspend fun load(path: String): ImageBitmap? = withContext(Dispatchers.IO) {
        val data = NSFileManager.defaultManager.contentsAtPath(current(path)) ?: return@withContext null
        runCatching { org.jetbrains.skia.Image.makeFromEncoded(data.toByteArray()).toComposeImageBitmap() }.getOrNull()
    }

    actual fun delete(path: String) {
        NSFileManager.defaultManager.removeItemAtPath(current(path), null)
    }
}

actual suspend fun saveExerciseImage(bytes: ByteArray, id: String): String? = withContext(Dispatchers.IO) {
    val path = "${appDir("exercise_images")}/$id.jpg"
    if (bytes.toNSData().writeToFile(path, true)) NSURL.fileURLWithPath(path).absoluteString else null
}

/** file:// putanje slika vezbi se preusmeravaju na trenutni folder aplikacije. */
internal fun resolveLocalImage(url: String): String {
    if (!url.startsWith("file://") || "/exercise_images/" !in url) return url
    return NSURL.fileURLWithPath("${appDir("exercise_images")}/${url.substringAfterLast('/')}").absoluteString ?: url
}

actual suspend fun decodeImage(bytes: ByteArray, maxSide: Int): ImageBitmap? = withContext(Dispatchers.IO) {
    runCatching { org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull()
}

/* ---------- izbor slike (galerija / kamera) ---------- */

private class PickerDelegate(var onResult: (PickedImage?) -> Unit) :
    NSObject(), UIImagePickerControllerDelegateProtocol, UINavigationControllerDelegateProtocol {

    override fun imagePickerController(picker: UIImagePickerController, didFinishPickingMediaWithInfo: Map<Any?, *>) {
        val img = didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage
        picker.dismissViewControllerAnimated(true, null)
        // Slika se odmah "ispravlja" (orijentacija) i smanjuje; original se ne cuva nigde.
        onResult(img?.scaledJpeg(2400.0, 0.9)?.let(::PickedImage))
    }

    override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
        picker.dismissViewControllerAnimated(true, null)
        onResult(null)
    }
}

@Composable
actual fun rememberImagePicker(onResult: (PickedImage?) -> Unit): ImagePicker {
    val cb by rememberUpdatedState(onResult)
    val delegate = remember { PickerDelegate { cb(it) } }
    return remember {
        object : ImagePicker {
            private fun open(camera: Boolean) {
                val src = if (camera && UIImagePickerController.isSourceTypeAvailable(UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera))
                    UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
                else UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypePhotoLibrary
                val picker = UIImagePickerController()
                picker.sourceType = src
                picker.delegate = delegate
                topViewController()?.presentViewController(picker, true, null)
            }
            override fun gallery() = open(false)
            override fun camera() = open(true)
        }
    }
}

/** iOS v1: bez skenera barkoda (dugme se ne prikazuje). */
@Composable
actual fun rememberBarcodeScanner(onResult: (String?) -> Unit): (() -> Unit)? = null

/** iOS nema sistemsko dugme "nazad"; ekrani imaju svoja dugmad. */
@Composable
actual fun BackHandler(enabled: Boolean, onBack: () -> Unit) {}

@Composable
actual fun KeepScreenOn() {
    DisposableEffect(Unit) {
        UIApplication.sharedApplication.idleTimerDisabled = true
        onDispose { UIApplication.sharedApplication.idleTimerDisabled = false }
    }
}

/** iOS ne dozvoljava aplikaciji da zabrani screenshot. */
@Composable
actual fun SecureScreen() {}

@Composable
actual fun RequestNotificationPermission() {
    LaunchedEffect(Unit) { IosReminders.requestPermission { } }
}

@Composable
actual fun OnResume(onResume: () -> Unit) {
    val cb by rememberUpdatedState(onResume)
    LifecycleResumeEffect(Unit) { cb(); onPauseOrDispose { } }
}

/** Statusna traka prati izabranu temu aplikacije. */
@Composable
actual fun SystemBarsTheme(dark: Boolean) {
    DisposableEffect(dark) {
        keyWindow()?.overrideUserInterfaceStyle =
            if (dark) UIUserInterfaceStyle.UIUserInterfaceStyleDark else UIUserInterfaceStyle.UIUserInterfaceStyleLight
        onDispose {}
    }
}

/* ---------- notifikacije ---------- */

actual object Notifications {
    actual fun allowed(): Boolean = IosReminders.allowedCached()
    actual fun exactAllowed(): Boolean = true
    actual fun batteryRestricted(): Boolean = false
    actual fun openSettings() {
        val url = NSURL.URLWithString(UIApplicationOpenSettingsURLString) ?: return
        UIApplication.sharedApplication.openURL(url, emptyMap<Any?, Any>(), null)
    }
    actual fun openExactAlarmSettings() = openSettings()
    actual fun openBatterySettings() = openSettings()
    actual fun rescheduleAll() = IosReminders.rescheduleAll()
    actual fun showSupplementNow(id: String, title: String, text: String): Boolean = IosReminders.showNow(id, title, text)
    actual fun cancelSupplement(id: String) = IosReminders.cancelSupplement(id)
    actual fun cancelCheckIn() = IosReminders.cancelCheckIn()
}

@Composable
actual fun rememberNotificationPermissionRequest(onResult: (Boolean) -> Unit): () -> Unit {
    val cb by rememberUpdatedState(onResult)
    return remember { { IosReminders.requestPermission { cb(it) } } }
}

/* ---------- rezervna kopija: iOS v1 je jos nema ---------- */

@Composable
actual fun rememberBackupUi(onPicked: (mode: String, target: Any) -> Unit): BackupUi? = null

actual object BackupIo {
    actual suspend fun export(target: Any, password: CharArray): Unit = throw UnsupportedOperationException("Backup is not available on iOS yet")
    actual suspend fun import(source: Any, password: CharArray): Unit = throw UnsupportedOperationException("Backup is not available on iOS yet")
    actual fun restart() {}
}

/* ---------- Notion: salje se dok je aplikacija otvorena ---------- */

actual object SyncScheduler {
    private var pending: Job? = null
    private var periodic: Job? = null

    actual fun schedulePeriodic() {
        if (periodic != null) return
        periodic = TreningApp.instance.appScope.launch {
            while (true) { delay(6 * 60 * 60 * 1000L); request(0) }
        }
    }

    actual fun request(delaySeconds: Long) {
        pending?.cancel()
        pending = TreningApp.instance.appScope.launch {
            delay(delaySeconds * 1000)
            var wait = 30_000L
            repeat(5) {
                if (runNotionSync() != SyncOutcome.RETRY) return@launch
                delay(wait); wait *= 2
            }
        }
    }
}
