package io.hammerhead.karooexttemplate

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * Settings screen (opened from the app icon). Built in code, so no extra libraries are needed.
 * The template manifest refers to ".MainActivity", so the class name stays MainActivity.
 */
class MainActivity : Activity() {

    private val edits = mutableMapOf<String, EditText>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pad = (16 * resources.displayMetrics.density).toInt()
        val prefs = FuelSettings.prefs(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        root.addView(TextView(this).apply {
            text = "Karoo Fuel settings"
            textSize = 20f
        })
        root.addView(TextView(this).apply {
            text = "Drink alerts follow the temperature. Fuel alerts follow the work you have done (kJ)."
            textSize = 13f
            setPadding(0, 0, 0, pad / 2)
        })

        FuelSettings.FIELDS.forEach { f ->
            root.addView(TextView(this).apply {
                text = "${f.label}  [${f.min}–${f.max}]"
                textSize = 14f
            })
            val edit = EditText(this).apply {
                inputType = InputType.TYPE_CLASS_NUMBER
                setText(prefs.getInt(f.key, f.default).toString())
            }
            edits[f.key] = edit
            root.addView(edit, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        root.addView(Button(this).apply {
            text = "Save"
            setOnClickListener { save() }
        })
        root.addView(Button(this).apply {
            text = "Reset to defaults"
            setOnClickListener { resetToDefaults() }
        })

        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun save() {
        val editor = FuelSettings.prefs(this).edit()
        FuelSettings.FIELDS.forEach { f ->
            val v = edits.getValue(f.key).text.toString().toIntOrNull() ?: f.default
            editor.putInt(f.key, v.coerceIn(f.min, f.max))
        }
        editor.apply()
        Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun resetToDefaults() {
        FuelSettings.FIELDS.forEach { f ->
            edits.getValue(f.key).setText(f.default.toString())
        }
    }
}
