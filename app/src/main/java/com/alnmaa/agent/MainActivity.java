package com.alnmaa.agent;
import android.Manifest;
import android.app.*;
import android.app.role.RoleManager;
import android.content.pm.ResolveInfo;
import android.provider.Settings;
import android.os.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.AlarmClock;
import android.provider.ContactsContract;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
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
import org.json.JSONArray;
public class MainActivity extends Activity {
 EditText input; TextView status; static String agentToken = ""; boolean aiBusy = false, speechPending = false; private int commandGeneration=0; private static final ArrayDeque<String> reviewedSteps=new ArrayDeque<>(); private static long sequenceExpires=0; private String activeStep=null; private static String recentWhatsApp=""; private static long recentWhatsAppAt=0; Runnable pending; BroadcastReceiver receiver; String smsAction;
 private static final ArrayDeque<String> clarifications=new ArrayDeque<>();
 private static long clarificationExpires=0;
 private TextToSpeech tts; private boolean ttsReady=false, spokenTurn=false, resumed=false, followVoice=true;
 private String speechId=""; private boolean followAfterSpeech=false;
 private final Handler voiceHandler=new Handler(Looper.getMainLooper());
 @Override public void onCreate(Bundle b){super.onCreate(b); if(agentToken.isEmpty())agentToken=AgentSecrets.load(this); LinearLayout l=new LinearLayout(this); l.setOrientation(1); l.setPadding(24,64,24,24); l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL); l.setBackgroundColor(0xffeff5f2); TextView h=new TextView(this);h.setText("وكيل النماء الشخصي");h.setTextSize(27);h.setTextColor(0xff124739);l.addView(h);Button live=new Button(this);live.setText("Alnmaa Live — محادثة مستمرة");live.setOnClickListener(v->startActivity(new Intent(this,LiveVoiceActivity.class)));l.addView(live);Button aliases=new Button(this);aliases.setText("مسح أسماء التطبيقات المتعلّمة");aliases.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("مسح الأسماء المتعلّمة؟").setNegativeButton("إلغاء",null).setPositiveButton("مسح",(d,w)->{AppDirectory.clearAliases(this);say("تم مسح الأسماء المخصصة فقط.");}).show());l.addView(aliases);TextView info=new TextView(this);info.setText("V2.0 Live تجريبي — الأوامر التقليدية — اختر النماء مساعداً افتراضياً مرة واحدة. استدعِ المساعد من اختصار Android ليبدأ استقبال الصوت مباشرة. فتح التطبيقات والمنبه والاتصال وSMS المدعومة تعمل من هنا؛ إرسال الرسائل يتطلب التأكيد. الجلسة الصوتية مرئية ويمكن إيقافها؛ للمحادثة بالخلفية استخدم زر Alnmaa Live. عند ربط AI تُرسل أوامرك والسياق التوضيحي المؤقت عبر Cloudflare إلى Gemini لفهمها. لا ترسل معلومات حساسة. التنفيذ حسب إمكانيات Android.");l.addView(info);Button assistant=new Button(this);assistant.setText("تعيين النماء مساعداً افتراضياً");assistant.setOnClickListener(v->chooseAssistant());l.addView(assistant);Button lab=new Button(this);lab.setText("Screen Lab / مختبر الشاشة");l.addView(lab);lab.setOnClickListener(v->startActivity(new Intent(this,ScreenLabActivity.class)));input=new EditText(this);input.setHint("اضبط المنبه الساعة 7 صباحا");l.addView(input);Button voice=new Button(this);voice.setText("أمر صوتي");l.addView(voice);voice.setOnClickListener(v->requestVoice());Button stop=new Button(this);stop.setText("إيقاف المساعد");stop.setOnClickListener(v->stopAssistant());l.addView(stop);Switch follow=new Switch(this);follow.setText("متابعة الحوار صوتياً داخل الجلسة");follow.setChecked(true);follow.setOnCheckedChangeListener((v,on)->{followVoice=on;if(!on){followAfterSpeech=false;voiceHandler.removeCallbacksAndMessages(null);}});l.addView(follow);Button lang=new Button(this);lang.setText("لغة التعرف الصوتي");lang.setOnClickListener(v->voiceLanguage());l.addView(lang);Button config=new Button(this);config.setText("ربط الذكاء الاصطناعي — AGENT_TOKEN");l.addView(config);config.setOnClickListener(v->configureAI());Button run=new Button(this);run.setText("نفّذ بالذكاء الاصطناعي");l.addView(run);run.setOnClickListener(v->{spokenTurn=false;cancelSpeechOutput();askAI(input.getText().toString());});Button local=new Button(this);local.setText("نفّذ الأمر المكتوب");l.addView(local);Button next=new Button(this);next.setText("متابعة الخطوة التالية");next.setOnClickListener(v->reviewNextStep());l.addView(next);Button cancel=new Button(this);cancel.setText("إلغاء الخطوات المتبقية");cancel.setOnClickListener(v->{clearSequence();resetAssistantCommand();say("أُلغيت الخطوات المتبقية.");});l.addView(cancel);local.setOnClickListener(v->{if(!aiBusy){spokenTurn=false;cancelSpeechOutput();routeVoice(input.getText().toString());}});status=new TextView(this);status.setTextSize(18);l.addView(status);TextView examples=new TextView(this);examples.setText("أمثلة:\nاتصل بمحمد\nحطلي منبه الساعة 6:30 الصبح\nابعت SMS لمحمد: سأصل بعد قليل\nاستخدم اسماً مطابقاً لجهات الاتصال أو رقماً مباشراً.");l.addView(examples);ScrollView sc=new ScrollView(this);sc.addView(l);setContentView(sc);initSpeechOutput();}
 void chooseAssistant(){
  try{
   if(Build.VERSION.SDK_INT>=29){
    RoleManager roles=getSystemService(RoleManager.class);
    if(roles!=null&&roles.isRoleAvailable(RoleManager.ROLE_ASSISTANT)){
     if(roles.isRoleHeld(RoleManager.ROLE_ASSISTANT)){say("النماء هو المساعد الافتراضي. جرّب اختصار المساعد في Android.");return;}
     startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT),21);return;
    }
   }
   startActivity(new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS));
  }catch(Exception e){say("اختر تطبيق المساعد من إعدادات التطبيقات الافتراضية في Android.");}
 }
 void voiceLanguage(){
  String[] names={"العربية (سوريا)","English (US)","لغة الهاتف"};
  String[] values={"ar-SY","en-US","device"};
  new AlertDialog.Builder(this).setTitle("لغة التعرف الصوتي").setItems(names,(d,w)->{
   getSharedPreferences("voice_options",MODE_PRIVATE).edit().putString("locale",values[w]).apply();say("تم اختيار "+names[w]);
  }).setNegativeButton("إلغاء",null).show();
 }
 void resetAssistantCommand(){
  commandGeneration++;aiBusy=false;pending=null;activeStep=null;spokenTurn=false;cancelSpeechOutput();input.setText("");
 }
 void onActionLaunched(){}
 void clearSequence(){reviewedSteps.clear();sequenceExpires=0;activeStep=null;}
 boolean hasSequence(){
  if(SystemClock.elapsedRealtime()>=sequenceExpires){clearSequence();return false;}
  return !reviewedSteps.isEmpty();
 }
 void actionLaunched(){
  if(activeStep!=null&&hasSequence()&&activeStep.equals(reviewedSteps.peekFirst())){
   reviewedSteps.removeFirst();activeStep=null;
   if(!reviewedSteps.isEmpty())Toast.makeText(this,"استدعِ المساعد وقل تابع الخطوة التالية.",Toast.LENGTH_LONG).show();
   else clearSequence();
  }
  onActionLaunched();
 }
 boolean continuationCommand(String command){
  String normalized=alarmWords(command).toLowerCase(Locale.ROOT);
  return Arrays.asList("تابع الخطوه التاليه","الخطوه التاليه","كمل الخطوه التاليه","continue next step","next step").contains(normalized);
 }
 String describeStep(JSONObject p)throws Exception{
  String action=required(p,"action",40);
  switch(action){
   case "open_app":return "فتح "+required(p,"app",100);
   case "web_search":return "بحث: "+required(p,"query",500);
   case "map_search":return "خرائط: "+required(p,"query",500);
   case "dial":return "تجهيز الاتصال بـ "+required(p,"recipient",120);
   case "compose_sms":case "compose_whatsapp":return (action.equals("compose_sms")?"مسودة SMS":"مسودة واتساب")+" إلى "+required(p,"recipient",120)+": "+required(p,"text",1000);
   case "share_text":return "مشاركة نص: "+required(p,"text",1000);
   case "show_alarms":return "عرض المنبهات";
   case "set_timer":{
    Object raw=p.get("seconds");if(!(raw instanceof Number))throw new IllegalArgumentException();
    int seconds=p.getInt("seconds");if(((Number)raw).doubleValue()!=seconds||seconds<1||seconds>86400)throw new IllegalArgumentException();
    return "مؤقت "+seconds+" ثانية";
   }
   case "set_alarm":{
    Object hh=p.get("hour"),mm=p.get("minute");if(!(hh instanceof Number)||!(mm instanceof Number))throw new IllegalArgumentException();
    int h=p.getInt("hour"),m=p.getInt("minute");
    if(((Number)hh).doubleValue()!=h||((Number)mm).doubleValue()!=m||h<0||h>23||m<0||m>59)throw new IllegalArgumentException();
    LocalDate date=LocalDate.parse(required(p,"date",10));LocalDateTime now=LocalDateTime.now();
    LocalDateTime next=now.toLocalDate().atTime(h,m);if(!next.isAfter(now))next=next.plusDays(1);
    if(!date.equals(next.toLocalDate()))throw new IllegalArgumentException();
    return "منبه "+date+" "+String.format(Locale.ROOT,"%02d:%02d",h,m);
   }
   default:throw new IllegalArgumentException();
  }
 }
 void reviewSequence(JSONObject plan){
  clearSequence();
  try{
   JSONArray steps=plan.getJSONArray("steps");if(steps.length()<2||steps.length()>6)throw new IllegalArgumentException();
   final ArrayDeque<String> checked=new ArrayDeque<>();
   StringBuilder summary=new StringBuilder();
   for(int i=0;i<steps.length();i++){
    JSONObject step=steps.getJSONObject(i);
    summary.append(i+1).append(". ").append(describeStep(step)).append("\n\n");
    checked.add(step.toString());
   }
   final int generation=commandGeneration;
   new AlertDialog.Builder(this).setTitle("مراجعة خطة التنفيذ")
    .setMessage(summary+"بعد كل خطوة، استدعِ المساعد وقل تابع الخطوة التالية. لا إرسال تلقائي.")
    .setNegativeButton("إلغاء",null).setPositiveButton("اعتماد الخطة",(d,w)->{
     if(generation!=commandGeneration||isFinishing()||isDestroyed())return;
     reviewedSteps.addAll(checked);sequenceExpires=SystemClock.elapsedRealtime()+300000;
     reviewNextStep();
    }).show();
  }catch(Exception e){say("خطة متعددة غير صالحة؛ لم يُنفذ شيء.");}
 }
 void reviewNextStep(){
  if(aiBusy||speechPending){say("يوجد أمر قيد الاستماع أو المعالجة.");return;}
  if(!hasSequence()){say("لا توجد خطوات معتمدة متبقية.");return;}
  try{
   final String step=reviewedSteps.peekFirst();
   final JSONObject p=new JSONObject(step);
   final String description=describeStep(p);
   resetAssistantCommand();
   final int generation=commandGeneration;
   new AlertDialog.Builder(this).setTitle("تنفيذ الخطوة التالية").setMessage(description)
    .setNegativeButton("إلغاء",null).setPositiveButton("تنفيذ",(d,w)->{
     KeyguardManager guard=getSystemService(KeyguardManager.class);
     if(generation!=commandGeneration||isFinishing()||isDestroyed()||guard==null||guard.isKeyguardLocked()||!hasSequence()||!step.equals(reviewedSteps.peekFirst()))return;
     activeStep=step;handleAI(p);
    }).show();
  }catch(Exception e){clearSequence();say("لم تعد الخطة صالحة؛ اطلبها من جديد.");}
 }
 void requestVoice(){
  if(LiveVoiceService.running){startActivity(new Intent(this,LiveVoiceActivity.class));return;}
  if(speechPending||aiBusy){say("يوجد أمر قيد التنفيذ أو الاستماع.");return;}
  KeyguardManager k=getSystemService(KeyguardManager.class);
  if(k==null||k.isKeyguardLocked()){say("افتح قفل الهاتف أولاً.");return;}
  cancelSpeechOutput();spokenTurn=false;
  try{
   Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
   i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
   String lang=getSharedPreferences("voice_options",MODE_PRIVATE).getString("locale","ar-SY");
   i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"device".equals(lang)?Locale.getDefault().toLanguageTag():lang);
   i.putExtra(RecognizerIntent.EXTRA_PROMPT,"كيف فيني ساعدك؟");
   i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1);
   speechPending=true;say("عم استمع...");startActivityForResult(i,9);
  }catch(Exception e){speechPending=false;say("تعذر فتح خدمة التعرف الصوتي؛ جرّب لغة أخرى أو اكتب الأمر.");}
 }
 String appName(String x){return alarmWords(x).toLowerCase(Locale.ROOT);}
 String compactAppName(String x){return appName(x).replaceAll("[\\p{P}\\p{Z}\\s]","");}
 String knownAppPackage(String name){return AppDirectory.knownPackage(name);}
 boolean isWhatsAppPackage(String pkg){return "com.whatsapp".equals(pkg)||"com.whatsapp.w4b".equals(pkg);}
 void noteWhatsAppLaunch(String pkg){
  if(isWhatsAppPackage(pkg)){recentWhatsApp=pkg;recentWhatsAppAt=SystemClock.elapsedRealtime();}
  else{recentWhatsApp="";recentWhatsAppAt=0;}
 }
 String recentWhatsAppHint(){
  long age=SystemClock.elapsedRealtime()-recentWhatsAppAt;
  return age>=0&&age<120000&&isWhatsAppPackage(recentWhatsApp)?recentWhatsApp:"";
 }
 boolean tryOpenApp(String raw){
  String wanted=AppNameMatcher.simpleOpen(raw);
  return !wanted.isEmpty()&&openNamedApp(wanted,true);
 }
 boolean openNamedApp(String wanted,boolean allowPicker){
  AppDirectory.Match match=AppDirectory.find(this,wanted,knownAppPackage(wanted));
  if(match.entries.isEmpty()&&!allowPicker)return false;
  clearClarifications();
  if(match.exact&&match.entries.size()==1){openDirectoryEntry(match.entries.get(0));return true;}
  showAppChoices(wanted,match.entries.isEmpty()?AppDirectory.list(this):match.entries,match.entries.isEmpty());
  return true;
 }
 void showAppChoices(String wanted,List<AppDirectory.Entry> entries,boolean all){
  if(entries.isEmpty()){say("لم أجد تطبيقات متاحة للفتح.");return;}
  final int generation=commandGeneration;
  String[] labels=new String[entries.size()];
  for(int i=0;i<labels.length;i++)labels[i]=entries.get(i).label+" ("+entries.get(i).pkg+")";
  AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle(all?"اختر التطبيق المقصود بـ "+wanted:"أي تطبيق تقصد؟ — "+wanted)
   .setItems(labels,(dialog,i)->{
    if(generation!=commandGeneration||isFinishing()||isDestroyed())return;
    KeyguardManager guard=getSystemService(KeyguardManager.class);
    if(guard==null||guard.isKeyguardLocked())return;
    AppDirectory.Entry entry=entries.get(i);AppDirectory.remember(this,wanted,entry);openDirectoryEntry(entry);
   }).setNegativeButton("إلغاء",null);
  if(!all)builder.setNeutralButton("كل التطبيقات",(dialog,w)->{if(generation==commandGeneration&&!isFinishing()&&!isDestroyed())showAppChoices(wanted,AppDirectory.list(this),true);});
  builder.show();say("اختر التطبيق مرة واحدة، وسأتذكر الاسم الذي تستخدمه.");
 }
 void openDirectoryEntry(AppDirectory.Entry entry){
  KeyguardManager guard=getSystemService(KeyguardManager.class);
  if(isFinishing()||isDestroyed()||guard==null||guard.isKeyguardLocked()){say("افتح قفل الهاتف أولاً.");return;}
  try{
   startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(entry.pkg,entry.activity.activityInfo.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   noteWhatsAppLaunch(entry.pkg);say("تم طلب فتح "+entry.label);actionLaunched();
  }catch(Exception e){say("تعذر فتح التطبيق.");}
 }
 boolean isStopCommand(String raw){
  String x=alarmWords(raw==null?"":raw).toLowerCase(Locale.ROOT);
  return Arrays.asList("وقف","توقف","خلص","وقف المساعد","ايقاف","اغلق","اغلق المساعد","سكر المساعد","الغاء","الغي","stop","cancel","close assistant","stop assistant").contains(x);
 }
 void stopAssistant(){
  if(LiveVoiceService.running)startService(new Intent(this,LiveVoiceService.class).setAction(LiveVoiceService.STOP));
  clearSequence();clearClarifications();resetAssistantCommand();recentWhatsApp="";recentWhatsAppAt=0;
  if(speechPending){speechPending=false;finishActivity(9);}
  say("تم إيقاف جلسة المساعد وإلغاء الخطوات المتبقية.");
  if(this instanceof AssistEntryActivity||this instanceof QuickVoiceActivity)finish();
 }

 void routeVoice(String raw){
  if(isStopCommand(raw)){stopAssistant();return;}
  if(aiBusy)return;
  if(raw==null||raw.trim().isEmpty()){say("لم يصل أمر.");return;}
  if(!agentToken.isEmpty()){askAI(raw);return;}
  if(tryOpenApp(raw))return;
  say("لفهم الأوامر بحرية، اربط AI أولاً.");configureAI();
 }
 void configureAI(){
  EditText secret=new EditText(this);
  secret.setSingleLine(true);secret.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
  secret.setHint("AGENT_TOKEN");
  new AlertDialog.Builder(this).setTitle("ربط AI").setMessage("أدخل المفتاح الذي أنشأته في Cloudflare. يُحفظ مشفراً بمفتاح Android Keystore على هذا الهاتف إذا نجح التخزين. لا ترسله لأحد.").setView(secret).setNegativeButton("إلغاء",null).setPositiveButton("حفظ على الهاتف",(d,w)->{String t=secret.getText().toString();if(t.length()<32||t.contains("\n")||t.contains("\r")){say("المفتاح يجب أن يتكون من 32 حرفاً على الأقل.");return;}agentToken=t;say(AgentSecrets.save(this,t)?"حُفظ المفتاح مشفراً على الهاتف. لم يُختبر الاتصال بعد.":"تعذر التخزين المشفر؛ المفتاح متاح لهذه الجلسة فقط.");}).setNeutralButton("فصل AI",(d,w)->{stopService(new Intent(this,LiveVoiceService.class));agentToken="";AgentSecrets.clear(this);say("تم فصل AI.");}).show();
 }
 void askAI(String raw){
  if(isStopCommand(raw)){stopAssistant();return;}
  if(aiBusy)return;
  String command=raw==null?"":raw.trim();
  if(continuationCommand(command)){reviewNextStep();return;}
  if(command.isEmpty()||command.length()>600){say("اكتب أمراً بطول لا يتجاوز 600 حرف.");return;}
  clearSequence();
  String simple=AppNameMatcher.simpleOpen(command);
  if(!simple.isEmpty()&&openNamedApp(simple,agentToken.isEmpty()))return;
  if(agentToken.isEmpty()){configureAI();return;}
  final String token=agentToken;
  final JSONArray prior=clarificationHistory();
  final int generation=++commandGeneration;
  aiBusy=true;say("عم أفهم طلبك بالذكاء الاصطناعي...");
  new Thread(()->{
   HttpURLConnection c=null;
   try{
    ZonedDateTime now=ZonedDateTime.now();
    JSONObject body=new JSONObject().put("command",command).put("now",now.toLocalDateTime().toString()).put("zone",now.getZone().getId()).put("plan_version",3).put("clarifications",prior);
    String recent=recentWhatsAppHint();if(!recent.isEmpty())body.put("recent_app","com.whatsapp.w4b".equals(recent)?"WhatsApp Business":"WhatsApp");
    c=(HttpURLConnection)new URL("https://alnmaa-agent-ai.alkhair025.workers.dev/interpret").openConnection();
    c.setInstanceFollowRedirects(false);c.setRequestMethod("POST");c.setConnectTimeout(15000);c.setReadTimeout(35000);c.setDoOutput(true);
    c.setRequestProperty("Authorization","Bearer "+token);c.setRequestProperty("Content-Type","application/json");
    try(OutputStream o=c.getOutputStream()){o.write(body.toString().getBytes(StandardCharsets.UTF_8));}
    int code=c.getResponseCode();
    if(code!=200){String error=code==401?"المفتاح غير صحيح":code==503?"السيرفر غير مجهز":code==429?"بلغت حد الاستخدام":"السيرفر لم يفسر الطلب (HTTP "+code+")";runOnUiThread(()->{if(generation!=commandGeneration)return;aiBusy=false;if(!isFinishing()&&!isDestroyed())say(error);});return;}
    ByteArrayOutputStream out=new ByteArrayOutputStream();
    try(InputStream in=c.getInputStream()){byte[] buf=new byte[1024];int n;while((n=in.read(buf))!=-1){if(out.size()+n>8192)throw new IOException("Too large");out.write(buf,0,n);}}
    JSONObject plan=new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));
    runOnUiThread(()->{if(generation!=commandGeneration)return;aiBusy=false;if(!isFinishing()&&!isDestroyed()&&token.equals(agentToken))acceptAI(command,plan);});
   }catch(Exception e){runOnUiThread(()->{if(generation!=commandGeneration)return;aiBusy=false;if(!isFinishing()&&!isDestroyed())say("تعذر الاتصال بالذكاء الاصطناعي أو قراءة النتيجة.");});}
   finally{if(c!=null)c.disconnect();}
  }).start();
 }
 static void clearClarifications(){clarifications.clear();clarificationExpires=0;}
 JSONArray clarificationHistory(){
  if(SystemClock.elapsedRealtime()>=clarificationExpires)clearClarifications();
  JSONArray a=new JSONArray();
  for(String t:clarifications)try{a.put(new JSONObject(t));}catch(Exception ignored){}
  return a;
 }
 void acceptAI(String command,JSONObject plan){
  String action=plan.optString("action","");
  if(action.equals("clarify")||action.equals("reply")||action.equals("unsupported")){
   Object raw=plan.opt("message");int limit=action.equals("reply")?1000:300;
   if(!(raw instanceof String)||((String)raw).trim().isEmpty()||((String)raw).length()>limit){
    clearClarifications();say("رد غير صالح من السيرفر.");return;
   }
   String message=((String)raw).trim();
   String named=AppNameMatcher.simpleOpen(command);
   if(!named.isEmpty()&&("clarify".equals(action)||"unsupported".equals(action))){openNamedApp(named,true);return;}
   if(action.equals("clarify")){
    try{
     clarificationHistory();
     while(clarifications.size()>=2)clarifications.removeFirst();
     clarifications.addLast(new JSONObject().put("command",command).put("question",message).toString());
     clarificationExpires=SystemClock.elapsedRealtime()+180000;
    }catch(Exception e){clearClarifications();}
   }else clearClarifications();
   say(message);
   if(spokenTurn)speakResponse(message,!action.equals("unsupported"));
   return;
  }
  clearClarifications();
  handleAI(plan);
 }
 private void initSpeechOutput(){
  tts=new TextToSpeech(this,result->voiceHandler.post(()->{
   if(isDestroyed()||tts==null)return;
   ttsReady=result==TextToSpeech.SUCCESS;
   if(ttsReady)tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){
    @Override public void onStart(String id){}
    @Override public void onDone(String id){voiceHandler.post(()->{
     if(!id.equals(speechId))return;
     boolean follow=followAfterSpeech;speechId="";followAfterSpeech=false;
     if(follow&&followVoice&&resumed&&hasWindowFocus()&&!aiBusy&&!speechPending&&!isFinishing()&&!isDestroyed()){
      final int generation=commandGeneration;
      voiceHandler.postDelayed(()->{if(generation==commandGeneration&&followVoice&&resumed&&hasWindowFocus()&&!aiBusy&&!speechPending&&!isFinishing()&&!isDestroyed())requestVoice();},400);
     }
    });}
    @Override public void onError(String id){voiceHandler.post(()->{if(id.equals(speechId)){speechId="";followAfterSpeech=false;}});}
   });
  }));
 }
 private void cancelSpeechOutput(){
  speechId="";followAfterSpeech=false;voiceHandler.removeCallbacksAndMessages(null);
  if(tts!=null)try{tts.stop();}catch(Exception ignored){}
 }
 private void speakResponse(String message,boolean allowFollow){
  if(!ttsReady||tts==null||!resumed||!hasWindowFocus()||isFinishing()||isDestroyed())return;
  KeyguardManager guard=getSystemService(KeyguardManager.class);
  if(guard==null||guard.isKeyguardLocked())return;
  cancelSpeechOutput();
  String preferred=getSharedPreferences("voice_options",MODE_PRIVATE).getString("locale","ar-SY");
  Locale locale="device".equals(preferred)?Locale.getDefault():Locale.forLanguageTag(preferred);
  // Prefer an embedded voice. If there is no local voice, retain the visible answer.
  try{
   Set<Voice> voices=tts.getVoices();Voice chosen=null;
   if(voices!=null)for(Voice candidate:voices){
    if(candidate.isNetworkConnectionRequired()||!candidate.getLocale().getLanguage().equals(locale.getLanguage()))continue;
    if(chosen==null||candidate.getLocale().equals(locale))chosen=candidate;
    if(candidate.getLocale().equals(locale))break;
   }
   if(chosen==null||tts.setVoice(chosen)!=TextToSpeech.SUCCESS)return;
   speechId=UUID.randomUUID().toString();followAfterSpeech=allowFollow;
   if(tts.speak(message,TextToSpeech.QUEUE_FLUSH,null,speechId)!=TextToSpeech.SUCCESS){speechId="";followAfterSpeech=false;}
  }catch(Exception e){speechId="";followAfterSpeech=false;}
 }
 @Override protected void onResume(){super.onResume();resumed=true;}
 @Override protected void onPause(){resumed=false;cancelSpeechOutput();super.onPause();}
 void handleAI(JSONObject plan){
  String action=plan.optString("action","");
  if(action.equals("sequence")){reviewSequence(plan);return;}
  if(action.equals("clarify")||action.equals("unsupported")){say(plan.optString("message","لم أفهم الأمر."));return;}
  if(!action.equals("set_alarm")){
   try{dispatchIntent(plan,action);}catch(Exception e){say("تعذر تنفيذ الطلب أو أن الإجراء غير متاح على الهاتف.");}
   return;
  }
  KeyguardManager guard=getSystemService(KeyguardManager.class);
  if(guard==null||guard.isKeyguardLocked()){say("افتح قفل الهاتف أولاً.");return;}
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
 String required(JSONObject p,String key,int max)throws Exception{
  Object raw=p.get(key);
  if(!(raw instanceof String))throw new IllegalArgumentException();
  String value=(String)raw;
  if(value.trim().isEmpty()||value.length()>max)throw new IllegalArgumentException();
  return value;
 }
 void launch(Intent i,String message){
  try{KeyguardManager guard=getSystemService(KeyguardManager.class);if(isFinishing()||isDestroyed()||guard==null||guard.isKeyguardLocked()){say("افتح قفل الهاتف أولاً.");return;}startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));say(message);actionLaunched();}catch(Exception e){say("لا يوجد تطبيق متاح لتنفيذ هذا الإجراء.");}
 }
 void dispatchIntent(JSONObject p,String action)throws Exception{
  KeyguardManager k=getSystemService(KeyguardManager.class);
  if(k==null||k.isKeyguardLocked()||isFinishing()||isDestroyed()){say("افتح قفل الهاتف أولاً.");return;}
  switch(action){
   case "open_app":openNamedApp(required(p,"app",100),true);break;
   case "web_search":{
    Uri uri=Uri.parse("https://www.google.com/search").buildUpon().appendQueryParameter("q",required(p,"query",500)).build();
    launch(new Intent(Intent.ACTION_VIEW,uri),"تم طلب فتح نتائج البحث.");break;
   }
   case "map_search":{
    Uri uri=Uri.parse("geo:0,0?q="+Uri.encode(required(p,"query",500)));
    launch(new Intent(Intent.ACTION_VIEW,uri),"تم طلب فتح البحث في الخرائط.");break;
   }
   case "dial":{
    String who=required(p,"recipient",120);
    resolve(who,num->launch(new Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",num,null)),"تم تجهيز الرقم للاتصال. اضغط اتصال للتأكيد."));
    break;
   }
   case "compose_whatsapp":{
    String who=required(p,"recipient",120),msg=required(p,"text",1000);
    resolve(who,num->prepareWhatsAppDraft(num,msg));break;
   }
   case "compose_sms":{
    String who=required(p,"recipient",120),msg=required(p,"text",1000);
    resolve(who,num->{
     Intent i=new Intent(Intent.ACTION_SENDTO,Uri.fromParts("smsto",num,null));i.putExtra("sms_body",msg);
     launch(i,"تم طلب فتح مسودة الرسالة؛ لم يتم إرسالها.");
    });break;
   }
   case "share_text":{
    Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_TEXT,required(p,"text",1000));
    launch(Intent.createChooser(i,"اختر تطبيق المشاركة"),"تم فتح المشاركة؛ لم يُرسل أو يُنشر شيء.");break;
   }
   case "set_timer":{
    Object raw=p.get("seconds");if(!(raw instanceof Number))throw new IllegalArgumentException();
    int seconds=p.getInt("seconds");
    if(((Number)raw).doubleValue()!=seconds||seconds<1||seconds>86400)throw new IllegalArgumentException();
    Intent i=new Intent(AlarmClock.ACTION_SET_TIMER);i.putExtra(AlarmClock.EXTRA_LENGTH,seconds);i.putExtra(AlarmClock.EXTRA_SKIP_UI,true);
    launch(i,"تم طلب بدء مؤقت لمدة "+seconds+" ثانية. تحقق من تطبيق الساعة.");break;
   }
   case "show_alarms":launch(new Intent(AlarmClock.ACTION_SHOW_ALARMS),"تم طلب عرض المنبهات.");break;
   default:say("فهم الطلب لا يعني أن تنفيذه متاح؛ هذا الإجراء غير مدعوم.");
  }
 }
 void prepareWhatsAppDraft(String number,String message){
  if(isFinishing()||isDestroyed())return;
  KeyguardManager guard=getSystemService(KeyguardManager.class);
  if(guard==null||guard.isKeyguardLocked()){say("افتح قفل الهاتف أولاً.");return;}
  String n=digits(number).replaceAll("[ ()-]","");
  if(n.startsWith("00"))n="+"+n.substring(2);
  if(!n.matches("\\+[1-9][0-9]{6,14}")){
   say("أحتاج رقم واتساب بالصيغة الدولية مع رمز الدولة. لم أخمّن رمز الدولة.");return;
  }
  final String international=n.substring(1);
  final String displayNumber=n;
  List<String> packages=new ArrayList<>();
  Intent list=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
  for(ResolveInfo r:getPackageManager().queryIntentActivities(list,0)){
   if(r.activityInfo!=null&&isWhatsAppPackage(r.activityInfo.packageName)&&!packages.contains(r.activityInfo.packageName))packages.add(r.activityInfo.packageName);
  }
  if(packages.isEmpty()){say("لم أجد واتساب مثبتاً.");return;}
  String recent=recentWhatsAppHint();
  if(packages.size()==1)reviewWhatsAppDraft(packages.get(0),displayNumber,international,message);
  else if(packages.contains(recent))reviewWhatsAppDraft(recent,displayNumber,international,message);
  else new AlertDialog.Builder(this).setTitle("أي واتساب تريد؟")
    .setItems(new String[]{"WhatsApp","WhatsApp Business"},(d,w)->reviewWhatsAppDraft(w==0?"com.whatsapp":"com.whatsapp.w4b",displayNumber,international,message))
    .setNegativeButton("إلغاء",null).show();
 }
 void reviewWhatsAppDraft(String pkg,String displayNumber,String international,String message){
  final int generation=commandGeneration;
  new AlertDialog.Builder(this).setTitle("مراجعة مسودة واتساب")
   .setMessage(("com.whatsapp.w4b".equals(pkg)?"WhatsApp Business":"WhatsApp")+"\n"+displayNumber+"\n\n"+message+"\n\nستفتح المسودة فقط، والإرسال من داخل واتساب.")
   .setNegativeButton("إلغاء",null)
   .setPositiveButton("فتح المسودة",(d,w)->{
    if(generation!=commandGeneration||isFinishing()||isDestroyed())return;
    KeyguardManager k=getSystemService(KeyguardManager.class);if(k==null||k.isKeyguardLocked())return;
    Uri link=Uri.parse("https://wa.me/").buildUpon().appendPath(international).appendQueryParameter("text",message).build();
    noteWhatsAppLaunch(pkg);
    launch(new Intent(Intent.ACTION_VIEW,link).setPackage(pkg),"تم طلب فتح مسودة واتساب. لم تُرسل الرسالة.");
   }).show();
 }
 void say(String s){status.setText(s);}
 @Override protected void onActivityResult(int r,int c,Intent d){
  super.onActivityResult(r,c,d);
  if(r==21){say(c==RESULT_OK?"تم اختيار النماء. جرّب اختصار المساعد.":"لم يؤكد النظام اختيار المساعد.");return;}
  if(r!=9||!speechPending)return;
  speechPending=false;
  if(c!=RESULT_OK||d==null){say("لم يصل نص من الميكروفون. جرّب أمر صوتي مرة أخرى.");return;}
  ArrayList<String> a=d.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
  if(a==null||a.isEmpty()||a.get(0)==null||a.get(0).trim().isEmpty()){say("لم أفهم أي كلام؛ جرّب لغة التعرف الصوتي.");return;}
  String command=a.get(0).trim();spokenTurn=true;input.setText(command);routeVoice(command);
 }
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
 void setAlarm(int h,int n){try{Intent i=new Intent(AlarmClock.ACTION_SET_ALARM);i.putExtra(AlarmClock.EXTRA_HOUR,h);i.putExtra(AlarmClock.EXTRA_MINUTES,n);i.putExtra(AlarmClock.EXTRA_SKIP_UI,true);startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));say("تم إرسال طلب ضبط المنبه عند "+String.format(Locale.ROOT,"%02d:%02d",h,n)+"؛ تحقق من تطبيق الساعة.");actionLaunched();}catch(Exception e){say("تعذر ضبط المنبه.");}}
 interface NumberAction{void accept(String n);}
 void resolve(String who,NumberAction a){
  String n=digits(who).replaceAll("[ ()-]","");
  if(n.matches("\\+?[0-9]{7,15}")){a.accept(n);return;}
  final int generation=commandGeneration;
  withPermission(Manifest.permission.READ_CONTACTS,()->{
   if(generation!=commandGeneration||isFinishing()||isDestroyed())return;
   KeyguardManager guard=getSystemService(KeyguardManager.class);
   if(guard==null||guard.isKeyguardLocked()){say("افتح قفل الهاتف أولاً.");return;}
   if(AppNameMatcher.norm(who).length()<2){say("اذكر اسم جهة الاتصال أو رقمها.");return;}
   Map<String,String> exact=new LinkedHashMap<>(),candidates=new LinkedHashMap<>();
   Map<String,Integer> scores=new HashMap<>();
   String[] cols={ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,ContactsContract.CommonDataKinds.Phone.NUMBER};
   try(Cursor c=getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,cols,null,null,null)){
    if(c!=null)while(c.moveToNext()){
     String name=c.getString(0),raw=c.getString(1);if(name==null||raw==null)continue;
     String number=digits(raw).replaceAll("[ ()-]","");if(!number.matches("\\+?[0-9]{7,15}"))continue;
     String label=name+" — "+number;int score=AppNameMatcher.score(who,name);
     if(score==0){exact.putIfAbsent(number,label);continue;}
     for(String word:name.split("\\s+")){int partial=AppNameMatcher.score(who,word);if(partial<=3)score=Math.min(score,Math.max(2,partial+1));}
     if(score<AppNameMatcher.NONE&&(!scores.containsKey(number)||score<scores.get(number))){scores.put(number,score);candidates.put(number,label);}
    }
   }catch(Exception e){say("تعذر قراءة جهات الاتصال.");return;}
   if(exact.size()==1){a.accept(exact.keySet().iterator().next());return;}
   List<String> numbers=new ArrayList<>(exact.isEmpty()?candidates.keySet():exact.keySet());
   Map<String,String> display=exact.isEmpty()?candidates:exact;
   if(exact.isEmpty())numbers.sort(Comparator.comparingInt((String x)->scores.get(x)).thenComparing(display::get));
   if(numbers.isEmpty()){say("لم أجد جهة اتصال قريبة من الاسم. اذكر جزءاً آخر من الاسم أو الرقم.");return;}
   final List<String> choices=numbers.size()>12?new ArrayList<>(numbers.subList(0,12)):numbers;
   String[] labels=new String[choices.size()];for(int i=0;i<labels.length;i++)labels[i]=display.get(choices.get(i));
   new AlertDialog.Builder(this).setTitle("تأكد من جهة الاتصال").setItems(labels,(dialog,i)->{
    KeyguardManager k=getSystemService(KeyguardManager.class);
    if(generation==commandGeneration&&!isFinishing()&&!isDestroyed()&&k!=null&&!k.isKeyguardLocked())a.accept(choices.get(i));
   }).setNegativeButton("إلغاء",null).show();
  });
 }
 void send(String num,String msg){try{SmsManager sm=getSystemService(SmsManager.class);if(sm==null){say("خدمة SMS غير متاحة");return;}if(sm.divideMessage(msg).size()!=1){say("الرسالة طويلة؛ النسخة التجريبية تدعم جزءاً واحداً فقط.");return;}smsAction=getPackageName()+".SMS."+UUID.randomUUID();receiver=new BroadcastReceiver(){public void onReceive(Context c,Intent i){say(getResultCode()==RESULT_OK?"أكد النظام إرسال الرسالة (ليس استلامها).":"فشل إرسال الرسالة: "+getResultCode());unregisterReceiver(this);receiver=null;}};if(Build.VERSION.SDK_INT>=33)registerReceiver(receiver,new IntentFilter(smsAction),Context.RECEIVER_NOT_EXPORTED);else registerReceiver(receiver,new IntentFilter(smsAction));PendingIntent pi=PendingIntent.getBroadcast(this,0,new Intent(smsAction).setPackage(getPackageName()),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_ONE_SHOT);sm.sendTextMessage(num,null,msg,pi,null);say("طلب الإرسال قيد التحقق...");}catch(Exception e){if(receiver!=null){try{unregisterReceiver(receiver);}catch(Exception ignored){}receiver=null;}say("تعذر إرسال الرسالة: تحقق من الإذن والشريحة.");}}
 @Override protected void onDestroy(){cancelSpeechOutput();if(tts!=null){tts.shutdown();tts=null;}if(receiver!=null){try{unregisterReceiver(receiver);}catch(Exception ignored){}}super.onDestroy();}
}
