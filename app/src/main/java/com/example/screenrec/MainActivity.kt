
package com.example.screenrec

import android.Manifest
import android.content.Intent
import android.content.res.Configuration
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors

class MainActivity : AppCompatActivity() {

    private val labels = listOf(
        "720p - 60fps",
        "720p - 30fps",
        "1080p - 60fps",
        "1080p - 30fps"
    )

    private val heights = listOf(720, 720, 1080, 1080)
    private val rates = listOf(60, 30, 60, 30)

    private var selected = 0
    private var appliedTheme = "amoled"

    private lateinit var btn: MaterialButton
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {

        appliedTheme = getSharedPreferences(
            "screenrec_prefs", MODE_PRIVATE
        ).getString("app_theme", "amoled") ?: "amoled"

        setTheme(
            when (appliedTheme) {
                "light" -> R.style.Theme_ScreenRec_Light
                "dark" -> R.style.Theme_ScreenRec_Dark
                else -> R.style.Theme_ScreenRec_Amoled
            }
        )

        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val surface = MaterialColors.getColor(
            this,
            com.google.android.material.R.attr.colorSurface,
            0
        )

        window.statusBarColor = surface
        window.navigationBarColor = surface

        val night = (resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        val ctrl = WindowCompat.getInsetsController(
            window, window.decorView
        )

        ctrl.isAppearanceLightStatusBars = !night
        ctrl.isAppearanceLightNavigationBars = !night

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1
            )
        }

        val dd = findViewById<AutoCompleteTextView>(R.id.quality)

        dd.setAdapter(
            ArrayAdapter(
                this,
                android.R.layout.simple_list_item_1,
                labels
            )
        )

        dd.setText(labels[0], false)
        dd.setOnItemClickListener { _, _, pos, _ ->
            selected = pos
        }

        btn = findViewById(R.id.btnToggle)

        btn.setOnClickListener {
            if (RecorderService.isRecording) {
                startService(
                    Intent(this, RecorderService::class.java)
                        .setAction("STOP")
                )

                handler.postDelayed({
                    updateButton()
                }, 700)

            } else {
                val mpm = getSystemService(
                    MediaProjectionManager::class.java
                )

                startActivityForResult(
                    mpm.createScreenCaptureIntent(), 100
                )
            }
        }

        findViewById<MaterialButton>(R.id.btnSettings)
            .setOnClickListener {
                startActivity(
                    Intent(this, SettingsActivity::class.java)
                )
            }
    }

    override fun onResume() {
        super.onResume()

        val currentTheme = getSharedPreferences(
            "screenrec_prefs", MODE_PRIVATE
        ).getString("app_theme", "amoled") ?: "amoled"

        if (currentTheme != appliedTheme) {
            recreate()
            return
        }

        updateButton()
    }

    private fun updateButton() {
        if (RecorderService.isRecording) {
            btn.text = "Stop recording"
            btn.setIconResource(android.R.drawable.ic_media_pause)
        } else {
            btn.text = "Start recording"
            btn.setIconResource(android.R.drawable.ic_media_play)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == 100 &&
            resultCode == RESULT_OK &&
            data != null
        ) {
            val i = Intent(this, RecorderService::class.java)
                .putExtra("code", resultCode)
                .putExtra("data", data)
                .putExtra("q", heights[selected])
                .putExtra("fps", rates[selected])

            startForegroundService(i)
            moveTaskToBack(true)
        }
    }
}
