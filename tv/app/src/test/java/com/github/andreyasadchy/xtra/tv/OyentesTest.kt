package com.github.andreyasadchy.xtra.tv

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * R25 (M3): un oyente puesto en el `ViewTreeObserver` va a la ventana de la actividad y vive con ella: lo nuestro que lo
 * pone, lo quita también (si no, cada chat cerrado se queda en memoria y se ejecuta en cada fotograma).
 */
class OyentesTest {

    @Test
    fun cadaOyenteDeDibujoSeQuita() {
        val nuestros = File("src/main/java/com/github/andreyasadchy/xtra/tv").listFiles()!!.filter { it.name.endsWith(".kt") }
        for (f in nuestros) {
            val codigo = f.readText()
            for (tipo in listOf("PreDraw", "GlobalLayout", "Draw", "ScrollChanged")) {
                if (codigo.contains("addOn${tipo}Listener")) {
                    assertTrue("${f.name} pone un oyente de $tipo y no lo quita", codigo.contains("removeOn${tipo}Listener"))
                }
            }
        }
    }
}
