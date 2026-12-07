package com.klipy.demoapp.qa.keyboard

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.klipy.demoapp.presentation.ads.RecentAdCreative
import java.net.URI
import java.lang.ref.WeakReference
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

internal const val FIXTURE_DESTINATION = "https://example.invalid/klipy-keyboard-fixture"

internal enum class KeyboardFixture(val title: String) {
    ANCHOR("HTTPS anchor"), POPUP("New-window anchor"), SCRIPT("JavaScript CTA"),
    FRAME("Iframe anchor"), INERT("No-action area"), BROWSER("Open klipy.com");

    fun source(): KeyboardSource {
        val destination = if (this == BROWSER) "https://klipy.com/" else FIXTURE_DESTINATION
        val link = "<a id='cta' href='$destination'>Tap to open $title</a>"
        val body = when (this) {
            POPUP -> link.replace("id='cta'", "id='cta' target='_blank'")
            SCRIPT -> "<button id='cta' onclick=\"window.open('$destination');\">Tap JavaScript CTA</button>"
            FRAME -> "<iframe srcdoc=\"${document(link).replace("&", "&amp;").replace("\"", "&quot;")}\"></iframe>"
            INERT -> "<div id='cta'>Swipe or tap: nothing should open</div>"
            else -> link
        }
        return KeyboardSource(title, document(body), 300, 120)
    }
}

private fun document(body: String) = """
    <!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
    <style>html,body{margin:0;width:100%;height:100%;overflow:hidden}#cta{display:flex;
    align-items:center;justify-content:center;width:100%;height:100%;box-sizing:border-box;
    font:600 16px sans-serif;background:#ffdf36;color:#181818;text-decoration:none;border:0}
    iframe{width:100%;height:100%;border:0}</style></head><body>$body</body></html>
""".trimIndent()

internal data class KeyboardSource(val label: String, val content: String, val widthDp: Int, val heightDp: Int)

internal object KeyboardQaConfig {
    fun load(context: Context): KeyboardSource {
        val prefs = context.getSharedPreferences("keyboard_qa", Context.MODE_PRIVATE)
        if (prefs.getString("mode", null) == "LIVE") {
            fromUrl(prefs.getString("url", "").orEmpty(), prefs.getInt("width", 300), prefs.getInt("height", 120))
                ?.let { return it }
        }
        return KeyboardFixture.entries.firstOrNull { it.name == prefs.getString("mode", null) }
            .let { it ?: KeyboardFixture.ANCHOR }.source()
    }

    fun choose(context: Context, fixture: KeyboardFixture) {
        context.getSharedPreferences("keyboard_qa", Context.MODE_PRIVATE).edit()
            .clear().putString("mode", fixture.name).apply()
    }

    fun chooseUrl(context: Context, url: String, width: Int = 300, height: Int = 120): Boolean {
        val source = fromUrl(url.trim(), width, height) ?: return false
        context.getSharedPreferences("keyboard_qa", Context.MODE_PRIVATE).edit().clear()
            .putString("mode", "LIVE").putString("url", source.content)
            .putInt("width", source.widthDp).putInt("height", source.heightDp).apply()
        return true
    }

    fun chooseRecent(context: Context): Boolean {
        val recent = RecentAdCreative.current ?: return false
        return chooseUrl(context, recent.content, recent.widthDp, recent.heightDp)
    }

    private fun fromUrl(url: String, width: Int, height: Int): KeyboardSource? {
        if (url.length !in 1..8192) return null
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", true) || uri.host.isNullOrBlank() || uri.userInfo != null) return null
        return KeyboardSource("Creative from ${uri.host}", url, width.coerceIn(50, 1000), height.coerceIn(50, 180))
    }
}

internal object KeyboardQaLaunches {
    data class Attempt(val origin: String, val intent: Intent)
    val attempts = CopyOnWriteArrayList<Attempt>()
    val deliveries = AtomicInteger()
    var destination: WeakReference<KeyboardQaDestinationActivity>? = null
}

/** Only the fixed offline fixture is rerouted; live destinations use the SDK's original intent. */
internal fun fixtureContext(base: Context, origin: String): Context = object : ContextWrapper(base) {
    override fun startActivity(intent: Intent) {
        if (intent.action == Intent.ACTION_VIEW && intent.dataString == FIXTURE_DESTINATION &&
            intent.hasCategory(Intent.CATEGORY_BROWSABLE)) {
            KeyboardQaLaunches.attempts.add(KeyboardQaLaunches.Attempt(origin, Intent(intent)))
            super.startActivity(Intent(base, KeyboardQaDestinationActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } else {
            super.startActivity(intent)
        }
    }
}

class KeyboardQaDestinationActivity : ComponentActivity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        KeyboardQaLaunches.destination = WeakReference(this)
        val count = KeyboardQaLaunches.deliveries.incrementAndGet()
        setContentView(TextView(this).apply {
            text = "Local test destination opened ($count).\nPress Back to test another fresh tap."
            textSize = 22f
            val padding = (16 * resources.displayMetrics.density).toInt()
            ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
                val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
                view.setPadding(safe.left + padding, safe.top + padding,
                    safe.right + padding, safe.bottom + padding)
                insets
            }
        })
    }

    override fun onDestroy() {
        if (KeyboardQaLaunches.destination?.get() === this) KeyboardQaLaunches.destination = null
        super.onDestroy()
    }
}
