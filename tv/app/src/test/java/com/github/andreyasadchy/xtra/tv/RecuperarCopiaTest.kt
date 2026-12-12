package com.github.andreyasadchy.xtra.tv

import com.github.andreyasadchy.xtra.tv.RecuperarCopia.Archivo
import com.github.andreyasadchy.xtra.tv.RecuperarCopia.Plan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Recuperar una copia de seguridad (R14): qué archivo es cuál se mira por dentro, no por el nombre (hay proveedores
 * cuyas direcciones no acaban en «.xml»); se recuperan los dos o ninguno, en cualquier orden en que se elijan.
 */
class RecuperarCopiaTest {

    private val ajustes = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n</map>\n".toByteArray()
    private val base = "SQLite format 3\u0000resto".toByteArray()
    private val otro = "%PDF-1.4".toByteArray()

    @Test
    fun losDos_enCualquierOrden() {
        val a = Archivo("content://x/msf:1", "com.mvrex.reswitch_preferences.xml", ajustes)
        val b = Archivo("content://x/msf:2", "database", base)
        assertEquals(Plan.Recuperar(ajustes = a.uri, base = b.uri), RecuperarCopia.plan(listOf(a, b)))
        assertEquals(Plan.Recuperar(ajustes = a.uri, base = b.uri), RecuperarCopia.plan(listOf(b, a)))
    }

    @Test
    fun noMiraElNombre() {
        // El nombre puede no decir nada (o estar cambiado): manda lo que hay dentro.
        val a = Archivo("content://x/msf:1", null, ajustes)
        val b = Archivo("content://x/msf:2", "copia.xml", base)
        assertEquals(Plan.Recuperar(ajustes = a.uri, base = b.uri), RecuperarCopia.plan(listOf(b, a)))
    }

    @Test
    fun soloUno_noRecuperaNada() {
        assertTrue(RecuperarCopia.plan(listOf(Archivo("a", "p.xml", ajustes))) is Plan.No)
        assertTrue(RecuperarCopia.plan(listOf(Archivo("b", "database", base))) is Plan.No)
    }

    @Test
    fun dosDelMismoTipo_oUnoQueNoEsDeLaCopia_noRecuperaNada() {
        assertTrue(RecuperarCopia.plan(listOf(Archivo("a", "1.xml", ajustes), Archivo("b", "2.xml", ajustes))) is Plan.No)
        assertTrue(RecuperarCopia.plan(listOf(Archivo("a", "p.xml", ajustes), Archivo("b", "foto.pdf", otro))) is Plan.No)
        val tres = listOf(Archivo("a", "p.xml", ajustes), Archivo("b", "database", base), Archivo("c", "foto.pdf", otro))
        val plan = RecuperarCopia.plan(tres)
        assertTrue(plan is Plan.No && "foto.pdf" in plan.motivo)
    }

    @Test
    fun reconoceCadaArchivo() {
        assertTrue(RecuperarCopia.esAjustes(ajustes))
        assertTrue(RecuperarCopia.esAjustes("﻿  <?xml version='1.0'?><map />".toByteArray()))
        assertFalse(RecuperarCopia.esAjustes("<?xml version='1.0'?><html></html>".toByteArray()))
        assertFalse(RecuperarCopia.esAjustes(base))
        assertTrue(RecuperarCopia.esBase(base))
        assertFalse(RecuperarCopia.esBase(ajustes))
        assertFalse(RecuperarCopia.esBase(ByteArray(0)))
    }

    @Test
    fun avisosDeDirectos_comoLosDejaLaCopia() {
        val con = "<map><boolean name=\"live_notifications_enabled\" value=\"true\" /></map>"
        val sin = "<map><boolean name=\"live_notifications_enabled\" value=\"false\" /></map>"
        assertTrue(RecuperarCopia.avisosEncendidos(con))
        assertFalse(RecuperarCopia.avisosEncendidos(sin))
        assertFalse(RecuperarCopia.avisosEncendidos("<map />"))
    }
}
