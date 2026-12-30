package com.samp.mobile.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

/**
 * EGRP v.2 In-App Auto-Updater (Life City style)
 * Checks update.json -> shows dark update card -> downloads APK with MB progress -> launches Android installer.
 */
public final class AppUpdater {

    // Must match your HuggingFace repo URL (same base as server.json cacheUrl)
    public static final String UPDATE_JSON_URL =
            "https://huggingface.co/datasets/Egrp-rp/egrp-files/resolve/main/update.json";

    private static final String APK_FILENAME = "egrp_update.apk";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static boolean alreadyChecked = false;

    private AppUpdater() {}

    public static void checkForUpdate(final Activity activity) {
        if (activity == null || activity.isFinishing() || alreadyChecked) return;
        alreadyChecked = true;

        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                String bust = UPDATE_JSON_URL + (UPDATE_JSON_URL.contains("?") ? "&" : "?") + "t=" + System.currentTimeMillis();
                URL url = new URL(bust);
                conn = (HttpURLConnection) url.openConnection();
                conn.setInstanceFollowRedirects(true);
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(8000);
                conn.setUseCaches(false);
                conn.setRequestMethod("GET");

                if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) return;

                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                }

                JSONObject json = new JSONObject(sb.toString());
                final int latestCode = json.optInt("versionCode", 0);
                final String latestName = json.optString("versionName", "");
                final String changelog = json.optString("changelog",
                        "New update available. Game files do not need to be re-downloaded.");
                final String apkUrl = json.optString("apkUrl", "");
                final boolean force = json.optBoolean("force", false);

                if (apkUrl.isEmpty() || latestCode <= getCurrentVersionCode(activity)) return;

                MAIN.post(() -> {
                    if (!activity.isFinishing() && !activity.isDestroyed()) {
                        showUpdateDialog(activity, latestName, changelog, apkUrl, force);
                    }
                });
            } catch (Exception ignored) {
                // Fail silently when offline or update.json is missing
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    @SuppressWarnings("deprecation")
    private static int getCurrentVersionCode(Activity activity) {
        try {
            PackageInfo pInfo = activity.getPackageManager()
                    .getPackageInfo(activity.getPackageName(), 0);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                return (int) pInfo.getLongVersionCode();
            }
            return pInfo.versionCode;
        } catch (PackageManager.NameNotFoundException e) {
            return 0;
        }
    }

    private static int dp(Activity a, int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, a.getResources().getDisplayMetrics()));
    }

    private static GradientDrawable roundedBg(int fillColor, int strokeColor, int radiusPx) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        gd.setCornerRadius(radiusPx);
        gd.setStroke(2, strokeColor);
        return gd;
    }

    private static void showUpdateDialog(final Activity activity,
                                         final String versionName,
                                         final String changelog,
                                         final String apkUrl,
                                         final boolean force) {
        final LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(activity, 20);
        root.setPadding(pad, pad, pad, pad);
        root.setBackground(roundedBg(Color.parseColor("#E614161D"), Color.parseColor("#FF4A5060"), dp(activity, 14)));

        final TextView title = new TextView(activity);
        title.setText(versionName.isEmpty() ? "Update available" : "Update available (v" + versionName + ")");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);

        final TextView message = new TextView(activity);
        message.setText(changelog);
        message.setTextColor(Color.parseColor("#FFD2D6E0"));
        message.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        LinearLayout.LayoutParams msgLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        msgLp.topMargin = dp(activity, 10);
        root.addView(message, msgLp);

        final ProgressBar progressBar = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setProgress(0);
        progressBar.setVisibility(View.GONE);
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(activity, 10));
        pbLp.topMargin = dp(activity, 14);
        root.addView(progressBar, pbLp);

        final TextView progressText = new TextView(activity);
        progressText.setTextColor(Color.parseColor("#FFB8C0D0"));
        progressText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        progressText.setVisibility(View.GONE);
        LinearLayout.LayoutParams ptLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ptLp.topMargin = dp(activity, 6);
        root.addView(progressText, ptLp);

        final LinearLayout btnRow = new LinearLayout(activity);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(activity, 18);

        final Button laterBtn = new Button(activity);
        laterBtn.setText("LATER");
        laterBtn.setTextColor(Color.parseColor("#FFC8CDD8"));
        laterBtn.setBackground(roundedBg(Color.parseColor("#FF20242E"), Color.parseColor("#FF3C4252"), dp(activity, 8)));
        LinearLayout.LayoutParams laterLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(activity, 40));
        laterLp.rightMargin = dp(activity, 10);
        if (!force) {
            btnRow.addView(laterBtn, laterLp);
        }

        final Button actionBtn = new Button(activity);
        actionBtn.setText("DOWNLOAD UPDATE");
        actionBtn.setTextColor(Color.WHITE);
        actionBtn.setTypeface(null, Typeface.BOLD);
        int hPad = dp(activity, 16);
        actionBtn.setPadding(hPad, 0, hPad, 0);
        actionBtn.setBackground(roundedBg(Color.parseColor("#FF1F7A4C"), Color.parseColor("#FF34B374"), dp(activity, 8)));
        LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(activity, 40));
        btnRow.addView(actionBtn, actLp);

        root.addView(btnRow, rowLp);

        final AlertDialog dialog = new AlertDialog.Builder(activity)
                .setView(root)
                .setCancelable(!force)
                .create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        laterBtn.setOnClickListener(v -> dialog.dismiss());

        actionBtn.setOnClickListener(v -> {
            if (!canInstallUnknownApps(activity)) {
                Toast.makeText(activity, "Allow 'Install unknown apps' for EGRP, then tap again.", Toast.LENGTH_LONG).show();
                openInstallPermissionSettings(activity);
                return;
            }
            actionBtn.setEnabled(false);
            laterBtn.setVisibility(View.GONE);
            title.setText("Downloading update");
            message.setVisibility(View.GONE);
            progressBar.setVisibility(View.VISIBLE);
            progressText.setVisibility(View.VISIBLE);
            progressText.setText("0%  •  Connecting...");
            startDownload(activity, apkUrl, title, message, progressBar, progressText, actionBtn);
        });

        dialog.show();
    }

    private static boolean canInstallUnknownApps(Activity activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return activity.getPackageManager().canRequestPackageInstalls();
        }
        return true;
    }

    private static void openInstallPermissionSettings(Activity activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + activity.getPackageName()));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(intent);
        }
    }

    private static void startDownload(final Activity activity,
                                      final String apkUrl,
                                      final TextView title,
                                      final TextView message,
                                      final ProgressBar progressBar,
                                      final TextView progressText,
                                      final Button actionBtn) {
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                File dir = activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                if (dir == null) dir = activity.getCacheDir();
                if (!dir.exists()) dir.mkdirs();
                final File outFile = new File(dir, APK_FILENAME);
                if (outFile.exists()) outFile.delete();

                URL url = new URL(apkUrl);
                conn = (HttpURLConnection) url.openConnection();
                conn.setInstanceFollowRedirects(true);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);
                conn.connect();

                int code = conn.getResponseCode();
                if (code != HttpURLConnection.HTTP_OK) {
                    throw new Exception("HTTP " + code);
                }

                final long totalBytes = conn.getContentLengthLong();
                long downloaded = 0;
                long lastUiUpdate = 0;
                byte[] buffer = new byte[16384];

                try (InputStream in = new BufferedInputStream(conn.getInputStream());
                     FileOutputStream out = new FileOutputStream(outFile)) {
                    int n;
                    while ((n = in.read(buffer)) != -1) {
                        out.write(buffer, 0, n);
                        downloaded += n;
                        long now = System.currentTimeMillis();
                        if (now - lastUiUpdate >= 120) {
                            lastUiUpdate = now;
                            final long done = downloaded;
                            final int pct = totalBytes > 0 ? (int) ((done * 100L) / totalBytes) : 0;
                            final double doneMb = done / (1024.0 * 1024.0);
                            final double totalMb = totalBytes > 0 ? totalBytes / (1024.0 * 1024.0) : 0;
                            MAIN.post(() -> {
                                progressBar.setIndeterminate(totalBytes <= 0);
                                progressBar.setProgress(pct);
                                if (totalBytes > 0) {
                                    progressText.setText(String.format(Locale.US,
                                            "%d%%  •  %.1f / %.1f MiB", pct, doneMb, totalMb));
                                } else {
                                    progressText.setText(String.format(Locale.US, "%.1f MiB downloaded", doneMb));
                                }
                            });
                        }
                    }
                    out.flush();
                }

                MAIN.post(() -> {
                    progressBar.setVisibility(View.GONE);
                    progressText.setVisibility(View.GONE);
                    title.setText("Update downloaded");
                    message.setText("Confirm the installation on Android.");
                    message.setVisibility(View.VISIBLE);
                    actionBtn.setText("INSTALL UPDATE");
                    actionBtn.setEnabled(true);
                    actionBtn.setOnClickListener(v -> installApk(activity, outFile));
                });

            } catch (Exception e) {
                final String err = e.getMessage() != null ? e.getMessage() : "Download failed";
                MAIN.post(() -> {
                    progressBar.setVisibility(View.GONE);
                    progressText.setVisibility(View.GONE);
                    title.setText("Update failed");
                    message.setText("Error: " + err);
                    message.setVisibility(View.VISIBLE);
                    actionBtn.setText("RETRY");
                    actionBtn.setEnabled(true);
                    actionBtn.setOnClickListener(v -> {
                        actionBtn.setEnabled(false);
                        title.setText("Downloading update");
                        message.setVisibility(View.GONE);
                        progressBar.setVisibility(View.VISIBLE);
                        progressText.setVisibility(View.VISIBLE);
                        startDownload(activity, apkUrl, title, message, progressBar, progressText, actionBtn);
                    });
                });
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    private static void installApk(Activity activity, File apkFile) {
        if (!canInstallUnknownApps(activity)) {
            openInstallPermissionSettings(activity);
            return;
        }
        String authority = activity.getPackageName() + ".egrp.fileprovider";
        Uri uri = FileProvider.getUriForFile(activity, authority, apkFile);
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uri, "application/vnd.android.package-archive");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        activity.startActivity(intent);
    }
}
