package com.vukos.trening.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap

/*
 * Sve sto zavisi od platforme (Android / iOS) ide kroz ovaj fajl.
 * Implementacije su u androidMain i iosMain.
 */

/** Podaci o aplikaciji koje platforma postavlja pri pokretanju. */
object AppInfo {
    var versionName: String = ""
    /** false = ekrani sa slikama tela zabranjuju screenshot. */
    var allowScreenshots: Boolean = true
    val isIos: Boolean get() = platformIsIos
}

internal expect val platformIsIos: Boolean

/**
 * Lokalne slike sacuvane kao file:// putanje. Na iOS-u se putanja do skladista aplikacije menja
 * posle azuriranja, pa platforma moze da je preusmeri na trenutni folder.
 */
object LocalFiles {
    var resolver: (String) -> String = { it }
    fun resolve(url: String): String = resolver(url)
}

/** Jednostavna podesavanja (SharedPreferences na Androidu, NSUserDefaults na iOS-u). */
expect class Prefs(name: String) {
    fun getString(key: String, default: String?): String?
    fun putString(key: String, value: String?)
    fun getInt(key: String, default: Int): Int
    fun putInt(key: String, value: Int)
    fun getLong(key: String, default: Long): Long
    fun putLong(key: String, value: Long)
    fun getBoolean(key: String, default: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun remove(key: String)
    fun contains(key: String): Boolean
}

/** Tajni podaci (Notion token): Android Keystore / iOS Keychain. */
expect object SecretStore {
    fun get(key: String): String?
    fun set(key: String, value: String?)
}

/** Slike tela: samo u privatnom skladistu aplikacije, sifrovane. */
expect object PhotoVault {
    /** Smanji na max 1600 px, sifruje i sacuva; vraca putanju. */
    suspend fun import(bytes: ByteArray, id: String): String
    suspend fun load(path: String): ImageBitmap?
    fun delete(path: String)
}

/** Sopstvene slike vezbi: kopira sliku u skladiste aplikacije i vraca model za prikaz (putanja/URI). */
expect suspend fun saveExerciseImage(bytes: ByteArray, id: String): String?

/** Dekodira sliku (npr. upravo izabranu) za prikaz, smanjenu na [maxSide]. */
expect suspend fun decodeImage(bytes: ByteArray, maxSide: Int = 1600): ImageBitmap?

/** Slika izabrana iz galerije ili kamere. */
class PickedImage(val bytes: ByteArray)

interface ImagePicker {
    fun gallery()
    fun camera()
}

@Composable
expect fun rememberImagePicker(onResult: (PickedImage?) -> Unit): ImagePicker

/** Skener barkoda; null ako ga platforma nema. */
@Composable
expect fun rememberBarcodeScanner(onResult: (String?) -> Unit): (() -> Unit)?

/** Sistemsko "nazad" (Android). Na iOS-u nema sistemskog dugmeta, pa ne radi nista. */
@Composable
expect fun BackHandler(enabled: Boolean = true, onBack: () -> Unit)

/** Ekran ostaje upaljen dok je ovaj composable prikazan. */
@Composable
expect fun KeepScreenOn()

/** Zabrana screenshota i pregleda u nedavnim aplikacijama dok je ekran prikazan. */
@Composable
expect fun SecureScreen()

/** Trazi dozvolu za notifikacije jednom pri pokretanju (gde je potrebno). */
@Composable
expect fun RequestNotificationPermission()

/** Poziva [onResume] svaki put kad se aplikacija vrati u prvi plan (i odmah na pocetku). */
@Composable
expect fun OnResume(onResume: () -> Unit)

/** Podesavanja ishod iz izgleda (svetla/tamna tema) za statusnu traku. */
@Composable
expect fun SystemBarsTheme(dark: Boolean)

/** Notifikacije i podsetnici. */
expect object Notifications {
    /** Notifikacije su dozvoljene (i kanal za suplemente nije iskljucen). */
    fun allowed(): Boolean
    /** Tacni alarmi su dozvoljeni (Android 12+); na iOS-u uvek true. */
    fun exactAllowed(): Boolean
    /** Stednja baterije moze da odlozi podsetnike (Android). */
    fun batteryRestricted(): Boolean
    fun openSettings()
    fun openExactAlarmSettings()
    fun openBatterySettings()
    /** Ponovo zakazuje sve podsetnike (suplementi + merenje). */
    fun rescheduleAll()
    /** Odmah prikazuje podsetnik za suplement (probni). Vraca false ako notifikacije nisu dozvoljene. */
    fun showSupplementNow(id: String, title: String, text: String): Boolean
    fun cancelSupplement(id: String)
    fun cancelCheckIn()
}

@Composable
expect fun rememberNotificationPermissionRequest(onResult: (Boolean) -> Unit): () -> Unit

/** Rezervna kopija (izvoz/uvoz u fajl). */
interface BackupUi {
    /** Bira gde ce se sacuvati kopija (predlozeno ime fajla). */
    fun export(fileName: String)
    /** Bira fajl kopije za vracanje. */
    fun import()
}

/**
 * Pokretac izbora fajla; [onPicked] dobija "export" ili "import" i izabrani fajl (token platforme).
 * null ako platforma to (jos) ne podrzava.
 */
@Composable
expect fun rememberBackupUi(onPicked: (mode: String, target: Any) -> Unit): BackupUi?

expect object BackupIo {
    suspend fun export(target: Any, password: CharArray)
    suspend fun import(source: Any, password: CharArray)
    /** Ponovo pokrece aplikaciju posle vracanja podataka. */
    fun restart()
}


/** Slanje izmena u Notion (WorkManager na Androidu, dok je aplikacija otvorena na iOS-u). */
expect object SyncScheduler {
    fun schedulePeriodic()
    fun request(delaySeconds: Long = 20)
}
