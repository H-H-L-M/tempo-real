package br.com.henri.temporeal;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Synthetic, offline offer screen used only to exercise Tempo R$ accessibility reading. */
public final class MainActivity extends Activity {
    private static final int BG=Color.rgb(12,14,24), CARD=Color.rgb(30,33,44), WHITE=Color.rgb(247,247,250), MUTED=Color.rgb(191,194,204), CYAN=Color.rgb(72,239,231), PURPLE=Color.rgb(190,70,245);
    private static final String[][] OFFERS={
        {"R$ 18,60","4,91 (192 corridas)","5 min (1,5 km)","33 min (12,2 km)","Praça Central, Setor Norte","Terminal Rodoviário, Centro"},
        {"R$ 32,00","4,96 (436 corridas)","6 min (2,0 km)","30 min (14,0 km)","Rua das Flores, Centro","Shopping Cidade, Asa Sul"},
        {"R$ 7,00","4,82 (708 corridas)","3 min (0,8 km)","10 min (3,7 km)","Avenida Central, Setor Oeste","Estação Parque, Centro"}
    };
    private int offerIndex=0;
    private LinearLayout card;
    private TextView counter;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(Color.BLACK);
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(BG);
        LinearLayout root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(dp(20),dp(28),dp(20),dp(24)); scroll.addView(root); setContentView(scroll);

        TextView title=label("TEMPO REAL",28,CYAN,true); title.setLetterSpacing(.08f); root.addView(title);
        TextView subtitle=label("SIMULADOR DE OFERTAS",13,PURPLE,true); subtitle.setPadding(0,dp(4),0,dp(22)); root.addView(subtitle);
        TextView info=label("Ofertas fictícias para testar o aviso do Tempo R$. Nenhuma corrida é real e este app não se conecta à Uber ou à 99.",14,MUTED,false); info.setLineSpacing(dp(3),1f); info.setPadding(0,0,0,dp(18)); root.addView(info);

        card=new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL); card.setPadding(dp(18),dp(18),dp(18),dp(18)); card.setBackground(outline(CARD,20,PURPLE)); root.addView(card,new LinearLayout.LayoutParams(-1,-2));
        renderOffer();

        Button next=new Button(this); next.setAllCaps(false); next.setText("Gerar próxima oferta fictícia"); next.setTextColor(Color.WHITE); next.setTextSize(16); next.setTypeface(null,Typeface.BOLD); next.setBackground(round(PURPLE,14)); LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,dp(56)); bp.topMargin=dp(18); root.addView(next,bp);
        next.setOnClickListener(v->{offerIndex=(offerIndex+1)%OFFERS.length;renderOffer();});
        counter=label("Exemplo 1 de 3",12,MUTED,false); counter.setGravity(Gravity.CENTER); counter.setPadding(0,dp(12),0,0); root.addView(counter);
    }

    private void renderOffer(){
        card.removeAllViews(); String[] o=OFFERS[offerIndex];
        add("SIMULAÇÃO · OFERTA FICTÍCIA",12,CYAN,true,0,dp(7));
        add("UberX · Teste",15,PURPLE,true,0,dp(10));
        add("Valor da viagem: "+o[0],32,WHITE,true,0,dp(4));
        add("Nota do passageiro: "+o[1],15,MUTED,true,0,dp(12));
        add(o[2]+" até o embarque",17,WHITE,true,0,dp(2));
        add("Embarque: "+o[4],15,MUTED,false,0,dp(9));
        add(o[3]+" de viagem",17,WHITE,true,0,dp(2));
        add("Destino: "+o[5],15,MUTED,false,0,dp(14));
        add("ACEITAR TESTE · SEM AÇÃO REAL",12,CYAN,true,0,0);
        if(counter!=null)counter.setText("Exemplo "+(offerIndex+1)+" de "+OFFERS.length+" · toque para trocar os dados");
    }

    private void add(String text,int size,int color,boolean bold,int top,int bottom){TextView v=label(text,size,color,bold);v.setPadding(0,top,0,bottom);card.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    private TextView label(String text,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(text);v.setTextSize(size);v.setTextColor(color);if(bold)v.setTypeface(null,Typeface.BOLD);return v;}
    private GradientDrawable round(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private GradientDrawable outline(int color,int radius,int stroke){GradientDrawable d=round(color,radius);d.setStroke(dp(2),stroke);return d;}
    private int dp(int value){return (int)(value*getResources().getDisplayMetrics().density+.5f);}
}
