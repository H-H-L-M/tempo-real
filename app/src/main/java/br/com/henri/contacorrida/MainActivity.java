package br.com.henri.contacorrida;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.content.SharedPreferences;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Locale;

public class MainActivity extends Activity {
    private final int background = Color.rgb(7, 9, 22);
    private final int ink = Color.rgb(244, 242, 255), muted = Color.rgb(169, 178, 205);
    private final int purple = Color.rgb(174, 80, 255);
    private final int cyan = Color.rgb(82, 245, 239), pink = Color.rgb(255, 55, 196);
    private LinearLayout root;
    private SharedPreferences prefs;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(background);
        getWindow().setNavigationBarColor(background);
        getWindow().getDecorView().setSystemUiVisibility(0);
        prefs = getSharedPreferences("driver", MODE_PRIVATE);
        buildScreen();
    }

    @Override protected void onResume() { super.onResume(); }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(16), dp(18), dp(32)); root.setBackgroundColor(background);
        scroll.addView(root); setContentView(scroll);

        LinearLayout topBar = new LinearLayout(this); topBar.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = label("‹", 34, cyan, true); back.setGravity(Gravity.CENTER); back.setIncludeFontPadding(false);
        topBar.addView(back, params(32,48)); back.setOnClickListener(v -> finish());
        TextView appTitle = label("CÁLCULO DE GANHOS", 16, ink, true); appTitle.setLetterSpacing(.07f); appTitle.setGravity(Gravity.CENTER_VERTICAL); appTitle.setIncludeFontPadding(false);
        LinearLayout.LayoutParams titleParams = params(-1,48); titleParams.leftMargin = dp(8); topBar.addView(appTitle,titleParams);
        root.addView(topBar);

        LinearLayout hero = new LinearLayout(this); hero.setOrientation(LinearLayout.VERTICAL); hero.setPadding(dp(18), dp(18), dp(18), dp(19));
        hero.setBackground(gradient(Color.rgb(36, 14, 70), Color.rgb(12, 22, 50), 22));
        hero.setElevation(dp(3)); root.addView(hero);
        TextView badge = label("PAINEL DO MOTORISTA  •  TEMPO REAL", 10, purple, true); badge.setLetterSpacing(.11f); hero.addView(badge);
        TextView title = label("Tempo R$", 35, ink, true); title.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD)); title.setShadowLayer(dp(12), 0, 0, cyan); title.setPadding(0, dp(7), 0, 0); hero.addView(title);
        TextView brand = label("ANÁLISE DE CORRIDAS", 12, pink, true); brand.setLetterSpacing(.18f); brand.setPadding(dp(2), 0, 0, 0); hero.addView(brand);
        TextView intro = label("Acompanhe ofertas ao vivo e configure suas faixas de ganho.", 14, muted, false); intro.setPadding(0, dp(10), 0, 0); hero.addView(intro);

        addThreshold("Ganho por Km", "threshold_km_low", "goal_km", 0.10, 5.00, 1.10, 2.00, "R$", "/km");
        addThreshold("Ganho por Hora", "threshold_hour_low", "goal_hour", 2, 90, 41, 60, "R$", "/hr");
        addThreshold("Nota do passageiro", "threshold_rating_low", "min_rating", 4, 5, 4.70, 4.90, "", " ★");
    }

    private TextView label(String text,int size,int color,boolean bold) { TextView t=new TextView(this); t.setText(text); t.setTextSize(size); t.setTextColor(color); if(bold)t.setTypeface(null,Typeface.BOLD); return t; }
    private LinearLayout.LayoutParams params(int w,int h) { return new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h)); }
    private int dp(float n) { return (int)(n*getResources().getDisplayMetrics().density+.5f); }
    private GradientDrawable round(int color,int radius) { GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d; }
    private GradientDrawable outline(int color,int radius,int strokeColor) { GradientDrawable d=round(color,radius);d.setStroke(dp(1),strokeColor);return d; }
    private GradientDrawable gradient(int topColor,int bottomColor,int radius) { GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{topColor,bottomColor});d.setCornerRadius(dp(radius));d.setStroke(dp(1),cyan);return d; }
    private double parsePreference(String key,String fallback) { try { return Double.parseDouble(prefs.getString(key,fallback).trim().replace(",",".")); } catch(Exception ex) { return 0; } }

    private void addThreshold(String title,String lowKey,String highKey,double min,double max,double lowDefault,double highDefault,String prefix,String suffix){
        TextView heading=label(title,15,ink,true);LinearLayout.LayoutParams hp=params(-1,-2);hp.topMargin=dp(18);root.addView(heading,hp);
        TextView values=label("",12,muted,false);values.setGravity(Gravity.CENTER);root.addView(values,params(-1,-2));
        ThresholdBar bar=new ThresholdBar(this,min,max,lowDefault,highDefault);bar.setValueFormat(prefix,suffix);LinearLayout.LayoutParams bp=params(-1,54);bp.topMargin=dp(2);root.addView(bar,bp);
        double initialHigh=highDefault;
        if("min_rating".equals(highKey)){double saved=parsePreference(highKey,"0");if(saved>0)initialHigh=saved;else if(prefs.contains("threshold_rating_high"))initialHigh=prefs.getFloat("threshold_rating_high",(float)highDefault);}
        else {String saved=prefs.getString(highKey,"");if(!saved.isEmpty()){double value=parseNumber(saved);if(value>min&&value<=max)initialHigh=value;}}
        double initialLow=Math.min(prefs.getFloat(lowKey,(float)lowDefault),initialHigh-(max-min)/100.0);bar.setThresholds(initialLow,initialHigh);
        SharedPreferences.Editor normalized=prefs.edit().putFloat(lowKey,(float)bar.getGreenLimit());
        if("min_rating".equals(highKey))normalized.putFloat("threshold_rating_high",(float)bar.getRedLimit()).putString(highKey,formatThreshold(bar.getRedLimit(),max));else normalized.putString(highKey,formatThreshold(bar.getRedLimit(),max));
        normalized.apply();
        Runnable refresh=()->values.setText("VERMELHO  "+prefix+formatThreshold(bar.getGreenLimit(),max)+suffix+"   AMARELO   "+prefix+formatThreshold(bar.getRedLimit(),max)+suffix+"  VERDE");refresh.run();
        bar.setOnThresholdChangeListener((low,high)->{
            SharedPreferences.Editor edit=prefs.edit().putFloat(lowKey,(float)low);
            if("min_rating".equals(highKey))edit.putFloat("threshold_rating_high",(float)high).putString(highKey,formatThreshold(high,max));else edit.putString(highKey,formatThreshold(high,max));
            edit.apply();refresh.run();
        });
    }
    private double parseNumber(String value){try{return Double.parseDouble(value.trim().replace("R$","").replace(" ","").replace(",","."));}catch(Exception e){return 0;}}
    private String formatThreshold(double value,double max){return max<=10?String.format(new Locale("pt","BR"),"%.2f",value):String.format(new Locale("pt","BR"),"%.0f",value);}

}
