package com.celikgames.pdfoku

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap

/** Küçük anahtar-değer deposu (yalnız bu telefonda) */
expect object Depo {
    fun oku(anahtar: String): String?
    fun yaz(anahtar: String, deger: String?)
}

expect fun simdiMs(): Long

/** [yıl, ay, gün, saat, dakika] */
expect fun yerelTarih(ms: Long): IntArray

/**
 * Dosya işleri. PDF'ler uygulamanın kendi klasöründe tutulur (iPhone'da "Dosyalar > PDF Oku" altında da görünür).
 * Sonuç geri çağrıları ana iş parçacığında çalışır.
 */
expect object Dosyalar {
    /** Uygulama klasöründeki dosyanın tam yolu */
    fun yol(dosya: String): String
    /** Telefondan PDF seç → klasöre kopyalanır */
    fun pdfSec(sonuc: (SecilenDosya?) -> Unit)
    /** Telefondan herhangi bir desteklenen belge seç (PDF, Word, Excel, PowerPoint, TXT) → klasöre kopyalanır, uzantı korunur */
    fun belgeSec(sonuc: (SecilenDosya?) -> Unit)
    /** PDF dışı belgeyi göster: iPhone'da Quick Look (Word/Excel/PowerPoint yerleşik), Android'de telefondaki uygun uygulama. false = açılamadı */
    fun belgeGoster(dosya: String, ad: String): Boolean
    /** Otomatik kenar bulan belge tarayıcı var mı (iPhone: VisionKit). Yoksa kamera kullanılır. */
    fun tarayiciVar(): Boolean
    /** Belge tarayıcı: birden çok sayfa, kenarları düzeltilmiş → geçici dosya yolları */
    fun tara(sonuc: (List<String>) -> Unit)
    /** Galeriden birden çok fotoğraf seç → geçici dosya yolları */
    fun resimSec(sonuc: (List<String>) -> Unit)
    /** Kamerayla belge fotoğrafı çek → geçici dosya yolu */
    fun kamera(sonuc: (String?) -> Unit)
    fun paylas(dosya: String, ad: String)
    fun sil(dosya: String)
    fun boyut(dosya: String): Long
    /** Yeni boş dosya adı (klasörde) */
    fun yeniAd(uzanti: String): String
}

/** Açık bir PDF: sayfa sayısı, sayfa oranları ve sayfa çizimi */
expect class PdfBelge {
    val sayfaSayisi: Int
    /** genişlik / yükseklik */
    fun oran(sayfa: Int): Float
    /** Sayfayı verilen piksel genişliğinde resme çevir (iş parçacığı güvenli) */
    suspend fun ciz(sayfa: Int, genislik: Int): ImageBitmap?
    /** Sayfadaki yazı: PDF'te yazı katmanı varsa o, yoksa telefonda yazı tanıma (OCR) */
    suspend fun metin(sayfa: Int): String?
    fun kapat()
}

/** Fotoğraftaki yazıyı telefonda tanır (OCR, internet gerekmez). Bulamazsa boş metin, hata olursa null. */
expect suspend fun metinOku(yol: String): String?

expect fun panoyaKopyala(metin: String)

/**
 * Metin/Word dosyası: kaydet=true → telefonda kalıcı yere (Android: İndirilenler, iPhone: Dosyalar > PDF Oku > Metinler),
 * kaydet=false → paylaşım penceresi. Dönüş: kullanıcıya gösterilecek yer adı ya da null (hata).
 */
expect fun metinDosyasi(ad: String, uzanti: String, mime: String, bayt: ByteArray, kaydet: Boolean): String?

/** Dosyayı aç (bozuksa / şifreliyse null) */
expect suspend fun pdfAc(dosya: String): PdfBelge?

/** Fotoğraf önizlemesi (en uzun kenar ≤ enFazla px, EXIF yönüne göre düz) */
expect suspend fun resimYukle(yol: String, enFazla: Int): ImageBitmap?

/** Fotoğraflardan PDF yazar (cikti: klasördeki dosya adı). Başarılıysa sayfa sayısı, değilse 0. */
expect suspend fun pdfYap(resimler: List<Resim>, ayar: PdfAyari, cikti: String, ilerleme: (Float) -> Unit): Int

/**
 * Var olan PDF sayfalarından yeni PDF yazar (sil / döndür / sırala / çıkar / birleştir).
 * Sayfalar kopyalanır, resme çevrilmez: yazı seçilebilir kalır, boyut büyümez. Kaynak dosyalar değişmez.
 * Başarılıysa sayfa sayısı, değilse 0.
 */
expect suspend fun pdfDuzenle(sayfalar: List<DuzenSayfa>, cikti: String): Int

/** Okurken ekran kararmasın */
expect fun ekraniAcikTut(acik: Boolean)

/** Tam ekran geçiş reklamı — sıklık sınırı platform tarafında (en az 2 dk arayla). Gösterim/test modunda hiçbir şey yapmaz. */
expect fun gecisReklami()

/** Ödüllü reklam (kullanıcı seçer). sonuc: odul | vazgecti | yok (yüklenemedi — kullanıcı cezalandırılmaz) */
expect fun odulluReklam(sonuc: (String) -> Unit)

/** Kitaplık ekranının altında şerit reklam */
@Composable
expect fun ReklamSeridi()
