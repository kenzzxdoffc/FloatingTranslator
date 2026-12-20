package com.example.floatingtranslator

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Icon
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlin.math.abs
import kotlin.math.max

class FloatingService : Service() {

    companion object {
        const val EXTRA_CODE = "code"
        const val EXTRA_DATA = "data"
        const val ACTION_STOP = "stop"
        private const val CHANNEL = "floating_translator"
    }

    private lateinit var wm: WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    // Screen capture
    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var display: VirtualDisplay? = null
    private var latest: Image? = null
    private var capW = 0
    private var capH = 0

    // UI
    private var bubble: TextView? = null
    private var bubbleLp: WindowManager.LayoutParams? = null
    private var overlay: FrameLayout? = null
    private var busy = false

    // Cache supaya tidak memuat ulang model tiap ketukan (lebih cepat)
    private val recognizers = HashMap<Script, TextRecognizer>()
    private var translator: Translator? = null
    private var translatorKey: String? = null
    private var translatorReady = false
    private val translatorLock = Mutex()

    private fun Int.dp() = (this * resources.displayMetrics.density).toInt()
    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || intent.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        val code = intent.getIntExtra(EXTRA_CODE, 0)
        val data: Intent? = if (Build.VERSION.SDK_INT >= 33)
            intent.getParcelableExtra(EXTRA_DATA, Intent::class.java)
        else @Suppress("DEPRECATION") intent.getParcelableExtra(EXTRA_DATA)
        if (data == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        startAsForeground()

        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = mpm.getMediaProjection(code, data)
        projection?.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                handler.post { stopSelf() }
            }
        }, handler)

        setupCapture()
        showBubble()
        prewarm()
        return START_NOT_STICKY
    }

    // ---------- Foreground notification ----------
    private fun startAsForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Floating Translator", NotificationManager.IMPORTANCE_LOW)
        )
        val stopPi = PendingIntent.getService(
            this, 0,
            Intent(this, FloatingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notif = Notification.Builder(this, CHANNEL)
            .setContentTitle("Floating Translator aktif")
            .setContentText("Ketuk tombol 文 untuk menerjemahkan layar")
            .setSmallIcon(R.drawable.ic_launcher)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, R.drawable.ic_launcher), "Hentikan", stopPi
                ).build()
            )
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(1, notif)
        }
    }

    // ---------- Screen capture ----------
    /** Ukuran layar nyata saat ini (ikut berubah saat portrait <-> landscape). */
    private fun realSize(): Pair<Int, Int> {
        val dm = DisplayMetrics()
        val d = (getSystemService(Context.DISPLAY_SERVICE) as DisplayManager)
            .getDisplay(Display.DEFAULT_DISPLAY)
        @Suppress("DEPRECATION") d.getRealMetrics(dm)
        return dm.widthPixels to dm.heightPixels
    }

    private fun newReader(w: Int, h: Int): ImageReader {
        val r = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 3)
        r.setOnImageAvailableListener({ rd ->
            val img = try { rd.acquireLatestImage() } catch (e: Exception) { null }
            if (img != null) {
                latest?.close()
                latest = img
            }
        }, handler)
        return r
    }

    private fun setupCapture() {
        val (w, h) = realSize()
        capW = w; capH = h
        val r = newReader(w, h)
        reader = r
        display = projection?.createVirtualDisplay(
            "translator-cap", w, h, resources.displayMetrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            r.surface, null, handler
        )
    }

    /**
     * Perbaikan landscape: jika orientasi layar berubah, ukuran VirtualDisplay
     * ikut disesuaikan. Tanpa ini hasil tangkapan tetap berukuran portrait
     * sehingga gepeng/kecil dan OCR tidak bisa membaca teks.
     * @return true jika ukuran berubah
     */
    private fun ensureCaptureSize(): Boolean {
        val (w, h) = realSize()
        if (w == capW && h == capH) return false

        latest?.close()
        latest = null
        val old = reader
        val r = newReader(w, h)
        reader = r
        display?.resize(w, h, resources.displayMetrics.densityDpi)
        display?.setSurface(r.surface)
        old?.close()
        capW = w; capH = h
        return true
    }

    private fun imageToBitmap(img: Image): Bitmap {
        val p = img.planes[0]
        val rowWidth = p.rowStride / p.pixelStride
        val bmp = Bitmap.createBitmap(rowWidth, img.height, Bitmap.Config.ARGB_8888)
        bmp.copyPixelsFromBuffer(p.buffer)
        return if (rowWidth != img.width) Bitmap.createBitmap(bmp, 0, 0, img.width, img.height) else bmp
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        handler.postDelayed({
            if (bubble == null) return@postDelayed
            clearOverlay()
            ensureCaptureSize()
            clampBubble()
        }, 300)
    }

    // ---------- Floating bubble ----------
    private fun showBubble() {
        val size = 52.dp()
        val tv = TextView(this).apply {
            text = "文"
            setTextColor(Color.WHITE)
            textSize = 22f
            gravity = Gravity.CENTER
            alpha = 0.85f
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF2979FF.toInt())
            }
        }
        val lp = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 16.dp(); y = 120.dp()
        }

        var startX = 0; var startY = 0
        var touchX = 0f; var touchY = 0f
        var moved = false
        tv.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = lp.x; startY = lp.y
                    touchX = e.rawX; touchY = e.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - touchX
                    val dy = e.rawY - touchY
                    if (abs(dx) > 10 || abs(dy) > 10) moved = true
                    lp.x = startX + dx.toInt()
                    lp.y = startY + dy.toInt()
                    wm.updateViewLayout(v, lp)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) onBubbleTap()
                    true
                }
                else -> false
            }
        }
        wm.addView(tv, lp)
        bubble = tv
        bubbleLp = lp
    }

    /** Setelah rotasi, pastikan tombol tidak keluar dari layar. */
    private fun clampBubble() {
        val b = bubble ?: return
        val lp = bubbleLp ?: return
        val (w, h) = realSize()
        lp.x = lp.x.coerceIn(0, max(0, w - lp.width))
        lp.y = lp.y.coerceIn(0, max(0, h - lp.height))
        try { wm.updateViewLayout(b, lp) } catch (_: Exception) {}
    }

    private fun bringBubbleToFront() {
        val b = bubble ?: return
        val lp = bubbleLp ?: return
        try {
            wm.removeView(b)
            wm.addView(b, lp)
        } catch (_: Exception) {}
    }

    private fun onBubbleTap() {
        if (overlay != null) clearOverlay() else translateScreen()
    }

    // ---------- Translate flow ----------
    private fun translateScreen() {
        if (busy) return
        busy = true
        clearOverlay()

        scope.launch {
            try {
                val resized = ensureCaptureSize()
                bubble?.visibility = View.INVISIBLE      // sembunyikan tombol agar tidak ikut di-OCR
                delay(110)                               // tunggu frame tanpa tombol
                if (resized) {
                    var waited = 0
                    while (latest == null && waited < 1000) { delay(25); waited += 25 }
                }
                val img = latest
                if (img == null) {
                    toast("Gagal menangkap layar, coba lagi")
                    return@launch
                }
                val bmp = imageToBitmap(img)
                bubble?.visibility = View.VISIBLE
                toast("Menerjemahkan…")
                process(bmp)
            } catch (e: Exception) {
                toast("Gagal: ${e.message}")
            } finally {
                bubble?.visibility = View.VISIBLE
                busy = false
            }
        }
    }

    private fun currentLangs(): Pair<Lang, Lang> {
        val prefs = getSharedPreferences("cfg", Context.MODE_PRIVATE)
        val src = Langs.all[prefs.getInt("src", 1).coerceIn(Langs.all.indices)]
        val dst = Langs.all[prefs.getInt("dst", 0).coerceIn(Langs.all.indices)]
        return src to dst
    }

    private fun recognizerFor(script: Script): TextRecognizer = recognizers.getOrPut(script) {
        when (script) {
            Script.LATIN -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            Script.CHINESE -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
            Script.JAPANESE -> TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
            Script.KOREAN -> TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
        }
    }

    private suspend fun translatorFor(src: Lang, dst: Lang): Translator = translatorLock.withLock {
        val key = "${src.code}>${dst.code}"
        if (key != translatorKey) {
            translator?.close()
            translator = Translation.getClient(
                TranslatorOptions.Builder()
                    .setSourceLanguage(src.code)
                    .setTargetLanguage(dst.code)
                    .build()
            )
            translatorKey = key
            translatorReady = false
        }
        val t = translator!!
        if (!translatorReady) {
            t.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
            translatorReady = true
        }
        t
    }

    /** Siapkan OCR & model terjemahan sejak awal agar ketukan pertama sudah cepat. */
    private fun prewarm() {
        scope.launch {
            try {
                val (src, dst) = currentLangs()
                recognizerFor(src.script)
                if (src.code != dst.code) translatorFor(src, dst)
            } catch (_: Exception) {
                // abaikan: kalau gagal (mis. belum ada internet), akan dicoba lagi saat ketukan
            }
        }
    }

    private suspend fun process(bmp: Bitmap) {
        val (src, dst) = currentLangs()
        if (src.code == dst.code) {
            toast("Bahasa asal dan tujuan sama")
            return
        }

        val result = recognizerFor(src.script).process(InputImage.fromBitmap(bmp, 0)).await()
        bmp.recycle()

        val blocks = result.textBlocks.filter { it.boundingBox != null && it.text.isNotBlank() }
        if (blocks.isEmpty()) {
            toast("Tidak ada teks terdeteksi")
            return
        }

        val t = translatorFor(src, dst)
        // Terjemahkan semua blok secara paralel (lebih cepat daripada satu per satu)
        val items: List<Pair<Rect, String>> = coroutineScope {
            blocks.map { b ->
                async {
                    b.boundingBox!! to t.translate(b.text.replace("\n", " ").trim()).await()
                }
            }.awaitAll()
        }
        showOverlay(items)
    }

    // ---------- Result overlay ----------
    private fun showOverlay(items: List<Pair<Rect, String>>) {
        val root = FrameLayout(this)
        for ((box, text) in items) {
            val tv = TextView(this).apply {
                this.text = text
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setBackgroundColor(0xE6101010.toInt())
                setPadding(4.dp(), 2.dp(), 4.dp(), 2.dp())
                setAutoSizeTextTypeUniformWithConfiguration(8, 22, 1, TypedValue.COMPLEX_UNIT_SP)
            }
            val lp = FrameLayout.LayoutParams(max(box.width(), 48.dp()), max(box.height(), 22.dp()))
            lp.leftMargin = box.left
            lp.topMargin = box.top
            root.addView(tv, lp)
        }

        // Ukuran overlay = ukuran layar nyata saat ini (portrait maupun landscape)
        val lp = WindowManager.LayoutParams(
            capW, capH,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = 0
        lp.y = 0
        if (Build.VERSION.SDK_INT >= 30) {
            lp.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        wm.addView(root, lp)
        overlay = root
        bringBubbleToFront()
    }

    private fun clearOverlay() {
        overlay?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        overlay = null
    }

    override fun onDestroy() {
        clearOverlay()
        bubble?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        bubble = null
        latest?.close()
        latest = null
        display?.release()
        reader?.close()
        recognizers.values.forEach { try { it.close() } catch (_: Exception) {} }
        recognizers.clear()
        try { translator?.close() } catch (_: Exception) {}
        try { projection?.stop() } catch (_: Exception) {}
        scope.cancel()
        super.onDestroy()
    }
}
