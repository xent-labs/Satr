package io.madar.local;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.widget.Toast;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Per-installation key. Disk and keystore operations run on a serial worker. */
final class PrivateNotes {
    private static final String PROVIDER="AndroidKeyStore",ALIAS="satr.notes.v1";
    private static final ExecutorService IO=Executors.newSingleThreadExecutor();
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static volatile PrivateNotes instance;
    private final Context app;
    private final SharedPreferences prefs;
    private final android.util.AtomicFile checkpoint,libraryCopy;
    private boolean sessionOpen,recovered;
    private static final String OPEN="session.open";
    private final SecretKey key;
    private volatile String text,library;
    private boolean scheduled,dirtyText,dirtyLibrary,warned,changed;
    private String notice="";
    private int ticket;
    /** Hears when a library change has really reached the disk, or failed to. Called on the main thread. */
    interface Receipt{void written(int ticket,boolean ok);}
    private static Receipt receipt;
    static void listen(Receipt r){receipt=r;}
    static void forget(Receipt r){if(receipt==r)receipt=null;}

    static PrivateNotes get(){return instance;}
    static void open(Context context,Runnable ready,Runnable unavailable){
        Context app=context.getApplicationContext();
        IO.execute(()->{
            try{
                if(instance==null)instance=new PrivateNotes(app);
                MAIN.post(ready);
            }catch(Exception e){MAIN.post(unavailable);}
        });
    }
    private PrivateNotes(Context c)throws Exception{
        app=c;
        prefs=app.getSharedPreferences("last_transcript",Context.MODE_PRIVATE);
        checkpoint=new android.util.AtomicFile(new java.io.File(app.getNoBackupFilesDir(),"draft.checkpoint"));
        libraryCopy=new android.util.AtomicFile(new java.io.File(app.getNoBackupFilesDir(),"library.checkpoint"));
        KeyStore ks=KeyStore.getInstance(PROVIDER);
        ks.load(null);
        if(ks.containsAlias(ALIAS)){
            key=(SecretKey)ks.getKey(ALIAS,null);
        }else{
            if(prefs.contains("v1.text")||prefs.contains("v1.library")
                ||checkpoint.getBaseFile().exists()||libraryCopy.getBaseFile().exists())throw new IOException();
            KeyGenerator gen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,PROVIDER);
            gen.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build());
            key=gen.generateKey();
        }
        // A keystore that cannot round-trip is unavailable, not evidence of damaged notes.
        if(!"satr".equals(decrypt("probe",encrypt("probe","satr"))))throw new IOException();
        SharedPreferences.Editor transaction=prefs.edit();
        text=load("text","",checkpoint,"checkpoint",transaction);
        recovered=(changed||prefs.getBoolean(OPEN,false))&&!text.isEmpty();
        library=load("library","[]",libraryCopy,"library.checkpoint",transaction);
        if((changed||prefs.contains("text")||prefs.contains("library"))&&!transaction.commit())throw new IOException();
        if(!libraryCopy.getBaseFile().exists()&&!"[]".equals(library))setLibrary(library);
    }
    /** Primary, then its encrypted copy. If both are unreadable, keep the bytes aside and open without them. */
    private String load(String field,String empty,android.util.AtomicFile copy,String copyField,SharedPreferences.Editor tx)throws Exception{
        try{
            if(!prefs.contains("v1."+field)&&!prefs.contains(field)&&copy.getBaseFile().exists())
                throw new IOException("Missing primary");
            return valid(field,restore(field,empty,tx));
        }catch(Exception damaged){
            if(prefs.contains(field))throw damaged;
            String stamp="damaged."+field+"."+System.currentTimeMillis(),value,saved=null;
            String primary=prefs.getString("v1."+field,null);
            if(primary!=null)tx.putString(stamp,primary);
            try{
                saved=new String(copy.readFully(),StandardCharsets.UTF_8);
                value=valid(field,decrypt(copyField,saved));
                if(notice.isEmpty()&&field.equals("library"))notice="repaired";
            }catch(Exception lost){
                if(saved!=null)tx.putString(stamp+".copy",saved);
                value=empty;
                notice="lost";
            }
            tx.putString("v1."+field,encrypt(field,value));
            changed=true;
            return value;
        }
    }
    private static String valid(String field,String value)throws Exception{
        if(field.equals("library"))new org.json.JSONArray(value);
        return value;
    }
    /** One-time report for the interface: empty, repaired or lost. */
    synchronized String takeNotice(){String n=notice;notice="";return n;}
    private String restore(String field,String empty,SharedPreferences.Editor tx)throws Exception{
        String encoded=prefs.getString("v1."+field,null);
        if(encoded!=null){
            String value=decrypt(field,encoded);
            if(prefs.contains(field))tx.remove(field);
            return value;
        }
        if(!prefs.contains(field))return empty;
        String old=prefs.getString(field,empty);
        String migrated=encrypt(field,old);
        if(!old.equals(decrypt(field,migrated)))throw new IOException();
        tx.putString("v1."+field,migrated).remove(field);
        return old;
    }
    private String encrypt(String field,String plain)throws Exception{
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,key);
        cipher.updateAAD(field.getBytes(StandardCharsets.UTF_8));
        byte[] iv=cipher.getIV(),body=cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
        if(iv.length!=12)throw new IOException();
        byte[] bytes=Arrays.copyOf(iv,iv.length+body.length);
        System.arraycopy(body,0,bytes,iv.length,body.length);
        return Base64.encodeToString(bytes,Base64.NO_WRAP);
    }
    private String decrypt(String field,String encoded)throws Exception{
        byte[] bytes=Base64.decode(encoded,Base64.NO_WRAP);
        if(bytes.length<28)throw new IOException();
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,bytes,0,12));
        cipher.updateAAD(field.getBytes(StandardCharsets.UTF_8));
        return new String(cipher.doFinal(bytes,12,bytes.length-12),StandardCharsets.UTF_8);
    }
    synchronized boolean takeRecovery(){
        if(!recovered)return false;
        recovered=false;
        prefs.edit().remove(OPEN).apply();
        return true;
    }
    /** The interrupted draft has been shown, so the next launch must not announce it again. */
    synchronized void acknowledge(){
        recovered=false;
        if(sessionOpen)session(false);
    }
    synchronized void session(boolean open){
        sessionOpen=open;
        dirtyText=true;
        queue();
    }
    private void saveCopy(android.util.AtomicFile file,String field,String value)throws Exception{
        byte[] data=encrypt(field,value).getBytes(StandardCharsets.UTF_8);
        java.io.FileOutputStream stream=file.startWrite();
        try{
            stream.write(data);
            file.finishWrite(stream);
        }catch(Exception e){
            file.failWrite(stream);
            throw e;
        }
    }
    String text(){return text;}
    String library(){return library;}
    synchronized void setText(String value){text=value;dirtyText=true;queue();}
    /** Returns a ticket. The listener gets it back once this value, or a newer one, is stored. */
    synchronized int setLibrary(String value){library=value;dirtyLibrary=true;queue();return ++ticket;}
    private void queue(){
        if(!scheduled){scheduled=true;IO.execute(this::write);}
    }
    private void write(){
        String t,l;
        boolean open;
        int number;
        synchronized(this){
            open=sessionOpen;
            number=ticket;
            t=dirtyText?text:null;l=dirtyLibrary?library:null;
            dirtyText=dirtyLibrary=scheduled=false;
        }
        try{
            SharedPreferences.Editor edit=prefs.edit();
            if(t!=null){
                if(t.isEmpty())checkpoint.delete();
                edit.putString("v1.text",encrypt("text",t)).putBoolean(OPEN,open);
            }
            if(l!=null)edit.putString("v1.library",encrypt("library",l));
            if(!edit.commit())throw new IOException();
            if(t!=null&&!t.isEmpty())saveCopy(checkpoint,"checkpoint",t);
            if(l!=null)saveCopy(libraryCopy,"library.checkpoint",l);
            warned=false;
            if(l!=null)MAIN.post(()->{if(receipt!=null)receipt.written(number,true);});
        }catch(Exception e){
            synchronized(this){dirtyText|=t!=null;dirtyLibrary|=l!=null;}
            if(l!=null)MAIN.post(()->{if(receipt!=null)receipt.written(number,false);});
            if(!warned){
                warned=true;
                MAIN.post(()->Toast.makeText(app,"تعذّر حفظ النص المشفّر. صدّر نسخة قبل الإغلاق.",Toast.LENGTH_LONG).show());
            }
            MAIN.postDelayed(()->{synchronized(this){if(dirtyText||dirtyLibrary)queue();}},2000);
        }
    }
}
