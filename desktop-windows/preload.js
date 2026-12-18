const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('desktopAPI', {
  loadDb: () => ipcRenderer.invoke('db:load'),
  saveDb: (data) => ipcRenderer.invoke('db:save', data),
  getDbPath: () => ipcRenderer.invoke('db:getPath'),

  loadFirebaseConfig: () => ipcRenderer.invoke('firebaseConfig:load'),
  saveFirebaseConfig: (cfg) => ipcRenderer.invoke('firebaseConfig:save', cfg),

  saveFileDialog: (opts) => ipcRenderer.invoke('file:saveDialog', opts),
  openJsonDialog: () => ipcRenderer.invoke('file:openJsonDialog'),

  printHtml: (opts) => ipcRenderer.invoke('print:html', opts),
  openExternal: (url) => ipcRenderer.invoke('shell:openExternal', url)
});
