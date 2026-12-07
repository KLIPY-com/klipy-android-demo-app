package com.klipy.demoapp.qa.keyboard

import android.content.ComponentName
import android.content.Intent
import android.graphics.Rect
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.Settings
import android.view.InputDevice
import android.view.MotionEvent
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.webkit.WebView
import androidx.test.core.app.ActivityScenario
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Tests the shipped debug keyboard's real framework window, not a simulated focus flag. */
@RunWith(AndroidJUnit4::class)
class KeyboardQaImeIntegrationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val settings = linkedMapOf<String, String>()
    private var scenario: ActivityScenario<KeyboardQaActivity>? = null
    private lateinit var activity: KeyboardQaActivity
    private var preferences: Map<String, *> = emptyMap<String, Any>()
    private val context get() = instrumentation.targetContext

    @Before fun setUp() {
        listOf("default_input_method", "enabled_input_methods", "selected_input_method_subtype", "input_methods_subtype_history", "show_ime_with_hard_keyboard")
            .forEach { settings[it] = shell("settings get secure $it").trim() }
        writeSetting("show_ime_with_hard_keyboard", "1")
        preferences = context.getSharedPreferences("keyboard_qa", 0).all.toMap()
        KeyboardQaConfig.choose(context, KeyboardFixture.ANCHOR)
        KeyboardQaLaunches.attempts.clear()
        KeyboardQaLaunches.deliveries.set(0)
        val ime = ComponentName(context, DemoKeyboardService::class.java).flattenToShortString()
        assertTrue(shell("ime enable $ime").contains("enabled"))
        assertTrue(shell("ime set $ime").contains("selected"))
        assertEquals(ime, shell("settings get secure default_input_method").trim())
    }

    @After fun tearDown() {
        try {
            main { KeyboardQaLaunches.destination?.get()?.finish() }
            scenario?.close()
        } finally {
            settings["default_input_method"]?.takeUnless { it == "null" || it.isBlank() }
                ?.let {
                    require(it.matches(Regex("[A-Za-z0-9_.$/]+")))
                    shell("ime set $it")
                    if (it != ComponentName(context, DemoKeyboardService::class.java).flattenToShortString()) {
                        await { main { DemoKeyboardService.active?.get() == null } }
                    }
                }
            settings.forEach { (key, value) ->
                writeSetting(key, value.takeUnless { it == "null" })
            }
            // IMMS may write subtype history while the previous service is unbinding.
            // Restore after unbinding and require stable exact values before leaving the device.
            var stable = 0
            await(message = { "Keyboard settings did not settle to their original values" }) {
                val changed = settings.filter { (key, value) -> shell("settings get secure $key").trim() != value }
                changed.forEach { (key, value) -> writeSetting(key, value.takeUnless { it == "null" }) }
                stable = if (changed.isEmpty()) stable + 1 else 0
                stable >= 5
            }
            context.getSharedPreferences("keyboard_qa", 0).edit().clear().apply {
                preferences.forEach { (key, value) -> when (value) {
                    is String -> putString(key, value)
                    is Int -> putInt(key, value)
                    is Long -> putLong(key, value)
                    is Boolean -> putBoolean(key, value)
                    is Float -> putFloat(key, value)
                } }
            }.commit()
        }
    }

    @Test fun activityControlUsesTheSameRendererAndOpensTheLocalDestination() {
        launchEditor()
        val web = main { requireNotNull(activity.preview.renderer) }
        ready(web)
        await { main { web.hasWindowFocus() } }
        tap(web)
        assertDelivery("Activity", 1)
    }

    @Test fun realKeyboardAnchorOpensWithoutWindowFocusAndCanOpenAgainAfterReturn() {
        val web = showKeyboard()
        evaluate(web, "window.retainedFixture = 42")
        tap(web)
        assertDelivery("IME", 1)
        main { KeyboardQaLaunches.destination?.get()?.finish() }
        await { main { activity.hasWindowFocus() } }
        val after = showKeyboard()
        assertSame(web, after)
        assertEquals("42", evaluate(after, "window.retainedFixture"))
        tap(after)
        assertDelivery("IME", 2)
    }

    @Test fun realKeyboardNewWindowAnchorOpens() {
        KeyboardQaConfig.choose(context, KeyboardFixture.POPUP)
        val web = showKeyboard()
        assertEquals("\"_blank\"", evaluate(web, "document.querySelector('a').target"))
        tap(web)
        assertDelivery("IME", 1)
    }

    @Test fun realKeyboardJavaScriptCtaOpens() {
        KeyboardQaConfig.choose(context, KeyboardFixture.SCRIPT)
        val web = showKeyboard()
        assertEquals("true", evaluate(web, "!!document.querySelector('button')"))
        tap(web)
        assertDelivery("IME", 1)
    }

    @Test fun realKeyboardSrcdocAnchorOpens() {
        KeyboardQaConfig.choose(context, KeyboardFixture.FRAME)
        val web = showKeyboard()
        await { evaluate(web, "document.querySelector('iframe').contentDocument.readyState") == "\"complete\"" }
        tap(web)
        assertDelivery("IME", 1)
    }

    @Test fun realKeyboardScrollAndCancelledTouchesDoNotLaunch() {
        val web = showKeyboard()
        val rect = bounds(web)
        main { DemoKeyboardService.active!!.get()!!.touchActions.clear() }
        val start = SystemClock.uptimeMillis()
        inject(start, MotionEvent.ACTION_DOWN, rect.exactCenterX(), rect.exactCenterY())
        inject(start, MotionEvent.ACTION_MOVE, rect.exactCenterX() + 70, rect.exactCenterY())
        inject(start, MotionEvent.ACTION_UP, rect.exactCenterX() + 70, rect.exactCenterY())
        val cancelled = SystemClock.uptimeMillis()
        inject(cancelled, MotionEvent.ACTION_DOWN, rect.exactCenterX(), rect.exactCenterY())
        inject(cancelled, MotionEvent.ACTION_CANCEL, rect.exactCenterX(), rect.exactCenterY())
        SystemClock.sleep(350)
        assertTrue(KeyboardQaLaunches.attempts.isEmpty())
        assertEquals(0, KeyboardQaLaunches.deliveries.get())
        main { assertTrue(DemoKeyboardService.active!!.get()!!.touchActions.contains(MotionEvent.ACTION_CANCEL)) }
    }

    @Test fun changingEditorDuringAPressCannotReuseThePreviousKeyboardInteraction() {
        val web = showKeyboard()
        val rect = bounds(web)
        val down = SystemClock.uptimeMillis()
        inject(down, MotionEvent.ACTION_DOWN, rect.exactCenterX(), rect.exactCenterY())
        main {
            activity.editorTwo.requestFocus()
            activity.getSystemService(InputMethodManager::class.java).restartInput(activity.editorTwo)
        }
        await { main { DemoKeyboardService.active?.get()?.currentInputEditorInfo?.fieldId == activity.editorTwo.id } }
        inject(down, MotionEvent.ACTION_UP, rect.exactCenterX(), rect.exactCenterY())
        SystemClock.sleep(350)
        assertTrue(KeyboardQaLaunches.attempts.isEmpty())
    }

    @Test fun keyboardKeyEntersTextInTheVisibleEditor() {
        showKeyboard()
        val key = main { DemoKeyboardService.active!!.get()!!.keyRow.getChildAt(0) }
        val point = main { IntArray(2).also { key.getLocationOnScreen(it) } }
        val down = SystemClock.uptimeMillis()
        val x = point[0] + main { key.width } / 2f
        val y = point[1] + main { key.height } / 2f
        inject(down, MotionEvent.ACTION_DOWN, x, y)
        inject(down, MotionEvent.ACTION_UP, x, y)
        await { main { activity.editorOne.text.toString() == "a" } }
        assertTrue(KeyboardQaLaunches.attempts.isEmpty())
    }

    private fun showKeyboard(): WebView {
        if (scenario == null) launchEditor()
        var lastRequest = 0L
        await(message = { main {
            val service = DemoKeyboardService.active?.get()
            "Keyboard service=${service != null}, shown=${service?.isInputViewShown}, started=${service?.currentInputStarted}, " +
                "editor=${service?.currentInputEditorInfo?.fieldId}, expected=${activity.editorOne.id}, " +
                "activityFocus=${activity.hasWindowFocus()}"
        } }) { main {
            val service = DemoKeyboardService.active?.get()
            val ready = service?.isInputViewShown == true && service.currentInputStarted &&
                service.currentInputEditorInfo?.fieldId == activity.editorOne.id &&
                runCatching { service.adHost.renderer?.isShown == true }.getOrDefault(false)
            if (!ready && SystemClock.uptimeMillis() - lastRequest > 250) {
                activity.editorOne.requestFocus()
                activity.getSystemService(InputMethodManager::class.java)
                    .showSoftInput(activity.editorOne, InputMethodManager.SHOW_IMPLICIT)
                lastRequest = SystemClock.uptimeMillis()
            }
            ready
        } }
        val web = main {
            val service = requireNotNull(DemoKeyboardService.active?.get())
            requireNotNull(service.adHost.renderer).also {
                assertFalse(it.hasWindowFocus())
                assertSame(service.window.window!!.decorView, it.rootView)
                assertTrue(service.window.window!!.attributes.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE != 0)
            }
        }
        ready(web)
        await(message = { "Focused test editor was covered by the IME" }) { main {
            val editor = IntArray(2).also { activity.editorOne.getLocationOnScreen(it) }
            val imeTop = (web.parent.parent as android.view.View).let { parent ->
                IntArray(2).also { parent.getLocationOnScreen(it) }[1]
            }
            editor[1] >= 0 && editor[1] + activity.editorOne.height <= imeTop
        } }
        main {
            val service = requireNotNull(DemoKeyboardService.active?.get())
            val decor = requireNotNull(service.window.window).decorView
            val bottomInset = requireNotNull(ViewCompat.getRootWindowInsets(service.keyRow))
                .getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            val keys = IntArray(2).also { service.keyRow.getLocationOnScreen(it) }
            val screen = IntArray(2).also { decor.getLocationOnScreen(it) }
            assertTrue("Test keys overlap the system navigation area",
                keys[1] + service.keyRow.height <= screen[1] + decor.height - bottomInset)
        }
        return web
    }

    private fun launchEditor() {
        scenario = ActivityScenario.launch(KeyboardQaActivity::class.java)
        scenario!!.onActivity { activity = it }
    }

    private fun ready(web: WebView) {
        var previous: Rect? = null
        var stable = 0
        await {
            if (!main { web.isShown && web.width > 0 && web.height > 0 }) return@await false
            val rect = bounds(web)
            stable = if (rect == previous) stable + 1 else 0
            previous = rect
            // Wait for the framework IME/resize animation to settle before selecting a screen point.
            evaluate(web, "document.readyState") == "\"complete\"" && !rect.isEmpty && stable >= 4
        }
    }

    private fun assertDelivery(origin: String, count: Int) {
        await(message = { main {
            "Expected $count $origin deliveries, got ${KeyboardQaLaunches.deliveries.get()}; " +
                "touches=${DemoKeyboardService.active?.get()?.touchActions}; " +
                "diagnostics=${DemoKeyboardService.active?.get()?.diagnostics}"
        } }) { KeyboardQaLaunches.deliveries.get() == count }
        assertEquals(count, KeyboardQaLaunches.attempts.size)
        val attempt = KeyboardQaLaunches.attempts.last()
        assertEquals(origin, attempt.origin)
        assertEquals(Intent.ACTION_VIEW, attempt.intent.action)
        assertEquals(FIXTURE_DESTINATION, attempt.intent.dataString)
        assertTrue(attempt.intent.hasCategory(Intent.CATEGORY_BROWSABLE))
        assertTrue(attempt.intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        assertNull(attempt.intent.component)
    }

    private fun bounds(web: WebView) = main {
        // Global-visible rectangles are relative to the window root; an IME root is offset on screen.
        Rect().also {
            assertTrue(web.getLocalVisibleRect(it))
            val screen = IntArray(2)
            web.getLocationOnScreen(screen)
            it.offset(screen[0], screen[1])
        }
    }
    private fun tap(web: WebView) {
        val rect = bounds(web)
        val time = SystemClock.uptimeMillis()
        inject(time, MotionEvent.ACTION_DOWN, rect.exactCenterX(), rect.exactCenterY())
        SystemClock.sleep(80)
        inject(time, MotionEvent.ACTION_UP, rect.exactCenterX(), rect.exactCenterY())
    }
    private fun inject(down: Long, action: Int, x: Float, y: Float) {
        val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, y, 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        assertTrue(instrumentation.uiAutomation.injectInputEvent(event, true))
        event.recycle()
    }
    private fun evaluate(web: WebView, script: String): String? {
        val latch = CountDownLatch(1)
        var result: String? = null
        main { web.evaluateJavascript(script) { result = it; latch.countDown() } }
        assertTrue(latch.await(2, TimeUnit.SECONDS))
        return result
    }
    private fun <T> main(block: () -> T): T {
        var value: T? = null
        instrumentation.runOnMainSync { value = block() }
        @Suppress("UNCHECKED_CAST") return value as T
    }
    private fun await(message: () -> String = { "Keyboard QA host did not reach expected state" }, condition: () -> Boolean) {
        val until = SystemClock.uptimeMillis() + 12_000
        while (!condition()) {
            check(SystemClock.uptimeMillis() < until) { message() }
            SystemClock.sleep(50)
        }
    }
    private fun shell(command: String): String = ParcelFileDescriptor.AutoCloseInputStream(
        instrumentation.uiAutomation.executeShellCommand(command)).bufferedReader().use { it.readText() }
    private fun writeSetting(key: String, value: String?) {
        instrumentation.uiAutomation.adoptShellPermissionIdentity("android.permission.WRITE_SECURE_SETTINGS")
        try {
            check(Settings.Secure.putString(context.contentResolver, key, value))
        } finally {
            instrumentation.uiAutomation.dropShellPermissionIdentity()
        }
    }
}
