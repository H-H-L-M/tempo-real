package br.com.henri.contacorrida;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.ContentValues;
import android.net.Uri;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;
import android.util.Size;
import android.view.Surface;
import java.io.File;
import java.io.FileDescriptor;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;

/** Gravação de vídeo apenas pela câmera, visível e iniciada pelo usuário. */
public class CameraRecorderService extends Service {
    public static final String ACTION_START = "br.com.henri.contacorrida.camera.START";
    public static final String ACTION_STOP = "br.com.henri.contacorrida.camera.STOP";
    private static final String CHANNEL = "recording";
    private static final int NOTIFICATION_ID = 4201;
    public static volatile boolean recording = false;

    private HandlerThread thread;
    private Handler worker;
    private CameraDevice camera;
    private CameraCaptureSession session;
    private MediaRecorder recorder;
    private long startedAt;
    private long maxDurationMs;
    private long segmentDurationMs;
    private boolean stopping;
    private volatile boolean starting;
    private ParcelFileDescriptor outputFd;
    private Uri outputUri;

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) { stopRecording(); return START_NOT_STICKY; }
        if (recording || starting) return START_STICKY;
        createChannel();
        Notification n = buildNotification("Preparando gravação…");
        if (Build.VERSION.SDK_INT >= 34) startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA);
        else startForeground(NOTIFICATION_ID, n);
        if (checkSelfPermission(android.Manifest.permission.CAMERA) != android.content.pm.PackageManager.PERMISSION_GRANTED) { stopSelf(); return START_NOT_STICKY; }
        startedAt = android.os.SystemClock.elapsedRealtime();
        stopping = false;
        starting = true;
        thread = new HandlerThread("CorridasCamera"); thread.start(); worker = new Handler(thread.getLooper());
        worker.post(this::openCamera);
        return START_STICKY;
    }

    private void openCamera() {
        try {
            CameraManager manager = getSystemService(CameraManager.class);
            boolean front = Boolean.parseBoolean(getSharedPreferences("driver", MODE_PRIVATE).getString("camera_front", "true"));
            String chosen = null;
            for (String id : manager.getCameraIdList()) {
                CameraCharacteristics c = manager.getCameraCharacteristics(id);
                Integer facing = c.get(CameraCharacteristics.LENS_FACING);
                if (facing != null && facing == (front ? CameraCharacteristics.LENS_FACING_FRONT : CameraCharacteristics.LENS_FACING_BACK)) { chosen = id; break; }
            }
            if (chosen == null) throw new IllegalStateException("A lente selecionada não foi encontrada.");
            StreamConfigurationMap map = manager.getCameraCharacteristics(chosen).get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            if (map != null) {
                Size[] sizes = map.getOutputSizes(MediaRecorder.class);
                if (sizes != null && sizes.length > 0) {
                    int quality = prefInt("camera_quality", 1);
                    int targetHeight = quality == 0 ? 480 : (quality == 2 ? 1080 : 720);
                    Arrays.sort(sizes, (a,b) -> Integer.compare(Math.abs(a.getHeight()-targetHeight), Math.abs(b.getHeight()-targetHeight)));
                    selectedSize = sizes[0];
                }
            }
            if (selectedSize == null) selectedSize = new Size(1280, 720);
            Integer rotation = manager.getCameraCharacteristics(chosen).get(CameraCharacteristics.SENSOR_ORIENTATION);
            sensorOrientation = rotation == null ? 0 : rotation;
            manager.openCamera(chosen, new CameraDevice.StateCallback() {
                @Override public void onOpened(CameraDevice device) { starting=false; camera = device; worker.post(CameraRecorderService.this::startSegment); }
                @Override public void onDisconnected(CameraDevice device) { device.close(); camera = null; stopRecording(); }
                @Override public void onError(CameraDevice device, int error) { device.close(); camera = null; stopRecording(); }
            }, worker);
        } catch (Exception e) { stopRecording(); }
    }

    private Size selectedSize;
    private int sensorOrientation;

    private void startSegment() {
        if (stopping || camera == null) return;
        try {
            android.content.SharedPreferences p = getSharedPreferences("driver", MODE_PRIVATE);
            int segmentMinutes = prefInt("camera_segment_minutes", 5);
            int maxHours = prefInt("camera_max_hours", 1);
            segmentDurationMs = Math.max(1, segmentMinutes) * 60_000L;
            maxDurationMs = Math.max(1, maxHours) * 3_600_000L;
            String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
            String fileName = "Viagem_" + stamp + ".mp4";
            FileDescriptor outputDescriptor;
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues values = new ContentValues(); values.put(MediaStore.Video.Media.DISPLAY_NAME,fileName); values.put(MediaStore.Video.Media.MIME_TYPE,"video/mp4");
                values.put(MediaStore.Video.Media.RELATIVE_PATH,Environment.DIRECTORY_MOVIES+"/Tempo R$"); values.put(MediaStore.Video.Media.IS_PENDING,1);
                outputUri=getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,values);
                if(outputUri==null)throw new IllegalStateException("Não foi possível criar o vídeo na galeria.");
                outputFd=getContentResolver().openFileDescriptor(outputUri,"w"); if(outputFd==null)throw new IllegalStateException("Não foi possível abrir o arquivo de vídeo."); outputDescriptor=outputFd.getFileDescriptor();
            } else {
                File dir = new File(getExternalFilesDir(Environment.DIRECTORY_MOVIES), "Tempo R$");
                if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("Não foi possível criar a pasta de gravação.");
                File file = new File(dir,fileName); outputDescriptor=null;
                recorder = Build.VERSION.SDK_INT >= 31 ? new MediaRecorder(this) : new MediaRecorder();
                configureRecorder(p,file, null);
                return;
            }
            recorder = Build.VERSION.SDK_INT >= 31 ? new MediaRecorder(this) : new MediaRecorder();
            configureRecorder(p,null,outputDescriptor);
        } catch (Exception e) { stopRecording(); }
    }

    private void configureRecorder(android.content.SharedPreferences p,File file,FileDescriptor descriptor) throws Exception {
            recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
            recorder.setVideoSize(selectedSize.getWidth(), selectedSize.getHeight());
            recorder.setVideoFrameRate(30);
            int quality = prefInt("camera_quality", 1);
            recorder.setVideoEncodingBitRate(quality == 0 ? 1_500_000 : quality == 2 ? 8_000_000 : 4_000_000);
            recorder.setOrientationHint(sensorOrientation);
            if(descriptor!=null)recorder.setOutputFile(descriptor);else recorder.setOutputFile(file.getAbsolutePath());
            recorder.prepare();
            Surface surface = recorder.getSurface();
            camera.createCaptureSession(Arrays.asList(surface), new CameraCaptureSession.StateCallback() {
                @Override public void onConfigured(CameraCaptureSession configured) {
                    if (stopping) { configured.close(); return; }
                    try {
                        session = configured;
                        CaptureRequest.Builder request = camera.createCaptureRequest(CameraDevice.TEMPLATE_RECORD);
                        request.addTarget(surface);
                        request.set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO);
                        configured.setRepeatingRequest(request.build(), null, worker);
                        recorder.start(); recording = true;
                        updateNotification("Gravando vídeo · " + selectedSize.getWidth() + "×" + selectedSize.getHeight());
                        long remain = maxDurationMs - (android.os.SystemClock.elapsedRealtime() - startedAt);
                        if (remain > 0) worker.postDelayed(CameraRecorderService.this::rotateOrStop, Math.min(segmentDurationMs, remain)); else stopRecording();
                    } catch (Exception e) { stopRecording(); }
                }
                @Override public void onConfigureFailed(CameraCaptureSession failed) { failed.close(); stopRecording(); }
            }, worker);
    }

    private void rotateOrStop() {
        if (stopping) return;
        if (android.os.SystemClock.elapsedRealtime() - startedAt >= maxDurationMs) { stopRecording(); return; }
        try { if (session != null) { session.stopRepeating(); session.close(); session = null; } } catch (Exception ignored) { }
        releaseRecorder(true);
        startSegment();
    }

    private void releaseRecorder(boolean save) {
        boolean valid=save && recorder!=null;
        if (recorder != null) {
            try { recorder.stop(); } catch (RuntimeException ignored) { valid = false; }
        }
        if (recorder != null) {
        try { recorder.reset(); recorder.release(); } catch (Exception ignored) { }
        recorder = null;
        }
        finishOutput(valid);
    }

    private void finishOutput(boolean valid) {
        if(outputUri!=null){try{if(valid){ContentValues done=new ContentValues();done.put(MediaStore.Video.Media.IS_PENDING,0);getContentResolver().update(outputUri,done,null,null);}else getContentResolver().delete(outputUri,null,null);}catch(Exception ignored){}}
        outputUri=null;
        if(outputFd!=null){try{outputFd.close();}catch(Exception ignored){}outputFd=null;}
    }

    private void stopRecording() {
        if (stopping) return;
        if (worker != null && Looper.myLooper() != worker.getLooper()) { worker.post(this::stopRecording); return; }
        stopping = true;
        starting = false;
        recording = false;
        if (worker != null) worker.removeCallbacksAndMessages(null);
        try { if (session != null) { session.stopRepeating(); session.close(); } } catch (Exception ignored) { }
        session = null;
        releaseRecorder(true);
        if (camera != null) { camera.close(); camera = null; }
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE); else stopForeground(true);
        stopSelf();
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm.getNotificationChannel(CHANNEL) == null) nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Gravação de viagem", NotificationManager.IMPORTANCE_LOW));
        }
    }
    private Notification buildNotification(String text) {
        Intent stop = new Intent(this, CameraRecorderService.class).setAction(ACTION_STOP);
        PendingIntent pi = PendingIntent.getService(this, 4202, stop, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        return b.setSmallIcon(android.R.drawable.presence_video_online).setContentTitle("Tempo R$ · gravação ativa")
            .setContentText(text).setOngoing(true).setCategory(Notification.CATEGORY_SERVICE)
            .addAction(new Notification.Action.Builder(null, "PARAR", pi).build()).build();
    }
    private void updateNotification(String text) { NotificationManager nm = getSystemService(NotificationManager.class); if (nm != null) nm.notify(NOTIFICATION_ID, buildNotification(text)); }
    private int prefInt(String key,int fallback){try{return Integer.parseInt(getSharedPreferences("driver",MODE_PRIVATE).getString(key,Integer.toString(fallback)));}catch(Exception e){return fallback;}}

    @Override public void onDestroy() { if (!stopping) stopRecording(); if (thread != null) thread.quitSafely(); super.onDestroy(); }
    @Override public IBinder onBind(Intent intent) { return null; }
}
