# Pasar de AudioVOD a Reswitch

Desde la 0.3.0 la app es Reswitch, y para Android es otra app: la de antes (AudioVOD) ya no se actualiza. Se hace una
vez en cada aparato y se tarda unos minutos. Antes, el paquete de Reswitch tiene que estar registrado en tu consola de
Google (`docs/HERRAMIENTAS.md`, «La firma de Reswitch»).

Se pierden la sesión de Twitch y lo de «Seguir viendo»; las grabaciones están en el servidor y no se tocan. La
extensión de Chrome no cambia.

## En la tele (Chromecast)

1. **Instala Reswitch.** Pídele a Claude que la instale por cable, como siempre. (La app de antes avisará de la
   «Versión 0.3.0»: no hace falta usar ese aviso.)
2. **Pon el servidor.** Abre Reswitch → Ajustes → Servidor de grabaciones y escribe la dirección. O pídele a Claude que
   la ponga por cable, sin enseñarla.
3. **Entra en Twitch.** Ajustes → Cuenta de Twitch → Iniciar sesión, y escribe el código en `twitch.tv/activate`.
4. **Desinstala la de antes.** Ajustes de la tele → Apps → AudioVOD → Desinstalar.

## En el móvil

1. **Instala Reswitch.** Abre la [última versión](https://github.com/Mvrex/Reswitch/releases/latest), descarga
   `Reswitch.apk` y ábrelo. Si Android pide permiso para instalar apps desde el navegador, dáselo. Si avisa de que es de
   un desarrollador que no conoce, instálala igualmente: es la tuya. (La app de antes avisará de una versión nueva: no
   hace falta usar ese aviso.)
2. **Pon el servidor.** Copia la dirección, y en Reswitch, Ajustes → Servidor y aparatos → Dirección del servidor →
   pégala. También vale compartirla con «Reswitch: servidor». (Desde la parte 2c la dirección irá dentro de la app y
   este paso desaparece; hasta poner allí la puerta, la app nueva no acepta el servidor de verdad.)
3. **Entra en Twitch** desde la app, como en Xtra.
4. **Desinstala la de antes.** Mantén pulsado el icono de AudioVOD → Desinstalar.

Hecho: a partir de aquí Reswitch avisa de las versiones nuevas y se actualiza sola, como antes.
