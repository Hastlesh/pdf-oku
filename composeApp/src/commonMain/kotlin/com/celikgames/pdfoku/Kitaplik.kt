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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.automirrored.rounded.CallMerge
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.celikgames.pdfoku.kaynak.Res
import com.celikgames.pdfoku.kaynak.logo
import org.jetbrains.compose.resources.painterResource

/** İlk sayfa küçük resimleri (dosya adına göre) */
object KucukResimler {
    val harita = mutableStateMapOf<String, ImageBitmap>()
    private val yukleniyor = mutableSetOf<String>()
    suspend fun yukle(dosya: String) {
        if (harita.containsKey(dosya) || !yukleniyor.add(dosya)) return
        val b = pdfAc(dosya)
        if (b != null) {
            runCatching { b.ciz(0, 220) }.getOrNull()?.let { harita[dosya] = it }
            b.kapat()
        }
        yukleniyor.remove(dosya)
    }
}

@Composable
fun KitaplikEkrani(d: UygulamaDurum) {
    val liste = d.gorunenler()
    var menu by remember { mutableStateOf<String?>(null) }
    var adDegistir by remember { mutableStateOf<Belge?>(null) }
    var silSor by remember { mutableStateOf<Belge?>(null) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Renk.ana).padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(Res.drawable.logo), null, Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("PDF Oku", color = Color.White, fontWeight = FontWeight.Black, fontSize = 26.sp)
                        Text("${d.kayit.belgeler.size} belge · ${boyutYaz(d.kayit.belgeler.sumOf { it.boyut })}", color = Color.White.copy(alpha = 0.9f), fontSize = 14.sp)
                    }
                    IconButton({ d.git(Ekran.Ayar) }) { Icon(Icons.Rounded.Settings, "Ayarlar", tint = Color.White) }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IslemKarti(Icons.Rounded.FolderOpen, "Belge Aç", "PDF · Word · Excel", Renk.ana, Modifier.weight(1f)) { d.belgeSecVeAc() }
                    IslemKarti(Icons.Rounded.PhotoLibrary, "Fotoğraftan PDF", "Galeriden seç", Renk.mavi, Modifier.weight(1f)) { d.olusturBasla(kamera = false) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IslemKarti(Icons.Rounded.CameraAlt, "Belge Tara", "Kamerayla PDF", Renk.yesil, Modifier.weight(1f)) { d.taramaBasla() }
                    IslemKarti(Icons.Rounded.TextFields, "Yazıya Çevir", "Fotoğraf → Word", Renk.mor, Modifier.weight(1f)) { d.yazi = ""; d.git(Ekran.Yazi) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KucukIslem(Icons.AutoMirrored.Rounded.CallMerge, "PDF Birleştir", Modifier.weight(1f)) { d.pdfSecici = "birlestir" }
                    KucukIslem(Icons.Rounded.AutoAwesomeMosaic, "Sayfa Düzenle", Modifier.weight(1f)) { d.pdfSecici = "duzenle" }
                }
            }
        }
        if (d.kayit.belgeler.isNotEmpty()) {
            item {
                OutlinedTextField(
                    d.arama, { d.arama = it }, Modifier.fillMaxWidth(), singleLine = true,
                    placeholder = { Text("Belgelerde ara") }, leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    shape = RoundedCornerShape(16.dp),
                    colors = TextFieldDefaults.colors(unfocusedContainerColor = MaterialTheme.colorScheme.surface, focusedContainerColor = MaterialTheme.colorScheme.surface),
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(Suzgec.entries) { s ->
                        val sec = d.suzgec == s
                        Text(s.ad, Modifier.clip(CircleShape).background(if (sec) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                            .border(1.dp, if (sec) Color.Transparent else MaterialTheme.colorScheme.outline, CircleShape)
                            .clickable { d.suzgec = s }.padding(horizontal = 16.dp, vertical = 8.dp),
                            color = if (sec) Color.White else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                }
            }
        }
        if (liste.isEmpty()) item { BosDurum(d) }
        items(liste, key = { it.id }) { b ->
            BelgeSatiri(d, b, menuAcik = menu == b.id, menuAc = { menu = b.id }, menuKapat = { menu = null },
                adDegistir = { adDegistir = b; menu = null }, silSor = { silSor = b; menu = null })
        }
        item { Spacer(Modifier.height(8.dp)) }
    }

    adDegistir?.let { b ->
        var yeni by remember(b.id) { mutableStateOf(b.ad) }
        AlertDialog(
            onDismissRequest = { adDegistir = null },
            title = { Text("Yeniden adlandır") },
            text = { OutlinedTextField(yeni, { yeni = it }, singleLine = true) },
            confirmButton = { TextButton({ d.yenidenAdlandir(b.id, yeni); adDegistir = null }) { Text("Kaydet") } },
            dismissButton = { TextButton({ adDegistir = null }) { Text("Vazgeç") } },
        )
    }
    silSor?.let { b ->
        AlertDialog(
            onDismissRequest = { silSor = null },
            title = { Text("Silinsin mi?") },
            text = { Text("\"${b.ad}\" bu uygulamadan silinecek. Bu işlem geri alınamaz.") },
            confirmButton = { TextButton({ d.sil(b.id); silSor = null }) { Text("Sil", color = Renk.Kirmizi) } },
            dismissButton = { TextButton({ silSor = null }) { Text("Vazgeç") } },
        )
    }
}

/** Belge türü rengi: PDF kırmızı, Word mavi, Excel yeşil, sunum turuncu */
private fun turRengi(tur: String): Color = when (tur) {
    "word" -> Color(0xFF2B579A); "excel" -> Color(0xFF217346); "sunum" -> Color(0xFFD24726); "metin" -> Color(0xFF6B7280); else -> Renk.Kirmizi
}

@Composable
private fun IslemKarti(ikon: ImageVector, baslik: String, alt: String, firca: Brush, modifier: Modifier, tik: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(22.dp)).background(firca).clickable(onClick = tik).padding(14.dp)) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
            Icon(ikon, null, tint = Color.White)
        }
        Spacer(Modifier.height(10.dp))
        Text(baslik, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, maxLines = 1)
        Text(alt, color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp, maxLines = 1)
    }
}

/** İkincil araç düğmesi (birleştir / sayfa düzenle) */
@Composable
private fun KucukIslem(ikon: ImageVector, baslik: String, modifier: Modifier, tik: () -> Unit) {
    Row(modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface)
        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
        .clickable(onClick = tik).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(ikon, null, tint = Renk.Kirmizi)
        Spacer(Modifier.width(8.dp))
        Text(baslik, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun BosDurum(d: UygulamaDurum) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surface).padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (d.kayit.belgeler.isEmpty()) "📄" else "🔍", fontSize = 52.sp)
        Spacer(Modifier.height(8.dp))
        Text(if (d.kayit.belgeler.isEmpty()) "Henüz belge yok" else "Sonuç bulunamadı", fontWeight = FontWeight.Bold, fontSize = 18.sp,
            color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(4.dp))
        Text(
            if (d.kayit.belgeler.isEmpty()) "PDF, Word, Excel ya da PowerPoint dosyası aç; fotoğraflarından saniyeler içinde PDF yap. Açtığın belgeler burada listelenir."
            else "Farklı bir kelime ya da süzgeç dene.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
private fun BelgeSatiri(d: UygulamaDurum, b: Belge, menuAcik: Boolean, menuAc: () -> Unit, menuKapat: () -> Unit, adDegistir: () -> Unit, silSor: () -> Unit) {
    LaunchedEffect(b.dosya) { if (b.tur == "pdf") KucukResimler.yukle(b.dosya) }
    Surface(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable { d.belgeAc(b.id) }, color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(20.dp), shadowElevation = 1.dp) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(54.dp).height(72.dp).clip(RoundedCornerShape(8.dp)).background(Color.White).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center) {
                val k = KucukResimler.harita[b.dosya]
                if (b.tur == "pdf" && k != null) Image(k, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Text(Turler.etiket(b.tur, b.dosya), color = turRengi(b.tur), fontWeight = FontWeight.Black, fontSize = 13.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(b.ad, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text(listOfNotNull(
                    if (b.tur != "pdf") Turler.ad(b.tur) else null,
                    if (b.toplam > 0) "${b.toplam} sayfa" else null,
                    boyutYaz(b.boyut),
                    zamanYaz(maxOf(b.son, b.eklenme)),
                ).joinToString(" · "), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                if (b.toplam > 1 && b.son > 0) {
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LinearProgressIndicator(progress = { (b.sayfa + 1f) / b.toplam }, modifier = Modifier.weight(1f).height(5.dp).clip(CircleShape),
                            color = Renk.Kirmizi, trackColor = Renk.Kirmizi.copy(alpha = 0.15f))
                        Spacer(Modifier.width(8.dp))
                        Text("${b.sayfa + 1}/${b.toplam}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (b.olusturulan) {
                    Spacer(Modifier.height(4.dp))
                    Text("📷 Fotoğraftan yapıldı", fontSize = 12.sp, color = Renk.Mavi, fontWeight = FontWeight.SemiBold)
                }
            }
            IconButton({ d.favori(b.id) }) { Icon(if (b.favori) Icons.Rounded.Star else Icons.Rounded.StarBorder, "Favori", tint = if (b.favori) Renk.Sari else MaterialTheme.colorScheme.onSurfaceVariant) }
            Box {
                IconButton(menuAc) { Icon(Icons.Rounded.MoreVert, "Diğer") }
                DropdownMenu(menuAcik, menuKapat) {
                    DropdownMenuItem({ Text("Paylaş") }, { menuKapat(); d.paylas(b.id) }, leadingIcon = { Icon(Icons.Rounded.Share, null) })
                    if (b.tur == "pdf") DropdownMenuItem({ Text("Sayfaları düzenle") }, { menuKapat(); d.duzenleBasla(b.id) },
                        leadingIcon = { Icon(Icons.Rounded.AutoAwesomeMosaic, null) })
                    DropdownMenuItem({ Text("Yeniden adlandır") }, adDegistir, leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, null) })
                    DropdownMenuItem({ Text("Sil", color = Renk.Kirmizi) }, silSor, leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = Renk.Kirmizi) })
                }
            }
        }
    }
}
