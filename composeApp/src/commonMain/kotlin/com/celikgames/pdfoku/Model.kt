package com.celikgames.pdfoku

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

val JSON = Json { ignoreUnknownKeys = true; encodeDefaults = false; explicitNulls = false }

/** Kitaplıktaki bir PDF. dosya: uygulama klasöründeki dosya adı (tam yol DEĞİL — iPhone'da klasör yolu güncellemede değişir) */
@Serializable
data class Belge(
    val id: String,
    val ad: String,
    val dosya: String,
    val boyut: Long = 0,
    val sayfa: Int = 0,          // en son okunan sayfa (0'dan)
    val toplam: Int = 0,
    val eklenme: Long = 0,
    val son: Long = 0,           // son açılış
    val favori: Boolean = false,
    val olusturulan: Boolean = false,   // fotoğraftan yapıldı
    val yerImleri: List<Int> = emptyList(),
    val tur: String = "pdf",            // pdf / word / excel / sunum / metin (eski kayıtlarda yok → pdf)
)

/** Desteklenen belge türleri: uzantı → tür. PDF kendi okuyucumuzda; diğerleri iPhone'da Quick Look, Android'de telefondaki uygun uygulama. */
object Turler {
    val UZANTILAR = mapOf(
        "pdf" to "pdf",
        "doc" to "word", "docx" to "word", "rtf" to "word", "odt" to "word", "pages" to "word",
        "xls" to "excel", "xlsx" to "excel", "csv" to "excel", "ods" to "excel", "numbers" to "excel",
        "ppt" to "sunum", "pptx" to "sunum", "odp" to "sunum", "key" to "sunum",
        "txt" to "metin",
    )
    fun uzanti(dosya: String) = dosya.substringAfterLast('.', "").lowercase()
    fun tur(dosya: String) = UZANTILAR[uzanti(dosya)] ?: "pdf"
    fun etiket(tur: String, dosya: String) = when (tur) { "pdf" -> "PDF"; "metin" -> "TXT"; else -> uzanti(dosya).uppercase().take(4) }
    fun ad(tur: String) = when (tur) { "word" -> "Word"; "excel" -> "Excel"; "sunum" -> "Sunum"; "metin" -> "Metin"; else -> "PDF" }
}

@Serializable
data class Ayarlar(
    val tema: String = "",
    val geceOkuma: Boolean = false,
    val ekranAcik: Boolean = true,
    val yatay: Boolean = false,          // sayfa sayfa yatay kaydırma
    val ilkAcilis: Boolean = true,
)

@Serializable
data class Kayit(val belgeler: List<Belge> = emptyList(), val ayar: Ayarlar = Ayarlar())

/** Fotoğraftan PDF: seçilen bir resim */
data class Resim(val yol: String, val donme: Int = 0, val anahtar: Long = simdiMs() + (0..99999).random())

enum class Filtre(val ad: String) { Renkli("Renkli"), Gri("Gri"), Belge("Belge (S/B)"), Canli("Canlı") }
enum class SayfaBoyu(val ad: String) { A4("A4"), Resim("Fotoğraf boyu") }

data class PdfAyari(val filtre: Filtre = Filtre.Renkli, val boyut: SayfaBoyu = SayfaBoyu.A4, val kenar: Boolean = true, val kalite: Int = 85)

/** Sayfa düzenleme / birleştirme: yeni PDF'in bir sayfası = kaynak dosyanın bir sayfası (+ ek dönme) */
data class DuzenSayfa(val dosya: String, val kaynakAd: String, val sayfa: Int, val donme: Int = 0,
                      val anahtar: Long = simdiMs() * 1000 + (0..999).random())

/** Dosya seçiminden dönen bilgi: dosya uygulama klasörüne kopyalanmıştır */
data class SecilenDosya(val dosya: String, val ad: String, val boyut: Long)
