package com.github.andreyasadchy.xtra.tv

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import java.io.IOException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * Fuente de datos del reproductor que hace dos cosas para que el audio del servidor comparta reloj con el vídeo:
 *
 * 1. Sirve desde memoria las listas «avod://…» (la lista maestra de Twitch con nuestra pista de audio añadida,
 *    y la lista de trozos de la grabación).
 * 2. A cada trozo .aac del servidor le antepone la etiqueta ID3 estándar de HLS con su marca de tiempo original.
 *    Con ella el reproductor coloca el audio con el mismo ajuste de tiempos que usa para el vídeo de Twitch,
 *    así que la sincronía no depende de dónde se empiece a reproducir ni de los saltos.
 *
 * Además, todo lo que pide al servidor (lo que empieza por `prefijoServidor`) lleva el permiso de este aparato
 * (`Puerta`); si ya no vale (401), se vuelve a entrar una vez y se repite. También sin marcas (el modo combinado de la
 * tele, que solo necesita el permiso).
 */
@OptIn(UnstableApi::class)
class FuenteAvod(
    private val base: DataSource,
    private val contenido: () -> Contenido?,
) : DataSource {

    /** Lo que hace falta para servir una grabación: las listas en memoria y la marca de tiempo de cada trozo. */
    class Contenido(
        val memoria: Map<String, ByteArray>,
        val prefijoServidor: String,
        val marcas: Map<String, Double>,
        val llave: Llave?,
    )

    /** El permiso para pedir al servidor (`Puerta.llave`). Se llama en el hilo de carga: puede bloquear. */
    interface Llave {
        fun permiso(): String

        /** Otro permiso tras fallar [viejo]; "" si no se pudo entrar. */
        fun renovar(viejo: String): String
    }

    private var uri: Uri? = null
    private var enMemoria: ByteArray? = null
    private var posMemoria = 0
    private var finMemoria = 0
    private var cabecera: ByteArray = VACIO
    private var posCabecera = 0
    private var baseAbierta = false

    override fun addTransferListener(transferListener: TransferListener) {
        base.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        enMemoria = null
        cabecera = VACIO
        posCabecera = 0
        val u = dataSpec.uri
        val c = contenido()
        if (u.scheme == ESQUEMA) {
            val datos = c?.memoria?.get(u.lastPathSegment) ?: throw Fallo("Lista desconocida: ${u.lastPathSegment}", u.toString())
            val ini = min(dataSpec.position, datos.size.toLong()).toInt()
            val fin = if (dataSpec.length == C.LENGTH_UNSET.toLong()) datos.size else min(datos.size.toLong(), ini + dataSpec.length).toInt()
            enMemoria = datos
            posMemoria = ini
            finMemoria = fin
            return (fin - ini).toLong()
        }
        val delServidor = c != null && c.prefijoServidor.isNotEmpty() && u.toString().startsWith(c.prefijoServidor)
        val marca = if (delServidor) c!!.marcas[u.lastPathSegment] else null
        if (marca == null) {
            baseAbierta = true
            return if (delServidor) abrirConPermiso(dataSpec, c!!.llave) else base.open(dataSpec)
        }
        // El archivo «virtual» es etiqueta (73 bytes) + trozo. Se respeta la posición pedida por si se reanuda una carga.
        val etiqueta = etiquetaId3(marca)
        val posicion = dataSpec.position
        val desdeEtiqueta = min(posicion, etiqueta.size.toLong()).toInt()
        cabecera = etiqueta
        posCabecera = desdeEtiqueta
        val pendiente = etiqueta.size - desdeEtiqueta
        val largo = if (dataSpec.length == C.LENGTH_UNSET.toLong()) C.LENGTH_UNSET.toLong() else max(0L, dataSpec.length - pendiente)
        val interno = dataSpec.buildUpon()
            .setPosition(max(0L, posicion - etiqueta.size))
            .setLength(largo)
            .build()
        baseAbierta = true
        val n = abrirConPermiso(interno, c!!.llave)
        return if (n == C.LENGTH_UNSET.toLong()) n else n + pendiente
    }

    /** Abre [spec] en el servidor con el permiso; con un 401, entra otra vez (una sola) y repite. */
    private fun abrirConPermiso(spec: DataSpec, llave: Llave?): Long {
        if (llave == null) return base.open(spec)
        val permiso = llave.permiso()
        if (permiso.isEmpty()) throw Fallo("Sin permiso del servidor", spec.uri.toString())
        try {
            return base.open(spec.withAdditionalHeaders(mapOf("Authorization" to "Bearer $permiso")))
        } catch (e: HttpDataSource.InvalidResponseCodeException) {
            if (e.responseCode != 401) throw e
            try {
                base.close()
            } catch (_: IOException) {
            }
            val nuevo = llave.renovar(permiso)
            if (nuevo.isEmpty()) throw e
            return base.open(spec.withAdditionalHeaders(mapOf("Authorization" to "Bearer $nuevo")))
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        enMemoria?.let { datos ->
            val quedan = finMemoria - posMemoria
            if (quedan <= 0) return C.RESULT_END_OF_INPUT
            val n = min(quedan, length)
            System.arraycopy(datos, posMemoria, buffer, offset, n)
            posMemoria += n
            return n
        }
        if (posCabecera < cabecera.size) {
            val n = min(cabecera.size - posCabecera, length)
            System.arraycopy(cabecera, posCabecera, buffer, offset, n)
            posCabecera += n
            return n
        }
        return base.read(buffer, offset, length)
    }

    override fun getUri(): Uri? = uri

    override fun getResponseHeaders(): Map<String, List<String>> =
        if (baseAbierta) base.responseHeaders else emptyMap()

    override fun close() {
        enMemoria = null
        if (baseAbierta) {
            baseAbierta = false
            base.close()
        }
    }

    /** Un fallo de lo nuestro que no viene de una petición (una lista en memoria, el permiso), con su [direccion]. */
    class Fallo(mensaje: String, val direccion: String) : IOException(mensaje)

    class Fabrica(
        private val base: DataSource.Factory,
        private val contenido: () -> Contenido?,
    ) : DataSource.Factory {
        constructor(base: DataSource.Factory, memoria: Map<String, ByteArray>, prefijoServidor: String, marcas: Map<String, Double>, llave: Llave?) :
            this(base, Contenido(memoria, prefijoServidor, marcas, llave).let { c -> { c } })

        override fun createDataSource(): DataSource = FuenteAvod(base.createDataSource(), contenido)
    }

    companion object {
        const val ESQUEMA = "avod"
        const val URI_MAESTRA = "avod://lista/maestra.m3u8"
        const val URI_AUDIO = "avod://lista/audio.m3u8"
        private val VACIO = ByteArray(0)
        private const val PROPIETARIO = "com.apple.streaming.transportStreamTimestamp"

        /**
         * Etiqueta ID3v2.4 con un único marco PRIV que lleva la marca de tiempo del primer sonido del trozo,
         * en unidades de 1/90000 s y 33 bits, como manda la especificación de HLS para audio empaquetado.
         */
        fun etiquetaId3(marcaSegundos: Double): ByteArray {
            val marca = (marcaSegundos * 90000.0).roundToLong() and 0x1FFFFFFFFL
            val propietario = PROPIETARIO.toByteArray(Charsets.ISO_8859_1)
            val cuerpo = propietario.size + 1 + 8
            val total = 10 + cuerpo
            val b = ByteArray(10 + total)
            b[0] = 'I'.code.toByte(); b[1] = 'D'.code.toByte(); b[2] = '3'.code.toByte()
            b[3] = 4; b[4] = 0; b[5] = 0
            b[6] = ((total shr 21) and 0x7F).toByte(); b[7] = ((total shr 14) and 0x7F).toByte()
            b[8] = ((total shr 7) and 0x7F).toByte(); b[9] = (total and 0x7F).toByte()
            b[10] = 'P'.code.toByte(); b[11] = 'R'.code.toByte(); b[12] = 'I'.code.toByte(); b[13] = 'V'.code.toByte()
            b[14] = ((cuerpo shr 21) and 0x7F).toByte(); b[15] = ((cuerpo shr 14) and 0x7F).toByte()
            b[16] = ((cuerpo shr 7) and 0x7F).toByte(); b[17] = (cuerpo and 0x7F).toByte()
            b[18] = 0; b[19] = 0
            System.arraycopy(propietario, 0, b, 20, propietario.size)
            var p = 20 + propietario.size
            b[p++] = 0
            for (i in 7 downTo 0) b[p++] = ((marca shr (8 * i)) and 0xFF).toByte()
            return b
        }
    }
}
