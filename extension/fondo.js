// La parte interna de la extensión (sin página): un punto morado en el icono de la barra de Chrome mientras falta
// poner el servidor (la ventana da la bienvenida).
// La versión nueva la deja en la carpeta la tarea de Windows del instalador (actualizar.ps1) y Chrome la usa al
// reiniciarse. No se recarga sola: chrome.runtime.reload() deja bloqueada una extensión descomprimida (comprobado el
// 2026-12-08 en Chrome for Testing, también sin cambiar nada) y las pestañas de Twitch abiertas, a medias.
'use strict';

function pintarPunto() {
  chrome.storage.local.get({ servidor: '' }, ({ servidor }) => {
    chrome.action.setBadgeBackgroundColor({ color: '#A66BFF' });
    chrome.action.setBadgeText({ text: servidor ? '' : ' ' });
    chrome.action.setTitle({ title: servidor ? 'Reswitch' : 'Reswitch: falta poner el servidor' });
  });
}

chrome.runtime.onInstalled.addListener(pintarPunto);
chrome.runtime.onStartup.addListener(pintarPunto);
chrome.storage.onChanged.addListener((cambios, zona) => { if (zona === 'local' && 'servidor' in cambios) pintarPunto(); });
