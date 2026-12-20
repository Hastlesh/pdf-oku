package com.celikgames.pdfoku

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitView
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarUnitDay
import platform.Foundation.NSCalendarUnitHour
import platform.Foundation.NSCalendarUnitMinute
import platform.Foundation.NSCalendarUnitMonth
import platform.Foundation.NSCalendarUnitYear
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSNumber
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSUserDefaults
import platform.Foundation.create
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.timeIntervalSince1970
import platform.UIKit.UIApplication
import platform.UIKit.UIView
import platform.posix.memcpy

/**
 * iPhone kütüphaneleri Swift tarafında (iosApp/Sources/Kopru.swift): PDFKit ile çizim, UIGraphicsPDFRenderer ile PDF yazma,
 * dosya/fotoğraf seçici, kamera, paylaşım, Google Mobile Ads.
 */
interface IosKopru {
    fun klasor(): String
    fun seritGorunum(): UIView
    fun pdfSec(sonuc: (String?, String?) -> Unit)
    fun resimSec(sonuc: (List<String>) -> Unit)
    fun kamera(sonuc: (String?) -> Unit)
    fun paylas(yol: String, ad: String)
    fun pdfAc(yol: String): Long
    fun pdfSayfaSayisi(kimlik: Long): Int
    fun pdfOran(kimlik: Long, sayfa: Int): Float
    fun pdfCiz(kimlik: Long, sayfa: Int, genislik: Int): NSData?
    fun pdfKapat(kimlik: Long)
    /** Sayfa yazısı: PDF yazı katmanı, yoksa Vision ile OCR */
    fun pdfMetin(kimlik: Long, sayfa: Int): String?
    /** Fotoğraftaki yazı (Vision, telefonda) */
    fun metinOku(yol: String): String?
    /** kaydet: Dosyalar > PDF Oku > Metinler; değilse paylaşım penceresi */
    fun metinDosyasi(ad: String, veri: NSData, kaydet: Boolean): String?
    fun resimVeri(yol: String, enFazla: Int): NSData?
    /** donmeler: "0,90,0" · filtre: 0 renkli 1 gri 2 belge 3 canlı · dönüş: sayfa sayısı */
    fun pdfYap(yollar: List<String>, donmeler: String, filtre: Int, a4: Boolean, kenar: Boolean, kalite: Int, cikti: String): Int
    /** PDF + Word/Excel/PowerPoint/TXT seçici → (dosya adı, görünen ad) */
    fun belgeSec(sonuc: (String?, String?) -> Unit)
    /** Quick Look ile göster (Word, Excel, PowerPoint, TXT, CSV yerleşik) */
    fun belgeGoster(yol: String, ad: String): Boolean
    /** VisionKit belge tarayıcı destekleniyor mu */
    fun tarayiciVar(): Boolean
    /** VisionKit belge tarayıcı → sayfa fotoğraflarının geçici yolları */
    fun tara(sonuc: (List<String>) -> Unit)
    /** Geçiş reklamı (sıklık sınırı Swift'te) */
    fun gecisGoster()
    /** Ödüllü reklam; sonuc: odul | vazgecti | yok */
    fun odulluGoster(sonuc: (String) -> Unit)
    /** PDFKit ile sayfa kopyala: yollar[i] dosyasının sayfalar[i]. sayfası, donmeler[i] derece ek dönme ("0,90") · dönüş: sayfa sayısı */
    fun pdfDuzenle(yollar: List<String>, sayfalar: String, donmeler: String, cikti: String): Int
}

object IosAyar {
    var kopru: IosKopru? = null
    var durum: UygulamaDurum? = null
}

actual object Depo {
    private val d get() = NSUserDefaults.standardUserDefaults
    actual fun oku(anahtar: String): String? = d.stringForKey("pdfoku.$anahtar")
    actual fun yaz(anahtar: String, deger: String?) { if (deger == null) d.removeObjectForKey("pdfoku.$anahtar") else d.setObject(deger, "pdfoku.$anahtar") }
}

actual fun simdiMs(): Long = (NSDate().timeIntervalSince1970 * 1000).toLong()

actual fun yerelTarih(ms: Long): IntArray {
    val t = NSCalendar.currentCalendar.components(
        NSCalendarUnitYear or NSCalendarUnitMonth or NSCalendarUnitDay or NSCalendarUnitHour or NSCalendarUnitMinute,
        NSDate.dateWithTimeIntervalSince1970(ms / 1000.0),
    )
    return intArrayOf(t.year.toInt(), t.month.toInt(), t.day.toInt(), t.hour.toInt(), t.minute.toInt())
}

@OptIn(ExperimentalForeignApi::class)
actual object Dosyalar {
    private val k get() = IosAyar.kopru
    private val klasor: String get() = k?.klasor() ?: ""
    actual fun yol(dosya: String): String = "$klasor/$dosya"
    actual fun pdfSec(sonuc: (SecilenDosya?) -> Unit) {
        val kp = k ?: return sonuc(null)
        kp.pdfSec { dosya, ad -> sonuc(if (dosya != null) SecilenDosya(dosya, ad ?: "Belge", boyut(dosya)) else null) }
    }
    actual fun belgeSec(sonuc: (SecilenDosya?) -> Unit) {
        val kp = k ?: return sonuc(null)
        kp.belgeSec { dosya, ad -> sonuc(if (dosya != null) SecilenDosya(dosya, ad ?: "Belge", boyut(dosya)) else null) }
    }
    actual fun belgeGoster(dosya: String, ad: String): Boolean = k?.belgeGoster(yol(dosya), ad) ?: false
    actual fun tarayiciVar(): Boolean = k?.tarayiciVar() ?: false
    actual fun tara(sonuc: (List<String>) -> Unit) { k?.tara(sonuc) ?: sonuc(emptyList()) }
    actual fun resimSec(sonuc: (List<String>) -> Unit) { k?.resimSec(sonuc) ?: sonuc(emptyList()) }
    actual fun kamera(sonuc: (String?) -> Unit) { k?.kamera(sonuc) ?: sonuc(null) }
    actual fun paylas(dosya: String, ad: String) { k?.paylas(yol(dosya), ad) }
    actual fun sil(dosya: String) { NSFileManager.defaultManager.removeItemAtPath(yol(dosya), null) }
    @OptIn(ExperimentalForeignApi::class)
    actual fun boyut(dosya: String): Long {
        val a = NSFileManager.defaultManager.attributesOfItemAtPath(yol(dosya), null) ?: return 0
        return (a[NSFileSize] as? NSNumber)?.longLongValue ?: 0
    }
    actual fun yeniAd(uzanti: String): String = "d" + simdiMs() + (100..999).random() + "." + uzanti
}

@OptIn(ExperimentalForeignApi::class)
private fun NSData.baytlar(): ByteArray {
    val n = length.toInt()
    val b = ByteArray(n)
    if (n > 0) b.usePinned { memcpy(it.addressOf(0), bytes, length) }
    return b
}

private fun NSData.resim(): ImageBitmap? = runCatching { org.jetbrains.skia.Image.makeFromEncoded(baytlar()).toComposeImageBitmap() }.getOrNull()

actual class PdfBelge(private val kimlik: Long) {
    private val kilit = Mutex()
    private val kp = IosAyar.kopru!!
    private var kapali = false
    actual val sayfaSayisi: Int = kp.pdfSayfaSayisi(kimlik)
    private val oranlar = FloatArray(sayfaSayisi) { kp.pdfOran(kimlik, it) }
    actual fun oran(sayfa: Int): Float = oranlar.getOrElse(sayfa) { 0.707f }
    actual suspend fun ciz(sayfa: Int, genislik: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        kilit.withLock { if (kapali) null else kp.pdfCiz(kimlik, sayfa, genislik.coerceIn(64, 2600))?.resim() }
    }
    actual suspend fun metin(sayfa: Int): String? = withContext(Dispatchers.IO) {
        kilit.withLock { if (kapali) null else kp.pdfMetin(kimlik, sayfa) }
    }
    actual fun kapat() { kapali = true; kp.pdfKapat(kimlik) }
}

actual suspend fun metinOku(yol: String): String? = withContext(Dispatchers.IO) { IosAyar.kopru?.metinOku(yol) }

actual fun panoyaKopyala(metin: String) { platform.UIKit.UIPasteboard.generalPasteboard.string = metin }

@OptIn(ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)
actual fun metinDosyasi(ad: String, uzanti: String, mime: String, bayt: ByteArray, kaydet: Boolean): String? {
    val veri = bayt.usePinned { NSData.create(bytes = it.addressOf(0), length = bayt.size.toULong()) }
    return IosAyar.kopru?.metinDosyasi("$ad.$uzanti", veri, kaydet)
}

actual suspend fun pdfAc(dosya: String): PdfBelge? = withContext(Dispatchers.IO) {
    val kp = IosAyar.kopru ?: return@withContext null
    val k = kp.pdfAc(Dosyalar.yol(dosya))
    if (k == 0L) null else PdfBelge(k)
}

actual suspend fun resimYukle(yol: String, enFazla: Int): ImageBitmap? = withContext(Dispatchers.IO) { IosAyar.kopru?.resimVeri(yol, enFazla)?.resim() }

actual suspend fun pdfYap(resimler: List<Resim>, ayar: PdfAyari, cikti: String, ilerleme: (Float) -> Unit): Int = withContext(Dispatchers.IO) {
    val kp = IosAyar.kopru ?: return@withContext 0
    withContext(Dispatchers.Main) { ilerleme(0.1f) }
    val n = kp.pdfYap(resimler.map { it.yol }, resimler.joinToString(",") { it.donme.toString() }, ayar.filtre.ordinal,
        ayar.boyut == SayfaBoyu.A4, ayar.kenar, ayar.kalite, Dosyalar.yol(cikti))
    withContext(Dispatchers.Main) { ilerleme(1f) }
    n
}

actual suspend fun pdfDuzenle(sayfalar: List<DuzenSayfa>, cikti: String): Int = withContext(Dispatchers.IO) {
    val kp = IosAyar.kopru ?: return@withContext 0
    kp.pdfDuzenle(sayfalar.map { Dosyalar.yol(it.dosya) }, sayfalar.joinToString(",") { it.sayfa.toString() },
        sayfalar.joinToString(",") { it.donme.toString() }, Dosyalar.yol(cikti))
}

actual fun ekraniAcikTut(acik: Boolean) { UIApplication.sharedApplication.idleTimerDisabled = acik }

actual fun gecisReklami() { if (!gosterimModu()) IosAyar.kopru?.gecisGoster() }
actual fun odulluReklam(sonuc: (String) -> Unit) {
    val k = IosAyar.kopru
    if (k == null || gosterimModu()) sonuc("yok") else k.odulluGoster(sonuc)
}

internal fun gosterimModu(): Boolean = NSProcessInfo.processInfo.environment["PDF_GOSTERIM"] == "1"

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun ReklamSeridi() {
    val k = IosAyar.kopru ?: return
    if (gosterimModu()) return
    UIKitView(factory = { k.seritGorunum() }, modifier = Modifier.fillMaxWidth().height(50.dp))
}
