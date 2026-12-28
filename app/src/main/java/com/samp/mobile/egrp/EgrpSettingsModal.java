package com.samp.mobile.egrp;
import android.app.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
public class EgrpSettingsModal {
    private static int dp(Activity a, int v){return (int)(v*a.getResources().getDisplayMetrics().density);}
    private static GradientDrawable box(int fill,int st,int r,Activity a){GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(a,r));if(st!=0)d.setStroke(dp(a,1),st);return d;}
    private static Map<String,String> readIni(File f){
        Map<String,String> m=new LinkedHashMap<>();
        if(!f.exists())return m;
        try(BufferedReader br=new BufferedReader(new FileReader(f))){String l;while((l=br.readLine())!=null){int eq=l.indexOf('=');if(eq>0)m.put(l.substring(0,eq).trim(),l.substring(eq+1).trim());}}catch(Throwable ignored){}
        return m;
    }
    private static void saveIni(File f, Map<String,String> kv){
        try{
            File p=f.getParentFile(); if(p!=null&&!p.exists())p.mkdirs();
            List<String> lines=new ArrayList<>(); Set<String> done=new HashSet<>();
            if(f.exists())try(BufferedReader br=new BufferedReader(new FileReader(f))){String l;while((l=br.readLine())!=null){
                int eq=l.indexOf('=');
                if(eq>0){String k=l.substring(0,eq).trim();if(kv.containsKey(k)){lines.add(k+" = "+kv.get(k));done.add(k);continue;}}
                lines.add(l);
            }}
            if(lines.isEmpty()){lines.add("[client]");lines.add("[gui]");}
            for(Map.Entry<String,String> e:kv.entrySet())if(!done.contains(e.getKey()))lines.add(e.getKey()+" = "+e.getValue());
            try(FileOutputStream fos=new FileOutputStream(f,false)){for(String l:lines)fos.write((l+"\n").getBytes("UTF-8"));}
        }catch(Throwable ignored){}
    }
    private static void addToggle(Activity a,LinearLayout parent,String label,boolean init,final Map<String,String> kv,final String key,final boolean boolText){
        LinearLayout r=new LinearLayout(a);r.setOrientation(0);r.setGravity(Gravity.CENTER_VERTICAL);r.setPadding(0,dp(a,8),0,dp(a,8));
        TextView t=new TextView(a);t.setText(label);t.setTextColor(Color.WHITE);t.setTextSize(13);r.addView(t,new LinearLayout.LayoutParams(0,-2,1f));
        Switch sw=new Switch(a);sw.setChecked(init);
        sw.setOnCheckedChangeListener((b,chk)->kv.put(key,boolText?(chk?"true":"false"):(chk?"1":"0")));
        r.addView(sw);parent.addView(r);
    }
    private static void addSlider(Activity a,LinearLayout parent,String label,int val,int min,int max,final Map<String,String> kv,final String key,final boolean isFloat){
        LinearLayout h=new LinearLayout(a);h.setOrientation(0);h.setPadding(0,dp(a,8),0,dp(a,2));
        TextView t=new TextView(a);t.setText(label);t.setTextColor(0xFFCBD5E1);t.setTextSize(12);h.addView(t,new LinearLayout.LayoutParams(0,-2,1f));
        final TextView tv=new TextView(a);tv.setText(String.valueOf(val));tv.setTextColor(0xFF00E676);tv.setTextSize(12);tv.setTypeface(null,Typeface.BOLD);h.addView(tv);
        parent.addView(h);
        SeekBar sb=new SeekBar(a);sb.setMax(Math.max(1,max-min));sb.setProgress(Math.max(0,Math.min(max-min,val-min)));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int p,boolean u){int nv=min+p;tv.setText(String.valueOf(nv));kv.put(key,isFloat?(nv+".0"):String.valueOf(nv));}
            public void onStartTrackingTouch(SeekBar s){} public void onStopTrackingTouch(SeekBar s){}
        });
        parent.addView(sb);
    }
    public static void show(final Activity a, final String host, final int port){
        a.runOnUiThread(()->{
            final File ini=new File(new File(a.getExternalFilesDir(null),"SAMP"),"settings.ini");
            final Map<String,String> m=readIni(ini);
            final Map<String,String> kv=new LinkedHashMap<>();
            int gfx=3; try{gfx=Integer.parseInt(m.getOrDefault("Graphics","3"));}catch(Throwable ignored){}
            boolean aim=!"0".equals(m.getOrDefault("autoaim","1"));
            boolean kbd=!"0".equals(m.getOrDefault("androidkeyboard","1"));
            boolean vc=!"false".equalsIgnoreCase(m.getOrDefault("VoiceChatEnable","true"));
            int fs=15; try{fs=(int)Float.parseFloat(m.getOrDefault("FontSize","15.0"));}catch(Throwable ignored){}
            int cl=4; try{cl=Integer.parseInt(m.getOrDefault("ChatLines","4"));}catch(Throwable ignored){}
            int cw=726; try{cw=(int)Float.parseFloat(m.getOrDefault("ChatSizeX","726.0"));}catch(Throwable ignored){}
            int ch=100; try{ch=(int)Float.parseFloat(m.getOrDefault("ChatSizeY","100.0"));}catch(Throwable ignored){}
            int cx=170; try{cx=(int)Float.parseFloat(m.getOrDefault("ChatPosX","170.0"));}catch(Throwable ignored){}
            int cy=25; try{cy=(int)Float.parseFloat(m.getOrDefault("ChatPosY","25.0"));}catch(Throwable ignored){}
            final Dialog dlg=new Dialog(a,android.R.style.Theme_Black_NoTitleBar_Fullscreen);
            LinearLayout root=new LinearLayout(a);root.setOrientation(1);root.setBackgroundColor(0xFF070F0C);
            LinearLayout top=new LinearLayout(a);top.setOrientation(0);top.setGravity(Gravity.CENTER_VERTICAL);top.setPadding(dp(a,16),dp(a,12),dp(a,16),dp(a,12));top.setBackgroundColor(0xFF0D1B15);
            TextView ttl=new TextView(a);ttl.setText("EGRP SETTINGS");ttl.setTextColor(0xFF00E676);ttl.setTextSize(16);ttl.setTypeface(null,Typeface.BOLD);top.addView(ttl,new LinearLayout.LayoutParams(0,-2,1f));
            Button save=new Button(a);save.setText("SAVE");save.setTextColor(0xFF04140D);save.setTypeface(null,Typeface.BOLD);save.setBackground(box(0xFF00E676,0,8,a));save.setOnClickListener(v->{saveIni(ini,kv);Toast.makeText(a,"Settings Saved!",0).show();dlg.dismiss();});
            top.addView(save,new LinearLayout.LayoutParams(dp(a,88),dp(a,36)));
            Button close=new Button(a);close.setText("X");close.setTextColor(Color.WHITE);close.setBackground(box(0xFF1F352B,0,8,a));close.setOnClickListener(v->dlg.dismiss());
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(dp(a,42),dp(a,36));cp.leftMargin=dp(a,8);top.addView(close,cp);
            root.addView(top);
            ScrollView sv=new ScrollView(a);LinearLayout body=new LinearLayout(a);body.setOrientation(1);body.setPadding(dp(a,18),dp(a,12),dp(a,18),dp(a,24));
            LinearLayout gCard=new LinearLayout(a);gCard.setOrientation(1);gCard.setPadding(dp(a,14),dp(a,12),dp(a,14),dp(a,12));gCard.setBackground(box(0xFF0E1B16,0xFF1F3D31,12,a));
            addSlider(a,gCard,"Graphics (0=Low, 3=High)",gfx,0,3,kv,"Graphics",false);
            addToggle(a,gCard,"Auto Aim",aim,kv,"autoaim",false);
            addToggle(a,gCard,"Android System Keyboard",kbd,kv,"androidkeyboard",false);
            addToggle(a,gCard,"Voice Chat (SampVoice)",vc,kv,"VoiceChatEnable",true);
            body.addView(gCard);
            LinearLayout cCard=new LinearLayout(a);cCard.setOrientation(1);cCard.setPadding(dp(a,14),dp(a,12),dp(a,14),dp(a,12));cCard.setBackground(box(0xFF0E1B16,0xFF1F3D31,12,a));
            LinearLayout.LayoutParams ccLp=new LinearLayout.LayoutParams(-1,-2);ccLp.topMargin=dp(a,12);
            addSlider(a,cCard,"Chat Font Size",fs,10,26,kv,"FontSize",true);
            addSlider(a,cCard,"Chat Lines",cl,4,12,kv,"ChatLines",false);
            addSlider(a,cCard,"Chat Box Width",cw,400,1100,kv,"ChatSizeX",true);
            addSlider(a,cCard,"Chat Box Height",ch,60,280,kv,"ChatSizeY",true);
            addSlider(a,cCard,"Chat Pos X",cx,0,400,kv,"ChatPosX",true);
            addSlider(a,cCard,"Chat Pos Y",cy,0,250,kv,"ChatPosY",true);
            body.addView(cCard,ccLp);
            Button rst=new Button(a);rst.setText("RESET SETTINGS TO DEFAULT");rst.setTextColor(0xFFFCA5A5);rst.setBackground(box(0xFF2B1618,0xFF7F1D1D,10,a));
            LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,dp(a,44));rp.topMargin=dp(a,14);
            rst.setOnClickListener(v->{kv.put("Graphics","3");kv.put("autoaim","1");kv.put("androidkeyboard","1");kv.put("VoiceChatEnable","true");kv.put("FontSize","15.0");kv.put("ChatLines","4");kv.put("ChatSizeX","726.0");kv.put("ChatSizeY","100.0");kv.put("ChatPosX","170.0");kv.put("ChatPosY","25.0");saveIni(ini,kv);Toast.makeText(a,"Reset to Default!",0).show();dlg.dismiss();});
            body.addView(rst,rp);
            sv.addView(body);root.addView(sv,new LinearLayout.LayoutParams(-1,0,1f));
            dlg.setContentView(root);dlg.show();
        });
    }
}
