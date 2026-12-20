package com.celikgames.pdfoku

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.view.WindowManager
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.lang.ref.WeakReference
import java.util.Calendar

/** Uygulama bağlamı, açık ekran ve sonuç pencereleri (MainActivity atar) */
@SuppressLint("StaticFieldLeak")
object AndroidBaglam {
    lateinit var ctx: Context
    var etkinlik = WeakReference<Activity>(null)
    var pdfSecici: (Array<String>, (Uri?) -> Unit) -> Unit = { _, _ -> }
    var resimSecici: ((List<Uri>) -> Unit) -> Unit = {}
    var kameraAc: (Uri, (Boolean) -> Unit) -> Unit = { _, s -> s(false) }
}

actual object Depo {
    private val sp get() = AndroidBaglam.ctx.getSharedPreferences("pdfoku", Context.MODE_PRIVATE)
    actual fun oku(anahtar: String): String? = sp.getString(anahtar, null)
    actual fun yaz(anahtar: String, deger: String?) { sp.edit().apply { if (deger == null) remove(anahtar) else putString(anahtar, deger) }.apply() }
}

actual fun simdiMs(): Long = System.currentTimeMillis()

actual fun yerelTarih(ms: Long): IntArray {
    val c = Calendar.getInstance().apply { timeInMillis = ms }
    return intArrayOf(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
}

actual object Dosyalar {
    private val klasor: File get() = File(AndroidBaglam.ctx.filesDir, "pdf").apply { mkdirs() }
    private val gecici: File get() = File(AndroidBaglam.ctx.cacheDir, "resim").apply { mkdirs() }

    actual fun yol(dosya: String): String = File(klasor, dosya).absolutePath
    actual fun yeniAd(uzanti: String): String = "d" + System.currentTimeMillis() + (100..999).random() + "." + uzanti
    actual fun boyut(dosya: String): Long = File(klasor, dosya).let { if (it.exists()) it.length() else 0 }
    actual fun sil(dosya: String) { File(klasor, dosya).delete() }

    /** content:// adresindeki PDF'i klasöre kopyalar (başka uygulamadan açma ve dosya seçici için) */
    fun kopyala(uri: Uri): SecilenDosya? = runCatching {
        val cr = AndroidBaglam.ctx.contentResolver
        var ad = "Belge"
        cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0)?.let { ad = it } }
        if (uri.scheme == "file") uri.lastPathSegment?.let { ad = it }
        val uz = Turler.uzanti(ad)
        val pdf = Turler.UZANTILAR[uz].let { it == null || it == "pdf" }
        val hedef = yeniAd(if (pdf) "pdf" else uz)
        cr.openInputStream(uri)!!.use { g -> FileOutputStream(File(klasor, hedef)).use { g.copyTo(it) } }
        // PDF mi? (%PDF imzası) — Word/Excel vb. olduğu gibi saklanır
        if (pdf) {
            val bas = File(klasor, hedef).inputStream().use { val b = ByteArray(5); it.read(b); String(b) }
            if (!bas.startsWith("%PDF")) { sil(hedef); return null }
        }
        SecilenDosya(hedef, ad, boyut(hedef))
    }.getOrNull()

    private val ana = android.os.Handler(android.os.Looper.getMainLooper())
    /** Kopyalama arka planda, sonuç ana iş parçacığında */
    private fun <T> arkada(is_: () -> T, sonuc: (T) -> Unit) = Thread { val v = is_(); ana.post { sonuc(v) } }.start()

    actual fun pdfSec(sonuc: (SecilenDosya?) -> Unit) = AndroidBaglam.pdfSecici(arrayOf("application/pdf")) { uri ->
        if (uri == null) sonuc(null) else arkada({ kopyala(uri) }, sonuc)
    }

    private val BELGE_MIME = arrayOf(
        "application/pdf", "text/plain", "text/csv", "text/comma-separated-values", "application/rtf",
        "application/msword", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.ms-excel", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "application/vnd.ms-powerpoint", "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "application/vnd.oasis.opendocument.text", "application/vnd.oasis.opendocument.spreadsheet", "application/vnd.oasis.opendocument.presentation",
    )

    actual fun belgeSec(sonuc: (SecilenDosya?) -> Unit) = AndroidBaglam.pdfSecici(BELGE_MIME) { uri ->
        if (uri == null) sonuc(null) else arkada({ kopyala(uri) }, sonuc)
    }

    private fun mime(dosya: String) = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(Turler.uzanti(dosya)) ?: "application/octet-stream"

    /** Android'de Word/Excel göstericisi yok: telefondaki uygun uygulamayla (Word, Excel, Google Dokümanlar, WPS…) açılır */
    actual fun belgeGoster(dosya: String, ad: String): Boolean {
        val a = AndroidBaglam.etkinlik.get() ?: return false
        return runCatching {
            val uri = FileProvider.getUriForFile(a, a.packageName + ".dosyalar", File(klasor, dosya))
            val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime(dosya)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            a.startActivity(Intent.createChooser(i, ad))
            true
        }.getOrDefault(false)
    }

    actual fun tarayiciVar(): Boolean = false
    actual fun tara(sonuc: (List<String>) -> Unit) = sonuc(emptyList())

    actual fun resimSec(sonuc: (List<String>) -> Unit) = AndroidBaglam.resimSecici { uriler ->
        val cr = AndroidBaglam.ctx.contentResolver
        arkada({
            uriler.mapNotNull { u ->
                runCatching {
                    val f = File(gecici, "r" + System.nanoTime() + ".jpg")
                    cr.openInputStream(u)!!.use { g -> FileOutputStream(f).use { g.copyTo(it) } }
                    f.absolutePath
                }.getOrNull()
            }
        }, sonuc)
    }

    actual fun kamera(sonuc: (String?) -> Unit) {
        val f = File(gecici, "k" + System.nanoTime() + ".jpg")
        val uri = FileProvider.getUriForFile(AndroidBaglam.ctx, AndroidBaglam.ctx.packageName + ".dosyalar", f)
        AndroidBaglam.kameraAc(uri) { ok -> sonuc(if (ok && f.exists() && f.length() > 0) f.absolutePath else null) }
    }

    actual fun paylas(dosya: String, ad: String) {
        val a = AndroidBaglam.etkinlik.get() ?: return
        runCatching {
            // paylaşımda anlamlı ad görünsün diye geçici kopya
            val p = File(AndroidBaglam.ctx.cacheDir, "paylas").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
            val f = File(p, ad.replace(Regex("[\\\\/:*?\"<>|]"), "_"))
            File(klasor, dosya).copyTo(f, overwrite = true)
            val uri = FileProvider.getUriForFile(a, a.packageName + ".dosyalar", f)
            val i = Intent(Intent.ACTION_SEND).setType(mime(dosya)).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            a.startActivity(Intent.createChooser(i, "Paylaş"))
        }
    }
}

/** Android'in yerleşik PDF çizicisi. Aynı anda tek sayfa açılabildiği için kilitli. */
actual class PdfBelge(private val pfd: ParcelFileDescriptor, private val r: PdfRenderer) {
    private val kilit = Mutex()
    private val oranlar = FloatArray(r.pageCount) { i -> runCatching { r.openPage(i).use { it.width.toFloat() / it.height } }.getOrDefault(0.707f) }
    private var kapali = false
    actual val sayfaSayisi: Int = r.pageCount
    actual fun oran(sayfa: Int): Float = oranlar.getOrElse(sayfa) { 0.707f }
    private suspend fun bitmap(sayfa: Int, genislik: Int): Bitmap? = withContext(Dispatchers.IO) {
        kilit.withLock {
            if (kapali || sayfa !in 0 until sayfaSayisi) return@withLock null
            runCatching {
                r.openPage(sayfa).use { s ->
                    val g = genislik.coerceIn(64, 2600)
                    val y = (g / (s.width.toFloat() / s.height)).toInt().coerceAtLeast(1)
                    val bmp = Bitmap.createBitmap(g, y, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(Color.WHITE)
                    s.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bmp
                }
            }.getOrNull()
        }
    }
    actual suspend fun ciz(sayfa: Int, genislik: Int): ImageBitmap? = bitmap(sayfa, genislik)?.asImageBitmap()
    /** Android'in PDF çizicisi yazı katmanı vermez: sayfa yüksek çözünürlükte çizilip OCR yapılır */
    actual suspend fun metin(sayfa: Int): String? = bitmap(sayfa, 2200)?.let { ocr(it) }
    actual fun kapat() {
        kapali = true
        runCatching { r.close() }; runCatching { pfd.close() }
    }
}

actual suspend fun pdfAc(dosya: String): PdfBelge? = withContext(Dispatchers.IO) {
    runCatching {
        val pfd = ParcelFileDescriptor.open(File(Dosyalar.yol(dosya)), ParcelFileDescriptor.MODE_READ_ONLY)
        PdfBelge(pfd, PdfRenderer(pfd))
    }.getOrNull()
}

/** EXIF yönünü uygulayarak küçültülmüş bitmap */
private fun bitmapOku(yol: String, enFazla: Int): Bitmap? {
    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(yol, o)
    if (o.outWidth <= 0) return null
    var ornek = 1
    while (maxOf(o.outWidth, o.outHeight) / (ornek * 2) >= enFazla) ornek *= 2
    val bmp = BitmapFactory.decodeFile(yol, BitmapFactory.Options().apply { inSampleSize = ornek }) ?: return null
    val yon = runCatching { ExifInterface(yol).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    val aci = when (yon) { ExifInterface.ORIENTATION_ROTATE_90 -> 90f; ExifInterface.ORIENTATION_ROTATE_180 -> 180f; ExifInterface.ORIENTATION_ROTATE_270 -> 270f; else -> 0f }
    return if (aci == 0f) bmp else Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(aci) }, true)
}

actual suspend fun resimYukle(yol: String, enFazla: Int): ImageBitmap? = withContext(Dispatchers.IO) { runCatching { bitmapOku(yol, enFazla)?.asImageBitmap() }.getOrNull() }

private fun filtreAndroid(f: Filtre): ColorMatrixColorFilter? = when (f) {
    Filtre.Renkli -> null
    Filtre.Gri -> ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
    Filtre.Belge -> ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
        0.6f, 1.2f, 0.2f, 0f, -110f, 0.6f, 1.2f, 0.2f, 0f, -110f, 0.6f, 1.2f, 0.2f, 0f, -110f, 0f, 0f, 0f, 1f, 0f)))
    Filtre.Canli -> ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
        1.3f, -0.1f, -0.1f, 0f, -10f, -0.1f, 1.3f, -0.1f, 0f, -10f, -0.1f, -0.1f, 1.3f, 0f, -10f, 0f, 0f, 0f, 1f, 0f)))
}

/**
 * Fotoğraflardan PDF (Android PdfDocument). Sayfa birimi 1/72 inç (A4 = 595x842).
 * Resim önce filtre + döndürme ile JPEG'e sıkıştırılır (kaliteye göre) — PDF boyutu küçük kalsın diye.
 */
actual suspend fun pdfYap(resimler: List<Resim>, ayar: PdfAyari, cikti: String, ilerleme: (Float) -> Unit): Int = withContext(Dispatchers.IO) {
    val pdf = PdfDocument()
    var sayfa = 0
    try {
        val enFazla = when { ayar.kalite <= 65 -> 1400; ayar.kalite <= 85 -> 2000; else -> 2800 }
        resimler.forEachIndexed { i, r ->
            var bmp = bitmapOku(r.yol, enFazla) ?: return@forEachIndexed
            if (r.donme != 0) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(r.donme.toFloat()) }, true)
            // filtre uygula + JPEG ile sıkıştır
            val islenmis = Bitmap.createBitmap(bmp.width, bmp.height, Bitmap.Config.ARGB_8888)
            Canvas(islenmis).apply { drawColor(Color.WHITE); drawBitmap(bmp, 0f, 0f, Paint().apply { colorFilter = filtreAndroid(ayar.filtre); isFilterBitmap = true }) }
            val bayt = java.io.ByteArrayOutputStream().also { islenmis.compress(Bitmap.CompressFormat.JPEG, ayar.kalite, it) }.toByteArray()
            val son = BitmapFactory.decodeByteArray(bayt, 0, bayt.size)
            val (sg, sy) = if (ayar.boyut == SayfaBoyu.A4) { if (son.width > son.height) 842 to 595 else 595 to 842 }
                else { val k = 842f / maxOf(son.width, son.height); (son.width * k).toInt() to (son.height * k).toInt() }
            val pay = if (ayar.kenar) 24f else 0f
            val s = pdf.startPage(PdfDocument.PageInfo.Builder(sg, sy, sayfa + 1).create())
            val alanG = sg - 2 * pay; val alanY = sy - 2 * pay
            val k = minOf(alanG / son.width, alanY / son.height)
            val w = son.width * k; val h = son.height * k
            val x = (sg - w) / 2; val y = (sy - h) / 2
            s.canvas.drawColor(Color.WHITE)
            s.canvas.drawBitmap(son, null, RectF(x, y, x + w, y + h), Paint().apply { isFilterBitmap = true })
            pdf.finishPage(s)
            sayfa++
            bmp.recycle(); islenmis.recycle(); son.recycle()
            withContext(Dispatchers.Main) { ilerleme((i + 1f) / resimler.size) }
        }
        if (sayfa > 0) FileOutputStream(File(Dosyalar.yol(cikti))).use { pdf.writeTo(it) }
        sayfa
    } catch (_: Throwable) {
        0
    } finally {
        pdf.close()
    }
}

/**
 * Sayfa düzenle / birleştir (pdfbox-android): sayfalar resme çevrilmeden kopyalanır.
 * Kalıtsal özellikler (MediaBox, CropBox, Resources, Rotate) yeni sayfaya açıkça yazılır.
 */
actual suspend fun pdfDuzenle(sayfalar: List<DuzenSayfa>, cikti: String): Int = withContext(Dispatchers.IO) {
    com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(AndroidBaglam.ctx)
    val acik = mutableMapOf<String, com.tom_roush.pdfbox.pdmodel.PDDocument>()
    val yeni = com.tom_roush.pdfbox.pdmodel.PDDocument()
    try {
        for (s in sayfalar) {
            val kaynak = acik.getOrPut(s.dosya) {
                com.tom_roush.pdfbox.pdmodel.PDDocument.load(File(Dosyalar.yol(s.dosya))).also { it.isAllSecurityToBeRemoved = true }
            }
            val p = kaynak.getPage(s.sayfa)
            val y = yeni.importPage(p)
            y.mediaBox = p.mediaBox
            y.cropBox = p.cropBox
            y.resources = p.resources
            y.rotation = ((p.rotation + s.donme) % 360 + 360) % 360
        }
        FileOutputStream(File(Dosyalar.yol(cikti))).use { yeni.save(it) }
        yeni.numberOfPages
    } catch (_: Throwable) {
        0
    } finally {
        runCatching { yeni.close() }
        acik.values.forEach { runCatching { it.close() } }
    }
}

/* ---------------- yazı tanıma (ML Kit, telefonda) ---------------- */
private val tanima by lazy { com.google.mlkit.vision.text.TextRecognition.getClient(com.google.mlkit.vision.text.latin.TextRecognizerOptions.DEFAULT_OPTIONS) }

private suspend fun ocr(bmp: Bitmap): String? = kotlinx.coroutines.suspendCancellableCoroutine { k ->
    runCatching {
        tanima.process(com.google.mlkit.vision.common.InputImage.fromBitmap(bmp, 0))
            .addOnSuccessListener { sonuc ->
                // bloklar arasında boş satır: paragraflar ayrık kalsın
                k.resumeWith(Result.success(sonuc.textBlocks.joinToString("\n\n") { it.text }))
            }
            .addOnFailureListener { k.resumeWith(Result.success(null)) }
    }.onFailure { k.resumeWith(Result.success(null)) }
}

actual suspend fun metinOku(yol: String): String? {
    val bmp = withContext(Dispatchers.IO) { runCatching { bitmapOku(yol, 2600) }.getOrNull() } ?: return null
    return ocr(bmp)
}

actual fun panoyaKopyala(metin: String) {
    val p = AndroidBaglam.ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    p.setPrimaryClip(android.content.ClipData.newPlainText("PDF Oku", metin))
}

actual fun metinDosyasi(ad: String, uzanti: String, mime: String, bayt: ByteArray, kaydet: Boolean): String? = runCatching {
    val ctx = AndroidBaglam.ctx
    val tamAd = "$ad.$uzanti"
    if (kaydet && android.os.Build.VERSION.SDK_INT >= 29) {
        // İndirilenler/PDF Oku klasörüne (izin gerekmez)
        val d = android.content.ContentValues().apply {
            put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, tamAd)
            put(android.provider.MediaStore.MediaColumns.MIME_TYPE, mime)
            put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS + "/PDF Oku")
        }
        val uri = ctx.contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, d)!!
        ctx.contentResolver.openOutputStream(uri)!!.use { it.write(bayt) }
        "İndirilenler › PDF Oku › $tamAd"
    } else {
        // paylaşım (eski Android'de kaydetme de paylaşım penceresiyle)
        val a = AndroidBaglam.etkinlik.get() ?: return@runCatching null
        val p = File(ctx.cacheDir, "paylas").apply { mkdirs() }
        val f = File(p, tamAd); f.writeBytes(bayt)
        val uri = FileProvider.getUriForFile(a, a.packageName + ".dosyalar", f)
        a.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), if (kaydet) "Kaydet" else "Paylaş"))
        if (kaydet) "paylaşım penceresi" else "paylaşıldı"
    }
}.getOrNull()

actual fun ekraniAcikTut(acik: Boolean) {
    val a = AndroidBaglam.etkinlik.get() ?: return
    a.runOnUiThread { if (acik) a.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else a.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
}

object AdMob {
    val SERIT get() = if (BuildConfig.REKLAM_TEST) "ca-app-pub-3940256099942544/9214589741" else BuildConfig.SERIT_BIRIMI
    val GECIS get() = if (BuildConfig.REKLAM_TEST) "ca-app-pub-3940256099942544/1033173712" else BuildConfig.GECIS_BIRIMI
    private var reklam: com.google.android.gms.ads.interstitial.InterstitialAd? = null
    private var son = 0L
    private val acilis = System.currentTimeMillis()

    fun gecisYukle() {
        runCatching {
            com.google.android.gms.ads.interstitial.InterstitialAd.load(AndroidBaglam.ctx, GECIS, AdRequest.Builder().build(),
                object : com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback() {
                    override fun onAdLoaded(r: com.google.android.gms.ads.interstitial.InterstitialAd) { reklam = r }
                    override fun onAdFailedToLoad(e: com.google.android.gms.ads.LoadAdError) { reklam = null }
                })
        }
    }

    // Ödüllü (Yazıya Çevir): Android AdMob uygulaması açılınca gerçek birim; şimdilik Google'ın test birimi
    const val ODULLU = "ca-app-pub-3940256099942544/5224354917"
    private var odullu: com.google.android.gms.ads.rewarded.RewardedAd? = null
    fun odulluYukle() {
        runCatching {
            com.google.android.gms.ads.rewarded.RewardedAd.load(AndroidBaglam.ctx, ODULLU, AdRequest.Builder().build(),
                object : com.google.android.gms.ads.rewarded.RewardedAdLoadCallback() {
                    override fun onAdLoaded(r: com.google.android.gms.ads.rewarded.RewardedAd) { odullu = r }
                    override fun onAdFailedToLoad(e: com.google.android.gms.ads.LoadAdError) { odullu = null }
                })
        }
    }
    fun odulluGoster(sonuc: (String) -> Unit) {
        val a = AndroidBaglam.etkinlik.get(); val r = odullu
        if (a == null || r == null) { odulluYukle(); sonuc("yok"); return }
        odullu = null
        var kazandi = false
        r.fullScreenContentCallback = object : com.google.android.gms.ads.FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { odulluYukle(); sonuc(if (kazandi) "odul" else "vazgecti") }
            override fun onAdFailedToShowFullScreenContent(e: com.google.android.gms.ads.AdError) { odulluYukle(); sonuc("yok") }
        }
        runCatching { r.show(a) { kazandi = true } }.onFailure { sonuc("yok") }
    }

    /** En az 2 dk arayla, açılıştan sonraki ilk 1 dk yok */
    fun gecisGoster() {
        val a = AndroidBaglam.etkinlik.get() ?: return
        val r = reklam ?: run { gecisYukle(); return }
        val simdi = System.currentTimeMillis()
        if (simdi - son < 120_000 || simdi - acilis < 60_000) return
        son = simdi; reklam = null
        r.fullScreenContentCallback = object : com.google.android.gms.ads.FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { gecisYukle() }
        }
        runCatching { r.show(a) }
    }
}

actual fun gecisReklami() = AdMob.gecisGoster()
actual fun odulluReklam(sonuc: (String) -> Unit) = AdMob.odulluGoster(sonuc)

@Composable
actual fun ReklamSeridi() {
    val genislik = LocalConfiguration.current.screenWidthDp
    AndroidView(
        modifier = Modifier.fillMaxWidth(),
        factory = { c ->
            AdView(c).apply {
                setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(c, genislik))
                adUnitId = AdMob.SERIT
                runCatching { loadAd(AdRequest.Builder().build()) }
            }
        },
        onRelease = { it.destroy() },
    )
}
