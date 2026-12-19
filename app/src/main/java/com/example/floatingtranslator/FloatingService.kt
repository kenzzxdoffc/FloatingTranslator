package com.example.floatingtranslator

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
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
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.common.model.DownloadConditions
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
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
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

    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var display: VirtualDisplay? = null
    private var latest: Image? = null

    private var bubble: TextView? = null
    private var bubbleLp: WindowManager.LayoutParams? = null
    private var overlay: FrameLayout? = null
    private var busy = false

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
    private fun setupCapture() {
        val w: Int
        val h: Int
        if (Build.VERSION.SDK_INT >= 30) {
            val b = wm.currentWindowMetrics.bounds
            w = b.width(); h = b.height()
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(dm)
            w = dm.widthPixels; h = dm.heightPixels
        }
        val dpi = resources.displayMetrics.densityDpi

        val r = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 3)
        r.setOnImageAvailableListener({ rd ->
            val img = try { rd.acquireLatestImage() } catch (e: Exception) { null }
            if (img != null) {
                latest?.close()
                latest = img
            }
        }, handler)
        reader = r
        display = projection?.createVirtualDisplay(
            "translator-cap", w, h, dpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            r.surface, null, handler
        )
    }

    private fun imageToBitmap(img: Image): Bitmap {
        val p = img.planes[0]
        val pixelStride = p.pixelStride
        val rowStride = p.rowStride
        val rowWidth = rowStride / pixelStride
        val bmp = Bitmap.createBitmap(rowWidth, img.height, Bitmap.Config.ARGB_8888)
        bmp.copyPixelsFromBuffer(p.buffer)
        return if (rowWidth != img.width) Bitmap.createBitmap(bmp, 0, 0, img.width, img.height) else bmp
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
            x = 16.dp(); y = 200.dp()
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
        bubble?.visibility = android.view.View.INVISIBLE   // supaya tombol tidak ikut terbaca OCR

        handler.postDelayed({
            val img = latest
            if (img == null) {
                bubble?.visibility = android.view.View.VISIBLE
                toast("Gagal menangkap layar, coba lagi")
                busy = false
                return@postDelayed
            }
            val bmp = imageToBitmap(img)
            bubble?.visibility = android.view.View.VISIBLE
            toast("Membaca & menerjemahkan…")
            scope.launch {
                try {
                    process(bmp)
                } catch (e: Exception) {
                    toast("Gagal: ${e.message}")
                } finally {
                    busy = false
                }
            }
        }, 250)
    }

    private suspend fun process(bmp: Bitmap) {
        val prefs = getSharedPreferences("cfg", Context.MODE_PRIVATE)
        val src = Langs.all[prefs.getInt("src", 1).coerceIn(Langs.all.indices)]
        val dst = Langs.all[prefs.getInt("dst", 0).coerceIn(Langs.all.indices)]
        if (src.code == dst.code) {
            toast("Bahasa asal dan tujuan sama")
            return
        }

        val recognizer: TextRecognizer = when (src.script) {
            Script.LATIN -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            Script.CHINESE -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
            Script.JAPANESE -> TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
            Script.KOREAN -> TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
        }
        val result = recognizer.process(InputImage.fromBitmap(bmp, 0)).await()
        recognizer.close()

        if (result.textBlocks.isEmpty()) {
            toast("Tidak ada teks terdeteksi")
            return
        }

        val translator = Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(src.code)
                .setTargetLanguage(dst.code)
                .build()
        )
        try {
            translator.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
            val items = ArrayList<Pair<Rect, String>>()
            for (block in result.textBlocks) {
                val box = block.boundingBox ?: continue
                val text = block.text.replace("\n", " ").trim()
                if (text.isEmpty()) continue
                items.add(box to translator.translate(text).await())
            }
            showOverlay(items)
        } finally {
            translator.close()
        }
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

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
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
        display?.release()
        reader?.close()
        try { projection?.stop() } catch (_: Exception) {}
        scope.cancel()
        super.onDestroy()
    }
}
