
package com.example.screenrec

import android.os.Bundle
import android.widget.RadioGroup
import androidx.appcompat.app.AppCompatActivity

class SettingsActivity : AppCompatActivity() {

    private val prefs by lazy {
        getSharedPreferences("screenrec_prefs", MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {

        val theme = prefs.getString("app_theme", "amoled")

        setTheme(
            when (theme) {
                "light" -> R.style.Theme_ScreenRec_Light
                "dark" -> R.style.Theme_ScreenRec_Dark
                else -> R.style.Theme_ScreenRec_Amoled
            }
        )

        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        val group = findViewById<RadioGroup>(R.id.themeGroup)

        group.check(
            when (theme) {
                "light" -> R.id.themeLight
                "dark" -> R.id.themeDark
                else -> R.id.themeAmoled
            }
        )

        group.setOnCheckedChangeListener { _, checkedId ->

            val selected = when (checkedId) {
                R.id.themeLight -> "light"
                R.id.themeDark -> "dark"
                else -> "amoled"
            }

            prefs.edit()
                .putString("app_theme", selected)
                .apply()

            recreate()
        }
    }
}
