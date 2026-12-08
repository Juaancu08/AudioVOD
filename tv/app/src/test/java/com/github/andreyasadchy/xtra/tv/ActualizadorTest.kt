package com.github.andreyasadchy.xtra.tv

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Qué APK toma la app de una release de GitHub: solo el de Reswitch. El `AudioVOD-tv.apk` de las releases viejas es
 * de otra app (otro paquete y otra firma) y no se puede instalar encima.
 */
class ActualizadorTest {

    private fun release(etiqueta: String, vararg apks: String): JSONObject {
        val activos = apks.joinToString(",") { nombre ->
            """{"name": "$nombre", "size": 1234, "content_type": "application/vnd.android.package-archive",
               "browser_download_url": "https://github.com/descargas/$nombre"}"""
        }
        return JSONObject("""{"tag_name": "$etiqueta", "body": "Notas", "assets": [
            {"name": "AudioVOD-extension.zip", "size": 10, "content_type": "application/zip",
             "browser_download_url": "https://github.com/descargas/AudioVOD-extension.zip"}, $activos]}""")
    }

    @Test
    fun tomaElApkDeReswitch() {
        val v = Actualizador.version(release("v0.3.1", "Reswitch.apk"))!!
        assertEquals("0.3.1", v.numero)
        assertEquals("https://github.com/descargas/Reswitch.apk", v.urlApk)
        assertEquals(1234L, v.tamano)
        assertEquals("Notas", v.notas)
    }

    @Test
    fun noTomaElApkDeLaAppVieja() {
        assertNull(Actualizador.version(release("v0.2.3", "AudioVOD-tv.apk")))
    }

    @Test
    fun conLosDosApks_tomaElDeReswitch() {
        val v = Actualizador.version(release("v0.3.0", "AudioVOD-tv.apk", "Reswitch.apk"))!!
        assertEquals("https://github.com/descargas/Reswitch.apk", v.urlApk)
    }

    @Test
    fun sinActivos_nada() {
        assertNull(Actualizador.version(JSONObject("""{"tag_name": "v0.3.0"}""")))
    }
}
