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
                String nick = sp.getString("player_nick", "New_Player");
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
        File zipFile = new File(getCacheDir(), "egrp_cache.zip");
        runOnUiThread(() -> getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON));
        try {
            long total = -1;
            Exception lastErr = null;
            boolean ok = false;
            for (int t = 0; t < 8; t++) {
                try {
                    long ex = zipFile.exists() ? zipFile.length() : 0L;
                    HttpURLConnection c = (HttpURLConnection) new URL(cacheUrl).openConnection();
                    c.setInstanceFollowRedirects(true);
                    c.setConnectTimeout(30000);
                    c.setReadTimeout(60000);
                    if (ex > 0) c.setRequestProperty("Range", "bytes=" + ex + "-");
                    c.connect();
                    int code = c.getResponseCode();
                    if (code == 416) { ok = true; break; }
                    boolean app = (code == 206);
                    if (!app) ex = 0;
                    long cl = c.getContentLengthLong();
                    if (cl > 0) total = app ? ex + cl : cl;
                    long rd = ex;
                    int lp = -1, n;
                    byte[] bf = new byte[131072];
                    try (InputStream in = new BufferedInputStream(c.getInputStream(), 131072);
                         FileOutputStream out = new FileOutputStream(zipFile, app)) {
                        while ((n = in.read(bf)) != -1) {
                            out.write(bf, 0, n);
                            rd += n;
                            if (total > 0) {
                                int pc = (int) ((rd * 70L) / total) + 5;
                                if (pc != lp) { lp = pc; sendProgress(pc, "DOWNLOADING GAME FILES"); }
                            }
                        }
                    }
                    if (total <= 0 || rd >= total) { ok = true; break; }
                } catch (Exception e) { lastErr = e; Thread.sleep(2500); }
            }
            if (!ok) throw lastErr != null ? lastErr : new Exception("Download incomplete");
            sendProgress(75, "EXTRACTING GAME FILES");
            String baseCanonical = targetDir.getCanonicalPath() + File.separator;
            try (ZipInputStream zis = new ZipInputStream(new BufferedInputStream(new FileInputStream(zipFile)))) {
                ZipEntry entry;
                byte[] buf = new byte[16384];
                while ((entry = zis.getNextEntry()) != null) {
                    File outFile = new File(targetDir, entry.getName());
                    if (!outFile.getCanonicalPath().startsWith(baseCanonical)) continue;
                    if (entry.isDirectory()) {
                        outFile.mkdirs();
                    } else {
                        File parent = outFile.getParentFile();
                        if (parent != null && !parent.exists()) parent.mkdirs();
                        try (BufferedOutputStream bos = new BufferedOutputStream(new FileOutputStream(outFile))) {
                            int n;
                            while ((n = zis.read(buf)) != -1) bos.write(buf, 0, n);
                        }
                    }
                    zis.closeEntry();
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
                    .edit().putString("player_nick", nick).apply();
            runOnUiThread(() ->
                    Toast.makeText(EgrpLauncherActivity.this, "Saved: " + nick, Toast.LENGTH_SHORT).show()
            );
        }

        @JavascriptInterface
        public void play() {
            if (busy) return;
            busy = true;
            File texdb = new File(getExternalFilesDir(null), "texdb");
            int installed = getSharedPreferences("egrp_prefs", MODE_PRIVATE)
                    .getInt("installed_cache_version", 0);
            boolean needDownload = (cacheUrl != null && !cacheUrl.isEmpty())
                    && !texdb.exists();

            if (needDownload) {
                new Thread(EgrpLauncherActivity.this::downloadAndExtractCache).start();
            } else {
                sendProgress(100, "ENTERING EMERALD GRAND RP");
                launchGame();
            }
        }
    }
}
