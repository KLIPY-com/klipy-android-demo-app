package com.klipy.demoapp.qa.keyboard

import android.inputmethodservice.InputMethodService
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import co.kikliko.android.ads_sdk.AdNavigationDiagnostic
import com.klipy.demoapp.presentation.ads.DemoAdView
import java.lang.ref.WeakReference
import java.util.concurrent.CopyOnWriteArrayList

/** Selectable debug keyboard: no surrounding text is read, stored or logged. */
class DemoKeyboardService : InputMethodService() {
    internal lateinit var adHost: DemoAdView
    internal lateinit var keyRow: LinearLayout
    internal val touchActions = CopyOnWriteArrayList<Int>()
    internal val diagnostics = CopyOnWriteArrayList<AdNavigationDiagnostic>()
    private lateinit var status: TextView

    override fun onCreate() {
        super.onCreate()
        active = WeakReference(this)
    }

    override fun onCreateInputView(): View {
        if (::adHost.isInitialized) adHost.release()
        val root = object : LinearLayout(this) {
            override fun dispatchTouchEvent(event: MotionEvent): Boolean {
                touchActions.add(event.actionMasked)
                if (touchActions.size > 64) touchActions.removeAt(0)
                return super.dispatchTouchEvent(event)
            }
        }.apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(0xffeeeeee.toInt()) }
        status = TextView(this).apply { textSize = 12f; setPadding(dp(8), dp(4), dp(8), dp(4)) }
        root.addView(status)
        adHost = DemoAdView(fixtureContext(this, "IME"))
        root.addView(adHost, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(120)))
        root.addView(LinearLayout(this).apply {
            addView(button("Reload ad") { loadSource(reload = true) }, weighted())
            addView(button("Switch keyboard") { getSystemService(InputMethodManager::class.java).showInputMethodPicker() }, weighted())
        })
        keyRow = LinearLayout(this).apply {
            listOf("a", "b", " ", "⌫", "Enter").forEach { key ->
                addView(button(if (key == " ") "Space" else key) {
                    when (key) {
                        "⌫" -> currentInputConnection?.deleteSurroundingText(1, 0)
                        "Enter" -> {
                            val action = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
                            if (action == EditorInfo.IME_ACTION_NONE || action == EditorInfo.IME_ACTION_UNSPECIFIED) {
                                currentInputConnection?.commitText("\n", 1)
                            } else currentInputConnection?.performEditorAction(action)
                        }
                        else -> currentInputConnection?.commitText(key, 1)
                    }
                }, weighted())
            }
        }
        root.addView(keyRow)
        // Framework IME switch/back touch targets can extend above the navigation inset.
        root.addView(View(this), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)))
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            // The IME decor may consume bars before dispatching to this child.
            val original = ViewCompat.getRootWindowInsets(view) ?: insets
            val bars = original.getInsets(WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(bars.left, 0, bars.right, bars.bottom)
            insets
        }
        return root
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        loadSource()
    }

    private fun loadSource(reload: Boolean = false) {
        if (!::adHost.isInitialized) return
        if (reload) adHost.release()
        val source = KeyboardQaConfig.load(this)
        diagnostics.clear()
        adHost.layoutParams = adHost.layoutParams.apply { height = dp(source.heightDp) }
        adHost.renderer?.setAutomaticNavigationEnabled(true)
        adHost.bind(source.content, source.widthDp, source.heightDp)
        adHost.renderer?.apply {
            setAutomaticNavigationEnabled(true)
            setNavigationDiagnosticsListener { event ->
                diagnostics.add(event)
                if (diagnostics.size > 64) diagnostics.removeAt(0)
                status.text = "ads-android 1.1.6 · IME focus=${hasWindowFocus()}\n${event.event}: ${event.reason}"
            }
        }
        status.text = "ads-android 1.1.6 · IME window · ${source.label}"
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        if (::adHost.isInitialized) adHost.renderer?.setAutomaticNavigationEnabled(false)
        super.onFinishInputView(finishingInput)
    }

    override fun onWindowHidden() {
        if (::adHost.isInitialized) adHost.renderer?.setAutomaticNavigationEnabled(false)
        super.onWindowHidden()
    }

    override fun onEvaluateFullscreenMode() = false

    override fun onDestroy() {
        if (::adHost.isInitialized) adHost.release()
        if (active?.get() === this) active = null
        super.onDestroy()
    }

    private fun button(label: String, click: () -> Unit) = Button(this).apply {
        text = label; textSize = 12f; setOnClickListener { click() }
    }
    private fun weighted() = LinearLayout.LayoutParams(0, dp(48), 1f)
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        internal var active: WeakReference<DemoKeyboardService>? = null
    }
}
