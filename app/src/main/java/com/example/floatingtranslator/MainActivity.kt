package com.example.floatingtranslator

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private val reqProjection = 100
    private val reqNotif = 101
    private val prefs by lazy { getSharedPreferences("cfg", Context.MODE_PRIVATE) }

    private fun Int.dp() = (this * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24.dp(), 24.dp(), 24.dp(), 24.dp())
        }

        fun label(t: String) = TextView(this).apply {
            text = t
            textSize = 14f
            setPadding(0, 16.dp(), 0, 4.dp())
        }

        fun spinner(key: String, default: Int) = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                Langs.all
            )
            setSelection(prefs.getInt(key, default))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: android.view.View?, pos: Int, id: Long) {
                    prefs.edit().putInt(key, pos).apply()
                }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        }

        root.addView(TextView(this).apply {
            text = "Floating Translator"
            textSize = 24f
            gravity = Gravity.START
        })
        root.addView(label("Bahasa teks di layar"))
        root.addView(spinner("src", 1))
        root.addView(label("Terjemahkan ke"))
        root.addView(spinner("dst", 0))

        root.addView(Button(this).apply {
            text = "Mulai tombol melayang"
            setOnClickListener { start() }
        })
        root.addView(Button(this).apply {
            text = "Hentikan"
            setOnClickListener {
                startService(Intent(this@MainActivity, FloatingService::class.java)
                    .setAction(FloatingService.ACTION_STOP))
            }
        })
        root.addView(TextView(this).apply {
            text = "Cara pakai:\n" +
                "1. Tekan Mulai, izinkan 'tampil di atas aplikasi lain' dan rekam layar.\n" +
                "2. Buka game/aplikasi yang diinginkan.\n" +
                "3. Ketuk tombol 文 untuk menerjemahkan layar. Ketuk lagi untuk menutup hasil.\n" +
                "4. Seret tombol untuk memindahkan posisinya.\n\n" +
                "Pertama kali memakai sepasang bahasa, butuh internet untuk mengunduh model terjemahan."
            setPadding(0, 24.dp(), 0, 0)
        })
        setContentView(root)
    }

    private fun start() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Aktifkan izin 'Tampil di atas aplikasi lain'", Toast.LENGTH_LONG).show()
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
            return
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), reqNotif)
            return
        }
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        @Suppress("DEPRECATION")
        startActivityForResult(mpm.createScreenCaptureIntent(), reqProjection)
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, perms, results)
        if (code == reqNotif) start()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == reqProjection && resultCode == RESULT_OK && data != null) {
            val i = Intent(this, FloatingService::class.java)
                .putExtra(FloatingService.EXTRA_CODE, resultCode)
                .putExtra(FloatingService.EXTRA_DATA, data)
            startForegroundService(i)
            Toast.makeText(this, "Tombol melayang aktif. Buka game/aplikasi Anda.", Toast.LENGTH_LONG).show()
            moveTaskToBack(true)
        }
    }
}
