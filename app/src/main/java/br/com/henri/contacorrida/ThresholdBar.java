package br.com.henri.contacorrida;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;
import java.util.Locale;

/** Dois controles arrastáveis em formato de cristal, com faixas neon verdes, amarelas e vermelhas. */
final class ThresholdBar extends View {
    interface Listener { void onChanged(double lowLimit, double highLimit); }
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final double min,max;
    private double lowLimit,highLimit;
    private int active=-1;
    private Listener listener;
    private final int green=Color.rgb(40,255,125), yellow=Color.rgb(255,238,35), red=Color.rgb(255,56,89), track=Color.rgb(42,53,75);
    private String valuePrefix="",valueSuffix="";

    ThresholdBar(Context context,double min,double max,double lowLimit,double highLimit){super(context);this.min=min;this.max=max;setLayerType(View.LAYER_TYPE_SOFTWARE,null);setThresholds(lowLimit,highLimit);setContentDescription("Barra com dois limites ajustáveis");}
    void setOnThresholdChangeListener(Listener listener){this.listener=listener;}
    void setValueFormat(String prefix,String suffix){valuePrefix=prefix;valueSuffix=suffix;}
    double getGreenLimit(){return lowLimit;} double getRedLimit(){return highLimit;}
    void setThresholds(double greenLimit,double redLimit){double gap=(max-min)/100.0;lowLimit=Math.max(min,Math.min(max-gap,greenLimit));highLimit=Math.max(lowLimit+gap,Math.min(max,redLimit));invalidate();}
    private float x(double value){float start=getPaddingLeft()+dp(12),end=getWidth()-getPaddingRight()-dp(12);return start+(float)((value-min)/(max-min))*(end-start);}
    @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);float y=getHeight()*.68f,r=dp(11),start=x(min),end=x(max),left=x(lowLimit),right=x(highLimit);paint.clearShadowLayer();paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeWidth(dp(7));paint.setColor(track);canvas.drawLine(start,y,end,y,paint);paint.setShadowLayer(dp(8),0,0,red);paint.setColor(red);canvas.drawLine(start,y,left,y,paint);paint.setShadowLayer(dp(8),0,0,yellow);paint.setColor(yellow);canvas.drawLine(left,y,right,y,paint);paint.setShadowLayer(dp(8),0,0,green);paint.setColor(green);canvas.drawLine(right,y,end,y,paint);drawCrystal(canvas,left,y,r,red);drawCrystal(canvas,right,y,r,green);drawValue(canvas,left,y,red,format(lowLimit));drawValue(canvas,right,y,green,format(highLimit));}
    private void drawCrystal(Canvas canvas,float cx,float cy,float r,int color){Path gem=new Path();gem.moveTo(cx,cy-r);gem.lineTo(cx+r*.76f,cy-r*.28f);gem.lineTo(cx+r*.62f,cy+r*.42f);gem.lineTo(cx,cy+r);gem.lineTo(cx-r*.62f,cy+r*.42f);gem.lineTo(cx-r*.76f,cy-r*.28f);gem.close();paint.setStyle(Paint.Style.FILL);paint.setColor(Color.rgb(16,24,43));paint.setShadowLayer(dp(10),0,0,color);canvas.drawPath(gem,paint);paint.clearShadowLayer();paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(2.5f));paint.setColor(color);canvas.drawPath(gem,paint);paint.setStrokeWidth(dp(1));paint.setColor(Color.WHITE);canvas.drawLine(cx,cy-r+dp(3),cx,cy+r-dp(3),paint);canvas.drawLine(cx-r*.6f,cy-r*.2f,cx,cy+r-dp(3),paint);canvas.drawLine(cx+r*.6f,cy-r*.2f,cx,cy+r-dp(3),paint);paint.setStyle(Paint.Style.FILL);}
    private void drawValue(Canvas canvas,float cx,float cy,int color,String value){float textSize=dp(12);paint.clearShadowLayer();paint.setTypeface(android.graphics.Typeface.create("sans-serif",android.graphics.Typeface.BOLD));paint.setTextSize(textSize);float width=paint.measureText(value)+dp(14),height=dp(22),center=cx;float leftEdge=getPaddingLeft()+width/2+dp(2),rightEdge=getWidth()-getPaddingRight()-width/2-dp(2);if(cx==x(lowLimit)&&Math.abs(x(highLimit)-cx)<width+dp(6))center-=width*.38f;else if(cx==x(highLimit)&&Math.abs(cx-x(lowLimit))<width+dp(6))center+=width*.38f;center=Math.max(leftEdge,Math.min(rightEdge,center));float top=Math.max(dp(1),cy-dp(38));paint.setStyle(Paint.Style.FILL);paint.setColor(Color.rgb(22,29,47));paint.setShadowLayer(dp(7),0,0,color);canvas.drawRoundRect(center-width/2,top,center+width/2,top+height,dp(7),dp(7),paint);paint.clearShadowLayer();paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(1.5f));paint.setColor(color);canvas.drawRoundRect(center-width/2,top,center+width/2,top+height,dp(7),dp(7),paint);paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);paint.setTextAlign(Paint.Align.CENTER);canvas.drawText(value,center,top+height*.72f,paint);paint.setTextAlign(Paint.Align.LEFT);}
    private String format(double value){return valuePrefix+String.format(new Locale("pt","BR"),max>100?"%.0f":"%.2f",value)+valueSuffix;}
    @Override public boolean onTouchEvent(MotionEvent event){switch(event.getActionMasked()){case MotionEvent.ACTION_DOWN:active=Math.abs(event.getX()-x(lowLimit))<=Math.abs(event.getX()-x(highLimit))?0:1;getParent().requestDisallowInterceptTouchEvent(true);update(event.getX());return true;case MotionEvent.ACTION_MOVE:update(event.getX());return true;case MotionEvent.ACTION_UP:update(event.getX());active=-1;invalidate();performClick();return true;case MotionEvent.ACTION_CANCEL:active=-1;invalidate();return true;default:return true;}}
    private void update(float px){float start=x(min),end=x(max);double value=min+Math.max(0,Math.min(1,(px-start)/(end-start)))*(max-min),gap=(max-min)/100.0;if(active==0)lowLimit=Math.min(highLimit-gap,value);else if(active==1)highLimit=Math.max(lowLimit+gap,value);invalidate();if(listener!=null)listener.onChanged(lowLimit,highLimit);}
    @Override public boolean performClick(){super.performClick();return true;}
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
}
