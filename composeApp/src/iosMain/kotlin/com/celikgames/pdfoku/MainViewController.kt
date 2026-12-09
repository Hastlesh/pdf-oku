package com.celikgames.pdfoku

import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.window.ComposeUIViewController
import platform.Foundation.NSProcessInfo

/** iOS giriş noktası (iosApp/Sources/PdfOkuApp.swift) */
fun MainViewController(kopru: IosKopru?) = ComposeUIViewController {
    IosAyar.kopru = kopru
    val kapsam = rememberCoroutineScope()
    val durum = remember {
        UygulamaDurum(kapsam).also { d ->
            IosAyar.durum = d
            bekleyen?.let { d.disaridanGeldi(it); bekleyen = null }
            gosterim(d)
        }
    }
    App(durum)
}

private var bekleyen: SecilenDosya? = null

/** Swift çağırır: "Birlikte aç / Paylaş" ile gelen PDF uygulama klasörüne kopyalandıktan sonra */
fun disaridanGeldi(dosya: String, ad: String) {
    val s = SecilenDosya(dosya, ad, Dosyalar.boyut(dosya))
    val d = IosAyar.durum
    if (d != null) d.disaridanGeldi(s) else bekleyen = s
}

/** Uygulama arka plana geçerken (Swift çağırır) */
fun arkaPlan() { IosAyar.durum?.hemenKaydet() }

private fun ortam(ad: String): String? = NSProcessInfo.processInfo.environment[ad] as? String

/** Gösterim modu — yalnız CI simülatöründe (PDF_GOSTERIM=1): ekran görüntüsü için tema / ekran seçimi */
private fun gosterim(d: UygulamaDurum) {
    if (ortam("PDF_GOSTERIM") != "1") return
    ortam("PDF_TEMA")?.let { t -> d.ayarla { it.copy(tema = t) } }
    when (ortam("PDF_EKRAN")) {
        "olustur" -> d.git(Ekran.Olustur)
        "okuyucu" -> d.kayit.belgeler.firstOrNull()?.let { d.belgeAc(it.id) }
    }
}
