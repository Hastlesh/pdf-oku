import SwiftUI
import ComposeApp

@main
struct PdfOkuApp: App {
    @Environment(\.scenePhase) private var evre

    var body: some Scene {
        WindowGroup {
            KotlinEkran().ignoresSafeArea()
                .onAppear { Kopru.paylasilan.reklamlariBaslat() }
                .onOpenURL { url in
                    // "Birlikte aç / Paylaş" ile gelen PDF: klasöre kopyala, Kotlin'e bildir
                    DispatchQueue.global().async {
                        if let (dosya, ad) = Kopru.paylasilan.kopyala(url) {
                            DispatchQueue.main.async { MainViewControllerKt.disaridanGeldi(dosya: dosya, ad: ad) }
                        }
                    }
                }
                .onChange(of: evre) { yeni in
                    if yeni == .active { Kopru.paylasilan.reklamlariBaslat() }
                    if yeni == .background { MainViewControllerKt.arkaPlan() }
                }
        }
    }
}

/// Kotlin (Compose Multiplatform) arayüzünü SwiftUI içine yerleştirir
struct KotlinEkran: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController { MainViewControllerKt.MainViewController(kopru: Kopru.paylasilan) }
    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
