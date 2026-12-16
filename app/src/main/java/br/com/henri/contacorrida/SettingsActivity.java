package br.com.henri.contacorrida;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Locale;

/** Configurações de avaliação de corridas, alertas e aparência escolhidas pelo usuário. */
public class SettingsActivity extends Activity {
    private static final int BG=Color.rgb(7,9,22), CARD=Color.rgb(14,19,42), FIELD=Color.rgb(18,25,51);
    private static final int WHITE=Color.rgb(244,242,255), MUTED=Color.rgb(169,178,205), CYAN=Color.rgb(82,245,239);
    private static final int PURPLE=Color.rgb(174,80,255), PINK=Color.rgb(255,55,196);
    private SharedPreferences prefs;
    private LinearLayout root;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b); getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
        prefs=getSharedPreferences("driver",MODE_PRIVATE);
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true); root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(dp(18),dp(10),dp(18),dp(32)); root.setBackgroundColor(BG); scroll.addView(root); setContentView(scroll);
        LinearLayout bar=new LinearLayout(this); bar.setGravity(Gravity.CENTER_VERTICAL); TextView back=text("‹",36,CYAN,true); bar.addView(back,lp(42,54)); back.setOnClickListener(v->finish());
        TextView title=text("AJUSTES DO PILOTO",17,WHITE,true); title.setLetterSpacing(.09f); bar.addView(title); root.addView(bar);
        LinearLayout hero=new LinearLayout(this); hero.setOrientation(LinearLayout.VERTICAL); hero.setPadding(dp(18),dp(18),dp(18),dp(18)); hero.setBackground(gradient(Color.rgb(43,13,83),Color.rgb(9,22,54),20));
        TextView brand=text("TEMPO R$",22,CYAN,true); brand.setShadowLayer(dp(10),0,0,PURPLE); hero.addView(brand); TextView intro=text("Ajuste o que o app acompanha e como apresenta cada corrida.",13,MUTED,false); intro.setPadding(0,dp(6),0,0); hero.addView(intro); LinearLayout.LayoutParams hp=lp(-1,-2);hp.topMargin=dp(6);root.addView(hero,hp);

        section("Aplicativos monitorados"); card(); addToggle("Uber Driver","Avisar quando aparecer uma possível oferta", "monitor_uber",true); divider(); addToggle("99 Motorista","Avisar quando aparecer uma possível oferta", "monitor_99",true); divider(); addToggle("Tempo Real · simulador","Apitar ofertas fictícias para testar o leitor", "monitor_test_app",true);
        hint("O monitor lê somente a tela visível do aplicativo selecionado. Ele não aceita nem recusa corridas.");

        section("Botão flutuante"); card(); addToggle("Mostrar botão rápido","Atalho para abrir o Tempo R$ sobre os apps de motorista", "floating_enabled",false); addChoice("Tamanho","Escolha pequeno, médio ou grande","floating_size",new String[]{"Pequeno","Médio","Grande"},new String[]{"small","medium","large"},"medium"); divider(); addChoice("Posição na tela","Lado em que o botão aparece","floating_position",new String[]{"Direita","Esquerda"},new String[]{"right","left"},"right"); divider(); addSeek("Opacidade do botão", "floating_opacity", 20,100,"%");
        hint("O atalho usa a permissão do serviço de acessibilidade já ativado no aparelho.");

        section("Alertas"); card(); addToggle("Notificação de texto","Mostrar uma notificação do sistema ao detectar oferta", "notifications_enabled",false); divider(); addToggle("Resumo por voz","Falar o nome do app quando uma oferta for detectada", "voice_enabled",false); divider(); addSeek("Intervalo entre avisos", "alert_cooldown", 5,60," s"); Button test=button("TESTAR NOTIFICAÇÃO",false); add(test,lp(-1,48)); test.setOnClickListener(v->{OfferWatchService.postTestNotification(this);Toast.makeText(this,"Confira a barra de notificações.",Toast.LENGTH_SHORT).show();});

        section("Captura automática da oferta"); card(); addToggle("Salvar imagem detectada","Guarda a tela da oferta em Imagens/Tempo R$", "save_screenshot",false); hint("As imagens são salvas localmente no aparelho quando o detector identifica uma oferta.");

        section("Aparência do resumo"); card(); addSeek("Tamanho da fonte", "result_size", 13,22," sp"); divider(); addSeek("Opacidade do cartão", "result_opacity", 35,100,"%"); divider(); addSeek("Tempo do card na tela", "overlay_duration", 3,120," s"); divider(); addSeek("Tempo para estabilizar a leitura", "offer_read_grace", 1,30," s"); hint("Mantém o card visível durante atualizações passageiras da tela, dando mais tempo para o app ler os detalhes."); divider(); addChoice("Ordem das métricas","Escolha o que aparece primeiro no resultado","metric_order",new String[]{"Líquido • por km • por hora","Por hora • líquido • por km","Por km • por hora • líquido"},new String[]{"net_km_hour","hour_net_km","km_hour_net"},"net_km_hour"); divider(); addToggle("Mostrar valores brutos","Exibir também R$/km e R$/h brutos", "show_gross",true); divider(); addToggle("Mostrar custo estimado","Exibir custo total do veículo na avaliação", "show_cost",true);
        Button androidSettings=button("CONFIGURAR AVISO NO ANDROID",false); LinearLayout.LayoutParams asp=lp(-1,48);asp.topMargin=dp(24);add(androidSettings,asp);androidSettings.setOnClickListener(v->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
    }

    private void addToggle(String name,String description,String key,boolean fallback){LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);TextView labels=text(name+"\n"+description,15,WHITE,true);labels.setLineSpacing(dp(2),1);row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));Switch sw=new Switch(this);sw.setButtonTintList(android.content.res.ColorStateList.valueOf(CYAN));sw.setChecked(prefs.getBoolean(key,fallback));row.addView(sw);add(row,lp(-1,-2));sw.setOnCheckedChangeListener((b,on)->{prefs.edit().putBoolean(key,on).apply();if(key.equals("floating_enabled")){sendUpdate();if(on&&!accessibilityEnabled())startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));}});}
    private boolean accessibilityEnabled(){String raw=android.provider.Settings.Secure.getString(getContentResolver(),android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);if(raw==null)return false;android.content.ComponentName service=new android.content.ComponentName(this,OfferWatchService.class);String full=service.flattenToString(),shortName=service.flattenToShortString();for(String item:raw.split(":")){String enabled=item.trim();if(enabled.equalsIgnoreCase(full)||enabled.equalsIgnoreCase(shortName))return true;}return false;}
    private void addChoice(String title,String desc,String key,String[]labels,String[]values,String fallback){LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setOrientation(LinearLayout.VERTICAL);String current=prefs.getString(key,fallback);int index=0;for(int i=0;i<values.length;i++)if(values[i].equals(current))index=i;TextView value=text(labels[index]+"   ›",14,PINK,true);row.addView(text(title,14,WHITE,true));row.addView(text(desc,12,MUTED,false));value.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);LinearLayout line=new LinearLayout(this);line.setGravity(Gravity.CENTER_VERTICAL);line.addView(value,new LinearLayout.LayoutParams(0,dp(28),1));row.addView(line);row.setPadding(0,dp(6),0,dp(6));add(row,lp(-1,-2));row.setOnClickListener(v->new AlertDialog.Builder(this).setTitle(title).setItems(labels,(d,which)->{android.content.SharedPreferences.Editor editor=prefs.edit().putString(key,values[which]);if(key.equals("floating_size"))editor.putString("floating_size_label",labels[which]);if(key.equals("floating_position"))editor.remove("floating_x_dp").remove("floating_y_dp");editor.apply();value.setText(labels[which]+"   ›");sendUpdate();}).show());}
    private void addSeek(String title,String key,int min,int max,String suffix){TextView label=text("",14,WHITE,true);int fallback=key.equals("alert_cooldown")?20:key.equals("result_size")?15:key.equals("overlay_duration")?8:key.equals("offer_read_grace")?5:key.equals("result_opacity")?90:100;int initial=prefs.getInt(key,fallback);initial=Math.max(min,Math.min(max,initial));label.setText(title+"   "+initial+suffix);add(label,lp(-1,-2));SeekBar seek=new SeekBar(this);seek.setMax(max-min);seek.setProgress(initial-min);if(Build.VERSION.SDK_INT>=21)seek.setProgressTintList(android.content.res.ColorStateList.valueOf(PURPLE));add(seek,lp(-1,42));seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean u){int n=min+p;label.setText(title+"   "+n+suffix);if(u)prefs.edit().putInt(key,n).apply();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});}
    private void section(String s){activeCard=null;TextView t=text(s.toUpperCase(Locale.ROOT),14,CYAN,true);t.setLetterSpacing(.06f);LinearLayout.LayoutParams p=lp(-1,-2);p.topMargin=dp(22);p.bottomMargin=dp(7);root.addView(t,p);}
    private void card(){activeCard=null;LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);c.setPadding(dp(15),dp(12),dp(15),dp(12));c.setBackground(outline(CARD,18,Color.rgb(40,50,90)));add(c,lp(-1,-2));activeCard=c;}
    private LinearLayout activeCard;
    private void divider(){View v=new View(this);v.setBackgroundColor(Color.rgb(42,51,82));LinearLayout.LayoutParams p=lp(-1,1);p.topMargin=dp(10);p.bottomMargin=dp(10);activeCard.addView(v,p);}
    private void hint(String s){TextView t=text(s,12,MUTED,false);t.setPadding(dp(3),dp(7),dp(3),dp(2));add(t,lp(-1,-2));}
    private void add(View v,LinearLayout.LayoutParams p){if(v.getParent()!=null)return;if(activeCard!=null&&activeCard.getParent()!=null)activeCard.addView(v,p);else root.addView(v,p);}
    private Button button(String s,boolean primary){Button b=new Button(this);b.setText(s);b.setTextSize(13);b.setTypeface(null,Typeface.BOLD);b.setTextColor(WHITE);b.setAllCaps(false);b.setBackground(primary?gradient(Color.rgb(99,31,186),PINK,14):outline(FIELD,14,CYAN));return b;}
    private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
    private LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));}
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private GradientDrawable outline(int c,int r,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(r));d.setStroke(dp(1),stroke);return d;}
    private GradientDrawable gradient(int a,int b,int r){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{a,b});d.setCornerRadius(dp(r));d.setStroke(dp(1),CYAN);return d;}
    private void sendUpdate(){sendBroadcast(new Intent("br.com.henri.contacorrida.SETTINGS_CHANGED").setPackage(getPackageName()));}
}
