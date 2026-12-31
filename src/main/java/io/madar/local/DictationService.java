package io.madar.local;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.os.*;
import android.webkit.*;
import android.view.View;
import android.util.Base64;
import org.json.JSONObject;
import java.io.*;
import java.util.concurrent.*;
import java.util.zip.GZIPInputStream;

/** Microphone and recognizer live independently of the visible activity. */
public final class DictationService extends Service {
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static final String CHANNEL="dictation", STOP="io.madar.local.STOP";
    static final String ROOT="https://madar.invalid/";
    private static WebView runtime;
    private static int screens;
    /** After a renderer crash the engine stays off until the user retries, so a bad load cannot loop. */
    static void attach(Context c,boolean afterCrash){screens++;if(!afterCrash||!"broken".equals(status))prepare(c);}
    static void detach(){screens--;releaseWhenIdle();}
    private static void releaseWhenIdle(){
        if(screens!=0||current!=null)return;
        MAIN.postDelayed(()->{
            if(screens==0&&current==null&&runtime!=null){
                WebView old=runtime;runtime=null;old.destroy();status="loading";
            }
        },30000);
    }
    private static volatile DictationService current;
    private final SessionGuard guard=new SessionGuard();
    private volatile boolean reconnecting,silenced;
    private final AudioManager.AudioRecordingCallback micWatch=new AudioManager.AudioRecordingCallback(){
        @Override public void onRecordingConfigChanged(java.util.List<AudioRecordingConfiguration> configs){
            if(Build.VERSION.SDK_INT<29)return;
            for(AudioRecordingConfiguration c:configs)setSilenced(c.isClientSilenced());
        }
    };
    private static volatile boolean interrupted;
    private final Runnable drainCheck=new Runnable(){
        public void run(){
            if(current!=DictationService.this||closed||!"ending".equals(status))return;
            if(guard.stalled(SystemClock.elapsedRealtime()))failRuntime();
            else MAIN.postDelayed(this,1000);
        }
    };
    private static volatile String status="loading",language="ar-Levantine",fixed="",pending="";
    private static volatile long started,revision;
    private static volatile int volume;
    private volatile boolean recording,closed;
    private String prefix;
    private android.net.Uri file;
    private static volatile boolean importing;
    private static volatile long durationUs,ackCount;
    static boolean available(){return runtime!=null&&!loading()&&!"broken".equals(status);}
    static boolean loading(){return "loading".equals(status);}
    private PowerManager.WakeLock lock;
    private SharedPreferences prefs;
    private final Semaphore slots=new Semaphore(8);
    private final ArrayBlockingQueue<android.util.Pair<String,Integer>> queue=new ArrayBlockingQueue<>(600);
    private volatile boolean inputDone,failed;
    static boolean active(){return "live".equals(status)||"ending".equals(status);}
    static synchronized String snapshot(long seen){
        try{
            JSONObject o=new JSONObject().put("state",status).put("lang",language).put("level",volume)
                    .put("elapsed",SystemClock.elapsedRealtime()-started)
                    .put("file",importing).put("progress",durationUs>0?Math.min(99,ackCount*10000000L/durationUs):-1);
            DictationService session=current;
            o.put("reconnecting",session!=null&&session.reconnecting)
             .put("silenced",session!=null&&session.silenced)
             .put("backlog",session==null?0:session.queue.size()).put("interrupted",interrupted);
            long rev=revision;
            if(rev!=seen&&rev!=0)o.put("revision",rev).put("fixed",fixed).put("pending",pending);
            return o.toString();
        }catch(Exception e){return "{}";}
    }
    static void configure(WebView w){
        WebView.setWebContentsDebuggingEnabled(false);
        w.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        WebSettings settings=w.getSettings();
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setDomStorageEnabled(false);
        settings.setJavaScriptEnabled(true);
        settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);settings.setBlockNetworkLoads(true);
        Context app=w.getContext().getApplicationContext();
        w.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return true;}
            @Override public WebResourceResponse shouldInterceptRequest(WebView w,WebResourceRequest r){
                String u=r.getUrl().toString();
                if(u.startsWith(ROOT)) try{
                    String name=u.substring(ROOT.length());
                    if(!r.getMethod().equals("GET"))throw new IOException();
                    switch(name){
                        case "index.html": case "theme.js": case "app.js":
                        case "style.css": case "plex.ttf": break;
                        default:
                            if(!BuildConfig.WITH_SPEECH || !name.matches("[a-zA-Z0-9_-][a-zA-Z0-9_.-]*[.](html|js|pack|wasm)"))
                                throw new IOException();
                    }
                    InputStream in=app.getAssets().open(name);
                    if(name.endsWith(".pack"))in=new GZIPInputStream(in,65536);
                    String type=name.endsWith(".html")?"text/html":name.endsWith(".css")?"text/css":name.endsWith(".js")?"application/javascript":"application/octet-stream";
                    return new WebResourceResponse(type,"UTF-8",in);
                }catch(IOException ignored){}
                return new WebResourceResponse("text/plain","UTF-8",null);
            }
            @Override public boolean onRenderProcessGone(WebView view,RenderProcessGoneDetail d){
                // Both WebViews share one renderer. Leaving either unhandled kills the whole app.
                if(view==runtime)failRuntime();
                else if(view.getContext() instanceof MainActivity)((MainActivity)view.getContext()).rendererGone(view);
                return true;
            }
        });
    }
    static void prepare(Context c){
        if(!BuildConfig.WITH_SPEECH){status="writing";return;}
        if(runtime!=null)return;
        status="loading";
        WebView w=new WebView(c.getApplicationContext());
        runtime=w;
        configure(w);
        w.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT,false);
        w.addJavascriptInterface(new Host(w),"Host");
        w.loadUrl(ROOT+"runtime.html");
        MAIN.postDelayed(()->{if(runtime==w&&status.equals("loading"))failRuntime();},60000);
    }
    static final class Host {
        final WebView owner;
        Host(WebView w){owner=w;}
        private void dispatch(Runnable r){MAIN.post(()->{if(runtime==owner)r.run();});}
        @JavascriptInterface public void ready(){dispatch(()->status="ready");}
        @JavascriptInterface public void error(){dispatch(DictationService::failRuntime);}
        @JavascriptInterface public void ack(){dispatch(()->{if(current!=null){ackCount++;current.guard.progress(SystemClock.elapsedRealtime());current.slots.release();}});}
        @JavascriptInterface public void words(String a,String b){dispatch(()->{
            if(current!=null)current.publish(current.prefix+a,(a.isEmpty()||b.isEmpty()?"":" ")+b);
        });}
        @JavascriptInterface public void done(){dispatch(()->{if(current!=null)current.finishSession();});}
    }
    private static void failRuntime(){
        WebView old=runtime;runtime=null;
        if(current!=null){current.failed=true;current.finishSession();}
        status="broken";if(old!=null)old.destroy();
    }
    static void requestStop(){MAIN.post(()->{if(current!=null)current.endInput();});}
    private void endInput(){
        if(closed||"ending".equals(status))return;
        recording=false;status="ending";
        guard.progress(SystemClock.elapsedRealtime());
        MAIN.postDelayed(drainCheck,1000);
    }
    private void publish(String a,String b){
        guard.progress(SystemClock.elapsedRealtime());
        synchronized(DictationService.class){fixed=a;pending=b;revision++;}
        PrivateNotes.get().setText(a+b);
    }
    /** Android keeps delivering zeros while a call or the privacy switch owns the microphone. */
    private void watch(AudioRecord mic){
        if(Build.VERSION.SDK_INT<29)return;
        mic.registerAudioRecordingCallback(getMainExecutor(),micWatch);
        AudioRecordingConfiguration now=mic.getActiveRecordingConfiguration();
        boolean quiet=now!=null&&now.isClientSilenced();
        MAIN.post(()->setSilenced(quiet));
    }
    private void release(AudioRecord mic){
        if(Build.VERSION.SDK_INT>=29)try{mic.unregisterAudioRecordingCallback(micWatch);}catch(IllegalArgumentException ignored){}
        mic.release();
    }
    private void setSilenced(boolean on){
        if(current!=this||closed||!recording||on==silenced)return;
        silenced=on;
        if(on)interrupted=true;
        getSystemService(NotificationManager.class).notify(43,notification());
    }
    private Notification notification(){
        NotificationManager manager=getSystemService(NotificationManager.class);
        NotificationChannel channel=new NotificationChannel(CHANNEL,"الإملاء والتفريغ",NotificationManager.IMPORTANCE_LOW);
        channel.setShowBadge(false);manager.createNotificationChannel(channel);
        int flags=PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent open=PendingIntent.getActivity(this,1,new Intent(this,MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP),flags);
        PendingIntent stop=PendingIntent.getService(this,2,new Intent(this,DictationService.class).setAction(STOP),flags);
        Notification.Builder b=new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.mark)
                .setContentTitle(importing?"سَطْر • تفريغ ملف":silenced?"سَطْر • الميكروفون مكتوم":"سَطْر • الاستماع مستمر")
                .setContentText(silenced?"لا يصل صوتك الآن. أنهِ المكالمة أو فعّل الميكروفون.":"يُحفظ النص على جهازك. اضغط للعودة إلى التطبيق.")
                .setWhen(System.currentTimeMillis()-(current==this?SystemClock.elapsedRealtime()-started:0))
                .setOngoing(true).setOnlyAlertOnce(true).setUsesChronometer(true).setContentIntent(open)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .addAction(new Notification.Action.Builder(android.R.drawable.ic_media_pause,importing?"إيقاف التفريغ":"إيقاف الاستماع",stop).build());
        if(Build.VERSION.SDK_INT>=31)b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        return b.build();
    }
    @Override public int onStartCommand(Intent intent,int flags,int id){
        if(intent==null||STOP.equals(intent.getAction())){
            if(current==this)endInput();else stopSelf();
            return START_NOT_STICKY;
        }
        if(current!=null)return START_NOT_STICKY;
        try{
            file=intent.getData();
            importing=file!=null;durationUs=ackCount=0;
            if(Build.VERSION.SDK_INT>=29){
                int type=importing?ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC:
                    (Build.VERSION.SDK_INT>=30?ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE:0);
                startForeground(43,notification(),type);
            }else startForeground(43,notification());
            // Android requires startForeground() even when the engine vanished before this call.
            if(!available()){stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();return START_NOT_STICKY;}
            lock=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Madar:Dictation");
            lock.setReferenceCounted(false); renewLock();
            prefs=getSharedPreferences("last_transcript",MODE_PRIVATE);
            prefix=PrivateNotes.get().text();
            if(!prefix.isEmpty())prefix+="\n\n";
            language="ar".equals(intent.getStringExtra("lang"))?"ar":"ar-Levantine";
            prefs.edit().remove("openEditor").apply();
            synchronized(DictationService.class){fixed=PrivateNotes.get().text();pending="";revision++;status="live";}
            interrupted=false;PrivateNotes.get().session(true);
            current=this;recording=true;started=SystemClock.elapsedRealtime();
            runtime.evaluateJavascript("worker.postMessage({lang:"+JSONObject.quote(language)+"})",null);
            if(importing)new Thread(this::readFile,"SatrFile").start();
            else new Thread(this::capture,"MadarMic").start();
            new Thread(this::send,"MadarStream").start();
        }catch(Exception e){failed=true;status="error";stopSelf();}
        return START_NOT_STICKY;
    }
    private void renewLock(){
        if(closed)return;
        lock.acquire(300000L);
        MAIN.postDelayed(this::renewLock,240000L);
    }
    private void readFile(){
        try{
            AudioImport.decode(this,file,()->recording,(b,n)->{
                android.util.Pair<String,Integer> packet=android.util.Pair.create(Base64.encodeToString(b,0,n,Base64.NO_WRAP),intensity(b,n));
                try{
                    while(recording){
                        if(queue.size()<6&&queue.offer(packet))return;
                        Thread.sleep(12);
                    }
                }catch(InterruptedException e){Thread.currentThread().interrupt();}
                throw new IOException();
            },duration->durationUs=duration);
        }catch(Exception e){if(recording)failed=true;}
        finally{inputDone=true;recording=false;MAIN.post(this::endInput);}
    }
    @Override public void onTimeout(int id,int type){
        if(current==this){failed=true;failRuntime();}else stopSelf();
    }
    private void capture(){
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
        AudioRecord mic=null;
        try{
            byte[] b=new byte[3200];
            while(recording){
                if(mic==null){
                    mic=Microphone.open(this);
                    mic.startRecording();
                    if(mic.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IOException();
                    watch(mic);
                }
                int n=mic.read(b,0,b.length);
                if(n==AudioRecord.ERROR_DEAD_OBJECT && recording && guard.mayReconnect(SystemClock.elapsedRealtime())){
                    interrupted=true;
                    reconnecting=true;
                    release(mic);
                    mic=null;
                    Thread.sleep(250);
                    continue;
                }
                if(n<=0)throw new IOException();
                reconnecting=false;
                accept(b,n);
            }
        }catch(Exception e){if(recording)failed=true;}
        finally{if(mic!=null)release(mic);inputDone=true;recording=false;MAIN.post(this::endInput);}
    }
    private static int intensity(byte[] b,int n){
        double sum=0;
        for(int i=1;i<n;i+=2){int sample=(b[i]<<8)|(b[i-1]&255);sum+=(double)sample*sample;}
        return (int)Math.min(100,Math.sqrt(sum*2/n)/45);
    }
    private void accept(byte[] b,int n)throws IOException{
        volume=intensity(b,n);
        if(!queue.offer(android.util.Pair.create(Base64.encodeToString(b,0,n,Base64.NO_WRAP),-1)))throw new IOException();
    }
    private void send(){
        try{
            while(!closed&&(!inputDone||!queue.isEmpty())){
                android.util.Pair<String,Integer> data=queue.poll(120,TimeUnit.MILLISECONDS);
                if(data==null)continue;
                if(!slots.tryAcquire(45,TimeUnit.SECONDS))throw new IOException();
                MAIN.post(()->{if(current==this&&!closed){
                    if(data.second>=0)volume=data.second;
                    runtime.evaluateJavascript("feed('"+data.first+"')",null);
                }});
            }
            MAIN.post(()->{if(current==this&&!closed)runtime.evaluateJavascript("worker.postMessage({stop:true})",null);});
        }catch(Exception e){MAIN.post(()->{if(current==this)failRuntime();});}
    }
    private void finishSession(){
        if(closed)return;
        closed=true;recording=false;volume=0;
        publish((fixed+pending).trim(),"");
        MAIN.removeCallbacks(drainCheck);
        boolean added=!fixed.equals(prefix.trim());
        if(!failed||!added)PrivateNotes.get().session(false);
        if(SessionGuard.opensEditor(failed,importing,added))prefs.edit().putBoolean("openEditor",true).apply();
        status=failed?"error":importing&&!added?"empty":"done";current=null;
        stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();
    }
    @Override public void onDestroy(){
        closed=true;recording=false;
        if(current==this){current=null;status="error";}
        MAIN.removeCallbacks(drainCheck);
        if(lock!=null&&lock.isHeld())lock.release();
        releaseWhenIdle();super.onDestroy();
    }
    @Override public IBinder onBind(Intent i){return null;}
}
