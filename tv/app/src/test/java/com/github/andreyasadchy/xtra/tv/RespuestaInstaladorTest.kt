package com.github.andreyasadchy.xtra.tv

import android.content.pm.PackageInstaller
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Qué hace la app con cada respuesta de Android a una instalación (R12). Cualquier respuesta que no sea «hay que
 * preguntar» ni «instalada» es un fallo, y un fallo tiene que soltar el actualizador: antes se quedaba en «instalando»
 * hasta que se cerraba la app, y en la tele eso son días sin «Actualizar» y con «se instala al salir» en la cabecera.
 */
class RespuestaInstaladorTest {

    @Test
    fun pideConfirmar_sePregunta() {
        assertEquals(TrasInstalar.PREGUNTAR, ActualizacionSola.trasInstalar(PackageInstaller.STATUS_PENDING_USER_ACTION))
    }

    @Test
    fun instalada_nadaQueHacer() {
        assertEquals(TrasInstalar.ACABADA, ActualizacionSola.trasInstalar(PackageInstaller.STATUS_SUCCESS))
    }

    @Test
    fun cadaFallo_sueltaElActualizador() {
        val fallos = listOf(
            PackageInstaller.STATUS_FAILURE,
            PackageInstaller.STATUS_FAILURE_ABORTED, // el usuario cancela la pregunta de Android
            PackageInstaller.STATUS_FAILURE_BLOCKED,
            PackageInstaller.STATUS_FAILURE_CONFLICT,
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE,
            PackageInstaller.STATUS_FAILURE_INVALID, // descarga corrupta
            PackageInstaller.STATUS_FAILURE_STORAGE, // sin espacio
            12345, // una que Android añada mañana
        )
        for (f in fallos) assertEquals("estado $f", TrasInstalar.FALLIDA, ActualizacionSola.trasInstalar(f))
    }
}
