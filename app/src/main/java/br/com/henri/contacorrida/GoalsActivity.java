package br.com.henri.contacorrida;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.Calendar;
import org.json.JSONArray;
import org.json.JSONObject;

/** Metas diárias, semanais e mensais baseadas em corridas concluídas e seus valores finais. */
public class GoalsActivity extends Activity {
    private static final int BG=Color.rgb(7,9,22), NAV=Color.rgb(8,24,51), CARD=Color.rgb(14,19,42), FIELD=Color.rgb(18,25,51), WHITE=Color.rgb(244,242,255), MUTED=Color.rgb(169,178,205), CYAN=Color.rgb(82,245,239), PURPLE=Color.rgb(174,80,255), PINK=Color.rgb(255,55,196), GREEN=Color.rgb(57,230,115);
    private SharedPreferences prefs;
    private EditText goalInput,dailyGoalInput,monthlyGoalInput;
    private TextView progressText,percentText,dailyProgressText,dailyPercentText,monthlyProgressText,monthlyPercentText;
    private ProgressBar progressBar,dailyProgressBar,monthlyProgressBar;

    @Override public void onCreate(Bundle state){super.onCreate(state);prefs=getSharedPreferences("driver",MODE_PRIVATE);getWindow().setStatusBarColor(NAV);getWindow().setNavigationBarColor(BG);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);LinearLayout page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);page.setPadding(dp(18),dp(10),dp(18),dp(30));page.setBackgroundColor(BG);scroll.addView(page);setContentView(scroll);
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);TextView back=text("‹",36,CYAN,true);header.addView(back,lp(44,52));back.setOnClickListener(v->finish());LinearLayout title=new LinearLayout(this);title.setOrientation(LinearLayout.VERTICAL);title.addView(text("METAS",19,WHITE,true));title.addView(text("ACOMPANHAMENTO DIÁRIO, SEMANAL E MENSAL",10,CYAN,true));header.addView(title);page.addView(header);
        LinearLayout soundRow=new LinearLayout(this);soundRow.setOrientation(LinearLayout.HORIZONTAL);soundRow.setGravity(Gravity.CENTER_VERTICAL);soundRow.setPadding(dp(14),dp(10),dp(10),dp(10));soundRow.setBackground(outline(CARD,16,Color.rgb(40,50,90)));LinearLayout.LayoutParams srp=lp(-1,-2);srp.topMargin=dp(12);page.addView(soundRow,srp);
        LinearLayout soundLabels=new LinearLayout(this);soundLabels.setOrientation(LinearLayout.VERTICAL);soundLabels.addView(text("Som ao atingir meta",14,WHITE,true));TextView soundHint=text("Tocar comemoração ao concluir uma meta",11,MUTED,false);LinearLayout.LayoutParams shint=lp(-1,-2);shint.topMargin=dp(3);soundLabels.addView(soundHint,shint);soundRow.addView(soundLabels,new LinearLayout.LayoutParams(0,-2,1));
        Switch soundSwitch=new Switch(this);soundSwitch.setShowText(false);soundSwitch.setChecked(prefs.getBoolean("goal_celebration_sound_enabled",true));if(android.os.Build.VERSION.SDK_INT>=21){soundSwitch.setThumbTintList(new android.content.res.ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{CYAN,Color.rgb(180,185,200)}));soundSwitch.setTrackTintList(new android.content.res.ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{Color.rgb(35,120,130),Color.rgb(65,72,90)}));}soundRow.addView(soundSwitch,lp(-2,48));soundSwitch.setOnCheckedChangeListener((button,checked)->{prefs.edit().putBoolean("goal_celebration_sound_enabled",checked).apply();if(checked)playCelebrationSound();});
        TextView monthlySection=text("SUA META MENSAL",14,CYAN,true);monthlySection.setLetterSpacing(.07f);LinearLayout.LayoutParams msh=lp(-1,-2);msh.topMargin=dp(14);msh.bottomMargin=dp(8);page.addView(monthlySection,msh);
        LinearLayout monthlySummary=new LinearLayout(this);monthlySummary.setOrientation(LinearLayout.VERTICAL);monthlySummary.setPadding(dp(18),dp(16),dp(18),dp(16));monthlySummary.setBackground(gradient());if(android.os.Build.VERSION.SDK_INT>=21)monthlySummary.setElevation(dp(8));page.addView(monthlySummary,lp(-1,-2));
        monthlySummary.addView(text("Progresso do mês",17,WHITE,true));monthlyProgressText=text("R$ 0 / R$ 6.000",22,PINK,true);LinearLayout.LayoutParams mpt=lp(-1,-2);mpt.topMargin=dp(10);monthlySummary.addView(monthlyProgressText,mpt);monthlyPercentText=text("0% da meta mensal",13,MUTED,false);LinearLayout.LayoutParams mpct=lp(-1,-2);mpct.topMargin=dp(3);monthlySummary.addView(monthlyPercentText,mpct);
        monthlyProgressBar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);monthlyProgressBar.setMax(100);if(android.os.Build.VERSION.SDK_INT>=21){monthlyProgressBar.setProgressTintList(android.content.res.ColorStateList.valueOf(PINK));monthlyProgressBar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(38,48,72)));monthlyProgressBar.setElevation(dp(5));}LinearLayout.LayoutParams mpb=lp(-1,12);mpb.topMargin=dp(10);monthlySummary.addView(monthlyProgressBar,mpb);
        LinearLayout monthlyForm=new LinearLayout(this);monthlyForm.setOrientation(LinearLayout.VERTICAL);monthlyForm.setPadding(dp(15),dp(14),dp(15),dp(14));monthlyForm.setBackground(outline(CARD,18,Color.rgb(40,50,90)));LinearLayout.LayoutParams mf=lp(-1,-2);mf.topMargin=dp(12);page.addView(monthlyForm,mf);
        monthlyForm.addView(text("Meta mensal (R$)",14,WHITE,true));monthlyGoalInput=field("Ex.: 6000","monthly_goal","6000");LinearLayout.LayoutParams mgi=lp(-1,50);mgi.topMargin=dp(6);monthlyForm.addView(monthlyGoalInput,mgi);TextView monthlyHelp=text("O progresso soma o valor final das corridas concluídas neste mês.",12,MUTED,false);LinearLayout.LayoutParams mh=lp(-1,-2);mh.topMargin=dp(4);monthlyForm.addView(monthlyHelp,mh);

        TextView section=text("SUA META SEMANAL",14,CYAN,true);section.setLetterSpacing(.07f);LinearLayout.LayoutParams sh=lp(-1,-2);sh.topMargin=dp(22);sh.bottomMargin=dp(8);page.addView(section,sh);
        LinearLayout summary=new LinearLayout(this);summary.setOrientation(LinearLayout.VERTICAL);summary.setPadding(dp(18),dp(17),dp(18),dp(17));summary.setBackground(weeklyGradient());if(android.os.Build.VERSION.SDK_INT>=21)summary.setElevation(dp(4));LinearLayout.LayoutParams sm=lp(-1,-2);sm.topMargin=dp(8);page.addView(summary,sm);
        summary.addView(text("Progresso da semana",18,WHITE,true));progressText=text("R$ 0 / R$ 1.500",24,CYAN,true);LinearLayout.LayoutParams pt=lp(-1,-2);pt.topMargin=dp(13);summary.addView(progressText,pt);percentText=text("0% da meta",13,MUTED,false);LinearLayout.LayoutParams pct=lp(-1,-2);pct.topMargin=dp(4);summary.addView(percentText,pct);
        progressBar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progressBar.setMax(100);if(android.os.Build.VERSION.SDK_INT>=21){progressBar.setProgressTintList(android.content.res.ColorStateList.valueOf(CYAN));progressBar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(38,48,72)));progressBar.setElevation(dp(2));}LinearLayout.LayoutParams pb=lp(-1,12);pb.topMargin=dp(12);summary.addView(progressBar,pb);
        LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(15),dp(14),dp(15),dp(14));form.setBackground(outline(CARD,18,Color.rgb(40,50,90)));LinearLayout.LayoutParams wf=lp(-1,-2);wf.topMargin=dp(12);page.addView(form,wf);
        form.addView(text("Meta semanal (R$)",14,WHITE,true));goalInput=field("Ex.: 1500","weekly_goal","1500");LinearLayout.LayoutParams gi=lp(-1,50);gi.topMargin=dp(6);form.addView(goalInput,gi);
        TextView helper=text("Quanto você quer ganhar nesta semana.",12,MUTED,false);LinearLayout.LayoutParams gh=lp(-1,-2);gh.topMargin=dp(4);form.addView(helper,gh);
        android.view.View divider=new android.view.View(this);divider.setBackgroundColor(Color.rgb(42,51,82));LinearLayout.LayoutParams dl=lp(-1,1);dl.topMargin=dp(16);dl.bottomMargin=dp(14);form.addView(divider,dl);
        TextView weeklySource=text("O progresso soma o valor final das corridas concluídas nesta semana.",12,MUTED,false);LinearLayout.LayoutParams ws=lp(-1,-2);ws.topMargin=dp(14);page.addView(weeklySource,ws);

        TextView dailySection=text("SUA META DIÁRIA",14,CYAN,true);dailySection.setLetterSpacing(.07f);LinearLayout.LayoutParams dsh=lp(-1,-2);dsh.topMargin=dp(22);dsh.bottomMargin=dp(8);page.addView(dailySection,dsh);
        LinearLayout dailySummary=new LinearLayout(this);dailySummary.setOrientation(LinearLayout.VERTICAL);dailySummary.setPadding(dp(18),dp(16),dp(18),dp(16));dailySummary.setBackground(outline(CARD,18,Color.rgb(40,110,92)));LinearLayout.LayoutParams dsm=lp(-1,-2);dsm.bottomMargin=dp(8);page.addView(dailySummary,dsm);
        dailySummary.addView(text("Progresso de hoje",17,WHITE,true));dailyProgressText=text("R$ 0 / R$ 250",22,GREEN,true);LinearLayout.LayoutParams dpt=lp(-1,-2);dpt.topMargin=dp(10);dailySummary.addView(dailyProgressText,dpt);dailyPercentText=text("0% da meta diária",13,MUTED,false);LinearLayout.LayoutParams dpct=lp(-1,-2);dpct.topMargin=dp(3);dailySummary.addView(dailyPercentText,dpct);
        dailyProgressBar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);dailyProgressBar.setMax(100);if(android.os.Build.VERSION.SDK_INT>=21){dailyProgressBar.setProgressTintList(android.content.res.ColorStateList.valueOf(GREEN));dailyProgressBar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(38,48,72)));}LinearLayout.LayoutParams dpb=lp(-1,12);dpb.topMargin=dp(10);dailySummary.addView(dailyProgressBar,dpb);
        LinearLayout dailyForm=new LinearLayout(this);dailyForm.setOrientation(LinearLayout.VERTICAL);dailyForm.setPadding(dp(15),dp(14),dp(15),dp(14));dailyForm.setBackground(outline(CARD,18,Color.rgb(40,50,90)));page.addView(dailyForm,lp(-1,-2));
        dailyForm.addView(text("Meta diária (R$)",14,WHITE,true));dailyGoalInput=field("Ex.: 250","daily_goal","250");LinearLayout.LayoutParams dgi=lp(-1,50);dgi.topMargin=dp(6);dailyForm.addView(dailyGoalInput,dgi);TextView dailyGoalHelp=text("Quanto você quer ganhar hoje.",12,MUTED,false);LinearLayout.LayoutParams dgh=lp(-1,-2);dgh.topMargin=dp(4);dailyForm.addView(dailyGoalHelp,dgh);
        android.view.View dailyDivider=new android.view.View(this);dailyDivider.setBackgroundColor(Color.rgb(42,51,82));LinearLayout.LayoutParams ddl=lp(-1,1);ddl.topMargin=dp(14);ddl.bottomMargin=dp(12);dailyForm.addView(dailyDivider,ddl);
        TextView dailySource=text("O progresso soma o valor final das corridas concluídas hoje.",12,MUTED,false);LinearLayout.LayoutParams ds=lp(-1,-2);ds.topMargin=dp(14);page.addView(dailySource,ds);
        goalInput.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int count,int after){}public void onTextChanged(CharSequence s,int st,int before,int count){prefs.edit().putString("weekly_goal",s.toString()).apply();updateProgress();}public void afterTextChanged(Editable e){}});
        dailyGoalInput.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int count,int after){}public void onTextChanged(CharSequence s,int st,int before,int count){prefs.edit().putString("daily_goal",s.toString()).apply();updateDailyProgress();}public void afterTextChanged(Editable e){}});
        monthlyGoalInput.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int count,int after){}public void onTextChanged(CharSequence s,int st,int before,int count){prefs.edit().putString("monthly_goal",s.toString()).apply();updateMonthlyProgress();}public void afterTextChanged(Editable e){}});
        updateProgress();
        updateDailyProgress();
        updateMonthlyProgress();
    }
    @Override protected void onResume(){super.onResume();updateProgress();updateDailyProgress();updateMonthlyProgress();}
    private EditText field(String hint,String key,String fallback){EditText e=new EditText(this);e.setSingleLine(true);e.setTextSize(16);e.setTextColor(WHITE);e.setHintTextColor(MUTED);e.setHint(hint);e.setPadding(dp(12),0,dp(12),0);e.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);e.setBackground(outline(FIELD,12,PURPLE));String value=prefs.getString(key,fallback);if(value!=null&&!value.isEmpty())e.setText(value);return e;}
    private void updateProgress(){if(goalInput==null)return;double target=parse(goalInput.getText().toString()),total=completedFareSum(1);int percent=target<=0?0:(int)Math.min(100,Math.max(0,total*100/target));NumberFormat money=moneyFormat();progressText.setText("R$ "+money.format(total)+" / R$ "+money.format(target));percentText.setText(percent+"% da meta"+(total>=target&&target>0?" · meta alcançada":""));progressBar.setProgress(percent);maybeCelebrate("weekly",total,target,1);}
    private void updateDailyProgress(){if(dailyGoalInput==null)return;double target=parse(dailyGoalInput.getText().toString()),total=completedFareSum(0);int percent=target<=0?0:(int)Math.min(100,Math.max(0,total*100/target));NumberFormat money=moneyFormat();dailyProgressText.setText("R$ "+money.format(total)+" / R$ "+money.format(target));dailyPercentText.setText(percent+"% da meta diária"+(total>=target&&target>0?" · meta alcançada":""));dailyProgressBar.setProgress(percent);maybeCelebrate("daily",total,target,0);}
    private void updateMonthlyProgress(){if(monthlyGoalInput==null)return;double target=parse(monthlyGoalInput.getText().toString()),total=completedFareSum(2);int percent=target<=0?0:(int)Math.min(100,Math.max(0,total*100/target));NumberFormat money=moneyFormat();monthlyProgressText.setText("R$ "+money.format(total)+" / R$ "+money.format(target));monthlyPercentText.setText(percent+"% da meta mensal"+(total>=target&&target>0?" · meta alcançada":""));monthlyProgressBar.setProgress(percent);maybeCelebrate("monthly",total,target,2);}
    private void maybeCelebrate(String goal,double total,double target,int period){if(target<=0||total<target)return;String periodId=currentPeriodId(period),key="goal_celebrated_"+goal; if(periodId.equals(prefs.getString(key,"")))return;prefs.edit().putString(key,periodId).apply();if(!prefs.getBoolean("goal_celebration_sound_enabled",true))return;long now=System.currentTimeMillis(),last=prefs.getLong("goal_celebration_last_at",0L);if(now-last<3000)return;prefs.edit().putLong("goal_celebration_last_at",now).apply();playCelebrationSound();}
    private void playCelebrationSound(){
        MediaPlayer player=MediaPlayer.create(this,R.raw.goal_celebration);
        if(player==null)return;
        if(android.os.Build.VERSION.SDK_INT>=21)player.setAudioAttributes(new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION_EVENT).setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        player.setVolume(1f,1f);
        player.setOnCompletionListener(MediaPlayer::release);
        player.setOnErrorListener((mp,what,extra)->{mp.release();return true;});
        try{player.start();}catch(IllegalStateException e){player.release();}
    }
    private String currentPeriodId(int period){Calendar c=Calendar.getInstance(new Locale("pt","BR"));int year=c.get(Calendar.YEAR);if(period==0)return year+"-"+c.get(Calendar.DAY_OF_YEAR);if(period==1){int back=(c.get(Calendar.DAY_OF_WEEK)-Calendar.MONDAY+7)%7;c.add(Calendar.DAY_OF_YEAR,-back);return ""+c.get(Calendar.YEAR)+"-W"+c.get(Calendar.WEEK_OF_YEAR);}return year+"-"+(c.get(Calendar.MONTH)+1);}
    private NumberFormat moneyFormat(){NumberFormat f=NumberFormat.getNumberInstance(new Locale("pt","BR"));f.setMinimumFractionDigits(0);f.setMaximumFractionDigits(2);return f;}
    private double completedFareSum(int period){JSONArray history;try{history=new JSONArray(prefs.getString("ride_history_v1","[]"));}catch(Exception e){return 0;}Calendar start=Calendar.getInstance(new Locale("pt","BR"));start.set(Calendar.HOUR_OF_DAY,0);start.set(Calendar.MINUTE,0);start.set(Calendar.SECOND,0);start.set(Calendar.MILLISECOND,0);if(period==1){int dow=start.get(Calendar.DAY_OF_WEEK);int back=(dow-Calendar.MONDAY+7)%7;start.add(Calendar.DAY_OF_YEAR,-back);}else if(period==2)start.set(Calendar.DAY_OF_MONTH,1);long from=start.getTimeInMillis();double total=0;for(int i=0;i<history.length();i++){JSONObject item=history.optJSONObject(i);if(item==null||!item.optBoolean("accepted",false)||!item.optBoolean("completed",false))continue;long when=item.optLong("completedAt",0L);if(when<from)continue;String finalFare=item.optString("completedFare","").trim();if(finalFare.isEmpty())continue;total+=parse(finalFare);}return total;}
    private double parse(String s){try{String value=s.trim().replace(" ","");if(value.contains(","))value=value.replace(".","").replace(",",".");return Double.parseDouble(value);}catch(Exception e){return 0;}}
    private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
    private LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));}
    private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
    private GradientDrawable outline(int c,int r,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(r));d.setStroke(dp(1),stroke);return d;}
    private GradientDrawable gradient(){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{Color.rgb(43,13,83),Color.rgb(9,22,54)});d.setCornerRadius(dp(18));d.setStroke(dp(1),PINK);return d;}
    private GradientDrawable weeklyGradient(){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{Color.rgb(20,35,67),Color.rgb(9,22,54)});d.setCornerRadius(dp(18));d.setStroke(dp(1),Color.rgb(50,150,170));return d;}
}
