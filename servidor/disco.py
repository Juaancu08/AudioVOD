"""Escribir un archivo entero o nada: la única forma de hacerlo en el servidor (grabador, puerta y scripts).

Sin dependencias, para que lo puedan importar el grabador, la puerta y los `python3` de `comun.sh` y `actualizar.sh`
desde la misma carpeta.
"""
import os
import threading


def escribir_atomico(ruta, datos, modo=None, dueno=None):
    """Escribe `datos` (bytes) en `ruta`: a un temporal propio de este hilo, forzado a disco y después cambiado por el
    bueno. El temporal nace ya con `modo` (como 0o600: config.json lleva la sesión de Twitch, que nadie más debe poder
    leer ni un instante) y con `dueno` ((uid, gid); -1 deja ese igual) puesto antes del cambio. Sin `modo`, los de
    siempre (los del umask: los .aac y .json que sirve Caddy). Si algo falla, el temporal se borra (un disco lleno no se
    llena más de restos) y el archivo bueno queda como estaba."""
    ruta = os.fspath(ruta)
    carpeta, nombre = os.path.split(ruta)
    tmp = os.path.join(carpeta, ".%s.%d.%d.tmp" % (nombre, os.getpid(), threading.get_ident()))
    try:
        fd = os.open(tmp, os.O_WRONLY | os.O_CREAT | os.O_TRUNC | getattr(os, "O_BINARY", 0),
                     0o666 if modo is None else modo & 0o777)
        with os.fdopen(fd, "wb") as f:
            if modo is not None:
                os.chmod(tmp, modo)   # si ya existía de un apagado a medias, o con el umask quitando algo
            if dueno is not None and hasattr(os, "chown"):
                try:
                    os.chown(tmp, *dueno)
                except PermissionError:   # sin ser root: se queda con el de quien escribe
                    pass
            f.write(datos)
            f.flush()
            os.fsync(f.fileno())
        os.replace(tmp, ruta)
    except BaseException:
        try:
            os.unlink(tmp)
        except OSError:
            pass
        raise
