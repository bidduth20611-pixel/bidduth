const { app, BrowserWindow, ipcMain, dialog, shell } = require('electron');
const path = require('path');
const fs = require('fs');

let mainWindow = null;

function getDbFilePath() {
  return path.join(app.getPath('userData'), 'bakir-khata-db.json');
}

function getConfigFilePath() {
  return path.join(app.getPath('userData'), 'firebase-user-config.json');
}

function createWindow() {
  mainWindow = new BrowserWindow({
    width: 1320,
    height: 840,
    minWidth: 1024,
    minHeight: 680,
    title: 'বাকীর খাতা — ডেস্কটপ সফটওয়্যার',
    backgroundColor: '#F4F7F5',
    autoHideMenuBar: true,
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: false
    }
  });

  mainWindow.loadFile(path.join(__dirname, 'renderer', 'index.html'));

  // Open Firebase Google Auth popups cleanly; open external links (WhatsApp) in default browser
  mainWindow.webContents.setWindowOpenHandler(({ url }) => {
    if (
      url.startsWith('https://accounts.google.com') ||
      url.includes('firebaseapp.com/__/auth') ||
      url.includes('googleapis.com')
    ) {
      return {
        action: 'allow',
        overrideBrowserWindowOptions: {
          width: 520,
          height: 660,
          autoHideMenuBar: true,
          parent: mainWindow
        }
      };
    }
    shell.openExternal(url);
    return { action: 'deny' };
  });
}

app.whenReady().then(() => {
  createWindow();

  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});

// ========================
// IPC: Local Offline DB
// ========================
ipcMain.handle('db:load', async () => {
  try {
    const dbPath = getDbFilePath();
    if (!fs.existsSync(dbPath)) return null;
    const raw = fs.readFileSync(dbPath, 'utf-8');
    return JSON.parse(raw);
  } catch (err) {
    console.error('DB load error:', err);
    return null;
  }
});

ipcMain.handle('db:save', async (_event, data) => {
  try {
    const dbPath = getDbFilePath();
    fs.writeFileSync(dbPath, JSON.stringify(data, null, 2), 'utf-8');
    return { ok: true, path: dbPath };
  } catch (err) {
    console.error('DB save error:', err);
    return { ok: false, error: err.message };
  }
});

ipcMain.handle('db:getPath', async () => getDbFilePath());

// ========================
// IPC: Firebase User Config
// ========================
ipcMain.handle('firebaseConfig:load', async () => {
  try {
    const cfgPath = getConfigFilePath();
    if (fs.existsSync(cfgPath)) {
      return JSON.parse(fs.readFileSync(cfgPath, 'utf-8'));
    }
    const defaultCfg = require('./firebase-config.js');
    return defaultCfg;
  } catch (err) {
    return null;
  }
});

ipcMain.handle('firebaseConfig:save', async (_event, cfg) => {
  try {
    fs.writeFileSync(getConfigFilePath(), JSON.stringify(cfg, null, 2), 'utf-8');
    return { ok: true };
  } catch (err) {
    return { ok: false, error: err.message };
  }
});

// ========================
// IPC: Backup / Export Files
// ========================
ipcMain.handle('file:saveDialog', async (_event, { defaultName, content, filters }) => {
  try {
    const { canceled, filePath } = await dialog.showSaveDialog(mainWindow, {
      defaultPath: defaultName,
      filters: filters || [{ name: 'JSON File', extensions: ['json'] }]
    });
    if (canceled || !filePath) return { canceled: true };
    fs.writeFileSync(filePath, content, 'utf-8');
    return { ok: true, filePath };
  } catch (err) {
    return { ok: false, error: err.message };
  }
});

ipcMain.handle('file:openJsonDialog', async () => {
  try {
    const { canceled, filePaths } = await dialog.showOpenDialog(mainWindow, {
      properties: ['openFile'],
      filters: [{ name: 'Bakir Khata Backup (JSON)', extensions: ['json'] }]
    });
    if (canceled || !filePaths || filePaths.length === 0) return { canceled: true };
    const content = fs.readFileSync(filePaths[0], 'utf-8');
    return { ok: true, content, filePath: filePaths[0] };
  } catch (err) {
    return { ok: false, error: err.message };
  }
});

// ========================
// IPC: Print & PDF (A4 / 80mm POS Thermal)
// ========================
ipcMain.handle('print:html', async (_event, { html, mode = 'a4', savePdf = false, defaultPdfName = 'receipt.pdf' }) => {
  const printWin = new BrowserWindow({
    show: false,
    width: mode === 'pos' ? 320 : 840,
    height: 900,
    webPreferences: {
      nodeIntegration: false,
      contextIsolation: true
    }
  });

  try {
    await printWin.loadURL('data:text/html;charset=utf-8,' + encodeURIComponent(html));

    if (savePdf) {
      const { canceled, filePath } = await dialog.showSaveDialog(mainWindow, {
        defaultPath: defaultPdfName,
        filters: [{ name: 'PDF Document', extensions: ['pdf'] }]
      });
      if (canceled || !filePath) {
        printWin.close();
        return { canceled: true };
      }

      const pdfOptions =
        mode === 'pos'
          ? {
              printBackground: true,
              margins: { marginType: 'none' },
              pageSize: { width: 80000, height: 220000 } // 80mm thermal roll (in microns)
            }
          : {
              printBackground: true,
              pageSize: 'A4',
              margins: { marginType: 'default' }
            };

      const pdfBuffer = await printWin.webContents.printToPDF(pdfOptions);
      fs.writeFileSync(filePath, pdfBuffer);
      printWin.close();
      shell.openPath(filePath);
      return { ok: true, filePath };
    }

    await new Promise((resolve, reject) => {
      printWin.webContents.print(
        {
          silent: false,
          printBackground: true
        },
        (success, failureReason) => {
          if (!success && failureReason && failureReason !== 'cancelled') {
            reject(new Error(failureReason));
          } else {
            resolve();
          }
        }
      );
    });
    printWin.close();
    return { ok: true };
  } catch (err) {
    if (!printWin.isDestroyed()) printWin.close();
    return { ok: false, error: err.message };
  }
});

// ========================
// IPC: External Link (WhatsApp Web / Desktop)
// ========================
ipcMain.handle('shell:openExternal', async (_event, url) => {
  if (typeof url === 'string' && (url.startsWith('https://') || url.startsWith('http://') || url.startsWith('whatsapp://'))) {
    await shell.openExternal(url);
    return { ok: true };
  }
  return { ok: false, error: 'Invalid URL' };
});
