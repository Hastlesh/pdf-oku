package com.celikgames.pdfoku

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.rendering.PDFRenderer
import java.io.File
import java.util.Calendar
import javax.imageio.ImageIO

/** Masaüstü (yalnız test/ekran görüntüsü) */
actual object Depo {
    val harita = mutableMapOf<String, String>()
    actual fun oku(anahtar: String): String? = harita[anahtar]
    actual fun yaz(anahtar: String, deger: String?) { if (deger == null) harita.remove(anahtar) else harita[anahtar] = deger }
}

actual fun simdiMs(): Long = System.currentTimeMillis()

actual fun yerelTarih(ms: Long): IntArray {
    val c = Calendar.getInstance().apply { timeInMillis = ms }
    return intArrayOf(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
}

actual object Dosyalar {
    var klasor = File("ekran/pdf").apply { mkdirs() }
    actual fun yol(dosya: String): String = File(klasor, dosya).absolutePath
    actual fun pdfSec(sonuc: (SecilenDosya?) -> Unit) = sonuc(null)
    actual fun belgeSec(sonuc: (SecilenDosya?) -> Unit) = sonuc(null)
    actual fun belgeGoster(dosya: String, ad: String): Boolean = false
    actual fun tarayiciVar(): Boolean = false
    actual fun tara(sonuc: (List<String>) -> Unit) = sonuc(emptyList())
    actual fun resimSec(sonuc: (List<String>) -> Unit) = sonuc(emptyList())
    actual fun kamera(sonuc: (String?) -> Unit) = sonuc(null)
    actual fun paylas(dosya: String, ad: String) {}
    actual fun sil(dosya: String) { File(klasor, dosya).delete() }
    actual fun boyut(dosya: String): Long = File(klasor, dosya).let { if (it.exists()) it.length() else 0 }
    actual fun yeniAd(uzanti: String): String = "d" + System.nanoTime() + "." + uzanti
}

actual class PdfBelge(private val d: PDDocument) {
    private val r = PDFRenderer(d)
    private val kilit = Mutex()
    actual val sayfaSayisi: Int = d.numberOfPages
    actual fun oran(sayfa: Int): Float = d.getPage(sayfa).mediaBox.let { it.width / it.height }
    actual suspend fun ciz(sayfa: Int, genislik: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        kilit.withLock {
            runCatching {
                val olcek = genislik / d.getPage(sayfa).mediaBox.width
                r.renderImage(sayfa, olcek).toComposeImageBitmap()
            }.getOrNull()
        }
    }
    actual suspend fun metin(sayfa: Int): String? = withContext(Dispatchers.IO) {
        kilit.withLock { runCatching { org.apache.pdfbox.text.PDFTextStripper().apply { startPage = sayfa + 1; endPage = sayfa + 1 }.getText(d) }.getOrNull() }
    }
    actual fun kapat() { runCatching { d.close() } }
}

actual suspend fun metinOku(yol: String): String? = null
actual fun panoyaKopyala(metin: String) {}
actual fun metinDosyasi(ad: String, uzanti: String, mime: String, bayt: ByteArray, kaydet: Boolean): String? =
    runCatching { File("ekran", "$ad.$uzanti").writeBytes(bayt); "ekran/$ad.$uzanti" }.getOrNull()

actual suspend fun pdfAc(dosya: String): PdfBelge? = withContext(Dispatchers.IO) { runCatching { PdfBelge(Loader.loadPDF(File(Dosyalar.yol(dosya)))) }.getOrNull() }

actual suspend fun resimYukle(yol: String, enFazla: Int): ImageBitmap? = withContext(Dispatchers.IO) { runCatching { ImageIO.read(File(yol)).toComposeImageBitmap() }.getOrNull() }

actual suspend fun pdfYap(resimler: List<Resim>, ayar: PdfAyari, cikti: String, ilerleme: (Float) -> Unit): Int = 0

/** Android'deki pdfbox-android koduyla aynı mantık (PDFBox 3) — masaüstünde gerçek dosya üretip doğrulamak için */
actual suspend fun pdfDuzenle(sayfalar: List<DuzenSayfa>, cikti: String): Int = withContext(Dispatchers.IO) {
    val acik = mutableMapOf<String, PDDocument>()
    val yeni = PDDocument()
    try {
        for (s in sayfalar) {
            val kaynak = acik.getOrPut(s.dosya) { Loader.loadPDF(File(Dosyalar.yol(s.dosya))).also { it.isAllSecurityToBeRemoved = true } }
            val p = kaynak.getPage(s.sayfa)
            val y = yeni.importPage(p)
            y.mediaBox = p.mediaBox; y.cropBox = p.cropBox; y.resources = p.resources
            y.rotation = ((p.rotation + s.donme) % 360 + 360) % 360
        }
        yeni.save(File(Dosyalar.yol(cikti)))
        yeni.numberOfPages
    } catch (_: Throwable) { 0 } finally { runCatching { yeni.close() }; acik.values.forEach { runCatching { it.close() } } }
}

actual fun ekraniAcikTut(acik: Boolean) {}

actual fun gecisReklami() {}
actual fun odulluReklam(sonuc: (String) -> Unit) = sonuc("yok")

@Composable
actual fun ReklamSeridi() {}
