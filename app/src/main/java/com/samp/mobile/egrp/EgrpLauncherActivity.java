package com.samp.mobile.egrp;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class EgrpLauncherActivity extends Activity {
    private WebView webView;
    private String nextActivityClass = "";
    private String serverHost = "188.165.192.24";
    private int serverPort = 3505;
    private String cacheUrl = "";
    private int cacheVersion = 1;
    private volatile boolean busy = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        com.samp.mobile.launcher.AppUpdater.checkForUpdate(this);
        EgrpUpdater.check(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setFlags(
                WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN
        );
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
        );

        try {
            ApplicationInfo ai = getPackageManager().getApplicationInfo(
                    getPackageName(), PackageManager.GET_META_DATA);
            if (ai.metaData != null) {
                nextActivityClass = ai.metaData.getString("egrp_next_activity", "");
            }
        } catch (Exception ignored) { }

        loadServerConfig();

        webView = new WebView(this);
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        webView.setWebViewClient(new WebViewClient());
        webView.addJavascriptInterface(new Bridge(), "EGRPBridge");
        setContentView(webView);
        webView.loadUrl("file:///android_asset/egrp_ui/index.html");
    }

    private void loadServerConfig() {
        try (InputStream is = getAssets().open("egrp_ui/server.json")) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[1024];
            int n;
            while ((n = is.read(buf)) != -1) bos.write(buf, 0, n);
            JSONObject obj = new JSONObject(bos.toString("UTF-8"));
            serverHost = obj.optString("host", serverHost);
            serverPort = obj.optInt("port", serverPort);
            cacheUrl = obj.optString("cacheUrl", "");
            cacheVersion = obj.optInt("cacheVersion", 1);
        } catch (Exception ignored) { }
    }

    private void sendProgress(final int pct, final String label) {
        final String safe = label.replace("'", "");
        runOnUiThread(() -> webView.evaluateJavascript(
                "window.onEgrpProgress && window.onEgrpProgress(" + pct + ", '" + safe + "');",
                null
        ));
    }

    private void writeSettingsIni(String nick) {
        try {
            File dir = new File(getExternalFilesDir(null), "SAMP");
            if (!dir.exists()) dir.mkdirs();
            File ini = new File(dir, "settings.ini");
            StringBuilder out = new StringBuilder();
            boolean hn=false, hh=false, hp=false;
            if (ini.exists()) {
                try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.FileReader(ini))) {
                    String ln;
                    while ((ln = br.readLine()) != null) {
                        String t = ln.trim().toLowerCase();
                        if (t.startsWith("name ") || t.startsWith("name=")) { out.append("name = ").append(nick).append("\n"); hn=true; }
                        else if (t.startsWith("host ") || t.startsWith("host=")) { out.append("host = ").append(serverHost).append("\n"); hh=true; }
                        else if (t.startsWith("port ") || t.startsWith("port=")) { out.append("port = ").append(serverPort).append("\n"); hp=true; }
                        else out.append(ln).append("\n");
                    }
                }
            } else { out.append("[client]\n"); }
            String res = out.toString();
            if (!hn) res = res.replace("[client]", "[client]\nname = " + nick);
            if (!hh) res = res.replace("[client]", "[client]\nhost = " + serverHost);
            if (!hp) res = res.replace("[client]", "[client]\nport = " + serverPort);
            try (FileOutputStream fos = new FileOutputStream(ini, false)) { fos.write(res.getBytes("UTF-8")); }
        } catch (Throwable ignored) {}
    }
    private void launchGame() {
        runOnUiThread(() -> {
            if (nextActivityClass == null || nextActivityClass.isEmpty()) {
                Toast.makeText(this, "Game activity not configured", Toast.LENGTH_SHORT).show();
                busy = false;
                return;
            }
            try {
                String full = nextActivityClass.startsWith(".")
                        ? getPackageName() + nextActivityClass
                        : nextActivityClass;
                SharedPreferences sp = getSharedPreferences("egrp_prefs", MODE_PRIVATE);
                String nick = sp.getString("player_nick", "").trim();
                if (nick.isEmpty() || nick.equalsIgnoreCase("New_Player") || nick.length() < 3) { Toast.makeText(this, "Please enter your Nickname first!", Toast.LENGTH_LONG).show(); busy = false; return; }
                writeSettingsIni(nick);
                Intent i = new Intent(this, Class.forName(full));
                i.putExtra("egrp_nick", nick);
                i.putExtra("egrp_host", serverHost);
                i.putExtra("egrp_port", serverPort);
                startActivity(i);
                finish();
            } catch (Exception e) {
                busy = false;
                Toast.makeText(this, "Launch failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void downloadAndExtractCache() {
        File targetDir = getExternalFilesDir(null);
        if (targetDir == null) targetDir = getFilesDir();
        File zipFile = new File(targetDir, "egrp_cache.zip");
        runOnUiThread(() -> getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON));
        try {
            android.app.DownloadManager dm = (android.app.DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            android.content.SharedPreferences prefs = getSharedPreferences("egrp_prefs", MODE_PRIVATE);
            long dmId = prefs.getLong("dm_id", -1L);
            boolean needEq = true;
            if (dmId != -1L) {
                android.database.Cursor c = dm.query(new android.app.DownloadManager.Query().setFilterById(dmId));
                if (c != null && c.moveToFirst()) {
                    int st = c.getInt(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_STATUS));
                    if (st == 2 || st == 1 || st == 4 || (st == 8 && zipFile.exists())) needEq = false;
                    c.close();
                } else if (c != null) c.close();
            }
            if (needEq) {
                if (zipFile.exists()) zipFile.delete();
                android.app.DownloadManager.Request req = new android.app.DownloadManager.Request(android.net.Uri.parse(cacheUrl));
                req.setTitle("EGRP Game Files");
                req.setDescription("Downloading Emerald Grand RP...");
                req.setNotificationVisibility(1);
                req.setAllowedOverMetered(true);
                req.setAllowedOverRoaming(true);
                req.setDestinationInExternalFilesDir(this, null, "egrp_cache.zip");
                dmId = dm.enqueue(req);
                prefs.edit().putLong("dm_id", dmId).apply();
            }
            int lp = -1;
            while (true) {
                android.database.Cursor c = dm.query(new android.app.DownloadManager.Query().setFilterById(dmId));
                if (c == null || !c.moveToFirst()) { if (c != null) c.close(); throw new Exception("Download cancelled"); }
                int st = c.getInt(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_STATUS));
                long dl = c.getLong(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                long tot = c.getLong(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                c.close();
                if (st == 8) break;
                if (st == 16) { prefs.edit().remove("dm_id").apply(); throw new Exception("Download failed (reason=" + c.getInt(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_REASON)) + ")"); }
                if (tot > 0) {
                    int pc = (int) ((dl * 70L) / tot) + 5;
                    String msg = (st==4?"PAUSED (WAITING) ":(dl/1048576)+"/"+(tot/1048576)+" MB"); if (pc != lp || st==4) { lp = pc; sendProgress(pc, msg); }
                } else { sendProgress(5, "DOWNLOADING IN BACKGROUND"); }
                Thread.sleep(1000);
            }
            prefs.edit().remove("dm_id").apply();
            sendProgress(75, "EXTRACTING GAME FILES");
            String baseCanonical = targetDir.getCanonicalPath() + File.separator;
            try (java.util.zip.ZipFile zf = new java.util.zip.ZipFile(zipFile)) {
                java.util.Enumeration<? extends java.util.zip.ZipEntry> en = zf.entries();
                int totE = Math.max(1, zf.size()), doneE = 0, lpE = -1;
                byte[] buf = new byte[131072];
                while (en.hasMoreElements()) {
                    java.util.zip.ZipEntry entry = en.nextElement();
                    String name = entry.getName().replace('\\', '/');
                    name = name.replace("emrp_map", "egrp_map");
                    if (name.startsWith("com.esamp.launcher/files/")) name = name.substring(25);
                    else if (name.startsWith("files/")) name = name.substring(6);
                    if (name.isEmpty()) { doneE++; continue; }
                    File outFile = new File(targetDir, name);
                    if (!outFile.getCanonicalPath().startsWith(baseCanonical)) { doneE++; continue; }
                    if (entry.isDirectory()) { outFile.mkdirs(); }
                    else {
                        File parent = outFile.getParentFile();
                        if (parent != null && !parent.exists()) parent.mkdirs();
                        try (InputStream is = zf.getInputStream(entry);
                             FileOutputStream fos = new FileOutputStream(outFile)) {
                            int n;
                            while ((n = is.read(buf)) != -1) fos.write(buf, 0, n);
                        }
                    }
                    doneE++;
                    int pc = 75 + (doneE * 24) / totE;
                    if (pc != lpE) { lpE = pc; sendProgress(pc, "EXTRACTING GAME FILES"); }
                }
            }
            zipFile.delete();
            getSharedPreferences("egrp_prefs", MODE_PRIVATE)
                    .edit().putInt("installed_cache_version", cacheVersion).apply();
            sendProgress(100, "ENTERING EMERALD GRAND RP");
            launchGame();
        } catch (Exception e) {
            busy = false;
            sendProgress(0, "CACHE ERROR: " + e.getMessage());
            runOnUiThread(() ->
                    Toast.makeText(this, "Cache download failed: " + e.getMessage(), Toast.LENGTH_LONG).show()
            );
        }
    }

    private class Bridge {
        @JavascriptInterface
        public void setNick(final String nick) {
            getSharedPreferences("egrp_prefs", MODE_PRIVATE)
                    .edit().putString("player_nick", nick.trim()).apply();
            writeSettingsIni(nick.trim());
            runOnUiThread(() ->
                    Toast.makeText(EgrpLauncherActivity.this, "Saved: " + nick, Toast.LENGTH_SHORT).show()
            );
        }

        @JavascriptInterface
        public void openUrl(final String u){try{startActivity(new Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(u)));}catch(Throwable ignored){}}
        @JavascriptInterface
        public void openSettings() { try{EgrpSettingsModal.show(EgrpLauncherActivity.this, serverHost, serverPort);}catch(Throwable e){runOnUiThread(()->Toast.makeText(EgrpLauncherActivity.this,"ERR: "+e,1).show());} }
        @JavascriptInterface
        public void play() {
            if (busy) return;
            busy = true;
            File texdb = new File(getExternalFilesDir(null), "texdb");
            int installed = getSharedPreferences("egrp_prefs", MODE_PRIVATE)
                    .getInt("installed_cache_version", 0);
            boolean needDownload = (cacheUrl != null && !cacheUrl.isEmpty())
                    && !new File(texdb, "gta3.img").exists();

            if (needDownload) {
                new Thread(EgrpLauncherActivity.this::downloadAndExtractCache).start();
            } else {
                sendProgress(100, "ENTERING EMERALD GRAND RP");
                launchGame();
            }
        }
    }
}
