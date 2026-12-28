package com.example

import android.content.Context
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import com.example.browser.LinkPreviewTarget
import com.example.browser.WebErrorState
import com.example.browser.WebViewCallbacks
import com.example.browser.WebViewManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WebViewManagerTest {

    private class RecordingCallbacks : WebViewCallbacks {
        val recreatedTabs = mutableListOf<String>()
        override fun onPageStarted(tabId: String, url: String) = Unit
        override fun onPageFinished(
            tabId: String,
            url: String,
            title: String,
            canGoBack: Boolean,
            canGoForward: Boolean,
        ) = Unit
        override fun onProgressChanged(tabId: String, progress: Int) = Unit
        override fun onTitleChanged(tabId: String, title: String) = Unit
        override fun onHistoryUpdated(
            tabId: String,
            url: String?,
            canGoBack: Boolean,
            canGoForward: Boolean,
        ) = Unit
        override fun onScrollChanged(tabId: String, scrollY: Int, deltaY: Int) = Unit
        override fun onPageError(tabId: String, error: WebErrorState) = Unit
        override fun onLongPressPreview(tabId: String, target: LinkPreviewTarget) = Unit
        override fun onWebViewRecreatedOrDestroyed(tabId: String) {
            recreatedTabs.add(tabId)
        }
    }

    @Test
    fun `attachToContainer enforces single parent ownership when switching containers`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = WebViewManager(context, RecordingCallbacks())
        val containerA = FrameLayout(context)
        val containerB = FrameLayout(context)

        val wv = manager.getOrCreate("tab-1")
        manager.attachToContainer(containerA, wv)
        assertEquals(1, containerA.childCount)
        assertSame(containerA, wv.parent)

        // Switching the same WebView to containerB must detach from containerA cleanly.
        manager.attachToContainer(containerB, wv)
        assertEquals(0, containerA.childCount)
        assertEquals(1, containerB.childCount)
        assertSame(containerB, wv.parent)

        manager.destroyAll()
    }

    @Test
    fun `destroyTab removes view and recreating yields a fresh instance`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val callbacks = RecordingCallbacks()
        val manager = WebViewManager(context, callbacks)

        val first = manager.getOrCreate("tab-1")
        assertSame(first, manager.getExisting("tab-1"))

        manager.destroyTab("tab-1")
        assertNull(manager.getExisting("tab-1"))
        assertTrue(callbacks.recreatedTabs.contains("tab-1"))

        val second = manager.getOrCreate("tab-1")
        assertNotNull(second)
        assertNotSame(first, second)

        manager.destroyAll()
    }

    @Test
    fun `lru pool evicts oldest tab past max capacity`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = WebViewManager(context, RecordingCallbacks())
        val total = WebViewManager.MAX_ACTIVE_WEBVIEWS + 1

        for (i in 1..total) {
            manager.getOrCreate("tab-$i")
        }

        // Oldest tab should be evicted once capacity + 1 is created.
        assertNull(manager.getExisting("tab-1"))
        assertNotNull(manager.getExisting("tab-$total"))

        manager.destroyAll()
    }

    @Test
    fun `getOrCreate enforces main thread requirement`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = WebViewManager(context, RecordingCallbacks())
        val caught = AtomicReference<Throwable?>()

        val worker = Thread {
            try {
                manager.getOrCreate("bg-tab")
            } catch (t: Throwable) {
                caught.set(t)
            }
        }
        worker.start()
        worker.join()

        assertTrue(caught.get() is IllegalStateException)
        manager.destroyAll()
    }
}
