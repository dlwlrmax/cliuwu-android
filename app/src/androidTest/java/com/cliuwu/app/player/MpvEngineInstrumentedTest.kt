package com.cliuwu.app.player

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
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
}
