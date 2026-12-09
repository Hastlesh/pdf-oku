package com.celikgames.pdfoku

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

const val SURUM = "1.0"

@Composable
fun AyarEkrani(d: UygulamaDurum) {
    val a = d.ayar
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ d.geri() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Geri") }
            Text("Ayarlar", fontWeight = FontWeight.Bold, fontSize = 19.sp)
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Kutu {
                    Text("Görünüm", fontWeight = FontWeight.Bold)
                    listOf("" to "Telefona uy", "acik" to "Açık", "koyu" to "Koyu").forEach { (k, ad) ->
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (a.tema == k) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                            .clickable { d.ayarla { it.copy(tema = k) } }.padding(12.dp)) {
                            Text(ad, Modifier.weight(1f), fontWeight = if (a.tema == k) FontWeight.Bold else FontWeight.Normal)
                            if (a.tema == k) Text("✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
            item {
                Kutu {
                    Text("Okuma", fontWeight = FontWeight.Bold)
                    Anahtar("Gece okuma (koyu sayfa)", a.geceOkuma) { v -> d.ayarla { it.copy(geceOkuma = v) } }
                    Anahtar("Sayfa sayfa yatay kaydır", a.yatay) { v -> d.ayarla { it.copy(yatay = v) } }
                    Anahtar("Okurken ekran kararmasın", a.ekranAcik) { v -> d.ayarla { it.copy(ekranAcik = v) } }
                }
            }
            item {
                Kutu {
                    Text("Gizlilik", fontWeight = FontWeight.Bold)
                    Text("PDF'lerin ve fotoğrafların yalnızca bu telefonda işlenir; hiçbir sunucuya yüklenmez. Üyelik yok. " +
                        "Belgeler kitaplık ekranında listelenir; sildiğinde telefondan da silinir. Yalnız kitaplık ekranının altında Google AdMob reklamı gösterilir; okurken ve PDF yaparken reklam yoktur.",
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp, modifier = Modifier.padding(top = 6.dp))
                }
            }
            item { Text("PDF Oku $SURUM · Celik Games", Modifier.fillMaxWidth().padding(8.dp), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
        }
    }
}

@Composable
private fun Kutu(icerik: @Composable () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp) {
        Column(Modifier.padding(16.dp)) { icerik() }
    }
}

@Composable
private fun Anahtar(ad: String, deger: Boolean, degis: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(ad, Modifier.weight(1f)); Spacer(Modifier.height(1.dp)); Switch(deger, degis)
    }
}
