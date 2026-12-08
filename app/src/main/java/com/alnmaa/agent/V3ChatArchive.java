package com.alnmaa.agent;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import org.json.JSONObject;
import org.json.JSONArray;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.text.DateFormat;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Opt-in, private local encrypted journal. Never records raw PCM, screenshots or credentials
 * from runtime configuration. Stored conversation text may itself be sensitive.
 * One serial IO worker keeps encryption and disk writes off the audio/UI path. */
final class V3ChatArchive {
 private static final String PREF="v3_chat_history",ALIAS="alnmaa_chat_history_v3";
 private static final int MAX_FILES=50,MAX_BYTES=1024*1024,MAX_DETAIL=8000;
 private static final String SUFFIX=".journal";
 private static final ExecutorService IO=Executors.newSingleThreadExecutor();
 private static final Handler MAIN=new Handler(Looper.getMainLooper());
 private static volatile String status="";
 private final Context context;
 private final String id;
 private final long start=SystemClock.elapsedRealtime();
 private boolean full=false;
 private V3ChatArchive(Context c,String id){context=c.getApplicationContext();this.id=id;}
 static boolean enabled(Context c){return c.getSharedPreferences(PREF,Context.MODE_PRIVATE).getBoolean("enabled",false);}
 static void setEnabled(Context c,boolean v){c.getSharedPreferences(PREF,Context.MODE_PRIVATE).edit().putBoolean("enabled",v).apply();}
 static String status(){return status;}
 static V3ChatArchive begin(Context c,String id,String mode){
  if(!enabled(c))return null;
  V3ChatArchive a=new V3ChatArchive(c,id);
  status="";
  String version="unknown";
  try{version=c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionName;}catch(Exception ignored){}
  a.record("session_start","version="+version+"; mode="+mode+"; model=Gemini Live; diagnostic timestamps are device-local observations");
  return a;
 }
 private static File dir(Context c){return new File(c.getNoBackupFilesDir(),"v3-chat-history");}
 private static File[] archives(Context c){
  File[] f=dir(c).listFiles((d,n)->n.matches("[0-9a-fA-F-]{36}"+java.util.regex.Pattern.quote(SUFFIX)));
  return f==null?new File[0]:f;
 }
 private static boolean validId(String id){try{return UUID.fromString(id).toString().equals(id);}catch(Exception e){return false;}}
 private static SecretKey key(boolean create)throws Exception{
  KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
  if(ks.containsAlias(ALIAS))return (SecretKey)ks.getKey(ALIAS,null);
  if(!create)throw new IOException("key unavailable");
  KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
  g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
   .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
   .setRandomizedEncryptionRequired(true).build());
  return g.generateKey();
 }
 private static byte[] encrypt(String id,String data)throws Exception{
  Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key(true));
  c.updateAAD(id.getBytes(StandardCharsets.UTF_8));byte[] iv=c.getIV(),enc=c.doFinal(data.getBytes(StandardCharsets.UTF_8));
  byte[] b=new byte[iv.length+enc.length];System.arraycopy(iv,0,b,0,iv.length);System.arraycopy(enc,0,b,iv.length,enc.length);
  return (Base64.encodeToString(b,Base64.NO_WRAP)+"\n").getBytes(StandardCharsets.US_ASCII);
 }
 private static String decrypt(String id,String line)throws Exception{
  byte[] b=Base64.decode(line,Base64.NO_WRAP);if(b.length<28)throw new IOException("short record");
  Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,b,0,12));
  c.updateAAD(id.getBytes(StandardCharsets.UTF_8));return new String(c.doFinal(b,12,b.length-12),StandardCharsets.UTF_8);
 }
 void record(String kind,String detail){
  if(detail==null)return;
  final long wall=System.currentTimeMillis(),elapsed=SystemClock.elapsedRealtime()-start;
  final String safe=detail.length()>MAX_DETAIL?detail.substring(0,MAX_DETAIL)+" [truncated]":detail;
  IO.execute(()->{
   if(full)return;
   try{
    File d=dir(context);if(!d.isDirectory()&&!d.mkdirs())throw new IOException("directory");
    File f=new File(d,id+SUFFIX);
    if(!f.exists()&&archives(context).length>=MAX_FILES){full=true;status="سجل الدردشات ممتلئ؛ احذف دردشة قديمة قبل بدء جلسة أخرى.";return;}
    String json=new JSONObject().put("time_ms",wall).put("elapsed_ms",elapsed).put("kind",kind).put("detail",safe).toString();
    byte[] encrypted=encrypt(id,json);
    if(f.length()+encrypted.length>MAX_BYTES-1024){
     byte[] stop=encrypt(id,new JSONObject().put("time_ms",wall).put("elapsed_ms",elapsed).put("kind","limit").put("detail","Archive size limit reached; subsequent events not saved.").toString());
     if(f.length()+stop.length<=MAX_BYTES)append(f,stop);
     full=true;status="بلغت الدردشة حد الحفظ؛ الأحداث التالية غير محفوظة.";return;
    }
    append(f,encrypted);
   }catch(Exception e){full=true;status="تعذر حفظ سجل الدردشة المشفّر؛ قد يكون ناقصاً.";}
  });
 }
 private static void append(File f,byte[] data)throws IOException{
  try(FileOutputStream out=new FileOutputStream(f,true)){out.write(data);out.getFD().sync();}
 }
 /** No raw tool arguments. Include only allowlisted semantic fields, not configuration or screen data. */
 void tool(String callId,String name,JSONObject args){
  StringBuilder b=new StringBuilder(callId+" | "+name);
  if(args!=null)try{
   JSONObject selected=new JSONObject();
   String[] keys=switch(name){
    case "open_app" -> new String[]{"app"};
    case "open_contact" -> new String[]{"recipient","destination"};
    case "live_navigate" -> new String[]{"operation","value"};
    case "live_write_draft" -> new String[]{"text"};
    case "prepare_attachment" -> new String[]{"kind"};
    case "propose_screen_button" -> new String[]{"label"};
    case "choose_visible_chat" -> new String[]{"choice"};
    case "start_timer" -> new String[]{"seconds"};
    default -> new String[0];
   };
   for(String k:keys){Object v=args.opt(k);if(v instanceof String&&((String)v).length()<=1000)selected.put(k,v);}
   if("run_whatsapp_steps".equals(name)||"submit_phone_task_v3".equals(name)){
    JSONArray input=args.optJSONArray("steps"),out=new JSONArray();
    if(input!=null)for(int i=0;i<Math.min(input.length(),8);i++){
     JSONObject s=input.optJSONObject(i);if(s==null)continue;
     String action=s.optString("action",""),value=s.optString("value","");
     if(Arrays.asList("open_business","open_app","open_chat","chat","tab","write","append","back","home","scroll","click","send_current").contains(action)&&value.length()<=1000)
      out.put(new JSONObject().put("action",action).put("value",value));
    }
    selected.put("steps",out);
   }
   if(selected.length()>0)b.append(" | ").append(selected);
  }catch(Exception ignored){}
  record("gemini_tool",b.toString());
 }
 static final class Summary {
  final String id,title;final long modified;
  Summary(String id,String title,long modified){this.id=id;this.title=title;this.modified=modified;}
  String label(){return title+"\n"+DateFormat.getDateTimeInstance().format(new Date(modified));}
 }
 private static List<JSONObject> read(Context c,String id)throws Exception{
  if(!validId(id))throw new IOException("invalid ID");
  File f=new File(dir(c),id+SUFFIX);if(!f.isFile()||f.length()>MAX_BYTES)throw new IOException("missing or oversized archive");
  List<JSONObject> records=new ArrayList<>();
  try(BufferedReader reader=new BufferedReader(new InputStreamReader(new FileInputStream(f),StandardCharsets.US_ASCII))){
   String line;while((line=reader.readLine())!=null){
    if(line.isEmpty())continue;
    try{records.add(new JSONObject(decrypt(id,line)));}
    catch(Exception e){
     records.add(new JSONObject().put("kind","archive_warning").put("detail","An encrypted record could not be read; report may be incomplete."));break;
    }
   }
  }
  return records;
 }
 static void list(Context c,Consumer<List<Summary>> done){
  Context app=c.getApplicationContext();IO.execute(()->{
   File[] all=archives(app);Arrays.sort(all,Comparator.comparingLong(File::lastModified).reversed());
   List<Summary> list=new ArrayList<>();
   for(File f:all){
    String id=f.getName().substring(0,f.getName().length()-SUFFIX.length()),title="دردشة محفوظة";
    try{for(JSONObject e:read(app,id))if("user".equals(e.optString("kind"))){
      title=e.optString("detail").replaceAll("[\\r\\n]+"," ").trim();
      if(title.length()>64)title=title.substring(0,64)+"…";break;
    }}catch(Exception ignored){title="دردشة تعذر قراءتها";}
    list.add(new Summary(id,title,f.lastModified()));
   }
   MAIN.post(()->done.accept(list));
  });
 }
 static void report(Context c,String id,Consumer<String> done){
  Context app=c.getApplicationContext();IO.execute(()->{
   String result;
   try{
    StringBuilder b=new StringBuilder("ALNMAA AGENT — CHAT / QA REPORT\nSession: "+id+"\nVoice text is automatic transcription, not original audio. Tool requests are not proof of execution. No raw audio/screens or configuration credentials included.\n\n");
    for(JSONObject e:read(app,id)){
     b.append('[').append(e.optLong("time_ms",-1)).append(" | +").append(e.optLong("elapsed_ms",-1)).append("ms] ").append(e.optString("kind")).append('\n').append(e.optString("detail")).append("\n\n");
    }
    result=b.toString();
   }catch(Exception e){result="";}
   String report=result;MAIN.post(()->done.accept(report));
  });
 }
 static void loadHistory(Context c,String id,Consumer<V3HistoryContext> done){
  Context app=c.getApplicationContext();IO.execute(()->{
   V3HistoryContext result=null;
   try{List<LiveConversation.Message> messages=new ArrayList<>();
    for(JSONObject e:read(app,id)){
     String kind=e.optString("kind");
     if("user".equals(kind)||"assistant".equals(kind))messages.add(new LiveConversation.Message("user".equals(kind),e.optString("detail")));
    }
    V3HistoryContext h=new V3HistoryContext(id,messages);if(!h.empty())result=h;
   }catch(Exception ignored){}
   V3HistoryContext loaded=result;MAIN.post(()->done.accept(loaded));
  });
 }
 static void delete(Context c,String id,Consumer<Boolean> done){
  Context app=c.getApplicationContext();IO.execute(()->{
   boolean ok=validId(id)&&new File(dir(app),id+SUFFIX).delete();MAIN.post(()->done.accept(ok));
  });
 }
}
