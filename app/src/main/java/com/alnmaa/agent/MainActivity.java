package com.alnmaa.agent;
import android.Manifest;
import android.app.*;
import android.os.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.AlarmClock;
import android.provider.ContactsContract;
import android.speech.RecognizerIntent;
import android.telephony.SmsManager;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.regex.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import org.json.JSONObject;
public class MainActivity extends Activity {
 EditText input; TextView status; static String agentToken = ""; boolean aiBusy = false; Runnable pending; BroadcastReceiver receiver; String smsAction;
 @Override public void onCreate(Bundle b){super.onCreate(b); LinearLayout l=new LinearLayout(this); l.setOrientation(1); l.setPadding(24,64,24,24); l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL); l.setBackgroundColor(0xffeff5f2); TextView h=new TextView(this);h.setText("وكيل النماء الشخصي");h.setTextSize(27);h.setTextColor(0xff124739);l.addView(h);TextView info=new TextView(this);info.setText("V0.2 — الذكاء الاصطناعي للمنبه فقط. الاتصال وSMS متاحان بالوضع المحلي. النص في وضع AI يُرسل إلى Cloudflare؛ لا تدخل بيانات حساسة.");l.addView(info);Button lab=new Button(this);lab.setText("Screen Lab / مختبر الشاشة");l.addView(lab);lab.setOnClickListener(v->startActivity(new Intent(this,ScreenLabActivity.class)));input=new EditText(this);input.setHint("اضبط المنبه الساعة 7 صباحا");l.addView(input);Button voice=new Button(this);voice.setText("أمر صوتي");l.addView(voice);voice.setOnClickListener(v->{try{Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"ar-SY");startActivityForResult(i,9);}catch(Exception e){say("الإملاء الصوتي غير متاح؛ اكتب الأمر.");}});Button config=new Button(this);config.setText("ربط الذكاء الاصطناعي — AGENT_TOKEN");l.addView(config);config.setOnClickListener(v->configureAI());Button run=new Button(this);run.setText("نفّذ بالذكاء الاصطناعي");l.addView(run);run.setOnClickListener(v->askAI(input.getText().toString()));Button local=new Button(this);local.setText("تنفيذ محلي (الأوامر المحددة)");l.addView(local);local.setOnClickListener(v->{if(!aiBusy)execute(input.getText().toString());});status=new TextView(this);status.setTextSize(18);l.addView(status);TextView examples=new TextView(this);examples.setText("أمثلة:\nاتصل بمحمد\nحطلي منبه الساعة 6:30 الصبح\nابعت SMS لمحمد: سأصل بعد قليل\nاستخدم اسماً مطابقاً لجهات الاتصال أو رقماً مباشراً.");l.addView(examples);ScrollView sc=new ScrollView(this);sc.addView(l);setContentView(sc);}
 void configureAI(){
  EditText secret=new EditText(this);
  secret.setSingleLine(true);secret.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
  secret.setHint("AGENT_TOKEN");
  new AlertDialog.Builder(this).setTitle("ربط AI").setMessage("أدخل المفتاح الذي أنشأته في Cloudflare. يبقى في ذاكرة التطبيق لهذه الجلسة فقط. لا ترسله لأحد.").setView(secret).setNegativeButton("إلغاء",null).setPositiveButton("حفظ للجلسة",(d,w)->{String t=secret.getText().toString();if(t.length()<32||t.contains("\n")||t.contains("\r")){say("المفتاح يجب أن يتكون من 32 حرفاً على الأقل.");return;}agentToken=t;say("حُفظ المفتاح لهذه الجلسة. لم يُختبر الاتصال بعد.");}).setNeutralButton("فصل AI",(d,w)->{agentToken="";say("تم فصل AI.");}).show();
 }
 void askAI(String raw){
  if(aiBusy)return;
  if(agentToken.isEmpty()){configureAI();return;}
  String command=raw.trim();
  if(command.isEmpty()||command.length()>600){say("اكتب أمراً بطول لا يتجاوز 600 حرف.");return;}
  final String token=agentToken;
  aiBusy=true;say("عم أفهم طلبك بالذكاء الاصطناعي...");
  new Thread(()->{
   HttpURLConnection c=null;
   try{
    ZonedDateTime now=ZonedDateTime.now();
    JSONObject body=new JSONObject().put("command",command).put("now",now.toLocalDateTime().toString()).put("zone",now.getZone().getId());
    c=(HttpURLConnection)new URL("https://alnmaa-agent-ai.alkhair025.workers.dev/").openConnection();
    c.setInstanceFollowRedirects(false);c.setRequestMethod("POST");c.setConnectTimeout(15000);c.setReadTimeout(35000);c.setDoOutput(true);
    c.setRequestProperty("Authorization","Bearer "+token);c.setRequestProperty("Content-Type","application/json");
    try(OutputStream o=c.getOutputStream()){o.write(body.toString().getBytes(StandardCharsets.UTF_8));}
    int code=c.getResponseCode();
    if(code!=200){String error=code==401?"المفتاح غير صحيح":code==503?"السيرفر غير مجهز":code==429?"بلغت حد الاستخدام":"السيرفر لم يفسر الطلب (HTTP "+code+")";runOnUiThread(()->{aiBusy=false;if(!isFinishing()&&!isDestroyed())say(error);});return;}
    ByteArrayOutputStream out=new ByteArrayOutputStream();
    try(InputStream in=c.getInputStream()){byte[] buf=new byte[1024];int n;while((n=in.read(buf))!=-1){if(out.size()+n>8192)throw new IOException("Too large");out.write(buf,0,n);}}
    JSONObject plan=new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));
    runOnUiThread(()->{aiBusy=false;if(!isFinishing()&&!isDestroyed()&&token.equals(agentToken))handleAI(plan);});
   }catch(Exception e){runOnUiThread(()->{aiBusy=false;if(!isFinishing()&&!isDestroyed())say("تعذر الاتصال بالذكاء الاصطناعي أو قراءة النتيجة.");});}
   finally{if(c!=null)c.disconnect();}
  }).start();
 }
 void handleAI(JSONObject plan){
  String action=plan.optString("action","");
  if(action.equals("clarify")||action.equals("unsupported")){say(plan.optString("message","لم أفهم الأمر."));return;}
  if(!action.equals("set_alarm")){say("إجراء غير مسموح.");return;}
  try{
   Object hh=plan.get("hour"),mm=plan.get("minute");
   if(!(hh instanceof Number)||!(mm instanceof Number))throw new IllegalArgumentException();
   int h=plan.getInt("hour"),m=plan.getInt("minute");
   if(((Number)hh).doubleValue()!=h||((Number)mm).doubleValue()!=m||h<0||h>23||m<0||m>59)throw new IllegalArgumentException();
   LocalDate day=LocalDate.parse(plan.getString("date"));LocalDateTime now=LocalDateTime.now();
   LocalDateTime next=now.toLocalDate().atTime(h,m);if(!next.isAfter(now))next=next.plusDays(1);
   if(!next.toLocalDate().equals(day)){say("فهمت موعدك، لكن تطبيق الساعة يسمح حالياً بأقرب حدوث فقط، لذلك لم أضبط منبهاً بتاريخ خاطئ.");return;}
   setAlarm(h,m);
  }catch(Exception e){say("نتيجة الذكاء الاصطناعي غير صالحة؛ لم أضبط منبهاً.");}
 }
 void say(String s){status.setText(s);}
 @Override protected void onActivityResult(int r,int c,Intent d){super.onActivityResult(r,c,d);if(r==9&&c==RESULT_OK&&d!=null){ArrayList<String> a=d.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);if(a!=null&&!a.isEmpty()){input.setText(a.get(0));if(agentToken.isEmpty())execute(a.get(0));else askAI(a.get(0));}}}
 void withPermission(String p,Runnable action){if(checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED){action.run();return;}pending=action;requestPermissions(new String[]{p},8);}
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==8){Runnable a=pending;pending=null;if(g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED&&a!=null)a.run();else say("لم يتم التنفيذ: الإذن غير ممنوح.");}}
 String digits(String s){StringBuilder b=new StringBuilder();for(char c:s.toCharArray()){int d=Character.digit(c,10);b.append(d>=0?(char)('0'+d):c);}return b.toString();}
 String alarmWords(String s){return digits(s).replaceAll("[\\p{M}\\u0640]","").replace('أ','ا').replace('إ','ا').replace('آ','ا').replace('ة','ه').replace('ى','ي').replaceAll("[؟?!،.]+$","").replaceAll("\\s+"," ").trim();}
 void execute(String raw){String s=digits(raw.trim());String a=alarmWords(s);Matcher m;
 if(a.matches("^(?:غير|عدل|بدل|اخر|قدم)(?:لي| لي)?\\s+(?:موعد\\s+)?(?:المنبه|منبه)(?:\\s.*)?$")){new AlertDialog.Builder(this).setTitle("تعديل منبه موجود").setMessage("نظام Android لا يوفر تعديل وقت المنبه الموجود مباشرة. يمكنك فتح المنبهات لتعديله، أو طلب ضبط منبه جديد دون إلغاء القديم.").setNegativeButton("إلغاء",null).setPositiveButton("عرض المنبهات",(d,w)->{try{startActivity(new Intent(AlarmClock.ACTION_SHOW_ALARMS));say("تم فتح المنبهات؛ لم أغيّر أي منبه.");}catch(Exception e){say("تعذر فتح المنبهات.");}}).show();say("فهمت أنك تريد تعديل منبه موجود، وليس إضافة منبه جديد.");return;}
 m=Pattern.compile("^(?:اضبط|ضبط|ظبط|حط|اعمل|سوي|اضف|ضيف|شغل|صحيني|فيقني)(?:لي| لي)?\\s+(?:(?:المنبه|منبه)(?:\\s+جديد)?\\s+)?(?:(?:علي|عال|ع|علي الساعه)\\s*)?(?:الساعه\\s+)?(\\d{1,2})(?::(\\d{1,2}))?\\s*(صباحا|الصبح|صباح|مساء|المسا|بالليل|عصرا)?$").matcher(a);
 if(m.matches()){int h=Integer.parseInt(m.group(1)),n=m.group(2)==null?0:Integer.parseInt(m.group(2));String period=m.group(3);if(period!=null){if(h<1||h>12){say("ساعة غير صحيحة");return;}h=h%12+((period.equals("مساء")||period.equals("المسا")||period.equals("بالليل")||period.equals("عصرا"))?12:0);}if(h>23||n>59){say("وقت غير صحيح");return;}final int hour=h,minute=n;if(period==null&&hour>=1&&hour<=12){new AlertDialog.Builder(this).setTitle("صباحاً أم مساءً؟").setItems(new String[]{"صباحاً","مساءً"},(d,w)->setAlarm(hour%12+(w==1?12:0),minute)).setNegativeButton("إلغاء",null).show();say("حدد الفترة لتجنب ضبط منبه في وقت غير مقصود.");return;}setAlarm(hour,minute);return;}

 m=Pattern.compile("^(?:اتصل|دق)\\s+(?:ب|على\\s+)?(.+)$").matcher(s);if(m.matches()){String who=m.group(1).trim();resolve(who,num->withPermission(Manifest.permission.CALL_PHONE,()->{try{startActivity(new Intent(Intent.ACTION_CALL,Uri.fromParts("tel",num,null)));say("تم طلب الاتصال؛ لم نتحقق من الرد.");}catch(Exception e){say("تعذر الاتصال");}}));return;}
 m=Pattern.compile("^(?:ابعت|ابعث|أرسل|ارسل)\\s+(?:SMS|sms|رسالة نصية)\\s+ل?(.+?)\\s*[:：]\\s*(.+)$",Pattern.DOTALL).matcher(s);if(m.matches()){String who=m.group(1).trim(),msg=m.group(2);resolve(who,num->withPermission(Manifest.permission.SEND_SMS,()->new AlertDialog.Builder(this).setTitle("تأكيد إرسال SMS").setMessage(num+"\n"+msg).setNegativeButton("إلغاء",null).setPositiveButton("إرسال",(d,w)->send(num,msg)).show()));return;}say("الأمر غير مدعوم حالياً. استخدم أحد الأمثلة.");}
 void setAlarm(int h,int n){try{Intent i=new Intent(AlarmClock.ACTION_SET_ALARM);i.putExtra(AlarmClock.EXTRA_HOUR,h);i.putExtra(AlarmClock.EXTRA_MINUTES,n);i.putExtra(AlarmClock.EXTRA_SKIP_UI,true);startActivity(i);say("تم إرسال طلب ضبط المنبه عند "+String.format(Locale.ROOT,"%02d:%02d",h,n)+"؛ تحقق من تطبيق الساعة.");}catch(Exception e){say("تعذر ضبط المنبه.");}}
 interface NumberAction{void accept(String n);}
 void resolve(String who,NumberAction a){String n=who.replaceAll("[ ()-]", "");if(n.matches("\\+?[0-9]{7,15}")){a.accept(n);return;}withPermission(Manifest.permission.READ_CONTACTS,()->{Set<String> numbers=new LinkedHashSet<>();String[] cols={ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,ContactsContract.CommonDataKinds.Phone.NUMBER};try(Cursor c=getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,cols,ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME+" = ?",new String[]{who},null)){if(c!=null)while(c.moveToNext()){String x=digits(c.getString(1)).replaceAll("[ ()-]", "");if(x.matches("\\+?[0-9]{7,15}"))numbers.add(x);}}catch(Exception e){say("تعذر قراءة جهات الاتصال");return;}if(numbers.size()!=1){say(numbers.isEmpty()?"لم أجد اسماً مطابقاً؛ اكتب الرقم أو الاسم الكامل.":"أكثر من رقم مطابق؛ اكتب الرقم المطلوب.");return;}a.accept(numbers.iterator().next());});}
 void send(String num,String msg){try{SmsManager sm=getSystemService(SmsManager.class);if(sm==null){say("خدمة SMS غير متاحة");return;}if(sm.divideMessage(msg).size()!=1){say("الرسالة طويلة؛ النسخة التجريبية تدعم جزءاً واحداً فقط.");return;}smsAction=getPackageName()+".SMS."+UUID.randomUUID();receiver=new BroadcastReceiver(){public void onReceive(Context c,Intent i){say(getResultCode()==RESULT_OK?"أكد النظام إرسال الرسالة (ليس استلامها).":"فشل إرسال الرسالة: "+getResultCode());unregisterReceiver(this);receiver=null;}};if(Build.VERSION.SDK_INT>=33)registerReceiver(receiver,new IntentFilter(smsAction),Context.RECEIVER_NOT_EXPORTED);else registerReceiver(receiver,new IntentFilter(smsAction));PendingIntent pi=PendingIntent.getBroadcast(this,0,new Intent(smsAction).setPackage(getPackageName()),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_ONE_SHOT);sm.sendTextMessage(num,null,msg,pi,null);say("طلب الإرسال قيد التحقق...");}catch(Exception e){if(receiver!=null){try{unregisterReceiver(receiver);}catch(Exception ignored){}receiver=null;}say("تعذر إرسال الرسالة: تحقق من الإذن والشريحة.");}}
 @Override protected void onDestroy(){if(receiver!=null){try{unregisterReceiver(receiver);}catch(Exception ignored){}}super.onDestroy();}
}
