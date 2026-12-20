import UIKit
import PDFKit
import PhotosUI
import UniformTypeIdentifiers
import CoreImage
import Vision
import VisionKit
import QuickLook
import AppTrackingTransparency
import GoogleMobileAds
import ComposeApp

/// Kotlin'in IosKopru arayüzünün iPhone karşılığı: PDFKit, PDF yazma, dosya/fotoğraf seçici, kamera, paylaşım, reklam.
final class Kopru: NSObject, IosKopru, UIDocumentPickerDelegate, PHPickerViewControllerDelegate, UIImagePickerControllerDelegate, UINavigationControllerDelegate,
                   QLPreviewControllerDataSource, VNDocumentCameraViewControllerDelegate, GADFullScreenContentDelegate {
    static let paylasilan = Kopru()
    static let gosterim = ProcessInfo.processInfo.environment["PDF_GOSTERIM"] == "1"

    // Reklam: AdMob "PDF Oku iOS" (~9174166796). Deneme (Debug) derlemesinde Google'ın test birimleri.
    #if DEBUG
    private let seritBirimi = "ca-app-pub-3940256099942544/2435281174"
    private let gecisBirimi = "ca-app-pub-3940256099942544/4411468910"
    private let odulluBirimi = "ca-app-pub-3940256099942544/1712485313"
    #else
    private let seritBirimi = "ca-app-pub-6396011409934303/6548003454"
    private let gecisBirimi = "ca-app-pub-6396011409934303/2117803856"
    private let odulluBirimi = "ca-app-pub-6396011409934303/4411342008"
    #endif
    private var odullu: GADRewardedAd?
    private var odulSonuc: ((String) -> Void)?
    private var odulKazandi = false
    private var reklamBasladi = false
    private var gecis: GADInterstitialAd?
    private var sonGecis = Date.distantPast
    private var yuklenmeZamani = Date()

    /// PDF dışında açılabilen türler (Quick Look hepsini gösterir)
    static let ofisUzantilari = ["doc", "docx", "rtf", "odt", "pages", "xls", "xlsx", "csv", "ods", "numbers", "ppt", "pptx", "odp", "key", "txt"]
    static var belgeTurleri: [UTType] {
        var t: [UTType] = [.pdf, .plainText, .rtf, .commaSeparatedText, .spreadsheet, .presentation]
        for u in ofisUzantilari { if let x = UTType(filenameExtension: u) { t.append(x) } }
        return t
    }

    private var pdfSonuc: ((String?, String?) -> Void)?
    private var resimSonuc: (([String]) -> Void)?
    private var kameraSonuc: ((String?) -> Void)?
    private var belgeler: [Int64: PDFDocument] = [:]
    private var sayac: Int64 = 0
    private let kilit = NSLock()

    // MARK: klasör — Documents/PDF ("Dosyalar" uygulamasında "PDF Oku" altında görünür)
    func klasor() -> String {
        let d = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0].appendingPathComponent("PDF")
        try? FileManager.default.createDirectory(at: d, withIntermediateDirectories: true)
        return d.path
    }
    private func yeniAd(_ uzanti: String) -> String { "d\(Int(Date().timeIntervalSince1970 * 1000))\(Int.random(in: 100...999)).\(uzanti)" }
    private func gecici() -> URL {
        let d = FileManager.default.temporaryDirectory.appendingPathComponent("resim")
        try? FileManager.default.createDirectory(at: d, withIntermediateDirectories: true)
        return d
    }

    /// Dışarıdan gelen ya da seçilen PDF'i klasöre kopyalar → (dosya adı, görünen ad)
    func kopyala(_ url: URL) -> (String, String)? {
        let erisim = url.startAccessingSecurityScopedResource()
        defer { if erisim { url.stopAccessingSecurityScopedResource() } }
        let ad = url.deletingPathExtension().lastPathComponent
        let uz = url.pathExtension.lowercased()
        let pdf = !Kopru.ofisUzantilari.contains(uz)   // bilinmeyen uzantı PDF sayılır ve aşağıda doğrulanır
        let hedef = yeniAd(pdf ? "pdf" : uz)
        let hedefURL = URL(fileURLWithPath: klasor()).appendingPathComponent(hedef)
        do {
            try FileManager.default.copyItem(at: url, to: hedefURL)
            if pdf { guard PDFDocument(url: hedefURL) != nil else { try? FileManager.default.removeItem(at: hedefURL); return nil } }
            return (hedef, ad)
        } catch { return nil }
    }

    static func ust() -> UIViewController? {
        let sahne = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first
        var v = sahne?.windows.first(where: { $0.isKeyWindow })?.rootViewController
        while let p = v?.presentedViewController { v = p }
        return v
    }

    // MARK: PDF seç
    func pdfSec(sonuc: @escaping (String?, String?) -> Void) {
        pdfSonuc = sonuc
        let p = UIDocumentPickerViewController(forOpeningContentTypes: [.pdf], asCopy: true)
        p.delegate = self
        Kopru.ust()?.present(p, animated: true)
    }
    func documentPicker(_ controller: UIDocumentPickerViewController, didPickDocumentsAt urls: [URL]) {
        let s = pdfSonuc; pdfSonuc = nil
        guard let u = urls.first else { s?(nil, nil); return }
        DispatchQueue.global().async {
            let k = self.kopyala(u)
            DispatchQueue.main.async { s?(k?.0, k?.1) }
        }
    }
    func documentPickerWasCancelled(_ controller: UIDocumentPickerViewController) { pdfSonuc?(nil, nil); pdfSonuc = nil }

    // MARK: her tür belge seç (PDF, Word, Excel, PowerPoint, TXT)
    func belgeSec(sonuc: @escaping (String?, String?) -> Void) {
        pdfSonuc = sonuc
        let p = UIDocumentPickerViewController(forOpeningContentTypes: Kopru.belgeTurleri, asCopy: true)
        p.delegate = self
        Kopru.ust()?.present(p, animated: true)
    }

    // MARK: Word / Excel / PowerPoint göster (Quick Look: sistemin yerleşik göstericisi, arama ve paylaşım dahil)
    private var onizleme: URL?
    func belgeGoster(yol: String, ad: String) -> Bool {
        let kaynak = URL(fileURLWithPath: yol)
        guard FileManager.default.fileExists(atPath: yol), QLPreviewController.canPreview(kaynak as NSURL) else { return false }
        // Başlıkta anlamlı ad görünsün diye geçici kopya
        let d = FileManager.default.temporaryDirectory.appendingPathComponent("onizleme")
        try? FileManager.default.removeItem(at: d)
        try? FileManager.default.createDirectory(at: d, withIntermediateDirectories: true)
        let temizAd = ad.replacingOccurrences(of: "/", with: "_")
        let hedef = d.appendingPathComponent(temizAd + "." + kaynak.pathExtension)
        onizleme = (try? FileManager.default.copyItem(at: kaynak, to: hedef)) != nil ? hedef : kaynak
        let q = QLPreviewController()
        q.dataSource = self
        guard let v = Kopru.ust() else { return false }
        v.present(q, animated: true)
        return true
    }
    func numberOfPreviewItems(in controller: QLPreviewController) -> Int { onizleme == nil ? 0 : 1 }
    func previewController(_ controller: QLPreviewController, previewItemAt index: Int) -> QLPreviewItem { (onizleme ?? URL(fileURLWithPath: "/")) as NSURL }

    // MARK: belge tarayıcı (VisionKit: kenarları kendisi bulur, eğikliği düzeltir, çok sayfa)
    private var taramaSonuc: (([String]) -> Void)?
    func tarayiciVar() -> Bool { VNDocumentCameraViewController.isSupported }
    func tara(sonuc: @escaping ([String]) -> Void) {
        guard VNDocumentCameraViewController.isSupported else { sonuc([]); return }
        taramaSonuc = sonuc
        let t = VNDocumentCameraViewController()
        t.delegate = self
        Kopru.ust()?.present(t, animated: true)
    }
    func documentCameraViewController(_ controller: VNDocumentCameraViewController, didFinishWith scan: VNDocumentCameraScan) {
        controller.dismiss(animated: true)
        let s = taramaSonuc; taramaSonuc = nil
        let n = scan.pageCount
        var sayfalar: [UIImage] = []
        for i in 0..<n { sayfalar.append(scan.imageOfPage(at: i)) }
        DispatchQueue.global(qos: .userInitiated).async {
            var yollar: [String] = []
            for (i, im) in sayfalar.enumerated() {
                autoreleasepool {
                    if let v = self.duzelt(im, enFazla: 3000).jpegData(compressionQuality: 0.92) {
                        let u = self.gecici().appendingPathComponent("t\(Int(Date().timeIntervalSince1970 * 1000))_\(i).jpg")
                        if (try? v.write(to: u)) != nil { yollar.append(u.path) }
                    }
                }
            }
            DispatchQueue.main.async { s?(yollar) }
        }
    }
    func documentCameraViewControllerDidCancel(_ controller: VNDocumentCameraViewController) {
        controller.dismiss(animated: true); taramaSonuc?([]); taramaSonuc = nil
    }
    func documentCameraViewController(_ controller: VNDocumentCameraViewController, didFailWithError error: Error) {
        controller.dismiss(animated: true); taramaSonuc?([]); taramaSonuc = nil
    }

    // MARK: fotoğraf seç (izin gerekmez)
    func resimSec(sonuc: @escaping ([String]) -> Void) {
        resimSonuc = sonuc
        var a = PHPickerConfiguration()
        a.filter = .images; a.selectionLimit = 50; a.selection = .ordered
        let p = PHPickerViewController(configuration: a)
        p.delegate = self
        Kopru.ust()?.present(p, animated: true)
    }
    func picker(_ picker: PHPickerViewController, didFinishPicking results: [PHPickerResult]) {
        picker.dismiss(animated: true)
        let s = resimSonuc; resimSonuc = nil
        var yollar = [String?](repeating: nil, count: results.count)
        let grup = DispatchGroup()
        for (i, r) in results.enumerated() where r.itemProvider.canLoadObject(ofClass: UIImage.self) {
            grup.enter()
            r.itemProvider.loadObject(ofClass: UIImage.self) { o, _ in
                if let im = o as? UIImage, let v = self.duzelt(im, enFazla: 3000).jpegData(compressionQuality: 0.92) {
                    let u = self.gecici().appendingPathComponent("r\(Int(Date().timeIntervalSince1970 * 1000))_\(i).jpg")
                    if (try? v.write(to: u)) != nil { yollar[i] = u.path }
                }
                grup.leave()
            }
        }
        grup.notify(queue: .main) { s?(yollar.compactMap { $0 }) }
    }

    // MARK: kamera
    func kamera(sonuc: @escaping (String?) -> Void) {
        guard UIImagePickerController.isSourceTypeAvailable(.camera) else { sonuc(nil); return }
        kameraSonuc = sonuc
        let p = UIImagePickerController()
        p.sourceType = .camera; p.delegate = self
        Kopru.ust()?.present(p, animated: true)
    }
    func imagePickerController(_ picker: UIImagePickerController, didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]) {
        picker.dismiss(animated: true)
        let s = kameraSonuc; kameraSonuc = nil
        guard let im = info[.originalImage] as? UIImage, let v = duzelt(im, enFazla: 3000).jpegData(compressionQuality: 0.92) else { s?(nil); return }
        let u = gecici().appendingPathComponent("k\(Int(Date().timeIntervalSince1970 * 1000)).jpg")
        s?((try? v.write(to: u)) != nil ? u.path : nil)
    }
    func imagePickerControllerDidCancel(_ picker: UIImagePickerController) { picker.dismiss(animated: true); kameraSonuc?(nil); kameraSonuc = nil }

    /// Yönü düzelt (EXIF) ve küçült
    private func duzelt(_ im: UIImage, enFazla: CGFloat) -> UIImage {
        let k = min(1, enFazla / max(im.size.width, im.size.height))
        let boyut = CGSize(width: floor(im.size.width * k), height: floor(im.size.height * k))
        let f = UIGraphicsImageRendererFormat(); f.scale = 1; f.opaque = true
        return UIGraphicsImageRenderer(size: boyut, format: f).image { _ in im.draw(in: CGRect(origin: .zero, size: boyut)) }
    }

    // MARK: paylaş
    func paylas(yol: String, ad: String) {
        let hedef = FileManager.default.temporaryDirectory.appendingPathComponent(ad.replacingOccurrences(of: "/", with: "_"))
        try? FileManager.default.removeItem(at: hedef)
        try? FileManager.default.copyItem(at: URL(fileURLWithPath: yol), to: hedef)
        let a = UIActivityViewController(activityItems: [hedef], applicationActivities: nil)
        if let v = Kopru.ust() {
            a.popoverPresentationController?.sourceView = v.view
            v.present(a, animated: true)
        }
    }

    // MARK: PDF okuma (PDFKit)
    func pdfAc(yol: String) -> Int64 {
        guard let d = PDFDocument(url: URL(fileURLWithPath: yol)), !d.isLocked else { return 0 }
        kilit.lock(); defer { kilit.unlock() }
        sayac += 1; belgeler[sayac] = d
        return sayac
    }
    private func belge(_ k: Int64) -> PDFDocument? { kilit.lock(); defer { kilit.unlock() }; return belgeler[k] }
    func pdfSayfaSayisi(kimlik: Int64) -> Int32 { Int32(belge(kimlik)?.pageCount ?? 0) }
    func pdfOran(kimlik: Int64, sayfa: Int32) -> Float {
        guard let p = belge(kimlik)?.page(at: Int(sayfa)) else { return 0.707 }
        let r = p.bounds(for: .mediaBox)
        let dondu = p.rotation % 180 != 0
        let w = dondu ? r.height : r.width, h = dondu ? r.width : r.height
        return h > 0 ? Float(w / h) : 0.707
    }
    func pdfCiz(kimlik: Int64, sayfa: Int32, genislik: Int32) -> Data? {
        guard let p = belge(kimlik)?.page(at: Int(sayfa)) else { return nil }
        let oran = CGFloat(pdfOran(kimlik: kimlik, sayfa: sayfa))
        let g = CGFloat(genislik)
        // thumbnail: döndürme ve beyaz zemin PDFKit tarafından ayarlanır
        let im = p.thumbnail(of: CGSize(width: g / UIScreen.main.scale, height: g / oran / UIScreen.main.scale), for: .mediaBox)
        return im.jpegData(compressionQuality: 0.9)
    }
    func pdfKapat(kimlik: Int64) { kilit.lock(); belgeler[kimlik] = nil; kilit.unlock() }

    // MARK: sayfa düzenle / birleştir (PDFKit: sayfalar kopyalanır, resme çevrilmez)
    func pdfDuzenle(yollar: [String], sayfalar: String, donmeler: String, cikti: String) -> Int32 {
        let no = sayfalar.split(separator: ",").map { Int($0) ?? 0 }
        let don = donmeler.split(separator: ",").map { Int($0) ?? 0 }
        guard no.count == yollar.count, don.count == yollar.count else { return 0 }
        var acik: [String: PDFDocument] = [:]
        let yeni = PDFDocument()
        for (i, yol) in yollar.enumerated() {
            if acik[yol] == nil {
                guard let d = PDFDocument(url: URL(fileURLWithPath: yol)), !d.isLocked else { return 0 }
                acik[yol] = d
            }
            guard let p = acik[yol]?.page(at: no[i])?.copy() as? PDFPage else { return 0 }
            p.rotation = ((p.rotation + don[i]) % 360 + 360) % 360
            yeni.insert(p, at: yeni.pageCount)
        }
        guard yeni.pageCount > 0, yeni.write(to: URL(fileURLWithPath: cikti)) else { return 0 }
        return Int32(yeni.pageCount)
    }

    // MARK: yazı tanıma (Vision, telefonda, internetsiz)
    private func ocr(_ cg: CGImage) -> String? {
        let istek = VNRecognizeTextRequest()
        istek.recognitionLevel = .accurate
        istek.usesLanguageCorrection = true
        if #available(iOS 16.0, *) {
            let destek = (try? istek.supportedRecognitionLanguages()) ?? []
            istek.recognitionLanguages = ["tr-TR", "en-US"].filter { destek.contains($0) }
            if istek.recognitionLanguages.isEmpty { istek.automaticallyDetectsLanguage = true }
        }
        do { try VNImageRequestHandler(cgImage: cg, options: [:]).perform([istek]) } catch { return nil }
        let satirlar = (istek.results ?? []).compactMap { $0.topCandidates(1).first?.string }
        return satirlar.joined(separator: "\n")
    }
    func pdfMetin(kimlik: Int64, sayfa: Int32) -> String? {
        guard let p = belge(kimlik)?.page(at: Int(sayfa)) else { return nil }
        // yazı katmanı varsa doğrudan (taranmış PDF'lerde boş gelir)
        if let s = p.string?.trimmingCharacters(in: .whitespacesAndNewlines), s.count > 20 { return s }
        let oran = CGFloat(pdfOran(kimlik: kimlik, sayfa: sayfa))
        let im = p.thumbnail(of: CGSize(width: 1800 / UIScreen.main.scale, height: 1800 / oran / UIScreen.main.scale), for: .mediaBox)
        guard let cg = im.cgImage else { return nil }
        return ocr(cg)
    }
    func metinOku(yol: String) -> String? {
        guard let im = UIImage(contentsOfFile: yol), let cg = duzelt(im, enFazla: 2600).cgImage else { return nil }
        return ocr(cg)
    }
    func metinDosyasi(ad: String, veri: Data, kaydet: Bool) -> String? {
        let ad2 = ad.replacingOccurrences(of: "/", with: "_")
        if kaydet {
            let d = URL(fileURLWithPath: klasor()).deletingLastPathComponent().appendingPathComponent("Metinler")
            try? FileManager.default.createDirectory(at: d, withIntermediateDirectories: true)
            do { try veri.write(to: d.appendingPathComponent(ad2)); return "Dosyalar › PDF Oku › Metinler › \(ad2)" } catch { return nil }
        }
        let u = FileManager.default.temporaryDirectory.appendingPathComponent(ad2)
        do { try veri.write(to: u) } catch { return nil }
        let a = UIActivityViewController(activityItems: [u], applicationActivities: nil)
        if let v = Kopru.ust() { a.popoverPresentationController?.sourceView = v.view; v.present(a, animated: true) }
        return "paylaşıldı"
    }

    func resimVeri(yol: String, enFazla: Int32) -> Data? {
        guard let im = UIImage(contentsOfFile: yol) else { return nil }
        return duzelt(im, enFazla: CGFloat(enFazla)).jpegData(compressionQuality: 0.85)
    }

    // MARK: fotoğraflardan PDF
    private let ci = CIContext()
    private func filtrele(_ im: UIImage, _ f: Int32) -> UIImage {
        guard f != 0, let g = CIImage(image: im), let c = CIFilter(name: "CIColorControls") else { return im }
        c.setValue(g, forKey: kCIInputImageKey)
        switch f {
        case 1: c.setValue(0, forKey: kCIInputSaturationKey)
        case 2: c.setValue(0, forKey: kCIInputSaturationKey); c.setValue(1.9, forKey: kCIInputContrastKey); c.setValue(0.12, forKey: kCIInputBrightnessKey)
        default: c.setValue(1.35, forKey: kCIInputSaturationKey); c.setValue(1.08, forKey: kCIInputContrastKey)
        }
        guard let o = c.outputImage, let cg = ci.createCGImage(o, from: o.extent) else { return im }
        return UIImage(cgImage: cg)
    }
    private func dondur(_ im: UIImage, _ derece: Int) -> UIImage {
        guard derece % 360 != 0 else { return im }
        let dik = derece % 180 != 0
        let boyut = dik ? CGSize(width: im.size.height, height: im.size.width) : im.size
        let f = UIGraphicsImageRendererFormat(); f.scale = 1
        return UIGraphicsImageRenderer(size: boyut, format: f).image { c in
            c.cgContext.translateBy(x: boyut.width / 2, y: boyut.height / 2)
            c.cgContext.rotate(by: CGFloat(derece) * .pi / 180)
            im.draw(in: CGRect(x: -im.size.width / 2, y: -im.size.height / 2, width: im.size.width, height: im.size.height))
        }
    }
    func pdfYap(yollar: [String], donmeler: String, filtre: Int32, a4: Bool, kenar: Bool, kalite: Int32, cikti: String) -> Int32 {
        let d = donmeler.split(separator: ",").map { Int($0) ?? 0 }
        let enFazla: CGFloat = kalite <= 65 ? 1400 : (kalite <= 85 ? 2000 : 2800)
        var sayfa: Int32 = 0
        let r = UIGraphicsPDFRenderer(bounds: CGRect(x: 0, y: 0, width: 595, height: 842))
        do {
            try r.writePDF(to: URL(fileURLWithPath: cikti)) { ctx in
                for (i, yol) in yollar.enumerated() {
                    autoreleasepool {
                        guard let ham = UIImage(contentsOfFile: yol) else { return }
                        var im = dondur(duzelt(ham, enFazla: enFazla), i < d.count ? d[i] : 0)
                        im = filtrele(im, filtre)
                        if let j = im.jpegData(compressionQuality: CGFloat(kalite) / 100), let s = UIImage(data: j) { im = s }
                        let sayfaR: CGRect
                        if a4 { sayfaR = im.size.width > im.size.height ? CGRect(x: 0, y: 0, width: 842, height: 595) : CGRect(x: 0, y: 0, width: 595, height: 842) }
                        else { let k = 842 / max(im.size.width, im.size.height); sayfaR = CGRect(x: 0, y: 0, width: im.size.width * k, height: im.size.height * k) }
                        ctx.beginPage(withBounds: sayfaR, pageInfo: [:])
                        UIColor.white.setFill(); UIRectFill(sayfaR)
                        let pay: CGFloat = kenar ? 24 : 0
                        let k = min((sayfaR.width - 2 * pay) / im.size.width, (sayfaR.height - 2 * pay) / im.size.height)
                        let w = im.size.width * k, h = im.size.height * k
                        im.draw(in: CGRect(x: (sayfaR.width - w) / 2, y: (sayfaR.height - h) / 2, width: w, height: h))
                        sayfa += 1
                    }
                }
            }
        } catch { return 0 }
        return sayfa
    }

    // MARK: reklam
    private var izinSoruluyor = false
    private var bekleyenSeritler: [GADBannerView] = []

    /// İzin penceresi yalnız uygulama etkinken ve 1 sn sonra istenir (Apple 2.1); cevapsız dönerse sonraki öne gelişte tekrar.
    /// Hiçbir reklam isteği cevaptan önce yapılmaz.
    func reklamlariBaslat() {
        guard !reklamBasladi, !izinSoruluyor, !Kopru.gosterim else { return }
        izinSoruluyor = true
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.0) {
            guard UIApplication.shared.applicationState == .active else { self.izinSoruluyor = false; return }
            ATTrackingManager.requestTrackingAuthorization { durum in
                DispatchQueue.main.async {
                    self.izinSoruluyor = false
                    if durum == .notDetermined { return }
                    guard !self.reklamBasladi else { return }
                    self.reklamBasladi = true
                    GADMobileAds.sharedInstance().start { _ in
                        self.gecisYukle(); self.odulluYukle()
                        self.bekleyenSeritler.forEach { $0.load(GADRequest()) }
                        self.bekleyenSeritler.removeAll()
                    }
                }
            }
        }
    }

    // MARK: geçiş reklamı — PDF yapınca ve okuyucudan her 3 çıkışta bir; en az 2 dakika arayla, açılıştan sonraki ilk 1 dakikada yok
    private func gecisYukle() {
        guard !Kopru.gosterim else { return }
        GADInterstitialAd.load(withAdUnitID: gecisBirimi, request: GADRequest()) { reklam, _ in
            self.gecis = reklam
            self.gecis?.fullScreenContentDelegate = self
        }
    }
    func gecisGoster() {
        guard !Kopru.gosterim, let r = gecis, let v = Kopru.ust() else { return }
        let simdi = Date()
        guard simdi.timeIntervalSince(sonGecis) >= 120, simdi.timeIntervalSince(yuklenmeZamani) >= 60 else { return }
        sonGecis = simdi
        r.present(fromRootViewController: v)
    }
    // MARK: ödüllü reklam (kullanıcı seçer: Yazıya Çevir için 30 dk sınırsız)
    private func odulluYukle() {
        guard !Kopru.gosterim else { return }
        GADRewardedAd.load(withAdUnitID: odulluBirimi, request: GADRequest()) { reklam, _ in
            self.odullu = reklam
            self.odullu?.fullScreenContentDelegate = self
        }
    }
    func odulluGoster(sonuc: @escaping (String) -> Void) {
        guard let r = odullu, let v = Kopru.ust() else { odulluYukle(); sonuc("yok"); return }
        odullu = nil
        odulKazandi = false
        odulSonuc = sonuc
        r.present(fromRootViewController: v) { self.odulKazandi = true }
    }

    func adDidDismissFullScreenContent(_ ad: GADFullScreenPresentingAd) {
        if ad is GADRewardedAd {
            let s = odulSonuc; odulSonuc = nil
            s?(odulKazandi ? "odul" : "vazgecti"); odulluYukle()
        } else { gecis = nil; gecisYukle() }
    }
    func ad(_ ad: GADFullScreenPresentingAd, didFailToPresentFullScreenContentWithError error: Error) {
        if ad is GADRewardedAd {
            let s = odulSonuc; odulSonuc = nil
            s?("yok"); odulluYukle()
        } else { gecis = nil; gecisYukle() }
    }
    func seritGorunum() -> UIView {
        if Kopru.gosterim { return UIView() }
        let b = GADBannerView(adSize: GADCurrentOrientationAnchoredAdaptiveBannerAdSizeWithWidth(UIScreen.main.bounds.width))
        b.adUnitID = seritBirimi
        b.rootViewController = Kopru.ust()
        if reklamBasladi { b.load(GADRequest()) } else { bekleyenSeritler.append(b) }
        return b
    }
}
