package com.bisel.nucleo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PilasTest {
    private val texto = """
        RootTask id=41 bounds=[0,0][1920,1080] displayId=0 userId=0
         configuration={1.0 ?mcc?mnc [es_ES] ldltr sw411dp w731dp h411dp}
          taskId=41: dev.eden.eden_nightly/org.yuzu.yuzu_emu.ui.main.MainActivity bounds=[0,0][1920,1080] userId=0 visible=true topActivity=ComponentInfo{dev.eden.eden_nightly/org.yuzu.yuzu_emu.activities.EmulationActivity}

        RootTask id=1 bounds=[0,0][1920,1080] displayId=0 userId=0
          taskId=30: com.bisel.launcher/com.bisel.launcher.PrincipalActivity bounds=[0,0][1920,1080] userId=0 visible=false topActivity=ComponentInfo{com.bisel.launcher/com.bisel.launcher.PrincipalActivity}

        RootTask id=31 bounds=[0,0][1240,1080] displayId=4 userId=0
          taskId=31: com.bisel.launcher/com.bisel.launcher.SecundariaActivity bounds=[0,0][1240,1080] userId=0 visible=true
    """.trimIndent()

    @Test fun loQueSeVeEnCadaPantalla() {
        assertEquals("dev.eden.eden_nightly", Pilas.delante(texto, 0))
        assertEquals("com.bisel.launcher", Pilas.delante(texto, 4))
        assertNull(Pilas.delante(texto, 2))
        assertNull(Pilas.delante("", 0))
        assertNull(Pilas.delante(texto.replace("visible=true", "visible=false"), 0))
    }
}
