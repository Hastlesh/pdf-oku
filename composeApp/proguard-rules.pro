# PDF Oku — R8 kuralları (yayın derlemesi)
# Ayarlar JSON olarak saklanır: serileştirilen sınıflar ve alan adları korunur (eski kayıtlar okunabilsin)
-keep,includedescriptorclasses class com.celikgames.pdfoku.**$$serializer { *; }
-keepclassmembers class com.celikgames.pdfoku.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class com.celikgames.pdfoku.** { *; }
# Çökme raporlarında satır numaraları okunabilsin
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
