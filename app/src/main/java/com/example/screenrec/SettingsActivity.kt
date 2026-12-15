
package com.example.screenrec

import android.content.Intent
import android.os.Bundle
import android.widget.RadioGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.google.android.material.color.MaterialColors

class SettingsActivity : AppCompatActivity() {

    companion object {
        const val PREFS = "screenrec_preferences"
        const val THEME_KEY = "selected_theme"

        fun applySavedTheme(activity: AppCompatActivity) {
            val prefs = activity.getSharedPreferences(PREFS, MODE_PRIVATE)

            when (prefs.getString(THEME_KEY, "amoled")) {
                "light" -> activity.setTheme(R.style.Theme_ScreenRec_Light)
                "dark" -> activity.setTheme(R.style.Theme_ScreenRec_Dark)
                else -> activity.setTheme(R.style.Theme_ScreenRec_Amoled)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        applySavedTheme(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val group = findViewById<RadioGroup>(R.id.themeGroup)

        when (prefs.getString(THEME_KEY, "amoled")) {
            "light" -> group.check(R.id.themeLight)
            "dark" -> group.check(R.id.themeDark)
            else -> group.check(R.id.themeAmoled)
        }

        group.setOnCheckedChangeListener { _, checkedId ->

            val selected = when (checkedId) {
                R.id.themeLight -> "light"
                R.id.themeDark -> "dark"
                R.id.themeAmoled -> "amoled"
                else -> return@setOnCheckedChangeListener
            }

            prefs.edit()
                .putString(THEME_KEY, selected)
                .apply()

            recreate()
        }

        val surface = MaterialColors.getColor(
            this,
            com.google.android.material.R.attr.colorSurface,
            0
        )

        window.statusBarColor = surface
        window.navigationBarColor = surface

        val controller = WindowCompat.getInsetsController(
            window,
            window.decorView
        )

        val isLight = prefs.getString(THEME_KEY, "amoled") == "light"
        controller.isAppearanceLightStatusBars = isLight
        controller.isAppearanceLightNavigationBars = isLight
    }
}
