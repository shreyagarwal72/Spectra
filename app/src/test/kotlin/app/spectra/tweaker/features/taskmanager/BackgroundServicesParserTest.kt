// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.taskmanager

import org.junit.Assert.assertEquals
import org.junit.Test

class BackgroundServicesParserTest {
    @Test fun readsRunningServicesAndSkipsStoppedOnes() {
        val dump = """
          * ServiceRecord{1a2b u0 com.a.app/.sync.SyncService c:com.other}
            app=ProcessRecord{3c4d 123:com.a.app/u0a1}
            isForeground=true foregroundId=1
            * Client AppBindRecord{5e ProcessRecord{6f 9:x/u0a2}}
              app=null
          * ServiceRecord{7a u0 com.b.app/com.b.app.Idle}
            app=null
        """.trimIndent()

        assertEquals(
            mapOf("com.a.app" to listOf(BackgroundService("SyncService", true))),
            BackgroundServicesParser.parse(dump),
        )
    }
}
