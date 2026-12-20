package com.celikgames.pdfoku

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
fun App(d: UygulamaDurum) {
    PdfTema(d.ayar.tema) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                Box(Modifier.weight(1f)) {
                    AnimatedContent(d.ekran, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "ekran") { e ->
                        when (e) {
                            is Ekran.Kitaplik -> KitaplikEkrani(d)
                            is Ekran.Okuyucu -> OkuyucuEkrani(d, e.id)
                            is Ekran.Olustur -> OlusturEkrani(d)
                            is Ekran.Yazi -> YaziEkrani(d)
                            is Ekran.Ayar -> AyarEkrani(d)
                            is Ekran.Duzenle -> DuzenleEkrani(d)
                        }
                    }
                }
                if (d.ekran is Ekran.Kitaplik) Box(Modifier.fillMaxWidth()) { ReklamSeridi() }
            }
            d.mesaj?.let { m ->
                LaunchedEffect(m) { delay(3000); d.mesaj = null }
                Snackbar(Modifier.align(Alignment.BottomCenter).padding(16.dp).padding(bottom = 50.dp)) { Text(m) }
            }
            d.ilerleme?.let { p ->
                AlertDialog(
                    onDismissRequest = {},
                    title = { Text("PDF hazırlanıyor…", fontWeight = FontWeight.Bold) },
                    text = {
                        Column {
                            LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(8.dp))
                            Text("%${(p * 100).toInt()}")
                        }
                    },
                    confirmButton = {},
                )
            }
            d.mesgul?.let { m ->
                AlertDialog(onDismissRequest = {}, confirmButton = {}, text = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        CircularProgressIndicator(); Spacer(Modifier.height(12.dp)); Text(m)
                    }
                })
            }
            if (d.odulSor != null) AlertDialog(
                onDismissRequest = { d.odulSor = null },
                title = { Text("Yazıya Çevir", fontWeight = FontWeight.Bold) },
                text = { Text("Bugünkü $YAZI_UCRETSIZ ücretsiz Yazıya Çevir hakkını kullandın. Kısa bir reklam izle, 30 dakika boyunca sınırsız kullan.") },
                confirmButton = { TextButton({ d.odulIzle() }) { Text("Reklam izle") } },
                dismissButton = { TextButton({ d.odulSor = null }) { Text("Vazgeç") } },
            )
            if (d.olusturdanCikSor) AlertDialog(
                onDismissRequest = { d.olusturdanCikSor = false },
                title = { Text("Çıkılsın mı?") },
                text = { Text("Seçtiğin ${d.resimler.size} fotoğraf PDF'e çevrilmeden bırakılacak.") },
                confirmButton = { TextButton({ d.olusturdanCik() }) { Text("Çık") } },
                dismissButton = { TextButton({ d.olusturdanCikSor = false }) { Text("Devam et") } },
            )
            if (d.duzendenCikSor) AlertDialog(
                onDismissRequest = { d.duzendenCikSor = false },
                title = { Text("Çıkılsın mı?") },
                text = { Text("Yaptığın değişiklikler kaydedilmeyecek. Asıl PDF zaten değişmez.") },
                confirmButton = { TextButton({ d.duzendenCik() }) { Text("Çık") } },
                dismissButton = { TextButton({ d.duzendenCikSor = false }) { Text("Devam et") } },
            )
            d.pdfSecici?.let { PdfSeciciPenceresi(d, it) }
        }
    }
}
