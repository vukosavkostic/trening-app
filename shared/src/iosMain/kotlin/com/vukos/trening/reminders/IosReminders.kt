package com.vukos.trening.reminders

import com.vukos.trening.TreningApp
import com.vukos.trening.data.CheckInSchedule
import com.vukos.trening.i18n.tr
import com.vukos.trening.time.LocalDateTime
import com.vukos.trening.time.LocalTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import platform.Foundation.NSDateComponents
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNAuthorizationStatusAuthorized
import platform.UserNotifications.UNAuthorizationStatusProvisional
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotification
import platform.UserNotifications.UNNotificationAction
import platform.UserNotifications.UNNotificationActionOptionNone
import platform.UserNotifications.UNNotificationCategory
import platform.UserNotifications.UNNotificationCategoryOptionNone
import platform.UserNotifications.UNNotificationPresentationOptionBanner
import platform.UserNotifications.UNNotificationPresentationOptionList
import platform.UserNotifications.UNNotificationPresentationOptionSound
import platform.UserNotifications.UNNotificationPresentationOptions
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationResponse
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNNotificationTrigger
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter
import platform.UserNotifications.UNUserNotificationCenterDelegateProtocol
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/**
 * iOS podsetnici (UNUserNotificationCenter). iOS ne budi aplikaciju za proveru kao Android alarm,
 * pa se notifikacije unapred zakazuju za narednih nekoliko dana i ponovo racunaju svaki put kad
 * se aplikacija otvori ili kad se nesto unese. Dugme "Uzeo sam" upisuje suplement u Dnevnik.
 */
object IosReminders {
    private const val CATEGORY_SUPP = "SUPP"
    private const val ACTION_TAKEN = "TAKEN"
    private const val DAYS = 8

    private val center get() = UNUserNotificationCenter.currentNotificationCenter()

    /** Notifikacija moze traziti otvaranje ekrana (npr. merenje). */
    val openRequest = MutableStateFlow<String?>(null)

    private var allowed = true

    private val delegate = Delegate()

    fun install() {
        center.delegate = delegate
        val taken = UNNotificationAction.actionWithIdentifier(ACTION_TAKEN, tr("Uzeo sam", "Taken"), UNNotificationActionOptionNone)
        val cat = UNNotificationCategory.categoryWithIdentifier(CATEGORY_SUPP, listOf(taken), emptyList<Any>(), UNNotificationCategoryOptionNone)
        center.setNotificationCategories(setOf(cat))
        refreshAllowed()
    }

    private fun refreshAllowed() {
        center.getNotificationSettingsWithCompletionHandler { s ->
            val st = s?.authorizationStatus
            allowed = st == UNAuthorizationStatusAuthorized || st == UNAuthorizationStatusProvisional
        }
    }

    fun allowedCached(): Boolean { refreshAllowed(); return allowed }

    fun requestPermission(onResult: (Boolean) -> Unit) {
        center.requestAuthorizationWithOptions(UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge) { granted, _ ->
            allowed = granted
            dispatch_async(dispatch_get_main_queue()) {
                onResult(granted)
                if (granted) rescheduleAll()
            }
        }
    }

    private fun suppIds(id: String) = (0 until DAYS).map { "supp-$id-$it" }
    private val checkInIds = (0 until DAYS).flatMap { listOf("checkin-$it-M", "checkin-$it-E") }

    private fun add(id: String, title: String, body: String, trigger: UNNotificationTrigger, category: String? = null, info: Map<Any?, Any?> = emptyMap()) {
        val c = UNMutableNotificationContent()
        c.setTitle(title)
        c.setBody(body)
        c.setSound(UNNotificationSound.defaultSound)
        if (category != null) c.setCategoryIdentifier(category)
        c.setUserInfo(info)
        center.addNotificationRequest(UNNotificationRequest.requestWithIdentifier(id, c, trigger), null)
    }

    private fun at(t: LocalDateTime): UNNotificationTrigger {
        val d = NSDateComponents()
        d.year = t.year.toLong(); d.month = t.monthValue.toLong(); d.day = t.dayOfMonth.toLong()
        d.hour = t.hour.toLong(); d.minute = t.minute.toLong()
        return UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(d, false)
    }

    fun rescheduleAll() {
        if (!TreningApp.started) return
        TreningApp.instance.appScope.launch {
            val now = LocalDateTime.now()
            val today = now.toLocalDate()

            // Suplementi: jedna notifikacija po danu (iOS dozvoljava najvise 64 zakazane).
            val list = SupplementReminders.load()
            list.forEach { center.removePendingNotificationRequestsWithIdentifiers(suppIds(it.id)) }
            val enabled = list.filter { it.enabled }
            val days = (48 / maxOf(1, enabled.size)).coerceIn(1, DAYS)
            for (r in enabled) {
                val takenToday = SupplementReminders.takenToday(r)
                for (d in 0 until days) {
                    val t = today.plusDays(d.toLong()).atTime(r.time)
                    if (!t.isAfter(now) || (d == 0 && takenToday)) continue
                    add("supp-${r.id}-$d", r.title, r.body, at(t), CATEGORY_SUPP, mapOf("id" to r.id))
                }
            }

            // Merenje: termini za narednih nekoliko dana, ako do tada nista ne bude uneto.
            center.removePendingNotificationRequestsWithIdentifiers(checkInIds)
            val dao = TreningApp.instance.db.body()
            for (d in 0 until DAYS) {
                val day = today.plusDays(d.toLong())
                val due = CheckInSchedule.dueFromDb(dao, day) ?: continue
                val times = buildList {
                    add("M" to Reminders.MORNING)
                    if (day == due.checkInDay) add("E" to Reminders.EVENING)
                }
                for ((key, time) in times) {
                    val t = day.atTime(time)
                    if (!t.isAfter(now) || Reminders.slotFor(due, t) == null) continue
                    val (title, body) = Reminders.message(due)
                    add("checkin-$d-$key", title, body, at(t), info = mapOf("open" to Reminders.OPEN_CHECKIN))
                }
            }
        }
    }

    fun showNow(id: String, title: String, text: String): Boolean {
        add("supp-test-$id", title, text, UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(1.0, false), CATEGORY_SUPP, mapOf("id" to id))
        return allowedCached()
    }

    fun cancelSupplement(id: String) {
        center.removePendingNotificationRequestsWithIdentifiers(suppIds(id))
        center.removeDeliveredNotificationsWithIdentifiers(suppIds(id) + "supp-test-$id")
    }

    fun cancelCheckIn() {
        center.removeDeliveredNotificationsWithIdentifiers(checkInIds)
        rescheduleAll()
    }

    private class Delegate : NSObject(), UNUserNotificationCenterDelegateProtocol {
        /** I dok je aplikacija otvorena, podsetnik se prikazuje. */
        override fun userNotificationCenter(
            center: UNUserNotificationCenter,
            willPresentNotification: UNNotification,
            withCompletionHandler: (UNNotificationPresentationOptions) -> Unit,
        ) {
            withCompletionHandler(UNNotificationPresentationOptionBanner or UNNotificationPresentationOptionList or UNNotificationPresentationOptionSound)
        }

        override fun userNotificationCenter(
            center: UNUserNotificationCenter,
            didReceiveNotificationResponse: UNNotificationResponse,
            withCompletionHandler: () -> Unit,
        ) {
            val info = didReceiveNotificationResponse.notification.request.content.userInfo
            val id = info["id"] as? String
            val open = info["open"] as? String
            if (didReceiveNotificationResponse.actionIdentifier == ACTION_TAKEN && id != null && TreningApp.started) {
                TreningApp.instance.appScope.launch {
                    SupplementReminders.load().firstOrNull { it.id == id }?.let { SupplementReminders.logTaken(it) }
                    rescheduleAll()
                }
            } else if (open != null) {
                openRequest.value = open
            }
            withCompletionHandler()
        }
    }
}
