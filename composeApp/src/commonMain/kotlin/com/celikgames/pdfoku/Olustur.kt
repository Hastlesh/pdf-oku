package com.celikgames.pdfoku

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Önizlemede filtre etkisi (asıl işlem PDF yazılırken yapılır) */
fun filtreRengi(f: Filtre): ColorFilter? = when (f) {
    Filtre.Renkli -> null
    Filtre.Gri -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    Filtre.Belge -> ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
        0.6f, 1.2f, 0.2f, 0f, -110f,
        0.6f, 1.2f, 0.2f, 0f, -110f,
        0.6f, 1.2f, 0.2f, 0f, -110f,
        0f, 0f, 0f, 1f, 0f)))
    Filtre.Canli -> ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
        1.3f, -0.1f, -0.1f, 0f, -10f,
        -0.1f, 1.3f, -0.1f, 0f, -10f,
        -0.1f, -0.1f, 1.3f, 0f, -10f,
        0f, 0f, 0f, 1f, 0f)))
}

@Composable
fun OlusturEkrani(d: UygulamaDurum) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ d.geri() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Geri") }
            Text("Fotoğraftan PDF", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 19.sp)
            Text("${d.resimler.size} sayfa  ", color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    EkleDugmesi(Icons.Rounded.AddPhotoAlternate, "Galeriden ekle", Modifier.weight(1f)) { d.resimEkle() }
                    EkleDugmesi(Icons.Rounded.CameraAlt, "Kamerayla çek", Modifier.weight(1f)) { d.kameraCek() }
                }
            }
            if (d.resimler.isEmpty()) item {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🖼️", fontSize = 48.sp)
                    Text("Fotoğraf ekle", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("Her fotoğraf bir sayfa olur. Sırasını oklarla değiştirebilir, döndürebilirsin.", color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
            itemsIndexed(d.resimler, key = { _, r -> r.anahtar }) { i, r -> ResimSatiri(d, i, r) }
            if (d.resimler.isNotEmpty()) item { Ayarlar(d) }
        }
        Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
            val etkin = d.resimler.isNotEmpty() && d.ilerleme == null
            Box(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(18.dp))
                .background(if (etkin) Renk.ana else androidx.compose.ui.graphics.SolidColor(Color.Gray.copy(alpha = 0.4f)))
                .clickable(enabled = etkin) { d.pdfOlustur() }, contentAlignment = Alignment.Center) {
                Text(if (d.resimler.isEmpty()) "Önce fotoğraf ekle" else "PDF Oluştur (${d.resimler.size} sayfa)", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
            }
        }
    }
}

@Composable
private fun EkleDugmesi(ikon: androidx.compose.ui.graphics.vector.ImageVector, metin: String, modifier: Modifier, tik: () -> Unit) {
    Row(modifier.clip(RoundedCornerShape(16.dp)).border(2.dp, Renk.Kirmizi.copy(alpha = 0.5f), RoundedCornerShape(16.dp)).clickable(onClick = tik).padding(14.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Icon(ikon, null, tint = Renk.Kirmizi); Spacer(Modifier.width(8.dp))
        Text(metin, color = Renk.Kirmizi, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

@Composable
private fun ResimSatiri(d: UygulamaDurum, i: Int, r: Resim) {
    var onizleme by remember(r.yol) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(r.yol) { onizleme = resimYukle(r.yol, 360) }
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(26.dp).clip(CircleShape).background(Renk.Kirmizi), contentAlignment = Alignment.Center) {
                Text("${i + 1}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            Spacer(Modifier.width(10.dp))
            Box(Modifier.size(width = 84.dp, height = 110.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                onizleme?.let { Image(it, null, Modifier.fillMaxSize().rotate(r.donme.toFloat()), contentScale = ContentScale.Fit, colorFilter = filtreRengi(d.pdfAyar.filtre)) }
            }
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row {
                    IconButton({ d.tasi(i, -1) }, enabled = i > 0) { Icon(Icons.Rounded.KeyboardArrowUp, "Yukarı") }
                    IconButton({ d.tasi(i, 1) }, enabled = i < d.resimler.lastIndex) { Icon(Icons.Rounded.KeyboardArrowDown, "Aşağı") }
                }
                Row {
                    IconButton({ d.dondur(i) }) { Icon(Icons.Rounded.RotateRight, "Döndür") }
                    IconButton({ d.resimSil(i) }) { Icon(Icons.Rounded.Delete, "Kaldır", tint = Renk.Kirmizi) }
                }
            }
        }
    }
}

@Composable
private fun Ayarlar(d: UygulamaDurum) {
    val a = d.pdfAyar
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp) {
        Column(Modifier.padding(16.dp)) {
            Text("PDF adı", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(d.yeniAd, { d.yeniAd = it.take(80) }, Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(14.dp))
            Text("Görünüm", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Secimler(Filtre.entries.map { it.ad }, a.filtre.ordinal) { d.pdfAyar = a.copy(filtre = Filtre.entries[it]) }
            Text("Belge (S/B): yazılı kâğıt taramaları için en net sonuç.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(14.dp))
            Text("Sayfa boyutu", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Secimler(SayfaBoyu.entries.map { it.ad }, a.boyut.ordinal) { d.pdfAyar = a.copy(boyut = SayfaBoyu.entries[it]) }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Kenar boşluğu", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Switch(a.kenar, { d.pdfAyar = a.copy(kenar = it) })
            }
            Spacer(Modifier.height(6.dp))
            Text("Dosya boyutu", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Secimler(listOf("Küçük", "Normal", "Yüksek"), when { a.kalite <= 65 -> 0; a.kalite <= 85 -> 1; else -> 2 }) {
                d.pdfAyar = a.copy(kalite = listOf(60, 82, 95)[it])
            }
        }
    }
}

@Composable
private fun Secimler(adlar: List<String>, secili: Int, sec: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp)) {
        adlar.forEachIndexed { i, ad ->
            Box(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (i == secili) MaterialTheme.colorScheme.surface else Color.Transparent)
                .clickable { sec(i) }.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                Text(ad, fontSize = 13.sp, fontWeight = if (i == secili) FontWeight.Bold else FontWeight.Normal,
                    color = if (i == secili) Renk.Kirmizi else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}
