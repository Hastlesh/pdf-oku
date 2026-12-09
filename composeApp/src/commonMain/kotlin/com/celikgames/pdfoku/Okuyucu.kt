package com.celikgames.pdfoku

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

/** Gece okuma: renkleri ters çevirir (beyaz sayfa → koyu) */
private val GECE = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
    -0.88f, 0f, 0f, 0f, 235f,
    0f, -0.88f, 0f, 0f, 235f,
    0f, 0f, -0.88f, 0f, 235f,
    0f, 0f, 0f, 1f, 0f,
)))

/** Açık belgenin sayfa resimleri: yakındaki sayfalar tutulur, uzaktakiler atılır */
class SayfaOnbellek(val belge: PdfBelge) {
    val resim = mutableStateMapOf<Int, Pair<Int, ImageBitmap>>()   // sayfa → (genişlik, resim)
    suspend fun iste(sayfa: Int, genislik: Int) {
        val v = resim[sayfa]
        if (v != null && v.first >= genislik) return
        belge.ciz(sayfa, genislik)?.let { resim[sayfa] = genislik to it }
    }
    fun temizle(merkez: Int) {
        resim.keys.filter { kotlin.math.abs(it - merkez) > 8 }.forEach { resim.remove(it) }
    }
}

@Composable
fun OkuyucuEkrani(d: UygulamaDurum, id: String) {
    val b = d.belge(id) ?: run { d.geri(); return }
    var belge by remember(id) { mutableStateOf<PdfBelge?>(null) }
    var hata by remember(id) { mutableStateOf(false) }
    LaunchedEffect(id) {
        val p = pdfAc(b.dosya)
        if (p == null || p.sayfaSayisi == 0) hata = true else { belge = p; d.sayfaKaydet(id, b.sayfa.coerceIn(0, p.sayfaSayisi - 1), p.sayfaSayisi) }
    }
    DisposableEffect(id) {
        ekraniAcikTut(d.ayar.ekranAcik)
        onDispose { ekraniAcikTut(false); belge?.kapat() }
    }
    val p = belge
    when {
        hata -> Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("⚠️", fontSize = 56.sp)
            Text("Bu PDF açılamadı", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text("Dosya bozuk ya da parola korumalı olabilir.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            TextButton({ d.geri() }) { Text("Geri dön") }
        }
        p == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        else -> Okuyucu(d, b, p)
    }
}

@OptIn(kotlinx.coroutines.FlowPreview::class)
@Composable
private fun Okuyucu(d: UygulamaDurum, b: Belge, p: PdfBelge) {
    val kapsam = rememberCoroutineScope()
    val onbellek = remember(p) { SayfaOnbellek(p) }
    val gece = d.ayar.geceOkuma
    val yatay = d.ayar.yatay
    var cubuklar by remember { mutableStateOf(true) }
    var olcek by remember { mutableFloatStateOf(1f) }
    var ofsetX by remember { mutableFloatStateOf(0f) }
    var menu by remember { mutableStateOf(false) }
    var ozet by remember { mutableStateOf<String?>(null) }   // "kucuk" | "yer" | "git"
    val liste = rememberLazyListState(initialFirstVisibleItemIndex = b.sayfa.coerceIn(0, p.sayfaSayisi - 1))
    val sayfalar = rememberPagerState(initialPage = b.sayfa.coerceIn(0, p.sayfaSayisi - 1)) { p.sayfaSayisi }
    val simdiki = if (yatay) sayfalar.currentPage else liste.firstVisibleItemIndex

    // okunan sayfayı kaydet + uzaktaki resimleri bırak
    LaunchedEffect(yatay) {
        snapshotFlow { if (yatay) sayfalar.currentPage else liste.firstVisibleItemIndex }.debounce(400).collect { s ->
            d.sayfaKaydet(b.id, s, p.sayfaSayisi); onbellek.temizle(s)
        }
    }
    fun git(s: Int) { kapsam.launch { val h = s.coerceIn(0, p.sayfaSayisi - 1); if (yatay) sayfalar.scrollToPage(h) else liste.scrollToItem(h) } }

    Box(Modifier.fillMaxSize().background(if (gece) Color(0xFF151515) else Color(0xFFE9E6E7))) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val genPx = with(LocalDensity.current) { maxWidth.toPx() }
            val cizGen = (genPx * (if (olcek > 1.6f) 2f else 1f)).toInt().coerceIn(300, 2600)
            val sinir = { x: Float -> val m = (olcek - 1f) * genPx / 2f; x.coerceIn(-m, m) }
            val yakinlastir = Modifier
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val e = awaitPointerEvent(PointerEventPass.Initial)
                            if (e.changes.count { it.pressed } >= 2) {
                                olcek = (olcek * e.calculateZoom()).coerceIn(1f, 5f)
                                ofsetX = sinir(ofsetX + e.calculatePan().x)
                                e.changes.forEach { if (it.positionChanged()) it.consume() }
                            } else if (olcek > 1.01f) {
                                ofsetX = sinir(ofsetX + e.calculatePan().x)
                            }
                        } while (e.changes.any { it.pressed })
                        if (olcek < 1.05f) { olcek = 1f; ofsetX = 0f }
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { cubuklar = !cubuklar },
                        onDoubleTap = { if (olcek > 1.2f) { olcek = 1f; ofsetX = 0f } else olcek = 2.5f },
                    )
                }
            Box(Modifier.fillMaxSize().then(yakinlastir).graphicsLayer { scaleX = olcek; scaleY = olcek; translationX = ofsetX }) {
                if (yatay) {
                    HorizontalPager(sayfalar, Modifier.fillMaxSize(), userScrollEnabled = olcek <= 1.01f, beyondViewportPageCount = 1) { s ->
                        Box(Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) { Sayfa(onbellek, s, cizGen, gece) }
                    }
                } else {
                    LazyColumn(state = liste, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 64.dp, horizontal = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(p.sayfaSayisi, key = { it }) { s -> Sayfa(onbellek, s, cizGen, gece) }
                    }
                }
            }
        }

        // ---- üst çubuk ----
        AnimatedVisibility(cubuklar, enter = fadeIn(), exit = fadeOut()) {
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)).padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton({ d.geri() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Geri") }
                Text(b.ad, Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val imli = simdiki in (d.belge(b.id)?.yerImleri ?: emptyList())
                IconButton({ d.yerImi(b.id, simdiki) }) { Icon(if (imli) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, "Yer imi", tint = if (imli) Renk.Kirmizi else MaterialTheme.colorScheme.onSurface) }
                IconButton({ ozet = "kucuk" }) { Icon(Icons.Rounded.GridView, "Sayfalar") }
                Box {
                    IconButton({ menu = true }) { Icon(Icons.Rounded.MoreVert, "Diğer") }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem({ Text("Sayfaya git") }, { menu = false; ozet = "git" }, leadingIcon = { Icon(Icons.Rounded.Pin, null) })
                        DropdownMenuItem({ Text("Yer imleri") }, { menu = false; ozet = "yer" }, leadingIcon = { Icon(Icons.Rounded.Bookmarks, null) })
                        DropdownMenuItem({ Text("Bu sayfayı yazıya çevir") }, { menu = false; d.pdfYaziyaCevir(b.dosya, "${b.ad} - sayfa ${simdiki + 1}", simdiki..simdiki) },
                            leadingIcon = { Icon(Icons.Rounded.TextFields, null) })
                        DropdownMenuItem({ Text("Tüm PDF'i yazıya çevir") }, { menu = false; d.pdfYaziyaCevir(b.dosya, b.ad, 0 until minOf(p.sayfaSayisi, 100)) },
                            leadingIcon = { Icon(Icons.Rounded.Description, null) })
                        DropdownMenuItem({ Text(if (gece) "Gündüz okuma" else "Gece okuma") }, { menu = false; d.ayarla { it.copy(geceOkuma = !gece) } },
                            leadingIcon = { Icon(if (gece) Icons.Rounded.LightMode else Icons.Rounded.DarkMode, null) })
                        DropdownMenuItem({ Text(if (yatay) "Alt alta kaydır" else "Sayfa sayfa (yatay)") }, {
                            menu = false; val s = simdiki; d.ayarla { it.copy(yatay = !yatay) }; olcek = 1f; ofsetX = 0f
                            kapsam.launch { if (!yatay) sayfalar.scrollToPage(s) else liste.scrollToItem(s) }
                        }, leadingIcon = { Icon(if (yatay) Icons.Rounded.SwapVert else Icons.Rounded.SwapHoriz, null) })
                        DropdownMenuItem({ Text("Paylaş") }, { menu = false; d.paylas(b.id) }, leadingIcon = { Icon(Icons.Rounded.Share, null) })
                    }
                }
            }
        }

        // ---- alt çubuk: sayfa kaydırıcı ----
        AnimatedVisibility(cubuklar, Modifier.align(Alignment.BottomCenter), enter = fadeIn(), exit = fadeOut()) {
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)).padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("${simdiki + 1} / ${p.sayfaSayisi}", fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.width(84.dp))
                if (p.sayfaSayisi > 1) Slider(
                    value = simdiki.toFloat(), onValueChange = { git(it.toInt()) }, valueRange = 0f..(p.sayfaSayisi - 1).toFloat(),
                    modifier = Modifier.weight(1f), colors = SliderDefaults.colors(thumbColor = Renk.Kirmizi, activeTrackColor = Renk.Kirmizi, inactiveTrackColor = Renk.Kirmizi.copy(alpha = 0.18f)),
                )
            }
        }
        // çubuklar gizliyken küçük sayfa göstergesi
        if (!cubuklar) Text("${simdiki + 1}/${p.sayfaSayisi}", Modifier.align(Alignment.BottomEnd).padding(14.dp).clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 12.dp, vertical = 5.dp), color = Color.White, fontSize = 13.sp)

        when (ozet) {
            "kucuk" -> KucukResimPaneli(onbellek, p.sayfaSayisi, simdiki, d.belge(b.id)?.yerImleri.orEmpty(), gece, { ozet = null }) { git(it); ozet = null }
            "yer" -> YerImleriPaneli(d.belge(b.id)?.yerImleri.orEmpty(), { ozet = null }) { git(it); ozet = null }
            "git" -> SayfayaGit(p.sayfaSayisi, { ozet = null }) { git(it); ozet = null }
        }
    }
}

@Composable
private fun Sayfa(o: SayfaOnbellek, s: Int, genislik: Int, gece: Boolean, modifier: Modifier = Modifier) {
    val oran = remember(s) { o.belge.oran(s).takeIf { it > 0.05f } ?: 0.707f }
    LaunchedEffect(s, genislik) { o.iste(s, genislik) }
    Box(modifier.fillMaxWidth().aspectRatio(oran).background(if (gece) Color(0xFF232323) else Color.White), contentAlignment = Alignment.Center) {
        val r = o.resim[s]?.second
        if (r != null) Image(r, "Sayfa ${s + 1}", Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds, colorFilter = if (gece) GECE else null)
        else CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp, color = Renk.Kirmizi)
    }
}

@Composable
private fun Panel(baslik: String, kapat: () -> Unit, icerik: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable(onClick = kapat)) {
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(560.dp).clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
            .background(MaterialTheme.colorScheme.surface).clickable(enabled = false) {}) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 6.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(baslik, Modifier.weight(1f), fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                IconButton(kapat) { Icon(Icons.Rounded.Close, "Kapat") }
            }
            icerik()
        }
    }
}

@Composable
private fun KucukResimPaneli(o: SayfaOnbellek, toplam: Int, simdiki: Int, imler: List<Int>, gece: Boolean, kapat: () -> Unit, sec: (Int) -> Unit) {
    Panel("Sayfalar", kapat) {
        LazyVerticalGrid(GridCells.Fixed(3), contentPadding = PaddingValues(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items((0 until toplam).toList()) { s ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { sec(s) }) {
                    Box(Modifier.clip(RoundedCornerShape(8.dp)).border(if (s == simdiki) 3.dp else 1.dp, if (s == simdiki) Renk.Kirmizi else MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))) {
                        Sayfa(o, s, 260, gece)
                        if (s in imler) Icon(Icons.Rounded.Bookmark, null, Modifier.align(Alignment.TopEnd).padding(2.dp), tint = Renk.Kirmizi)
                    }
                    Text("${s + 1}", fontSize = 12.sp, fontWeight = if (s == simdiki) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}

@Composable
private fun YerImleriPaneli(imler: List<Int>, kapat: () -> Unit, sec: (Int) -> Unit) {
    Panel("Yer imleri", kapat) {
        if (imler.isEmpty()) Text("Henüz yer imi yok. Okurken üstteki 🔖 simgesine dokunarak sayfayı işaretleyebilirsin.",
            Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyColumn(contentPadding = PaddingValues(12.dp)) {
            items(imler) { s ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { sec(s) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Bookmark, null, tint = Renk.Kirmizi); Spacer(Modifier.width(12.dp))
                    Text("Sayfa ${s + 1}", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun SayfayaGit(toplam: Int, kapat: () -> Unit, git: (Int) -> Unit) {
    var metin by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = kapat,
        title = { Text("Sayfaya git") },
        text = {
            OutlinedTextField(metin, { metin = it.filter(Char::isDigit).take(5) }, singleLine = true, placeholder = { Text("1 - $toplam") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        },
        confirmButton = { TextButton({ metin.toIntOrNull()?.let { git(it - 1) } ?: kapat() }) { Text("Git") } },
        dismissButton = { TextButton(kapat) { Text("Vazgeç") } },
    )
}
