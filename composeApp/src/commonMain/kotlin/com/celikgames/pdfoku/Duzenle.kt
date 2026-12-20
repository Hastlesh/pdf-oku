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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Düzenleme ekranındaki küçük resimler: kaynak PDF'ler bir kez açılır, ekrandan çıkınca kapanır */
private class DuzenResimleri {
    private val kilit = Mutex()
    private val acik = mutableMapOf<String, PdfBelge?>()
    val resim = mutableStateMapOf<String, ImageBitmap>()
    suspend fun yukle(dosya: String, sayfa: Int) {
        val k = "$dosya#$sayfa"
        if (resim.containsKey(k)) return
        val b = kilit.withLock { acik.getOrPut(dosya) { pdfAc(dosya) } } ?: return
        runCatching { b.ciz(sayfa, 260) }.getOrNull()?.let { resim[k] = it }
    }
    fun kapat() { acik.values.forEach { it?.kapat() }; acik.clear() }
}

@Composable
fun DuzenleEkrani(d: UygulamaDurum) {
    val resimler = remember { DuzenResimleri() }
    DisposableEffect(Unit) { onDispose { resimler.kapat() } }
    var secili by remember { mutableStateOf<Long?>(null) }
    val seciliIndeks = d.duzen.indexOfFirst { it.anahtar == secili }
    val kaynakSayisi = d.duzen.map { it.dosya }.distinct().size

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ d.geri() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Geri") }
            Column(Modifier.weight(1f)) {
                Text(if (kaynakSayisi > 1) "PDF Birleştir" else "Sayfaları Düzenle", fontWeight = FontWeight.Bold, fontSize = 19.sp)
                Text("${d.duzen.size} sayfa" + if (kaynakSayisi > 1) " · $kaynakSayisi PDF" else "", fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton({ d.duzenTers() }) { Icon(Icons.Rounded.SwapVert, "Sırayı ters çevir") }
            IconButton({ d.pdfSecici = "ekle" }) { Icon(Icons.Rounded.Add, "PDF ekle") }
        }
        LazyVerticalGrid(GridCells.Adaptive(104.dp), Modifier.weight(1f), contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text("Bir sayfaya dokun, alttaki düğmelerle taşı, döndür ya da sil. Kaydedince yeni bir PDF oluşur; asıl dosya değişmez.",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            itemsIndexed(d.duzen, key = { _, s -> s.anahtar }) { i, s ->
                SayfaKutusu(i, s, s.anahtar == secili, resimler, cokKaynak = kaynakSayisi > 1) { secili = if (secili == s.anahtar) null else s.anahtar }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.padding(top = 6.dp)) {
                    Text("Yeni PDF adı", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(d.duzenAd, { d.duzenAd = it.take(80) }, Modifier.fillMaxWidth(), singleLine = true)
                }
            }
        }
        // seçili sayfa işlemleri
        if (seciliIndeks >= 0) {
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
                Islem(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Öne", seciliIndeks > 0) { d.duzenTasi(seciliIndeks, -1) }
                Islem(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Arkaya", seciliIndeks < d.duzen.lastIndex) { d.duzenTasi(seciliIndeks, 1) }
                Islem(Icons.Rounded.RotateRight, "Döndür", true) { d.duzenDondur(seciliIndeks) }
                Islem(Icons.Rounded.Delete, "Sil", d.duzen.size > 1, Renk.Kirmizi) { d.duzenSil(seciliIndeks); secili = null }
            }
        }
        Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
            val etkin = d.duzen.isNotEmpty() && d.ilerleme == null
            Box(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(18.dp))
                .background(if (etkin) Renk.ana else SolidColor(Color.Gray.copy(alpha = 0.4f)))
                .clickable(enabled = etkin) { d.duzenKaydet() }, contentAlignment = Alignment.Center) {
                Text("Yeni PDF olarak kaydet (${d.duzen.size} sayfa)", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
            }
        }
    }
}

@Composable
private fun Islem(ikon: ImageVector, ad: String, etkin: Boolean, renk: Color = Color.Unspecified, tik: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable(enabled = etkin, onClick = tik).padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        val r = if (!etkin) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f) else if (renk == Color.Unspecified) MaterialTheme.colorScheme.onSurface else renk
        Icon(ikon, ad, tint = r)
        Text(ad, fontSize = 12.sp, color = r, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SayfaKutusu(i: Int, s: DuzenSayfa, secili: Boolean, resimler: DuzenResimleri, cokKaynak: Boolean, tik: () -> Unit) {
    LaunchedEffect(s.dosya, s.sayfa) { resimler.yukle(s.dosya, s.sayfa) }
    val resim = resimler.resim["${s.dosya}#${s.sayfa}"]
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.72f).clip(RoundedCornerShape(10.dp)).background(Color.White)
            .border(if (secili) 3.dp else 1.dp, if (secili) Renk.Kirmizi else MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
            .clickable(onClick = tik), contentAlignment = Alignment.Center) {
            if (resim != null) Image(resim, "Sayfa ${i + 1}", Modifier.fillMaxSize().padding(4.dp).rotate(s.donme.toFloat())
                .scale(if (s.donme % 180 != 0) 0.72f else 1f), contentScale = ContentScale.Fit)
            Box(Modifier.align(Alignment.TopStart).padding(5.dp).size(24.dp).clip(CircleShape).background(if (secili) Renk.Kirmizi else Color(0xCC333333)),
                contentAlignment = Alignment.Center) {
                Text("${i + 1}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
        }
        if (cokKaynak) Text(s.kaynakAd + " · s." + (s.sayfa + 1), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
    }
}

/**
 * Kitaplıktan PDF seçme penceresi.
 * kip: "birlestir" (en az 2, sırası seçim sırası) · "ekle" (açık düzenlemeye ekle) · "duzenle" (tek PDF, dokununca açılır)
 */
@Composable
fun PdfSeciciPenceresi(d: UygulamaDurum, kip: String) {
    val pdfler = d.kayit.belgeler.filter { it.tur == "pdf" }
    val secim = remember(kip) { mutableStateListOf<String>() }
    val tek = kip == "duzenle"
    AlertDialog(
        onDismissRequest = { d.pdfSecici = null },
        title = { Text(when (kip) { "birlestir" -> "Birleştirilecek PDF'ler"; "ekle" -> "Eklenecek PDF'ler"; else -> "Düzenlenecek PDF" }, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                if (!tek) Text("Seçtiğin sırayla birleştirilir. Sırayı sonra da değiştirebilirsin.", fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                if (pdfler.isEmpty()) Text("Kitaplıkta henüz PDF yok.", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(16.dp))
                LazyColumn(Modifier.heightIn(max = 340.dp)) {
                    items(pdfler, key = { it.id }) { b ->
                        val sira = secim.indexOf(b.id)
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                            if (tek) { d.pdfSecici = null; d.duzenleBasla(b.id) }
                            else if (sira >= 0) secim.remove(b.id) else secim.add(b.id)
                        }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (!tek) Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                                if (sira >= 0) Box(Modifier.size(26.dp).clip(CircleShape).background(Renk.Kirmizi), contentAlignment = Alignment.Center) {
                                    Text("${sira + 1}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                } else Checkbox(false, null)
                            }
                            Column(Modifier.weight(1f).padding(start = if (tek) 8.dp else 0.dp)) {
                                Text(b.ad, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                                Text(listOfNotNull(if (b.toplam > 0) "${b.toplam} sayfa" else null, boyutYaz(b.boyut)).joinToString(" · "),
                                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                    .clickable { d.telefondanPdfEkle { id -> if (tek) { d.pdfSecici = null; d.duzenleBasla(id) } else if (id !in secim) secim.add(id) } }
                    .padding(12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Add, null, tint = Renk.Kirmizi); Spacer(Modifier.width(6.dp))
                    Text("Telefondan PDF seç", color = Renk.Kirmizi, fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            if (!tek) {
                val yeter = if (kip == "birlestir") secim.size >= 2 else secim.isNotEmpty()
                TextButton({
                    val l = secim.toList(); d.pdfSecici = null
                    if (kip == "birlestir") d.birlestirBasla(l) else d.duzeneBelgeEkle(l)
                }, enabled = yeter) { Text(if (kip == "birlestir") "Birleştir (${secim.size})" else "Ekle (${secim.size})") }
            }
        },
        dismissButton = { TextButton({ d.pdfSecici = null }) { Text("Vazgeç") } },
    )
}
