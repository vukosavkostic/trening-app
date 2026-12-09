package com.vukos.trening

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.vukos.trening.reminders.AndroidReminders
import com.vukos.trening.ui.App

class MainActivity : ComponentActivity() {
    /** Notifikacija moze traziti otvaranje ekrana za merenje. */
    private val openRequest = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        openRequest.value = intent?.getStringExtra(AndroidReminders.EXTRA_OPEN)
        setContent { App(openRequest.value) { openRequest.value = null } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openRequest.value = intent.getStringExtra(AndroidReminders.EXTRA_OPEN)
    }
}
