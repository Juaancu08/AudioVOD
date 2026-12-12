package com.github.andreyasadchy.xtra.tv

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.work.WorkManager
import com.github.andreyasadchy.xtra.ui.main.MainActivity
import com.github.andreyasadchy.xtra.util.C
import java.io.File
import kotlin.system.exitProcess

/**
 * Recuperar la copia de seguridad de Ajustes (la que guarda Xtra: sus ajustes, `<paquete>_preferences.xml`, y su base de
 * datos, `database`). Sustituye a `SettingsViewModel.restoreSettings` de Xtra, que miraba el final de la dirección para
 * saber cuál era cuál y se reiniciaba a mitad (R14). Aquí: qué archivo es cuál se mira por dentro, se recuperan los dos
 * o ninguno, primero los ajustes y luego la base, y la app se vuelve a abrir siempre (con los ajustes en memoria de
 * antes, el siguiente cambio de un ajuste pisaría los recuperados).
 */
object RecuperarCopia {

    /** Un archivo elegido: su dirección, su nombre (si el proveedor lo da) y sus primeros bytes. */
    class Archivo(val uri: String, val nombre: String?, val cabecera: ByteArray)

    sealed interface Plan {
        data class Recuperar(val ajustes: String, val base: String) : Plan
        data class No(val motivo: String) : Plan
    }

    private const val CABECERA = 512
    private val SQLITE = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    fun esBase(cabecera: ByteArray) =
        cabecera.size >= SQLITE.size && SQLITE.indices.all { cabecera[it] == SQLITE[it] }

    /** Las preferencias de Android: un XML cuyo elemento raíz es `<map>`. */
    fun esAjustes(cabecera: ByteArray): Boolean {
        val texto = String(cabecera, Charsets.UTF_8).trimStart('﻿', ' ', '\n', '\r', '\t')
        if (!texto.startsWith("<?xml") && !texto.startsWith("<map")) return false
        return Regex("""^(<\?xml[^>]*\?>\s*)?<map[\s/>]""").containsMatchIn(texto)
    }

    fun plan(archivos: List<Archivo>): Plan {
        val nombre = { a: Archivo -> a.nombre?.let { "«$it»" } ?: "Uno de los archivos" }
        archivos.firstOrNull { !esAjustes(it.cabecera) && !esBase(it.cabecera) }?.let {
            return Plan.No("${nombre(it)} no es de la copia. No se ha cambiado nada.")
        }
        val ajustes = archivos.filter { esAjustes(it.cabecera) }
        val bases = archivos.filter { esBase(it.cabecera) }
        // Un aviso corto (Android corta los largos): falte uno o sobre otro, lo que hay que hacer es lo mismo.
        return if (ajustes.size != 1 || bases.size != 1) Plan.No("Elige a la vez los dos archivos de la copia. No se ha cambiado nada.")
        else Plan.Recuperar(ajustes = ajustes[0].uri, base = bases[0].uri)
    }

    /** Si la copia deja encendidos los avisos de directos (al abrir, `MainActivity` los programa si lo están). */
    fun avisosEncendidos(xml: String) =
        Regex("""name="${C.LIVE_NOTIFICATIONS_ENABLED}"\s+value="true"""").containsMatchIn(xml)

    /** Lee los archivos elegidos (fuera del hilo de la pantalla) y dice qué hacer con ellos. */
    fun leer(context: Context, uris: List<Uri>): Plan {
        val archivos = uris.map { uri ->
            val nombre = try {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) it.getString(0) else null
                }
            } catch (e: Exception) {
                null
            }
            val cabecera = try {
                context.contentResolver.openInputStream(uri)?.use { entrada ->
                    val b = ByteArray(CABECERA)
                    var n = 0
                    while (n < CABECERA) {
                        val leidos = entrada.read(b, n, CABECERA - n)
                        if (leidos < 0) break
                        n += leidos
                    }
                    b.copyOf(n)
                } ?: ByteArray(0)
            } catch (e: Exception) {
                ByteArray(0)
            }
            Archivo(uri.toString(), nombre, cabecera)
        }
        return plan(archivos)
    }

    /**
     * Copia los dos archivos y vuelve a abrir la app. No vuelve: el proceso acaba aquí. Primero se dejan los dos junto a
     * los de verdad, con otro nombre (si eso falla, lanza la excepción sin haber cambiado nada); luego se ponen en su
     * sitio cambiándoles el nombre, que no se queda a medias, y desde ese momento la app se reinicia pase lo que pase (los
     * ajustes en memoria pisarían los recuperados).
     */
    fun recuperar(context: Context, plan: Plan.Recuperar): Nothing {
        val app = context.applicationContext
        val resolver = app.contentResolver
        val ajustes = File("${app.applicationInfo.dataDir}/shared_prefs/${app.packageName}_preferences.xml")
        val base = app.getDatabasePath("database")
        val ajustesNuevos = File(ajustes.parent, ajustes.name + ".copia")
        val baseNueva = File(base.parent, "database.copia")
        val xml: ByteArray
        try {
            xml = resolver.openInputStream(Uri.parse(plan.ajustes))!!.use { it.readBytes() }
            ajustesNuevos.writeBytes(xml)
            resolver.openInputStream(Uri.parse(plan.base))!!.use { entrada -> baseNueva.outputStream().use { entrada.copyTo(it) } }
        } catch (e: Exception) {
            ajustesNuevos.delete()
            baseNueva.delete()
            throw e
        }
        try {
            File(base.parent, "database-shm").delete()
            File(base.parent, "database-wal").delete()
            baseNueva.renameTo(base)
            ajustesNuevos.renameTo(ajustes)
            if (!avisosEncendidos(String(xml, Charsets.UTF_8))) {
                WorkManager.getInstance(app).cancelUniqueWork("live_notifications").result.get()
            }
        } catch (e: Exception) {
        } finally {
            app.startActivity(
                Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            )
            exitProcess(0)
        }
    }
}
