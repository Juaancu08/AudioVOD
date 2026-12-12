package com.github.andreyasadchy.xtra.tv

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.text.format.DateFormat
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import androidx.annotation.OptIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.withStarted
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.hls.playlist.HlsMultivariantPlaylist
import androidx.media3.exoplayer.hls.playlist.HlsPlaylistParser
import androidx.media3.ui.AspectRatioFrameLayout
import com.github.andreyasadchy.xtra.R
import com.github.andreyasadchy.xtra.model.VideoQuality
import com.github.andreyasadchy.xtra.model.ui.Game
import com.github.andreyasadchy.xtra.model.ui.Video
import com.github.andreyasadchy.xtra.ui.chat.ChatFragment
import com.github.andreyasadchy.xtra.ui.download.DownloadDialog
import com.github.andreyasadchy.xtra.ui.main.MainActivity
import com.github.andreyasadchy.xtra.ui.player.PlayerGamesDialog
import com.github.andreyasadchy.xtra.ui.player.PlayerViewerListDialog
import com.github.andreyasadchy.xtra.ui.player.PlayerVolumeDialog
import com.github.andreyasadchy.xtra.util.C
import com.github.andreyasadchy.xtra.util.TwitchApiHelper
import com.github.andreyasadchy.xtra.util.getAlertDialogBuilder
import com.github.andreyasadchy.xtra.util.prefs
import com.github.andreyasadchy.xtra.util.tokenPrefs
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Lo que hacen el menú ⋮ y los botones que se eligen en «Botones del reproductor» (lámina `MovilReproductor`), con lo de
 * Xtra tal cual: su modelo del reproductor (`PlayerViewModel`: seguir al canal, guardar, capítulos, buscar el vídeo de
 * un directo) y sus diálogos (Descargar, Lista de espectadores, Capítulos y Volumen). Qué sale lo decide `BotonesMovil`;
 * lo pinta `CaraMovil`. Lo que Xtra decía con un aviso de Android lo dice aquí el aviso del reproductor.
 */
@OptIn(UnstableApi::class)
class AccionesMovil(private val f: ReproductorMovil) {

    private val ctx: Context get() = f.requireContext()
    private val xtra get() = f.modeloXtra
    private val estado get() = f.estadoXtra
    private val leer: (String, Boolean) -> Boolean = { k, d -> ctx.prefs().getBoolean(k, d) }

    /** El VOD está en «Guardados» de Xtra. */
    var guardado by mutableStateOf(false)
        private set

    /** Se sigue al canal (null mientras no se sabe). */
    var siguiendo by mutableStateOf<Boolean?>(null)
        private set
    var capitulos by mutableStateOf<List<Game>>(emptyList())
        private set

    /** Cuándo se para el vídeo con «Apagar a una hora» (hora del reloj, en ms); 0 si no está puesto. */
    var finTemporizador by mutableLongStateOf(0L)
        private set
    var igualado by mutableStateOf(false)
        private set

    /** «Solo audio» del botón: sigue sonando sin pintar la imagen. */
    var soloAudio by mutableStateOf(false)
        private set
    var cajaDelChat by mutableStateOf(true)
        private set

    /** Hay sesión de Twitch (se mira una vez, al abrir el vídeo: `empezar`). */
    private var conSesion = false

    private val seguirComo: Int get() = ctx.prefs().getString(C.UI_FOLLOW_BUTTON, "0")?.toIntOrNull() ?: 0

    fun situacion(e: EstadoReproductor, vertical: Boolean) = BotonesMovil.Situacion(
        tipo = when (e.medio) {
            is Medio.Vod -> BotonesMovil.Tipo.VOD
            is Medio.EnVivo -> BotonesMovil.Tipo.DIRECTO
            is Medio.Recorte -> BotonesMovil.Tipo.CLIP
        },
        android9 = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P,
        conSesion = conSesion,
        seguirPosible = seguirComo == 0 || seguirComo == 1,
        hayCapitulos = capitulos.isNotEmpty(),
        haySubtitulos = e.haySubtitulos,
        chatQuitado = !e.ajustes.conChat,
        vertical = vertical,
    )

    fun botones(e: EstadoReproductor, vertical: Boolean) = BotonesMovil.botones(situacion(e, vertical), leer)

    fun menu(e: EstadoReproductor, vertical: Boolean, chatAbierto: Boolean): List<BotonesMovil.Entrada> =
        BotonesMovil.menu(
            situacion(e, vertical),
            BotonesMovil.Estado(
                guardado = guardado, quedaMs = quedaMs(), subtitulosPuestos = e.subtitulosPuestos, cajaDelChat = cajaDelChat,
                chatConectado = chat()?.isActive() != false, chatAbierto = chatAbierto,
            ),
            leer,
        )

    /** Lo que Xtra pide a Twitch al abrir el vídeo: si sigues al canal, si está guardado y sus capítulos. */
    fun empezar() {
        val app = ctx
        conSesion = !app.tokenPrefs().getString(C.USERNAME, null).isNullOrBlank() &&
            (!TwitchApiHelper.getGQLHeaders(app, true)[C.HEADER_TOKEN].isNullOrBlank() ||
                !TwitchApiHelper.getHelixHeaders(app)[C.HEADER_TOKEN].isNullOrBlank())
        xtra.isFollowingChannel(
            app.tokenPrefs().getString(C.USER_ID, null), estado.channelId, estado.channelLogin, seguirComo,
            app.prefs().getString(C.NETWORK_LIBRARY, C.OKHTTP), TwitchApiHelper.getGQLHeaders(app, true), TwitchApiHelper.getHelixHeaders(app),
        )
        val videoId = estado.videoId
        if (estado.type == com.github.andreyasadchy.xtra.ui.player.BasePlaybackService.VIDEO && !videoId.isNullOrBlank()) {
            xtra.checkBookmark(videoId)
            if (leer(C.PLAYER_GAMES_BUTTON, true) || leer(C.PLAYER_MENU_GAMES, false)) {
                xtra.loadGamesList(
                    videoId, app.prefs().getString(C.NETWORK_LIBRARY, C.OKHTTP), TwitchApiHelper.getGQLHeaders(app),
                    app.prefs().getBoolean(C.ENABLE_INTEGRITY, false),
                )
            }
        }
        f.lifecycleScope.launch {
            f.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { xtra.isBookmarked.collect { if (it != null) { guardado = it; xtra.isBookmarked.value = null } } }
                launch { xtra.gamesList.collect { capitulos = it.orEmpty() } }
                launch { xtra.isFollowing.collect { siguiendo = it } }
                launch {
                    xtra.follow.collect { par ->
                        if (par != null) {
                            val nombre = estado.channelName ?: estado.channelLogin.orEmpty()
                            avisar(
                                par.second?.takeIf { it.isNotBlank() }
                                    ?: if (par.first) "Sigues a $nombre" else "Ya no sigues a $nombre"
                            )
                            xtra.follow.value = null
                        }
                    }
                }
                // La luna y «Quedan N min» se apagan solos cuando pasa la hora (o si se para desde otro sitio).
                launch {
                    while (true) {
                        if (finTemporizador > 0 && quedaMs() == null) finTemporizador = 0L
                        kotlinx.coroutines.delay(15_000)
                    }
                }
                launch {
                    xtra.unlistedVideoQualities.collect { q ->
                        if (q != null) {
                            if (q.isNotBlank()) (f.activity as? MainActivity)?.startVideo(Video(), 0, qualities = q)
                            else avisar("No se ha encontrado el vídeo de este directo")
                            xtra.unlistedVideoQualities.value = null
                        }
                    }
                }
            }
        }
        finTemporizador = quedaMs()?.let { System.currentTimeMillis() + it } ?: 0L
    }

    private fun avisar(texto: String) {
        f.e?.aviso = CaraReproductor.Aviso(texto, null, 4000)
    }

    // ----- Lo que hace cada fila del menú y cada botón -----

    /** Lo de Xtra del menú ⋮ (lo de la propia cara —calidad, velocidad, el temporizador, la forma y el chat— lo hace ella). */
    fun hacer(id: BotonesMovil.Id, e: EstadoReproductor) {
        when (id) {
            BotonesMovil.Id.ESPECTADORES -> estado.channelLogin?.let { TemaDialogos.hoja(PlayerViewerListDialog.newInstance(it), ctx).show(f.childFragmentManager, "closeOnPip") }
            BotonesMovil.Id.CAPITULOS -> capitulosDialogo()
            BotonesMovil.Id.DESCARGAR -> descargar(e)
            BotonesMovil.Id.GUARDAR -> guardar()
            BotonesMovil.Id.COMPARTIR -> compartir(e)
            BotonesMovil.Id.BUSCAR_VIDEO -> buscarVideo(e)
            BotonesMovil.Id.VOLUMEN -> volumen(e)
            BotonesMovil.Id.SUBTITULOS -> subtitulos(e)
            BotonesMovil.Id.RECARGAR -> e.volverACargar()
            BotonesMovil.Id.ESCRIBIR -> alternarCaja()
            BotonesMovil.Id.EMOTES -> chat()?.reloadEmotes()
            BotonesMovil.Id.SALIR_CHAT -> chat()?.let { if (it.isActive() != false) it.disconnect() else it.reconnect() }
            else -> {}
        }
    }

    fun capitulosDialogo() {
        capitulos.takeIf { it.isNotEmpty() }?.let { TemaDialogos.hoja(PlayerGamesDialog.newInstance(it), ctx).show(f.childFragmentManager, "closeOnPip") }
    }

    fun volumen(e: EstadoReproductor) {
        TemaDialogos.hoja(PlayerVolumeDialog.newInstance(e.player?.volume), ctx).show(f.childFragmentManager, "closeOnPip")
    }

    fun igualar(e: EstadoReproductor) {
        igualado = e.igualarVolumen(cambiar = true)
        avisar(if (igualado) "Volumen igualado" else "Volumen sin igualar")
    }

    /** Al conectarse el reproductor: «Igualar el volumen» como se dejó. */
    fun ponerIgualado(e: EstadoReproductor) {
        igualado = e.igualarVolumen(cambiar = false)
    }

    fun alternarSoloAudio(e: EstadoReproductor) {
        soloAudio = !soloAudio
        e.sinImagen(soloAudio)
    }

    fun subtitulos(e: EstadoReproductor) {
        val si = !e.subtitulosPuestos
        e.ponerSubtitulos(si)
        ctx.prefs().edit { putBoolean(C.PLAYER_SUBTITLES_ENABLED, si) }
    }

    fun seguir() {
        val app = ctx
        val actual = siguiendo ?: return
        val nombre = estado.channelName ?: estado.channelLogin.orEmpty()
        if (actual) {
            app.getAlertDialogBuilder()
                .setMessage(app.getString(R.string.unfollow_channel, nombre))
                .setNegativeButton(app.getString(R.string.no), null)
                .setPositiveButton(app.getString(R.string.yes)) { _, _ ->
                    xtra.deleteFollowChannel(
                        app.tokenPrefs().getString(C.USER_ID, null), estado.channelId, seguirComo,
                        app.prefs().getString(C.NETWORK_LIBRARY, C.OKHTTP), TwitchApiHelper.getGQLHeaders(app, true),
                        app.prefs().getBoolean(C.ENABLE_INTEGRITY, false),
                    )
                }
                .show()
        } else {
            xtra.saveFollowChannel(
                app.tokenPrefs().getString(C.USER_ID, null), estado.channelId, estado.channelLogin, estado.channelName, seguirComo,
                app.prefs().getBoolean(C.LIVE_NOTIFICATIONS_ENABLED, false),
                !app.prefs().getBoolean(C.UI_ACTIVATE_NOTIFICATIONS_WHEN_FOLLOWING, true), estado.createdAt,
                app.prefs().getString(C.NETWORK_LIBRARY, C.OKHTTP), TwitchApiHelper.getGQLHeaders(app, true),
                app.prefs().getBoolean(C.ENABLE_INTEGRITY, false),
            )
        }
    }

    private fun guardar() {
        val app = ctx
        val s = estado
        xtra.saveBookmark(
            filesDir = app.filesDir.path, networkLibrary = app.prefs().getString(C.NETWORK_LIBRARY, C.OKHTTP),
            helixHeaders = TwitchApiHelper.getHelixHeaders(app), gqlHeaders = TwitchApiHelper.getGQLHeaders(app),
            videoId = s.videoId, title = s.title, uploadDate = s.createdAt, durationSeconds = s.durationSeconds, type = s.videoType,
            animatedPreviewUrl = s.videoAnimatedPreviewURL, channelId = s.channelId, channelLogin = s.channelLogin,
            channelName = s.channelName, channelImage = s.channelImage, thumbnail = s.thumbnail, gameId = s.gameId,
            gameSlug = s.gameSlug, gameName = s.gameName,
        )
        guardado = !guardado
        avisar(if (guardado) "Guardado" else "Quitado de guardados")
    }

    /** Como Xtra: el enlace de Twitch del directo, del VOD por donde vas o del clip. */
    private fun compartir(e: EstadoReproductor) {
        val s = estado
        val (texto, titulo) = when (e.medio) {
            is Medio.EnVivo -> "https://twitch.tv/${s.channelLogin}" to s.channelName
            is Medio.Vod -> {
                val t = (e.player?.currentPosition ?: e.posicion) / 1000
                "https://twitch.tv/videos/${s.videoId}?t=%02dh%02dm%02ds".format(t / 3600, (t % 3600) / 60, t % 60) to s.title
            }
            is Medio.Recorte -> "https://twitch.tv/${s.channelLogin}/clip/${s.clipId}" to s.title
        }
        f.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            putExtra(Intent.EXTRA_TEXT, texto)
            titulo?.let { putExtra(Intent.EXTRA_TITLE, it) }
            type = "text/plain"
        }, null))
    }

    /** El diálogo «Descargar» de Xtra, con las calidades que da Twitch para este vídeo. */
    private fun descargar(e: EstadoReproductor) {
        f.lifecycleScope.launch {
            val q = try {
                calidadesTwitch(e)
            } catch (ex: kotlinx.coroutines.CancellationException) {
                throw ex
            } catch (ex: Exception) {
                android.util.Log.w("AudioVOD", "móvil: sin calidades para descargar (${ex.message})")
                emptyList()
            }
            // Si mientras tanto se ha salido de la app, el diálogo espera a que vuelva (antes no se puede abrir).
            f.lifecycle.withStarted {}
            if (!f.isAdded) return@launch
            if (q.isEmpty()) return@launch avisar("No se ha podido preparar la descarga")
            val s = estado
            fun <T> lista(sacar: (VideoQuality) -> T) = q.map { sacar(it).toString() }.toTypedArray()
            val dialogo = when (e.medio) {
                is Medio.EnVivo -> DownloadDialog.newStreamInstance(
                    id = s.streamId, channelId = s.channelId, channelLogin = s.channelLogin, channelName = s.channelName,
                    channelImage = s.channelImage, gameId = s.gameId, gameSlug = s.gameSlug, gameName = s.gameName, title = s.title,
                    thumbnail = s.thumbnail, createdAt = s.createdAt, qualityNames = lista { it.name },
                    qualityResolutions = lista { it.resolution }, qualityFrameRates = lista { it.frameRate },
                    qualityBitrates = lista { it.bitrate }, qualityCodecs = lista { it.codecs }, qualityUrls = lista { it.url },
                )
                is Medio.Vod -> DownloadDialog.newVideoInstance(
                    id = s.videoId, channelId = s.channelId, channelLogin = s.channelLogin, channelName = s.channelName,
                    channelImage = s.channelImage, gameId = s.gameId, gameSlug = s.gameSlug, gameName = s.gameName, title = s.title,
                    thumbnail = s.thumbnail, createdAt = s.createdAt, durationSeconds = s.durationSeconds, type = s.videoType,
                    animatedPreviewUrl = s.videoAnimatedPreviewURL, totalDuration = e.duracion, currentPosition = e.player?.currentPosition ?: e.posicion,
                    qualityNames = lista { it.name }, qualityResolutions = lista { it.resolution }, qualityFrameRates = lista { it.frameRate },
                    qualityBitrates = lista { it.bitrate }, qualityCodecs = lista { it.codecs }, qualityUrls = lista { it.url },
                )
                is Medio.Recorte -> DownloadDialog.newClipInstance(
                    id = s.clipId, channelId = s.channelId, channelLogin = s.channelLogin, channelName = s.channelName,
                    channelImage = s.channelImage, gameId = s.gameId, gameSlug = s.gameSlug, gameName = s.gameName, title = s.title,
                    thumbnail = s.thumbnail, createdAt = s.createdAt, durationSeconds = s.durationSeconds, videoId = s.videoId,
                    videoOffsetSeconds = s.videoOffsetSeconds, videoCreatedAt = s.videoCreatedAt, qualityNames = lista { it.name },
                    qualityResolutions = lista { it.resolution }, qualityFrameRates = lista { it.frameRate },
                    qualityBitrates = lista { it.bitrate }, qualityCodecs = lista { it.codecs }, qualityUrls = lista { it.url },
                )
            }
            dialogo.show(f.childFragmentManager, null)
        }
    }

    /** «Buscar el vídeo de este directo», lo de Xtra: lo abre con su reproductor si lo encuentra (`MedioMovil.usaElNuestro`). */
    private fun buscarVideo(e: EstadoReproductor) {
        val d = (e.medio as? Medio.EnVivo)?.directo ?: return
        val id = estado.streamId ?: d.id
        val inicio = estado.createdAt ?: d.inicio
        // Xtra lo busca con el número del directo y su hora de empezar: sin ellos no puede.
        if (id.isNullOrBlank() || inicio.isNullOrBlank()) return avisar("No se puede buscar el vídeo de este directo")
        f.lifecycleScope.launch {
            val q = try {
                calidadesTwitch(e)
            } catch (ex: kotlinx.coroutines.CancellationException) {
                throw ex
            } catch (ex: Exception) {
                emptyList()
            }
            if (q.isEmpty()) return@launch avisar("No se ha podido buscar: Twitch no responde")
            avisar("Buscando el vídeo de este directo…")
            xtra.findUnlistedVideo(ctx.prefs().getString(C.NETWORK_LIBRARY, C.OKHTTP), q, id, d.canalLogin, inicio)
        }
    }

    /**
     * Las calidades que da Twitch, con su dirección, como las arma Xtra en su servicio: de la lista maestra del VOD o del
     * directo (la de Twitch, no la nuestra con la grabación), de mejor a peor, «source» la primera y el solo audio al final.
     */
    private suspend fun calidadesTwitch(e: EstadoReproductor): List<VideoQuality> = withContext(Dispatchers.IO) {
        val repo = f.repo
        when (val m = e.medio) {
            is Medio.Recorte -> repo.calidadesClip(m.clip.slug)
            is Medio.Vod -> deMaestra(repo, repo.urlLista(m.video.id))
            is Medio.EnVivo -> deMaestra(repo, repo.urlDirecto(m.directo.canalLogin))
        }
    }

    private suspend fun deMaestra(repo: Repositorio, url: String): List<VideoQuality> {
        val lista = HlsPlaylistParser().parse(Uri.parse(url), repo.texto(url).byteInputStream()) as? HlsMultivariantPlaylist
            ?: return emptyList()
        return BotonesMovil.ordenarCalidades(lista.variants.mapNotNull { v ->
            val nombre = v.stableVariantId?.takeIf { it.isNotBlank() }
                ?: lista.videos.find { it.groupId == v.videoGroupId }?.name?.takeIf { it.isNotBlank() }
            nombre?.let { VideoQuality(it, v.format.height, v.format.frameRate, v.format.bitrate, v.format.codecs, v.url.toString()) }
        })
    }

    // ----- El chat -----

    private fun chat(): ChatFragment? =
        if (f.isAdded) f.childFragmentManager.findFragmentByTag(ReproductorMovil.ETIQUETA_CHAT) as? ChatFragment else null

    /**
     * La caja de escribir del chat de un directo: se esconde o se enseña. Se guarda en `KEY_CHAT_BAR_VISIBLE`, como Xtra,
     * aunque el chat de Xtra solo lo lee dentro de su reproductor: en el nuestro la caja sale siempre al abrir.
     */
    private fun alternarCaja() {
        val chat = chat() ?: return
        val caja = chat.view?.findViewById<LinearLayout>(R.id.messageView) ?: return
        if (caja.visibility == View.VISIBLE) {
            (ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(caja.windowToken, 0)
            if (chat.emoteMenuIsVisible()) chat.toggleEmoteMenu(false)
            caja.visibility = View.GONE
            cajaDelChat = false
        } else {
            caja.visibility = View.VISIBLE
            cajaDelChat = true
        }
        ctx.prefs().edit { putBoolean(C.KEY_CHAT_BAR_VISIBLE, cajaDelChat) }
    }

    // ----- Lo que la cara lee y guarda en Ajustes (la cara solo pinta) -----

    /** «Forma de la imagen», guardada como la guardaba Xtra. */
    val forma: Int get() = ctx.prefs().getInt(C.ASPECT_RATIO_LANDSCAPE, AspectRatioFrameLayout.RESIZE_MODE_FIT)

    /** La forma siguiente a [actual] (las cinco de Xtra, en rueda), ya guardada. */
    fun siguienteForma(actual: Int): Int {
        val nueva = (actual + 1).let { if (it < 5) it else 0 }
        ctx.prefs().edit { putInt(C.ASPECT_RATIO_LANDSCAPE, nueva) }
        return nueva
    }

    /** «Dos toques abren el chat» de Ajustes. */
    val chatConDosToques: Boolean get() = leer(C.PLAYER_DOUBLE_TAP, true)

    // ----- «Apagar a una hora» (el de Xtra: la actividad lo lleva y, sonando fuera, el servicio) -----

    /** El reloj de Xtra si así se eligió en Ajustes ([conReloj]); si no, nuestro diálogo ([dialogo]). */
    fun abrirTemporizador(dialogo: () -> Unit) {
        if (conReloj) abrirReloj() else dialogo()
    }

    /** Lo que falta para que se pare, o null si no está puesto. */
    fun quedaMs(): Long? = (f.activity as? MainActivity)?.getSleepTimerTimeLeft()?.takeIf { it > 0 }

    /** «Elegir la hora con un reloj» de Ajustes: entonces, el reloj de Material de Xtra en lugar de nuestro diálogo. */
    private val conReloj: Boolean get() = leer(C.SLEEP_TIMER_USE_TIME_PICKER, false)

    /** Lo último que se eligió, en minutos (el de Xtra; 30 si nunca, como la lámina). */
    val ultimoMinutos: Int get() = ctx.prefs().getInt(C.SLEEP_TIMER_MINUTES, 30)

    /** El reloj de Xtra: si ya está puesto, pregunta si quitarlo; si no, deja elegir la hora a la que se para. */
    fun abrirReloj() {
        val app = ctx
        if (quedaMs() != null) {
            app.getAlertDialogBuilder()
                .setMessage(app.getString(R.string.stop_sleep_timer_message))
                .setPositiveButton(app.getString(R.string.yes)) { _, _ -> pararTemporizador() }
                .setNegativeButton(app.getString(R.string.no), null)
                .show()
            return
        }
        val guardado = app.prefs().getInt(C.SLEEP_TIMER_TIME, 15)
        val reloj = MaterialTimePicker.Builder()
            .setTimeFormat(if (DateFormat.is24HourFormat(app)) TimeFormat.CLOCK_24H else TimeFormat.CLOCK_12H)
            .setInputMode(MaterialTimePicker.INPUT_MODE_CLOCK)
            .setHour(guardado / 60).setMinute(guardado % 60)
            .build()
        reloj.addOnPositiveButtonClickListener {
            val min = TwitchApiHelper.getMinutesLeft(reloj.hour, reloj.minute)
            app.prefs().edit { putInt(C.SLEEP_TIMER_TIME, reloj.hour * 60 + reloj.minute) }
            ponerTemporizador(min / 60, min % 60, leer(C.SLEEP_TIMER_LOCK, false))
        }
        reloj.show(f.childFragmentManager, null)
    }

    fun ponerTemporizador(horas: Int, minutos: Int, bloquear: Boolean) {
        val total = horas * 60 + minutos
        if (total <= 0) return
        ctx.prefs().edit {
            putBoolean(C.SLEEP_TIMER_LOCK, bloquear)
            putInt(C.SLEEP_TIMER_MINUTES, total)
        }
        (f.activity as? MainActivity)?.setSleepTimer(total * 60_000L)
        finTemporizador = System.currentTimeMillis() + total * 60_000L
        avisar(BotonesMovil.avisoTemporizador(horas, minutos))
    }

    fun pararTemporizador() {
        (f.activity as? MainActivity)?.setSleepTimer(-1)
        finTemporizador = 0L
        avisar("Ya no se para solo")
    }

    /** Bloquear la pantalla al acabar necesita que Android le dé a Reswitch ese permiso. */
    val bloqueoPermitido: Boolean get() = PermisoBloqueo.dado(ctx)

    val bloquearGuardado: Boolean get() = bloqueoPermitido && leer(C.SLEEP_TIMER_LOCK, false)

    /** Pide a Android el permiso de bloquear la pantalla (como Xtra). */
    fun pedirPermisoBloqueo() = PermisoBloqueo.pedir(ctx)

    /** Al salir de la app sonando: el temporizador lo lleva el servicio, que para el vídeo aunque la app no esté. */
    fun alSalir(e: EstadoReproductor) {
        e.temporizadorServicio(quedaMs() ?: 0L)
    }

    /** Al volver: la actividad lo vuelve a llevar sola (su reloj sigue), así que el del servicio se quita. */
    fun alVolver(e: EstadoReproductor) {
        val fin = e.temporizadorServicio(-1)
        val ahora = System.currentTimeMillis()
        // Si Android rehízo la actividad mientras sonaba fuera, su reloj se perdió: se recupera el del servicio (como
        // Xtra); y si ya pasó la hora, se cierra.
        if (fin > 0 && quedaMs() == null) {
            if (fin > ahora) (f.activity as? MainActivity)?.setSleepTimer(fin - ahora) else return f.cerrarDelTodo()
        }
        finTemporizador = quedaMs()?.let { ahora + it } ?: 0L
    }
}

/**
 * El permiso de Android para bloquear la pantalla al acabar «Apagar a una hora» (el administrador del dispositivo de
 * Xtra): si está dado y pedirlo. Lo usan la fila de Ajustes y el diálogo del temporizador del móvil.
 */
object PermisoBloqueo {
    private fun admin(context: Context) = ComponentName(context, DeviceAdminReceiver::class.java)

    fun dado(context: Context): Boolean =
        (context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager).isAdminActive(admin(context))

    fun pedir(context: Context) {
        context.startActivity(Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin(context)))
    }
}
