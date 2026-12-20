package com.celikgames.pdfoku

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

sealed class Ekran {
    data object Kitaplik : Ekran()
    data class Okuyucu(val id: String) : Ekran()
    data object Olustur : Ekran()
    data object Yazi : Ekran()
    data object Ayar : Ekran()
    /** Sayfaları düzenle / PDF birleştir */
    data object Duzenle : Ekran()
}

/** Her gün ücretsiz Yazıya Çevir sayısı */
const val YAZI_UCRETSIZ = 3

enum class Suzgec(val ad: String) { Tumu("Tümü"), Pdf("PDF"), Ofis("Word · Excel"), Son("Son açılanlar"), Favori("Favoriler"), Benim("Oluşturduklarım") }

class UygulamaDurum(private val kapsam: CoroutineScope) {
    var kayit by mutableStateOf(Kayit())
        private set
    val yigin = mutableStateListOf<Ekran>()
    val ekran: Ekran get() = yigin.lastOrNull() ?: Ekran.Kitaplik
    var mesaj by mutableStateOf<String?>(null)
    var suzgec by mutableStateOf(Suzgec.Tumu)
    var arama by mutableStateOf("")
    var mesgul by mutableStateOf<String?>(null)

    // fotoğraftan PDF
    val resimler = mutableStateListOf<Resim>()
    var pdfAyar by mutableStateOf(PdfAyari())
    var yeniAd by mutableStateOf("")
    var ilerleme by mutableStateOf<Float?>(null)

    init {
        Depo.oku("kayit")?.let { s -> runCatching { kayit = JSON.decodeFromString(Kayit.serializer(), s) } }
        // klasörde artık olmayan dosyaları kitaplıktan düş
        val var_ = kayit.belgeler.filter { Dosyalar.boyut(it.dosya) > 0 }
        if (var_.size != kayit.belgeler.size) guncelle { it.copy(belgeler = var_) }
    }

    val ayar get() = kayit.ayar

    /* ---------------- kayıt ---------------- */
    private var kayitIsi: Job? = null
    fun guncelle(f: (Kayit) -> Kayit) {
        kayit = f(kayit)
        kayitIsi?.cancel()
        kayitIsi = kapsam.launch { delay(300); hemenKaydet() }
    }
    fun hemenKaydet() = Depo.yaz("kayit", JSON.encodeToString(Kayit.serializer(), kayit))
    fun ayarla(f: (Ayarlar) -> Ayarlar) = guncelle { it.copy(ayar = f(it.ayar)) }

    fun belge(id: String) = kayit.belgeler.firstOrNull { it.id == id }
    private fun belgeGuncelle(id: String, f: (Belge) -> Belge) = guncelle { k -> k.copy(belgeler = k.belgeler.map { if (it.id == id) f(it) else it }) }

    /* ---------------- gezinme ---------------- */
    fun git(e: Ekran) { yigin += e }
    fun geri(): Boolean {
        if (yigin.isEmpty()) return false
        if (ekran is Ekran.Olustur && resimler.isNotEmpty() && ilerleme == null) { olusturdanCikSor = true; return true }
        if (ekran is Ekran.Duzenle && duzenDegisti && ilerleme == null) { duzendenCikSor = true; return true }
        val cikan = yigin.removeAt(yigin.lastIndex)
        if (cikan is Ekran.Okuyucu) okuyucuKapandi()
        return true
    }
    var olusturdanCikSor by mutableStateOf(false)

    /* ---------------- liste ---------------- */
    fun gorunenler(): List<Belge> {
        val a = arama.trim().lowercase()
        return kayit.belgeler
            .filter { a.isEmpty() || it.ad.lowercase().contains(a) }
            .filter { when (suzgec) { Suzgec.Tumu -> true; Suzgec.Pdf -> it.tur == "pdf"; Suzgec.Ofis -> it.tur != "pdf"
                Suzgec.Son -> it.son > 0; Suzgec.Favori -> it.favori; Suzgec.Benim -> it.olusturulan } }
            .sortedByDescending { if (suzgec == Suzgec.Tumu) maxOf(it.son, it.eklenme) else if (suzgec == Suzgec.Son) it.son else it.eklenme }
    }

    /* ---------------- PDF açma ---------------- */
    fun pdfSecVeAc() {
        Dosyalar.pdfSec { s -> if (s != null) ekleVeAc(s, olusturulan = false) }
    }

    /** PDF, Word, Excel, PowerPoint, TXT — hepsi */
    fun belgeSecVeAc() {
        Dosyalar.belgeSec { s -> if (s != null) ekleVeAc(s, olusturulan = false) }
    }

    /** Başka uygulamadan "Birlikte aç / Paylaş" ile gelen dosya (zaten klasöre kopyalanmış) */
    fun disaridanGeldi(s: SecilenDosya) { yigin.clear(); ekleVeAc(s, olusturulan = false) }

    private fun ekleVeAc(s: SecilenDosya, olusturulan: Boolean, toplam: Int = 0) = belgeAc(kitapligaEkle(s, olusturulan, toplam).id)

    /** Kitaplığa ekler (açmaz). Aynı ad + boyut zaten varsa yeni kopyayı silip eskisini döndürür. */
    private fun kitapligaEkle(s: SecilenDosya, olusturulan: Boolean, toplam: Int = 0): Belge {
        val ayni = kayit.belgeler.firstOrNull {
            (it.ad == s.ad || it.ad == s.ad.substringBeforeLast('.')) && it.boyut == s.boyut && it.dosya != s.dosya
        }
        if (ayni != null) { Dosyalar.sil(s.dosya); return ayni }
        val tur = Turler.tur(s.dosya)
        val ad = s.ad.let { a -> if (Turler.uzanti(a) in Turler.UZANTILAR) a.substringBeforeLast('.') else a }
        val b = Belge(id = "b" + simdiMs() + (100..999).random(), ad = ad, dosya = s.dosya,
            boyut = s.boyut, eklenme = simdiMs(), olusturulan = olusturulan, toplam = toplam, tur = tur)
        guncelle { it.copy(belgeler = listOf(b) + it.belgeler) }
        return b
    }

    /** Birleştirme penceresinden: telefondan PDF seç, kitaplığa ekle (okuyucuyu açmadan) */
    fun telefondanPdfEkle(sonuc: (String) -> Unit) {
        Dosyalar.pdfSec { s -> if (s != null) sonuc(kitapligaEkle(s, olusturulan = false).id) }
    }

    fun belgeAc(id: String) {
        val b = belge(id) ?: return
        belgeGuncelle(id) { it.copy(son = simdiMs()) }
        if (b.tur != "pdf") {
            // Word / Excel / PowerPoint / TXT: telefonun kendi göstericisi
            if (!Dosyalar.belgeGoster(b.dosya, b.ad)) mesaj = "Bu belgeyi açacak bir uygulama bulunamadı."
            return
        }
        yigin.removeAll { it is Ekran.Okuyucu }
        git(Ekran.Okuyucu(id))
    }

    /** Okuyucudan çıkış: her 3 kapanışta bir geçiş reklamı (sıklık sınırı ayrıca platformda) */
    private var kapanis = 0
    fun okuyucuKapandi() { kapanis++; if (kapanis % 3 == 0) gecisReklami() }

    fun sayfaKaydet(id: String, sayfa: Int, toplam: Int) {
        val b = belge(id) ?: return
        if (b.sayfa != sayfa || b.toplam != toplam) belgeGuncelle(id) { it.copy(sayfa = sayfa, toplam = toplam) }
    }

    fun yerImi(id: String, sayfa: Int) {
        belgeGuncelle(id) { b -> b.copy(yerImleri = if (sayfa in b.yerImleri) b.yerImleri - sayfa else (b.yerImleri + sayfa).sorted()) }
        mesaj = if (belge(id)?.yerImleri?.contains(sayfa) == true) "🔖 Sayfa ${sayfa + 1} yer imlerine eklendi" else "Yer imi kaldırıldı"
    }

    fun favori(id: String) = belgeGuncelle(id) { it.copy(favori = !it.favori) }

    fun yenidenAdlandir(id: String, ad: String) {
        val t = ad.trim().take(80)
        if (t.isNotEmpty()) belgeGuncelle(id) { it.copy(ad = t) }
    }

    fun sil(id: String) {
        val b = belge(id) ?: return
        Dosyalar.sil(b.dosya)
        guncelle { k -> k.copy(belgeler = k.belgeler.filter { it.id != id }) }
        mesaj = "\"${b.ad}\" silindi"
    }

    fun paylas(id: String) { belge(id)?.let { Dosyalar.paylas(it.dosya, it.ad + "." + Turler.uzanti(it.dosya).ifEmpty { "pdf" }) } }

    /* ---------------- fotoğraftan PDF ---------------- */
    fun olusturBasla(kamera: Boolean) {
        if (ekran !is Ekran.Olustur) {
            resimler.clear(); pdfAyar = PdfAyari(); yeniAd = varsayilanAd()
            git(Ekran.Olustur)
        }
        if (kamera) kameraCek() else resimEkle()
    }

    /** Belge tara: iPhone'da otomatik kenar bulan tarayıcı (çok sayfa), yoksa kamera */
    fun taramaBasla() {
        if (!Dosyalar.tarayiciVar()) { olusturBasla(kamera = true); return }
        Dosyalar.tara { yollar ->
            if (yollar.isEmpty()) return@tara
            if (ekran !is Ekran.Olustur) {
                resimler.clear(); pdfAyar = PdfAyari(filtre = Filtre.Renkli); yeniAd = varsayilanAd()
                git(Ekran.Olustur)
            }
            resimler += yollar.map { Resim(it) }
        }
    }

    fun resimEkle() = Dosyalar.resimSec { liste -> resimler += liste.map { Resim(it) } }
    fun kameraCek() = Dosyalar.kamera { yol -> if (yol != null) resimler += Resim(yol) }

    fun tasi(i: Int, yon: Int) {
        val j = i + yon
        if (i !in resimler.indices || j !in resimler.indices) return
        val r = resimler[i]; resimler[i] = resimler[j]; resimler[j] = r
    }
    fun dondur(i: Int) { if (i in resimler.indices) resimler[i] = resimler[i].copy(donme = (resimler[i].donme + 90) % 360) }
    fun resimSil(i: Int) { if (i in resimler.indices) resimler.removeAt(i) }

    private fun varsayilanAd(): String {
        val t = yerelTarih(simdiMs())
        fun iki(n: Int) = n.toString().padStart(2, '0')
        return "Tarama ${iki(t[2])}.${iki(t[1])}.${t[0]} ${iki(t[3])}.${iki(t[4])}"
    }

    fun pdfOlustur() {
        if (resimler.isEmpty() || ilerleme != null) return
        val ad = yeniAd.trim().ifEmpty { varsayilanAd() }
        val dosya = Dosyalar.yeniAd("pdf")
        val liste = resimler.toList()
        ilerleme = 0f
        kapsam.launch {
            val sayfa = runCatching { pdfYap(liste, pdfAyar, dosya) { ilerleme = it } }.getOrDefault(0)
            ilerleme = null
            if (sayfa > 0) {
                resimler.clear()
                yigin.removeAll { it is Ekran.Olustur }
                mesaj = "✅ PDF hazır: $sayfa sayfa"
                ekleVeAc(SecilenDosya(dosya, ad, Dosyalar.boyut(dosya)), olusturulan = true, toplam = sayfa)
                gecisReklami()
            } else {
                Dosyalar.sil(dosya)
                mesaj = "PDF oluşturulamadı. Fotoğrafları kontrol edip tekrar dene."
            }
        }
    }

    fun olusturdanCik() { olusturdanCikSor = false; resimler.clear(); yigin.removeAll { it is Ekran.Olustur } }

    /* ---------------- sayfaları düzenle / birleştir ---------------- */
    val duzen = mutableStateListOf<DuzenSayfa>()
    var duzenAd by mutableStateOf("")
    var duzenDegisti by mutableStateOf(false)
    var duzendenCikSor by mutableStateOf(false)
    /** Kitaplıktan PDF seçme penceresi: "birlestir" (yeni birleştirme) ya da "ekle" (açık düzenlemeye ekle) */
    var pdfSecici by mutableStateOf<String?>(null)

    /** Bir PDF'in sayfalarını düzenlemeye başla (Kitaplık menüsü / okuyucu) */
    fun duzenleBasla(id: String) {
        val b = belge(id) ?: return
        duzen.clear(); duzenDegisti = false
        duzenAd = b.ad + " (düzenlendi)"
        kapsam.launch {
            if (!duzeneEkle(listOf(b))) return@launch
            yigin.removeAll { it is Ekran.Duzenle }
            git(Ekran.Duzenle)
        }
    }

    /** Birden çok PDF'i sırasıyla birleştir */
    fun birlestirBasla(idler: List<String>) {
        val liste = idler.mapNotNull { belge(it) }.filter { it.tur == "pdf" }
        if (liste.size < 2) { mesaj = "Birleştirmek için en az 2 PDF seç"; return }
        duzen.clear()
        duzenAd = "Birleştirilmiş " + varsayilanAd().removePrefix("Tarama ")
        kapsam.launch {
            if (!duzeneEkle(liste)) return@launch
            duzenDegisti = true
            yigin.removeAll { it is Ekran.Duzenle }
            git(Ekran.Duzenle)
        }
    }

    /** Açık düzenlemenin sonuna başka PDF'lerin sayfalarını ekle */
    fun duzeneBelgeEkle(idler: List<String>) {
        val liste = idler.mapNotNull { belge(it) }.filter { it.tur == "pdf" }
        if (liste.isEmpty()) return
        kapsam.launch { if (duzeneEkle(liste)) duzenDegisti = true }
    }

    /** Sayfa sayılarını öğrenip listeye ekler; açılamayan (bozuk / şifreli) varsa uyarır */
    private suspend fun duzeneEkle(liste: List<Belge>): Boolean {
        mesgul = "Sayfalar hazırlanıyor…"
        val acilamayan = mutableListOf<String>()
        for (b in liste) {
            val p = pdfAc(b.dosya)
            if (p == null || p.sayfaSayisi == 0) { acilamayan += b.ad; p?.kapat(); continue }
            val n = p.sayfaSayisi
            p.kapat()
            duzen += (0 until n).map { DuzenSayfa(b.dosya, b.ad, it) }
        }
        mesgul = null
        if (acilamayan.isNotEmpty()) mesaj = "Açılamadı (bozuk ya da şifreli): " + acilamayan.joinToString(", ")
        return duzen.isNotEmpty()
    }

    fun duzenTasi(i: Int, yon: Int) {
        val j = i + yon
        if (i !in duzen.indices || j !in duzen.indices) return
        val s = duzen[i]; duzen[i] = duzen[j]; duzen[j] = s; duzenDegisti = true
    }
    fun duzenDondur(i: Int) { if (i in duzen.indices) { duzen[i] = duzen[i].copy(donme = (duzen[i].donme + 90) % 360); duzenDegisti = true } }
    fun duzenSil(i: Int) { if (i in duzen.indices && duzen.size > 1) { duzen.removeAt(i); duzenDegisti = true } else if (duzen.size <= 1) mesaj = "PDF'te en az 1 sayfa kalmalı" }
    /** Sırayı ters çevir */
    fun duzenTers() { val l = duzen.reversed(); duzen.clear(); duzen += l; duzenDegisti = true }

    fun duzenKaydet() {
        if (duzen.isEmpty() || ilerleme != null) return
        val ad = duzenAd.trim().ifEmpty { "Düzenlenmiş " + varsayilanAd().removePrefix("Tarama ") }
        val dosya = Dosyalar.yeniAd("pdf")
        val liste = duzen.toList()
        ilerleme = 0.2f
        kapsam.launch {
            val n = runCatching { pdfDuzenle(liste, dosya) }.getOrDefault(0)
            ilerleme = null
            if (n > 0) {
                duzen.clear(); duzenDegisti = false
                yigin.removeAll { it is Ekran.Duzenle }
                mesaj = "✅ Yeni PDF hazır: $n sayfa (asıl dosya değişmedi)"
                ekleVeAc(SecilenDosya(dosya, ad, Dosyalar.boyut(dosya)), olusturulan = false, toplam = n)
                gecisReklami()
            } else {
                Dosyalar.sil(dosya)
                mesaj = "PDF kaydedilemedi. Belge şifreli ya da bozuk olabilir."
            }
        }
    }

    fun duzendenCik() { duzendenCikSor = false; duzen.clear(); duzenDegisti = false; yigin.removeAll { it is Ekran.Duzenle } }

    /* ---------------- yazıya çevir (OCR) ---------------- */
    var yazi by mutableStateOf("")
    var yaziBaslik by mutableStateOf("")
    var yaziOkunuyor by mutableStateOf<String?>(null)   // "2/5 fotoğraf okunuyor…"

    fun yaziBasla(kamera: Boolean) {
        if (ekran !is Ekran.Yazi) { yazi = ""; yaziBaslik = "Metin " + varsayilanAd().removePrefix("Tarama ") }
        yaziIzin {
            if (kamera) Dosyalar.kamera { y -> if (y != null) fotolarOku(listOf(y)) }
            else Dosyalar.resimSec { l -> if (l.isNotEmpty()) fotolarOku(l) }
        }
    }

    /* ---------- Yazıya Çevir hakkı: her gün 3 ücretsiz, sonra isteğe bağlı ödüllü reklamla 30 dk sınırsız ---------- */
    var odulSor by mutableStateOf<(() -> Unit)?>(null)
    private fun bugun() = yerelTarih(simdiMs()).let { "${it[0]}-${it[1]}-${it[2]}" }
    private val sinirsizKalan get() = ((Depo.oku("yaziSinirsiz")?.toLongOrNull() ?: 0L) - simdiMs()).coerceAtLeast(0)
    private fun yaziIzin(is_: () -> Unit) {
        val sayi = if (Depo.oku("yaziGun") == bugun()) (Depo.oku("yaziSayi")?.toIntOrNull() ?: 0) else 0
        if (sinirsizKalan > 0 || sayi < YAZI_UCRETSIZ) {
            if (sinirsizKalan == 0L) { Depo.yaz("yaziGun", bugun()); Depo.yaz("yaziSayi", (sayi + 1).toString()) }
            is_(); return
        }
        odulSor = is_
    }
    /** Kullanıcı "Reklam izle"ye bastı */
    fun odulIzle() {
        val is_ = odulSor ?: return
        odulSor = null
        odulluReklam { s ->
            if (s == "odul" || s == "yok") {
                Depo.yaz("yaziSinirsiz", (simdiMs() + 30 * 60 * 1000L).toString())
                mesaj = "30 dakika sınırsız Yazıya Çevir açıldı"
                is_()
            } else mesaj = "Reklam sonuna kadar izlenmedi"
        }
    }

    private fun fotolarOku(yollar: List<String>) {
        if (ekran !is Ekran.Yazi) git(Ekran.Yazi)
        kapsam.launch {
            val parcalar = mutableListOf<String>()
            yollar.forEachIndexed { i, y ->
                yaziOkunuyor = if (yollar.size > 1) "${i + 1}/${yollar.size} fotoğraf okunuyor…" else "Yazı okunuyor…"
                metinOku(y)?.trim()?.takeIf { it.isNotEmpty() }?.let { parcalar += it }
            }
            yaziOkunuyor = null
            if (parcalar.isEmpty()) mesaj = "Fotoğrafta okunabilir yazı bulunamadı. Daha net ve düz bir fotoğraf dene."
            else yazi = (if (yazi.isBlank()) "" else yazi.trimEnd() + "\n\n") + parcalar.joinToString("\n\n")
        }
    }

    /** Okuyucudan: açık belgenin bir sayfası ya da tamamı */
    fun pdfYaziyaCevir(dosya: String, ad: String, sayfalar: IntRange) = yaziIzin { pdfYaziyaCevirAsil(dosya, ad, sayfalar) }

    private fun pdfYaziyaCevirAsil(dosya: String, ad: String, sayfalar: IntRange) {
        yazi = ""; yaziBaslik = ad
        git(Ekran.Yazi)
        kapsam.launch {
            // okuyucu kapansa da etkilenmesin diye belge burada ayrıca açılır
            val belge = pdfAc(dosya) ?: run { mesaj = "PDF açılamadı"; return@launch }
            val sb = StringBuilder()
            for (s in sayfalar) {
                yaziOkunuyor = if (sayfalar.count() > 1) "Sayfa ${s + 1}/${sayfalar.last + 1} okunuyor…" else "Sayfa ${s + 1} okunuyor…"
                val m = runCatching { belge.metin(s) }.getOrNull()?.trim().orEmpty()
                if (m.isNotEmpty()) { if (sb.isNotEmpty()) sb.append("\n\n"); if (sayfalar.count() > 1) sb.append("— Sayfa ${s + 1} —\n"); sb.append(m) }
                yazi = sb.toString()
            }
            belge.kapat()
            yaziOkunuyor = null
            if (sb.isEmpty()) mesaj = "Bu sayfada okunabilir yazı bulunamadı."
        }
    }

    private fun dosyaAdi(): String = yaziBaslik.trim().ifEmpty { "Metin" }.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(60)

    fun wordKaydet(kaydet: Boolean) {
        if (yazi.isBlank()) return
        val yer = metinDosyasi(dosyaAdi(), "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", Docx.yap(yaziBaslik, yazi), kaydet)
        if (kaydet) mesaj = if (yer != null) "📄 Word dosyası kaydedildi: $yer" else "Kaydedilemedi"
    }

    fun metinKaydet(kaydet: Boolean) {
        if (yazi.isBlank()) return
        val yer = metinDosyasi(dosyaAdi(), "txt", "text/plain", yazi.encodeToByteArray(), kaydet)
        if (kaydet) mesaj = if (yer != null) "Metin kaydedildi: $yer" else "Kaydedilemedi"
    }

    fun kopyala() { if (yazi.isNotBlank()) { panoyaKopyala(yazi); mesaj = "📋 Metin kopyalandı" } }
}

fun boyutYaz(b: Long): String = when {
    b >= 1024 * 1024 -> ((b * 10 / (1024 * 1024)) / 10.0).toString().replace('.', ',') + " MB"
    b >= 1024 -> "${b / 1024} KB"
    else -> "$b B"
}

fun zamanYaz(ms: Long): String {
    if (ms <= 0) return ""
    val fark = (simdiMs() - ms) / 1000
    return when {
        fark < 60 -> "şimdi"
        fark < 3600 -> "${fark / 60} dk önce"
        fark < 86400 -> "${fark / 3600} sa önce"
        fark < 2 * 86400 -> "dün"
        fark < 7 * 86400 -> "${fark / 86400} gün önce"
        else -> { val t = yerelTarih(ms); "${t[2]}.${t[1].toString().padStart(2, '0')}.${t[0]}" }
    }
}
