package br.com.henri.contacorrida;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Histórico local de corridas concluídas e analisadas pelo leitor do aparelho. */
public class RideHistoryActivity extends Activity {
    private static final int BG=Color.rgb(7,9,22), NAV=Color.rgb(8,24,51), CARD=Color.rgb(14,25,46), WHITE=Color.rgb(244,242,255), MUTED=Color.rgb(165,177,198), CYAN=Color.rgb(82,245,239), PURPLE=Color.rgb(174,80,255), ORANGE=Color.rgb(255,112,0);
    private LinearLayout page, list;
    private TextView count, dateFilter, appFilter;
    private String selectedApp="Todos os apps", selectedDate="Todas as datas";
    private JSONArray entries;

    @Override public void onCreate(Bundle state){super.onCreate(state);getWindow().setStatusBarColor(NAV);getWindow().setNavigationBarColor(Color.BLACK);build();refresh();}

    private void build(){
        LinearLayout shell=new LinearLayout(this);shell.setOrientation(LinearLayout.VERTICAL);shell.setBackgroundColor(BG);
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);header.setPadding(dp(12),dp(8),dp(14),dp(8));header.setBackgroundColor(NAV);
        TextView back=label("‹",34,WHITE,true);back.setGravity(Gravity.CENTER);header.addView(back,lp(44,48));back.setOnClickListener(v->{Intent home=new Intent(this,HomeActivity.class);home.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);startActivity(home);finish();});
        LinearLayout titleBox=new LinearLayout(this);titleBox.setOrientation(LinearLayout.VERTICAL);titleBox.addView(label("Histórico",20,WHITE,true));count=label("0 registros",12,MUTED,false);titleBox.addView(count);header.addView(titleBox,new LinearLayout.LayoutParams(0,-2,1));
        TextView erase=label("🗑",21,ORANGE,true);erase.setGravity(Gravity.CENTER);erase.setContentDescription("Apagar histórico por período");header.addView(erase,lp(42,44));erase.setOnClickListener(v->chooseDeletePeriod());
        TextView refresh=label("↻",28,CYAN,true);refresh.setGravity(Gravity.CENTER);header.addView(refresh,lp(40,44));refresh.setOnClickListener(v->refresh());shell.addView(header,lp(-1,-2));
        LinearLayout filters=new LinearLayout(this);filters.setPadding(dp(14),dp(10),dp(14),dp(10));filters.setBackgroundColor(NAV);
        dateFilter=filterButton("▦  Todas as datas");appFilter=filterButton("▤  Todos os apps");LinearLayout.LayoutParams f1=new LinearLayout.LayoutParams(0,dp(44),1);f1.rightMargin=dp(5);filters.addView(dateFilter,f1);LinearLayout.LayoutParams f2=new LinearLayout.LayoutParams(0,dp(44),1);f2.leftMargin=dp(5);filters.addView(appFilter,f2);
        dateFilter.setOnClickListener(v->chooseDate());appFilter.setOnClickListener(v->chooseApp());shell.addView(filters,lp(-1,-2));
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);page.setPadding(dp(14),dp(12),dp(14),dp(20));scroll.addView(page);list=page;shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(shell);
    }

    private void refresh(){
        SharedPreferences prefs=getSharedPreferences("driver",MODE_PRIVATE);
        try{entries=new JSONArray(prefs.getString("ride_history_v1","[]"));}catch(Exception e){entries=new JSONArray();}
        recalculateSavedEntries(prefs);
        List<JSONObject> sorted=new ArrayList<>();for(int i=0;i<entries.length();i++){JSONObject item=entries.optJSONObject(i);if(item!=null&&item.optBoolean("accepted",false)&&item.optBoolean("completed",false))sorted.add(item);}Collections.sort(sorted,(a,b)->Long.compare(b.optLong("completedAt",0L),a.optLong("completedAt",0L)));
        if(list==null)return;list.removeAllViews();int visible=0;
        for(JSONObject item:sorted){if(!matches(item))continue;visible++;list.addView(rideCard(item),topMargin(-1,-2,0,12));}
        count.setText(visible+" corridas concluídas"+(sorted.size()>visible?" · "+sorted.size()+" no total":""));
        if(visible==0){TextView empty=label(sorted.isEmpty()?"As corridas concluídas aparecerão aqui.":"Nenhuma corrida concluída corresponde a esses filtros.",14,MUTED,false);empty.setGravity(Gravity.CENTER);empty.setPadding(dp(20),dp(40),dp(20),dp(40));empty.setBackground(rounded(CARD,18));list.addView(empty,topMargin(-1,-2,0,8));}
        dateFilter.setText("▦  "+selectedDate);appFilter.setText("▤  "+selectedApp);
    }

    /** Aplica as fórmulas e os limites atuais das ofertas aos registros salvos localmente. */
    private void recalculateSavedEntries(SharedPreferences prefs){
        boolean changed=false;
        for(int i=0;i<entries.length();i++){
            JSONObject item=entries.optJSONObject(i);if(item==null)continue;
            double fare=parseNumber(item.optString("offerFare",item.optString("fare","")));
            double distance=parseNumber(item.optString("distance",""));
            double minutes=parseNumber(item.optString("minutes",""));
            String perKm=item.optString("perKm","");
            String perHour=item.optString("perHour","");
            if(fare>=0&&distance>0)perKm=metricNumber(fare/distance);
            if(fare>=0&&minutes>0)perHour=metricNumber(fare*60.0/minutes);

            double km=parseNumber(perKm),hour=parseNumber(perHour),rating=parseNumber(item.optString("rating",""));
            // Mantém as classificações do histórico coerentes com as métricas brutas
            // exibidas no cartão; o custo do veículo não deve alterar a cor sem aviso.
            int kmState=metricState(km,prefs.getFloat("threshold_km_low",1.10f),threshold(prefs,"goal_km",2.00));
            int hourState=metricState(hour,prefs.getFloat("threshold_hour_low",41f),threshold(prefs,"goal_hour",60));
            int ratingState=metricState(rating,prefs.getFloat("threshold_rating_low",4.70f),prefs.getFloat("threshold_rating_high",4.90f));
            boolean incomplete=kmState<0||hourState<0||ratingState<0;
            int redCount=(kmState==0?1:0)+(hourState==0?1:0)+(ratingState==0?1:0);
            int greenCount=(kmState==2?1:0)+(hourState==2?1:0)+(ratingState==2?1:0);
            String grade;int color;
            if(redCount>0){grade="CORRIDA RUIM · ABAIXO DO LIMITE";color=Color.rgb(255,56,89);}
            else if(!incomplete&&greenCount>=2){grade="CORRIDA BOA · NAS SUAS METAS";color=Color.rgb(40,255,125);}
            else{grade="CORRIDA MÉDIA · CONFIRA";color=Color.rgb(255,238,35);}
            try{
                if(!perKm.equals(item.optString("perKm", ""))||!perHour.equals(item.optString("perHour", ""))||!grade.equals(item.optString("grade", ""))||color!=item.optInt("gradeColor",0))changed=true;
                item.put("perKm",perKm);item.put("perHour",perHour);item.put("grade",grade);item.put("gradeColor",color);
            }catch(Exception ignored){}
        }
        if(changed)prefs.edit().putString("ride_history_v1",entries.toString()).apply();
    }
    private int metricState(double value,double redBoundary,double greenBoundary){if(value<0)return -1;if(value<redBoundary)return 0;if(value<greenBoundary)return 1;return 2;}
    private double threshold(SharedPreferences prefs,String key,double fallback){try{return Double.parseDouble(prefs.getString(key,Double.toString(fallback)).trim().replace(",","."));}catch(Exception e){return fallback;}}
    private double parseNumber(String value){try{if(value==null||value.trim().isEmpty())return -1;String n=value.trim().replace("R$","").replace(" ","");if(n.contains(","))n=n.replace(".","").replace(",",".");return Double.parseDouble(n);}catch(Exception e){return -1;}}
    private String metricNumber(double value){return String.format(Locale.ROOT,"%.2f",value).replace('.',',');}

    private boolean matches(JSONObject item){
        String app=item.optString("app","").trim().toLowerCase(Locale.ROOT);if(selectedApp.equals("99 Motorista")&&!app.startsWith("99"))return false;if(selectedApp.equals("Uber Driver")&&!app.contains("uber"))return false;
        long completedAt=item.optLong("completedAt",0L);
        if(selectedDate.equals("Hoje")){return dayKey(completedAt)==dayKey(System.currentTimeMillis());}
        if(selectedDate.equals("Últimos 7 dias"))return System.currentTimeMillis()-completedAt<=7L*24*60*60*1000;
        return true;
    }
    private long dayKey(long time){return time/(24L*60*60*1000);}
    private void chooseDate(){String[] choices={"Todas as datas","Hoje","Últimos 7 dias"};new AlertDialog.Builder(this).setTitle("Período").setItems(choices,(d,w)->{selectedDate=choices[w];refresh();}).show();}
    private void chooseApp(){String[] choices={"Todos os apps","Uber Driver","99 Motorista"};new AlertDialog.Builder(this).setTitle("Aplicativo").setItems(choices,(d,w)->{selectedApp=choices[w];refresh();}).show();}
    private void chooseDeletePeriod(){
        String[] labels={"Última 1 hora","Últimas 3 horas","Últimas 6 horas","Último 1 dia"};
        long[] durations={60L*60*1000,3L*60*60*1000,6L*60*60*1000,24L*60*60*1000};
        new AlertDialog.Builder(this).setTitle("Apagar histórico").setItems(labels,(dialog,which)->confirmDelete(labels[which],durations[which])).show();
    }
    private void confirmDelete(String period,long duration){
        long cutoff=System.currentTimeMillis()-duration;int affected=0;
        for(int i=0;i<entries.length();i++){JSONObject item=entries.optJSONObject(i);if(item!=null&&item.optBoolean("completed",false)&&item.optLong("completedAt",0L)>=cutoff)affected++;}
        if(affected==0){new AlertDialog.Builder(this).setTitle("Nenhum registro nesse período").setMessage("Não há corridas para apagar em "+period.toLowerCase(Locale.ROOT)+".").setPositiveButton("OK",null).show();return;}
        new AlertDialog.Builder(this).setTitle("Confirmar exclusão")
            .setMessage("Apagar "+affected+(affected==1?" registro":" registros")+" de "+period.toLowerCase(Locale.ROOT)+"? Esta ação não pode ser desfeita.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Apagar",(d,w)->deleteSince(cutoff)).show();
    }
    private void deleteSince(long cutoff){
        JSONArray kept=new JSONArray();
        for(int i=0;i<entries.length();i++){JSONObject item=entries.optJSONObject(i);if(item==null)continue;boolean completed=item.optBoolean("completed",false);long when=item.optLong(completed?"completedAt":"acceptedAt",item.optLong("timestamp",0L));if(!completed||when<cutoff)kept.put(item);}
        getSharedPreferences("driver",MODE_PRIVATE).edit().putString("ride_history_v1",kept.toString()).apply();
        refresh();
    }

    private View rideCard(JSONObject item){
        LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setBackground(rounded(CARD,18));card.setClipToOutline(true);
        LinearLayout top=new LinearLayout(this);top.setOrientation(LinearLayout.VERTICAL);top.setPadding(dp(15),dp(14),dp(15),dp(12));
        LinearLayout appRow=new LinearLayout(this);appRow.setGravity(Gravity.CENTER_VERTICAL);
        String app=item.optString("app","Oferta");TextView icon=label(app.startsWith("99")?"99":"U",15,app.startsWith("99")?Color.BLACK:WHITE,true);icon.setGravity(Gravity.CENTER);icon.setBackground(rounded(app.startsWith("99")?Color.rgb(255,215,0):Color.BLACK,11));appRow.addView(icon,lp(42,42));
        LinearLayout appInfo=new LinearLayout(this);appInfo.setOrientation(LinearLayout.VERTICAL);appInfo.setPadding(dp(10),0,0,0);appInfo.addView(label(dateTime(item.optLong("completedAt",0L)),15,WHITE,true));appInfo.addView(label(app+(item.optString("product").isEmpty()?"":" · "+item.optString("product")),11,MUTED,false));appRow.addView(appInfo,new LinearLayout.LayoutParams(0,-2,1));top.addView(appRow);
        LinearLayout values=new LinearLayout(this);values.setGravity(Gravity.CENTER_VERTICAL);values.setPadding(0,dp(12),0,dp(10));LinearLayout received=new LinearLayout(this);received.setOrientation(LinearLayout.VERTICAL);received.addView(label("Valor recebido",10,MUTED,false));String finalFare=item.optString("completedFare","").trim();received.addView(label(finalFare.isEmpty()?"Não identificado":"R$ "+finalFare,24,WHITE,true));values.addView(received,new LinearLayout.LayoutParams(0,-2,1));values.addView(metric("R$/km",item.optString("perKm")));values.addView(metric("R$/h",item.optString("perHour")));values.addView(metric("Nota",item.optString("rating")));top.addView(values);
        String grade=item.optString("grade","");int color=item.optInt("gradeColor",Color.rgb(255,238,35));
        LinearLayout verdict=new LinearLayout(this);verdict.setOrientation(LinearLayout.VERTICAL);verdict.setPadding(dp(15),dp(9),dp(15),dp(9));verdict.setBackgroundColor(withAlpha(color,42));verdict.addView(label(grade.isEmpty()?"Análise registrada":grade,13,color,true));top.addView(verdict);
        LinearLayout stripe=new LinearLayout(this);stripe.setBackgroundColor(color);top.addView(stripe,lp(-1,4));
        LinearLayout bottom=new LinearLayout(this);bottom.setOrientation(LinearLayout.VERTICAL);bottom.setPadding(dp(15),dp(12),dp(15),dp(15));
        String distance=item.optString("distance"),minutes=item.optString("minutes");bottom.addView(label("◆  "+(distance.isEmpty()?"—":distance+" km")+"     ◷  "+(minutes.isEmpty()?"—":minutes+" min"),13,MUTED,true));
        String pickup=item.optString("pickupAddress"),ride=item.optString("rideAddress");
        if(!pickup.isEmpty())bottom.addView(routeLine("●","Embarque",item.optString("pickupMinutes").isEmpty()?pickup:item.optString("pickupMinutes")+" min · "+pickup,pickup,CYAN));
        if(!ride.isEmpty())bottom.addView(routeLine("■","Desembarque",item.optString("rideMinutes").isEmpty()?ride:item.optString("rideMinutes")+" min · "+ride,ride,ORANGE));
        if(pickup.isEmpty()&&ride.isEmpty())bottom.addView(label("Locais de embarque e desembarque não identificados na oferta",12,MUTED,false));
        card.addView(top);card.addView(bottom);return card;
    }
    private View metric(String title,String value){LinearLayout col=new LinearLayout(this);col.setOrientation(LinearLayout.VERTICAL);col.setGravity(Gravity.END);col.setPadding(dp(4),0,dp(4),0);col.addView(label(title,10,MUTED,false));col.addView(label(value.isEmpty()?"—":value,15,WHITE,true));return col;}
    private View routeLine(String symbol,String title,String text,String address,int color){LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.TOP);row.setPadding(0,dp(10),0,0);row.setClickable(true);row.setFocusable(true);TextView dot=label(symbol,13,color,true);dot.setPadding(0,0,dp(9),0);row.addView(dot);LinearLayout details=new LinearLayout(this);details.setOrientation(LinearLayout.VERTICAL);details.addView(label(title+" · toque para abrir no mapa",10,color,true));TextView location=label(text,13,WHITE,false);location.setPadding(0,dp(2),0,0);details.addView(location);row.addView(details,new LinearLayout.LayoutParams(0,-2,1));row.setOnClickListener(v->openNavigation(address));return row;}
    private void openNavigation(String address){if(address==null||address.trim().isEmpty())return;try{Intent map=new Intent(Intent.ACTION_VIEW,Uri.parse("geo:0,0?q="+Uri.encode(address.trim())));startActivity(map);}catch(Exception e){Toast.makeText(this,"Nenhum app de navegação disponível para este endereço.",Toast.LENGTH_LONG).show();}}
    private TextView filterButton(String text){TextView b=label(text,12,WHITE,true);b.setGravity(Gravity.CENTER);b.setBackground(roundedOutline(NAV,11,Color.rgb(51,75,105)));return b;}
    private String dateTime(long timestamp){return new SimpleDateFormat("dd 'de' MMM · HH:mm",new Locale("pt","BR")).format(new Date(timestamp));}
    private int withAlpha(int color,int alpha){return Color.argb(alpha,Color.red(color),Color.green(color),Color.blue(color));}
    private TextView label(String text,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
    private LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));}
    private LinearLayout.LayoutParams topMargin(int w,int h,int top,int bottom){LinearLayout.LayoutParams p=lp(w,h);p.topMargin=dp(top);p.bottomMargin=dp(bottom);return p;}
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private GradientDrawable rounded(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private GradientDrawable roundedOutline(int color,int radius,int stroke){GradientDrawable d=rounded(color,radius);d.setStroke(dp(1),stroke);return d;}
}
