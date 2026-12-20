package com.celikgames.pdfoku

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType0Font
import org.jetbrains.skia.EncodedImageFormat
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** Örnek PDF (kendi ürettiğimiz metinle; kullanıcının belgeleri KULLANILMAZ) */
private fun ornekPdf(dosya: String, baslik: String, sayfa: Int, renk: Triple<Float, Float, Float>) {
    PDDocument().use { d ->
        val f = PDType0Font.load(d, File("C:/Windows/Fonts/arial.ttf"))
        val fb = PDType0Font.load(d, File("C:/Windows/Fonts/arialbd.ttf"))
        repeat(sayfa) { i ->
            val p = PDPage(PDRectangle.A4); d.addPage(p)
            PDPageContentStream(d, p).use { c ->
                c.setNonStrokingColor(renk.first, renk.second, renk.third); c.addRect(0f, 780f, 595f, 62f); c.fill()
                c.beginText(); c.setNonStrokingColor(1f, 1f, 1f); c.setFont(fb, 22f); c.newLineAtOffset(40f, 802f); c.showText(baslik); c.endText()
                c.beginText(); c.setNonStrokingColor(0.1f, 0.1f, 0.1f); c.setFont(fb, 16f); c.newLineAtOffset(40f, 740f)
                c.showText("Bölüm ${i + 1}: " + listOf("Giriş", "Temel kavramlar", "Uygulama", "Örnekler", "Özet", "Alıştırmalar")[i % 6]); c.endText()
                c.setFont(f, 11.5f)
                val satirlar = listOf(
                    "Bu sayfa PDF Oku uygulamasının ekran görüntüsü için üretilmiş örnek bir metindir.",
                    "Okuma sırasında iki parmakla yakınlaştırabilir, çift dokunarak büyütebilirsin.",
                    "Gece okuma modu beyaz sayfaları koyulaştırır, gözünü yormaz.",
                    "Yer imleri ile önemli sayfalara tek dokunuşla dönebilirsin.",
                    "Küçük resimler ekranından istediğin sayfaya hemen geçebilirsin.",
                    "Fotoğraflarından ya da kamerayla çektiğin belgelerden PDF oluşturabilirsin.",
                    "Belge (S/B) görünümü yazılı kâğıtları tarayıcı netliğinde kaydeder.",
                )
                var y = 705f
                repeat(30) { k ->
                    c.beginText(); c.newLineAtOffset(40f, y); c.showText(satirlar[(k + i) % satirlar.size]); c.endText(); y -= 21f
                }
                c.beginText(); c.setFont(f, 10f); c.setNonStrokingColor(0.5f, 0.5f, 0.5f); c.newLineAtOffset(285f, 30f); c.showText("${i + 1}"); c.endText()
            }
        }
        d.save(File(Dosyalar.yol(dosya)))
    }
}

/** Örnek "belge fotoğrafı" (kâğıt + yazı, hafif eğik ve gölgeli) */
private fun ornekFoto(yol: String, baslik: String, eğim: Double) {
    val im = BufferedImage(900, 1200, BufferedImage.TYPE_INT_RGB)
    val g = im.createGraphics()
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    g.color = Color(120, 96, 78); g.fillRect(0, 0, 900, 1200)
    g.rotate(eğim, 450.0, 600.0)
    g.color = Color(242, 238, 228); g.fillRect(90, 90, 720, 1020)
    g.color = Color(40, 40, 40); g.font = Font("Arial", Font.BOLD, 40); g.drawString(baslik, 140, 190)
    g.font = Font("Arial", Font.PLAIN, 24)
    repeat(24) { i -> g.drawString(if (i % 5 == 4) "" else "Satır ${i + 1} — örnek belge metni, tarih ve imza alanı", 140, 260 + i * 34) }
    g.stroke = BasicStroke(3f); g.drawLine(520, 1060, 760, 1040)
    g.dispose()
    ImageIO.write(im, "jpg", File(yol))
}

fun main(args: Array<String>) {
    val cikti = File("ekran").apply { mkdirs() }
    // Word yazıcı testi: Türkçe harfler, özel karakterler, boş satırlar
    File(cikti, "ornek.docx").writeBytes(Docx.yap("Deneme Belgesi", "Çağrı & Şükrü <test> \"tırnak\"\nİkinci satır: ığüşöç ĞÜŞİÖÇ\n\nBoş satırdan sonra paragraf."))
    Dosyalar.klasor = File(cikti, "pdf").apply { deleteRecursively(); mkdirs() }
    ornekPdf("a.pdf", "Fizik Ders Notları", 12, Triple(0.88f, 0.11f, 0.28f))
    ornekPdf("b.pdf", "Kira Sözleşmesi", 4, Triple(0.15f, 0.39f, 0.92f))
    ornekPdf("c.pdf", "Yemek Tarifleri", 6, Triple(0.06f, 0.6f, 0.4f))
    ornekPdf("t.pdf", "Tarama 28.11.2026", 2, Triple(0.4f, 0.4f, 0.4f))
    val f1 = File(cikti, "foto1.jpg").absolutePath; val f2 = File(cikti, "foto2.jpg").absolutePath; val f3 = File(cikti, "foto3.jpg").absolutePath
    ornekFoto(f1, "FATURA", 0.04); ornekFoto(f2, "DİLEKÇE", -0.03); ornekFoto(f3, "KİMLİK FOTOKOPİSİ", 0.0)
    // Ofis örnekleri (kitaplıkta tür rozeti görünsün diye; içerik önemsiz)
    File(cikti, "ornek.docx").copyTo(File(Dosyalar.klasor, "w.docx"), overwrite = true)
    File(Dosyalar.klasor, "x.xlsx").writeBytes(ByteArray(18_000))
    val simdi = simdiMs()
    fun kitaplik(tema: String = "") = Kayit(
        belgeler = listOf(
            Belge("1", "Fizik Ders Notları", "a.pdf", Dosyalar.boyut("a.pdf"), 4, 12, simdi - 9 * 86400000L, simdi - 600000, favori = true),
            Belge("5", "Aylık Bütçe 2026", "x.xlsx", Dosyalar.boyut("x.xlsx"), eklenme = simdi - 2 * 86400000L, son = simdi - 3 * 3600000L, tur = "excel"),
            Belge("2", "Kira Sözleşmesi", "b.pdf", Dosyalar.boyut("b.pdf"), 1, 4, simdi - 3 * 86400000L, simdi - 26 * 3600000L),
            Belge("6", "Toplantı Notları", "w.docx", Dosyalar.boyut("w.docx"), eklenme = simdi - 4 * 86400000L, tur = "word"),
            Belge("3", "Tarama 28.11.2026", "t.pdf", Dosyalar.boyut("t.pdf"), 0, 2, simdi - 86400000L, 0, olusturulan = true),
            Belge("4", "Yemek Tarifleri", "c.pdf", Dosyalar.boyut("c.pdf"), 0, 6, simdi - 5 * 86400000L, 0),
        ),
        ayar = Ayarlar(tema = tema, ilkAcilis = false),
    )
    val senaryolar = linkedMapOf<String, (UygulamaDurum) -> Unit>(
        "01_kitaplik" to { },
        "02_okuyucu" to { d -> d.belgeAc("1") },
        "03_okuyucu_gece" to { d -> d.ayarla { it.copy(geceOkuma = true) }; d.belgeAc("2") },
        "04_olustur" to { d -> d.yigin += Ekran.Olustur; d.yeniAd = "Belgeler 29.11.2026"; d.resimler += listOf(Resim(f1), Resim(f2), Resim(f3, 0)); d.pdfAyar = PdfAyari(filtre = Filtre.Belge) },
        "05_ayarlar" to { d -> d.git(Ekran.Ayar) },
        "08_yazi" to { d -> d.pdfYaziyaCevir("b.pdf", "Kira Sözleşmesi - sayfa 1", 0..0) },
        "09_yazi_bos" to { d -> d.yazi = ""; d.git(Ekran.Yazi) },
        "10_birlestir_secici" to { d -> d.pdfSecici = "birlestir" },
        "11_duzenle" to { d -> d.duzenleBasla("2") },
        "12_birlestir" to { d -> d.birlestirBasla(listOf("2", "3", "4")) },
        "06_kitaplik_koyu" to { d -> d.ayarla { it.copy(tema = "koyu") } },
        "07_bos" to { d -> d.guncelle { Kayit() } },
    )
    val sec = args.firstOrNull() ?: "hepsi"
    // Sayfa düzenle / birleştir: gerçek dosya üret ve doğrula (sayfa sayısı, dönme, yazı korunuyor mu)
    if (sec == "hepsi" || sec == "duzen") runBlocking {
        val n = pdfDuzenle(listOf(DuzenSayfa("b.pdf", "Kira", 0), DuzenSayfa("c.pdf", "Yemek", 2, 90), DuzenSayfa("b.pdf", "Kira", 3, 270)), "birlesik.pdf")
        val sonuc = org.apache.pdfbox.Loader.loadPDF(File(Dosyalar.yol("birlesik.pdf"))).use { p ->
            val yazi = org.apache.pdfbox.text.PDFTextStripper().apply { startPage = 2; endPage = 2 }.getText(p)
            "sayfa=${p.numberOfPages} donme=${(0 until p.numberOfPages).map { p.getPage(it).rotation }} " +
                "s2_yazi_var=${yazi.filterNot { it.isWhitespace() }.let { it.contains("YemekTarifleri") && it.contains("Bölüm3") }} boyut=${Dosyalar.boyut("birlesik.pdf")}"
        }
        println("DUZEN_TEST dönen=$n $sonuc")
        val bos = pdfDuzenle(listOf(DuzenSayfa("yok.pdf", "Yok", 0)), "olmaz.pdf")
        println("DUZEN_TEST olmayan dosya → $bos (0 beklenir)")
    }
    senaryolar.filterKeys { sec == "hepsi" || it.contains(sec) }.forEach { (ad, kur) ->
        KucukResimler.harita.clear()
        Depo.harita.clear(); Depo.yaz("kayit", JSON.encodeToString(Kayit.serializer(), kitaplik()))
        val d = UygulamaDurum(CoroutineScope(Dispatchers.Unconfined))
        kur(d)
        // küçük resimler ve sayfalar arka planda çizilir: birkaç kez bekle-çiz
        runBlocking { d.kayit.belgeler.forEach { KucukResimler.yukle(it.dosya) } }
        val sahne = ImageComposeScene(1030, 2288, Density(2.5f)) { App(d) }
        var t = 0L
        repeat(30) { sahne.render(t); t += 100_000_000L; Thread.sleep(60) }
        val resim = sahne.render(t)
        File(cikti, "$ad.png").writeBytes(resim.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        sahne.close()
        println("ekran/$ad.png")
    }
    kotlin.system.exitProcess(0)
}
