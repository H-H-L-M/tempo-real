package br.com.henri.contacorrida;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Configurações exclusivas da câmera, separadas das configurações gerais do aplicativo. */
public class CameraSettingsActivity extends Activity {
    private static final int BG=Color.rgb(7,9,22), NAV=Color.rgb(8,24,51), CARD=Color.rgb(14,19,42), WHITE=Color.rgb(244,242,255), MUTED=Color.rgb(169,178,205), CYAN=Color.rgb(82,245,239), PURPLE=Color.rgb(174,80,255), PINK=Color.rgb(255,55,196);
    private SharedPreferences prefs;
    private LinearLayout options;

    @Override public void onCreate(Bundle state){super.onCreate(state);prefs=getSharedPreferences("driver",MODE_PRIVATE);getWindow().setStatusBarColor(NAV);getWindow().setNavigationBarColor(BG);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);LinearLayout page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);page.setPadding(dp(18),dp(10),dp(18),dp(28));page.setBackgroundColor(BG);scroll.addView(page);setContentView(scroll);
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);TextView back=text("‹",36,CYAN,true);header.addView(back,lp(44,52));back.setOnClickListener(v->finish());LinearLayout title=new LinearLayout(this);title.setOrientation(LinearLayout.VERTICAL);title.addView(text("CÂMERA SECRETA",17,WHITE,true));title.addView(text("AJUSTES DE GRAVAÇÃO",10,CYAN,true));header.addView(title);page.addView(header);
        LinearLayout hero=new LinearLayout(this);hero.setOrientation(LinearLayout.VERTICAL);hero.setPadding(dp(17),dp(16),dp(17),dp(16));hero.setBackground(gradient());LinearLayout.LayoutParams hp=lp(-1,-2);hp.topMargin=dp(8);page.addView(hero,hp);hero.addView(text("Configurações da câmera",20,WHITE,true));TextView note=text("Estas opções se aplicam à Câmera Secreta. As alterações serão usadas na próxima gravação.",13,MUTED,false);note.setPadding(0,dp(6),0,0);hero.addView(note);
        LinearLayout videos=new LinearLayout(this);videos.setGravity(Gravity.CENTER_VERTICAL);videos.setPadding(dp(15),dp(13),dp(15),dp(13));videos.setBackground(outline(CARD,16,Color.rgb(82,110,170)));LinearLayout.LayoutParams vp=lp(-1,-2);vp.topMargin=dp(14);page.addView(videos,vp);
        TextView videoIcon=text("▶",22,CYAN,true);videoIcon.setGravity(Gravity.CENTER);videos.addView(videoIcon,lp(42,42));LinearLayout videoCopy=new LinearLayout(this);videoCopy.setOrientation(LinearLayout.VERTICAL);videoCopy.setPadding(dp(11),0,0,0);videoCopy.addView(text("Vídeos gravados",16,WHITE,true));TextView videoHint=text("Ver e reproduzir gravações da Câmera Secreta",12,MUTED,false);videoHint.setPadding(0,dp(3),0,0);videoCopy.addView(videoHint);videos.addView(videoCopy,new LinearLayout.LayoutParams(0,-2,1));TextView videoArrow=text("›",30,PINK,true);videoArrow.setGravity(Gravity.CENTER);videos.addView(videoArrow,lp(28,42));videos.setOnClickListener(v->startActivity(new Intent(this,RecordedVideosActivity.class)));
        TextView section=text("GRAVAÇÃO DE VIAGEM · SOMENTE VÍDEO",13,CYAN,true);section.setLetterSpacing(.07f);LinearLayout.LayoutParams sh=lp(-1,-2);sh.topMargin=dp(22);sh.bottomMargin=dp(8);page.addView(section,sh);
        options=new LinearLayout(this);options.setOrientation(LinearLayout.VERTICAL);options.setPadding(dp(15),dp(8),dp(15),dp(8));options.setBackground(outline(CARD,18,Color.rgb(40,50,90)));page.addView(options,lp(-1,-2));
        addChoice("Lente","Câmera usada para a gravação","camera_front",new String[]{"Frontal","Traseira"},new String[]{"true","false"},"true");divider();
        addChoice("Qualidade","Resolução aproximada do vídeo","camera_quality",new String[]{"Econômica · 480p","Média · 720p","Alta · 1080p"},new String[]{"0","1","2"},"1");divider();
        addChoice("Dividir arquivos a cada","Cada parte vira um vídeo separado","camera_segment_minutes",new String[]{"1 minuto","5 minutos","10 minutos"},new String[]{"1","5","10"},"5");divider();
        addChoice("Limite de gravação","O gravador para ao atingir este tempo","camera_max_hours",new String[]{"1 hora","2 horas","4 horas","8 horas"},new String[]{"1","2","4","8"},"1");
        TextView foot=text("Os vídeos são salvos localmente na pasta Movies/Tempo R$. A gravação não captura áudio e o Android exibe uma notificação enquanto ela estiver ativa.",12,MUTED,false);foot.setPadding(dp(3),dp(10),dp(3),0);page.addView(foot);
    }
    private void addChoice(String name,String description,String key,String[] labels,String[] values,String fallback){LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.VERTICAL);row.setPadding(0,dp(10),0,dp(10));row.addView(text(name,15,WHITE,true));TextView desc=text(description,12,MUTED,false);desc.setPadding(0,dp(3),0,dp(5));row.addView(desc);LinearLayout line=new LinearLayout(this);line.setGravity(Gravity.CENTER_VERTICAL);TextView value=text(currentLabel(key,labels,values,fallback)+"   ›",14,PINK,true);line.addView(value,new LinearLayout.LayoutParams(0,dp(28),1));row.addView(line);options.addView(row,new LinearLayout.LayoutParams(-1,-2));row.setOnClickListener(v->new AlertDialog.Builder(this).setTitle(name).setItems(labels,(dialog,which)->{prefs.edit().putString(key,values[which]).apply();value.setText(labels[which]+"   ›");}).show());}
    private String currentLabel(String key,String[]labels,String[]values,String fallback){String val=prefs.getString(key,fallback);for(int i=0;i<values.length;i++)if(values[i].equals(val))return labels[i];return labels[0];}
    private void divider(){View v=new View(this);v.setBackgroundColor(Color.rgb(42,51,82));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(1));p.topMargin=dp(2);p.bottomMargin=dp(2);options.addView(v,p);}
    private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
    private LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));}
    private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
    private GradientDrawable outline(int c,int r,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(r));d.setStroke(dp(1),stroke);return d;}
    private GradientDrawable gradient(){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{Color.rgb(43,13,83),Color.rgb(9,22,54)});d.setCornerRadius(dp(18));d.setStroke(dp(1),PURPLE);return d;}
}
