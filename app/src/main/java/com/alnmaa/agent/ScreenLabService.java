package com.alnmaa.agent;
import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.*;
import android.graphics.PixelFormat;
import android.os.*;
import android.view.*;
import android.view.accessibility.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import org.json.*;

public class ScreenLabService extends AccessibilityService {
 static ScreenLabService active;
 private final Handler h=new Handler(Looper.getMainLooper());
 private final Runnable expiry=()->stopSession();
 private String target="";
 private long until=0, serial=0;
 private boolean directNavigation=false;
 private String directSessionId="";
 void revokeDirectNavigation(){if(directNavigation)stopSession();}
 private boolean directAllowed(String liveId){
  return directNavigation&&LiveControlPreferences.allowed(this,target)&&!directSessionId.isEmpty()&&directSessionId.equals(liveId)&&liveId.equals(LiveVoiceService.navigationSessionId())&&session();
 }
 private static final long DIRECT_SCOPE_MS=60000L;
 private boolean voicePending=false, planVoice=false, planBusy=false;
 private LinearLayout panel, choices;
 private TextView status;
 private WindowManager wm;
 private static final int MAX_NODES=350,MAX_RESULTS=48;
 static boolean allowed(String pkg,String own){
  if(pkg==null||pkg.equals(own)||pkg.equals("android"))return false;
  String p=pkg.toLowerCase(Locale.ROOT);
  return !(p.startsWith("com.android.settings")||p.contains("systemui")||p.contains("permissioncontroller")||p.contains("packageinstaller")||p.contains("launcher")||p.contains("bank")||p.contains("wallet")||p.contains("payment")||p.contains("authenticator")||p.contains("password"));
 }
 @Override protected void onServiceConnected(){super.onServiceConnected();active=this;}
 @Override public void onAccessibilityEvent(AccessibilityEvent e){ /* No observation on background events. */ }
 @Override public void onInterrupt(){stopSession();}
 @Override public boolean onUnbind(Intent i){stopSession();if(active==this)active=null;return super.onUnbind(i);}
 @Override public void onDestroy(){stopSession();if(active==this)active=null;super.onDestroy();}
 boolean begin(String pkg,String label){return begin(pkg,label,false);}
 boolean begin(String pkg,String label,boolean direct){
  stopSession();if(!allowed(pkg,getPackageName()))return false;
  target=pkg;
  // Direct navigation is local, bound to the foreground application and a revocable global opt-in.
  if(direct&&!LiveControlPreferences.allowed(this,pkg)){stopSession();return false;}
  directSessionId=direct?LiveVoiceService.navigationSessionId():"";
  if(direct&&directSessionId.isEmpty()){stopSession();return false;}
  directNavigation=direct;
  long duration=direct?DIRECT_SCOPE_MS:120000L;
  until=SystemClock.elapsedRealtime()+duration;
  try{
   wm=(WindowManager)getSystemService(WINDOW_SERVICE);
   panel=new LinearLayout(this);panel.setOrientation(1);panel.setPadding(12,8,12,8);panel.setBackgroundColor(0xffe5f4eb);
   status=new TextView(this);status.setTextColor(0xff123a2b);status.setText("Screen Lab • "+label+(direct?"\nتنقّل مباشر محدود • 5 دقائق":"\nLocal only • 2 min"));panel.addView(status);
   LinearLayout row=new LinearLayout(this);
   Button scan=new Button(this);scan.setText("Read / اقرأ");scan.setOnClickListener(v->scanLater());row.addView(scan,new LinearLayout.LayoutParams(0,-2,1));
   Button stop=new Button(this);stop.setText("Stop / إيقاف");stop.setOnClickListener(v->{if(direct)LiveControlPreferences.setEnabled(this,false);stopSession();});row.addView(stop,new LinearLayout.LayoutParams(0,-2,1));panel.addView(row);
   if(!direct){Button voice=new Button(this);voice.setText("🎙 أمر صوتي / Voice");voice.setOnClickListener(v->startVoice(false));panel.addView(voice);}
   if(direct){scan.setVisibility(View.GONE);stop.setText("إيقاف التنقّل العام");status.setText("التنقّل المباشر • "+label+"\nاطلب الأمر من المحادثة الحالية");}
   if(!direct&&(calculator()||genericNavigationAllowed())){Button task=new Button(this);task.setText(calculator()?"AI Task / مهمة حسابية":"تنقّل ذكي داخل التطبيق");task.setOnClickListener(v->startVoice(true));panel.addView(task);TextView note=new TextView(this);note.setText(calculator()?"AI: sends your spoken command and standard calculator symbols.":"تنقّل ذكي: راجع أسماء الأزرار قبل إرسالها إلى AI؛ ثم أكد الضغطة المقترحة. لا إجراءات حساسة.");panel.addView(note);}
   ScrollView sc=new ScrollView(this);choices=new LinearLayout(this);choices.setOrientation(1);sc.addView(choices);panel.addView(sc,new LinearLayout.LayoutParams(-1,dp(130)));sc.setVisibility(View.GONE);choices.setTag(sc);
   WindowManager.LayoutParams lp=new WindowManager.LayoutParams(Math.min(dp(340),getResources().getDisplayMetrics().widthPixels),-2,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
   lp.gravity=Gravity.TOP|Gravity.CENTER_HORIZONTAL;
   if(direct)panel.setVisibility(View.GONE);
   wm.addView(panel,lp);h.postDelayed(expiry,duration);return true;
  }catch(Exception e){stopSession();return false;}
 }
 int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
 void stopSession(){
  h.removeCallbacksAndMessages(null);target="";until=0;serial++;voicePending=false;planVoice=false;planBusy=false;directNavigation=false;directSessionId="";
  if(wm!=null&&panel!=null)try{wm.removeView(panel);}catch(Exception ignored){}
  panel=null;choices=null;status=null;wm=null;
 }
 boolean session(){
  KeyguardManager k=(KeyguardManager)getSystemService(KEYGUARD_SERVICE);
  if(target.isEmpty()||SystemClock.elapsedRealtime()>=until||k==null||k.isKeyguardLocked()||(directNavigation&&!LiveControlPreferences.allowed(this,target))){stopSession();return false;}return true;
 }
 AccessibilityNodeInfo root(){
  if(!session())return null;
  AccessibilityNodeInfo r=getRootInActiveWindow();
  if(r==null)return null;
  if(r.getPackageName()==null||!target.contentEquals(r.getPackageName())||blocked(r)){r.recycle();return null;}
  return r;
 }
 boolean blocked(AccessibilityNodeInfo n){return n.isPassword()||n.isEditable()||(Build.VERSION.SDK_INT>=34&&n.isAccessibilityDataSensitive());}
 String label(AccessibilityNodeInfo n){
  if(blocked(n)||!n.isVisibleToUser()||!n.isEnabled()||!n.isClickable())return "";
  CharSequence text=n.getContentDescription();
  if(text==null||text.length()==0)text=n.getText();
  if(text==null||text.length()>80)return "";
  String s=text.toString().trim();return s.contains("\n")?"":s;
 }
 static class Item{final int[] path;final String label;final String id;final String cls;Item(int[] p,String l,AccessibilityNodeInfo n){path=p;label=l;id=n.getViewIdResourceName();cls=String.valueOf(n.getClassName());}}
 void collect(AccessibilityNodeInfo n,int[] path,List<Item> out,int[] budget){
  if(budget[0]++>=MAX_NODES||path.length>16||out.size()>=MAX_RESULTS||blocked(n))return;
  String l=label(n);if(!l.isEmpty())out.add(new Item(path,l,n));
  for(int i=0;i<n.getChildCount()&&budget[0]<MAX_NODES&&out.size()<MAX_RESULTS;i++){
   AccessibilityNodeInfo c=n.getChild(i);if(c==null)continue;
   int[] next=Arrays.copyOf(path,path.length+1);next[path.length]=i;
   try{collect(c,next,out,budget);}finally{c.recycle();}
  }
 }
 void clearChoices(){if(choices!=null){choices.removeAllViews();((View)choices.getTag()).setVisibility(View.GONE);}}
 void startVoice(boolean planning){
  if(!session()||voicePending||planBusy)return;
  if(planning&&((!calculator()&&!genericNavigationAllowed())||MainActivity.agentToken.isEmpty())){status.setText("اربط الذكاء الاصطناعي من الواجهة الرئيسية أولاً / Configure AI first");return;}
  serial++;planVoice=planning;
  // Explicit tap only; never listen in the background.
  clearChoices();voicePending=true;
  try{
   panel.setVisibility(View.GONE);
   Intent i=new Intent(this,ScreenVoiceActivity.class).putExtra("session",serial).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
   startActivity(i);
  }catch(Exception e){voicePending=false;panel.setVisibility(View.VISIBLE);status.setText("تعذر فتح الإدخال الصوتي / Voice unavailable");}
 }
 boolean validVoiceSession(long id){return id==serial&&voicePending&&session();}
 void voiceResult(long id,String text){
  if(!validVoiceSession(id))return;
  boolean planning=planVoice;voicePending=false;planVoice=false;panel.setVisibility(View.VISIBLE);
  if(text==null||text.trim().isEmpty()||text.length()>200){status.setText("لم يتم استقبال أمر صوتي / No speech");return;}
  if(Arrays.asList("وقف","توقف","خلص","اغلق","اغلق المساعد","وقف المساعد","ايقاف","stop","cancel").contains(normalize(text))){stopSession();return;}
  status.setText(planning?"عم أخطط للمهمة...":"مطابقة الأمر مع أزرار التطبيق...");
  if(planning){planBusy=true;h.postDelayed(()->{if(calculator())requestPlan(id,text,0);else reviewNavigationInput(id,text,0);},450);}else h.postDelayed(()->matchVoice(id,text,0),450);
 }
 String normalize(String value){
  String x=value.toLowerCase(Locale.ROOT).replaceAll("[\\p{M}\\u0640]","")
   .replace('أ','ا').replace('إ','ا').replace('آ','ا').replace('ة','ه').replace('ى','ي');
  StringBuilder out=new StringBuilder();
  for(char c:x.toCharArray()){int d=Character.digit(c,10);out.append(d>=0?(char)('0'+d):c);}
  return out.toString().replaceAll("[؟?!،.]+$","").replaceAll("\\s+"," ").trim();
 }
 String requestedLabel(String text){
  String x=normalize(text);
  String[] prefixes={"اضغط على ","اكبس على ","اضغط ","اكبس ","افتح ","اختار ","اختر ","click on ","tap on ","click ","tap ","open ","select "};
  for(String p:prefixes)if(x.startsWith(p))return x.substring(p.length()).trim();
  return x;
 }
 void matchVoice(long id,String text,int retry){
  if(id!=serial||!session()||voicePending)return;
  AccessibilityNodeInfo r=root();
  if(r==null){
   if(retry<3){h.postDelayed(()->matchVoice(id,text,retry+1),300);return;}
   status.setText("ارجع للتطبيق المختار ثم أعد الأمر. لم يتم الضغط.");
   return;
  }
  List<Item> items=new ArrayList<>();
  try{collect(r,new int[0],items,new int[]{0});}finally{r.recycle();}
  String wanted=requestedLabel(text);
  List<Item> matches=new ArrayList<>();
  if(!wanted.isEmpty())for(Item item:items)if(normalize(item.label).equals(wanted))matches.add(item);
  clearChoices();
  if(matches.size()!=1){status.setText(matches.isEmpty()?"لم أجد زرّاً مطابقاً. قل اسمه كما يظهر بعد Read.":"أكثر من زر مطابق؛ استخدم Read لاختيار الزر. ");return;}
  Item item=matches.get(0);
  status.setText("الزر المطلوب: "+item.label+"\nConfirm the selected control");
  Button yes=new Button(this);yes.setAllCaps(false);yes.setText("تأكيد الضغط / Confirm: "+item.label);
  yes.setOnClickListener(v->{if(id!=serial||!session())return;clearChoices();status.setText("Checking selected control...");h.postDelayed(()->{if(id==serial)click(item);},220);});
  choices.addView(yes);
  Button no=new Button(this);no.setText("إلغاء / Cancel");no.setOnClickListener(v->{clearChoices();status.setText("تم الإلغاء / Cancelled");});choices.addView(no);
  ((View)choices.getTag()).setVisibility(View.VISIBLE);
 }
 void scanLater(){if(!session()||directNavigation||planBusy||voicePending)return;choices.removeAllViews();((View)choices.getTag()).setVisibility(View.GONE);status.setText("Reading selected app...");h.postDelayed(()->scan(),220);}
 void scan(){
  if(!session())return;
  AccessibilityNodeInfo r=root();if(r==null){if(status!=null)status.setText("Selected app must be visible; screen may be protected. Tap the app then Read.");return;}
  List<Item> items=new ArrayList<>();
  try{collect(r,new int[0],items,new int[]{0});}finally{r.recycle();}
  if(!session())return;
  status.setText(items.isEmpty()?"No readable clickable controls":"Select one control yourself • "+items.size());
  for(Item item:items){
   Button b=new Button(this);b.setAllCaps(false);b.setText("Tap / اضغط: "+item.label);
   b.setOnClickListener(v->{if(!session())return;choices.removeAllViews();((View)choices.getTag()).setVisibility(View.GONE);status.setText("Checking selected control...");h.postDelayed(()->click(item),220);});choices.addView(b);
  }
  ((View)choices.getTag()).setVisibility(items.isEmpty()?View.GONE:View.VISIBLE);
 }
 boolean verifiedClick(Item item){
  if(!session())return false;AccessibilityNodeInfo n=root();boolean ok=false;
  if(n==null)return false;
  try{
   for(int index:item.path){
    if(blocked(n))return false;AccessibilityNodeInfo next=n.getChild(index);n.recycle();n=next;if(n==null)break;
   }
   if(n!=null&&!blocked(n)&&item.label.equals(label(n))&&Objects.equals(item.id,n.getViewIdResourceName())&&item.cls.equals(String.valueOf(n.getClassName()))&&session())
    ok=n.performAction(AccessibilityNodeInfo.ACTION_CLICK);
  }catch(Exception ignored){}finally{if(n!=null)n.recycle();}
  return ok;
 }
 void click(Item item){boolean ok=verifiedClick(item);if(status!=null)status.setText(ok?"Click requested; inspect result. Read again for new screen.":"Control changed or unavailable; nothing confirmed. Read again.");}
 boolean calculator(){return Arrays.asList("com.sec.android.app.popupcalculator","com.google.android.calculator","com.android.calculator2").contains(target);}
 String calcKey(String label){
  if(label.trim().equals("."))return ".";
  String x=normalize(label);
  if(x.matches("[0-9]"))return x;
  switch(x){
   case "zero":case "صفر":return "0";
   case "one":case "واحد":return "1";
   case "two":case "اثنان":case "اثنين":return "2";
   case "three":case "ثلاثه":return "3";
   case "four":case "اربعه":return "4";
   case "five":case "خمسه":return "5";
   case "six":case "سته":return "6";
   case "seven":case "سبعه":return "7";
   case "eight":case "ثمانيه":return "8";
   case "nine":case "تسعه":return "9";
   case "+":case "plus":case "add":case "جمع":case "زائد":return "+";
   case "-":case "−":case "minus":case "subtract":case "طرح":case "ناقص":return "-";
   case "×":case "*":case "multiply":case "times":case "ضرب":return "*";
   case "÷":case "/":case "divide":case "division":case "قسمه":return "/";
   case ".":case "٫":case "decimal":case "decimal point":case "فاصله":case "نقطه عشريه":return ".";
   case "=":case "equals":case "equal":case "يساوي":case "مساواه":return "=";
   case "c":case "ac":case "clear":case "all clear":case "clear all":case "مسح الكل":case "مسح":case "حذف الكل":return "C";
   default:return "";
  }
 }
 Map<String,Item> calculatorKeys(){
  if(!calculator())return null;
  AccessibilityNodeInfo r=root();if(r==null)return null;
  List<Item> all=new ArrayList<>();try{collect(r,new int[0],all,new int[]{0});}finally{r.recycle();}
  Map<String,Item> keys=new LinkedHashMap<>();Set<String> duplicates=new HashSet<>();
  for(Item i:all){String k=calcKey(i.label);if(k.isEmpty())continue;if(keys.containsKey(k)){duplicates.add(k);}else keys.put(k,i);}
  for(String k:duplicates)keys.remove(k);
  return keys;
 }
 void planError(long id,String message){
  if(id!=serial||!session())return;
  planBusy=false;clearChoices();status.setText(message);if(directNavigation&&panel!=null)panel.setVisibility(View.GONE);
 }
 boolean localMessagingNavigation(){
  return Arrays.asList("com.whatsapp","com.whatsapp.w4b","org.telegram.messenger","org.telegram.messenger.web","org.thoughtcrime.securesms").contains(target);
 }
 boolean genericNavigationAllowed(){
  if(!allowed(target,getPackageName()))return false;
  // No AI screen upload in common private communication, authentication,
  // financial, browser, health or credential contexts. Labels may still contain
  // private content elsewhere; user must review the exact payload before upload.
  String pkg=target.toLowerCase(Locale.ROOT);
  for(String word:new String[]{"whatsapp","telegram","messag","sms","mail","contact","dialer","phone","signal","chat","bank","wallet","pay","auth","password","health","clinic","medical","browser","chrome","firefox","account","camera","gallery","photo","files","documents"})if(pkg.contains(word))return false;
  return true;
 }
 boolean navigationCandidate(Item item){
  if(!item.cls.endsWith("Button")||item.label.length()>80)return false;
  String x=normalize(item.label);
  if(x.isEmpty()||x.matches(".*[0-9@].*"))return false;
  for(String word:new String[]{"send","submit","publish","post","buy","pay","purchase","delete","remove","erase","reset","confirm","approve","allow","accept","sign in","log in","register","install","uninstall","share","transfer","password","security","permission","privacy","ارسال","ابعث","ابعت","نشر","دفع","شراء","حذف","ازاله","مسح","تاكيد","موافق","سماح","تسجيل","تثبيت","مشاركه","تحويل","كلمه المرور","امان","خصوصيه","صلاحيات"})if(x.contains(word))return false;
  return true;
 }
 List<Item> navigationItems(){
  if(!genericNavigationAllowed())return Collections.emptyList();
  AccessibilityNodeInfo r=root();if(r==null)return null;
  List<Item> all=new ArrayList<>();
  try{collect(r,new int[0],all,new int[]{0});}finally{r.recycle();}
  List<Item> controls=new ArrayList<>();
  for(Item item:all){if(navigationCandidate(item))controls.add(item);if(controls.size()==32)break;}
  return controls;
 }
 /** Resolve only the foreground window when the user requests a live action.
  * The preference persists; each operation is still bound to a short local scope.
  * Never scan other windows, use coordinates, or change protected settings. */
 private String prepareForeground(String liveId){
  if(liveId==null||liveId.isEmpty()||!liveId.equals(LiveVoiceService.navigationSessionId()))return "live_session_unavailable";
  if(!LiveControlPreferences.enabled(this))return "global_navigation_disabled";
  KeyguardManager guard=getSystemService(KeyguardManager.class);
  if(guard==null||guard.isKeyguardLocked())return "phone_locked";
  AccessibilityNodeInfo foreground=getRootInActiveWindow();
  if(foreground==null)return "foreground_app_unavailable";
  String pkg;
  try{
   CharSequence name=foreground.getPackageName();
   if(name==null||blocked(foreground)||!foreground.isVisibleToUser())return "foreground_app_unavailable";
   pkg=name.toString();
  }finally{foreground.recycle();}
  if(!LiveControlPreferences.allowed(this,pkg))return LiveControlPreferences.exclusions(this).contains(pkg)?"foreground_app_excluded":"foreground_app_protected";
  if(directAllowed(liveId)&&pkg.equals(target)&&panel!=null){
   if(planBusy||voicePending)return "screen_lab_busy";
   // Renew the short operation scope, not the persistent user permission.
   until=SystemClock.elapsedRealtime()+DIRECT_SCOPE_MS;h.removeCallbacks(expiry);h.postDelayed(expiry,DIRECT_SCOPE_MS);
   return "";
  }
  if(!begin(pkg,pkg,true))return "foreground_app_unavailable";
  return "";
 }
 /** An explicit writing request affects only a current eligible empty text field.
  * Re-resolve immediately before mutation; do not retain a node or submit the draft. */
 String liveWriteDraft(String text,String liveId,String callId){
  if(text==null||text.trim().isEmpty()||text.length()>2000)return "invalid_draft";
  String preparation=prepareForeground(liveId);
  if(!preparation.isEmpty())return preparation;
  if(!directAllowed(liveId)||planBusy||voicePending)return "screen_lab_busy";
  String pkg=target;
  AccessibilityNodeInfo first=root();
  if(first==null)return "foreground_app_unavailable";
  try(LiveDraftInput.Selection selection=LiveDraftInput.select(first,pkg)){
   if(selection.node==null)return selection.status;
   if(!directAllowed(liveId)||!pkg.equals(target))return "draft_field_changed";
   if("draft_hint_review_required".equals(selection.status))
    return reviewDraftHint(selection,pkg,text,liveId,callId);
   AccessibilityNodeInfo fresh=root();
   if(fresh==null)return "draft_field_changed";
   try{return LiveDraftInput.write(fresh,pkg,selection,text);}
   finally{fresh.recycle();}
  }finally{first.recycle();}
 }
 private String reviewDraftHint(LiveDraftInput.Selection selection,String pkg,String text,String liveId,String callId){
  if(!directAllowed(liveId)||panel==null||selection.node==null)return "draft_field_changed";
  // Keep only local field identity, not a live AccessibilityNodeInfo during review.
  final int window=selection.node.getWindowId();
  final String fieldId=selection.node.getViewIdResourceName();
  final String cls=String.valueOf(selection.node.getClassName());
  final String hint=String.valueOf(selection.node.getText());
  final android.graphics.Rect bounds=new android.graphics.Rect();
  selection.node.getBoundsInScreen(bounds);
  final int nodeHash=selection.node.hashCode();
  final long id=++serial;
  planBusy=true;clearChoices();panel.setVisibility(View.VISIBLE);
  status.setText("قد تكون عبارة الحقل إرشادية. تأكد أنه فارغ قبل كتابة المسودة:\n"+text);
  Button yes=new Button(this);yes.setText("الحقل فارغ — اكتب النص");
  yes.setOnClickListener(v->{
   if(id!=serial||!planBusy||!directAllowed(liveId)||!pkg.equals(target))return;
   final long actionId=++serial;clearChoices();panel.setVisibility(View.GONE);
   h.postDelayed(()->{
    if(actionId!=serial||!planBusy||!directAllowed(liveId)||!pkg.equals(target))return;
    String result="draft_field_changed";
    AccessibilityNodeInfo r=root();
    if(r!=null)try(LiveDraftInput.Selection current=LiveDraftInput.select(r,pkg)){
     if(current.node!=null){
      android.graphics.Rect now=new android.graphics.Rect();current.node.getBoundsInScreen(now);
      // An identical window/field and unchanged placeholder are required.
      if(current.node.getWindowId()==window&&Objects.equals(fieldId,current.node.getViewIdResourceName())&&
         cls.equals(String.valueOf(current.node.getClassName()))&&current.node.hashCode()==nodeHash&&
         now.equals(bounds)&&hint.equals(String.valueOf(current.node.getText()))&&
         "draft_hint_review_required".equals(current.status)){
       AccessibilityNodeInfo fresh=root();
       if(fresh!=null)try{result=LiveDraftInput.write(fresh,pkg,current,text,true);}finally{fresh.recycle();}
      }
     }
    }catch(RuntimeException ignored){}finally{r.recycle();}
    planError(actionId,"draft_text_verified_not_sent".equals(result)?"تمت كتابة المسودة دون إرسال":"تعذر التحقق من الكتابة؛ لم يُرسل شيء");
    LiveVoiceService.reportNavigationReview(liveId,callId,result);
   },300);
  });choices.addView(yes);
  Button no=new Button(this);no.setText("إلغاء — الحفاظ على النص");
  no.setOnClickListener(v->{
   if(id!=serial||!planBusy)return;
   planError(id,"أُلغيت الكتابة");LiveVoiceService.reportNavigationReview(liveId,callId,"draft_review_cancelled");
  });choices.addView(no);
  ((View)choices.getTag()).setVisibility(View.VISIBLE);
  h.postDelayed(()->{
   if(id==serial&&planBusy){planError(id,"انتهت مهلة مراجعة الكتابة");LiveVoiceService.reportNavigationReview(liveId,callId,"draft_review_expired");}
  },40000);
  return "draft_hint_review_required";
 }
 String liveNavigate(String operation,String value,String liveId,String callId){
  String preparation=prepareForeground(liveId);
  if(!preparation.isEmpty())return preparation;
  if(!directAllowed(liveId)||panel==null)return "navigation_scope_required";
  AccessibilityNodeInfo r=root();
  if(r==null)return "selected_app_not_visible";
  try{
   if("open".equals(operation)){
    return reviewVisibleTarget(r,value,liveId,callId);
   }
   if("click".equals(operation)){
    // Private or unfamiliar app contexts use local reviewed matching, never arbitrary clicks.
    if(localMessagingNavigation()||(!calculator()&&!genericNavigationAllowed()))return reviewVisibleTarget(r,value,liveId,callId);
    if(value==null||value.trim().isEmpty()||value.length()>80)return "invalid_button_label";
    String wanted=normalize(value);
    List<Item> items=new ArrayList<>();collect(r,new int[0],items,new int[]{0});
    List<Item> matches=new ArrayList<>();
    for(Item item:items){
     String actual=normalize(item.label);
     boolean permitted=calculator()?!calcKey(item.label).isEmpty():
       LiveNavigationPolicy.knownNavigation(actual)&&navigationCandidate(item);
     if(permitted&&actual.equals(wanted))matches.add(item);
    }
    if(matches.size()!=1){
     if(matches.size()>1)return "button_ambiguous";
     if(!calculator())return reviewVisibleTarget(r,value,liveId,callId);
     return "button_not_found_or_requires_review";
    }
    // Re-resolve the exact node in the selected package immediately before clicking.
    if(!directAllowed(liveId))return "navigation_scope_required";
    boolean ok=verifiedClick(matches.get(0));
    if(status!=null)status.setText(ok?"طُلب الضغط على الزر — تحقق من الشاشة":"تغير الزر أو تعذر الضغط");
    return ok?"navigation_click_requested_not_verified":"navigation_control_changed";
   }
   if("scroll".equals(operation)&&LiveNavigationPolicy.scrollDirection(value)){
    List<int[]> paths=new ArrayList<>();
    collectScrollable(r,new int[0],paths,new int[]{0});
    if(paths.size()!=1)return paths.isEmpty()?"scroll_control_not_found":"scroll_control_ambiguous";
    boolean ok=verifiedScroll(paths.get(0),value,liveId);
    if(status!=null)status.setText(ok?"طُلب تمرير الصفحة — تحقق من الشاشة":"تعذر تمرير الصفحة");
    return ok?"navigation_scroll_requested_not_verified":"navigation_control_changed";
   }
   return "navigation_operation_unsupported";
  }finally{r.recycle();}
 }
 /** Resolve an exact visible label (including nested text in a row or card).
  * Unknown controls always require review, and private labels stay on device. */
 private String reviewVisibleTarget(AccessibilityNodeInfo r,String requested,String liveId,String callId){
  if(!directAllowed(liveId)||requested==null||!LiveVisibleTargets.permittedLabel(requested))
   return "visible_target_not_permitted";
  LiveVisibleTargets.Result result=LiveVisibleTargets.find(r,target,requested);
  if(result.incomplete)return "visible_target_scan_incomplete";
  if(result.matches.isEmpty())return "visible_target_not_found";
  final String pkg=target;
  final long id=++serial;planBusy=true;
  clearChoices();
  panel.setVisibility(View.VISIBLE);
  status.setText(result.matches.size()==1
   ?"وجدت: "+result.matches.get(0).label+"\nاضغط لفتح العنصر"
   :"وجدت "+result.matches.size()+" عناصر محتملة. اختر المطلوب دون إعادة الأمر.");
  int index=0;
  for(LiveVisibleTargets.Target item:result.matches){
   Button yes=new Button(this);yes.setAllCaps(false);
   yes.setText(result.matches.size()==1?"فتح "+item.label:(++index)+". "+item.label);
   yes.setOnClickListener(v->{
    if(id!=serial||!planBusy||!directAllowed(liveId)||!pkg.equals(target))return;
    // Dismiss the accessibility overlay before asking Android for the foreground
    // app's tree again. The selection is tied to this exact window and node.
    final long actionId=++serial;
    clearChoices();panel.setVisibility(View.GONE);
    h.postDelayed(()->completeVisibleChoice(actionId,pkg,requested,item,liveId,callId,0),280);
   });choices.addView(yes);
  }
  Button no=new Button(this);no.setText("إلغاء");no.setOnClickListener(v->{
   if(id!=serial||!planBusy)return;
   planError(id,"أُلغي طلب فتح العنصر");
   LiveVoiceService.reportNavigationReview(liveId,callId,"visible_target_cancelled");
  });choices.addView(no);
  ((View)choices.getTag()).setVisibility(View.VISIBLE);
  h.postDelayed(()->{
   if(id==serial&&planBusy){planError(id,"انتهت مهلة اختيار العنصر.");LiveVoiceService.reportNavigationReview(liveId,callId,"visible_target_review_expired");}
  },40000);
  return "visible_target_review_required";
 }
 private void completeVisibleChoice(long id,String pkg,String requested,LiveVisibleTargets.Target item,
                                    String liveId,String callId,int attempt){
  if(id!=serial||!planBusy||!directAllowed(liveId)||!pkg.equals(target))return;
  AccessibilityNodeInfo fresh=root();
  // Retry tree acquisition only. Never repeat an actual click.
  if(fresh==null&&attempt<3){
   h.postDelayed(()->completeVisibleChoice(id,pkg,requested,item,liveId,callId,attempt+1),180);return;
  }
  boolean ok=false;
  if(fresh!=null)try{ok=LiveVisibleTargets.click(fresh,pkg,requested,item);}
  catch(RuntimeException ignored){}finally{fresh.recycle();}
  planError(id,ok?"طُلب فتح العنصر؛ تحقق من الشاشة.":"تغيّر العنصر أو تعذر فتحه.");
  LiveVoiceService.reportNavigationReview(liveId,callId,ok?"visible_target_click_requested_not_verified":"navigation_control_changed");
 }
 private void collectScrollable(AccessibilityNodeInfo node,int[] path,List<int[]> out,int[] budget){
  if(budget[0]++>=MAX_NODES||path.length>16||out.size()>1||blocked(node)||!node.isVisibleToUser())return;
  if(node.isEnabled()&&node.isScrollable()){
   out.add(path);return; // prefer the outermost visible scroll container
  }
  for(int i=0;i<node.getChildCount()&&budget[0]<MAX_NODES&&out.size()<=1;i++){
   AccessibilityNodeInfo child=node.getChild(i);if(child==null)continue;
   int[] next=Arrays.copyOf(path,path.length+1);next[path.length]=i;
   try{collectScrollable(child,next,out,budget);}finally{child.recycle();}
  }
 }
 private boolean verifiedScroll(int[] path,String direction,String liveId){
  if(!directAllowed(liveId))return false;
  AccessibilityNodeInfo node=root();if(node==null)return false;
  try{
   for(int index:path){
    if(blocked(node))return false;
    AccessibilityNodeInfo child=node.getChild(index);node.recycle();node=child;
    if(node==null)return false;
   }
   if(blocked(node)||!node.isVisibleToUser()||!node.isEnabled()||!node.isScrollable()||!directAllowed(liveId))return false;
   int action="down".equals(direction)?AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN.getId():AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP.getId();
   for(AccessibilityNodeInfo.AccessibilityAction a:node.getActionList())if(a.getId()==action)return node.performAction(action);
   // Forward/backward may be horizontal; do not guess the axis of a generic container.
   String cls=String.valueOf(node.getClassName());
   if(!cls.endsWith("ScrollView")||cls.endsWith("HorizontalScrollView"))return false;
   int fallback="down".equals(direction)?AccessibilityNodeInfo.ACTION_SCROLL_FORWARD:AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD;
   for(AccessibilityNodeInfo.AccessibilityAction a:node.getActionList())if(a.getId()==fallback)return node.performAction(fallback);
   return false;
  }catch(RuntimeException ignored){return false;}
  finally{if(node!=null)node.recycle();}
 }
 /** Live can request one locally matched button in a user-selected, timed lab session.
  * The model cannot inspect the accessibility tree or execute the click itself. */
 String proposeLiveButton(String requested,String liveId){
  if(requested==null||requested.trim().isEmpty()||requested.length()>80)return "invalid_button_label";
  if(liveId==null||liveId.isEmpty()||!LiveVoiceService.isLiveSession(liveId))return "live_session_unavailable";
  if(!session()||panel==null)return "screen_lab_consent_required";
  if(planBusy||voicePending)return "screen_lab_busy";
  if(!calculator()&&!genericNavigationAllowed())return "app_not_eligible";
  AccessibilityNodeInfo r=root();if(r==null)return "selected_app_not_visible";
  List<Item> all=new ArrayList<>();
  try{collect(r,new int[0],all,new int[]{0});}finally{r.recycle();}
  String wanted=normalize(requested);
  List<Item> matches=new ArrayList<>();
  for(Item item:all){
   boolean permitted=calculator()?!calcKey(item.label).isEmpty():navigationCandidate(item);
   if(permitted&&normalize(item.label).equals(wanted))matches.add(item);
  }
  if(matches.size()!=1)return matches.isEmpty()?"button_not_found":"button_ambiguous";
  Item item=matches.get(0);long id=++serial;planBusy=true;
  clearChoices();status.setText("طلب Live: "+item.label+"\nراجع الضغطة قبل تنفيذها.");
  Button yes=new Button(this);yes.setText("تنفيذ الضغطة");
  yes.setOnClickListener(v->{
   if(id!=serial||!planBusy||!session())return;
   clearChoices();
   h.postDelayed(()->{
    if(id!=serial||!session()||!planBusy)return;
    boolean permitted=LiveVoiceService.isLiveSession(liveId)&&
      (calculator()?!calcKey(item.label).isEmpty():genericNavigationAllowed()&&navigationCandidate(item));
    boolean ok=permitted&&verifiedClick(item);
    planError(id,ok?"تم طلب الضغط؛ تحقق من النتيجة.":"تغيرت الجلسة أو الشاشة؛ لم يتم الضغط.");
   },220);
  });choices.addView(yes);
  Button no=new Button(this);no.setText("إلغاء");no.setOnClickListener(v->planError(id,"تم إلغاء طلب Live"));choices.addView(no);
  ((View)choices.getTag()).setVisibility(View.VISIBLE);
  h.postDelayed(()->{if(id==serial&&planBusy)planError(id,"انتهت مهلة تأكيد طلب Live.");},20000);
  return "button_review_visible_not_clicked";
 }
 void reviewNavigationInput(long id,String command,int retry){
  if(id!=serial||!session()||!planBusy)return;
  List<Item> list=navigationItems();
  if(list==null&&retry<3){h.postDelayed(()->reviewNavigationInput(id,command,retry+1),300);return;}
  if(list==null||list.isEmpty()){planError(id,"لا توجد أزرار تنقل قابلة للقراءة؛ لم يتم إرسال بيانات.");return;}
  clearChoices();
  status.setText("راجع الأمر والأزرار أدناه. وافق فقط إذا كانت غير خاصة. تُرسل إلى Cloudflare وGemini.");
  TextView preview=new TextView(this);StringBuilder text=new StringBuilder("الأمر: ").append(command).append("\nالأزرار:\n");
  for(int i=0;i<list.size();i++)text.append(i+1).append(". ").append(list.get(i).label).append("\n");
  preview.setText(text);preview.setTextColor(0xff123a2b);choices.addView(preview);
  Button yes=new Button(this);yes.setText("إرسال هذه البيانات فقط");yes.setOnClickListener(v->{
   if(id!=serial||!session()||!planBusy)return;
   clearChoices();requestNavigation(id,command,list);
  });choices.addView(yes);
  Button no=new Button(this);no.setText("إلغاء");no.setOnClickListener(v->planError(id,"تم الإلغاء دون إرسال"));choices.addView(no);
  ((View)choices.getTag()).setVisibility(View.VISIBLE);
 }
 void requestNavigation(long id,String command,List<Item> list){
  if(id!=serial||!session()||!planBusy||!genericNavigationAllowed())return;
  final String token=MainActivity.agentToken;
  if(token.length()<32){planError(id,"اربط الذكاء الاصطناعي أولاً");return;}
  status.setText("عم أحدد زر التنقل المناسب...");
  new Thread(()->{
   HttpURLConnection c=null;
   try{
    JSONArray controls=new JSONArray();for(int i=0;i<list.size();i++)controls.put(new JSONObject().put("id",i+1).put("label",list.get(i).label));
    JSONObject body=new JSONObject().put("command",command).put("controls",controls);
    c=(HttpURLConnection)new URL("https://alnmaa-agent-ai.alkhair025.workers.dev/screen-plan").openConnection();
    c.setInstanceFollowRedirects(false);c.setRequestMethod("POST");c.setConnectTimeout(12000);c.setReadTimeout(30000);c.setDoOutput(true);
    c.setRequestProperty("Authorization","Bearer "+token);c.setRequestProperty("Content-Type","application/json");
    try(OutputStream out=c.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}
    if(c.getResponseCode()!=200)throw new IOException("Request failed");
    ByteArrayOutputStream out=new ByteArrayOutputStream();
    try(InputStream in=c.getInputStream()){byte[] b=new byte[1024];int n;while((n=in.read(b))!=-1){if(out.size()+n>4096)throw new IOException("Too large");out.write(b,0,n);}}
    JSONObject plan=new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));
    h.post(()->{
     if(id!=serial||!session()||!planBusy)return;
     if(!token.equals(MainActivity.agentToken)){planError(id,"تم فصل AI");return;}
     Object raw=plan.opt("id");
     if(!"click".equals(plan.optString("action"))||!(raw instanceof Number)){planError(id,"لم يحدد AI زر تنقل واضحاً. جرّب توضيح الطلب.");return;}
     double value=((Number)raw).doubleValue();int index=((Number)raw).intValue()-1;
     if(value!=index+1||index<0||index>=list.size()){planError(id,"اقتراح غير صالح؛ لم يتم الضغط.");return;}
     Item item=list.get(index);if(!navigationCandidate(item)){planError(id,"زر غير مسموح.");return;}
     clearChoices();status.setText("اقتراح التنقل: "+item.label+"\nراجع الإجراء ثم أكد.");
     Button yes=new Button(this);yes.setText("تأكيد الضغطة");yes.setOnClickListener(v->{
      if(id!=serial||!session()||!planBusy)return;
      clearChoices();
      h.postDelayed(()->{
       if(id!=serial||!session()||!planBusy)return;
       boolean ok=genericNavigationAllowed()&&navigationCandidate(item)&&verifiedClick(item);
       planError(id,ok?"تم طلب ضغطة التنقل. تحقق من الشاشة واطلب الخطوة التالية.":"تغيرت الشاشة أو الزر؛ لم يتم تأكيد الضغط.");
      },220);
     });choices.addView(yes);
     Button no=new Button(this);no.setText("إلغاء");no.setOnClickListener(v->planError(id,"تم الإلغاء"));choices.addView(no);
     ((View)choices.getTag()).setVisibility(View.VISIBLE);
    });
   }catch(Exception e){h.post(()->planError(id,"تعذر الحصول على اقتراح التنقل. تحقق من السيرفر."));}
   finally{if(c!=null)c.disconnect();}
  }).start();
 }
 void requestPlan(long id,String command,int retry){
  if(id!=serial||!session()||!planBusy||!calculator())return;
  Map<String,Item> keys=calculatorKeys();
  if(keys==null&&retry<3){h.postDelayed(()->requestPlan(id,command,retry+1),300);return;}
  if(keys==null||!keys.containsKey("C")||!keys.containsKey("=")){planError(id,"لم أجد أزرار الحاسبة المطلوبة / Calculator keys unavailable");return;}
  final Set<String> available=new HashSet<>(keys.keySet());
  final String token=MainActivity.agentToken;
  if(token.length()<32){planError(id,"اربط الذكاء الاصطناعي أولاً");return;}
  status.setText("AI is preparing a calculator plan...");
  new Thread(()->{
   HttpURLConnection c=null;
   try{
    JSONObject body=new JSONObject().put("command",command).put("keys",new JSONArray(available));
    c=(HttpURLConnection)new URL("https://alnmaa-agent-ai.alkhair025.workers.dev/calculator-plan").openConnection();
    c.setInstanceFollowRedirects(false);c.setRequestMethod("POST");c.setConnectTimeout(12000);c.setReadTimeout(30000);c.setDoOutput(true);
    c.setRequestProperty("Authorization","Bearer "+token);c.setRequestProperty("Content-Type","application/json");
    try(OutputStream o=c.getOutputStream()){o.write(body.toString().getBytes(StandardCharsets.UTF_8));}
    int code=c.getResponseCode();
    if(code!=200)throw new IOException("HTTP "+code);
    ByteArrayOutputStream out=new ByteArrayOutputStream();
    try(InputStream in=c.getInputStream()){byte[] b=new byte[1024];int n;while((n=in.read(b))!=-1){if(out.size()+n>4096)throw new IOException("Too large");out.write(b,0,n);}}
    JSONObject plan=new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));
    h.post(()->{
     if(id!=serial||!session()||!planBusy)return;
     if(!token.equals(MainActivity.agentToken)){planError(id,"AI disconnected");return;}
     if(!"calculate".equals(plan.optString("action"))){planError(id,"لم أستطع تخطيط عملية حسابية واضحة.");return;}
     String expr=plan.optString("expression","");
     if(expr.length()>24||!expr.matches("[0-9]+(?:\\.[0-9]+)?(?:[+*/-][0-9]+(?:\\.[0-9]+)?){1,5}")){planError(id,"Invalid arithmetic plan");return;}
     List<String> steps=new ArrayList<>();steps.add("C");
     for(int j=0;j<expr.length();j++)steps.add(String.valueOf(expr.charAt(j)));steps.add("=");
     if(!available.containsAll(steps)){planError(id,"Some calculator keys are unavailable");return;}
     previewPlan(id,expr,steps);
    });
   }catch(Exception e){h.post(()->planError(id,"تعذر الحصول على خطة AI. تحقق من نشر السيرفر والمفتاح / AI request failed."));}
   finally{if(c!=null)c.disconnect();}
  }).start();
 }
 void previewPlan(long id,String expr,List<String> steps){
  if(id!=serial||!session()||!planBusy)return;
  clearChoices();status.setText("الخطة: مسح العملية الحالية، ثم "+expr+" =\n"+steps.size()+" clicks • approve once");
  Button yes=new Button(this);yes.setAllCaps(false);yes.setText("نفذ الخطة / Run plan");yes.setOnClickListener(v->{if(id!=serial||!session()||!planBusy)return;clearChoices();runStep(id,steps,0);});choices.addView(yes);
  Button no=new Button(this);no.setText("إلغاء / Cancel");no.setOnClickListener(v->planError(id,"تم الإلغاء"));choices.addView(no);
  ((View)choices.getTag()).setVisibility(View.VISIBLE);
 }
 void runStep(long id,List<String> steps,int pos){
  if(id!=serial||!session()||!planBusy||!calculator())return;
  if(pos==steps.size()){planError(id,"تم طلب جميع الضغطات ("+pos+"). تحقق من ناتج الحاسبة؛ لم نتحقق منه حسابياً.");return;}
  Map<String,Item> keys=calculatorKeys();
  Item item=keys==null?null:keys.get(steps.get(pos));
  if(item==null||!verifiedClick(item)){planError(id,"توقفت الخطة عند الخطوة "+(pos+1)+". تحقق من الشاشة قبل إعادة المحاولة.");return;}
  if(status!=null)status.setText("Step "+(pos+1)+"/"+steps.size()+" • "+steps.get(pos));
  h.postDelayed(()->runStep(id,steps,pos+1),260);
 }
}

