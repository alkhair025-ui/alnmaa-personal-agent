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

public class ScreenLabService extends AccessibilityService {
 static ScreenLabService active;
 private final Handler h=new Handler(Looper.getMainLooper());
 private final Runnable expiry=()->stopSession();
 private String target="";
 private long until=0, serial=0;
 private boolean voicePending=false;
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
 boolean begin(String pkg,String label){
  stopSession();if(!allowed(pkg,getPackageName()))return false;
  target=pkg;until=SystemClock.elapsedRealtime()+120000;
  try{
   wm=(WindowManager)getSystemService(WINDOW_SERVICE);
   panel=new LinearLayout(this);panel.setOrientation(1);panel.setPadding(12,8,12,8);panel.setBackgroundColor(0xffe5f4eb);
   status=new TextView(this);status.setTextColor(0xff123a2b);status.setText("Screen Lab • "+label+"\nLocal only • 2 min");panel.addView(status);
   LinearLayout row=new LinearLayout(this);
   Button scan=new Button(this);scan.setText("Read / اقرأ");scan.setOnClickListener(v->scanLater());row.addView(scan,new LinearLayout.LayoutParams(0,-2,1));
   Button stop=new Button(this);stop.setText("Stop / إيقاف");stop.setOnClickListener(v->stopSession());row.addView(stop,new LinearLayout.LayoutParams(0,-2,1));panel.addView(row);
   Button voice=new Button(this);voice.setText("🎙 أمر صوتي / Voice");voice.setOnClickListener(v->startVoice());panel.addView(voice);
   ScrollView sc=new ScrollView(this);choices=new LinearLayout(this);choices.setOrientation(1);sc.addView(choices);panel.addView(sc,new LinearLayout.LayoutParams(-1,dp(130)));sc.setVisibility(View.GONE);choices.setTag(sc);
   WindowManager.LayoutParams lp=new WindowManager.LayoutParams(Math.min(dp(340),getResources().getDisplayMetrics().widthPixels),-2,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
   lp.gravity=Gravity.TOP|Gravity.CENTER_HORIZONTAL;
   wm.addView(panel,lp);h.postDelayed(expiry,120000);return true;
  }catch(Exception e){stopSession();return false;}
 }
 int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
 void stopSession(){
  h.removeCallbacksAndMessages(null);target="";until=0;serial++;voicePending=false;
  if(wm!=null&&panel!=null)try{wm.removeView(panel);}catch(Exception ignored){}
  panel=null;choices=null;status=null;wm=null;
 }
 boolean session(){
  KeyguardManager k=(KeyguardManager)getSystemService(KEYGUARD_SERVICE);
  if(target.isEmpty()||SystemClock.elapsedRealtime()>=until||k==null||k.isKeyguardLocked()){stopSession();return false;}return true;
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
 void startVoice(){
  if(!session()||voicePending)return;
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
  voicePending=false;panel.setVisibility(View.VISIBLE);
  if(text==null||text.trim().isEmpty()||text.length()>200){status.setText("لم يتم استقبال أمر صوتي / No speech");return;}
  status.setText("مطابقة الأمر مع أزرار التطبيق...");
  h.postDelayed(()->matchVoice(id,text,0),450);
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
 void scanLater(){if(!session())return;choices.removeAllViews();((View)choices.getTag()).setVisibility(View.GONE);status.setText("Reading selected app...");h.postDelayed(()->scan(),220);}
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
 void click(Item item){
  if(!session())return;AccessibilityNodeInfo n=root();boolean ok=false;
  if(n==null){if(status!=null)status.setText("Target app not active; nothing done.");return;}
  try{
   for(int index:item.path){
    if(blocked(n))return;AccessibilityNodeInfo next=n.getChild(index);n.recycle();n=next;if(n==null)break;
   }
   if(n!=null&&!blocked(n)&&item.label.equals(label(n))&&Objects.equals(item.id,n.getViewIdResourceName())&&item.cls.equals(String.valueOf(n.getClassName()))&&session())
    ok=n.performAction(AccessibilityNodeInfo.ACTION_CLICK);
  }catch(Exception ignored){}finally{if(n!=null)n.recycle();if(status!=null)status.setText(ok?"Click requested; inspect result. Read again for new screen.":"Control changed or unavailable; nothing confirmed. Read again.");}
 }
}
