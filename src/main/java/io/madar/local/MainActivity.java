package io.madar.local;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.media.*;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.util.Base64;
import java.io.*;
import java.util.zip.GZIPInputStream;
import java.util.concurrent.ArrayBlockingQueue;

public class MainActivity extends Activity {
    private WebView web;
    private boolean night(){
        return (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)==android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }
    private boolean foreground,pendingStart,crashed;
    private String selected;
    private static final String MIC="android.permission.RECORD_AUDIO",NOTIFY="android.permission.POST_NOTIFICATIONS";
    private void js(String code){runOnUiThread(()->{if(web!=null)web.evaluateJavascript(code,null);});}

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        if(state!=null){selected=state.getString("selected");exporting=state.getBoolean("exporting");}
        else pendingWord=null;
        PrivateNotes.listen(receipt);
        web=new WebView(this);
        web.setBackgroundColor(night()?0xff0c0c0c:0xfff6f6f6);
        android.widget.FrameLayout frame=new android.widget.FrameLayout(this);frame.setBackgroundColor(night()?0xff0c0c0c:0xfff6f6f6);frame.addView(web);frame.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
            return i.consumeSystemWindowInsets();
        });
        setContentView(frame);
        DictationService.configure(web);
        DictationService.attach(this,state!=null&&state.getBoolean("crashed"));
        web.addJavascriptInterface(new AudioBridge(),"Phone");
        PrivateNotes.open(this,()->{
            if(web!=null&&!isFinishing())web.loadUrl(DictationService.ROOT+"index.html");
        },()->{
            if(web==null||isFinishing())return;
            new AlertDialog.Builder(this).setTitle("تعذّر فتح النصوص المحفوظة")
                .setMessage("لم يتم فتح المخزن المشفّر. أعد تشغيل الجهاز وحاول مجدداً. لا تمسح بيانات التطبيق.")
                .setCancelable(false).setPositiveButton("إعادة المحاولة",(d,i)->recreate())
                .setNegativeButton("إغلاق",(d,i)->finish()).show();
        });
    }
    void rendererGone(WebView view){
        if(view!=web)return;
        web=null;crashed=true;
        ((ViewGroup)view.getParent()).removeView(view);
        view.destroy();
        if(!isFinishing()&&!isDestroyed())recreate();
    }
    // Android rebuilds this activity when the theme changes, even behind the file picker. The text must outlive it.
    private static String pendingWord;
    private boolean exporting;
    private static final int NO_EXPORT=-2;
    private static final java.util.concurrent.atomic.AtomicInteger exportResult=new java.util.concurrent.atomic.AtomicInteger(NO_EXPORT);
    private final PrivateNotes.Receipt receipt=(ticket,ok)->js("window.stored?.("+ticket+","+ok+")");
    private android.net.Uri pendingAudio;
    private void pickAudio(String lang){
        if(!BuildConfig.WITH_SPEECH||!foreground||DictationService.active())return;
        selected=lang;
        Intent picker=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"audio/*","application/ogg","video/mp4","video/webm","video/3gpp"})
            .putExtra(Intent.EXTRA_LOCAL_ONLY,true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try{startActivityForResult(picker,57);}
        catch(ActivityNotFoundException e){js("failure('تعذّر فتح الملفات')");}
    }
    private void importAudio(){
        if(web==null||!foreground||pendingAudio==null)return;
        if(!DictationService.available()||PrivateNotes.get()==null){
            if(DictationService.loading()){web.postDelayed(this::importAudio,250);return;}
            pendingAudio=null;js("failure('أعد اختيار الملف بعد التحميل')");return;
        }
        android.net.Uri uri=pendingAudio;pendingAudio=null;
        if(DictationService.active())return;
        try{
            startForegroundService(new Intent(this,DictationService.class).setData(uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).putExtra("lang",selected));
        }catch(Exception e){js("failure('تعذّر بدء الاستيراد')");}
    }
    @Override protected void onSaveInstanceState(Bundle bundle){
        bundle.putString("selected",selected);
        bundle.putBoolean("crashed",crashed);
        bundle.putBoolean("exporting",exporting||pendingWord!=null);
        super.onSaveInstanceState(bundle);
    }
    private void saveWord(String text){
        if(pendingWord!=null||text.trim().isEmpty())return;
        pendingWord=text;
        String date=new java.text.SimpleDateFormat("yyyy-MM-dd_HH-mm-ss",java.util.Locale.US).format(new java.util.Date());
        Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType(WordFile.TYPE).putExtra(Intent.EXTRA_TITLE,"سطر_"+date+".docx").putExtra(Intent.EXTRA_LOCAL_ONLY,true);
        try{startActivityForResult(intent,38);}
        catch(ActivityNotFoundException e){pendingWord=null;js("saved(-1)");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==57){
            if(result==RESULT_OK&&data!=null&&data.getData()!=null&&"content".equals(data.getData().getScheme())){
                pendingAudio=data.getData();importAudio();
            }
            return;
        }
        if(request!=38)return;
        String text=pendingWord;pendingWord=null;
        boolean restarted=exporting;exporting=false;
        if(result!=RESULT_OK||data==null||data.getData()==null){exportDone(0);return;}
        android.net.Uri target=data.getData();
        if(text!=null)writeWord(target,text);
        // The whole process was restarted behind the picker. The exported text is the saved draft.
        else if(restarted)PrivateNotes.open(this,()->writeWord(target,PrivateNotes.get().text().trim()),()->exportDone(-1));
        else exportDone(-1);
    }
    private void writeWord(android.net.Uri target,String text){
        ContentResolver files=getApplicationContext().getContentResolver();
        new Thread(()->{
            try{
                if(text.isEmpty())throw new IOException();
                try(OutputStream stream=files.openOutputStream(target,"wt")){
                    if(stream==null)throw new IOException();
                    WordFile.write(stream,text);
                }
                exportDone(1);
            }catch(Exception e){exportDone(-1);}
        },"WordExport").start();
    }
    /** A rebuilt page may still be loading, so it also asks for the result when it starts. */
    private void exportDone(int result){
        exportResult.set(result);
        js("window.exported?.()");
    }
    public class AudioBridge {
        @JavascriptInterface public void github(){
            runOnUiThread(()->{
                try{
                    startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://github.com/xent-labs")));
                }catch(ActivityNotFoundException e){
                    android.widget.Toast.makeText(MainActivity.this,"تعذّر فتح الرابط. ثبّت متصفحاً أولاً.",android.widget.Toast.LENGTH_SHORT).show();
                }
            });
        }
        @JavascriptInterface public boolean dark(){return night();}
        private final SharedPreferences draft=getSharedPreferences("last_transcript",MODE_PRIVATE);
        @JavascriptInterface public String library(){return PrivateNotes.get().library();}
        @JavascriptInterface public int librarySave(String data){return PrivateNotes.get().setLibrary(data);}
        @JavascriptInterface public int takeExport(){return exportResult.getAndSet(NO_EXPORT);}
        @JavascriptInterface public boolean takeEdit(){
            if(!draft.getBoolean("openEditor",false))return false;
            draft.edit().remove("openEditor").apply();
            PrivateNotes.get().acknowledge();
            return true;
        }
        @JavascriptInterface public boolean takeRecovery(){
            if(!PrivateNotes.get().takeRecovery())return false;
            draft.edit().remove("openEditor").apply();
            return true;
        }
        @JavascriptInterface public String storageNotice(){return PrivateNotes.get().takeNotice();}
        @JavascriptInterface public int build(){return BuildConfig.VERSION_CODE;}
        @JavascriptInterface public String dialect(){return draft.getString("dialect","");}
        @JavascriptInterface public void setDialect(String code){draft.edit().putString("dialect",code).apply();}
        @JavascriptInterface public String restore(){return PrivateNotes.get().text();}
        @JavascriptInterface public void save(String value){
            if(!DictationService.active())PrivateNotes.get().setText(value);
        }
        @JavascriptInterface public void word(String text){runOnUiThread(()->saveWord(text));}
        @JavascriptInterface public void importFile(String lang){runOnUiThread(()->pickAudio(lang));}
        @JavascriptInterface public void begin(String lang){runOnUiThread(()->{
            if(!BuildConfig.WITH_SPEECH||!foreground||DictationService.active()){js("failure('تعذّر بدء الاستماع')");return;}
            selected=lang;
            boolean needMic=checkSelfPermission(MIC)!=PackageManager.PERMISSION_GRANTED;
            boolean notify=Build.VERSION.SDK_INT>=33&&checkSelfPermission(NOTIFY)!=PackageManager.PERMISSION_GRANTED
                    &&!draft.getBoolean("asked",false);
            if(notify)draft.edit().putBoolean("asked",true).apply();
            if(needMic||notify)requestPermissions(needMic?(notify?new String[]{MIC,NOTIFY}:new String[]{MIC}):new String[]{NOTIFY},7);
            else listen();
        });}
        @JavascriptInterface public String snapshot(long rev){return DictationService.snapshot(rev);}
        @JavascriptInterface public void retry(){runOnUiThread(()->DictationService.prepare(MainActivity.this));}
        @JavascriptInterface public void stop(){DictationService.requestStop();}
        @JavascriptInterface public void copy(String text){runOnUiThread(()->{
            ClipData clip=ClipData.newPlainText("سَطْر",text);
            PersistableBundle flags=new PersistableBundle();
            flags.putBoolean("android.content.extra.IS_SENSITIVE",true);
            clip.getDescription().setExtras(flags);
            getSystemService(ClipboardManager.class).setPrimaryClip(clip);
        });}
        @JavascriptInterface public void settings(){runOnUiThread(()->startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName()))));}
    }
    @Override public void onRequestPermissionsResult(int code,String[] p,int[] g){
        if(code!=7)return;
        if(checkSelfPermission(MIC)!=PackageManager.PERMISSION_GRANTED){js("denied()");return;}
        if(foreground)listen();else pendingStart=true;
    }
    private void listen(){
        pendingStart=false;
        if(!DictationService.available()){
            if(!DictationService.loading())DictationService.prepare(this);
            js("syncNow(true)");return;
        }
        try{startForegroundService(new Intent(this,DictationService.class).putExtra("lang",selected));}
        catch(Exception e){js("failure('تعذّر بدء خدمة الميكروفون')");}
    }
    @Override protected void onResume(){
        super.onResume();foreground=true;
        if(pendingStart)listen();else importAudio();
        if(web!=null)js("window.wake?.();window.syncNow?.()");
    }
    @Override protected void onPause(){foreground=false;super.onPause();}
    @Override protected void onDestroy(){PrivateNotes.forget(receipt);if(web!=null)web.destroy();web=null;DictationService.detach();super.onDestroy();}
}
