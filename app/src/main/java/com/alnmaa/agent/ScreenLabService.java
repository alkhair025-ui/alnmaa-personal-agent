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
 private long until=0;
 private LinearLayout panel, choices;
 private TextView status;
 private WindowManager wm;
 private static final int MAX_NODES=250,MAX_RESULTS=12;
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
   ScrollView sc=new ScrollView(this);choices=new LinearLayout(this);choices.setOrientation(1);sc.addView(choices);panel.addView(sc,new LinearLayout.LayoutParams(-1,dp(130)));sc.setVisibility(View.GONE);choices.setTag(sc);
   WindowManager.LayoutParams lp=new WindowManager.LayoutParams(Math.min(dp(340),getResources().getDisplayMetrics().widthPixels),-2,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
   lp.gravity=Gravity.TOP|Gravity.CENTER_HORIZONTAL;
   wm.addView(panel,lp);h.postDelayed(expiry,120000);return true;
  }catch(Exception e){stopSession();return false;}
 }
 int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
 void stopSession(){
  h.removeCallbacksAndMessages(null);target="";until=0;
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
