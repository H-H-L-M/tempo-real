package br.com.henri.contacorrida;

import android.accessibilityservice.AccessibilityService;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.content.ComponentName;
import android.content.BroadcastReceiver;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.ContentValues;
import android.net.Uri;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.hardware.HardwareBuffer;
import android.os.Environment;
import android.os.Build;
import android.os.SystemClock;
import android.content.pm.ServiceInfo;
import android.view.Display;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.TextView;
import android.widget.LinearLayout;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.Toast;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import org.json.JSONArray;
import org.json.JSONObject;
import android.speech.tts.TextToSpeech;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import java.util.Locale;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.io.OutputStream;
import java.util.concurrent.atomic.AtomicBoolean;

/** Acompanha ofertas localmente e nunca executa ações na tela. */
public class OfferWatchService extends AccessibilityService {
    private static final String CHANNEL = "offers";
    private static final String MONITOR_CHANNEL = "copilot_monitor";
    private static final int MONITOR_NOTIFICATION_ID = 4103;
    private static final String UBER_DRIVER = "com.ubercab.driver";
    private static final String NINETY_NINE_DRIVER = "com.app99.driver";
    private static final String TEMPO_REAL_SIMULATOR = "br.com.henri.temporeal";
    // O Android não permite que um aplicativo desligue o próprio serviço de acessibilidade.
    // Em vez disso, pausamos a leitura da tela e removemos as sobreposições em aplicativos financeiros.
    private static final java.util.Set<String> KNOWN_FINANCE_APPS = new java.util.HashSet<>(java.util.Arrays.asList(
        "com.nu.production", "com.bb.android", "com.itau", "br.com.bradesco", "br.gov.caixa",
        "br.com.santander", "br.com.intermedium", "com.c6bank.app", "com.mercadopago.wallet",
        "com.picpay", "br.com.neon", "br.com.uol.ps.myaccount", "com.bradesco.next",
        "com.originalbank", "com.btgpactual.digital", "br.com.sicredi", "br.com.sicoobnet"
    ));
    private static final long COOLDOWN_MS = 20_000;
    // O Uber emite vários eventos de mudança de conteúdo acessível enquanto o cartão
    // da oferta anima. Limitamos as leituras síncronas da árvore para não bloquear a
    // linha principal do serviço de acessibilidade nem desconectar o monitor.
    private static final long UBER_TREE_READ_INTERVAL_MS = 250L;
    private static final int MAX_ACCESSIBILITY_NODES = 350;
    private static final int MAX_ACCESSIBILITY_DEPTH = 24;
    // Mantém os cartões de oferta desenhados em tela pelo 99 responsivos, sem esperar
    // o intervalo antigo de 1,5 segundo antes de cada captura.
    private static final long SCREENSHOT_INTERVAL_MS = 900;
    private static final Pattern FINAL_FARE_LABEL = Pattern.compile(
        "(?:\\b(?:voce\\s+)?ganhou\\b|\\bganh(?:os?|ei)\\s+(?:da|na)\\s+(?:corrida|viagem)\\b|\\bseus?\\s+ganhos?\\b|\\brecebid[oa]s?\\b|\\brecebeu\\b|\\bvalor\\s+(?:(?:final|total|recebido)\\s+)?(?:da\\s+)?(?:corrida|viagem)\\b|\\btotal\\s+(?:recebid[oa]|ganho|da\\s+(?:corrida|viagem))\\b|\\b(?:resumo|fechamento)\\s+(?:da\\s+)?(?:corrida|viagem)\\b|\\byou\\s+earned\\b|\\btrip\\s+(?:fare|earnings)\\b|\\btotal\\s+fare\\b)"
    );
    private static final Pattern CURRENCY_AMOUNT = Pattern.compile("(?:r\\s*\\$|\\$)\\s*([0-9][0-9.,]{0,11})");
    private long lastAlertAt;
    private long lastScreenshotAt;
    private long lastUberTreeReadAt;
    private final AtomicBoolean screenshotInFlight = new AtomicBoolean(false);
    private TextRecognizer textRecognizer;
    private TextToSpeech tts;
    private WindowManager windowManager;
    private TextView floatingButton;
    private WindowManager.LayoutParams floatingParams;
    private BroadcastReceiver settingsReceiver;
    private View offerOverlay;
    private WindowManager.LayoutParams offerParams;
    private int offerGradeColor = Color.rgb(255, 204, 80);
    private View shortcutPanel;
    private WindowManager.LayoutParams shortcutPanelParams;
    private TextView shortcutEarningsGlyph;
    private TextView shortcutCameraGlyph;
    private float floatingDownX, floatingDownY;
    private int floatingStartX, floatingStartY;
    private boolean floatingDragging;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable hideOffer;
    private Runnable clearAfterMiss;
    private int consecutive99OcrMisses;
    private String activeOfferKey = "";
    private String pendingOfferKey = "";
    private int pendingOfferCount;
    private long pendingOfferAt;
    private OfferDetails pendingRideOffer;
    private OfferGrade pendingRideGrade;
    private boolean pendingRideSaved;
    private long lastCancellationRemovalAt;
    private String lastCancellationRemovalPackage="";
    private boolean offerDismissed;
    private boolean pausedForBank;
    private boolean monitorForegroundStarted;
    private static final String DRIVER_PREFS="driver";
    private static final String COPILOT_HEARTBEAT="copilot_service_heartbeat";
    private final Runnable monitorHeartbeat=new Runnable(){@Override public void run(){
        if(!getSharedPreferences(DRIVER_PREFS,MODE_PRIVATE).getBoolean("copilot_enabled",true))return;
        getSharedPreferences(DRIVER_PREFS,MODE_PRIVATE).edit().putLong(COPILOT_HEARTBEAT,System.currentTimeMillis()).apply();
        handler.postDelayed(this,15_000L);
    }};
    private boolean tempoAppForeground;
    private boolean periodic99Scheduled;
    private String activeDriverPackage = "";
    private long lastDriverEventAt;
    private final Map<String, Boolean> financePackageCache = new HashMap<>();
    private final Runnable periodic99Scan = new Runnable() {
        @Override public void run() {
            if (pausedForBank || !NINETY_NINE_DRIVER.equals(activeDriverPackage)
                    || !isSelectedDriver(NINETY_NINE_DRIVER)) { periodic99Scheduled=false; return; }
            // Em algumas telas, o cartão desenhado pelo 99 não tem uma árvore de
            // acessibilidade útil, mas o painel de notificações do sistema tem. Não
            // fazemos reconhecimento de texto da interface do sistema quando o
            // aplicativo de motorista está apenas atrás dela.
            if(isDriverSurfaceForeground(NINETY_NINE_DRIVER))captureAndReadScreen(NINETY_NINE_DRIVER, false);
            handler.postDelayed(this, 1_000L);
        }
    };

    public static void postTestNotification(Context context) {
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null) {
            NotificationChannel channel = new NotificationChannel(CHANNEL, "Ofertas detectadas", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Aviso sonoro quando uma possível oferta aparece no Uber Driver ou no 99 Motorista");
            nm.createNotificationChannel(channel);
        }
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(context, CHANNEL) : new Notification.Builder(context);
        nm.notify(4102, builder
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Teste do Tempo R$")
            .setContentText("Se este aviso apareceu, as notificações estão funcionando.")
            .setCategory(Notification.CATEGORY_EVENT)
            .setPriority(Notification.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build());
    }

    @Override public void onServiceConnected() {
        super.onServiceConnected();
        textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        windowManager = getSystemService(WindowManager.class);
        AccessibilityNodeInfo initialRoot=getRootInActiveWindow();
        if(initialRoot!=null){CharSequence activePackage=initialRoot.getPackageName();tempoAppForeground=activePackage!=null&&getPackageName().contentEquals(activePackage);initialRoot.recycle();}
        tts = new TextToSpeech(this, status -> { if (status == TextToSpeech.SUCCESS && tts != null) tts.setLanguage(new Locale("pt", "BR")); });
        settingsReceiver = new BroadcastReceiver() { @Override public void onReceive(Context context, Intent intent) {
            String action=intent.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(action)||Intent.ACTION_USER_PRESENT.equals(action)) updateFloatingButton();
            else { updateMonitoringForegroundService(); updateFloatingButton(); updateShortcutEarningsState(); }
        } };
        IntentFilter filter = new IntentFilter("br.com.henri.contacorrida.SETTINGS_CHANGED");
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(settingsReceiver, filter, Context.RECEIVER_NOT_EXPORTED); else registerReceiver(settingsReceiver, filter);
        updateFloatingButton();
        getSharedPreferences(DRIVER_PREFS,MODE_PRIVATE).edit().putLong(COPILOT_HEARTBEAT,System.currentTimeMillis()).apply();
        handler.removeCallbacks(monitorHeartbeat);
        handler.postDelayed(monitorHeartbeat,15_000L);
        // Uma atualização do aplicativo pode reconectar este serviço enquanto o
        // aplicativo de motorista já está em primeiro plano, sem gerar um novo
        // evento de janela. Nesse caso, identificamos apenas o pacote em primeiro
        // plano e retomamos a busca do 99.
        handler.postDelayed(() -> {
            AccessibilityNodeInfo active=getRootInActiveWindow();
            if(active==null)return;
            CharSequence activeName=active.getPackageName();
            String foreground=activeName==null?"":activeName.toString();
            active.recycle();
            if(isFinancialApp(foreground)){pauseForBank();return;}
            if(isSupportedDriver(foreground)&&isSelectedDriver(foreground)){
                activeDriverPackage=foreground;
                if(NINETY_NINE_DRIVER.equals(foreground))startPeriodic99Scan();
            }
        },500L);
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null && Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL, "Ofertas detectadas", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Aviso sonoro quando uma possível oferta aparece no Uber Driver ou no 99 Motorista");
            nm.createNotificationChannel(channel);
            NotificationChannel monitorChannel = new NotificationChannel(MONITOR_CHANNEL, "Copiloto ativo", NotificationManager.IMPORTANCE_LOW);
            monitorChannel.setDescription("Indica que o Tempo R$ está mantendo ativo o monitoramento local de ofertas");
            nm.createNotificationChannel(monitorChannel);
        }
        updateMonitoringForegroundService();
    }

    /** Mantém o monitor ativado pelo usuário visível ao Android e à Xiaomi como tarefa ativa. */
    private void updateMonitoringForegroundService(){
        boolean shouldRun=getSharedPreferences("driver",MODE_PRIVATE).getBoolean("copilot_enabled",true);
        if(shouldRun){
            try{
                NotificationManager nm=getSystemService(NotificationManager.class);
                if(nm!=null&&Build.VERSION.SDK_INT>=26&&nm.getNotificationChannel(MONITOR_CHANNEL)==null){
                    NotificationChannel channel=new NotificationChannel(MONITOR_CHANNEL,"Copiloto ativo",NotificationManager.IMPORTANCE_LOW);
                    channel.setDescription("Indica que o Tempo R$ está mantendo ativo o monitoramento local de ofertas");
                    nm.createNotificationChannel(channel);
                }
                Intent openApp=new Intent(this,HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
                PendingIntent pending=PendingIntent.getActivity(this,MONITOR_NOTIFICATION_ID,openApp,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
                Notification.Builder builder=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,MONITOR_CHANNEL):new Notification.Builder(this);
                Notification notification=builder.setSmallIcon(R.drawable.ic_notification_tempo)
                    .setContentTitle("Tempo R$ · Copiloto ativo")
                    .setContentText("Monitorando ofertas localmente no Uber Driver e no 99 Motorista")
                    .setCategory(Notification.CATEGORY_SERVICE).setOngoing(true).setOnlyAlertOnce(true)
                    .setShowWhen(false).setContentIntent(pending).build();
                if(Build.VERSION.SDK_INT>=34)startForeground(MONITOR_NOTIFICATION_ID,notification,ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
                else startForeground(MONITOR_NOTIFICATION_ID,notification);
                monitorForegroundStarted=true;
            }catch(RuntimeException error){
                Log.w("TempoOffer","Não foi possível manter a notificação de monitoramento",error);
            }
        }else if(monitorForegroundStarted){
            if(Build.VERSION.SDK_INT>=24)stopForeground(STOP_FOREGROUND_REMOVE);else stopForeground(true);
            monitorForegroundStarted=false;
        }
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getPackageName() == null) return;
        String packageName = event.getPackageName().toString();
        boolean financialApp = isFinancialApp(packageName);
        if (financialApp) {
            tempoAppForeground = false;
            activeDriverPackage = "";
            stopPeriodic99Scan();
            pauseForBank();
            return;
        }
        if(isSupportedDriver(packageName)&&isSelectedDriver(packageName)){
            String eventText=accessibilityEventText(event);
            if(event.getEventType()==AccessibilityEvent.TYPE_VIEW_CLICKED)recordAcceptedRideFromClick(event,packageName);
            removeCancelledRideIfConfirmed(packageName,eventText);
            markRideCompletedIfConfirmed(packageName,eventText);
        }
        boolean windowChanged=event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
        if(getPackageName().equals(packageName)){
            // As sobreposições de acessibilidade também são atribuídas a este pacote.
            // Elas podem emitir eventos de janela quando a bolha de atalho é tocada;
            // apenas uma janela real de atividade deve ocultar a bolha e remover as sobreposições.
            if(windowChanged&&isTempoActivityWindow(event)){
                tempoAppForeground=true;
                activeDriverPackage="";
                stopPeriodic99Scan();
                removeOfferOverlay();
                removeFloatingButton();
                removeShortcutPanel();
            }
            return;
        }
        if (windowChanged && pausedForBank && !isTransientSystemWindow(packageName)) resumeAfterBank();
        if (windowChanged && !isTransientSystemWindow(packageName)) {
            if(!isSupportedDriver(packageName)&&isSupportedDriver(activeDriverPackage)&&offerOverlay!=null)scheduleClearAfterMiss();
            tempoAppForeground=false;
            if (isSupportedDriver(packageName) && isSelectedDriver(packageName)) activeDriverPackage=packageName;
            else {
                activeDriverPackage="";
                stopPeriodic99Scan();
            }
            updateFloatingButton();
        }
        if (!isSupportedDriver(packageName) || !isSelectedDriver(packageName)) return;
        activeDriverPackage=packageName;
        if (NINETY_NINE_DRIVER.equals(packageName)) startPeriodic99Scan();
        if (UBER_DRIVER.equals(packageName)
                && event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            long now = SystemClock.elapsedRealtime();
            if (now - lastUberTreeReadAt < UBER_TREE_READ_INTERVAL_MS) return;
            lastUberTreeReadAt = now;
        }
        lastDriverEventAt=SystemClock.elapsedRealtime();
        AccessibilityNodeInfo root = getDriverWindowRoot(packageName);
        if(root==null){
            AccessibilityNodeInfo source=event.getSource();
            if(source!=null){
                CharSequence sourcePackage=source.getPackageName();
                if(sourcePackage!=null&&packageName.contentEquals(sourcePackage))root=source;
                else source.recycle();
            }
        }
        if (root == null) {
            // O Uber pode desenhar a solicitação como uma sobreposição do sistema sem
            // foco sobre a tela inicial, e o 99 pode desenhar seu cartão na própria tela.
            // Nos dois casos, a janela ativa pode não ter relação com a oferta; só lemos
            // a tela quando um evento ou janela recente confirma o aplicativo de motorista.
            if (Build.VERSION.SDK_INT >= 30) {
                captureAndReadScreen(packageName, false);
            }
            return;
        }
        StringBuilder visible = new StringBuilder();
        int[] nodeCount = new int[]{0};
        appendVisibleText(root, visible, 0, nodeCount);
        String[] bestCard = new String[]{""};
        // As ofertas do Uber aparecem em uma única janela nativa dedicada; toda a árvore
        // visível é suficiente. Reconstruir cada subárvore aninhada cresce de forma
        // quadrática com o volume de texto e estava bloqueando o serviço em árvores grandes.
        if (!UBER_DRIVER.equals(packageName)) {
            collectBestOfferCard(root, packageName, 0, new int[]{0}, bestCard);
        }
        // O 99 desenha partes da tela com Flutter e Canvas; o total da conta também
        // aparece nessa janela. Se não for possível isolar a área da oferta, deixamos
        // a extração para o reconhecimento de texto para não misturar o total com o trajeto.
        String text = bestCard[0].isEmpty() ? (NINETY_NINE_DRIVER.equals(packageName) ? "" : visible.toString()) : bestCard[0];
        removeCancelledRideIfConfirmed(packageName,text);
        markRideCompletedIfConfirmed(packageName,visible.toString());
        boolean detected = !text.isEmpty() && looksLikeOffer(text,packageName);
        Log.d("TempoOffer", "event pkg=" + packageName + " type=" + event.getEventType()
            + " nodes=" + nodeCount[0] + " chars=" + text.length() + " cardIsolated=" + !bestCard[0].isEmpty() + " detected=" + detected);
        if (detected) {
            cancelClearAfterMiss();
            OfferDetails details = OfferDetails.parse(text, packageName);
            if(details.fare.isEmpty()){
                // O saldo ou um valor de outra parte da tela não é o preço da corrida.
                // Nunca exibimos um alerta ou cartão sem identificar um preço.
                if(NINETY_NINE_DRIVER.equals(packageName))scheduleClearAfterMiss();else removeOfferOverlay();
                if(Build.VERSION.SDK_INT>=30)captureAndReadScreen(packageName,false);
            }else{
                showOffer(details);
                notifyForOffer(packageName);
                if (getSharedPreferences("driver", MODE_PRIVATE).getBoolean("save_screenshot", false)) captureAndReadScreen(packageName, true);
            }
        } else {
            if (NINETY_NINE_DRIVER.equals(packageName)) {
                // O 99 costuma emitir eventos de acessibilidade para a área do cartão
                // sem expor o texto da oferta. Esses eventos parciais não devem ocultar
                // um cartão que já foi confirmado pelo reconhecimento de texto.
                captureAndReadScreen(packageName, false);
                root.recycle();
                return;
            }
            // As telas de motorista emitem árvores parciais por instantes enquanto a
            // oferta anima. Mantemos o cartão compacto durante essas atualizações passageiras.
            scheduleClearAfterMiss();
            // A árvore Flutter do 99 muitas vezes não contém o texto do cartão. Removemos
            // nossa sobreposição antes do reconhecimento para permitir a leitura da captura
            // e evitar que um cartão antigo atrapalhe a busca por uma nova oferta.
            captureAndReadScreen(packageName, false);
        }
        root.recycle();
    }

    private boolean isTempoActivityWindow(AccessibilityEvent event){
        CharSequence className=event.getClassName();
        if(className==null)return false;
        String name=className.toString();
        return name.endsWith(".HomeActivity")||name.endsWith(".MainActivity")
            ||name.endsWith(".SettingsActivity");
    }

    private boolean isFinancialApp(String packageName) {
        Boolean cached = financePackageCache.get(packageName);
        if (cached != null) return cached;
        boolean finance = KNOWN_FINANCE_APPS.contains(packageName);
        if (!finance) {
            try {
                CharSequence appLabel = getPackageManager().getApplicationLabel(
                    getPackageManager().getApplicationInfo(packageName, 0));
                String label = appLabel == null ? "" : appLabel.toString().toLowerCase(Locale.ROOT);
                finance = label.matches(".*(?:banco|bank|finance|finan[cç]as|nubank|nu pagamentos|ita[uú]|bradesco|caixa|santander|\\binter\\b|\\bc6\\b|picpay|mercado pago|pagbank|sicredi|sicoob|btg|neon|\\bnext\\b|original|bmg|banrisul|banestes|\\bbrb\\b|safra|daycoval|\\bbv\\b|\\bxp\\b|sofisa|agibank|will bank|99 ?pay|recarga ?pay|wise|nomad|avenue|pagseguro|stone|cresol|\\bpaypal\\b|google pay|samsung wallet|wallet|carteira|pagamento).*" );
            } catch (Exception ignored) {
                // Pacote não visível ou sem metadados: os aplicativos bancários conhecidos
                // continuam cobertos pela lista explícita acima.
            }
        }
        financePackageCache.put(packageName, finance);
        return finance;
    }

    private boolean isTransientSystemWindow(String packageName) {
        return packageName.startsWith("com.android.systemui")
            || packageName.startsWith("com.miui.systemui")
            || packageName.startsWith("com.android.permissioncontroller");
    }

    private void pauseForBank() {
        if (pausedForBank) return;
        pausedForBank = true;
        stopPeriodic99Scan();
        if (clearAfterMiss != null) { handler.removeCallbacks(clearAfterMiss); clearAfterMiss = null; }
        if (hideOffer != null) { handler.removeCallbacks(hideOffer); hideOffer = null; }
        activeOfferKey = "";
        pendingOfferKey = ""; pendingOfferCount = 0; pendingOfferAt = 0L;
        offerDismissed = false;
        removeOfferOverlay();
        removeFloatingButton();
    }

    private void resumeAfterBank() {
        pausedForBank = false;
        updateFloatingButton();
    }

    private void startPeriodic99Scan() {
        if (periodic99Scheduled) return;
        periodic99Scheduled=true;
        handler.postDelayed(periodic99Scan,250L);
    }

    private void stopPeriodic99Scan() {
        handler.removeCallbacks(periodic99Scan);
        periodic99Scheduled=false;
    }

    private boolean isSupportedDriver(String packageName) {
        return UBER_DRIVER.equals(packageName) || NINETY_NINE_DRIVER.equals(packageName) || TEMPO_REAL_SIMULATOR.equals(packageName);
    }

    private boolean isSelectedDriver(String packageName) {
        SharedPreferences p = getSharedPreferences("driver", MODE_PRIVATE);
        if (!p.getBoolean("copilot_enabled", true)) return false;
        if (UBER_DRIVER.equals(packageName)) return p.getBoolean("monitor_uber", true);
        if (NINETY_NINE_DRIVER.equals(packageName)) return p.getBoolean("monitor_99", true);
        return TEMPO_REAL_SIMULATOR.equals(packageName) && p.getBoolean("monitor_test_app", true);
    }

    static boolean looksLikeOffer(String text,String packageName) {
        String t=text.toLowerCase(Locale.ROOT);
        // A métrica R$/km do cartão não é o preço da corrida. Tratá-la como preço fazia
        // o reconhecimento selecionar uma pequena parte da tela do 99 e não encontrar valor.
        boolean fare=hasRideFareAmount(text);
        if(!fare)return false;
        boolean accept=t.contains("aceitar")||t.contains("accept")||t.contains("escolher");
        boolean route=t.contains("embarque")||t.contains("destino")||t.contains("viagem");
        java.util.regex.Matcher legs=java.util.regex.Pattern.compile("[0-9]{1,2}\\s*min(?:uto|utos)?\\s*\\([^)]{0,24}km\\)").matcher(t);
        int legCount=0; while(legs.find()) legCount++;
        java.util.regex.Matcher distanceLegs=java.util.regex.Pattern.compile("[0-9]{1,2}\\s*min(?:uto|utos)?\\s*[\\(\\[]?\\s*[0-9]+(?:[,.][0-9]+)?\\s*(?:km|m)\\b").matcher(t);
        int distanceLegCount=0; while(distanceLegs.find()) distanceLegCount++;
        boolean twoLegs=legCount>=2||distanceLegCount>=2;
        boolean rating=t.matches("(?s).*(?:nota|avalia[cç][aã]o|★|☆|[0-5][,.][0-9]{2}\\s*\\(\\s*[0-9]{1,6}\\s*\\)|[0-5][,.][0-9]{2}\\s*[•·|]\\s*[0-9]{1,6}\\s*corridas).*");
        boolean cardCue=t.matches("(?s).*(?:priority|priorit[aá]rio|exclusivo|dinheiro|pix|inclu[ií]da para retirada|perfil premium).*");
        boolean uberProduct=UBER_DRIVER.equals(packageName)&&t.matches("(?s).*(?:uberx|comfort|black|exclusivo).*" );
        boolean ninetyNineProduct=NINETY_NINE_DRIVER.equals(packageName)&&t.matches("(?s).*(?:99\\s*pop|99pop|99\\s*moto|99plus|taxi|pop).*");
        boolean simulatorCard=TEMPO_REAL_SIMULATOR.equals(packageName)&&t.contains("simulação")&&t.contains("teste")&&twoLegs&&rating;
        // Alguns cartões mostram apenas o preço, a avaliação e dois trechos do trajeto;
        // o botão e o nome da categoria podem não aparecer ou estar localizados, como "Prioridade".
        boolean strongCard=twoLegs&&(rating||cardCue);
        // O cartão Recursos do 99 identifica a lista como Solicitações e pode mostrar
        // apenas um dos trechos do trajeto por vez à acessibilidade ou ao reconhecimento.
        // Por isso, o cartão precisa de sinais próprios de preço por distância e passageiro.
        boolean perKm=t.matches("(?s).*(?:r\\s*\\$\\s*/\\s*km|r\\s*\\$\\s*[0-9]+(?:[,.][0-9]+)?\\s*/\\s*km).*");
        // No 99, exigimos o trecho até a coleta e o trecho da corrida. Um trecho só
        // gerava cálculos incorretos de R$/km e R$/hora e podia corresponder a telas
        // sem oferta que apenas continham um valor e uma distância.
        boolean ninetyNineOffer=NINETY_NINE_DRIVER.equals(packageName)&&distanceLegCount>=2
            &&(accept||rating||ninetyNineProduct)&&(perKm||rating||ninetyNineProduct);
        return (route&&(accept||uberProduct||cardCue||strongCard))||ninetyNineOffer||simulatorCard;
    }

    private static boolean hasRideFareAmount(String text) {
        java.util.regex.Matcher matcher=java.util.regex.Pattern.compile("(?i)r\\s*\\$\\s*(?:[0-9]{1,3}(?:\\.[0-9]{3})*[,.][0-9]{2}|[0-9]+(?:[,.][0-9]{2})?)").matcher(text);
        while(matcher.find()){
            int lineEnd=text.indexOf('\n',matcher.end());if(lineEnd<0)lineEnd=text.length();
            String after=text.substring(matcher.end(),lineEnd).trim().toLowerCase(Locale.ROOT);
            if(after.matches("^/\\s*(?:km|h|hr|hora).*"))continue;
            return true;
        }
        return false;
    }

    /** Reúne subárvores individuais de acessibilidade para analisar separadamente os vários
     * cartões da lista do 99, sem misturar preços e trechos do trajeto. */
    private String collectBestOfferCard(AccessibilityNodeInfo node,String packageName,int depth,int[] count,String[] best) {
        if(node==null||depth>MAX_ACCESSIBILITY_DEPTH||count[0]++>=MAX_ACCESSIBILITY_NODES)return "";
        StringBuilder subtree=new StringBuilder();
        CharSequence value=node.getText();if(value!=null)subtree.append(value).append('\n');
        CharSequence description=node.getContentDescription();if(description!=null&&(value==null||!description.toString().trim().contentEquals(value.toString().trim())))subtree.append(description).append('\n');
        for(int i=0;i<node.getChildCount()&&count[0]<MAX_ACCESSIBILITY_NODES;i++){
            AccessibilityNodeInfo child=node.getChild(i);
            if(child!=null){subtree.append(collectBestOfferCard(child,packageName,depth+1,count,best));child.recycle();}
        }
        String candidate=subtree.toString();
        if(!candidate.isEmpty()&&candidate.length()<(best[0].isEmpty()?Integer.MAX_VALUE:best[0].length())&&looksLikeOffer(candidate,packageName))best[0]=candidate;
        return candidate;
    }

    private void captureAndReadScreen(String packageName, boolean knownOffer) {
        if (pausedForBank) return;
        if (Build.VERSION.SDK_INT < 30 || textRecognizer == null) return;
        if(!isDriverSurfaceForeground(packageName))return;
        long now = SystemClock.elapsedRealtime();
        if (now - lastScreenshotAt < SCREENSHOT_INTERVAL_MS || !screenshotInFlight.compareAndSet(false, true)) return;
        lastScreenshotAt = now;
        // Mantemos o cartão flutuante na tela durante a captura. Ocultá-lo e restaurá-lo
        // em cada leitura fazia o cartão piscar enquanto verificávamos a tela do 99.
        // Os blocos do cartão são excluídos depois para que o texto não pareça uma oferta.
        Rect overlayBounds=null;
        View visibleOverlay=offerOverlay;
        if(visibleOverlay!=null&&visibleOverlay.isShown()){
            int[] location=new int[2];
            visibleOverlay.getLocationOnScreen(location);
            overlayBounds=new Rect(location[0],location[1],location[0]+visibleOverlay.getWidth(),location[1]+visibleOverlay.getHeight());
        }
        final Rect excludedOverlayBounds=overlayBounds;
        takeScreenshot(Display.DEFAULT_DISPLAY, getMainExecutor(), new TakeScreenshotCallback() {
            @Override public void onSuccess(ScreenshotResult result) {
                if (pausedForBank) {
                    result.getHardwareBuffer().close();
                    screenshotInFlight.set(false);
                    return;
                }
                Bitmap bitmap = null;
                HardwareBuffer hardwareBuffer = result.getHardwareBuffer();
                try {
                    Bitmap hardwareBitmap = Bitmap.wrapHardwareBuffer(hardwareBuffer, result.getColorSpace());
                    if (hardwareBitmap != null) bitmap = hardwareBitmap.copy(Bitmap.Config.ARGB_8888, false);
                } catch (Exception ignored) {
                    // A captura e o reconhecimento são aproximados; nunca bloqueamos o aplicativo de motorista.
                } finally {
                    hardwareBuffer.close();
                }
                if (bitmap == null) {
                    screenshotInFlight.set(false);
                    return;
                }
                Bitmap imageBitmap = bitmap;
                if(!isDriverSurfaceForeground(packageName)){
                    imageBitmap.recycle();screenshotInFlight.set(false);return;
                }
                if (knownOffer) {
                    if (getSharedPreferences("driver", MODE_PRIVATE).getBoolean("save_screenshot", false)) saveOfferImage(imageBitmap);
                    imageBitmap.recycle(); screenshotInFlight.set(false); return;
                }
                textRecognizer.process(InputImage.fromBitmap(imageBitmap, 0))
                    .addOnSuccessListener(resultText -> {
                        if (pausedForBank||!isDriverSurfaceForeground(packageName)) return;
                        String recognized=resultText.getText();
                        removeCancelledRideIfConfirmed(packageName,recognized);
                        markRideCompletedIfConfirmed(packageName,recognized);
                        String ocrCard=bestOfferBlock(resultText,packageName,excludedOverlayBounds);
                        // Nunca analisamos a tela inteira do 99 como alternativa: ela
                        // inclui o saldo da carteira e valores da conta fora do cartão.
                        // Nunca interpretamos esses valores externos como preço da oferta.
                        String parseText=ocrCard.isEmpty()?(NINETY_NINE_DRIVER.equals(packageName)?"":recognized):ocrCard;
                        boolean detected=!parseText.isEmpty()&&looksLikeOffer(parseText,packageName);
                        OfferDetails details=detected?OfferDetails.parse(parseText,packageName):null;
                        boolean validFare=details!=null&&!details.fare.isEmpty();
                        Log.d("TempoOffer", "ocr pkg=" + packageName + " chars=" + recognized.length() + " cardChars=" + ocrCard.length() + " detected=" + detected + " validFare=" + validFare);
                        if (validFare) {
                            cancelClearAfterMiss();
                            showOffer(details);
                            notifyForOffer(packageName);
                            if(getSharedPreferences("driver",MODE_PRIVATE).getBoolean("save_screenshot",false))saveOfferImage(imageBitmap);
                        } else if (NINETY_NINE_DRIVER.equals(packageName) && !detected) {
                            // Uma falha momentânea no reconhecimento recebe o intervalo
                            // de tolerância configurado, mas falhas repetidas não devem
                            // reiniciar esse período para sempre depois que a oferta sumir.
                            scheduleClearAfterMiss();
                        } else if(detected) {
                            Log.d("TempoOffer", "card candidate ignored: fare not isolated from other screen values");
                            if(NINETY_NINE_DRIVER.equals(packageName))scheduleClearAfterMiss();
                        }
                    }).addOnCompleteListener(task -> {
                        imageBitmap.recycle();
                        screenshotInFlight.set(false);
                    });
            }

            @Override public void onFailure(int errorCode) {
                screenshotInFlight.set(false);
            }
        });
    }

    /** Encontra a janela do aplicativo de motorista, incluindo sobreposições sem foco. */
    private AccessibilityNodeInfo getDriverWindowRoot(String expectedPackage){
        try{
            List<AccessibilityWindowInfo> windows=getWindows();
            if(windows!=null)for(AccessibilityWindowInfo window:windows){
                if(window==null)continue;
                AccessibilityNodeInfo candidate=null;
                try{
                    candidate=window.getRoot();
                    CharSequence pkg=candidate==null?null:candidate.getPackageName();
                    if(pkg!=null&&expectedPackage.contentEquals(pkg)){
                        AccessibilityNodeInfo matched=candidate;
                        candidate=null;
                        return matched;
                    }
                }catch(RuntimeException ignored){
                    // Uma janela temporária pode desaparecer enquanto a árvore é lida.
                }finally{
                    if(candidate!=null)candidate.recycle();
                    window.recycle();
                }
            }
        }catch(RuntimeException ignored){
            // Continua pelas alternativas da janela raiz ativa e da origem do evento.
        }
        AccessibilityNodeInfo active=getRootInActiveWindow();
        if(active==null)return null;
        CharSequence pkg=active.getPackageName();
        if(pkg!=null&&expectedPackage.contentEquals(pkg))return active;
        active.recycle();
        return null;
    }

    /** A solicitação pode ser uma sobreposição do aplicativo de motorista enquanto a tela inicial mantém o foco. */
    private boolean isDriverSurfaceForeground(String expectedPackage){
        if(pausedForBank||!expectedPackage.equals(activeDriverPackage)||!isSelectedDriver(expectedPackage))return false;
        AccessibilityNodeInfo driverRoot=getDriverWindowRoot(expectedPackage);
        if(driverRoot!=null){driverRoot.recycle();return true;}
        AccessibilityNodeInfo active=getRootInActiveWindow();
        if(active!=null){
            CharSequence activePackage=active.getPackageName();
            if(activePackage!=null&&isFinancialApp(activePackage.toString())){active.recycle();return false;}
            if(activePackage!=null&&expectedPackage.contentEquals(activePackage)){active.recycle();return true;}
            active.recycle();
        }
        // Mantém uma tolerância breve para sobreposições sem foco na tela inicial.
        return SystemClock.elapsedRealtime()-lastDriverEventAt<=2_000L;
    }

    private void cancelClearAfterMiss(){
        if(clearAfterMiss!=null){handler.removeCallbacks(clearAfterMiss);clearAfterMiss=null;}
        consecutive99OcrMisses=0;
    }

    private void scheduleClearAfterMiss(){
        if(clearAfterMiss!=null)return;
        boolean is99=NINETY_NINE_DRIVER.equals(activeDriverPackage);
        if(is99&&++consecutive99OcrMisses<3){
            clearAfterMiss=()->{clearAfterMiss=null;scheduleClearAfterMiss();};
            handler.postDelayed(clearAfterMiss,950L);
            return;
        }
        clearAfterMiss=()->{
            clearAfterMiss=null;
            consecutive99OcrMisses=0;
            activeOfferKey="";
            pendingOfferKey="";pendingOfferCount=0;pendingOfferAt=0L;
            pendingRideOffer=null;pendingRideGrade=null;pendingRideSaved=false;
            offerDismissed=false;
            removeOfferOverlay();
        };
        handler.postDelayed(clearAfterMiss,1_000L);
    }

    /** Registra a corrida somente quando o motorista ativa a ação de aceitar ou selecionar a oferta. */
    private void recordAcceptedRideFromClick(AccessibilityEvent event,String packageName){
        if(pendingRideOffer==null||pendingRideGrade==null||pendingRideSaved||!packageName.equals(pendingRideOffer.packageName))return;
        StringBuilder clicked=new StringBuilder();
        try{for(CharSequence part:event.getText())if(part!=null)clicked.append(part).append(' ');}catch(RuntimeException ignored){}
        AccessibilityNodeInfo node=event.getSource();
        try{
            for(int depth=0;node!=null&&depth<4;depth++){
                CharSequence text=node.getText(),description=node.getContentDescription();
                if(text!=null)clicked.append(text).append(' ');
                if(description!=null)clicked.append(description).append(' ');
                AccessibilityNodeInfo parent=node.getParent();node.recycle();node=parent;
            }
        }catch(RuntimeException ignored){}finally{if(node!=null)node.recycle();}
        String action=clicked.toString().toLowerCase(Locale.ROOT);
        boolean acceptedAction=action.matches("(?s).*\\b(?:aceitar|accept|escolher)\\b.*");
        if(!acceptedAction)return;
        saveRideHistory(pendingRideOffer,pendingRideGrade);
        pendingRideSaved=true;
        Log.i("TempoOffer","Accepted ride recorded from driver accept/select action: "+packageName);
    }

    private String accessibilityEventText(AccessibilityEvent event){
        StringBuilder text=new StringBuilder();
        try{for(CharSequence part:event.getText())if(part!=null)text.append(part).append(' ');}catch(RuntimeException ignored){}
        AccessibilityNodeInfo node=event.getSource();
        try{for(int depth=0;node!=null&&depth<4;depth++){CharSequence value=node.getText(),description=node.getContentDescription();if(value!=null)text.append(value).append(' ');if(description!=null)text.append(description).append(' ');AccessibilityNodeInfo parent=node.getParent();node.recycle();node=parent;}}
        catch(RuntimeException ignored){}finally{if(node!=null)node.recycle();}
        return text.toString();
    }

    private void removeCancelledRideIfConfirmed(String packageName,String text){
        if(!UBER_DRIVER.equals(packageName)&&!NINETY_NINE_DRIVER.equals(packageName))return;
        if(text==null||text.isEmpty())return;
        String normalized=Normalizer.normalize(text.toLowerCase(Locale.ROOT),Normalizer.Form.NFD).replaceAll("\\p{M}+","");
        boolean confirmed=normalized.matches("(?s).*(?:(?:corrida|viagem|solicitacao)\\s+(?:foi\\s+)?cancelad[ao]s?|(?:passageiro|motorista)\\s+cancelou(?:\\s+a)?\\s+(?:corrida|viagem)|cancelad[ao]\\s+(?:pelo|pela)\\s+(?:passageiro|motorista)|cancelamento\\s+(?:concluido|confirmado)).*");
        if(!confirmed)return;
        long now=System.currentTimeMillis();
        if(packageName.equals(lastCancellationRemovalPackage)&&now-lastCancellationRemovalAt<120_000L)return;
        String app=NINETY_NINE_DRIVER.equals(packageName)?"99 Motorista":"Uber Driver";
        SharedPreferences prefs=getSharedPreferences(DRIVER_PREFS,MODE_PRIVATE);JSONArray history;
        try{history=new JSONArray(prefs.getString("ride_history_v1","[]"));}catch(Exception e){return;}
        int removeIndex=-1;long newest=0L;long cutoff=now-6L*60L*60L*1000L;
        for(int i=0;i<history.length();i++){JSONObject item=history.optJSONObject(i);if(item==null||!item.optBoolean("accepted",false)||item.optBoolean("completed",false)||!sameDriverApp(packageName,item.optString("app","")))continue;long acceptedAt=item.optLong("acceptedAt",item.optLong("timestamp",0L));if(acceptedAt>=cutoff&&acceptedAt>newest){newest=acceptedAt;removeIndex=i;}}
        if(removeIndex<0)return;
        history.remove(removeIndex);prefs.edit().putString("ride_history_v1",history.toString()).apply();
        lastCancellationRemovalAt=now;lastCancellationRemovalPackage=packageName;
        Log.i("TempoOffer","Removed cancelled accepted ride from history: "+packageName);
    }

    /** Conta o ganho apenas quando o Uber ou o 99 exibe claramente uma corrida concluída. */
    private void markRideCompletedIfConfirmed(String packageName,String text){
        if(!UBER_DRIVER.equals(packageName)&&!NINETY_NINE_DRIVER.equals(packageName))return;
        if(text==null||text.isEmpty())return;
        String normalized=Normalizer.normalize(text.toLowerCase(Locale.ROOT),Normalizer.Form.NFD).replaceAll("\\p{M}+","");
        boolean completed=normalized.matches("(?s).*(?:(?:corrida|viagem|solicitacao)\\s+(?:foi\\s+)?(?:concluida|finalizada|encerrada|completada|terminada)|(?:avalie|avaliar|classificar).{0,35}(?:passageiro|viagem|corrida)|(?:passageiro|viagem|corrida).{0,35}(?:avalie|avaliar|classificar)).*");
        String finalFare=completedFareFromText(text);
        boolean completedSummary=!finalFare.isEmpty()&&FINAL_FARE_LABEL.matcher(normalized).find();
        completed=completed||completedSummary;
        if(!completed)return;
        String app=NINETY_NINE_DRIVER.equals(packageName)?"99 Motorista":"Uber Driver";
        SharedPreferences prefs=getSharedPreferences(DRIVER_PREFS,MODE_PRIVATE);JSONArray history;
        try{history=new JSONArray(prefs.getString("ride_history_v1","[]"));}catch(Exception e){return;}
        long now=System.currentTimeMillis(),cutoff=now-12L*60L*60L*1000L,lateFareCutoff=now-30L*60L*1000L;int selected=-1;long latest=0L;
        for(int i=0;i<history.length();i++){
            JSONObject item=history.optJSONObject(i);if(item==null||!item.optBoolean("accepted",false)||!sameDriverApp(packageName,item.optString("app","")))continue;
            long acceptedAt=item.optLong("acceptedAt",item.optLong("timestamp",0L));
            boolean completedBefore=item.optBoolean("completed",false);
            if(completedBefore){long completedAt=item.optLong("completedAt",0L);if(!finalFare.isEmpty()&&item.optString("completedFare","").isEmpty()&&completedAt>=lateFareCutoff&&completedAt<=now){if(completedAt>latest){latest=completedAt;selected=i;}}continue;}
            if(acceptedAt>=cutoff&&acceptedAt>latest){latest=acceptedAt;selected=i;}
        }
        if(selected<0)return;
        JSONObject item=history.optJSONObject(selected);if(item==null)return;
        try{boolean wasCompleted=item.optBoolean("completed",false);item.put("completed",true);if(!wasCompleted)item.put("completedAt",now);if(!finalFare.isEmpty()){item.put("completedFare",finalFare);item.put("fareSource","completed_summary");}else if(!wasCompleted){item.put("fareSource","final_fare_not_read");item.remove("completedFare");}prefs.edit().putString("ride_history_v1",history.toString()).apply();Log.i("TempoOffer",(finalFare.isEmpty()?"Completed ride marked; final fare not readable":"Completed ride and final fare recorded")+": "+app);}catch(Exception e){Log.w("TempoOffer","Could not mark completed ride",e);}
    }

    private boolean sameDriverApp(String packageName,String savedApp){
        String name=savedApp==null?"":savedApp.trim().toLowerCase(Locale.ROOT);
        if(NINETY_NINE_DRIVER.equals(packageName))return name.startsWith("99");
        if(UBER_DRIVER.equals(packageName))return name.contains("uber");
        return false;
    }

    private String completedFareFromText(String text){
        String normalized=Normalizer.normalize(text.toLowerCase(Locale.ROOT),Normalizer.Form.NFD).replaceAll("\\p{M}+","");
        String[] lines=normalized.split("\\R");
        for(int i=0;i<lines.length;i++){
            if(!FINAL_FARE_LABEL.matcher(lines[i]).find())continue;
            // O reconhecimento costuma colocar “Você ganhou” em uma linha e o valor
            // monetário na seguinte; por isso, verificamos apenas o trecho ao redor.
            StringBuilder context=new StringBuilder();
            for(int j=Math.max(0,i-1);j<=Math.min(lines.length-1,i+2);j++)context.append(' ').append(lines[j]);
            Matcher amountMatcher=CURRENCY_AMOUNT.matcher(context);
            if(amountMatcher.find()){
                String parsed=parseFinalFareAmount(amountMatcher.group(1));
                if(!parsed.isEmpty())return parsed;
            }
        }
        return "";
    }

    private String parseFinalFareAmount(String raw){
        try{
            String value=raw.replaceAll("[^0-9.,]","");int comma=value.lastIndexOf(','),dot=value.lastIndexOf('.');
            if(comma>=0&&dot>=0){char decimal=comma>dot?',':'.';char grouping=decimal==','?'.':',';value=value.replace(String.valueOf(grouping),"");if(decimal==',')value=value.replace(',','.');}
            else if(comma>=0){int digits=value.length()-comma-1;if(digits==1||digits==2)value=value.replace(',','.');else value=value.replace(",","");}
            else if(dot>=0){int digits=value.length()-dot-1;if(digits==1||digits==2){/* decimal point already normalized */}else value=value.replace(".","");}
            double amount=Double.parseDouble(value);return amount>0&&amount<10000?String.format(Locale.ROOT,"%.2f",amount).replace('.',','):"";
        }catch(Exception ignored){return "";}
    }

    /** Examina trechos maiores e contínuos porque o 99 divide um cartão em vários blocos. */
    private String bestOfferBlock(com.google.mlkit.vision.text.Text recognized,String packageName,Rect excludedBounds) {
        java.util.List<com.google.mlkit.vision.text.Text.TextBlock> blocks=recognized.getTextBlocks();
        String best="";
        int bestScore=-1;
        for(int start=0;start<blocks.size();start++){
            Rect startBounds=blocks.get(start).getBoundingBox();
            if(excludedBounds!=null&&startBounds!=null&&Rect.intersects(excludedBounds,startBounds))continue;
            StringBuilder window=new StringBuilder();
            for(int end=start;end<blocks.size()&&end<start+30;end++){
                Rect blockBounds=blocks.get(end).getBoundingBox();
                if(excludedBounds!=null&&blockBounds!=null&&Rect.intersects(excludedBounds,blockBounds))continue;
                if(window.length()>0)window.append('\n');window.append(blocks.get(end).getText());
                String candidate=window.toString();
                if(!looksLikeOffer(candidate,packageName))continue;
                // Preferimos um bloco contínuo da oferta que inclua a avaliação do
                // passageiro e os dois trechos do trajeto. O menor trecho correspondente
                // muitas vezes parava no preço e no trajeto, deixando de fora a linha
                // com estrela e avaliação exibida em outra parte do mesmo cartão.
                OfferDetails details=OfferDetails.parse(candidate,packageName);
                int score=0;
                if(!details.fare.isEmpty())score+=4;
                if(!details.totalDistance.isEmpty())score+=2;
                if(!details.totalTime.isEmpty())score+=2;
                if(!details.rating.isEmpty())score+=8;
                if(!details.tripCount.isEmpty())score+=2;
                if(!details.pickup.minutes.isEmpty())score+=1;
                if(!details.ride.minutes.isEmpty())score+=1;
                if(!details.product.isEmpty())score+=1;
                if(score>bestScore||(score==bestScore&&(best.isEmpty()||candidate.length()<best.length()))){best=candidate;bestScore=score;}
            }
        }
        return best;
    }

    private void showOffer(OfferDetails d) {
        if(windowManager==null||d==null)return;
        SharedPreferences prefs=getSharedPreferences("driver",MODE_PRIVATE);
        if(!prefs.getBoolean("earnings_enabled",false)){removeOfferOverlay();return;}
        long now=SystemClock.elapsedRealtime();
        String candidateKey=d.offerBaseKey;
        if(candidateKey.isEmpty())return;
        if(!candidateKey.equals(pendingOfferKey)||now-pendingOfferAt>6_000L){pendingOfferKey=candidateKey;pendingOfferCount=1;}
        else pendingOfferCount++;
        pendingOfferAt=now;
        if(pendingRideOffer==null||!candidateKey.equals(pendingRideOffer.offerBaseKey))pendingRideSaved=false;
        pendingRideOffer=d;
        pendingRideGrade=classifyOffer(d,prefs);
        // Este método só é chamado depois que o detector encontra um preço e confirma
        // os sinais e o formato do cartão daquele aplicativo. Mostramos a primeira leitura
        // validada imediatamente; esperar por outra leitura completa acrescentava vários
        // segundos a cada oferta desenhada pelo 99.
        if(d.offerBaseKey.equals(activeOfferKey)&&offerDismissed)return;
        if(d.offerBaseKey.equals(activeOfferKey)&&offerOverlay!=null)return;
        if(!d.offerBaseKey.isEmpty()&&!d.offerBaseKey.equals(activeOfferKey)){activeOfferKey=d.offerBaseKey;offerDismissed=false;}
        if(offerOverlay==null){
            FrameLayout shell=new FrameLayout(this);shell.setPadding(dp(2),dp(2),dp(2),dp(2));shell.setClickable(true);shell.setOnClickListener(v->{offerDismissed=true;removeOfferOverlay();});
            GradientDrawable border=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{Color.rgb(82,245,239),Color.rgb(174,80,255),Color.rgb(255,55,196)});border.setCornerRadius(dp(20));shell.setBackground(border);
            LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(12),dp(7),dp(12),dp(9));card.setBackground(round(Color.rgb(10,15,34),16));shell.addView(card,new FrameLayout.LayoutParams(-1,-2));
            LinearLayout head=new LinearLayout(this);head.setGravity(Gravity.CENTER_VERTICAL);
            TextView title=label("TEMPO R$ · NOVA CORRIDA",11,Color.rgb(82,245,239),true);head.addView(title,new LinearLayout.LayoutParams(0,-2,1));
            card.addView(head);
            View divider=new View(this);divider.setBackgroundColor(Color.rgb(50,59,93));LinearLayout.LayoutParams dl=new LinearLayout.LayoutParams(-1,dp(1));dl.topMargin=dp(2);dl.bottomMargin=dp(4);card.addView(divider,dl);
            LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);card.addView(body,new LinearLayout.LayoutParams(-1,-2));shell.setTag(body);offerOverlay=shell;
            offerParams=new WindowManager.LayoutParams(-1,-2,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,android.graphics.PixelFormat.TRANSLUCENT);offerParams.gravity=Gravity.TOP|Gravity.CENTER_HORIZONTAL;offerParams.width=Math.min(getResources().getDisplayMetrics().widthPixels-dp(28),dp(352));offerParams.y=dp(64);
            windowManager.addView(offerOverlay,offerParams);
        }
        OfferGrade grade=pendingRideGrade;
        offerGradeColor=grade.color;
        GradientDrawable border=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{grade.color,grade.color});border.setCornerRadius(dp(20));border.setStroke(dp(2),grade.color);offerOverlay.setBackground(border);
        LinearLayout body=(LinearLayout)offerOverlay.getTag();body.removeAllViews();
        TextView verdict=label(grade.label,10,grade.color,true);verdict.setLetterSpacing(.08f);body.addView(verdict);
        String offerLabel=d.product;
        if(offerLabel.matches("(?i).*(?:dinheiro|pix|cart[aã]o).*"))offerLabel=offerLabel.replaceFirst("(?i)^(dinheiro|pix|cart[aã]o)","Pagamento: $1");
        addLine(body,d.app+(offerLabel.isEmpty()?"":"  ·  "+offerLabel),11,Color.rgb(255,55,196),true);
        LinearLayout metrics=new LinearLayout(this);metrics.setGravity(Gravity.CENTER_VERTICAL);
        metric(metrics,"R$/km",d.perKm);metric(metrics,"R$/hora",d.perHour);metric(metrics,"NOTA",d.rating);body.addView(metrics);
        String sub=(d.totalTime.isEmpty()?"":"◷ "+d.totalTime+" min")+(d.totalDistance.isEmpty()?"":"   ·   "+d.totalDistance+" km");if(!sub.isEmpty())addLine(body,sub,13,Color.rgb(213,220,242),true);
        if(!d.bonus.isEmpty())addLine(body,d.bonus,11,Color.rgb(255,186,88),true);
        offerOverlay.setAlpha(Math.max(35,Math.min(100,prefs.getInt("result_opacity",90)))/100f);
        if(hideOffer!=null){handler.removeCallbacks(hideOffer);hideOffer=null;}
    }

    private void saveRideHistory(OfferDetails d, OfferGrade grade) {
        if (d == null || d.fare == null || d.fare.isEmpty()) return;
        SharedPreferences prefs=getSharedPreferences("driver",MODE_PRIVATE);
        JSONArray old;
        try { old=new JSONArray(prefs.getString("ride_history_v1","[]")); }
        catch(Exception ignored) { old=new JSONArray(); }
        long now=System.currentTimeMillis();
        String fingerprint=d.app+"|"+d.fare+"|"+d.totalDistance+"|"+d.totalTime+"|"+d.pickup.address+"|"+d.ride.address;
        JSONObject record=null;
        int recordIndex=-1;
        for(int i=old.length()-1;i>=0;i--){
            JSONObject item=old.optJSONObject(i);
            if(item==null)continue;
            if(item.optBoolean("accepted",false)&&fingerprint.equals(item.optString("fingerprint"))&&now-item.optLong("timestamp")<90_000L){record=item;recordIndex=i;break;}
        }
        if(record==null){record=new JSONObject();recordIndex=old.length();}
        try {
            record.put("fingerprint",fingerprint);record.put("timestamp",now);
            record.put("accepted",true);record.put("acceptedAt",now);
            record.put("app",d.app);record.put("product",d.product);record.put("fare",d.fare);record.put("offerFare",d.fare);
            record.put("perKm",d.perKm);record.put("perHour",d.perHour);record.put("rating",d.rating);
            record.put("tripCount",d.tripCount);record.put("distance",d.totalDistance);record.put("minutes",d.totalTime);
            record.put("pickupMinutes",d.pickup.minutes);record.put("pickupKm",d.pickup.kilometres);record.put("pickupAddress",d.pickup.address);
            record.put("rideMinutes",d.ride.minutes);record.put("rideKm",d.ride.kilometres);record.put("rideAddress",d.ride.address);
            record.put("grade",grade.label);record.put("gradeColor",grade.color);
            if(recordIndex==old.length())old.put(record);else old.put(recordIndex,record);
            while(old.length()>500)old.remove(0);
            prefs.edit().putString("ride_history_v1",old.toString()).apply();
        } catch(Exception e) { Log.w("TempoOffer","Could not save local offer history",e); }
    }
    private static final class OfferGrade {
        final String label; final int color;
        OfferGrade(String label,int color){this.label=label;this.color=color;}
    }
    private OfferGrade classifyOffer(OfferDetails d,SharedPreferences prefs){
        double km=parseMetric(d.perKm),hour=parseMetric(d.perHour),rating=parseMetric(d.rating);
        // Classificamos as mesmas métricas brutas exibidas no cartão da oferta. Subtrair
        // aqui o custo opcional do veículo fazia uma oferta aparentemente boa ficar vermelha.
        int kmState=gradeMetric(km,prefs.getFloat("threshold_km_low",1.10f),parseThreshold(prefs,"goal_km",2.00));
        int hourState=gradeMetric(hour,prefs.getFloat("threshold_hour_low",41f),parseThreshold(prefs,"goal_hour",60));
        int ratingState=gradeMetric(rating,prefs.getFloat("threshold_rating_low",4.70f),prefs.getFloat("threshold_rating_high",4.90f));
        // -1 significa que uma métrica de origem não estava legível. Ofertas incompletas
        // ficam amarelas; um valor legível abaixo do limite vermelho prevalece. Os exemplos
        // de histórico do GigU mostram uma corrida verde com duas métricas verdes e uma
        // amarela; qualquer métrica abaixo do limite vermelho deixa a corrida vermelha.
        boolean incomplete=kmState<0||hourState<0||ratingState<0;
        int redCount=(kmState==0?1:0)+(hourState==0?1:0)+(ratingState==0?1:0);
        int greenCount=(kmState==2?1:0)+(hourState==2?1:0)+(ratingState==2?1:0);
        if(redCount>0)return new OfferGrade("CORRIDA RUIM · ABAIXO DO LIMITE",Color.rgb(255,56,89));
        if(!incomplete&&greenCount>=2)return new OfferGrade("CORRIDA BOA · NAS SUAS METAS",Color.rgb(40,255,125));
        return new OfferGrade("CORRIDA MÉDIA · CONFIRA",Color.rgb(255,238,35));
    }
    private int gradeMetric(double value,double redBoundary,double greenBoundary){
        if(value<0)return -1;
        if(value<redBoundary)return 0;
        if(value<greenBoundary)return 1;
        return 2;
    }
    private double parseThreshold(SharedPreferences prefs,String key,double fallback){try{return Double.parseDouble(prefs.getString(key,Double.toString(fallback)).trim().replace(",","."));}catch(Exception e){return fallback;}}
    private double parseMetric(String value){try{if(value==null||value.trim().isEmpty())return -1;String n=value.trim().replace("R$","").replace(" ","");if(n.contains(","))n=n.replace(".","").replace(",",".");return Double.parseDouble(n);}catch(Exception e){return -1;}}
    private void addLeg(LinearLayout body,String title,OfferDetails.Leg leg,int color){if(leg==null||leg.minutes.isEmpty())return;String line=title+"  ·  "+leg.minutes+" min ("+leg.kilometres+" km)"+(leg.address.isEmpty()?"":"\n"+leg.address);addLine(body,line,14,color,true);}
    private void metric(LinearLayout row,String title,String value){LinearLayout col=new LinearLayout(this);col.setOrientation(LinearLayout.VERTICAL);col.setPadding(dp(3),dp(2),dp(3),dp(2));col.addView(label(title,9,Color.rgb(169,178,205),false));int color=offerGradeColor;col.addView(label(value.isEmpty()?"—":(title.equals("NOTA")?value:"R$ "+value),16,color,true));row.addView(col,new LinearLayout.LayoutParams(0,-2,1));}
    private void addLine(LinearLayout box,String s,int size,int color,boolean bold){TextView t=label(s,size,color,bold);t.setPadding(0,dp(2),0,dp(2));box.addView(t,new LinearLayout.LayoutParams(-1,-2));}
    private TextView label(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextColor(color);t.setTextSize(size);if(bold)t.setTypeface(null,android.graphics.Typeface.BOLD);return t;}
    private GradientDrawable round(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private void removeOfferOverlay(){if(hideOffer!=null){handler.removeCallbacks(hideOffer);hideOffer=null;}if(offerOverlay!=null){try{windowManager.removeView(offerOverlay);}catch(Exception ignored){}offerOverlay=null;offerParams=null;}}

    private boolean notifyForOffer(String packageName) {
        long now = SystemClock.elapsedRealtime();
        long cooldown = getSharedPreferences("driver", MODE_PRIVATE).getInt("alert_cooldown", 20) * 1000L;
        if (now - lastAlertAt >= cooldown) {
            lastAlertAt = now;
            SharedPreferences p = getSharedPreferences("driver", MODE_PRIVATE);
            if (p.getBoolean("notifications_enabled", true)) postOfferNotification(packageName);
            if (p.getBoolean("voice_enabled", false) && tts != null) {
                String app = UBER_DRIVER.equals(packageName) ? "Uber" : NINETY_NINE_DRIVER.equals(packageName) ? "99 Motorista" : "Tempo Real (teste)";
                tts.speak("Possível nova oferta no " + app, TextToSpeech.QUEUE_FLUSH, null, "offer-alert");
            }
            return true;
        }
        return false;
    }

    private void appendVisibleText(AccessibilityNodeInfo node, StringBuilder out, int depth, int[] count) {
        if (node == null || depth > MAX_ACCESSIBILITY_DEPTH || count[0]++ >= MAX_ACCESSIBILITY_NODES) return;
        CharSequence text = node.getText();
        if (text != null) out.append(text).append('\n');
        CharSequence description = node.getContentDescription();
        if (description != null && (text == null || !description.toString().trim().contentEquals(text.toString().trim()))) out.append(description).append('\n');
        for (int i = 0; i < node.getChildCount() && count[0] < MAX_ACCESSIBILITY_NODES; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                appendVisibleText(child, out, depth + 1, count);
                child.recycle();
            }
        }
    }

    private void postOfferNotification(String packageName) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm == null || (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != android.content.pm.PackageManager.PERMISSION_GRANTED)) return;
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        String app = UBER_DRIVER.equals(packageName) ? "Uber Driver" : NINETY_NINE_DRIVER.equals(packageName) ? "99 Motorista" : "Tempo Real (teste)";
        Notification notification = builder
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Possível oferta · " + app)
            .setContentText("Confira valor, coleta e destino no aplicativo.")
            .setStyle(new Notification.BigTextStyle().bigText("O Tempo R$ detectou uma possível oferta no " + app + ". Confira os dados; o aviso não aceita nem recusa a corrida."))
            .setCategory(Notification.CATEGORY_EVENT)
            .setPriority(Notification.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build();
        nm.notify(4101, notification);
    }

    private void saveOfferImage(Bitmap bitmap) {
        if (Build.VERSION.SDK_INT < 29 || bitmap == null) return;
        Uri uri = null;
        try {
            String name = "Oferta_" + new java.text.SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new java.util.Date()) + ".png";
            ContentValues values = new ContentValues(); values.put(MediaStore.Images.Media.DISPLAY_NAME, name); values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Tempo R$"); values.put(MediaStore.Images.Media.IS_PENDING, 1);
            uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) return;
            try (OutputStream out = getContentResolver().openOutputStream(uri)) { if (out == null || !bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) throw new java.io.IOException("Não foi possível salvar a captura"); }
            ContentValues ready = new ContentValues(); ready.put(MediaStore.Images.Media.IS_PENDING, 0); getContentResolver().update(uri, ready, null, null);
        } catch (Exception e) { if (uri != null) getContentResolver().delete(uri, null, null); }
    }

    private void updateFloatingButton() {
        if (windowManager == null) return;
        SharedPreferences p = getSharedPreferences("driver", MODE_PRIVATE);
        KeyguardManager keyguard=getSystemService(KeyguardManager.class);
        boolean screenLocked=keyguard!=null&&keyguard.isKeyguardLocked();
        if (!p.getBoolean("copilot_enabled", true)||!p.getBoolean("floating_enabled", false)||tempoAppForeground||screenLocked) { removeFloatingButton(); return; }
        String size = p.getString("floating_size", "medium"); int dimension = "small".equals(size) ? 40 : "large".equals(size) ? 60 : 48;
        float opacity = Math.max(20, Math.min(100, p.getInt("floating_opacity", 85))) / 100f;
        if (floatingButton == null) {
            floatingButton = new TextView(this); floatingButton.setText("T$"); floatingButton.setTextColor(Color.WHITE); floatingButton.setTypeface(android.graphics.Typeface.create("serif", android.graphics.Typeface.BOLD)); floatingButton.setGravity(Gravity.CENTER);
            GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{Color.rgb(53,48,196), Color.rgb(101,77,255)}); d.setShape(GradientDrawable.OVAL); d.setStroke(dp(2), Color.rgb(82,245,239)); floatingButton.setBackground(d); floatingButton.setElevation(dp(8));
            // Tocar no ícone abre o painel; ele fecha ao tocar fora.
            floatingButton.setOnClickListener(v -> {
                if (shortcutPanel == null) showShortcutPanel();
            });
            floatingParams = new WindowManager.LayoutParams(dp(dimension), dp(dimension), WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, android.graphics.PixelFormat.TRANSLUCENT);
            floatingButton.setOnTouchListener((view, event) -> {
                switch (event.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        floatingDownX=event.getRawX(); floatingDownY=event.getRawY(); floatingStartX=floatingParams.x; floatingStartY=floatingParams.y; floatingDragging=false; return true;
                    case android.view.MotionEvent.ACTION_MOVE:
                        int dx=Math.round(event.getRawX()-floatingDownX), dy=Math.round(event.getRawY()-floatingDownY);
                        if(!floatingDragging&&(Math.abs(dx)>ViewConfiguration.get(this).getScaledTouchSlop()||Math.abs(dy)>ViewConfiguration.get(this).getScaledTouchSlop()))floatingDragging=true;
                        if(floatingDragging){floatingParams.x=clamp(floatingStartX+dx,0,Math.max(0,getResources().getDisplayMetrics().widthPixels-floatingParams.width));floatingParams.y=clamp(floatingStartY+dy,0,Math.max(0,getResources().getDisplayMetrics().heightPixels-floatingParams.height));try{windowManager.updateViewLayout(floatingButton,floatingParams);}catch(Exception ignored){}}
                        return true;
                    case android.view.MotionEvent.ACTION_UP:
                        if(floatingDragging){float density=getResources().getDisplayMetrics().density;boolean left=floatingParams.x+floatingParams.width/2<getResources().getDisplayMetrics().widthPixels/2f;p.edit().putInt("floating_x_dp",Math.round(floatingParams.x/density)).putInt("floating_y_dp",Math.round(floatingParams.y/density)).putString("floating_position",left?"left":"right").apply();}
                        else view.performClick();
                        floatingDragging=false; return true;
                    case android.view.MotionEvent.ACTION_CANCEL:
                        floatingDragging=false; return true;
                    default: return true;
                }
            });
        }
        floatingButton.setTextSize("small".equals(size) ? 11 : "large".equals(size) ? 15 : 13);
        floatingParams.width=dp(dimension);floatingParams.height=dp(dimension);floatingParams.gravity=Gravity.TOP|Gravity.START;floatingButton.setAlpha(opacity);
        boolean hasPosition=p.contains("floating_x_dp")&&p.contains("floating_y_dp");boolean left="left".equals(p.getString("floating_position","right"));
        floatingParams.x=hasPosition?dp(p.getInt("floating_x_dp",0)):(left?dp(14):getResources().getDisplayMetrics().widthPixels-dp(dimension+14));
        floatingParams.y=hasPosition?dp(p.getInt("floating_y_dp",180)):dp(180);
        floatingParams.x=clamp(floatingParams.x,0,Math.max(0,getResources().getDisplayMetrics().widthPixels-floatingParams.width));floatingParams.y=clamp(floatingParams.y,0,Math.max(0,getResources().getDisplayMetrics().heightPixels-floatingParams.height));
        if(isLauncherForeground())moveAwayFromDriverAppIcons();
        try{if(floatingButton.getWindowToken()==null)windowManager.addView(floatingButton,floatingParams);else windowManager.updateViewLayout(floatingButton,floatingParams);}catch(Exception ignored){}
    }
    private boolean isLauncherForeground(){
        AccessibilityNodeInfo active=getRootInActiveWindow();
        if(active==null)return false;
        CharSequence activeName=active.getPackageName();
        String packageName=activeName==null?"":activeName.toString();
        active.recycle();
        if(packageName.isEmpty())return false;
        try{
            Intent homeIntent=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            android.content.pm.ResolveInfo home=getPackageManager().resolveActivity(homeIntent,android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            return home!=null&&home.activityInfo!=null&&packageName.equals(home.activityInfo.packageName);
        }catch(RuntimeException ignored){
            return false;
        }
    }
    private void moveAwayFromDriverAppIcons(){
        AccessibilityNodeInfo root=getRootInActiveWindow();
        if(root==null)return;
        CharSequence activeName=root.getPackageName();
        String packageName=activeName==null?"":activeName.toString();
        if(!isLauncherPackage(packageName)){root.recycle();return;}
        List<Rect> icons=new ArrayList<>();
        collectDriverIconBounds(root,icons,0,new int[]{0});
        root.recycle();
        if(icons.isEmpty()||floatingParams==null)return;
        int screenW=getResources().getDisplayMetrics().widthPixels;
        int screenH=getResources().getDisplayMetrics().heightPixels;
        int margin=dp(12), top=dp(72), bottom=dp(84);
        int right=Math.max(margin,screenW-floatingParams.width-margin);
        int lowY=Math.max(top,screenH-floatingParams.height-bottom);
        int[][] candidates={{floatingParams.x,floatingParams.y},{margin,top},{right,top},{margin,lowY},{right,lowY},{margin,screenH/2},{right,screenH/2}};
        int bestX=floatingParams.x,bestY=floatingParams.y,bestScore=Integer.MAX_VALUE;
        for(int[] point:candidates){
            Rect bubble=new Rect(point[0],point[1],point[0]+floatingParams.width,point[1]+floatingParams.height);
            int collisions=0;
            for(Rect icon:icons)if(Rect.intersects(bubble,icon))collisions++;
            if(collisions<bestScore){bestScore=collisions;bestX=point[0];bestY=point[1];if(collisions==0)break;}
        }
        floatingParams.x=bestX;floatingParams.y=bestY;
    }
    private void collectDriverIconBounds(AccessibilityNodeInfo node,List<Rect> bounds,int depth,int[] visited){
        if(node==null||depth>20||visited[0]++>1200)return;
        CharSequence text=node.getText(),description=node.getContentDescription();
        String label=((text==null?"":text.toString())+" "+(description==null?"":description.toString())).toLowerCase(Locale.ROOT);
        boolean driverIcon=label.matches("(?s).*(?:uber(?:\\s+driver)?|99\\s*motorista|motorista\\s*99).*" )||label.trim().matches("99");
        if(driverIcon&&node.isVisibleToUser()){
            Rect rect=new Rect();node.getBoundsInScreen(rect);
            if(rect.width()>dp(12)&&rect.height()>dp(12)){rect.inset(-dp(28),-dp(44));bounds.add(rect);}
        }
        for(int i=0;i<node.getChildCount()&&visited[0]<=1200;i++){
            AccessibilityNodeInfo child=node.getChild(i);
            if(child!=null){collectDriverIconBounds(child,bounds,depth+1,visited);child.recycle();}
        }
    }
    private boolean isLauncherPackage(String packageName){
        if(packageName==null||packageName.isEmpty())return false;
        try{
            Intent homeIntent=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            android.content.pm.ResolveInfo home=getPackageManager().resolveActivity(homeIntent,android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            return home!=null&&home.activityInfo!=null&&packageName.equals(home.activityInfo.packageName);
        }catch(RuntimeException ignored){return false;}
    }
    private int clamp(int value,int min,int max){return Math.max(min,Math.min(max,value));}
    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + .5f); }
    private void showShortcutPanel() {
        if (windowManager == null) return;
        if (shortcutPanel != null) return;
        int navy=Color.rgb(12,29,57), panel=Color.rgb(15,35,67), muted=Color.rgb(165,179,205);
        FrameLayout shell=new FrameLayout(this); shell.setPadding(dp(2),dp(2),dp(2),dp(2)); shell.setClickable(true);
        GradientDrawable border=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{Color.rgb(82,245,239),Color.rgb(174,80,255),Color.rgb(255,55,196)}); border.setCornerRadius(dp(22)); shell.setBackground(border); shell.setElevation(dp(12));
        LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(14),dp(22),dp(14),dp(12)); box.setBackground(round(navy,20)); shell.addView(box,new FrameLayout.LayoutParams(-1,-2));
        LinearLayout heading=new LinearLayout(this); heading.setGravity(Gravity.CENTER_VERTICAL); TextView name=label("TEMPO R$",16,Color.WHITE,true); name.setLetterSpacing(.12f); heading.addView(name,new LinearLayout.LayoutParams(-1,-2)); box.addView(heading);
        TextView subtitle=label("ATALHOS",10,Color.rgb(82,245,239),true); subtitle.setLetterSpacing(.18f); LinearLayout.LayoutParams subp=new LinearLayout.LayoutParams(-1,-2);subp.topMargin=dp(3);subp.bottomMargin=dp(10);box.addView(subtitle,subp);
        LinearLayout primary=new LinearLayout(this); primary.setGravity(Gravity.CENTER); primary.setPadding(0,dp(4),0,dp(10));
        addShortcut(primary,"◉","Câmera",this::toggleSecretCamera);
        addShortcut(primary,"R$","Ganhos",()->{
            SharedPreferences prefs=getSharedPreferences("driver",MODE_PRIVATE);
            boolean wasActive=prefs.getBoolean("earnings_enabled",false);
            // Sempre permitimos desligar o recurso, mesmo que o Copiloto tenha sido pausado.
            // O Copiloto é exigido apenas para ativar o recurso.
            if(!wasActive&&!isCopilotActive()){
                Toast.makeText(this,"Ative o Copiloto antes de usar o Cálculo de Ganhos.",Toast.LENGTH_LONG).show();
                return;
            }
            boolean active=!wasActive;
            prefs.edit().putBoolean("earnings_enabled",active).apply();
            if(!active)removeOfferOverlay();
            updateShortcutEarningsState();
            Toast.makeText(this,active?"Cálculo de Ganhos ativado":"Cálculo de Ganhos desativado",Toast.LENGTH_SHORT).show();
        });
        addShortcut(primary,"☰","Menu",()->launchShortcut(new Intent(this,HomeActivity.class)));
        box.addView(primary,new LinearLayout.LayoutParams(-1,-2));
        View divider=new View(this);divider.setBackgroundColor(Color.rgb(42,59,88));LinearLayout.LayoutParams divp=new LinearLayout.LayoutParams(-1,dp(1));divp.bottomMargin=dp(6);box.addView(divider,divp);
        LinearLayout secondary=new LinearLayout(this);secondary.setGravity(Gravity.CENTER_VERTICAL);
        addShortcutRow(secondary,"◉","Câmera Secreta",()->launchShortcut(new Intent(this,CameraSettingsActivity.class)));
        addDailyEarningsRow(secondary);
        addShortcutRow(secondary,"⌁","Histórico de corridas",()->launchShortcut(new Intent(this,RideHistoryActivity.class)));
        box.addView(secondary,new LinearLayout.LayoutParams(-1,dp(52)));
        shortcutPanel=shell; shortcutPanelParams=new WindowManager.LayoutParams(Math.min(getResources().getDisplayMetrics().widthPixels-dp(28),dp(352)),-2,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,android.graphics.PixelFormat.TRANSLUCENT);shortcutPanelParams.gravity=Gravity.TOP|Gravity.CENTER_HORIZONTAL;shortcutPanelParams.y=dp(70);
        shell.setOnTouchListener((view,event)->{
            if(event.getActionMasked()==android.view.MotionEvent.ACTION_OUTSIDE){removeShortcutPanel();return true;}
            return false;
        });
        shortcutPanelParams.flags=WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL|WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH;
        try{windowManager.addView(shortcutPanel,shortcutPanelParams);}catch(Exception e){shortcutPanel=null;shortcutPanelParams=null;}
    }
    private void addShortcut(LinearLayout row,String icon,String title,Runnable action){
        LinearLayout item=new LinearLayout(this);item.setOrientation(LinearLayout.VERTICAL);item.setGravity(Gravity.CENTER);item.setClickable(true);item.setFocusable(true);
        TextView glyph=label(icon,icon.equals("R$")?19:27,Color.WHITE,true);glyph.setGravity(Gravity.CENTER);glyph.setBackground(round(Color.rgb(38,54,80),48));LinearLayout.LayoutParams gp=new LinearLayout.LayoutParams(dp(56),dp(56));item.addView(glyph,gp);
        if("Ganhos".equals(title)){shortcutEarningsGlyph=glyph;updateShortcutEarningsState();}
        if("Câmera".equals(title)){shortcutCameraGlyph=glyph;updateShortcutCameraState();}
        TextView caption=label(title,12,Color.rgb(198,207,224),false);caption.setGravity(Gravity.CENTER);LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.topMargin=dp(5);item.addView(caption,cp);
        item.setOnTouchListener((view,event)->{
            switch(event.getActionMasked()){
                case android.view.MotionEvent.ACTION_DOWN: view.setAlpha(.78f); return true;
                case android.view.MotionEvent.ACTION_UP: view.setAlpha(1f); action.run(); return true;
                case android.view.MotionEvent.ACTION_CANCEL: view.setAlpha(1f); return true;
                default: return true;
            }
        });
        LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(0,-2,1);row.addView(item,ip);
    }
    private void addShortcutRow(LinearLayout row,String icon,String title,Runnable action){
        LinearLayout item=new LinearLayout(this);item.setGravity(Gravity.CENTER_VERTICAL);item.setPadding(dp(5),0,dp(5),0);item.setClickable(true);item.setFocusable(true);
        TextView glyph=label(icon,21,Color.WHITE,true);glyph.setGravity(Gravity.CENTER);item.addView(glyph,new LinearLayout.LayoutParams(dp(32),dp(40)));TextView caption=label(title,11,Color.WHITE,true);caption.setGravity(Gravity.CENTER);item.addView(caption,new LinearLayout.LayoutParams(0,-2,1));item.setOnClickListener(v->action.run());row.addView(item,new LinearLayout.LayoutParams(0,-1,1));
    }
    private void addDailyEarningsRow(LinearLayout row){
        LinearLayout item=new LinearLayout(this);item.setOrientation(LinearLayout.VERTICAL);item.setGravity(Gravity.CENTER);item.setPadding(dp(2),0,dp(2),0);
        TextView amount=label(todayCompletedFare(),12,Color.rgb(82,245,239),true);amount.setGravity(Gravity.CENTER);amount.setSingleLine(true);amount.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP,12);item.addView(amount,new LinearLayout.LayoutParams(-1,-2));
        TextView caption=label("Feito hoje",10,Color.rgb(198,207,224),false);caption.setGravity(Gravity.CENTER);item.addView(caption,new LinearLayout.LayoutParams(-1,-2));
        row.addView(item,new LinearLayout.LayoutParams(0,-1,1));
    }
    private String todayCompletedFare(){
        JSONArray history;try{history=new JSONArray(getSharedPreferences("driver",MODE_PRIVATE).getString("ride_history_v1","[]"));}catch(Exception e){return "R$ 0,00";}
        java.util.Calendar start=java.util.Calendar.getInstance();start.set(java.util.Calendar.HOUR_OF_DAY,0);start.set(java.util.Calendar.MINUTE,0);start.set(java.util.Calendar.SECOND,0);start.set(java.util.Calendar.MILLISECOND,0);long from=start.getTimeInMillis();double total=0;
        for(int i=0;i<history.length();i++){JSONObject item=history.optJSONObject(i);if(item==null||!item.optBoolean("accepted",false)||!item.optBoolean("completed",false))continue;long when=item.optLong("completedAt",0L);if(when<from)continue;String finalFare=item.optString("completedFare","").trim();if(finalFare.isEmpty())continue;total+=parseFare(finalFare);}
        java.text.NumberFormat format=java.text.NumberFormat.getCurrencyInstance(new Locale("pt","BR"));return format.format(total);
    }
    private double parseFare(String value){try{String normalized=value.trim().replace(" ","");if(normalized.contains(","))normalized=normalized.replace(".","").replace(",",".");return Double.parseDouble(normalized);}catch(Exception ignored){return 0;}}
    private void launchShortcut(Intent intent){removeShortcutPanel();intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);try{startActivity(intent);}catch(Exception ignored){}}
    private void toggleSecretCamera(){
        if(CameraRecorderService.recording){
            startService(new Intent(this,CameraRecorderService.class).setAction(CameraRecorderService.ACTION_STOP));
            updateShortcutCameraState();
            Toast.makeText(this,"Gravação da Câmera Secreta encerrada.",Toast.LENGTH_SHORT).show();
            return;
        }
        if(checkSelfPermission(android.Manifest.permission.CAMERA)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
            launchShortcut(new Intent(this,HomeActivity.class).putExtra("start_secret_camera",true));
            return;
        }
        Intent camera=new Intent(this,CameraRecorderService.class).setAction(CameraRecorderService.ACTION_START);
        if(Build.VERSION.SDK_INT>=26)startForegroundService(camera);else startService(camera);
        Toast.makeText(this,"Iniciando a Câmera Secreta.",Toast.LENGTH_SHORT).show();
        handler.postDelayed(this::updateShortcutCameraState,1200);
    }
    private boolean isCopilotActive(){
        if(!getSharedPreferences("driver",MODE_PRIVATE).getBoolean("copilot_enabled",true))return false;
        String enabled=Settings.Secure.getString(getContentResolver(),Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if(enabled==null)return false;
        ComponentName service=new ComponentName(this,OfferWatchService.class);
        String full=service.flattenToString(),shortName=service.flattenToShortString();
        for(String entry:enabled.split(":")){
            String configured=entry.trim();
            if(configured.equalsIgnoreCase(full)||configured.equalsIgnoreCase(shortName))return true;
        }
        return false;
    }
    private void updateShortcutEarningsState(){boolean active=getSharedPreferences("driver",MODE_PRIVATE).getBoolean("earnings_enabled",false);if(shortcutEarningsGlyph!=null){GradientDrawable d=active?new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{Color.rgb(0,160,72),Color.rgb(0,255,112)}):round(Color.rgb(38,54,80),48);if(active){d.setShape(GradientDrawable.OVAL);d.setStroke(dp(2),Color.rgb(133,255,179));}shortcutEarningsGlyph.setBackground(d);shortcutEarningsGlyph.setTextColor(Color.WHITE);shortcutEarningsGlyph.setContentDescription(active?"Cálculo de Ganhos ativo":"Cálculo de Ganhos inativo");}}
    private void updateShortcutCameraState(){if(shortcutCameraGlyph!=null){boolean active=CameraRecorderService.recording;GradientDrawable d=active?new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{Color.rgb(0,132,255),Color.rgb(0,220,255)}):round(Color.rgb(38,54,80),48);if(active){d.setShape(GradientDrawable.OVAL);d.setStroke(dp(2),Color.rgb(153,239,255));}shortcutCameraGlyph.setBackground(d);shortcutCameraGlyph.setTextColor(Color.WHITE);shortcutCameraGlyph.setContentDescription(active?"Câmera Secreta gravando":"Câmera Secreta parada");}}
    private void removeShortcutPanel(){if(shortcutPanel!=null){try{windowManager.removeView(shortcutPanel);}catch(Exception ignored){}shortcutPanel=null;shortcutPanelParams=null;}shortcutEarningsGlyph=null;shortcutCameraGlyph=null;}
    private void removeFloatingButton() { if (floatingButton != null) { try { windowManager.removeView(floatingButton); } catch (Exception ignored) { } floatingButton = null; floatingParams = null; } }

    @Override public void onInterrupt() { }

    @Override public boolean onUnbind(Intent intent){
        handler.removeCallbacks(monitorHeartbeat);
        getSharedPreferences(DRIVER_PREFS,MODE_PRIVATE).edit().putLong(COPILOT_HEARTBEAT,0L).apply();
        if(monitorForegroundStarted){if(Build.VERSION.SDK_INT>=24)stopForeground(STOP_FOREGROUND_REMOVE);else stopForeground(true);monitorForegroundStarted=false;}
        return super.onUnbind(intent);
    }

    @Override public void onDestroy() {
        handler.removeCallbacks(monitorHeartbeat);
        getSharedPreferences(DRIVER_PREFS,MODE_PRIVATE).edit().putLong(COPILOT_HEARTBEAT,0L).apply();
        if (clearAfterMiss != null) handler.removeCallbacks(clearAfterMiss);
        stopPeriodic99Scan();
        if (settingsReceiver != null) { try { unregisterReceiver(settingsReceiver); } catch (Exception ignored) { } }
        removeFloatingButton();
        removeShortcutPanel();
        removeOfferOverlay();
        if (textRecognizer != null) textRecognizer.close();
        if (tts != null) { tts.stop(); tts.shutdown(); }
        super.onDestroy();
    }
}
