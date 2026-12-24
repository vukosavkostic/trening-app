package com.vukos.trening.health

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vukos.trening.ui.common.OutlinePill
import com.vukos.trening.ui.theme.Ds
import com.vukos.trening.ui.theme.TreningTheme
import com.vukos.trening.i18n.tr

/** Objasnjenje koje Health Connect prikazuje uz dozvolu za korake. */
class HealthPrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TreningTheme {
                Column(Modifier.fillMaxSize().background(Ds.bg).safeDrawingPadding().padding(24.dp)) {
                    Text(tr("Koraci", "Steps"), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Ds.ink)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        tr(
                            "Trening čita samo broj koraka po danu i prikazuje ga u Dnevniku. Koraci se ne čuvaju i ne šalju nikome.",
                            "Trening reads only your daily step count and shows it in the Journal. Steps are not stored or sent anywhere.",
                        ),
                        fontSize = 16.sp, color = Ds.sub,
                    )
                    Spacer(Modifier.height(24.dp))
                    OutlinePill(text = tr("Zatvori", "Close"), onClick = { finish() })
                }
            }
        }
    }
}
