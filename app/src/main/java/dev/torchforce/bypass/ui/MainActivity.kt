package dev.torchforce.bypass.ui

import android.os.Bundle
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import dev.torchforce.bypass.ModulePrefs
import dev.torchforce.bypass.R

/**
 * Simple AppCompat settings UI — works reliably on Symphony Z60 Plus (Android 12 / Unisoc).
 */
class MainActivity : AppCompatActivity() {

    private lateinit var prefs: android.content.SharedPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        ModulePrefs.Ui.ensureDefaults(this)
        prefs = ModulePrefs.Ui.defaultPrefs(this)

        val switchEnabled = findViewById<SwitchCompat>(R.id.switch_enabled)
        val switchBypass = findViewById<SwitchCompat>(R.id.switch_bypass)
        val switchDebug = findViewById<SwitchCompat>(R.id.switch_debug)
        val seekLevel = findViewById<SeekBar>(R.id.seek_fake_level)
        val textLevel = findViewById<TextView>(R.id.text_fake_level)

        switchEnabled.isChecked = prefs.getBoolean(ModulePrefs.KEY_ENABLED, true)
        switchBypass.isChecked = prefs.getBoolean(ModulePrefs.KEY_BYPASS_DIRECT, true)
        switchDebug.isChecked = prefs.getBoolean(ModulePrefs.KEY_DEBUG_LOG, false)

        val fakeLevel = prefs.getInt(ModulePrefs.KEY_FAKE_LEVEL, 30).coerceIn(25, 100)
        seekLevel.progress = fakeLevel - 25
        textLevel.text = getString(R.string.fake_level_value, fakeLevel)

        fun save() {
            val level = (seekLevel.progress + 25).coerceIn(25, 100)
            prefs.edit()
                .putBoolean(ModulePrefs.KEY_ENABLED, switchEnabled.isChecked)
                .putBoolean(ModulePrefs.KEY_BYPASS_DIRECT, switchBypass.isChecked)
                .putBoolean(ModulePrefs.KEY_DEBUG_LOG, switchDebug.isChecked)
                .putInt(ModulePrefs.KEY_FAKE_LEVEL, level)
                .apply()
        }

        val onToggle = { _: android.widget.CompoundButton?, _: Boolean -> save() }
        switchEnabled.setOnCheckedChangeListener(onToggle)
        switchBypass.setOnCheckedChangeListener(onToggle)
        switchDebug.setOnCheckedChangeListener(onToggle)

        seekLevel.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val level = progress + 25
                textLevel.text = getString(R.string.fake_level_value, level)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                save()
            }
        })
    }
}
