package com.celikgames.pdfoku

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.ads.MobileAds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference

class MainActivity : ComponentActivity() {
    private lateinit var durum: UygulamaDurum
    private var pdfSonuc: ((Uri?) -> Unit)? = null
    private var resimSonuc: ((List<Uri>) -> Unit)? = null
    private var kameraSonuc: ((Boolean) -> Unit)? = null

    private val pdfPenceresi = registerForActivityResult(ActivityResultContracts.OpenDocument()) { u -> pdfSonuc?.invoke(u); pdfSonuc = null }
    private val resimPenceresi = registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(50)) { l -> resimSonuc?.invoke(l); resimSonuc = null }
    private val kameraPenceresi = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok -> kameraSonuc?.invoke(ok); kameraSonuc = null }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        AndroidBaglam.ctx = applicationContext
        AndroidBaglam.etkinlik = WeakReference(this)
        AndroidBaglam.pdfSecici = { turler, s -> pdfSonuc = s; pdfPenceresi.launch(turler) }
        AndroidBaglam.resimSecici = { s -> resimSonuc = s; resimPenceresi.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        AndroidBaglam.kameraAc = { uri, s -> kameraSonuc = s; runCatching { kameraPenceresi.launch(uri) }.onFailure { s(false) } }
        runCatching { MobileAds.initialize(this) { AdMob.gecisYukle(); AdMob.odulluYukle() } }
        durum = UygulamaDurum(lifecycleScope)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!durum.geri()) { isEnabled = false; onBackPressedDispatcher.onBackPressed(); isEnabled = true }
            }
        })
        setContent { App(durum) }
        disaridanGelen(intent)
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); disaridanGelen(intent) }

    /** "Birlikte aç" (VIEW) ya da "Paylaş" (SEND) ile gelen PDF */
    private fun disaridanGelen(i: Intent?) {
        val uri: Uri = when (i?.action) {
            Intent.ACTION_VIEW -> i.data
            Intent.ACTION_SEND -> @Suppress("DEPRECATION") (i.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri)
            else -> null
        } ?: return
        i?.action = null
        durum.mesgul = "PDF açılıyor…"
        lifecycleScope.launch {
            val s = withContext(Dispatchers.IO) { Dosyalar.kopyala(uri) }
            durum.mesgul = null
            if (s != null) durum.disaridanGeldi(s) else durum.mesaj = "Bu dosya açılamadı"
        }
    }

    override fun onResume() { super.onResume(); AndroidBaglam.etkinlik = WeakReference(this) }
    override fun onPause() { super.onPause(); durum.hemenKaydet() }
}
