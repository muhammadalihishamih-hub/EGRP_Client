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

public class EgrpLauncherActivity extends Activity {
    private WebView webView;
    private String nextActivityClass = "";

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

    private class Bridge {
        @JavascriptInterface
        public void setNick(final String nick) {
            SharedPreferences sp = getSharedPreferences("egrp_prefs", MODE_PRIVATE);
            sp.edit().putString("player_nick", nick).apply();
            runOnUiThread(() ->
                    Toast.makeText(EgrpLauncherActivity.this, "Saved: " + nick, Toast.LENGTH_SHORT).show()
            );
        }

        @JavascriptInterface
        public void play() {
            runOnUiThread(() -> {
                if (nextActivityClass == null || nextActivityClass.isEmpty()) {
                    Toast.makeText(EgrpLauncherActivity.this, "Game activity not set", Toast.LENGTH_SHORT).show();
                    return;
                }
                try {
                    String full = nextActivityClass.startsWith(".")
                            ? getPackageName() + nextActivityClass
                            : nextActivityClass;
                    Intent i = new Intent(EgrpLauncherActivity.this, Class.forName(full));
                    startActivity(i);
                    finish();
                } catch (Exception e) {
                    Toast.makeText(EgrpLauncherActivity.this, "Launch failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            });
        }
    }
}
