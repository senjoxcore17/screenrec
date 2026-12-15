package com.example.screenrec

import android.Manifest
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.color.DynamicColors

class MainActivity : AppCompatActivity() {

    private lateinit var toggle: MaterialButtonToggleGroup

    override fun onCreate(savedInstanceState: Bundle?) {
        DynamicColors.applyToActivityIfAvailable(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        toggle = findViewById(R.id.toggle)
        toggle.check(R.id.btn720)

        findViewById<MaterialButton>(R.id.btnStart).setOnClickListener {
            val mpm = getSystemService(MediaProjectionManager::class.java)
            startActivityForResult(mpm.createScreenCaptureIntent(), 100)
        }

        findViewById<MaterialButton>(R.id.btnStop).setOnClickListener {
            startService(
                Intent(this, RecorderService::class.java).setAction("STOP")
            )
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 100 && resultCode == RESULT_OK && data != null) {
            val quality = if (toggle.checkedButtonId == R.id.btn1080) 1080 else 720
            val i = Intent(this, RecorderService::class.java)
                .putExtra("code", resultCode)
                .putExtra("data", data)
                .putExtra("q", quality)
            startForegroundService(i)
            moveTaskToBack(true)
        }
    }
}
