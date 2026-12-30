package com.cliuwu.app.player

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MpvEngineInstrumentedTest {
    @Test
    fun libmpvInitializesOnDevice() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val caFile = File(MpvConfig.tlsCaFile(context.filesDir))
        caFile.delete()
        assertTrue(!caFile.exists())
        val engine = MpvPlayerEngine(context)
        try {
            assertNull(engine.state.value.errorMessage)
            assertTrue(engine.canRetry)
            assertTrue(caFile.isFile)
            assertTrue(caFile.length() > 100_000L)
        } finally {
            engine.release()
        }
    }

    @Test
    fun appliesCustomMpvConfigOnEngineInit() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = MpvCustomizationStore(context.filesDir)
        val confFile = File(MpvCustomization.configDir(context.filesDir), "mpv.conf")
        val previousBytes = if (confFile.isFile) confFile.readBytes() else null
        store.writeMpvConf("tls-verify=no\nspeed=1.25\n")
        val engine = MpvPlayerEngine(context)
        try {
            assertNull(engine.state.value.errorMessage)
            val speed = withTimeout(5_000) {
                engine.state.first { it.speed == 1.25 }.speed
            }
            assertEquals(1.25, speed, 0.001)
            assertEquals(true, engine.getPropertyForTest("tls-verify"))
            assertEquals("no", engine.getPropertyForTest("force-window"))
        } finally {
            engine.release()
            if (previousBytes != null) {
                confFile.writeBytes(previousBytes)
            } else {
                confFile.delete()
            }
        }
    }
}
