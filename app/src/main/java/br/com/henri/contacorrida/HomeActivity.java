package br.com.henri.contacorrida;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/** Central de recursos do Tempo R$, seguindo as referências de tela do GigU sem dependência. */
public class HomeActivity extends Activity {
    private static final int BG=Color.rgb(7,9,22), NAV=Color.rgb(8,24,51), CARD=Color.rgb(14,19,42), FIELD=Color.rgb(18,25,51);
    private static final int WHITE=Color.rgb(244,242,255), MUTED=Color.rgb(169,178,205), CYAN=Color.rgb(82,245,239), PURPLE=Color.rgb(174,80,255), PINK=Color.rgb(255,55,196), GREEN=Color.rgb(77,230,170);
    private SharedPreferences prefs;
    private Switch copilotSwitch, earningsSwitch, cameraSwitch;
    private TextView copilotBannerStatus, copilotFeatureStatus, cameraFeatureStatus;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs=getSharedPreferences("driver",MODE_PRIVATE);
        if(!prefs.getBoolean("offer_notification_optout_migrated",false))prefs.edit().putBoolean("notifications_enabled",false).putBoolean("offer_notification_optout_migrated",true).apply();
        getWindow().setStatusBarColor(NAV); getWindow().setNavigationBarColor(BG);
        LinearLayout shell=new LinearLayout(this); shell.setOrientation(LinearLayout.VERTICAL); shell.setBackgroundColor(BG);
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true);
        LinearLayout page=new LinearLayout(this); page.setOrientation(LinearLayout.VERTICAL); page.setPadding(dp(18),dp(12),dp(18),dp(22)); page.setBackgroundColor(BG); scroll.addView(page);
        shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));

        page.addView(header());
        page.addView(subscriptionStyleStatus(),topMargin(-1,-2,8));
        section(page,"Recursos do motorista");
        LinearLayout modules=card(page);
        feature(modules,"◉","Copiloto", "Acompanhe ofertas do Uber e do 99", "copilot");
        divider(modules);
        feature(modules,"R$","Cálculo de Ganhos", "Compare a oferta com suas metas", "earnings");
        TextView apps=label("UBER DRIVER     •     99 MOTORISTA",10,MUTED,true); apps.setLetterSpacing(.07f); apps.setPadding(dp(54),0,0,dp(8)); modules.addView(apps);
        divider(modules);
        feature(modules,"◉","Câmera Secreta","Gravação iniciada por você · vídeo sem áudio", "camera");
        Button goals=button("◈   METAS",false);
        page.addView(goals,topMargin(-1,52,12));
        goals.setOnClickListener(v->startActivity(new Intent(this,GoalsActivity.class)));
        Button history=button("▤   HISTÓRICO DE CORRIDAS",false);
        page.addView(history,topMargin(-1,52,8));
        history.setOnClickListener(v->startActivity(new Intent(this,RideHistoryActivity.class)));

        LinearLayout helpRow=new LinearLayout(this); helpRow.setOrientation(LinearLayout.HORIZONTAL);
        Button tutorial=button("TUTORIAL GUIADO",false), xiaomi=button("AJUDA ANDROID",false);
        LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(0,dp(48),1);hp.rightMargin=dp(5);helpRow.addView(tutorial,hp);
        LinearLayout.LayoutParams xp=new LinearLayout.LayoutParams(0,dp(48),1);xp.leftMargin=dp(5);helpRow.addView(xiaomi,xp);
        page.addView(helpRow,topMargin(-1,-2,8));
        tutorial.setOnClickListener(v->showTutorial());
        xiaomi.setOnClickListener(v->showXiaomiBackgroundHelp());

        TextView buildInfo=label("TEMPO R$  ·  CONTROLES E DADOS LOCAIS",10,MUTED,false);buildInfo.setGravity(Gravity.CENTER);page.addView(buildInfo,topMargin(-1,-2,18));
        setContentView(shell);
        refreshCopilotText();
        if(getIntent().getBooleanExtra("start_secret_camera",false)){
            if(cameraSwitch!=null&&!cameraSwitch.isChecked())cameraSwitch.setChecked(true);
            else requestOrStartCamera();
        }
    }

    @Override protected void onResume(){super.onResume();refreshCopilotText();}

    private View header(){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
        TextView mark=label("T$",20,WHITE,true);mark.setGravity(Gravity.CENTER);mark.setBackground(neonCircle());row.addView(mark,lp(48,48));
        LinearLayout word=new LinearLayout(this);word.setOrientation(LinearLayout.VERTICAL);word.setPadding(dp(11),0,0,0);word.addView(label("Tempo R$",22,CYAN,true));word.addView(label("PAINEL DO MOTORISTA",9,MUTED,true));row.addView(word,new LinearLayout.LayoutParams(0,-2,1));
        ImageView profile=new ImageView(this);profile.setImageResource(android.R.drawable.ic_menu_myplaces);profile.setColorFilter(CYAN);profile.setBackground(outline(FIELD,14,CYAN));profile.setContentDescription("Perfil");profile.setClickable(false);profile.setFocusable(false);row.addView(profile,lp(48,44));return row;
    }

    private View subscriptionStyleStatus(){
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(15),dp(12),dp(15),dp(12));
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{Color.rgb(41,13,63),Color.rgb(13,27,60)});d.setCornerRadius(dp(16));d.setStroke(dp(1),Color.rgb(93,53,132));box.setBackground(d);
        box.addView(label("SEU TURNO, MAIS ORGANIZADO",14,PINK,true));
        copilotBannerStatus=label("Verificando o Copiloto…",12,MUTED,false);copilotBannerStatus.setPadding(0,dp(3),0,0);box.addView(copilotBannerStatus);
        return box;
    }

    private void feature(LinearLayout parent,String icon,String title,String detail,String key){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(0,dp(7),0,dp(7));
        TextView badge=label(icon,20,CYAN,true);badge.setGravity(Gravity.CENTER);badge.setBackground(outline(FIELD,13,PURPLE));row.addView(badge,lp(42,42));
        LinearLayout copy=new LinearLayout(this);copy.setOrientation(LinearLayout.VERTICAL);copy.setPadding(dp(11),0,dp(3),0);
        copy.addView(label(title,15,WHITE,true));TextView desc=label(detail,11,MUTED,false);desc.setPadding(0,dp(2),0,0);copy.addView(desc);row.addView(copy,new LinearLayout.LayoutParams(0,-2,1));
        TextView gear=label("⚙",22,WHITE,true);gear.setGravity(Gravity.CENTER);row.addView(gear,lp(40,42));gear.setOnClickListener(v->{if("earnings".equals(key))startActivity(new Intent(this,MainActivity.class));else if("camera".equals(key))startActivity(new Intent(this,CameraSettingsActivity.class));else openSettings();});
        Switch sw=new Switch(this);sw.setButtonTintList(android.content.res.ColorStateList.valueOf(CYAN));row.addView(sw,lp(50,42));parent.addView(row,lp(-1,-2));
        if("copilot".equals(key)){
            copilotSwitch=sw;copilotFeatureStatus=desc;
            sw.setChecked(prefs.getBoolean("copilot_enabled",true)&&accessibilityEnabled());
            bindCopilotSwitchListener();
        }
        else if("earnings".equals(key)){
            earningsSwitch=sw;sw.setChecked(prefs.getBoolean("earnings_enabled",false));
            bindEarningsSwitchListener();
            row.setOnClickListener(v->{
                if(!isCopilotActive()){
                    Toast.makeText(this,"Ative o Copiloto primeiro para usar o Cálculo de Ganhos.",Toast.LENGTH_LONG).show();
                    return;
                }
                if(!sw.isChecked())sw.setChecked(true);
                startActivity(new Intent(this,MainActivity.class));
            });
        }
        else if("camera".equals(key)){
            cameraSwitch=sw;cameraFeatureStatus=desc;sw.setChecked(CameraRecorderService.recording);
            bindCameraSwitchListener();
            row.setOnClickListener(v->sw.setChecked(!sw.isChecked()));
        }
    }

    private void requestCopilotPermissions(){
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},4207);return;}
        if(!accessibilityEnabled())startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
    }
    private void requestOrStartCamera(){if(Build.VERSION.SDK_INT>=23&&checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.CAMERA},4206);return;}startRecorder();}
    private void startRecorder(){Intent i=new Intent(this,CameraRecorderService.class).setAction(CameraRecorderService.ACTION_START);if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);Toast.makeText(this,"Iniciando gravação. O Android mostra um aviso enquanto ela estiver ativa.",Toast.LENGTH_LONG).show();}
    private void stopCamera(){startService(new Intent(this,CameraRecorderService.class).setAction(CameraRecorderService.ACTION_STOP));}
    private void bindCameraSwitchListener(){if(cameraSwitch==null)return;cameraSwitch.setOnCheckedChangeListener((button,on)->{if(on)requestOrStartCamera();else stopCamera();});}
    @Override public void onRequestPermissionsResult(int code,String[] perms,int[] results){super.onRequestPermissionsResult(code,perms,results);if(code==4206){if(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)startRecorder();else if(cameraSwitch!=null)cameraSwitch.setChecked(false);}if(code==4207&&!accessibilityEnabled())startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));}
    private boolean accessibilityEnabled(){String s=Settings.Secure.getString(getContentResolver(),Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);if(s==null)return false;ComponentName service=new ComponentName(this,OfferWatchService.class);String full=service.flattenToString(),shortName=service.flattenToShortString();for(String item:s.split(":")){String enabled=item.trim();if(enabled.equalsIgnoreCase(full)||enabled.equalsIgnoreCase(shortName))return true;}return false;}
    private boolean isCopilotActive(){return prefs.getBoolean("copilot_enabled",true)&&accessibilityEnabled()&&copilotServiceResponsive();}
    private void bindEarningsSwitchListener(){
        if(earningsSwitch==null)return;
        earningsSwitch.setOnCheckedChangeListener((button,on)->{
            if(on&&!isCopilotActive()){
                earningsSwitch.setOnCheckedChangeListener(null);
                earningsSwitch.setChecked(false);
                prefs.edit().putBoolean("earnings_enabled",false).apply();
                bindEarningsSwitchListener();
                Toast.makeText(this,"Ative o Copiloto antes de ligar o Cálculo de Ganhos.",Toast.LENGTH_LONG).show();
                return;
            }
            prefs.edit().putBoolean("earnings_enabled",on).apply();
        });
    }
    private void bindCopilotSwitchListener(){
        if(copilotSwitch==null)return;
        copilotSwitch.setOnCheckedChangeListener((button,on)->{
            prefs.edit().putBoolean("copilot_enabled",on).apply();
            sendBroadcast(new Intent("br.com.henri.contacorrida.SETTINGS_CHANGED").setPackage(getPackageName()));
            if(on)requestCopilotPermissions();
            refreshCopilotText();
        });
    }
    private boolean copilotServiceResponsive(){
        long last=prefs.getLong("copilot_service_heartbeat",0L),now=System.currentTimeMillis();
        return last>0L&&now>=last&&now-last<60_000L;
    }
    private void refreshCopilotText(){
        boolean serviceEnabled=accessibilityEnabled();
        boolean serviceResponsive=copilotServiceResponsive();
        boolean copilotRequested=prefs.getBoolean("copilot_enabled",true);
        boolean configured=copilotRequested&&serviceEnabled;
        boolean on=configured&&serviceResponsive;
        if(copilotSwitch!=null&&copilotSwitch.isChecked()!=configured){
            copilotSwitch.setOnCheckedChangeListener(null);
            copilotSwitch.setChecked(configured);
            bindCopilotSwitchListener();
        }
        String status=on?"Copiloto ativo · monitoramento local do Uber e 99":!serviceEnabled?"Acessibilidade desligada · reative o serviço nas configurações do Android":!copilotRequested?"Copiloto pausado · use o interruptor para retomar":"Serviço parado pelo sistema · verifique Acessibilidade";
        if(copilotBannerStatus!=null){copilotBannerStatus.setText(status);copilotBannerStatus.setTextColor(on?GREEN:MUTED);}
        if(copilotFeatureStatus!=null){copilotFeatureStatus.setText(status);copilotFeatureStatus.setTextColor(on?GREEN:MUTED);}
        boolean earningsOn=prefs.getBoolean("earnings_enabled",false);
        if(!configured&&earningsOn){earningsOn=false;prefs.edit().putBoolean("earnings_enabled",false).apply();sendBroadcast(new Intent("br.com.henri.contacorrida.SETTINGS_CHANGED").setPackage(getPackageName()));}
        if(earningsSwitch!=null){
            earningsSwitch.setEnabled(on);
            if(earningsSwitch.isChecked()!=earningsOn){
                earningsSwitch.setOnCheckedChangeListener(null);
                earningsSwitch.setChecked(earningsOn);
                bindEarningsSwitchListener();
            }
        }
        if(cameraFeatureStatus!=null){boolean active=CameraRecorderService.recording;cameraFeatureStatus.setText(active?"Gravação em andamento · vídeo sem áudio":"Gravação iniciada por você · vídeo sem áudio");cameraFeatureStatus.setTextColor(active?GREEN:MUTED);}
        if(cameraSwitch!=null&&cameraSwitch.isChecked()!=CameraRecorderService.recording){cameraSwitch.setOnCheckedChangeListener(null);cameraSwitch.setChecked(CameraRecorderService.recording);bindCameraSwitchListener();}
    }
    private void showXiaomiBackgroundHelp(){
        String message="Para o Android manter o Tempo R$ ativo em segundo plano:\n\n1. Permita as notificações do app.\n2. Nas opções de Bateria, escolha “Sem restrições” ou desative a otimização para o Tempo R$.\n3. Se o fabricante oferecer Inicialização automática, habilite-a para este app.\n\nOs nomes dessas opções podem variar conforme a versão do Android e o fabricante. O aviso permanente “Copiloto ativo” indica que o monitor está rodando.";
        new AlertDialog.Builder(this).setTitle("Ajuda do Android · execução em segundo plano").setMessage(message)
            .setPositiveButton("INFORMAÇÕES DO APP",(d,w)->startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName()))))
            .setNegativeButton("AJUSTAR BATERIA",(d,w)->requestNoBatteryRestrictions())
            .setNeutralButton("FECHAR",null).show();
    }
    private void requestNoBatteryRestrictions(){
        PowerManager power=(PowerManager)getSystemService(POWER_SERVICE);
        if(Build.VERSION.SDK_INT>=23&&power!=null&&!power.isIgnoringBatteryOptimizations(getPackageName())){
            try{startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,Uri.parse("package:"+getPackageName())));return;}
            catch(Exception ignored){}
        }
        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));
    }
    private void showTutorial(){new AlertDialog.Builder(this).setTitle("Tutorial guiado · Tempo R$").setMessage("1. Ative o Copiloto.\n2. Em Acessibilidade, habilite Aviso de ofertas do Tempo R$.\n3. Mantenha Uber Driver ou 99 Motorista aberto para ler o cartão.\n4. Use Cálculo de Ganhos para comparar com suas metas.\n\nO Tempo R$ apenas lê a tela e mostra informações: não aceita nem recusa ofertas.").setPositiveButton("Abrir ajustes",(d,w)->openSettings()).setNegativeButton("Fechar",null).show();}
    private void openSettings(){startActivity(new Intent(this,SettingsActivity.class));}
    private View bottomTab(String icon,String name,boolean selected,Runnable action){LinearLayout tab=new LinearLayout(this);tab.setOrientation(LinearLayout.VERTICAL);tab.setGravity(Gravity.CENTER);TextView i=label(icon,19,selected?PINK:MUTED,true);tab.addView(i);TextView t=label(name,11,selected?PINK:MUTED,true);t.setPadding(0,dp(2),0,0);tab.addView(t);tab.setOnClickListener(v->action.run());return tab;}
    private void section(LinearLayout p,String title){TextView t=label(title.toUpperCase(),12,CYAN,true);t.setLetterSpacing(.11f);LinearLayout.LayoutParams x=lp(-1,-2);x.topMargin=dp(20);x.bottomMargin=dp(7);p.addView(t,x);}
    private LinearLayout card(LinearLayout p){LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);c.setPadding(dp(14),dp(8),dp(12),dp(8));c.setBackground(outline(CARD,18,Color.rgb(43,45,89)));p.addView(c,lp(-1,-2));return c;}
    private void divider(LinearLayout p){View v=new View(this);v.setBackgroundColor(Color.rgb(42,51,82));LinearLayout.LayoutParams x=lp(-1,1);x.topMargin=dp(4);x.bottomMargin=dp(4);p.addView(v,x);}
    private Button button(String s,boolean primary){Button b=new Button(this);b.setText(s);b.setTextSize(12);b.setTypeface(null,Typeface.BOLD);b.setTextColor(WHITE);b.setAllCaps(false);b.setBackground(primary?gradient(Color.rgb(99,31,186),PINK,14):outline(FIELD,14,CYAN));return b;}
    private TextView label(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
    private LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));}
    private LinearLayout.LayoutParams topMargin(int w,int h,int margin){LinearLayout.LayoutParams p=lp(w,h);p.topMargin=dp(margin);return p;}
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private GradientDrawable outline(int c,int r,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(r));d.setStroke(dp(1),stroke);return d;}
    private GradientDrawable gradient(int a,int b,int r){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{a,b});d.setCornerRadius(dp(r));d.setStroke(dp(1),CYAN);return d;}
    private GradientDrawable neonCircle(){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{Color.rgb(99,31,186),PINK});d.setShape(GradientDrawable.OVAL);d.setStroke(dp(2),CYAN);return d;}
}
