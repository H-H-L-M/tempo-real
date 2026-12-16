package br.com.henri.contacorrida;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.RecoverableSecurityException;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import androidx.core.content.FileProvider;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Collections;

/** Lista e reproduz os vídeos criados pela Câmera Secreta do aplicativo. */
public class RecordedVideosActivity extends Activity {
    private static final int BG=Color.rgb(7,9,22), NAV=Color.rgb(8,24,51), CARD=Color.rgb(14,19,42);
    private static final int WHITE=Color.rgb(244,242,255), MUTED=Color.rgb(169,178,205), CYAN=Color.rgb(82,245,239), PINK=Color.rgb(255,55,196);
    private LinearLayout list;

    @Override public void onCreate(Bundle state){
        super.onCreate(state);getWindow().setStatusBarColor(NAV);getWindow().setNavigationBarColor(BG);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);LinearLayout page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);page.setPadding(dp(18),dp(10),dp(18),dp(28));page.setBackgroundColor(BG);scroll.addView(page);setContentView(scroll);
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);TextView back=text("‹",36,CYAN,true);back.setGravity(Gravity.CENTER);header.addView(back,lp(44,52));back.setOnClickListener(v->finish());LinearLayout titles=new LinearLayout(this);titles.setOrientation(LinearLayout.VERTICAL);titles.addView(text("VÍDEOS GRAVADOS",17,WHITE,true));titles.addView(text("CÂMERA SECRETA · TEMPO R$",10,CYAN,true));header.addView(titles);page.addView(header);
        TextView intro=text("Toque em uma gravação para reproduzi-la.",13,MUTED,false);LinearLayout.LayoutParams ip=lp(-1,-2);ip.topMargin=dp(12);ip.bottomMargin=dp(12);page.addView(intro,ip);
        list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);page.addView(list,lp(-1,-2));loadVideos();
    }

    @Override protected void onResume(){super.onResume();if(list!=null)loadVideos();}

    private void loadVideos(){
        list.removeAllViews();ArrayList<Video> videos=new ArrayList<>();
        if(Build.VERSION.SDK_INT>=29){
            String relative=Environment.DIRECTORY_MOVIES+"/Tempo R$/";
            String[] columns={MediaStore.Video.Media._ID,MediaStore.Video.Media.DISPLAY_NAME,MediaStore.Video.Media.DATE_ADDED,MediaStore.Video.Media.DURATION,MediaStore.Video.Media.SIZE};
            try(Cursor cursor=getContentResolver().query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,columns,MediaStore.Video.Media.RELATIVE_PATH+"=?",new String[]{relative},MediaStore.Video.Media.DATE_ADDED+" DESC")){
                if(cursor!=null){int id=cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID),name=cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME),date=cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED),duration=cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION),size=cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE);while(cursor.moveToNext()){Uri uri=Uri.withAppendedPath(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,cursor.getString(id));videos.add(new Video(cursor.getString(name),cursor.getLong(date)*1000L,cursor.getLong(duration),cursor.getLong(size),uri,null));}}
            }catch(Exception ignored){}
        }else{
            File base=getExternalFilesDir(Environment.DIRECTORY_MOVIES);File dir=base==null?null:new File(base,"Tempo R$");File[] files=dir==null?null:dir.listFiles((d,n)->n.toLowerCase().endsWith(".mp4"));if(files!=null){java.util.Arrays.sort(files,(a,b)->Long.compare(b.lastModified(),a.lastModified()));for(File f:files)videos.add(new Video(f.getName(),f.lastModified(),0,f.length(),Uri.fromFile(f),f));}
        }
        if(videos.isEmpty()){TextView empty=text("Nenhum vídeo gravado ainda. Quando a Câmera Secreta salvar uma gravação, ela aparecerá aqui.",14,MUTED,false);empty.setGravity(Gravity.CENTER);empty.setPadding(dp(18),dp(30),dp(18),dp(30));empty.setBackground(card());list.addView(empty);return;}
        for(Video video:videos)addVideo(video);
    }

    private void addVideo(Video video){
        LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(14),dp(12),dp(14),dp(10));card.setBackground(card());LinearLayout.LayoutParams rp=lp(-1,-2);rp.bottomMargin=dp(9);list.addView(card,rp);
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);card.addView(row,lp(-1,-2));
        TextView icon=text("▶",19,CYAN,true);icon.setGravity(Gravity.CENTER);GradientDrawable circle=new GradientDrawable();circle.setColor(Color.rgb(27,43,74));circle.setShape(GradientDrawable.OVAL);circle.setStroke(dp(1),CYAN);icon.setBackground(circle);row.addView(icon,lp(44,44));
        LinearLayout copy=new LinearLayout(this);copy.setOrientation(LinearLayout.VERTICAL);copy.setPadding(dp(12),0,0,0);TextView name=text(video.name,14,WHITE,true);name.setSingleLine(true);name.setEllipsize(android.text.TextUtils.TruncateAt.END);copy.addView(name);String details=DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT).format(new Date(video.date))+" · "+formatDuration(video.duration)+" · "+formatSize(video.size);TextView meta=text(details,11,MUTED,false);meta.setPadding(0,dp(4),0,0);copy.addView(meta);row.addView(copy,new LinearLayout.LayoutParams(0,-2,1));TextView arrow=text("›",27,PINK,true);row.addView(arrow,lp(24,40));row.setOnClickListener(v->play(video));
        LinearLayout actions=new LinearLayout(this);actions.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);LinearLayout.LayoutParams ap=lp(-1,38);ap.topMargin=dp(8);card.addView(actions,ap);
        TextView share=text("Compartilhar",12,CYAN,true);share.setGravity(Gravity.CENTER);share.setPadding(dp(10),0,dp(10),0);share.setBackground(outline(Color.rgb(20,34,62),12,CYAN));actions.addView(share,lp(-2,34));share.setOnClickListener(v->share(video));
        TextView delete=text("Excluir",12,Color.rgb(255,119,140),true);delete.setGravity(Gravity.CENTER);delete.setPadding(dp(12),0,dp(12),0);delete.setBackground(outline(Color.rgb(52,27,43),12,Color.rgb(255,90,120)));LinearLayout.LayoutParams delp=lp(-2,34);delp.leftMargin=dp(8);actions.addView(delete,delp);delete.setOnClickListener(v->confirmDelete(video));
    }

    private void play(Video video){try{Uri uri=video.file!=null?FileProvider.getUriForFile(this,getPackageName()+".files",video.file):video.uri;Intent i=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"video/mp4").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(i);}catch(Exception e){Toast.makeText(this,"Não encontrei um reprodutor de vídeo instalado.",Toast.LENGTH_LONG).show();}}
    private void share(Video video){try{Uri uri=video.file!=null?FileProvider.getUriForFile(this,getPackageName()+".files",video.file):video.uri;Intent send=new Intent(Intent.ACTION_SEND).setType("video/mp4").putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(Intent.createChooser(send,"Compartilhar vídeo"));}catch(Exception e){Toast.makeText(this,"Não foi possível compartilhar este vídeo.",Toast.LENGTH_LONG).show();}}
    private void confirmDelete(Video video){new AlertDialog.Builder(this).setTitle("Excluir vídeo?").setMessage("Esta gravação será removida do celular.").setNegativeButton("Cancelar",null).setPositiveButton("Excluir",(d,w)->delete(video)).show();}
    private void delete(Video video){
        if(video.file!=null){if(video.file.delete()){Toast.makeText(this,"Vídeo excluído.",Toast.LENGTH_SHORT).show();loadVideos();}else Toast.makeText(this,"Não foi possível excluir o vídeo.",Toast.LENGTH_LONG).show();return;}
        try{int deleted=getContentResolver().delete(video.uri,null,null);if(deleted>0){Toast.makeText(this,"Vídeo excluído.",Toast.LENGTH_SHORT).show();loadVideos();}else Toast.makeText(this,"Não foi possível excluir o vídeo.",Toast.LENGTH_LONG).show();}
        catch(RecoverableSecurityException e){try{startIntentSenderForResult(e.getUserAction().getActionIntent().getIntentSender(),2401,null,0,0,0);}catch(Exception ignored){Toast.makeText(this,"Não foi possível solicitar permissão para excluir.",Toast.LENGTH_LONG).show();}}
        catch(SecurityException e){if(Build.VERSION.SDK_INT>=30){try{startIntentSenderForResult(MediaStore.createDeleteRequest(getContentResolver(),Collections.singletonList(video.uri)).getIntentSender(),2401,null,0,0,0);}catch(Exception ignored){Toast.makeText(this,"Não foi possível solicitar permissão para excluir.",Toast.LENGTH_LONG).show();}}else Toast.makeText(this,"Não foi possível excluir o vídeo.",Toast.LENGTH_LONG).show();}
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){super.onActivityResult(requestCode,resultCode,data);if(requestCode==2401){if(resultCode==RESULT_OK){Toast.makeText(this,"Vídeo excluído.",Toast.LENGTH_SHORT).show();loadVideos();}else Toast.makeText(this,"Exclusão cancelada.",Toast.LENGTH_SHORT).show();}}
    private String formatDuration(long ms){if(ms<=0)return "Vídeo";long sec=ms/1000;return String.format(java.util.Locale.getDefault(),"%d:%02d",sec/60,sec%60);}
    private String formatSize(long bytes){if(bytes<=0)return "";return String.format(java.util.Locale.getDefault(),"%.1f MB",bytes/(1024.0*1024.0));}
    private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
    private LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));}
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private GradientDrawable card(){GradientDrawable d=new GradientDrawable();d.setColor(CARD);d.setCornerRadius(dp(16));d.setStroke(dp(1),Color.rgb(43,45,89));return d;}
    private GradientDrawable outline(int color,int radius,int stroke){GradientDrawable d=card();d.setColor(color);d.setCornerRadius(dp(radius));d.setStroke(dp(1),stroke);return d;}
    private static final class Video{final String name;final long date,duration,size;final Uri uri;final File file;Video(String n,long d,long du,long s,Uri u,File f){name=n;date=d;duration=du;size=s;uri=u;file=f;}}
}
