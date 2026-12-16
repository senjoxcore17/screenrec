package com.example.screenrec

import android.Manifest
import android.content.ContentUris
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.text.format.Formatter
import android.util.Size
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.Slider
import java.text.DateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var sp: SharedPreferences
    private val handler = Handler(Looper.getMainLooper())
    private var tab = 0

    private val fpsOptions = listOf(30, 48, 60)
    private val resOptions = listOf(480, 720, 1080)
    private val navLabels = listOf("Home", "Gallery", "Settings")

    private val pages by lazy {
        listOf<View>(
            findViewById(R.id.pageHome),
            findViewById(R.id.pageGallery),
            findViewById(R.id.pageSettings)
        )
    }
    private val navBtns by lazy {
        listOf<MaterialButton>(
            findViewById(R.id.navHome),
            findViewById(R.id.navGallery),
            findViewById(R.id.navSettings)
        )
    }
    private val btnToggle by lazy { findViewById<MaterialButton>(R.id.btnToggle) }
    private val btn264 by lazy { findViewById<MaterialButton>(R.id.btn264) }
    private val btn265 by lazy { findViewById<MaterialButton>(R.id.btn265) }

    private val poll = object : Runnable {
        override fun run() {
            updateHome()
            handler.postDelayed(this, 500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_ScreenRec_Night)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        sp = getSharedPreferences("sr", MODE_PRIVATE)

        window.statusBarColor = getColor(R.color.sr_bg)
        window.navigationBarColor = getColor(R.color.sr_bg)
        val ctrl = WindowCompat.getInsetsController(window, window.decorView)
        ctrl.isAppearanceLightStatusBars = false
        ctrl.isAppearanceLightNavigationBars = false

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        navBtns.forEachIndexed { i, b -> b.setOnClickListener { selectTab(i) } }
        btnToggle.setOnClickListener { toggleRecord() }
        findViewById<View>(R.id.summaryCard).setOnClickListener { selectTab(2) }

        setupSettings()
        selectTab(0)
    }

    override fun onResume() {
        super.onResume()
        handler.post(poll)
        if (tab == 1) loadGallery()
    }

    override fun onPause() {
        handler.removeCallbacks(poll)
        super.onPause()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun selectTab(i: Int) {
        tab = i
        pages.forEachIndexed { idx, v ->
            v.visibility = if (idx == i) View.VISIBLE else View.GONE
        }
        navBtns.forEachIndexed { idx, b ->
            val on = idx == i
            b.text = if (on) navLabels[idx] else ""
            b.iconPadding = if (on) dp(8) else 0
            b.backgroundTintList = ColorStateList.valueOf(
                if (on) Color.parseColor("#E6E6E6") else Color.TRANSPARENT
            )
            b.iconTint = ColorStateList.valueOf(
                if (on) Color.parseColor("#111111") else Color.parseColor("#B0B0B6")
            )
        }
        if (i == 1) ensureGallery()
    }

    private fun toggleRecord() {
        if (RecorderService.isRecording) {
            startService(Intent(this, RecorderService::class.java).setAction("STOP"))
        } else {
            val mpm = getSystemService(MediaProjectionManager::class.java)
            startActivityForResult(mpm.createScreenCaptureIntent(), 100)
        }
    }

    private fun updateHome() {
        val rec = RecorderService.isRecording
        btnToggle.text = if (rec) "Stop recording" else "Start recording"
        btnToggle.setIconResource(
            if (rec) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        )
        findViewById<TextView>(R.id.heroTitle).text =
            if (rec) "Recording..." else "Ready to record"
        findViewById<TextView>(R.id.heroSub).text =
            if (rec) "Tap stop when you are done." else "Your screen, captured in high quality."

        val chipText = findViewById<TextView>(R.id.statusText)
        val chipCard = findViewById<MaterialCardView>(R.id.statusCard)
        if (rec) {
            chipText.text = "REC"
            chipText.setTextColor(getColor(R.color.sr_danger))
            chipCard.setCardBackgroundColor(Color.parseColor("#3A1F1F"))
        } else {
            chipText.text = "READY"
            chipText.setTextColor(getColor(R.color.sr_green))
            chipCard.setCardBackgroundColor(Color.parseColor("#17291E"))
        }
        findViewById<View>(R.id.recDot).backgroundTintList = ColorStateList.valueOf(
            if (rec) getColor(R.color.sr_danger) else Color.parseColor("#5A5A60")
        )
        findViewById<TextView>(R.id.homeSummary).text =
            sp.getInt("res", 720).toString() + "p - " +
                sp.getInt("fps", 60) + "fps - " +
                sp.getInt("mbps", 10) + " Mbps - H." +
                sp.getInt("codec", 264)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 100 && resultCode == RESULT_OK && data != null) {
            val i = Intent(this, RecorderService::class.java)
                .putExtra("code", resultCode)
                .putExtra("data", data)
                .putExtra("q", sp.getInt("res", 720))
                .putExtra("fps", sp.getInt("fps", 60))
            startForegroundService(i)
            moveTaskToBack(true)
        } else if (requestCode == 200) {
            loadGallery()
        }
    }

    // ---------- Settings ----------

    private fun setupSettings() {
        findViewById<View>(R.id.rowFps).setOnClickListener {
            pick(
                "Frame rate",
                fpsOptions.map { "$it fps" },
                fpsOptions.indexOf(sp.getInt("fps", 60))
            ) { which ->
                sp.edit().putInt("fps", fpsOptions[which]).apply()
                refreshSettings()
            }
        }
        findViewById<View>(R.id.rowRes).setOnClickListener {
            pick(
                "Resolution short-side",
                resOptions.map { "${it}p" },
                resOptions.indexOf(sp.getInt("res", 720))
            ) { which ->
                sp.edit().putInt("res", resOptions[which]).apply()
                refreshSettings()
            }
        }

        val group = findViewById<MaterialButtonToggleGroup>(R.id.codecGroup)
        group.check(if (sp.getInt("codec", 264) == 265) R.id.btn265 else R.id.btn264)
        group.addOnButtonCheckedListener { _, id, checked ->
            if (checked) {
                sp.edit().putInt("codec", if (id == R.id.btn265) 265 else 264).apply()
                refreshSettings()
            }
        }

        val slider = findViewById<Slider>(R.id.sliderBitrate)
        slider.value = sp.getInt("mbps", 10).toFloat()
        slider.addOnChangeListener { _, v, fromUser ->
            if (fromUser) {
                sp.edit().putInt("mbps", v.toInt()).apply()
                refreshSettings()
            }
        }
        refreshSettings()
    }

    private fun refreshSettings() {
        findViewById<TextView>(R.id.valFps).text = sp.getInt("fps", 60).toString() + " fps"
        findViewById<TextView>(R.id.valRes).text = sp.getInt("res", 720).toString() + "p"
        findViewById<TextView>(R.id.valBitrate).text = sp.getInt("mbps", 10).toString() + " Mbps"
        for (b in listOf(btn264, btn265)) {
            val on = b.isChecked
            b.backgroundTintList = ColorStateList.valueOf(
                if (on) Color.parseColor("#E6E6E6") else Color.parseColor("#2A2A2D")
            )
            b.setTextColor(if (on) Color.parseColor("#111111") else Color.parseColor("#B0B0B6"))
        }
        updateHome()
    }

    private fun pick(title: String, items: List<String>, checked: Int, onPick: (Int) -> Unit) {
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setSingleChoiceItems(items.toTypedArray(), checked) { d, which ->
                onPick(which)
                d.dismiss()
            }
            .show()
    }

    // ---------- Gallery ----------

    private fun ensureGallery() {
        val perm = if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.READ_MEDIA_VIDEO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED) {
            loadGallery()
        } else {
            requestPermissions(arrayOf(perm), 2)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 2) loadGallery()
    }

    private fun loadGallery() {
        val list = findViewById<LinearLayout>(R.id.galleryList)
        val empty = findViewById<TextView>(R.id.galleryEmpty)
        list.removeAllViews()
        var count = 0
        try {
            val proj = arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.DATE_ADDED
            )
            val sel = MediaStore.MediaColumns.RELATIVE_PATH + " LIKE ?"
            val args = arrayOf("Movies/ScreenRec%")
            contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                proj, sel, args,
                MediaStore.Video.Media.DATE_ADDED + " DESC"
            )?.use { c ->
                while (c.moveToNext()) {
                    count++
                    addItem(list, c.getLong(0), c.getString(1), c.getLong(2), c.getLong(3), c.getLong(4))
                }
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Gallery load error: " + e.message, Toast.LENGTH_LONG).show()
        }
        empty.visibility = if (count == 0) View.VISIBLE else View.GONE
    }

    private fun addItem(
        list: LinearLayout, id: Long, name: String,
        durMs: Long, size: Long, added: Long
    ) {
        val v = LayoutInflater.from(this).inflate(R.layout.item_recording, list, false)
        val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
        val secs = durMs / 1000
        val dur = String.format(Locale.US, "%02d:%02d", secs / 60, secs % 60)
        val date = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
            .format(Date(added * 1000))

        v.findViewById<TextView>(R.id.recName).text = name
        v.findViewById<TextView>(R.id.recMeta).text =
            dur + " - " + Formatter.formatShortFileSize(this, size) + " - " + date

        val iv = v.findViewById<ImageView>(R.id.recThumb)
        if (Build.VERSION.SDK_INT >= 29) {
            Thread {
                try {
                    val bmp = contentResolver.loadThumbnail(uri, Size(240, 240), null)
                    runOnUiThread { iv.setImageBitmap(bmp) }
                } catch (_: Exception) {
                }
            }.start()
        }

        v.setOnClickListener { play(uri) }
        v.findViewById<View>(R.id.btnShare).setOnClickListener { share(uri) }
        v.findViewById<View>(R.id.btnDelete).setOnClickListener { confirmDelete(uri) }
        list.addView(v)
    }

    private fun play(uri: Uri) {
        try {
            startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "video/mp4")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            )
        } catch (e: Exception) {
            Toast.makeText(this, "Koi video player nahi mila", Toast.LENGTH_SHORT).show()
        }
    }

    private fun share(uri: Uri) {
        val i = Intent(Intent.ACTION_SEND)
            .setType("video/mp4")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(i, "Share recording"))
    }

    private fun confirmDelete(uri: Uri) {
        MaterialAlertDialogBuilder(this)
            .setTitle("Delete recording?")
            .setMessage("Ye video hamesha ke liye hat jayega.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete") { _, _ -> deleteVideo(uri) }
            .show()
    }

    private fun deleteVideo(uri: Uri) {
        val n = try {
            contentResolver.delete(uri, null, null)
        } catch (e: SecurityException) {
            0
        }
        if (n > 0) {
            loadGallery()
        } else if (Build.VERSION.SDK_INT >= 30) {
            val pi = MediaStore.createDeleteRequest(contentResolver, listOf(uri))
            startIntentSenderForResult(pi.intentSender, 200, null, 0, 0, 0)
        } else {
            Toast.makeText(this, "Is file ko Gallery app se delete karo", Toast.LENGTH_LONG).show()
        }
    }
}
