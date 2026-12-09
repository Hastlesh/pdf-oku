package com.celikgames.pdfoku

/**
 * Düz metinden Word (.docx) üretir — dış kütüphane yok, Android ve iPhone'da aynı kod.
 * .docx = içinde XML dosyaları olan bir ZIP; burada sıkıştırmasız (STORE) ZIP yazılır, Word/Google Docs/Pages sorunsuz açar.
 */
object Docx {
    fun yap(baslik: String, metin: String): ByteArray {
        val paragraflar = metin.replace("\r\n", "\n").split("\n")
        val govde = StringBuilder()
        if (baslik.isNotBlank()) govde.append("<w:p><w:pPr><w:pStyle w:val=\"Title\"/></w:pPr><w:r><w:rPr><w:b/><w:sz w:val=\"32\"/></w:rPr><w:t xml:space=\"preserve\">")
            .append(kac(baslik)).append("</w:t></w:r></w:p>")
        paragraflar.forEach { p ->
            govde.append("<w:p><w:r><w:t xml:space=\"preserve\">").append(kac(p)).append("</w:t></w:r></w:p>")
        }
        val belge = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>$govde<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1134" w:right="1134" w:bottom="1134" w:left="1134" w:header="708" w:footer="708" w:gutter="0"/></w:sectPr></w:body></w:document>"""
        val turler = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/></Types>"""
        val iliskiler = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/></Relationships>"""
        return zip(listOf("[Content_Types].xml" to turler.encodeToByteArray(), "_rels/.rels" to iliskiler.encodeToByteArray(), "word/document.xml" to belge.encodeToByteArray()))
    }

    private fun kac(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        .filter { it == '\t' || it.code >= 0x20 }   // XML'de geçersiz denetim karakterleri atılır

    /* ---------------- en basit ZIP (STORE) ---------------- */
    private val crcTablo = IntArray(256) { n ->
        var c = n
        repeat(8) { c = if (c and 1 != 0) (0xEDB88320.toInt() xor (c ushr 1)) else c ushr 1 }
        c
    }
    private fun crc32(b: ByteArray): Int {
        var c = -1
        for (x in b) c = crcTablo[(c xor x.toInt()) and 0xFF] xor (c ushr 8)
        return c.inv()
    }

    private class Yazici { val b = ArrayList<Byte>(4096)
        fun u16(v: Int) { b += (v and 0xFF).toByte(); b += ((v ushr 8) and 0xFF).toByte() }
        fun u32(v: Int) { u16(v and 0xFFFF); u16((v ushr 16) and 0xFFFF) }
        fun ekle(a: ByteArray) { a.forEach { b += it } }
    }

    private fun zip(dosyalar: List<Pair<String, ByteArray>>): ByteArray {
        val y = Yazici()
        val merkez = Yazici()
        dosyalar.forEach { (ad, veri) ->
            val adB = ad.encodeToByteArray(); val crc = crc32(veri); val konum = y.b.size
            y.u32(0x04034b50); y.u16(20); y.u16(0x0800); y.u16(0); y.u16(0); y.u16(0x21)
            y.u32(crc); y.u32(veri.size); y.u32(veri.size); y.u16(adB.size); y.u16(0); y.ekle(adB); y.ekle(veri)
            merkez.u32(0x02014b50); merkez.u16(20); merkez.u16(20); merkez.u16(0x0800); merkez.u16(0); merkez.u16(0); merkez.u16(0x21)
            merkez.u32(crc); merkez.u32(veri.size); merkez.u32(veri.size); merkez.u16(adB.size); merkez.u16(0); merkez.u16(0)
            merkez.u16(0); merkez.u16(0); merkez.u32(0); merkez.u32(konum); merkez.ekle(adB)
        }
        val merkezKonum = y.b.size
        y.ekle(merkez.b.toByteArray())
        y.u32(0x06054b50); y.u16(0); y.u16(0); y.u16(dosyalar.size); y.u16(dosyalar.size)
        y.u32(merkez.b.size); y.u32(merkezKonum); y.u16(0)
        return y.b.toByteArray()
    }
}
