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
 * 設定画面（アプリのアイコンから開く画面）。追加ライブラリなしで、コードだけでレイアウトを組んでいる。
 * テンプレートのマニフェストが ".MainActivity" を参照しているので、クラス名は MainActivity のままにする。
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

        FuelSettings.FIELDS.forEach { f ->
            root.addView(TextView(this).apply {
                text = "${f.label}　${f.min}〜${f.max}"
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
            text = "保存"
            setOnClickListener { save() }
        })
        root.addView(Button(this).apply {
            text = "初期値に戻す"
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
        Toast.makeText(this, "保存しました", Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun resetToDefaults() {
        FuelSettings.FIELDS.forEach { f ->
            edits.getValue(f.key).setText(f.default.toString())
        }
    }
}
