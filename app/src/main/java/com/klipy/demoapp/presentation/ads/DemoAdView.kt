package com.klipy.demoapp.presentation.ads

import android.content.Context
import android.graphics.Color
import android.widget.FrameLayout
import co.kikliko.android.ads_sdk.GIFWebView
import co.kikliko.android.ads_sdk.KlipyContent

/** Retains the creative document and enables the renderer's automatic click compatibility. */
internal class DemoAdView(context: Context) : FrameLayout(context) {
    internal var renderer: GIFWebView? = null
        private set
    private var source: String? = null

    fun bind(content: String?, widthDp: Int, heightDp: Int) {
        val value = content.orEmpty()
        val web = renderer ?: GIFWebView(context).also {
            it.setBackgroundColor(Color.TRANSPARENT)
            it.setAutomaticNavigationEnabled(true)
            renderer = it
            addView(it, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        }
        if (source != value) {
            source = value
            web.loadContent(KlipyContent(value.trimStart().startsWith("<"), value,
                widthDp.coerceAtLeast(1), heightDp.coerceAtLeast(1)))
        }
        val params = web.layoutParams
        if (params.width != LayoutParams.MATCH_PARENT || params.height != LayoutParams.MATCH_PARENT) {
            web.layoutParams = params.apply {
                width = LayoutParams.MATCH_PARENT
                height = LayoutParams.MATCH_PARENT
            }
        }
    }

    fun release() {
        val old = renderer
        renderer = null
        source = null
        if (old != null) {
            old.setAutomaticNavigationEnabled(false)
            old.setNavigationDiagnosticsListener(null)
            removeView(old)
            old.destroy()
        }
    }
}
