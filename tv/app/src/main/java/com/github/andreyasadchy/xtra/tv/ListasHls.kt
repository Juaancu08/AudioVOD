package com.github.andreyasadchy.xtra.tv

import org.json.JSONObject
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max

/**
 * Las listas HLS del audio de AudioVOD y la regla de los huecos, sin nada de Android: así se prueban en el PC
 * (`app/src/test`, dentro de `tools/check.ps1`). Las usan la tele (`Reproductor.kt`) y el móvil (`AvodMovil`).
 */
object ListasHls {

    /** Antes de un hueco se cambia al audio de Twitch con este margen: el audio decodificado va por delante de la imagen. */
    const val ANTES_DEL_HUECO = 3.0

    /** Al acabar un hueco se espera esto antes de volver a la grabación. */
    const val DESPUES_DEL_HUECO = 0.5

    /** Lee el `info.json` de una grabación. */
    fun leerInfo(json: String): InfoGrabacion {
        val j = JSONObject(json)
        val t = j.getJSONArray("trozos")
        return InfoGrabacion(
            ancla = if (j.isNull("ancla")) Double.NaN else j.optDouble("ancla", Double.NaN),
            dt = j.optDouble("dt", 1024.0 / 48000.0),
            trozos = (0 until t.length()).map { i ->
                val x = t.getJSONArray(i)
                Trozo(x.getString(0), x.getDouble(1), x.getInt(2))
            },
        )
    }

    /**
     * Construye una lista HLS con los trozos de la grabación colocados en el tiempo del VOD
     * (tiempo del VOD = marca del trozo − ancla). [base] es la dirección de la carpeta de la grabación, acabada en «/».
     * Donde falta grabación pone un segmento `#EXT-X-GAP` y lo apunta en [ListaAudio.huecos].
     * Devuelve null si la grabación no se puede sincronizar.
     */
    fun audio(base: String, info: InfoGrabacion, duracionVideo: Double): ListaAudio? {
        if (info.ancla.isNaN() || info.trozos.isEmpty()) return null
        val cuerpo = StringBuilder()
        val huecos = mutableListOf<Tramo>()
        val marcas = HashMap<String, Double>()
        var cursor = 0.0
        var maxDur = 1.0
        var alguno = false
        for (t in info.trozos) {
            val ini = t.marca - info.ancla
            val dur = t.tramas * info.dt
            if (dur <= 0 || ini < cursor - 0.05) continue // anterior al inicio del VOD o solapado
            val hueco = ini - cursor
            if (hueco > 0.02) {
                cuerpo.append("#EXT-X-GAP\n#EXTINF:").append(seg(hueco)).append(",\n").append(base).append(t.nombre).append('\n')
                huecos.add(Tramo(cursor, ini))
                maxDur = max(maxDur, hueco)
                cursor += hueco
            }
            cuerpo.append("#EXTINF:").append(seg(dur)).append(",\n").append(base).append(t.nombre).append('\n')
            marcas[t.nombre] = t.marca
            maxDur = max(maxDur, dur)
            cursor += dur
            alguno = true
        }
        if (!alguno) return null
        if (duracionVideo - cursor > 5) huecos.add(Tramo(cursor, Double.MAX_VALUE))
        val lista = buildString {
            append("#EXTM3U\n#EXT-X-VERSION:8\n#EXT-X-TARGETDURATION:").append(ceil(maxDur).toInt()).append('\n')
            append("#EXT-X-MEDIA-SEQUENCE:0\n#EXT-X-PLAYLIST-TYPE:VOD\n#EXT-X-INDEPENDENT-SEGMENTS\n")
            append(cuerpo)
            append("#EXT-X-ENDLIST\n")
        }
        return ListaAudio(lista, huecos, marcas)
    }

    /** Si en el segundo [s] del VOD debe sonar Twitch porque la grabación tiene ahí un hueco (con sus márgenes). */
    fun enHueco(huecos: List<Tramo>, s: Double): Boolean =
        huecos.any { s >= it.inicio - ANTES_DEL_HUECO && s < it.fin + DESPUES_DEL_HUECO }

    /**
     * Devuelve la lista maestra de Twitch con nuestra grabación declarada como su pista de audio
     * (y sin la variante de solo audio). Así el reproductor trata vídeo y audio como un único contenido.
     * Null si la lista no tiene el formato esperado.
     */
    fun maestraConAudio(maestra: String, uriAudio: String, conSoloAudio: Boolean = false): String? {
        val salida = StringBuilder()
        var variantes = 0
        var saltar = false
        for (linea in maestra.lineSequence()) {
            val l = linea.trim()
            when {
                l.startsWith("#EXTM3U") -> {
                    salida.appendLine(l)
                    salida.append("#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"avod\",NAME=\"Reswitch\",DEFAULT=YES,AUTOSELECT=YES,CHANNELS=\"2\",URI=\"")
                        .append(uriAudio).appendLine("\"")
                }
                l.startsWith("#EXT-X-MEDIA:") && l.contains("TYPE=AUDIO") -> return null // Twitch ya declara pistas de audio: no tocamos
                l.startsWith("#EXT-X-STREAM-INF:") -> {
                    if (!l.contains("RESOLUTION=") || l.contains("AUDIO=")) {
                        saltar = true // variante de solo audio
                    } else {
                        salida.append(l).appendLine(",AUDIO=\"avod\"")
                        variantes++
                    }
                }
                l.isEmpty() -> {}
                l.startsWith("#") -> salida.appendLine(l)
                else -> {
                    if (!saltar) salida.appendLine(l)
                    saltar = false
                }
            }
        }
        if (conSoloAudio && variantes > 0) {
            // Variante de solo audio apuntando a la grabación, para el modo «solo audio» del reproductor del móvil.
            salida.appendLine("#EXT-X-STREAM-INF:BANDWIDTH=160000,CODECS=\"mp4a.40.2\",STABLE-VARIANT-ID=\"audio_only\",IVS-NAME=\"Audio Only\"")
            salida.appendLine(uriAudio)
        }
        return if (variantes > 0) salida.toString() else null
    }

    /** La dirección de la variante de solo audio de una lista maestra de Twitch (la que no tiene imagen), o null. */
    fun soloAudio(maestra: String): String? {
        var esAudio = false
        for (linea in maestra.lineSequence()) {
            val l = linea.trim()
            when {
                l.startsWith("#EXT-X-STREAM-INF:") -> esAudio = !l.contains("RESOLUTION=")
                l.isEmpty() || l.startsWith("#") -> {}
                else -> if (esAudio) return l else esAudio = false
            }
        }
        return null
    }

    private fun seg(x: Double) = String.format(Locale.US, "%.6f", x)
}
