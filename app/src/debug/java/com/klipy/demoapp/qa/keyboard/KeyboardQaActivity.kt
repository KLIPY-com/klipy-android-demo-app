package com.klipy.demoapp.qa.keyboard

import android.content.Intent
import android.graphics.Color
import android.graphics.Rect
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.klipy.demoapp.R
import com.klipy.demoapp.presentation.ads.DemoAdView

class KeyboardQaActivity : ComponentActivity() {
    internal lateinit var preview: DemoAdView
    internal lateinit var editorOne: EditText
    internal lateinit var editorTwo: EditText
    private lateinit var status: TextView

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(16))
            isFocusableInTouchMode = true
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            addView(column)
        }
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { view, insets ->
            val original = ViewCompat.getRootWindowInsets(view) ?: insets
            val safe = original.getInsets(WindowInsetsCompat.Type.systemBars() or
                WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime())
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
            // Padding changes do not trigger ScrollView.onSizeChanged's usual focus reveal.
            view.post {
                (currentFocus as? EditText)?.let { field ->
                    field.requestRectangleOnScreen(Rect(0, 0, field.width, field.height), true)
                }
            }
            insets
        }
        setContentView(scroll)
        column.addView(TextView(this).apply { text = "Klipy keyboard test · ads-android 1.1.6"; textSize = 20f })
        status = TextView(this)
        column.addView(status)
        // Keep the editor controls near the top while the actual keyboard occupies the bottom.
        editorOne = EditText(this).apply { id = R.id.qa_editor_one; hint = "Test field one"; setSingleLine() }
        editorTwo = EditText(this).apply { id = R.id.qa_editor_two; hint = "Test field two — tests editor switching"; setSingleLine() }
        column.addView(editorOne)
        column.addView(editorTwo)
        preview = DemoAdView(fixtureContext(this, "Activity"))
        column.addView(preview, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(120)))
        column.addView(TextView(this).apply {
            text = "Enable Klipy Test Keyboard, select it, then tap a test field. The preview and keyboard use the same source."
        })
        column.addView(row(
            button("Enable keyboard") { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) },
            button("Switch keyboard") { getSystemService(InputMethodManager::class.java).showInputMethodPicker() }
        ))
        KeyboardFixture.entries.toList().chunked(2).forEach { choices ->
            column.addView(row(*choices.map { fixture -> button(fixture.title) {
                KeyboardQaConfig.choose(this, fixture); updatePreview()
            } }.toTypedArray()))
        }
        val url = EditText(this).apply {
            hint = "HTTPS creative URL (optional)"; setSingleLine()
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
        }
        column.addView(url)
        column.addView(row(
            button("Use URL") {
                if (KeyboardQaConfig.chooseUrl(this, url.text.toString())) updatePreview()
                else status.text = "Enter a valid HTTPS creative URL."
            },
            button("Use recent ad") {
                if (KeyboardQaConfig.chooseRecent(this)) updatePreview()
                else status.text = "Open the demo GIF grid first so it can capture an ad URL."
            }
        ))
        updatePreview()
        column.requestFocus()
    }

    private fun updatePreview() {
        val source = KeyboardQaConfig.load(this)
        preview.layoutParams = preview.layoutParams.apply { height = dp(source.heightDp) }
        preview.bind(source.content, source.widthDp, source.heightDp)
        preview.renderer?.setNavigationDiagnosticsListener { event ->
            status.text = "Activity focus=${preview.hasWindowFocus()} · ${source.label}\n${event.event}: ${event.reason}"
        }
        status.text = "Activity preview · ${source.label}. Reload the keyboard after changing the source."
    }

    override fun onDestroy() {
        preview.release()
        super.onDestroy()
    }

    private fun row(vararg buttons: Button) = LinearLayout(this).apply {
        buttons.forEach { addView(it, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)) }
    }
    private fun button(label: String, click: () -> Unit) = Button(this).apply {
        text = label; textSize = 12f; setOnClickListener { click() }
    }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
