# PDF Oku — PDF okuyucu + fotoğraftan PDF (Celik Games)

**Paket:** com.celikgames.pdfoku · **Sürüm:** 1.0 · Kotlin Multiplatform + Compose (Android + iPhone)
**İlke:** üyelik yok, her şey telefonda işlenir (sunucu yok), ücretsiz. Reklam yalnız kitaplık ekranının altında şerit; okurken ve PDF yaparken yok.

## Özellikler
- **Kitaplık:** açılan/oluşturulan PDF'ler, ilk sayfa küçük resmi, okuma ilerlemesi (5/12), arama, süzgeç (Tümü / Son açılanlar / Favoriler / Oluşturduklarım), favori, paylaş, yeniden adlandır, sil.
- **Okuyucu:** alt alta kaydırma ya da sayfa sayfa yatay, iki parmakla yakınlaştırma, çift dokunuşla 2,5x, kaldığı sayfadan devam, sayfa kaydırıcı, sayfaya git,
  küçük resimler paneli, yer imleri, gece okuma (renk ters çevirme), ekran kararmasın, paylaş. Dokununca çubuklar gizlenir.
- **Fotoğraftan PDF / Tara:** galeriden çoklu seçim (izin gerekmez) ya da kamera; sıralama (oklar), döndürme, kaldırma; görünüm: Renkli / Gri / Belge (S/B) / Canlı;
  sayfa boyutu A4 ya da fotoğraf boyu; kenar boşluğu; dosya boyutu (Küçük/Normal/Yüksek); ad.
- **Başka uygulamadan açma:** Android "Birlikte aç" + "Paylaş" (VIEW/SEND application/pdf); iPhone "Birlikte aç / Paylaş" (CFBundleDocumentTypes, onOpenURL).
  Gelen dosya uygulama klasörüne kopyalanır. iPhone'da klasör "Dosyalar > PDF Oku > PDF" altında da görünür (UIFileSharingEnabled).

## Teknik
- Android: PdfRenderer (çizim, tek sayfa kilidi), PdfDocument (yazma), PickMultipleVisualMedia, TakePicture + FileProvider (`${applicationId}.dosyalar`), ExifInterface.
- iPhone: Swift Kopru.swift — PDFKit (çizim, page.thumbnail), UIGraphicsPDFRenderer (yazma), CoreImage filtreleri, PHPicker, UIImagePickerController, UIDocumentPicker, UIActivityViewController.
- Kitaplıkta dosya ADI tutulur (tam yol değil; iPhone kapsayıcı yolu güncellemede değişir).
- Masaüstü (yalnız test): PDFBox ile çizim; `gradle :composeApp:ekranlar` → `ekran\*.png` (örnek PDF'ler kendi ürettiğimiz metin; kullanıcının belgeleri kullanılmaz).

## Derleme
- Android: `powershell -ExecutionPolicy Bypass -File yap.ps1` → PdfOku.apk / .aab (imza `imza\imza.jks`, takma ad pdfoku; yedek `..\PdfOku_imza_yedek` — DEPOYA KOYMA)
- iPhone: GitHub Actions (ios.yml, testflight.yml) — depo henüz açılmadı.
- Simge: `python -I tasarim\ikon_yap.py`

## Sıradakiler
1. GitHub deposu (Hastlesh/pdf-oku) + gizlilik sayfası — kullanıcı onayı
2. AdMob "PDF Oku" Android+iOS (şimdi test kimlikleri) — kullanıcı onayı
3. Apple: App ID + App Store Connect kaydı + TestFlight; Play Console kaydı
4. Telefonda deneme (özellikle büyük PDF, kamera, "Birlikte aç")
5. Sonraki sürüm fikirleri: PDF içinde arama (iPhone PDFKit kolay; Android 15+ API), PDF birleştirme, sayfa silme/çıkarma, imza ekleme
