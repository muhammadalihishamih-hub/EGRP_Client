package com.samp.mobile.game.ui.dialog;
import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.*;
import android.widget.*;
public class EgrpAuthOverlay {
    private static View root;
    private static int dp(Activity a, int v) { return (int)(v * a.getResources().getDisplayMetrics().density); }
    private static GradientDrawable bg(int fill, int stroke, int sw, int r) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill); d.setCornerRadius(r);
        if (stroke != 0 && sw > 0) d.setStroke(sw, stroke);
        return d;
    }
    public static void hide() {
        if (root != null) {
            View v = root; root = null;
            if (v.getParent() instanceof ViewGroup) ((ViewGroup)v.getParent()).removeView(v);
        }
    }
    private static Activity unwrapActivity(android.content.Context ctx) {
        while (ctx instanceof android.content.ContextWrapper) {
            if (ctx instanceof Activity) return (Activity) ctx;
            ctx = ((android.content.ContextWrapper) ctx).getBaseContext();
        }
        return null;
    }

    public static void show(final DialogManager dm, final boolean isReg, final String msg) {
        if (dm == null || dm.mMainLayout == null) return;
        final Activity a = unwrapActivity(dm.mMainLayout.getContext());
        if (a == null || a.isFinishing()) return;
        a.runOnUiThread(() -> {
            hide();
            final SharedPreferences sp = a.getSharedPreferences("egrp_auth", 0);
            FrameLayout wrap = new FrameLayout(a);
            wrap.setBackgroundColor(0xD8040A07);
            wrap.setClickable(true);
            LinearLayout card = new LinearLayout(a);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER_HORIZONTAL);
            card.setPadding(dp(a,24), dp(a,20), dp(a,24), dp(a,18));
            card.setBackground(bg(0xF00B1511, 0xFF00E676, dp(a,2), dp(a,18)));
            TextView pill = new TextView(a);
            pill.setText(isReg ? "CREATE ACCOUNT" : "SIGN IN");
            pill.setTextColor(0xFF00E676); pill.setTextSize(10);
            pill.setTypeface(null, Typeface.BOLD);
            pill.setPadding(dp(a,10), dp(a,4), dp(a,10), dp(a,4));
            pill.setBackground(bg(0x3300E676, 0x6600E676, dp(a,1), dp(a,20)));
            card.addView(pill);
            TextView title = new TextView(a);
            title.setText("EMERALD GRAND RP");
            title.setTextColor(Color.WHITE); title.setTextSize(18);
            title.setTypeface(null, Typeface.BOLD);
            title.setPadding(0, dp(a,8), 0, dp(a,2));
            card.addView(title);
            TextView sub = new TextView(a);
            sub.setText("\u25CF SERVER #733 ONLINE");
            sub.setTextColor(0xFF34D399); sub.setTextSize(10);
            sub.setPadding(0, 0, 0, dp(a,12));
            card.addView(sub);
            LinearLayout pRow = new LinearLayout(a);
            pRow.setOrientation(LinearLayout.HORIZONTAL);
            pRow.setGravity(Gravity.CENTER_VERTICAL);
            pRow.setBackground(bg(0xFF13221C, 0xFF1F3D31, dp(a,1), dp(a,10)));
            pRow.setPadding(dp(a,12), dp(a,2), dp(a,8), dp(a,2));
            final EditText et = new EditText(a);
            et.setHint(isReg ? "Create password" : "Enter password");
            et.setHintTextColor(0xFF6B8E7F);
            et.setTextColor(Color.WHITE); et.setTextSize(14);
            et.setBackgroundColor(Color.TRANSPARENT);
            et.setSingleLine(true);
            et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            if (!isReg && sp.getBoolean("rem", true)) et.setText(sp.getString("pw", ""));
            LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            pRow.addView(et, ep);
            final TextView eye = new TextView(a);
            eye.setText("SHOW"); eye.setTextColor(0xFF00E676); eye.setTextSize(11);
            eye.setTypeface(null, Typeface.BOLD);
            eye.setPadding(dp(a,8), dp(a,6), dp(a,8), dp(a,6));
            final boolean[] vis = {false};
            eye.setOnClickListener(v -> {
                vis[0] = !vis[0];
                et.setInputType(InputType.TYPE_CLASS_TEXT | (vis[0] ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD : InputType.TYPE_TEXT_VARIATION_PASSWORD));
                et.setSelection(et.getText().length());
                eye.setText(vis[0] ? "HIDE" : "SHOW");
            });
            pRow.addView(eye);
            card.addView(pRow, new LinearLayout.LayoutParams(dp(a,290), dp(a,46)));
            final CheckBox cb = new CheckBox(a);
            cb.setText("Save login"); cb.setTextColor(0xFFB7D4C8); cb.setTextSize(12);
            cb.setChecked(sp.getBoolean("rem", true));
            LinearLayout.LayoutParams cbp = new LinearLayout.LayoutParams(dp(a,290), LinearLayout.LayoutParams.WRAP_CONTENT);
            cbp.topMargin = dp(a,6); cbp.bottomMargin = dp(a,10);
            card.addView(cb, cbp);
            Button go = new Button(a);
            go.setText(isReg ? "JOIN EGRP" : "ENTER CITY");
            go.setTextColor(0xFF04140D); go.setTextSize(14);
            go.setTypeface(null, Typeface.BOLD);
            go.setBackground(bg(0xFF00E676, 0, 0, dp(a,10)));
            go.setOnClickListener(v -> {
                String pw = et.getText().toString();
                if (cb.isChecked()) sp.edit().putBoolean("rem", true).putString("pw", pw).apply();
                else sp.edit().putBoolean("rem", false).remove("pw").apply();
                hide();
                dm.SendDialogResponse(1, -1, pw);
            });
            card.addView(go, new LinearLayout.LayoutParams(dp(a,290), dp(a,44)));
            TextView ex = new TextView(a);
            ex.setText("EXIT   |   discord.gg/egrp");
            ex.setTextColor(0xFF6B8E7F); ex.setTextSize(11);
            ex.setPadding(0, dp(a,12), 0, 0);
            ex.setOnClickListener(v -> { hide(); dm.SendDialogResponse(0, -1, ""); });
            card.addView(ex);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
            wrap.addView(card, lp);
            ((ViewGroup)a.findViewById(android.R.id.content)).addView(wrap, new ViewGroup.LayoutParams(-1,-1));
            root = wrap;
        });
    }
}
