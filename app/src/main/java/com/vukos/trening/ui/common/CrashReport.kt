package com.vukos.trening.ui.common

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vukos.trening.i18n.tr
import com.vukos.trening.ui.theme.Ds

/** Posle pada aplikacije: opis greske koji moze da se kopira i posalje. */
@Composable
fun CrashReport(report: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    Column(
        Modifier.fillMaxSize().background(Ds.bg).safeDrawingPadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(tr("Aplikacija se srušila", "The app crashed"), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Ds.ink)
        Text(tr("Kopiraj opis greške i pošalji ga da bi se popravila. Tvoji podaci su sačuvani.",
            "Copy the error and send it so it can be fixed. Your data is safe."), fontSize = 15.sp, color = Ds.sub)
        Text(
            report,
            Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Ds.s1)
                .verticalScroll(rememberScrollState()).padding(14.dp),
            fontSize = 11.sp, lineHeight = 14.sp, fontFamily = FontFamily.Monospace, color = Ds.ink,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinePill(tr("Zatvori", "Close"), onClose, Modifier.weight(1f))
            PrimaryPill(tr("Kopiraj", "Copy"), {
                clipboard.setText(AnnotatedString(report))
                Toast.makeText(context, tr("Kopirano", "Copied"), Toast.LENGTH_SHORT).show()
            }, Modifier.weight(1f))
        }
    }
}
