package com.github.andreyasadchy.xtra.tv

import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Lo que es de este aparato no sale de él (R17): ni a la copia de seguridad de Google ni al pasar los datos a otro móvil.
 * El permiso del servidor (`Puerta`, en `audiovod_puerta.xml`) con su `id`: restaurado en un móvil nuevo con el viejo en
 * uso, los dos se echarían el uno al otro en cada petición. La sesión de Twitch (`prefs2.xml`, como en Xtra) y la
 * instalación a medias de una versión nueva (`reswitch_actualizacion.xml`).
 */
class CopiaSeguridadTest {

    private val deEsteAparato = listOf(Puerta.PREFERENCIAS + ".xml", "prefs2.xml", "reswitch_actualizacion.xml")

    private fun xml(nombre: String) =
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/xml/$nombre")).documentElement

    private fun excluidos(apartado: Element): Set<String> {
        val lista = apartado.getElementsByTagName("exclude")
        return (0 until lista.length).map { lista.item(it) as Element }
            .filter { it.getAttribute("domain") == "sharedpref" }
            .map { it.getAttribute("path") }.toSet()
    }

    private fun comprobar(donde: String, apartado: Element?) {
        assertTrue("falta el apartado $donde", apartado != null)
        val fuera = excluidos(apartado!!)
        for (f in deEsteAparato) assertTrue("$f entra en $donde", f in fuera)
    }

    @Test
    fun copiaDeAndroidViejo_sinLoDelAparato() = comprobar("backup_rules", xml("backup_rules.xml"))

    @Test
    fun copiaEnLaNube_sinLoDelAparato() =
        comprobar("cloud-backup", xml("data_extraction_rules.xml").getElementsByTagName("cloud-backup").item(0) as Element?)

    @Test
    fun pasoAOtroMovil_sinLoDelAparato() =
        comprobar("device-transfer", xml("data_extraction_rules.xml").getElementsByTagName("device-transfer").item(0) as Element?)

    /**
     * R29: «Guardar una copia» (la de Ajustes) lleva las preferencias de Xtra y la base; «Audio de mi servidor» es un
     * ajuste tuyo, así que va en las de Xtra y no en `audiovod_tv` (si no, al recuperar la copia salía encendido).
     */
    @Test
    fun laCopiaAManoLlevaAudioDeMiServidor() {
        val datos = File("src/main/java/com/github/andreyasadchy/xtra/tv/Datos.kt").readText()
        val i = datos.indexOf("var servidorActivo: Boolean")
        assertTrue(i >= 0)
        val cuerpo = datos.substring(i, i + 300)
        assertTrue("«Audio de mi servidor» no está en las preferencias de Xtra", cuerpo.contains("ajustesXtra.getBoolean"))
    }
}
