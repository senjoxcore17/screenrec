package com.example.screenrec

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var group: RadioGroup

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 120, 48, 48)
        }

        val title = TextView(this).apply {
            text = "ScreenRec"
            textSize = 28f
        }

        group = RadioGroup(this)
        val r720 = RadioButton(this).apply { text = "720p - 60fps (light)"; id = 720 }
        val r1080 = RadioButton(this).apply { text = "1080p - 60fps"; id = 1080 }
        group.addView(r720)
        group.addView(r1080)
        group.check(720)

        val start = Button(this).apply {
            text = "Start recording"
            setOnClickListener {
                val mpm = getSystemService(MediaProjectionManager::class.java)
                startActivityForResult(mpm.createScreenCaptureIntent(), 100)
            }
        }

        val stop = Button(this).apply {
            text = "Stop recording"
            setOnClickListener {
                startService(Intent(this@MainActivity, RecorderService::class.java).setAction("STOP"))
            }
        }

        layout.addView(title)
        layout.addView(group)
        layout.addView(start)
        layout.addView(stop)
        setContentView(layout)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 100 && resultCode == RESULT_OK && data != null) {
            val i = Intent(this, RecorderService::class.java)
                .putExtra("code", resultCode)
                .putExtra("data", data)
                .putExtra("q", group.checkedRadioButtonId)
            startForegroundService(i)
            moveTaskToBack(true)
        }
    }
}
