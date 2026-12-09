// La dirección del servidor que trae la extensión (como origen: https://dominio). En git va vacía, porque el
// repositorio es público: la pone .github/workflows/publicar.yml al empaquetar, desde el secreto RESWITCH_SERVIDOR, y
// añade ese origen a host_permissions del manifiesto (así Chrome no pregunta). Para probar con otra, el modo escondido
// de la ventana (Alt+S). La usan fondo.js y popup.js con ReswitchServidor.direccionEnUso.
var RESWITCH_DIRECCION = '';
