package com.samp.mobile.egrp;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
public class EgrpUpdater {
    private static final String URL = "https://raw.githubusercontent.com/muhammadalihishamih-hub/EGRP_Client/main/update.json";
    public static void check(final Activity a) {
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(URL).openConnection();
                c.setConnectTimeout(10000); c.setReadTimeout(10000);
                BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream()));
                StringBuilder sb = new StringBuilder(); String ln;
                while ((ln = br.readLine()) != null) sb.append(ln);
                br.close();
                JSONObject j = new JSONObject(sb.toString());
                int rCode = j.optInt("versionCode", 0);
                final String ver = j.optString("versionName", "");
                final String apk = j.optString("apkUrl", "");
                final String notes = j.optString("notes", "New update ready!");
                int lCode = a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionCode;
                if (rCode > lCode && !apk.isEmpty()) {
                    try { notifyUser(a, ver, apk); } catch (Throwable ignored) {}
                    a.runOnUiThread(() -> {
                        if (a.isFinishing()) return;
                        new AlertDialog.Builder(a)
                            .setTitle("EGRP Update v" + ver)
                            .setMessage(notes + "\n\nGame files safe - no uninstall needed!")
                            .setPositiveButton("UPDATE NOW", (d, w) -> downloadApk(a, apk, ver))
                            .setNegativeButton("LATER", null)
                            .show();
                    });
                }
            } catch (Throwable ignored) {}
        }).start();
    }
    private static void notifyUser(Activity a, String ver, String apk) {
        NotificationManager nm = (NotificationManager) a.getSystemService(Context.NOTIFICATION_SERVICE);
        String ch = "egrp_upd";
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(new NotificationChannel(ch, "EGRP Updates", NotificationManager.IMPORTANCE_HIGH));
        PendingIntent pi = PendingIntent.getActivity(a, 0, new Intent(Intent.ACTION_VIEW, Uri.parse(apk)), Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        Notification.Builder nb = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(a, ch) : new Notification.Builder(a);
        nb.setSmallIcon(android.R.drawable.stat_sys_download_done).setContentTitle("EGRP Update Available (v" + ver + ")").setContentText("Tap to update without losing game files!").setAutoCancel(true).setContentIntent(pi);
        nm.notify(7331, nb.build());
    }
    private static void downloadApk(Activity a, String apk, String ver) {
        try {
            DownloadManager dm = (DownloadManager) a.getSystemService(Context.DOWNLOAD_SERVICE);
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(apk));
            r.setTitle("EGRP Update v" + ver).setDescription("Tap when done to update").setNotificationVisibility(1);
            r.setDestinationInExternalFilesDir(a, null, "EGRP_update.apk");
            dm.enqueue(r);
        } catch (Throwable t) { a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(apk))); }
    }
}
