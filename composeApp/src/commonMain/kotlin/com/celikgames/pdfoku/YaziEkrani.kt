package com.celikgames.pdfoku

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TextSnippet
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun YaziEkrani(d: UygulamaDurum) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ d.geri() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Geri") }
            Text("Yazıya Çevir", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 19.sp)
            if (d.yazi.isNotBlank()) Text("${d.yazi.split(Regex("\\s+")).count { it.isNotBlank() }} kelime  ", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        }
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KaynakDugmesi(Icons.Rounded.AddPhotoAlternate, if (d.yazi.isBlank()) "Galeriden seç" else "Fotoğraf ekle", Modifier.weight(1f)) { d.yaziBasla(kamera = false) }
                KaynakDugmesi(Icons.Rounded.CameraAlt, "Kamerayla çek", Modifier.weight(1f)) { d.yaziBasla(kamera = true) }
            }
            Spacer(Modifier.height(12.dp))
            d.yaziOkunuyor?.let { m ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 3.dp); Spacer(Modifier.width(12.dp))
                    Text(m, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Spacer(Modifier.height(12.dp))
            }
            if (d.yazi.isBlank() && d.yaziOkunuyor == null) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🔤", fontSize = 48.sp)
                    Text("Fotoğraftaki yazıyı metne çevir", fontWeight = FontWeight.Bold, fontSize = 17.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(6.dp))
                    Text("Kitap sayfası, not, belge, tabela… Yazı telefonunda okunur, internet gerekmez. Sonra düzenleyip Word olarak kaydedebilir ya da kopyalayabilirsin.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    Text("İpucu: Kâğıdı düz tut, gölge düşürme, yazı ekranı doldursun.", color = Renk.Kirmizi, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                }
            } else {
                OutlinedTextField(d.yaziBaslik, { d.yaziBaslik = it.take(80) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Dosya adı") })
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(d.yazi, { d.yazi = it }, Modifier.fillMaxWidth().weight(1f), label = { Text("Metin (düzenleyebilirsin)") },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(lineHeight = 22.sp))
            }
            Spacer(Modifier.height(10.dp))
        }
        if (d.yazi.isNotBlank()) {
            var paylasMenu by remember { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Islem(Icons.Rounded.ContentCopy, "Kopyala", Modifier.weight(1f)) { d.kopyala() }
                Islem(Icons.Rounded.Description, "Word kaydet", Modifier.weight(1.3f), vurgulu = true) { d.wordKaydet(kaydet = true) }
                Islem(Icons.Rounded.TextSnippet, "TXT kaydet", Modifier.weight(1f)) { d.metinKaydet(kaydet = true) }
                Box(Modifier.weight(1f)) {
                    Islem(Icons.Rounded.Share, "Paylaş", Modifier.fillMaxWidth()) { paylasMenu = true }
                    DropdownMenu(paylasMenu, { paylasMenu = false }) {
                        DropdownMenuItem({ Text("Word (.docx) olarak") }, { paylasMenu = false; d.wordKaydet(kaydet = false) })
                        DropdownMenuItem({ Text("Metin (.txt) olarak") }, { paylasMenu = false; d.metinKaydet(kaydet = false) })
                    }
                }
            }
        }
    }
}

@Composable
private fun KaynakDugmesi(ikon: ImageVector, metin: String, modifier: Modifier, tik: () -> Unit) {
    Row(modifier.clip(RoundedCornerShape(16.dp)).border(2.dp, Renk.Mor.copy(alpha = 0.5f), RoundedCornerShape(16.dp)).clickable(onClick = tik).padding(13.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Icon(ikon, null, tint = Renk.Mor); Spacer(Modifier.width(8.dp))
        Text(metin, color = Renk.Mor, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
    }
}

@Composable
private fun Islem(ikon: ImageVector, ad: String, modifier: Modifier, vurgulu: Boolean = false, tik: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(if (vurgulu) Renk.Mor else MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = tik)
        .padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(ikon, null, tint = if (vurgulu) Color.White else MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(3.dp))
        Text(ad, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (vurgulu) Color.White else MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}
