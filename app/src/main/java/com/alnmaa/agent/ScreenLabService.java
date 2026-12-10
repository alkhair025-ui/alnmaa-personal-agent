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
 private boolean directNavigation=false;
 private String directSessionId="";
 void revokeDirectNavigation(){if(directNavigation)stopSession();}
 private boolean directAllowed(String liveId){
  return directNavigation&&LiveControlPreferences.allowed(this,target)&&!directSessionId.isEmpty()&&directSessionId.equals(liveId)&&(liveId.equals(LiveVoiceService.navigationSessionId())||LiveVoiceService.permitsTypedScroll(liveId,target))&&session();
 }
 private static final long DIRECT_SCOPE_MS=60000L;
 private boolean voicePending=false, planVoice=false, planBusy=false;
 private LinearLayout panel, choices;
 private android.graphics.Bitmap markedPreview;
 private long previewTicket=-1;
 private V4TabPilot pendingV4Tab;
 private V4ChatPilot pendingV4Chat;
 private V4NavigationPilot pendingV4Navigation;
 private OpenGoal pendingOpenGoal;
 private String fastNavigationId="";
 private final byte[] indexedDraftKey=new byte[32];
 private TextView status;
 private WindowManager wm;
 private static final int MAX_NODES=350,MAX_RESULTS=48;
 static boolean allowed(String pkg,String own){
  if(pkg==null||pkg.equals(own)||pkg.equals("android"))return false;
  String p=pkg.toLowerCase(Locale.ROOT);
  return !(p.startsWith("com.android.settings")||p.contains("systemui")||p.contains("permissioncontroller")||p.contains("packageinstaller")||p.contains("launcher")||p.contains("bank")||p.contains("wallet")||p.contains("payment")||p.contains("authenticator")||p.contains("password"));
 }
 @Override protected void onServiceConnected(){super.onServiceConnected();active=this;}
 @Override public void onAccessibilityEvent(AccessibilityEvent e){
  // Subscribe to scroll evidence only during an explicitly authorized goal.
  OpenGoal task=pendingOpenGoal;if(task!=null&&e!=null)task.scrollEvent(e);
 }
 @Override public void onInterrupt(){stopSession();}
 @Override public boolean onUnbind(Intent i){stopSession();if(active==this)active=null;return super.onUnbind(i);}
 @Override public void onDestroy(){stopSession();if(active==this)active=null;super.onDestroy();}
 boolean begin(String pkg,String label){return begin(pkg,label,false);}
 boolean begin(String pkg,String label,boolean direct){
  return begin(pkg,label,direct,direct?LiveVoiceService.navigationSessionId():"");
 }
 private boolean begin(String pkg,String label,boolean direct,String scope){
  stopSession();if(!allowed(pkg,getPackageName()))return false;
  target=pkg;
  new java.security.SecureRandom().nextBytes(indexedDraftKey);
  // Direct navigation is local, bound to the foreground application and a revocable global opt-in.
  if(direct&&!LiveControlPreferences.allowed(this,pkg)){stopSession();return false;}
  directSessionId=direct?scope:"";
  if(direct&&(directSessionId.isEmpty()||
     (!directSessionId.equals(LiveVoiceService.navigationSessionId())&&!LiveVoiceService.permitsTypedScroll(directSessionId,pkg)))){stopSession();return false;}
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
   if(!direct&&Build.VERSION.SDK_INT>=34){Button picture=new Button(this);picture.setText("صورة مرقّمة • محلية");picture.setOnClickListener(v->requestMarkedPreview());panel.addView(picture);}
   if(!direct){Button voice=new Button(this);voice.setText("🎙 أمر صوتي / Voice");voice.setOnClickListener(v->startVoice(false));panel.addView(voice);}
   if(direct){scan.setVisibility(View.GONE);stop.setText("إيقاف التنقّل العام");status.setText("التنقّل المباشر • "+label+"\nاطلب الأمر من المحادثة الحالية");}
   if(!direct&&calculator()){Button task=new Button(this);task.setText("عملية حسابية محلية");task.setOnClickListener(v->startVoice(true));panel.addView(task);}
   ScrollView sc=new ScrollView(this);choices=new LinearLayout(this);choices.setOrientation(1);sc.addView(choices);panel.addView(sc,new LinearLayout.LayoutParams(-1,dp(130)));sc.setVisibility(View.GONE);choices.setTag(sc);
   WindowManager.LayoutParams lp=new WindowManager.LayoutParams(Math.min(dp(340),getResources().getDisplayMetrics().widthPixels),-2,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL|(direct?0:WindowManager.LayoutParams.FLAG_SECURE),PixelFormat.TRANSLUCENT);
   lp.gravity=Gravity.TOP|Gravity.CENTER_HORIZONTAL;
   if(direct)panel.setVisibility(View.GONE);
   wm.addView(panel,lp);h.postDelayed(expiry,duration);return true;
  }catch(Exception e){stopSession();return false;}
 }
 int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
 private AccessibilityNodeInfo lastDraftEditor;
 private String lastDraftValue,lastDraftHeader="",lastDraftAddition="";
 boolean lastDraftUnavailable(){return lastDraftEditor==null;}
 private void forgetDraft(){
  if(lastDraftEditor!=null)lastDraftEditor.recycle();
  lastDraftEditor=null;lastDraftValue=null;lastDraftHeader="";
 }
 void stopSession(){
  clearMarkedPreview();previewTicket=-1;
  if(pendingV4Tab!=null){pendingV4Tab.cancel();pendingV4Tab=null;}
  if(pendingV4Chat!=null){pendingV4Chat.cancel();pendingV4Chat=null;}
  if(pendingV4Navigation!=null){pendingV4Navigation.cancel();pendingV4Navigation=null;}
  if(pendingOpenGoal!=null)pendingOpenGoal.finish("v4_goal_cancelled");
  fastNavigationId="";
  Arrays.fill(indexedDraftKey,(byte)0);
  forgetDraft();
  clearAttachment();
  chatChoices=Collections.emptyList();choiceQuery="";choiceCall="";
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
 private void clearMarkedPreview(){
  if(choices!=null){choices.removeAllViews();View sc=(View)choices.getTag();if(sc!=null){sc.setVisibility(View.GONE);ViewGroup.LayoutParams lp=sc.getLayoutParams();if(lp!=null){lp.height=dp(130);sc.setLayoutParams(lp);}}}
  if(markedPreview!=null){markedPreview.recycle();markedPreview=null;}
 }
 void clearChoices(){clearMarkedPreview();previewTicket=-1;}
 void startVoice(boolean planning){
  if(!session()||voicePending||planBusy)return;
  if(planning&&!calculator())return;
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
  if(planning){planBusy=true;h.postDelayed(()->{requestPlan(id,text,0);},450);}else h.postDelayed(()->matchVoice(id,text,0),450);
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
 /** Manual, local window preview only. No display-wide fallback or actions from images. */
 @android.annotation.TargetApi(34)
 private V4WindowFrame windowFrame(AccessibilityNodeInfo tree){
  AccessibilityWindowInfo window=tree.getWindow();
  if(window==null)return null;
  try{
   if(window.getType()!=AccessibilityWindowInfo.TYPE_APPLICATION||!window.isActive()||window.getDisplayId()!=Display.DEFAULT_DISPLAY||window.getId()!=tree.getWindowId())return null;
   android.graphics.Rect b=new android.graphics.Rect();window.getBoundsInScreen(b);
   V4WindowFrame f=new V4WindowFrame(b.left,b.top,b.right,b.bottom,window.getId(),window.getDisplayId());
   return f.valid()?f:null;
  }finally{window.recycle();}
 }
 @android.annotation.TargetApi(34)
 private boolean previewSafe(AccessibilityNodeInfo n,int depth,int[] count){
  if(++count[0]>MAX_NODES||depth>16||n.getPackageName()==null||!target.contentEquals(n.getPackageName())||n.isPassword()||n.isAccessibilityDataSensitive())return false;
  for(int i=0;i<n.getChildCount();i++){
   AccessibilityNodeInfo child=n.getChild(i);if(child==null)return false;
   try{if(!previewSafe(child,depth+1,count))return false;}finally{child.recycle();}
  }
  return true;
 }
 private boolean previewCurrent(long ticket){
  return Build.VERSION.SDK_INT>=34&&previewTicket==ticket&&serial==ticket&&session()&&!directNavigation&&!planBusy&&!voicePending&&!LiveVoiceService.screenSharing()&&!LiveControlPreferences.exclusions(this).contains(target);
 }
 @android.annotation.TargetApi(34)
 private void requestMarkedPreview(){
  if(Build.VERSION.SDK_INT<34||!session()||directNavigation||planBusy||voicePending||LiveVoiceService.screenSharing()||LiveControlPreferences.exclusions(this).contains(target))return;
  clearChoices();long ticket=++serial;previewTicket=ticket;status.setText("التقاط صورة محلية للنافذة المختارة...");
  AccessibilityNodeInfo tree=root();V4ScreenIndex.Snapshot before=null;V4WindowFrame frame=null;
  if(tree!=null)try{
   if(previewSafe(tree,0,new int[]{0})){before=readIndex(tree,ticket);frame=windowFrame(tree);}
  }catch(RuntimeException ignored){}finally{tree.recycle();}
  if(before==null||!before.complete||before.size()==0||frame==null||frame.local(before)==null){previewFailed(ticket);return;}
  final V4ScreenIndex.Snapshot shown=before;final V4WindowFrame viewport=frame;
  h.postDelayed(()->{if(previewTicket==ticket)previewFailed(ticket);},V4WindowFrame.CAPTURE_MAX_MS);
  try{
   takeScreenshotOfWindow(frame.window,getMainExecutor(),new TakeScreenshotCallback(){
    @Override public void onFailure(int code){previewFailed(ticket);}
    @Override public void onSuccess(ScreenshotResult result){
     android.hardware.HardwareBuffer buffer=result.getHardwareBuffer();
     android.graphics.Bitmap hardware=null,copy=null;
     try{
      if(!previewCurrent(ticket))return;
      if(!viewport.matchesPixels(buffer.getWidth(),buffer.getHeight())){previewFailed(ticket);return;}
      hardware=android.graphics.Bitmap.wrapHardwareBuffer(buffer,result.getColorSpace());
      if(hardware==null){previewFailed(ticket);return;}
      copy=hardware.copy(android.graphics.Bitmap.Config.ARGB_8888,true);
      if(copy==null||!finishMarkedPreview(ticket,shown,viewport,copy)){previewFailed(ticket);return;}
      copy=null; // ownership transferred to temporary local preview
     }catch(RuntimeException ignored){previewFailed(ticket);}
     finally{if(copy!=null&&copy!=markedPreview&&!copy.isRecycled())copy.recycle();if(hardware!=null)hardware.recycle();buffer.close();}
    }
   });
  }catch(RuntimeException ignored){previewFailed(ticket);}
 }
 @android.annotation.TargetApi(34)
 private boolean finishMarkedPreview(long ticket,V4ScreenIndex.Snapshot shown,V4WindowFrame viewport,android.graphics.Bitmap bitmap){
  if(!previewCurrent(ticket))return false;
  AccessibilityNodeInfo tree=root();if(tree==null)return false;
  V4ScreenIndex.Snapshot fresh;V4WindowFrame live;
  try{
   if(!previewSafe(tree,0,new int[]{0}))return false;
   fresh=readIndex(tree,ticket);live=windowFrame(tree);
  }finally{tree.recycle();}
  if(!V4WindowFrame.accept(shown,fresh,viewport,live,bitmap.getWidth(),bitmap.getHeight(),SystemClock.elapsedRealtime()))return false;
  V4ScreenIndex.Snapshot local=viewport.local(shown);
  if(!V4MarkPainter.paint(bitmap,local)||!previewCurrent(ticket))return false;
  // Keep ticket valid until the UI is built; failure can then clear partial views.
  clearMarkedPreview();
  ImageView image=new ImageView(this);image.setImageBitmap(bitmap);image.setScaleType(ImageView.ScaleType.FIT_CENTER);
  choices.addView(image,new LinearLayout.LayoutParams(-1,dp(280)));
  Button close=new Button(this);close.setText("إغلاق الصورة");close.setOnClickListener(v->{clearChoices();if(status!=null)status.setText("أغلقت المعاينة المحلية.");});choices.addView(close);
  View sc=(View)choices.getTag();ViewGroup.LayoutParams lp=sc.getLayoutParams();lp.height=dp(340);sc.setLayoutParams(lp);sc.setVisibility(View.VISIBLE);
  status.setText("معاينة محلية فقط • "+shown.size()+" عناصر");
  markedPreview=bitmap;previewTicket=-1;
  h.postDelayed(()->{if(markedPreview==bitmap){clearChoices();if(status!=null)status.setText("انتهت المعاينة المحلية.");}},10000);
  return true;
 }
 private void previewFailed(long ticket){
  if(previewTicket!=ticket)return;
  clearChoices();if(status!=null)status.setText("لم تُعرض الصورة: نافذة محمية أو غير مستقرة أو تعذر الالتقاط.");
 }
 /** V4 pilot: manual local scan only. Neither Live model tools nor background
  * accessibility events use this index. A bounded, incomplete scan cannot act. */
 void scanLater(){
  if(!session()||directNavigation||planBusy||voicePending)return;
  long generation=++serial;clearChoices();status.setText("قراءة عناصر الشاشة...");
  h.postDelayed(()->{if(generation==serial)scan();},220);
 }
 /** Read only ordinary visible actions from the selected window. For scroll
  * containers, a synthetic local label is enough; no text or coordinates are
  * sent to a planner. Generic clicking excludes protected action labels. */
 private V4ScreenIndex.Element indexedElement(AccessibilityNodeInfo n,int[] path,int window){
  if(!n.isVisibleToUser()||!n.isEnabled()||n.getWindowId()!=window||
     n.getPackageName()==null||!target.contentEquals(n.getPackageName())||n.isPassword()||
     (Build.VERSION.SDK_INT>=34&&n.isAccessibilityDataSensitive()))return null;
  if(n.isEditable()){
   if(!LiveDraftInput.eligible(n,target,window))return null;
   String raw=n.getText()==null?"":n.getText().toString();
   String state=V4DraftText.fingerprint(indexedDraftKey,raw,n.isShowingHintText());
   if(state.isEmpty())return null;
   android.graphics.Rect bounds=new android.graphics.Rect();n.getBoundsInScreen(bounds);
   if(bounds.isEmpty())return null;
   return new V4ScreenIndex.Element(path,window,"Text field",n.getViewIdResourceName(),String.valueOf(n.getClassName()),
     bounds.left,bounds.top,bounds.right,bounds.bottom,V4ScreenIndex.APPEND_TEXT,state);
  }
  if(blocked(n))return null;
  String text=label(n);
  int actions=0;
  if(!text.isEmpty()&&LiveVisibleTargets.permittedLabel(text)&&!n.isCheckable())actions|=V4ScreenIndex.CLICK;
  if(n.isScrollable())for(AccessibilityNodeInfo.AccessibilityAction action:n.getActionList()){
   if(action.getId()==AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)actions|=V4ScreenIndex.SCROLL_FORWARD;
   if(action.getId()==AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)actions|=V4ScreenIndex.SCROLL_BACKWARD;
  }
  if(actions==0)return null;
  if((actions&V4ScreenIndex.CLICK)==0)text="Scroll container";
  android.graphics.Rect bounds=new android.graphics.Rect();n.getBoundsInScreen(bounds);
  if(bounds.isEmpty())return null;
  return new V4ScreenIndex.Element(path,window,text,n.getViewIdResourceName(),String.valueOf(n.getClassName()),
   bounds.left,bounds.top,bounds.right,bounds.bottom,actions);
 }
 private void collectIndexed(AccessibilityNodeInfo n,int[] path,int window,List<V4ScreenIndex.Element> out,int[] visited,boolean[] complete){
  if(!complete[0])return;
  if(++visited[0]>MAX_NODES||path.length>16){complete[0]=false;return;}
  if(n.isPassword()||(Build.VERSION.SDK_INT>=34&&n.isAccessibilityDataSensitive()))return;
  if(n.getPackageName()==null||!target.contentEquals(n.getPackageName())||n.getWindowId()!=window){complete[0]=false;return;}
  V4ScreenIndex.Element element=indexedElement(n,path,window);
  if(element!=null){
   if(out.size()>=V4ScreenIndex.MAX_ELEMENTS){complete[0]=false;return;}
   out.add(element);
  }
  if(n.isEditable())return; // never traverse or publish the editor's contents
  for(int i=0;i<n.getChildCount()&&complete[0];i++){
   AccessibilityNodeInfo c=n.getChild(i);if(c==null){complete[0]=false;break;}
   int[] next=Arrays.copyOf(path,path.length+1);next[path.length]=i;
   try{collectIndexed(c,next,window,out,visited,complete);}finally{c.recycle();}
  }
 }
 private V4ScreenIndex.Snapshot readIndex(AccessibilityNodeInfo tree,long generation){
  List<V4ScreenIndex.Element> controls=new ArrayList<>();
  boolean[] complete={tree.isVisibleToUser()};
  int window=tree.getWindowId();
  try{collectIndexed(tree,new int[0],window,controls,new int[]{0},complete);}catch(RuntimeException ex){complete[0]=false;}
  return new V4ScreenIndex.Snapshot(target,window,generation,SystemClock.elapsedRealtime(),complete[0],controls);
 }
 void scan(){
  if(!session()||directNavigation||planBusy||voicePending)return;
  AccessibilityNodeInfo r=root();if(r==null){if(status!=null)status.setText("التطبيق المختار غير ظاهر أو الشاشة محمية.");return;}
  V4ScreenIndex.Snapshot shown;
  try{shown=readIndex(r,serial);}finally{r.recycle();}
  if(!session()||shown.generation!=serial)return;
  clearChoices();
  if(!shown.complete){status.setText("لم تكتمل قراءة الشاشة. لم يُتح أي ضغط. أعد القراءة.");return;}
  status.setText(shown.size()==0?"لا توجد عناصر قابلة للقراءة":"اختر عنصراً مرقماً • "+shown.size());
  for(int i=1;i<=shown.size();i++){
   V4ScreenIndex.Element item=shown.element(i);
   if(item.supports(V4ScreenIndex.APPEND_TEXT)){
    TextView field=new TextView(this);field.setText("["+i+"] حقل كتابة • للربط مع المحرك لاحقاً");choices.addView(field);
   }
   if(item.supports(V4ScreenIndex.CLICK))addIndexedButton(shown,i,V4ScreenIndex.CLICK,"["+i+"] "+item.label);
   if(item.supports(V4ScreenIndex.SCROLL_FORWARD))addIndexedButton(shown,i,V4ScreenIndex.SCROLL_FORWARD,"["+i+"] تمرير للأمام");
   if(item.supports(V4ScreenIndex.SCROLL_BACKWARD))addIndexedButton(shown,i,V4ScreenIndex.SCROLL_BACKWARD,"["+i+"] تمرير للخلف");
  }
  ((View)choices.getTag()).setVisibility(shown.size()==0?View.GONE:View.VISIBLE);
 }
 private void addIndexedButton(V4ScreenIndex.Snapshot shown,int number,int action,String title){
  Button button=new Button(this);button.setAllCaps(false);button.setText(title);
  button.setOnClickListener(v->{
   if(!indexedActionCurrent(shown.generation))return;
   clearChoices();status.setText("إعادة التحقق من العنصر...");
   h.postDelayed(()->performIndexed(shown,number,action),120);
  });choices.addView(button);
 }
 private boolean indexedActionCurrent(long generation){
  return serial==generation&&session()&&!directNavigation&&!planBusy&&!voicePending&&
    !LiveControlPreferences.exclusions(this).contains(target)&&!LiveVoiceService.screenSharing();
 }
 private void performIndexed(V4ScreenIndex.Snapshot shown,int number,int action){
  if(action!=V4ScreenIndex.CLICK&&action!=V4ScreenIndex.SCROLL_FORWARD&&action!=V4ScreenIndex.SCROLL_BACKWARD)return;
  if(!indexedActionCurrent(shown.generation))return;
  AccessibilityNodeInfo tree=root();boolean accepted=false;
  V4ScreenIndex.Snapshot before=null;
  if(tree!=null){
   AccessibilityNodeInfo n=null;
   try{
    V4ScreenIndex.Snapshot live=readIndex(tree,serial);
    V4ScreenIndex.Element chosen=V4IndexedAction.resolve(shown,live,number,action,SystemClock.elapsedRealtime());
    if(chosen!=null){
     n=AccessibilityNodeInfo.obtain(tree);
     for(int child:chosen.path()){
      if(n==null)break;
      if(blocked(n)){n.recycle();n=null;break;}
      AccessibilityNodeInfo next=n.getChild(child);n.recycle();n=next;
     }
     if(n!=null&&n.refresh()&&chosen.same(indexedElement(n,chosen.path(),chosen.window))&&indexedActionCurrent(shown.generation)){
      before=live;
      int androidAction=action==V4ScreenIndex.CLICK?AccessibilityNodeInfo.ACTION_CLICK:
        action==V4ScreenIndex.SCROLL_FORWARD?AccessibilityNodeInfo.ACTION_SCROLL_FORWARD:AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD;
      accepted=n.performAction(androidAction);
     }
    }
   }catch(RuntimeException ignored){}finally{if(n!=null)n.recycle();tree.recycle();}
  }
  if(shown.generation!=serial)return;
  // Single action attempt. Never repeat or reuse this observation.
  final long ticket=++serial;
  if(status==null)return;
  if(!accepted||before==null){status.setText("تعذر تنفيذ الإجراء أو تغير العنصر. أعد القراءة.");return;}
  status.setText("قُبل طلب الإجراء. جارٍ فحص الشاشة...");
  final V4ScreenIndex.Snapshot prior=before;
  h.postDelayed(()->observeIndexedAction(ticket,prior,0),250);
 }
 private void observeIndexedAction(long ticket,V4ScreenIndex.Snapshot before,int attempt){
  if(!indexedActionCurrent(ticket)||status==null)return;
  AccessibilityNodeInfo tree=root();V4ScreenIndex.Snapshot after=null;
  if(tree!=null)try{after=readIndex(tree,before.generation);}finally{tree.recycle();}
  V4IndexedAction.Observation evidence=V4IndexedAction.observe(before,after,SystemClock.elapsedRealtime());
  if(evidence==V4IndexedAction.Observation.INDEX_CHANGED){
   status.setText("قُبل الطلب وتغيّرت العناصر المرصودة. اقرأ مجدداً للتحقق من الهدف.");return;
  }
  if(attempt<2){h.postDelayed(()->observeIndexedAction(ticket,before,attempt+1),250);return;}
  status.setText(evidence==V4IndexedAction.Observation.INDEX_UNCHANGED?
   "قُبل الطلب؛ لم يُرصد تغير في العناصر. النتيجة غير مؤكدة.":"قُبل الطلب؛ تعذر فحص النتيجة.");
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
 private static boolean calculatorPackage(String pkg){return Arrays.asList("com.sec.android.app.popupcalculator","com.google.android.calculator","com.android.calculator2").contains(pkg);}
 boolean calculator(){return calculatorPackage(target);}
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
 boolean genericNavigationAllowed(){return genericNavigationAllowed(target);}
 private boolean genericNavigationAllowed(String application){
  if(!allowed(application,getPackageName()))return false;
  // Keep generic button matching out of private applications.
  String pkg=application.toLowerCase(Locale.ROOT);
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
  if(attachmentStage!=0)clearAttachment();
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
 private String writeAndRemember(AccessibilityNodeInfo fresh,String pkg,LiveDraftInput.Selection field,String text,boolean explicitAppend){
  return writeAndRemember(fresh,pkg,field,text,explicitAppend,null);
 }
 private String writeAndRemember(AccessibilityNodeInfo fresh,String pkg,LiveDraftInput.Selection field,String text,boolean explicitAppend,
                                 LiveDraftInput.WriteBoundary boundary){
  String header=whatsappHeader(fresh,pkg);
  if(WhatsAppBusinessTrial.PACKAGE.equals(pkg)&&(!WhatsAppBusinessTrial.allowed(pkg,header)||field.node==null||!(pkg+":id/entry").equals(field.node.getViewIdResourceName())))return "trial_chat_required";
  if(WhatsAppBusinessTrial.PACKAGE.equals(pkg)&&!LiveVoiceService.permitsBusinessChatMutation(header))return "chat_target_not_verified";
  if(lastDraftEditor!=null&&lastDraftEditor.equals(field.node)&&header.equals(lastDraftHeader)
     &&field.existing.equals(lastDraftValue)&&text.equals(lastDraftAddition)&&!explicitAppend)
   return "draft_already_written";
  String expected=LiveDraftInput.expectedText(fresh,pkg,field,text);
  int[] originalPath=boundary==null?null:draftPath(fresh,field.node,pkg);
  if(boundary!=null&&originalPath==null)return "draft_field_changed";
  String result=LiveDraftInput.write(fresh,pkg,field,text,boundary);
  forgetDraft();
  if("draft_text_verified_not_sent".equals(result)||"draft_appended_verified_not_sent".equals(result)){
   AccessibilityNodeInfo latest=root();
   if(latest!=null)try(LiveDraftInput.Selection updated=LiveDraftInput.select(latest,pkg)){
    if(header.equals(whatsappHeader(latest,pkg))&&updated.node!=null&&updated.node.refresh()
      &&!updated.node.isShowingHintText()&&updated.node.getText()!=null&&
      (boundary==null||(latest.getWindowId()==fresh.getWindowId()&&LiveDraftInput.eligible(updated.node,pkg,latest.getWindowId())&&
        (updated.node.equals(field.node)||(field.node.getViewIdResourceName()!=null&&
          Objects.equals(field.node.getViewIdResourceName(),updated.node.getViewIdResourceName())&&
          Objects.equals(field.node.getClassName(),updated.node.getClassName())&&
          Arrays.equals(originalPath,draftPath(latest,updated.node,pkg))))))){
     String actual=updated.node.getText().toString();
     // Require the verified intended value on the latest composer even if
     // Android recreated the original editor node after writing.
     if(actual.equals(expected)){
      lastDraftEditor=AccessibilityNodeInfo.obtain(updated.node);
      lastDraftValue=actual;lastDraftHeader=header;lastDraftAddition=text;
     }
    }
   }finally{latest.recycle();}
   // A successful SET_TEXT alone is not proof of the intended current field.
   if(lastDraftEditor==null)return "draft_text_requested_not_verified";
  }
  return result;
 }
 /** Internal V4 adapter for a future current-request-scoped planner. This is
  * deliberately not exposed as a Gemini tool or generic manual click. Reuses
  * the current guarded writer, never an arbitrary SET_TEXT or send action. */
 String appendIndexedDraft(V4ScreenIndex.Snapshot shown,int number,String text,String liveId,String expectedChat){
  if(shown==null||!LiveDraftInput.validRequest(text)||!directAllowed(liveId)||planBusy||voicePending||
     !target.equals(shown.pkg)||shown.generation!=serial)return "draft_field_changed";
  String pkg=target;
  AccessibilityNodeInfo tree=root();if(tree==null)return "foreground_app_unavailable";
  AccessibilityNodeInfo node=null;
  try(LiveDraftInput.Selection selection=LiveDraftInput.select(tree,pkg)){
   String header=whatsappHeader(tree,pkg);
   // Do not expand existing WhatsApp write support to personal accounts.
   if(isWhatsApp(pkg)&&(!LiveWhatsAppSequence.PACKAGE.equals(pkg)||expectedChat==null||
      header.isEmpty()||!LiveVisibleTargets.directChatTitle(header,expectedChat)||
      !WhatsAppBusinessTrial.allowed(pkg,header)||!LiveVoiceService.permitsBusinessChatMutation(header)))return "chat_target_not_verified";
   if(selection.node==null)return selection.status;
   V4ScreenIndex.Snapshot fresh=readIndex(tree,serial);
   V4ScreenIndex.Element chosen=V4IndexedAction.resolve(shown,fresh,number,V4ScreenIndex.APPEND_TEXT,SystemClock.elapsedRealtime());
   if(chosen==null)return "draft_field_changed";
   node=AccessibilityNodeInfo.obtain(tree);
   for(int child:chosen.path()){
    if(node==null||blocked(node))return "draft_field_changed";
    AccessibilityNodeInfo next=node.getChild(child);node.recycle();node=next;
   }
   if(node==null||!node.equals(selection.node)||!node.refresh()||
      !chosen.same(indexedElement(node,chosen.path(),chosen.window))||!directAllowed(liveId))return "draft_field_changed";
   // Consume the index before mutation, even when the writer cannot verify it.
   serial++;
   AccessibilityNodeInfo latest=root();if(latest==null)return "draft_field_changed";
   try{
    if(!directAllowed(liveId)||!pkg.equals(target)||!header.equals(whatsappHeader(latest,pkg)))return "draft_field_changed";
    return writeAndRemember(latest,pkg,selection,text,true);
   }finally{latest.recycle();}
  }catch(RuntimeException ex){return "draft_write_unavailable";}
  finally{if(node!=null)node.recycle();tree.recycle();}
 }
 /** Build the unique editor's path without treating the eligible editable
  * leaf as a protected ancestor. Never traverse a password/sensitive parent. */
 private int[] draftPath(AccessibilityNodeInfo tree,AccessibilityNodeInfo editor,String pkg){
  if(tree==null||editor==null||!LiveDraftInput.eligible(editor,pkg,tree.getWindowId()))return null;
  List<Integer> reverse=new ArrayList<>();
  AccessibilityNodeInfo n=AccessibilityNodeInfo.obtain(editor);
  try{
   while(!n.equals(tree)){
    if(reverse.size()>=16)return null;
    AccessibilityNodeInfo parent=n.getParent();if(parent==null)return null;
    try{
     if(!attachmentSafe(parent,tree,pkg)||parent.getChildCount()>MAX_NODES)return null;
     int index=-1;
     for(int i=0;i<parent.getChildCount();i++){
      AccessibilityNodeInfo child=parent.getChild(i);if(child==null)return null;
      try{if(n.equals(child)){if(index>=0)return null;index=i;}}finally{child.recycle();}
     }
     if(index<0)return null;reverse.add(index);
     n.recycle();n=AccessibilityNodeInfo.obtain(parent);
    }finally{parent.recycle();}
   }
   int[] path=new int[reverse.size()];for(int i=0;i<path.length;i++)path[i]=reverse.get(path.length-1-i);
   return path;
  }finally{n.recycle();}
 }
 private V4ScreenIndex.Element draftProjection(AccessibilityNodeInfo tree,String pkg,LiveDraftInput.Selection field){
  if(field==null||field.node==null||!field.node.refresh()||
     !LiveDraftInput.eligible(field.node,pkg,tree.getWindowId()))return null;
  String raw=field.node.getText()==null?"":field.node.getText().toString();
  if(!field.existing.equals(raw)||field.showingHint!=field.node.isShowingHintText())return null;
  int[] path=draftPath(tree,field.node,pkg);
  return path==null?null:indexedElement(field.node,path,tree.getWindowId());
 }
 /** Current live writing uses the same goal runner as navigation. The
  * request text remains local to the writer; the planner sees only a
  * synthetic editor capability, never its content or fingerprint. */
 private String runDraftGoal(AccessibilityNodeInfo first,String pkg,LiveDraftInput.Selection field,String text,
                             String scope,String callId,boolean explicitAppend,boolean requireEmpty){
  if(!LiveDraftInput.validRequest(text))return "invalid_draft";
  String header=whatsappHeader(first,pkg);
  int window=first.getWindowId();
  V4ScreenIndex.Element initial=draftProjection(first,pkg,field);
  if(initial==null||!initial.supports(V4ScreenIndex.APPEND_TEXT))return "draft_field_changed";
  String desired=LiveDraftInput.expectedText(first,pkg,field,text);
  if(desired==null)return "draft_length_limit_preserved";
  final String[] result={"draft_field_changed"};
  final boolean[] goal={false};
  V4GoalRunner.Device device=new V4GoalRunner.Device(){
   public boolean active(){return pkg.equals(target)&&directAllowed(scope)&&!planBusy&&!voicePending;}
   public boolean permits(V4ScreenIndex.Element e,int action){
    return active()&&action==V4ScreenIndex.APPEND_TEXT&&initial.same(e);
   }
   public V4ScreenIndex.Snapshot observe(long generation){
    if(!active())return null;
    return new V4ScreenIndex.Snapshot(pkg,window,generation,SystemClock.elapsedRealtime(),true,Collections.singletonList(initial));
   }
   public V4GoalRunner.Dispatch dispatch(V4PlanningLoop.Ticket ticket,V4GoalRunner.FreshGate gate){
    if(!active())return V4GoalRunner.Dispatch.FAILED;
    AccessibilityNodeInfo fresh=root();if(fresh==null)return V4GoalRunner.Dispatch.FAILED;
    final boolean[] dispatched={false};
    try{
     if(fresh.getWindowId()!=window||!header.equals(whatsappHeader(fresh,pkg)))return V4GoalRunner.Dispatch.FAILED;
     result[0]=writeAndRemember(fresh,pkg,field,text,explicitAppend,(current,combined)->{
      if(!active()||!desired.equals(combined)||!field.node.equals(current.node))return false;
      // Recheck both the live active window and unique editor immediately
      // before the existing writer is allowed to call ACTION_SET_TEXT.
      AccessibilityNodeInfo latest=root();if(latest==null)return false;
      try(LiveDraftInput.Selection selected=LiveDraftInput.select(latest,pkg)){
       if(latest.getWindowId()!=window||!header.equals(whatsappHeader(latest,pkg))||
          selected.node==null||!selected.node.equals(current.node)||
          (requireEmpty&&!"".equals(LiveDraftInput.composerValue(latest,pkg,selected)))||
          (WhatsAppBusinessTrial.PACKAGE.equals(pkg)&&!LiveVoiceService.permitsBusinessChatMutation(header)))return false;
       V4ScreenIndex.Element now=draftProjection(latest,pkg,selected);
       if(!initial.same(now)||!active())return false;
       V4ScreenIndex.Snapshot snapshot=new V4ScreenIndex.Snapshot(pkg,window,ticket.screen.generation,
         SystemClock.elapsedRealtime(),true,Collections.singletonList(now));
       // The writer's own refreshed node must still have the observed value.
       if(!current.node.refresh()||!LiveDraftInput.eligible(current.node,pkg,window))return false;
       String raw=current.node.getText()==null?"":current.node.getText().toString();
       if(!current.existing.equals(raw)||current.showingHint!=current.node.isShowingHintText())return false;
       dispatched[0]=gate.authorize(snapshot);
       if(dispatched[0])serial++;
       return dispatched[0];
      }finally{latest.recycle();}
     });
     goal[0]=LiveWhatsAppSequence.verified("write",result[0])&&lastDraftEditor!=null&&desired.equals(lastDraftValue)&&header.equals(lastDraftHeader);
     if(!dispatched[0])return V4GoalRunner.Dispatch.FAILED;
     return goal[0]?V4GoalRunner.Dispatch.REQUESTED:V4GoalRunner.Dispatch.UNKNOWN;
    }catch(RuntimeException ex){result[0]="draft_write_unavailable";return dispatched[0]?V4GoalRunner.Dispatch.UNKNOWN:V4GoalRunner.Dispatch.FAILED;}
    finally{fresh.recycle();}
   }
   public boolean goalVerified(){return active()&&goal[0];}
  };
  V4GoalRunner runner=new V4GoalRunner(callId,pkg,V4ScreenIndex.APPEND_TEXT,1,device,
    screen->new V4GoalRunner.Choice(1,V4ScreenIndex.APPEND_TEXT),SystemClock::elapsedRealtime);
  try{
   runner.step();
   if(runner.waiting())runner.receipt(goal[0]?V4PlanningLoop.Outcome.VERIFIED_STEP:V4PlanningLoop.Outcome.UNKNOWN);
   if(LiveWhatsAppSequence.verified("write",result[0])&&!runner.completed()){
    forgetDraft();return "draft_text_requested_not_verified";
   }
   return result[0];
  }finally{runner.cancel();}
 }
 String liveWriteDraft(String text,String liveId,String callId){
  return writeDraftInChat(text,liveId,callId,null);
 }
 String writeDraftInChat(String text,String liveId,String callId,String expectedChat){return writeDraftInChat(text,liveId,callId,expectedChat,false);}
 String writeFreshDraftInChat(String text,String liveId,String callId,String expectedChat){return writeDraftInChat(text,liveId,callId,expectedChat,true);}
 private String writeDraftInChat(String text,String liveId,String callId,String expectedChat,boolean requireEmpty){
  if(!LiveDraftInput.validRequest(text))return "invalid_draft";
  String preparation=prepareForeground(liveId);
  if(!preparation.isEmpty())return preparation;
  if(!directAllowed(liveId)||planBusy||voicePending)return "screen_lab_busy";
  String pkg=target;
  AccessibilityNodeInfo first=root();
  if(first==null)return "foreground_app_unavailable";
  try(LiveDraftInput.Selection selection=LiveDraftInput.select(first,pkg)){
   if(selection.node==null)return selection.status;
   if(requireEmpty&&!"".equals(LiveDraftInput.composerValue(first,pkg,selection)))return "compound_existing_draft_preserved";
   String initialHeader=whatsappHeader(first,pkg);
   if(expectedChat!=null&&(!LiveWhatsAppSequence.PACKAGE.equals(pkg)||initialHeader.isEmpty()
     ||!LiveVisibleTargets.directChatTitle(initialHeader,expectedChat)))return "sequence_context_changed";
   if(WhatsAppBusinessTrial.PACKAGE.equals(pkg)&&!WhatsAppBusinessTrial.allowed(pkg,initialHeader))return "trial_chat_required";
   if(!directAllowed(liveId)||!pkg.equals(target))return "draft_field_changed";
   return runDraftGoal(first,pkg,selection,text,liveId,callId,false,requireEmpty);
  }finally{first.recycle();}
 }
 String continueDraft(String text,String liveId,String callId){
  String preparation=prepareForeground(liveId);
  if(!preparation.isEmpty())return preparation;
  if(planBusy||voicePending||!directAllowed(liveId))return "screen_lab_busy";
  AccessibilityNodeInfo tree=root();
  if(tree==null)return "foreground_app_unavailable";
  try(LiveDraftInput.Selection field=LiveDraftInput.select(tree,target)){
   if(lastDraftEditor==null||field.node==null||!lastDraftEditor.equals(field.node)
      ||field.showingHint||!field.existing.equals(lastDraftValue)||!lastDraftHeader.equals(whatsappHeader(tree,target)))return "draft_field_changed";
   return runDraftGoal(tree,target,field,text,liveId,callId,true,false);
  }finally{tree.recycle();}
 }
 private String whatsappHeader(AccessibilityNodeInfo tree,String pkg){
  if(!"com.whatsapp".equals(pkg)&&!"com.whatsapp.w4b".equals(pkg))return "";
  AccessibilityNodeInfo header=uniqueView(tree,pkg,"conversation_contact_name");
  if(header==null)return "";
  try{return header.getText()==null?"":header.getText().toString();}finally{header.recycle();}
 }
 private AccessibilityNodeInfo uniqueView(AccessibilityNodeInfo tree,String pkg,String name){
  List<AccessibilityNodeInfo> nodes=tree.findAccessibilityNodeInfosByViewId(pkg+":id/"+name);
  if(nodes==null)return null;
  AccessibilityNodeInfo result=null;int count=0;
  for(AccessibilityNodeInfo n:nodes){
   try{
    if(n.getWindowId()!=tree.getWindowId()||!pkg.contentEquals(String.valueOf(n.getPackageName()))||
       !n.isVisibleToUser()||!n.isEnabled()||blocked(n))continue;
    if(++count==1)result=AccessibilityNodeInfo.obtain(n);
   }finally{n.recycle();}
  }
  if(count==1)return result;
  if(result!=null)result.recycle();
  return null;
 }
 String clearWrittenDraft(String scope){
  String prep=prepareForeground(scope);
  if(!prep.isEmpty())return prep;
  AccessibilityNodeInfo tree=root();
  if(tree==null)return "draft_field_changed";
  try(LiveDraftInput.Selection field=LiveDraftInput.select(tree,target)){
   if(lastDraftEditor==null||field.node==null||!lastDraftEditor.equals(field.node)||!field.node.refresh()
      ||!lastDraftHeader.equals(whatsappHeader(tree,target))||field.node.getText()==null
      ||!lastDraftValue.contentEquals(field.node.getText())||!directAllowed(scope))return "draft_field_changed";
   Bundle args=new Bundle();
   args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,"");
   if(!field.node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,args))return "draft_clear_failed";
   forgetDraft();
   return field.node.refresh()&&(field.node.isShowingHintText()||android.text.TextUtils.isEmpty(field.node.getText()))
     ?"draft_cleared":"draft_clear_unverified";
  }finally{tree.recycle();}
 }
 // Explicit, literal, unique message deletion. Local-only confirmation.
 private AccessibilityNodeInfo uniqueMessageRow(AccessibilityNodeInfo tree,String pkg,String text){
  AccessibilityNodeInfo found=null;int count=0;
  List<AccessibilityNodeInfo> nodes=tree.findAccessibilityNodeInfosByViewId(pkg+":id/message_text");
  if(nodes==null)return null;
  for(AccessibilityNodeInfo n:nodes)try{
   if(!attachmentSafe(n,tree,pkg)||n.getText()==null||!text.contentEquals(n.getText()))continue;
   count++;
   AccessibilityNodeInfo cur=AccessibilityNodeInfo.obtain(n);
   for(int depth=0;cur!=null&&depth<5;depth++){
    if(!attachmentSafe(cur,tree,pkg)||cur.isScrollable()||cur.getCollectionInfo()!=null){cur.recycle();cur=null;break;}
    if(cur.isLongClickable()){if(found==null)found=cur;else cur.recycle();cur=null;break;}
    AccessibilityNodeInfo parent=cur.getParent();cur.recycle();cur=parent;
   }
   if(cur!=null)cur.recycle();
  }finally{n.recycle();}
  if(count==1)return found;
  if(found!=null)found.recycle();return null;
 }
 private AccessibilityNodeInfo deleteToolbar(AccessibilityNodeInfo tree,String pkg){
  return attachmentControl(tree,pkg,new String[]{"menuitem_delete","action_delete","delete_message"},"Delete","حذف","حذف الرسالة");
 }
 private boolean singleMessageSelected(AccessibilityNodeInfo tree,String pkg,AccessibilityNodeInfo row){
  if(!row.isSelected()&&!row.isChecked())return false;
  for(String id:new String[]{"selection_count","action_mode_title","selection_toolbar_title","selected_count"}){
   AccessibilityNodeInfo n=uniqueView(tree,pkg,id);if(n==null)continue;
   try{if("1".equals(LiveDirectNavigation.norm(String.valueOf(n.getText()))))return true;}finally{n.recycle();}
  }
  return false;
 }
 String deleteExactMessage(String text,String scope,String callId){
  if(text==null||text.trim().isEmpty()||text.length()>1000)return "delete_exact_text_required";
  String prep=prepareForeground(scope);if(!prep.isEmpty())return prep;
  if(!WhatsAppBusinessTrial.PACKAGE.equals(target)||!directAllowed(scope))return "trial_chat_required";
  String pkg=target;AccessibilityNodeInfo tree=root();if(tree==null)return "selected_app_not_visible";
  try{
   String header=whatsappHeader(tree,pkg);if(header.isEmpty())return "trial_chat_required";
   if(!LiveVoiceService.permitsBusinessChatMutation(header))return "chat_target_not_verified";
   AccessibilityNodeInfo existing=deleteToolbar(tree,pkg);
   if(existing!=null){existing.recycle();return "delete_selection_changed";}
   AccessibilityNodeInfo row=uniqueMessageRow(tree,pkg,text);
   if(row==null)return "delete_message_not_unique";
   try{
    AccessibilityNodeInfo fresh=root();if(fresh==null)return "delete_selection_changed";
    try{
     AccessibilityNodeInfo check=uniqueMessageRow(fresh,pkg,text);
     if(check==null)return "delete_message_not_unique";
     try{
      if(!header.equals(whatsappHeader(fresh,pkg))||!check.equals(row)||!check.refresh()||!attachmentSafe(check,fresh,pkg)||!check.isLongClickable()||!directAllowed(scope))return "delete_selection_changed";
      if(!check.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK))return "delete_selection_changed";
     }finally{check.recycle();}
    }finally{fresh.recycle();}
    long action=++serial;planBusy=true;
    h.postDelayed(()->continueMessageDelete(action,pkg,header,text,scope,callId,0,false),110);
    return "delete_message_pending";
   }finally{row.recycle();}
  }finally{tree.recycle();}
 }
 private void continueMessageDelete(long action,String pkg,String header,String text,String scope,String callId,int attempt,boolean dialog){
  if(action!=serial||!pkg.equals(target)||!directAllowed(scope)||!planBusy)return;
  String result="delete_selection_unverified";
  AccessibilityNodeInfo tree=root();
  if(tree!=null)try{
   if(header.equals(whatsappHeader(tree,pkg))){
    if(dialog){
     // Only an explicit local-only delete label; never a generic positive button.
     AccessibilityNodeInfo button=attachmentControl(tree,pkg,new String[0],"Delete for me","حذف لدي","حذف لديّ","حذف عندي","حذف لي");
     if(button!=null)try{
      if(button.refresh()&&attachmentSafe(button,tree,pkg)&&button.isClickable()&&directAllowed(scope))
       result=button.performAction(AccessibilityNodeInfo.ACTION_CLICK)?"delete_local_requested_not_verified":"delete_selection_changed";
     }finally{button.recycle();}
    }else{
     AccessibilityNodeInfo row=uniqueMessageRow(tree,pkg,text);
     if(row!=null)try{
      if(singleMessageSelected(tree,pkg,row)){
       AccessibilityNodeInfo delete=deleteToolbar(tree,pkg);
       if(delete!=null)try{
        if(delete.refresh()&&attachmentSafe(delete,tree,pkg)&&delete.isClickable()&&directAllowed(scope)&&delete.performAction(AccessibilityNodeInfo.ACTION_CLICK)){
         h.postDelayed(()->continueMessageDelete(action,pkg,header,text,scope,callId,0,true),110);return;
        }
       }finally{delete.recycle();}
      }
     }finally{row.recycle();}
    }
   }
  }finally{tree.recycle();}
  if("delete_selection_unverified".equals(result)&&attempt<5){
   h.postDelayed(()->continueMessageDelete(action,pkg,header,text,scope,callId,attempt+1,dialog),140);return;
  }
  planBusy=false;LiveVoiceService.reportNavigationReview(scope,callId,result);
 }
 String loginToClinicDemo(String scope){
  String prep=prepareForeground(scope);
  if(!prep.isEmpty())return prep;
  String addressId;
  if("com.android.chrome".equals(target))addressId="url_bar";
  else if("com.sec.android.app.sbrowser".equals(target))addressId="location_bar_edit_text";
  else return "clinic_site_unverified";
  AccessibilityNodeInfo tree=root();if(tree==null)return "clinic_site_unverified";
  try{
   List<AccessibilityNodeInfo> bars=tree.findAccessibilityNodeInfosByViewId(target+":id/"+addressId);
   boolean trusted=false;
   if(bars!=null)for(AccessibilityNodeInfo bar:bars)try{
    if(bars.size()!=1||!bar.isVisibleToUser()||bar.isFocused()||bar.isPassword()||bar.getText()==null)continue;
    String url=bar.getText().toString().trim();
    android.net.Uri page=android.net.Uri.parse(url.contains("://")?url:"https://"+url);
    trusted="https".equals(page.getScheme())&&"alnmaacompany.com".equalsIgnoreCase(page.getHost())&&page.getUserInfo()==null;
   }finally{bar.recycle();}
   if(!trusted)return "clinic_site_unverified";
   // Query only the button. Do not read, store or transmit form values.
   List<AccessibilityNodeInfo> buttons=tree.findAccessibilityNodeInfosByText("دخول");
   AccessibilityNodeInfo selected=null;int count=0;
   if(buttons!=null)for(AccessibilityNodeInfo n:buttons)try{
    if(!target.contentEquals(String.valueOf(n.getPackageName()))||n.getWindowId()!=tree.getWindowId()
       ||!n.isVisibleToUser()||!n.isEnabled()||!n.isClickable()||n.isEditable()||n.isPassword()
       ||!String.valueOf(n.getClassName()).endsWith("Button")||!"دخول".contentEquals(String.valueOf(n.getText())))continue;
    if(++count==1)selected=AccessibilityNodeInfo.obtain(n);
   }finally{n.recycle();}
   if(selected==null)return "clinic_button_unavailable";
   try{return count==1&&selected.refresh()&&directAllowed(scope)&&selected.performAction(AccessibilityNodeInfo.ACTION_CLICK)
     ?"clinic_login_requested":"clinic_button_unavailable";}finally{selected.recycle();}
  }finally{tree.recycle();}
 }
 String sendNewMessage(String text,String scope,String callId){
  if(!LiveDraftInput.validRequest(text))return "send_text_or_recipient_unclear";
  String prep=prepareForeground(scope);
  if(!prep.isEmpty())return prep;
  if(!WhatsAppBusinessTrial.PACKAGE.equals(target)||!directAllowed(scope))return "trial_chat_required";
  AccessibilityNodeInfo tree=root();if(tree==null)return "selected_app_not_visible";
  try(LiveDraftInput.Selection field=LiveDraftInput.select(tree,target)){
   String header=whatsappHeader(tree,target);
   if(!WhatsAppBusinessTrial.allowed(target,header))return "trial_chat_required";
   if(field.node==null)return field.status;
   String before=LiveDraftInput.composerValue(tree,target,field);
   if(before==null||!before.isEmpty())return "send_existing_draft_preserved";
   AccessibilityNodeInfo fresh=root();if(fresh==null)return "draft_field_changed";
   try{
    if(!header.equals(whatsappHeader(fresh,target)))return "draft_field_changed";
    String result=writeAndRemember(fresh,target,field,text,true);
    if(!"draft_text_verified_not_sent".equals(result))return result;
    // Reacquire the composer after the verified write, not the stale editor.
    if(lastDraftEditor==null||!text.equals(lastDraftValue)||!header.equals(lastDraftHeader))return "send_draft_changed";
   }finally{fresh.recycle();}
  }finally{tree.recycle();}
  return sendWrittenDraft(scope,callId);
 }
 String sendCurrentComposer(String scope,String callId){
  String prep=prepareForeground(scope);if(!prep.isEmpty())return prep;
  if(!WhatsAppBusinessTrial.PACKAGE.equals(target)||!directAllowed(scope))return "trial_chat_required";
  AccessibilityNodeInfo tree=root();if(tree==null)return "selected_app_not_visible";
  try(LiveDraftInput.Selection field=LiveDraftInput.select(tree,target)){
   String header=whatsappHeader(tree,target);
   if(!WhatsAppBusinessTrial.allowed(target,header)||field.node==null)return "trial_chat_required";
   String value=LiveDraftInput.composerValue(tree,target,field);
   if(value==null||value.trim().isEmpty()||!field.node.refresh()||field.node.isShowingHintText()||field.node.getText()==null||!value.contentEquals(field.node.getText()))return "send_draft_unavailable";
   forgetDraft();lastDraftEditor=AccessibilityNodeInfo.obtain(field.node);lastDraftHeader=header;lastDraftValue=value;lastDraftAddition="";
  }finally{tree.recycle();}
  return sendWrittenDraft(scope,callId);
 }
 String sendCompoundDraft(String expectedChat,String exactText,String scope,String callId){
  if(hasAttachment(scope)||expectedChat==null||!expectedChat.equals(lastDraftHeader)||exactText==null||!exactText.equals(lastDraftValue)||!sequenceScreenVerified("chat",expectedChat))return "compound_send_unconfirmed";
  return sendWrittenDraft(scope,callId);
 }
 String sendWrittenDraft(String scope,String callId){
  String preparation=prepareForeground(scope);
  if(!preparation.isEmpty())return preparation;
  if(planBusy||voicePending||!directAllowed(scope))return "screen_lab_busy";
  if(lastDraftEditor==null||lastDraftHeader.isEmpty()||lastDraftValue==null||lastDraftValue.isEmpty())return "send_verified_draft_required";
  if(!WhatsAppBusinessTrial.allowed(target,lastDraftHeader))return "trial_chat_required";
  if(!LiveVoiceService.permitsBusinessChatMutation(lastDraftHeader))return "chat_target_not_verified";
  String pkg=target,header=lastDraftHeader,value=lastDraftValue;
  long operation=++serial;
  String result=trySendOnce(pkg,header,value,scope,callId,operation);
  if("send_button_waiting".equals(result)){
   planBusy=true;
   h.postDelayed(()->waitForSendButton(operation,pkg,header,value,scope,callId,0),120);
  }
  return result;
 }
 private boolean matchingComposer(AccessibilityNodeInfo tree,LiveDraftInput.Selection field,String pkg,String header,String value){
  return lastDraftEditor!=null&&field.node!=null&&lastDraftEditor.getWindowId()==field.node.getWindowId()
    &&(pkg+":id/entry").equals(field.node.getViewIdResourceName())&&field.node.refresh()
    &&!field.node.isShowingHintText()&&field.node.getText()!=null&&value.contentEquals(field.node.getText())
    &&WhatsAppBusinessTrial.sameChat(pkg,header,whatsappHeader(tree,pkg))&&LiveVoiceService.permitsBusinessChatMutation(header)&&header.equals(lastDraftHeader)&&value.equals(lastDraftValue);
 }
 private boolean nearComposer(AccessibilityNodeInfo button,AccessibilityNodeInfo field){
  android.graphics.Rect b=new android.graphics.Rect(),c=new android.graphics.Rect();
  button.getBoundsInScreen(b);field.getBoundsInScreen(c);
  return !b.isEmpty()&&!c.isEmpty()&&Math.abs(b.centerY()-c.centerY())<=Math.max(dp(64),c.height());
 }
 private boolean eligibleSendButton(AccessibilityNodeInfo n,AccessibilityNodeInfo tree,AccessibilityNodeInfo field,String pkg,boolean knownId){
  if(!pkg.contentEquals(String.valueOf(n.getPackageName()))||n.getWindowId()!=tree.getWindowId()||blocked(n)
    ||!n.isEnabled()||!n.isVisibleToUser()||!n.isClickable()||!nearComposer(n,field))return false;
  String cls=String.valueOf(n.getClassName());
  if(knownId)return true;
  String label=n.getContentDescription()!=null?n.getContentDescription().toString():String.valueOf(n.getText());
  return cls.endsWith("Button")&&Arrays.asList("send","ارسال","ارسال الرساله","send message").contains(LiveVisibleTargets.normalize(label));
 }
 private AccessibilityNodeInfo findSendButton(AccessibilityNodeInfo tree,AccessibilityNodeInfo field,String pkg){
  AccessibilityNodeInfo chosen=null;
  for(String id:new String[]{"send","send_button","send_message_btn"}){
   AccessibilityNodeInfo n=uniqueView(tree,pkg,id);if(n==null)continue;
   if(!eligibleSendButton(n,tree,field,pkg,true)){n.recycle();continue;}
   if(chosen!=null&&!chosen.equals(n)){chosen.recycle();n.recycle();return null;}
   if(chosen==null)chosen=n;else n.recycle();
  }
  if(chosen!=null)return chosen;
  // Only an exact, unique accessibility-labelled button adjacent to the
  // verified composer may substitute for a version-specific resource ID.
  for(String label:new String[]{"Send","Send message","إرسال","ارسال","إرسال الرسالة"}){
   List<AccessibilityNodeInfo> nodes=tree.findAccessibilityNodeInfosByText(label);
   if(nodes==null)continue;
   boolean ambiguous=false;
   for(AccessibilityNodeInfo n:nodes)try{
    if(!eligibleSendButton(n,tree,field,pkg,false))continue;
    if(chosen==null)chosen=AccessibilityNodeInfo.obtain(n);
    else if(!chosen.equals(n))ambiguous=true;
   }finally{n.recycle();}
   if(ambiguous){if(chosen!=null)chosen.recycle();return null;}
  }
  return chosen;
 }
 /** Read a fresh tree, validate the exact original draft and recipient,
  * then perform at most one click. Waiting retries only inspect readiness. */
 private String trySendOnce(String pkg,String header,String value,String scope,String callId,long operation){
  if(operation!=serial||!pkg.equals(target)||!directAllowed(scope))return "send_draft_changed";
  AccessibilityNodeInfo tree=root();if(tree==null)return "send_draft_changed";
  try(LiveDraftInput.Selection field=LiveDraftInput.select(tree,pkg)){
   if(!matchingComposer(tree,field,pkg,header,value))return "send_draft_changed";
   AccessibilityNodeInfo button=findSendButton(tree,field.node,pkg);
   if(button==null)return "send_button_waiting";
   try{
    String id=button.getViewIdResourceName();
    boolean known=Arrays.asList(pkg+":id/send",pkg+":id/send_button",pkg+":id/send_message_btn").contains(id);
    if(!button.refresh()||!eligibleSendButton(button,tree,field.node,pkg,known))return "send_button_waiting";
    if(!matchingComposer(tree,field,pkg,header,value)||!directAllowed(scope))return "send_draft_changed";
    // Invalidate before the only click. A false/uncertain outcome is never replayed.
    forgetDraft();
    if(!button.performAction(AccessibilityNodeInfo.ACTION_CLICK))return "send_click_rejected";
    h.postDelayed(()->verifySendComposer(operation,pkg,header,scope,callId,0),150);
    return "send_requested_not_verified";
   }finally{button.recycle();}
  }finally{tree.recycle();}
 }
 private void waitForSendButton(long operation,String pkg,String header,String value,String scope,String callId,int attempt){
  if(operation!=serial||!pkg.equals(target)||!directAllowed(scope)||!planBusy)return;
  String result=trySendOnce(pkg,header,value,scope,callId,operation);
  if("send_button_waiting".equals(result)&&attempt<5){
   h.postDelayed(()->waitForSendButton(operation,pkg,header,value,scope,callId,attempt+1),150);return;
  }
  planBusy=false;
  LiveVoiceService.reportNavigationReview(scope,callId,"send_button_waiting".equals(result)?"send_button_unavailable":result);
 }
 private void verifySendComposer(long operation,String pkg,String header,String scope,String callId,int attempt){
  if(operation!=serial||!pkg.equals(target)||!directAllowed(scope))return;
  AccessibilityNodeInfo tree=root();
  boolean empty=false;
  if(tree!=null)try(LiveDraftInput.Selection field=LiveDraftInput.select(tree,pkg)){
   empty=header.equals(whatsappHeader(tree,pkg))&&"".equals(LiveDraftInput.composerValue(tree,pkg,field));
  }finally{tree.recycle();}
  if(empty){LiveVoiceService.reportNavigationReview(scope,callId,"send_composer_cleared_not_delivery_verified");return;}
  if(attempt<5)h.postDelayed(()->verifySendComposer(operation,pkg,header,scope,callId,attempt+1),150);
  else LiveVoiceService.reportNavigationReview(scope,callId,"send_composer_unverified");
 }
 // Attachment selection is bound to the original WhatsApp Business chat.
 // A selection records an exact visible row; no picker row is clicked until
 // the user explicitly requests Send, as some document pickers send on tap.
 private int attachmentStage=0; // 1 menu, 2 picker, 3 row named, 4 send in flight
 private String attachmentScope="",attachmentHeader="",attachmentKind="",attachmentName="";
 private long attachmentUntil=0,attachmentSerial=0;
 private void clearAttachment(){
  attachmentStage=0;attachmentScope="";attachmentHeader="";attachmentKind="";attachmentName="";
  attachmentUntil=0;attachmentSerial++;
 }
 boolean hasAttachment(String scope){
  return attachmentStage!=0&&LiveAttachmentPolicy.live(scope,attachmentScope,SystemClock.elapsedRealtime(),attachmentUntil)
   &&directAllowed(scope);
 }
 boolean businessForeground(){
  AccessibilityNodeInfo tree=getRootInActiveWindow();if(tree==null)return false;
  try{return LiveAttachmentPolicy.WA.contentEquals(String.valueOf(tree.getPackageName()));}finally{tree.recycle();}
 }
 private boolean attachmentConsent(String scope){
  return hasAttachment(scope)&&target.equals(LiveAttachmentPolicy.WA)&&!planBusy&&!voicePending;
 }
 private boolean attachmentSafe(AccessibilityNodeInfo n,AccessibilityNodeInfo tree,String pkg){
  return n!=null&&n.getWindowId()==tree.getWindowId()&&pkg.contentEquals(String.valueOf(n.getPackageName()))
   &&n.isVisibleToUser()&&n.isEnabled()&&!blocked(n);
 }
 private boolean attachmentLabel(AccessibilityNodeInfo n,String... labels){
  return LiveAttachmentPolicy.exactLabel(String.valueOf(n.getText()),labels)
    ||LiveAttachmentPolicy.exactLabel(String.valueOf(n.getContentDescription()),labels);
 }
 private AccessibilityNodeInfo attachmentControl(AccessibilityNodeInfo tree,String pkg,String[] ids,String... labels){
  AccessibilityNodeInfo found=null;
  for(String id:ids){
   List<AccessibilityNodeInfo> nodes=tree.findAccessibilityNodeInfosByViewId(pkg+":id/"+id);
   if(nodes==null)continue;
   boolean ambiguous=false;
   for(AccessibilityNodeInfo n:nodes)try{
    if(!attachmentSafe(n,tree,pkg)||!n.isClickable())continue;
    if(found==null)found=AccessibilityNodeInfo.obtain(n);
    else if(!found.equals(n))ambiguous=true;
   }finally{n.recycle();}
   if(ambiguous){if(found!=null)found.recycle();return null;}
  }
  if(found!=null)return found;
  for(String label:labels){
   List<AccessibilityNodeInfo> nodes=tree.findAccessibilityNodeInfosByText(label);
   if(nodes==null)continue;
   boolean ambiguous=false;
   for(AccessibilityNodeInfo n:nodes)try{
    if(!attachmentSafe(n,tree,pkg)||!attachmentLabel(n,labels))continue;
    AccessibilityNodeInfo click=attachmentClickableAncestor(n,tree,pkg);
    if(click==null)continue;
    if(found==null)found=click;
    else {if(!found.equals(click))ambiguous=true;click.recycle();}
   }finally{n.recycle();}
   if(ambiguous){if(found!=null)found.recycle();return null;}
  }
  return found;
 }
 private AccessibilityNodeInfo attachmentClickableAncestor(AccessibilityNodeInfo n,AccessibilityNodeInfo tree,String pkg){
  AccessibilityNodeInfo cur=AccessibilityNodeInfo.obtain(n);
  for(int depth=0;cur!=null&&depth<=4;depth++){
   if(!attachmentSafe(cur,tree,pkg)||cur.isScrollable()||cur.getCollectionInfo()!=null){cur.recycle();return null;}
   if(cur.isClickable())return cur;
   AccessibilityNodeInfo parent=cur.getParent();cur.recycle();cur=parent;
  }
  if(cur!=null)cur.recycle();return null;
 }
 String openAttachmentMenu(String scope,String callId){
  if(hasAttachment(scope))return "attachment_already_active";
  String prep=prepareForeground(scope);if(!prep.isEmpty())return prep;
  if(!LiveAttachmentPolicy.WA.equals(target)||!directAllowed(scope))return "trial_chat_required";
  AccessibilityNodeInfo tree=root();if(tree==null)return "attachment_chat_unverified";
  try(LiveDraftInput.Selection field=LiveDraftInput.select(tree,target)){
   String header=whatsappHeader(tree,target);
   if(header.isEmpty()||field.node==null)return "attachment_chat_unverified";
   if(!LiveVoiceService.permitsBusinessChatMutation(header))return "chat_target_not_verified";
   AccessibilityNodeInfo button=attachmentControl(tree,target,new String[]{"input_attach_button","attach","attach_button","attachment_button"},"Attach","Attachment","Attach file","إرفاق","المرفقات","إرفاق ملف");
   if(button==null)return "attachment_control_unavailable";
   try{
    if(!button.refresh()||!attachmentSafe(button,tree,target)||!button.isClickable()||!nearComposer(button,field.node)||!directAllowed(scope))return "attachment_control_unavailable";
    // Revalidate recipient and composer on the foreground window before tap.
    AccessibilityNodeInfo fresh=root();if(fresh==null)return "attachment_chat_unverified";
    try{if(!header.equals(whatsappHeader(fresh,target)))return "attachment_chat_unverified";}finally{fresh.recycle();}
    if(!button.performAction(AccessibilityNodeInfo.ACTION_CLICK))return "attachment_click_rejected";
    attachmentStage=1;attachmentScope=scope;attachmentHeader=header;attachmentUntil=SystemClock.elapsedRealtime()+LiveAttachmentPolicy.TTL;
    ++attachmentSerial;
    // Extend only this short, explicitly started workflow; permission remains revocable.
    until=attachmentUntil;h.removeCallbacks(expiry);h.postDelayed(expiry,LiveAttachmentPolicy.TTL);
    return "attachment_menu_requested_not_verified";
   }finally{button.recycle();}
  }finally{tree.recycle();}
 }
 /** Open the explicitly requested attachment UI without selecting or sending a file.
  * If needed, wait for the menu to render; never repeat a dispatched click. */
 String prepareAttachment(String kind,String scope,String callId){
  if(!V3ScreenEvidence.attachmentKind(kind))return "attachment_kind_unavailable";
  if("menu".equals(kind))return openAttachmentMenu(scope,callId);
  if(hasAttachment(scope))return chooseAttachmentKind(kind,scope,callId);
  String result=openAttachmentMenu(scope,callId);
  if(!"attachment_menu_requested_not_verified".equals(result))return result;
  long generation=attachmentSerial;
  h.postDelayed(()->continuePreparedAttachment(generation,kind,scope,callId,0),100);
  return "attachment_picker_pending";
 }
 private void continuePreparedAttachment(long generation,String kind,String scope,String callId,int attempt){
  if(generation!=attachmentSerial||!attachmentConsent(scope)||attachmentStage!=1){
   LiveVoiceService.reportNavigationReview(scope,callId,"attachment_selection_changed");return;
  }
  String result=chooseAttachmentKind(kind,scope,callId);
  // This result is produced only before performAction. No retry of a click.
  if("attachment_control_unavailable".equals(result)&&attempt<15){
   h.postDelayed(()->continuePreparedAttachment(generation,kind,scope,callId,attempt+1),100);return;
  }
  LiveVoiceService.reportNavigationReview(scope,callId,result);
 }
 String chooseAttachmentKind(String kind,String scope,String callId){
  if(!attachmentConsent(scope)||attachmentStage!=1)return "attachment_menu_required";
  if(!"image".equals(kind)&&!"file".equals(kind))return "attachment_kind_unavailable";
  AccessibilityNodeInfo tree=root();if(tree==null)return "attachment_menu_required";
  try{
   String header=whatsappHeader(tree,target);
   if(!header.isEmpty()&&!attachmentHeader.equals(header)){clearAttachment();return "attachment_chat_unverified";}
   AccessibilityNodeInfo button="image".equals(kind)?
     attachmentControl(tree,target,new String[]{"pickfiletype_gallery_holder","pickfiletype_gallery","gallery"},"Gallery","Photos","المعرض","معرض الصور","الصور"):
     attachmentControl(tree,target,new String[]{"pickfiletype_document_holder","pickfiletype_document","document"},"Document","Documents","مستند","المستندات","ملف","الملفات");
   if(button==null)return "attachment_control_unavailable";
   try{
    if(!button.refresh()||!attachmentSafe(button,tree,target)||!button.isClickable()||!attachmentConsent(scope))return "attachment_control_unavailable";
    if(!button.performAction(AccessibilityNodeInfo.ACTION_CLICK))return "attachment_click_rejected";
    attachmentKind=kind;attachmentStage=2;
    return "attachment_picker_requested_not_verified";
   }finally{button.recycle();}
  }finally{tree.recycle();}
 }
 private boolean visibleResource(AccessibilityNodeInfo tree,String pkg,String id){
  List<AccessibilityNodeInfo> nodes=tree.findAccessibilityNodeInfosByViewId(pkg+":id/"+id);
  if(nodes==null)return false;
  boolean present=false;for(AccessibilityNodeInfo n:nodes)try{if(attachmentSafe(n,tree,pkg))present=true;}finally{n.recycle();}
  return present;
 }
 private boolean attachmentPicker(AccessibilityNodeInfo tree,String pkg){
  if(!LiveAttachmentPolicy.pickerPackage(pkg)||!LiveControlPreferences.allowed(this,pkg)||blocked(tree)||!tree.isVisibleToUser())return false;
  if(!LiveAttachmentPolicy.WA.equals(pkg))return true; // narrow system file/photo picker packages only after explicit menu tap
  // No file-row click on a conversation screen. Require known picker structure.
  if(!whatsappHeader(tree,pkg).isEmpty())return false;
  for(String id:new String[]{"document_picker_list","documents_list","file_list","media_picker_grid","gallery_grid","media_grid","gallery_list","recycler_view","document_picker_recycler_view","album_list"}){
   if(visibleResource(tree,pkg,id))return true;
  }
  // Some WhatsApp builds expose the picker heading but not its collection ID.
  return exactVisible(tree,pkg,"Gallery","Photos","Documents","Document","Select documents","Select photos","المعرض","الصور","المستندات","اختر المستندات","اختيار الصور");
 }
 private boolean exactVisible(AccessibilityNodeInfo tree,String pkg,String... labels){
  for(String label:labels){
   List<AccessibilityNodeInfo> nodes=tree.findAccessibilityNodeInfosByText(label);
   if(nodes==null)continue;
   boolean found=false;for(AccessibilityNodeInfo n:nodes)try{if(attachmentSafe(n,tree,pkg)&&attachmentLabel(n,labels))found=true;}finally{n.recycle();}
   if(found)return true;
  }
  return false;
 }
 private static final class AttachmentRow implements AutoCloseable {
  AccessibilityNodeInfo node;String name="";boolean ambiguous=false,incomplete=false;
  @Override public void close(){if(node!=null)node.recycle();node=null;}
 }
 private void scanAttachmentRows(AccessibilityNodeInfo n,AccessibilityNodeInfo tree,String pkg,String requested,AttachmentRow out,int[] budget,int depth){
  if(out.ambiguous||out.incomplete)return;
  if(++budget[0]>900||depth>28){out.incomplete=true;return;}
  if(!attachmentSafe(n,tree,pkg))return;
  for(CharSequence label:new CharSequence[]{n.getText(),n.getContentDescription()}){
   if(label==null)continue;
   String name=label.toString().trim();
   if(!LiveAttachmentPolicy.matchesName(requested,name))continue;
   AccessibilityNodeInfo row=attachmentClickableAncestor(n,tree,pkg);
   if(row==null)continue;
   if(out.node==null){out.node=row;out.name=name;}
   else{if(!out.node.equals(row)||!out.name.equals(name))out.ambiguous=true;row.recycle();}
  }
  for(int i=0;i<n.getChildCount()&&!out.ambiguous&&!out.incomplete;i++){
   AccessibilityNodeInfo child=n.getChild(i);if(child!=null)try{scanAttachmentRows(child,tree,pkg,requested,out,budget,depth+1);}finally{child.recycle();}
  }
 }
 private AttachmentRow findAttachmentRow(AccessibilityNodeInfo tree,String pkg,String requested){
  AttachmentRow out=new AttachmentRow();
  scanAttachmentRows(tree,tree,pkg,requested,out,new int[]{0},0);return out;
 }
 String selectAttachment(String requested,String scope,String callId){
  if(!attachmentConsent(scope)||(attachmentStage!=2&&attachmentStage!=3))return "attachment_picker_required";
  if(!LiveAttachmentPolicy.validName(requested))return "attachment_name_required";
  AccessibilityNodeInfo tree=getRootInActiveWindow();if(tree==null)return "attachment_picker_required";
  String pkg=String.valueOf(tree.getPackageName());
  try{
   if(!attachmentPicker(tree,pkg))return "attachment_picker_unverified";
   try(AttachmentRow row=findAttachmentRow(tree,pkg,requested)){
    if(row.ambiguous||row.incomplete)return "attachment_name_ambiguous";
    if(row.node==null)return "attachment_name_not_visible";
    attachmentName=row.name;attachmentStage=3;
    return "attachment_selected_not_sent";
   }
  }finally{tree.recycle();}
 }
 String cancelAttachment(String scope){
  if(!hasAttachment(scope))return "attachment_picker_required";
  clearAttachment();return "attachment_cancelled";
 }
 String sendSelectedAttachment(String requested,String scope,String callId){
  if(!attachmentConsent(scope)||(attachmentStage!=2&&attachmentStage!=3))return "attachment_picker_required";
  if(requested!=null&&!requested.trim().isEmpty()){
   String picked=selectAttachment(requested,scope,callId);
   if(!"attachment_selected_not_sent".equals(picked))return picked;
  }
  if(attachmentStage!=3||attachmentName.isEmpty())return "attachment_name_required";
  AccessibilityNodeInfo tree=getRootInActiveWindow();if(tree==null)return "attachment_picker_unverified";
  String pkg=String.valueOf(tree.getPackageName()),name=attachmentName,header=attachmentHeader;
  try{
   if(!attachmentPicker(tree,pkg))return "attachment_picker_unverified";
   try(AttachmentRow row=findAttachmentRow(tree,pkg,name)){
    if(row.ambiguous||row.incomplete||row.node==null||!name.equals(row.name))return "attachment_name_not_visible";
    if(!row.node.refresh()||!attachmentSafe(row.node,tree,pkg)||!row.node.isClickable()||!attachmentConsent(scope))return "attachment_selection_changed";
    long operation=++attachmentSerial;attachmentStage=4;
    // Exactly one row click, only on the user's explicit send command.
    if(!row.node.performAction(AccessibilityNodeInfo.ACTION_CLICK)){clearAttachment();return "attachment_click_rejected";}
    h.postDelayed(()->finishAttachmentSelection(operation,scope,callId,name,header,0),160);
    return "attachment_send_pending";
   }
  }finally{tree.recycle();}
 }
 private void finishAttachmentSelection(long operation,String scope,String callId,String name,String header,int attempt){
  if(operation!=attachmentSerial||attachmentStage!=4||!attachmentConsent(scope))return;
  AccessibilityNodeInfo tree=getRootInActiveWindow();
  if(tree!=null)try{
   String pkg=String.valueOf(tree.getPackageName());
   if(LiveAttachmentPolicy.WA.equals(pkg)&&attachmentSafe(tree,tree,pkg)){
    String current=whatsappHeader(tree,pkg);
    if(!current.isEmpty()){
     // The picker can return directly after a send. Do not click the ordinary
     // composer send button, and do not claim that delivery was verified.
     String result=current.equals(header)?"attachment_returned_to_chat_unverified":"attachment_chat_unverified";
     clearAttachment();LiveVoiceService.reportNavigationReview(scope,callId,result);return;
    }
    // Preview/confirmation must expose BOTH the exact recipient and exact file.
    // Unknown preview layouts, unlabeled thumbnails, or absent recipient stop.
    if(exactVisible(tree,pkg,header)&&exactVisible(tree,pkg,name)){
     AccessibilityNodeInfo send=attachmentControl(tree,pkg,new String[]{"send","send_button","send_message_btn","media_preview_send_button"},"Send","Send message","إرسال","ارسال","إرسال الملف","إرسال الصورة");
     if(send!=null)try{
      if(send.refresh()&&attachmentSafe(send,tree,pkg)&&send.isClickable()&&attachmentConsent(scope)){
       clearAttachment();
       String result=send.performAction(AccessibilityNodeInfo.ACTION_CLICK)?"attachment_send_requested_not_verified":"attachment_click_rejected";
       LiveVoiceService.reportNavigationReview(scope,callId,result);return;
      }
     }finally{send.recycle();}
    }
   }
  }finally{tree.recycle();}
  if(attempt<9){h.postDelayed(()->finishAttachmentSelection(operation,scope,callId,name,header,attempt+1),180);return;}
  clearAttachment();LiveVoiceService.reportNavigationReview(scope,callId,"attachment_preview_unverified");
 }
 String openCurrentTelegramSaved(String scope,String id){return openCurrentTelegramSaved(scope,id,null);}
 String openCurrentTelegramSaved(String scope,String id,String expectedPkg){
  String prep=prepareForeground(scope);
  if(!prep.isEmpty())return prep;
  if(!LiveVisibleTargets.telegram(target)||(expectedPkg!=null&&!expectedPkg.equals(target)))return "telegram_not_foreground";
  return liveNavigate("open","Saved Messages",scope,id,expectedPkg);
 }
 String bridgeBack(String scope,String id,String expectedPkg){
  if(expectedPkg==null||expectedPkg.isEmpty()||isWhatsApp(expectedPkg))return "navigation_control_changed";
  return liveNavigate("back","",scope,id,expectedPkg);
 }
 LiveScreenEvidence observeLayout(String scope,String expected){
  if(scope==null||scope.isEmpty()||!scope.equals(LiveVoiceService.navigationSessionId()))return null;
  AccessibilityNodeInfo tree=getRootInActiveWindow();
  if(tree==null)return null;
  try{
   if(tree.getPackageName()==null||!LiveControlPreferences.allowed(this,tree.getPackageName().toString()))return null;
   return LiveScreenEvidence.capture(tree,expected);
  }finally{tree.recycle();}
 }
 private boolean isWhatsApp(String pkg){return "com.whatsapp".equals(pkg)||"com.whatsapp.w4b".equals(pkg);}
 /** Read fresh local evidence; never substitute a click or a model claim. */
 String executionScreen(){
  AccessibilityNodeInfo tree=getRootInActiveWindow();if(tree==null)return "unavailable";
  try{
   String pkg=String.valueOf(tree.getPackageName());
   if(!LiveControlPreferences.allowed(this,pkg)||blocked(tree)||!tree.isVisibleToUser())return "unavailable";
   if(!isWhatsApp(pkg))return "other_authorized_app";
   String kind=LiveWhatsAppSequence.PACKAGE.equals(pkg)?"whatsapp_business":"whatsapp_personal";
   if(!whatsappHeader(tree,pkg).isEmpty())return kind+"_chat";
   for(String tab:new String[]{"chats","updates","calls","tools"})if(tabScreenVerified(tree,pkg,tab))return kind+"_"+tab;
   return kind;
  }finally{tree.recycle();}
 }
 /** Verify against the originally selected package. */
 boolean sequenceScreenVerified(String action,String value){return sequenceScreenVerified(LiveWhatsAppSequence.PACKAGE,action,value);}
 boolean sequenceScreenVerified(String expected,String action,String value){
  AccessibilityNodeInfo tree=getRootInActiveWindow();if(tree==null)return false;
  try{
   String pkg=String.valueOf(tree.getPackageName());
   if(!isWhatsApp(expected)||!expected.equals(pkg)||!LiveControlPreferences.allowed(this,pkg)||blocked(tree)||!tree.isVisibleToUser())return false;
   if("open_whatsapp".equals(action)||("open_business".equals(action)&&LiveWhatsAppSequence.PACKAGE.equals(pkg)))return true;
   if("chat".equals(action))return LiveVisibleTargets.openChatHeader(tree,pkg,value);
   if("tab".equals(action))return (!"tools".equals(value)||LiveWhatsAppSequence.PACKAGE.equals(pkg))&&tabScreenVerified(tree,pkg,value);
   return false;
  }finally{tree.recycle();}
 }
 String v3WhatsAppPackage(){
  AccessibilityNodeInfo tree=getRootInActiveWindow();if(tree==null)return "";
  try{String pkg=String.valueOf(tree.getPackageName());return isWhatsApp(pkg)&&LiveControlPreferences.allowed(this,pkg)&&!blocked(tree)&&tree.isVisibleToUser()?pkg:"";}finally{tree.recycle();}
 }
 String v3VisibleSpokenChat(String expected,String query){
  AccessibilityNodeInfo tree=getRootInActiveWindow();if(tree==null)return "";
  try{
   String pkg=String.valueOf(tree.getPackageName());
   if(!isWhatsApp(expected)||!expected.equals(pkg)||!LiveControlPreferences.allowed(this,pkg)||blocked(tree)||!tree.isVisibleToUser()||!whatsappHeader(tree,pkg).isEmpty())return "";
   LiveVisibleTargets.Target row=LiveVisibleTargets.findSpoken(tree,pkg,query).unique();return row==null?"":row.label;
  }finally{tree.recycle();}
 }
 String v3BusinessChatTitle(){return v3ChatTitle(LiveWhatsAppSequence.PACKAGE);}
 String v3ChatTitle(String expected){
  AccessibilityNodeInfo tree=getRootInActiveWindow();if(tree==null)return "";
  try{String pkg=String.valueOf(tree.getPackageName());if(!isWhatsApp(expected)||!expected.equals(pkg)||!LiveControlPreferences.allowed(this,pkg)||blocked(tree)||!tree.isVisibleToUser())return "";return whatsappHeader(tree,pkg);}finally{tree.recycle();}
 }
 boolean v3ForegroundPackage(String expected){
  AccessibilityNodeInfo tree=getRootInActiveWindow();if(tree==null)return false;
  try{String pkg=String.valueOf(tree.getPackageName());return expected.equals(pkg)&&LiveControlPreferences.allowed(this,pkg)&&!blocked(tree)&&tree.isVisibleToUser();}finally{tree.recycle();}
 }
 boolean v3BusinessChatList(){return sequenceScreenVerified("tab","chats");}
 private boolean tabScreenVerified(AccessibilityNodeInfo tree,String pkg,String tab){
  return tabScreenVerified(tree,pkg,tab,false);
 }
 private boolean tabScreenVerified(AccessibilityNodeInfo tree,String pkg,String tab,boolean named){
  if(!tabAllowed(pkg,tab,named)||blocked(tree)||!tree.isVisibleToUser()||!pkg.contentEquals(String.valueOf(tree.getPackageName())))return false;
  if(named){
   AccessibilityNodeInfo target=tabNode(tree,pkg,tab,true);
   if(target==null)return false;
   try{return V4TabControls.selected(target);}finally{target.recycle();}
  }
  boolean header=!whatsappHeader(tree,pkg).isEmpty(),composer=visibleResource(tree,pkg,"entry");
  if(header||composer)return false;
  boolean rows="chats".equals(tab)&&visibleResource(tree,pkg,"conversations_row_contact_name");
  if(rows)return V3ScreenEvidence.tabVerified(true,header,composer,tab,false,true);
  AccessibilityNodeInfo node=tabNode(tree,pkg,tab);
  if(node==null)return false;
  try{return V3ScreenEvidence.tabVerified(true,header,composer,tab,V4TabControls.selected(node),false);}finally{node.recycle();}
 }
 boolean whatsappForeground(){
  AccessibilityNodeInfo tree=getRootInActiveWindow();if(tree==null)return false;
  try{return isWhatsApp(String.valueOf(tree.getPackageName()));}finally{tree.recycle();}
 }
 boolean foregroundAllowed(){return !foregroundNavigationPackage().isEmpty();}
 String foregroundNavigationPackage(){
  AccessibilityNodeInfo tree=getRootInActiveWindow();if(tree==null)return "";
  try{
   String pkg=String.valueOf(tree.getPackageName());
   return LiveControlPreferences.allowed(this,pkg)&&!blocked(tree)&&tree.isVisibleToUser()?pkg:"";
  }finally{tree.recycle();}
 }
 private boolean tabAllowed(String pkg,String tab,boolean named){
  return named?eligibleOpenGoalPackage(pkg)&&LiveVisibleTargets.permittedLabel(tab):
   V4TabPilot.supported(pkg,tab)&&LiveControlPreferences.allowed(this,pkg);
 }
 private AccessibilityNodeInfo tabNode(AccessibilityNodeInfo tree,String pkg,String tab){
  return tabNode(tree,pkg,tab,false);
 }
 private AccessibilityNodeInfo tabNode(AccessibilityNodeInfo tree,String pkg,String tab,boolean named){
  if(!tabAllowed(pkg,tab,named)||(!named&&!whatsappHeader(tree,pkg).isEmpty()))return null;
  return V4TabControls.find(tree,pkg,named?new String[]{tab}:LiveDirectNavigation.labels(tab),
   named?new String[0]:LiveDirectNavigation.ids(tab),
   node->attachmentSafe(node,tree,pkg)&&!node.isEditable()&&!node.isPassword(),dp(144));
 }
 /** Derive the real child path from the specialized tab node up to the
  * selected root. Reject ambiguous, out-of-window or protected ancestry. */
 private int[] tabPath(AccessibilityNodeInfo tree,AccessibilityNodeInfo node,String pkg){
  List<Integer> reverse=new ArrayList<>();
  AccessibilityNodeInfo current=AccessibilityNodeInfo.obtain(node);
  try{
   while(!current.equals(tree)){
    if(reverse.size()>=16||!attachmentSafe(current,tree,pkg))return null;
    AccessibilityNodeInfo parent=current.getParent();
    if(parent==null)return null;
    try{
     if(!attachmentSafe(parent,tree,pkg)||parent.getChildCount()>MAX_NODES)return null;
     int found=-1;
     for(int i=0;i<parent.getChildCount();i++){
      AccessibilityNodeInfo child=parent.getChild(i);
      if(child==null)return null;
      try{if(current.equals(child)){if(found>=0)return null;found=i;}}finally{child.recycle();}
     }
     if(found<0)return null;
     reverse.add(found);current.recycle();current=AccessibilityNodeInfo.obtain(parent);
    }finally{parent.recycle();}
   }
   int[] path=new int[reverse.size()];for(int i=0;i<path.length;i++)path[i]=reverse.get(path.length-1-i);
   return path;
  }finally{current.recycle();}
 }
 private V4ScreenIndex.Element tabElement(AccessibilityNodeInfo tree,AccessibilityNodeInfo node,String pkg,String tab){
  if(node==null||!attachmentSafe(node,tree,pkg)||!node.isClickable()||V4TabControls.selected(node))return null;
  int[] path=tabPath(tree,node,pkg);if(path==null)return null;
  android.graphics.Rect b=new android.graphics.Rect();node.getBoundsInScreen(b);
  if(b.isEmpty())return null;
  return new V4ScreenIndex.Element(path,node.getWindowId(),tab,node.getViewIdResourceName(),String.valueOf(node.getClassName()),b.left,b.top,b.right,b.bottom,V4ScreenIndex.CLICK);
 }
 private static final String TAB_TARGET_STALE="tab_target_stale";
 private String clickTab(AccessibilityNodeInfo tree,String pkg,String tab,String scope,String callId,boolean named){
  if(!tabAllowed(pkg,tab,named)||!directAllowed(scope))return "tab_not_visible";
  if(tabScreenVerified(tree,pkg,tab,named))return "tab_verified";
  // Keep the known tab locator as the local authorization boundary.
  // V4 consumes a specialized single-target observation, never a model index.
  V4TabPilot pilot=new V4TabPilot(callId,pkg,tab,named,()->directAllowed(scope)&&pkg.equals(target),SystemClock.elapsedRealtime());
  AccessibilityNodeInfo original=tabNode(tree,pkg,tab,named);
  if(original==null){pilot.cancel();return "tab_not_visible";}
  try{
   V4ScreenIndex.Element observed=tabElement(tree,original,pkg,tab);
   if(observed==null){pilot.cancel();return "tab_not_visible";}
   if(!pilot.offer(observed,SystemClock.elapsedRealtime())){pilot.cancel();return "navigation_control_changed";}
   AccessibilityNodeInfo fresh=root();if(fresh==null){pilot.cancel();return "navigation_control_changed";}
   try{
    // No cross-window/account transition, including a chat opening between reads.
    if(fresh.getWindowId()!=tree.getWindowId()||(!named&&!whatsappHeader(fresh,pkg).isEmpty())||!directAllowed(scope)){pilot.cancel();return "navigation_control_changed";}
    if(tabScreenVerified(fresh,pkg,tab,named)){pilot.cancel();return "tab_verified";}
    AccessibilityNodeInfo node=tabNode(fresh,pkg,tab,named);
    if(node==null){pilot.cancel();return TAB_TARGET_STALE;}
    try{
     if(!node.equals(original)||!node.refresh()){pilot.cancel();return TAB_TARGET_STALE;}
     if(!pilot.dispatch(tabElement(fresh,node,pkg,tab),SystemClock.elapsedRealtime())){pilot.cancel();return "navigation_control_changed";}
     // Never retry after a dispatch ticket, even if Android returns false.
     if(!node.performAction(AccessibilityNodeInfo.ACTION_CLICK)){pilot.finish(false,SystemClock.elapsedRealtime());return "navigation_control_changed";}
     pendingV4Tab=pilot;
     return "tab_click_requested_not_verified";
    }finally{node.recycle();}
   }finally{fresh.recycle();}
  }catch(RuntimeException ex){pilot.cancel();return "navigation_control_changed";}
  finally{original.recycle();}
 }
 String openWhatsAppTab(String tab,String scope,String callId){return openWhatsAppTab(tab,scope,callId,null);}
 private String openWhatsAppTab(String tab,String scope,String callId,String expectedPkg){
  return openTab(tab,scope,callId,expectedPkg,false);
 }
 String tryVisibleNamedTab(String label,String scope,String callId){
  String pkg=foregroundNavigationPackage();
  if(!tabAllowed(pkg,label,true)||hasAttachment(scope))return null;
  AccessibilityNodeInfo tree=getRootInActiveWindow();
  if(tree==null)return null;
  try{
   AccessibilityNodeInfo node=tabNode(tree,pkg,label,true);
   if(node==null)return null;
   node.recycle();
  }finally{tree.recycle();}
  return openTab(label,scope,callId,pkg,true);
 }
 private String openTab(String tab,String scope,String callId,String expectedPkg,boolean named){
  String prep=prepareForeground(scope);if(!prep.isEmpty())return prep;
  if(expectedPkg!=null&&!expectedPkg.equals(target))return "navigation_control_changed";
  if(!tabAllowed(target,tab,named)||!directAllowed(scope))return "tab_not_visible";
  String pkg=target;AccessibilityNodeInfo tree=root();if(tree==null)return "selected_app_not_visible";
  try{
   int window=tree.getWindowId();
   if(!named&&!whatsappHeader(tree,pkg).isEmpty()){
    String result=requestBack(tree,scope);
    if(!"navigation_back_requested_not_verified".equals(result)&&!"visible_target_click_requested_not_verified".equals(result))return result;
    long action=++serial;planBusy=true;h.postDelayed(()->finishTab(action,pkg,tab,scope,callId,0,false,named,window),100);
    return "tab_switch_pending";
   }
   String result=clickTab(tree,pkg,tab,scope,callId,named);
   if(TAB_TARGET_STALE.equals(result)){
    long action=++serial;planBusy=true;h.postDelayed(()->finishTab(action,pkg,tab,scope,callId,0,false,named,window),120);
    return "tab_switch_pending";
   }
   if("tab_click_requested_not_verified".equals(result)){long action=++serial;planBusy=true;h.postDelayed(()->finishTab(action,pkg,tab,scope,callId,0,true,named,window),100);}
   return result;
  }finally{tree.recycle();}
 }
 private void finishTab(long action,String pkg,String tab,String scope,String callId,int attempt,boolean clicked,boolean named,int window){
  if(action!=serial||!pkg.equals(target)||!directAllowed(scope))return;
  String result="tab_not_visible";AccessibilityNodeInfo tree=root();
  if(tree!=null)try{
   if(tree.getWindowId()!=window)result="navigation_control_changed";
   else if(clicked){if(tabScreenVerified(tree,pkg,tab,named))result="tab_verified";}
   else result=clickTab(tree,pkg,tab,scope,callId,named);
  }finally{tree.recycle();}
  if("tab_click_requested_not_verified".equals(result)){h.postDelayed(()->finishTab(action,pkg,tab,scope,callId,0,true,named,window),100);return;}
  if(TAB_TARGET_STALE.equals(result)){
   if(attempt<2){h.postDelayed(()->finishTab(action,pkg,tab,scope,callId,attempt+1,false,named,window),120);return;}
   result="navigation_control_changed";
  }
  if("tab_not_visible".equals(result)&&attempt<16){h.postDelayed(()->finishTab(action,pkg,tab,scope,callId,attempt+1,clicked,named,window),130);return;}
  if(clicked){
   V4TabPilot pilot=pendingV4Tab;pendingV4Tab=null;
   boolean verified=pilot!=null&&pilot.finish("tab_verified".equals(result),SystemClock.elapsedRealtime());
   result=verified?"tab_verified":"tab_result_unverified";
  }
  planBusy=false;LiveVoiceService.reportNavigationReview(scope,callId,result);
 }
 String leaveForegroundApp(String scope){return leaveForegroundApp(scope,null);}
 private String leaveForegroundApp(String scope,String expectedPkg){
  String prep=prepareForeground(scope);if(!prep.isEmpty())return prep;
  if(expectedPkg!=null&&!expectedPkg.equals(target))return "navigation_control_changed";
  if(!directAllowed(scope))return "navigation_scope_required";
  AccessibilityNodeInfo tree=root();if(tree==null)return "selected_app_not_visible";
  try{if(!directAllowed(scope))return "navigation_scope_required";boolean accepted=performGlobalAction(GLOBAL_ACTION_HOME);
   if(accepted){forgetDraft();clearAttachment();}return accepted?"home_requested_not_verified":"navigation_control_changed";
  }finally{tree.recycle();}
 }
 String liveNavigate(String operation,String value,String liveId,String callId){return liveNavigate(operation,value,liveId,callId,null);}
 private String liveNavigate(String operation,String value,String liveId,String callId,String expectedPkg){
  String tab=LiveDirectNavigation.tab(value);
  if(("open".equals(operation)||"click".equals(operation))&&!tab.isEmpty()&&whatsappForeground())return openWhatsAppTab(tab,liveId,callId);
  String preparation=prepareForeground(liveId);
  if(!preparation.isEmpty())return preparation;
  if(expectedPkg!=null&&!expectedPkg.equals(target))return "navigation_control_changed";
  if(!directAllowed(liveId)||panel==null)return "navigation_scope_required";
  AccessibilityNodeInfo r=root();
  if(r==null)return "selected_app_not_visible";
  try{
   if("back".equals(operation))return value!=null&&value.isEmpty()?requestBack(r,liveId):"navigation_operation_unsupported";
   if("open".equals(operation)&&("com.whatsapp".equals(target)||"com.whatsapp.w4b".equals(target))
       &&target.equals(AppDirectory.knownPackage(value)))return "app_already_foreground";
   if(("open".equals(operation)||"click".equals(operation))&&target.equals("com.facebook.katana")&&
       Arrays.asList("profile","my profile","الملف الشخصي","ملفي الشخصي","ملف الحساب الشخصي","الملف الشخصي الخاص بي").contains(LiveVisibleTargets.normalize(value))){
    for(String label:new String[]{"الملف الشخصي","ملفك الشخصي","عرض ملفك الشخصي","Profile","Your profile","View your profile"}){
     String found=clickUniqueTitle(r,label,liveId,false);
     if(!"visible_target_not_found".equals(found))return found;
    }
    return "visible_target_not_found";
   }
   if(("open".equals(operation)||"click".equals(operation))&&LiveVisibleTargets.telegram(target)&&LiveVisibleTargets.savedMessagesLabel(LiveVisibleTargets.normalize(value)))
    return openTelegramSaved(r,liveId,callId);
   if("open".equals(operation)){
    if("com.whatsapp".equals(target)||"com.whatsapp.w4b".equals(target)){
     String chat=reviewVisibleTarget(r,value,liveId,callId,true);
     if(!"visible_target_not_found".equals(chat))return chat;
    }
    return reviewVisibleTarget(r,value,liveId,callId);
   }
   if("click".equals(operation)){
    if(LiveNavigationPolicy.backLabel(LiveVisibleTargets.normalize(value))||LiveDirectNavigation.back(value)){
     String back=requestBack(r,liveId);
     if(!"visible_target_not_found".equals(back))return back;
    }
    String alt=LiveNavigationPolicy.alternateLabel(normalize(value==null?"":value));
    if(alt!=null){
     String exact=clickUniqueTitle(r,value,liveId,false);
     if("visible_target_not_found".equals(exact))exact=clickUniqueTitle(r,alt,liveId,false);
     if("visible_target_click_requested_not_verified".equals(exact)||"navigation_control_changed".equals(exact))return exact;
    }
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
    if(!calculator())return reviewVisibleTarget(r,value,liveId,callId);
    // Keep calculator arithmetic controls in their existing path.
    if(!directAllowed(liveId))return "navigation_scope_required";
    boolean ok=verifiedClick(matches.get(0));
    if(status!=null)status.setText(ok?"طُلب الضغط على الزر — تحقق من الشاشة":"تغير الزر أو تعذر الضغط");
    return ok?"navigation_click_requested_not_verified":"navigation_control_changed";
   }
   if("scroll".equals(operation)&&LiveNavigationPolicy.scrollDirection(value)){
    return scrollIndexed(r,value,liveId,callId);
   }
   return "navigation_operation_unsupported";
  }finally{r.recycle();}
 }
 /** Only the dedicated typed-scroll owner may call this adapter. All
  * ordinary navigation, chat and mutation entry points retain their voice scope. */
 String scrollTypedOnce(String pkg,String direction,String scope,String id){
  if(!LiveNavigationPolicy.scrollDirection(direction)||!LiveVoiceService.permitsTypedScrollRequest(scope,pkg,id,direction)||
    !pkg.equals(foregroundNavigationPackage()))return "navigation_scope_required";
  if(planBusy||voicePending||!target.isEmpty())return "screen_lab_busy";
  if(!begin(pkg,pkg,true,scope))return "foreground_app_unavailable";
  AccessibilityNodeInfo tree=root();
  if(tree==null)return "selected_app_not_visible";
  try{return scrollIndexed(tree,direction,scope,id);}finally{tree.recycle();}
 }
 void finishTypedScrollScope(String scope){
  if(directNavigation&&scope.equals(directSessionId))stopSession();
 }
 /** Reuse existing guarded navigation adapters; never invent a second
  * action after a local request has been consumed. Bind to the foreground
  * identity established by the caller, including account variant. */
 String fastNavigate(V4FastNavigation request,String expectedPkg,String scope,String id){
  if(request==null||!request.eligible(expectedPkg)||!expectedPkg.equals(foregroundNavigationPackage())||
     scope.isEmpty()||!scope.equals(LiveVoiceService.navigationSessionId())||hasAttachment(scope))return "navigation_scope_required";
  String result;
  switch(request.operation){
   case "tab":result=openWhatsAppTab(request.value,scope,id,expectedPkg);break;
   case "named_tab":result=openTab(request.value,scope,id,expectedPkg,true);break;
   case "home":result=leaveForegroundApp(scope,expectedPkg);break;
   case "back":case "scroll":result=liveNavigate(request.operation,request.value,scope,id,expectedPkg);break;
   default:return "navigation_operation_unsupported";
  }
  if(directNavigation&&scope.equals(directSessionId)&&expectedPkg.equals(target)&&
     Arrays.asList("tab_switch_pending","tab_click_requested_not_verified",V4NavigationPilot.PENDING,
       "navigation_back_requested_not_verified","visible_target_click_requested_not_verified").contains(result))
   fastNavigationId=id;
  return result;
 }
 void finishFastNavigation(String scope,String id){
  if(scope.equals(directSessionId)&&id.equals(fastNavigationId))fastNavigationId="";
 }
 void cancelFastNavigation(String scope,String id){
  if(scope.equals(directSessionId)&&id.equals(fastNavigationId))stopSession();
 }
 /** First use the app's visible navigation control; system Back is a
  * narrowly scoped fallback only inside a verified WhatsApp conversation. */
 private String requestBack(AccessibilityNodeInfo tree,String scope){
  for(String label:new String[]{"Navigate up","Back","Go back","رجوع","الرجوع","عودة","العودة"}){
   String result=clickUniqueTitle(tree,label,scope,false);
   if(!"visible_target_not_found".equals(result)){
    if("visible_target_click_requested_not_verified".equals(result))forgetDraft();
    return result;
   }
  }
  if(!directAllowed(scope))return "navigation_scope_required";
  AccessibilityNodeInfo fresh=root();
  if(fresh==null)return "selected_app_not_visible";
  try{
   String header=whatsappHeader(tree,target);
   if(!header.equals(whatsappHeader(fresh,target))||tree.getWindowId()!=fresh.getWindowId()||!directAllowed(scope))return "navigation_control_changed";
   boolean ok=performGlobalAction(GLOBAL_ACTION_BACK);
   if(ok)forgetDraft();
   return ok?"navigation_back_requested_not_verified":"navigation_control_changed";
  }finally{fresh.recycle();}
 }
 /** Resolve an exact visible label (including nested text in a row or card).
  * Unknown controls always require review, and private labels stay on device. */
 private String clickUniqueTitle(AccessibilityNodeInfo tree,String title,String scope,boolean saved){
  LiveVisibleTargets.Result found=saved?LiveVisibleTargets.find(tree,target,title):LiveVisibleTargets.findExact(tree,target,title,false);
  if(found.incomplete)return "visible_target_scan_incomplete";
  LiveVisibleTargets.Target match=null;
  for(LiveVisibleTargets.Target candidate:found.matches){
   String label=LiveVisibleTargets.normalize(candidate.label);
   if(saved?!LiveVisibleTargets.savedMessagesLabel(label):!label.equals(LiveVisibleTargets.normalize(title)))continue;
   if(match!=null)return "visible_target_ambiguous";
   match=candidate;
  }
  if(match==null)return "visible_target_not_found";
  return directAllowed(scope)&&LiveVisibleTargets.click(tree,target,title,match)?"visible_target_click_requested_not_verified":"navigation_control_changed";
 }
 private String openTelegramSaved(AccessibilityNodeInfo tree,String scope,String callId){
  String label="Saved Messages";
  String result=clickUniqueTitle(tree,label,scope,true);
  if("visible_target_ambiguous".equals(result))return reviewVisibleTarget(tree,label,scope,callId);
  if(!"visible_target_not_found".equals(result))return result;
  for(String menu:new String[]{"Open navigation menu","Open navigation drawer","Navigation menu","Menu","فتح قائمة التنقل","فتح قائمة التنقل الجانبية","فتح القائمة","القائمة","فتح قائمة التصفح"}){
   String opened=clickUniqueTitle(tree,menu,scope,false);
   if("visible_target_not_found".equals(opened))continue;
   if(!"visible_target_click_requested_not_verified".equals(opened))return opened;
   long request=++serial;String pkg=target;planBusy=true;
   h.postDelayed(()->finishTelegramSaved(request,pkg,scope,callId,0),300);
   return "navigation_menu_opening";
  }
  return result;
 }
 private void finishTelegramSaved(long request,String pkg,String scope,String callId,int attempt){
  if(request!=serial||!pkg.equals(target)||!directAllowed(scope)||!planBusy)return;
  String result="visible_target_not_found";
  AccessibilityNodeInfo tree=root();
  if(tree!=null)try{
   result=clickUniqueTitle(tree,"Saved Messages",scope,true);
   if("visible_target_ambiguous".equals(result)){
    planBusy=false;result=reviewVisibleTarget(tree,"Saved Messages",scope,callId);
   }
  }finally{tree.recycle();}
  if("visible_target_not_found".equals(result)&&attempt<4){
   h.postDelayed(()->finishTelegramSaved(request,pkg,scope,callId,attempt+1),250);return;
  }
  if(V4NavigationPilot.PENDING.equals(result)){LiveVoiceService.reportNavigationReview(scope,callId,result);return;}
  if(!"visible_target_review_required".equals(result))planBusy=false;
  if(!"visible_target_review_required".equals(result)){
   String message="visible_target_click_requested_not_verified".equals(result)?"طلبت فتح الرسائل المحفوظة.":"تعذّر العثور على الرسائل المحفوظة في القائمة.";
   android.widget.Toast.makeText(this,message,android.widget.Toast.LENGTH_SHORT).show();
  }
  LiveVoiceService.reportNavigationReview(scope,callId,result);
 }
 String openForegroundContact(String name,String dest,String scope,String callId){return openForegroundContact(name,dest,scope,callId,"");}
 String openForegroundContact(String name,String dest,String scope,String callId,String spoken){
  AccessibilityNodeInfo activeRoot=getRootInActiveWindow();
  if(activeRoot==null)return "use_contact_directory";
  String pkg;
  try{pkg=String.valueOf(activeRoot.getPackageName());}finally{activeRoot.recycle();}
  if(!("com.whatsapp".equals(pkg)||"com.whatsapp.w4b".equals(pkg)))return "use_contact_directory";
  if(("whatsapp_business".equals(dest)&&!"com.whatsapp.w4b".equals(pkg))||
     ("whatsapp_personal".equals(dest)&&!"com.whatsapp".equals(pkg)))return "use_contact_directory";
  if(currentChoice(scope)){
   // A new explicit literal name supersedes the older choice list.
   serial++;chatChoices=Collections.emptyList();planBusy=false;clearChoices();
   if(panel!=null)panel.setVisibility(View.GONE);
  }
  String prep=prepareForeground(scope);
  if(!prep.isEmpty())return prep;
  if(!pkg.equals(target))return "navigation_control_changed";
  AccessibilityNodeInfo tree=root();
  if(tree==null)return "selected_app_not_visible";
  try{
   String header=whatsappHeader(tree,pkg);
   if(!header.isEmpty()&&LiveVisibleTargets.directChatTitle(header,name)&&(spoken.isEmpty()||V3ChatIdentity.exact(spoken,name)))return "chat_header_verified";
   if(!header.isEmpty()&&LiveVisibleTargets.permittedLabel(name)){
    String back=requestBack(tree,scope);
    if(!"visible_target_click_requested_not_verified".equals(back)&&!"navigation_back_requested_not_verified".equals(back))return back;
    long request=++serial;planBusy=true;
    h.postDelayed(()->finishChatSwitch(request,pkg,name,scope,callId,0,spoken),100);
    return "chat_switch_pending";
   }
   // Named opens use only a fresh unique literal match in this account.
   String result=spoken.isEmpty()?reviewVisibleTarget(tree,name,scope,callId,true):reviewSpokenChat(tree,pkg,name,spoken,scope,callId);
   if("visible_target_not_found".equals(result)){
    AccessibilityNodeInfo chats=tabNode(tree,pkg,"chats");
    if(chats!=null)try{
     if(!V4TabControls.selected(chats)&&directAllowed(scope)&&chats.refresh()&&chats.isClickable()&&chats.performAction(AccessibilityNodeInfo.ACTION_CLICK)){
      long request=++serial;planBusy=true;h.postDelayed(()->finishChatSwitch(request,pkg,name,scope,callId,0,spoken),100);return "chat_switch_pending";
     }
    }finally{chats.recycle();}
    return spoken.isEmpty()||V3ChatIdentity.exact(spoken,name)?"use_contact_directory":"spoken_chat_not_visible";
   }
   return result;
  }finally{tree.recycle();}
 }
 /** Continue the same explicit chat-opening request after leaving the old chat.
  * Poll read-only for the list; never issue Back or click a row twice. */
 private void finishChatSwitch(long request,String pkg,String name,String scope,String callId,int attempt,String spoken){
  if(request!=serial||!pkg.equals(target)||!directAllowed(scope)||!planBusy)return;
  AccessibilityNodeInfo tree=root();
  String result="chat_switch_list_unverified";
  if(tree!=null)try{
   if(whatsappHeader(tree,pkg).isEmpty()){
    LiveVisibleTargets.Result scan=spoken.isEmpty()?LiveVisibleTargets.findExact(tree,pkg,name,true):LiveVisibleTargets.findSpoken(tree,pkg,spoken);
    if(scan.incomplete)result="visible_target_scan_incomplete";
    else if(!scan.matches.isEmpty()){
     planBusy=false;
     result=spoken.isEmpty()?reviewVisibleTarget(tree,name,scope,callId,true):reviewSpokenChat(tree,pkg,name,spoken,scope,callId);
     LiveVoiceService.reportNavigationReview(scope,callId,result);
     return;
    }else{
     AccessibilityNodeInfo row=uniqueView(tree,pkg,"conversations_row_contact_name");
     if(row!=null){row.recycle();result="chat_switch_target_not_visible";}
     else {
      List<AccessibilityNodeInfo> rows=tree.findAccessibilityNodeInfosByViewId(pkg+":id/conversations_row_contact_name");
      if(rows!=null){for(AccessibilityNodeInfo node:rows){try{if(node.isVisibleToUser()&&pkg.contentEquals(String.valueOf(node.getPackageName()))&&!blocked(node))result="chat_switch_target_not_visible";}finally{node.recycle();}}}
     }
    }
   }
  }finally{tree.recycle();}
  if("chat_switch_list_unverified".equals(result)&&attempt<5){
   h.postDelayed(()->finishChatSwitch(request,pkg,name,scope,callId,attempt+1,spoken),140);return;
  }
  planBusy=false;
  LiveVoiceService.reportNavigationReview(scope,callId,result);
 }
 private String aliasScope="";
 private final Map<String,String> confirmedChatNames=new LinkedHashMap<>();
 private void resetAliases(String scope){
  if(!scope.equals(aliasScope)){confirmedChatNames.clear();aliasScope=scope;}
 }
 private String aliasKey(String pkg,String name){return pkg+"|"+LiveVisibleTargets.normalize(name);}
 private List<LiveVisibleTargets.Target> chatChoices=Collections.emptyList();
 private String choiceQuery="",choiceCall="";
 private long choiceSerial=-1;
 private boolean currentChoice(String scope){
  return planBusy&&choiceSerial==serial&&!chatChoices.isEmpty()&&directAllowed(scope);
 }
 String chooseVisibleChat(String scope,String spoken){
  if(!currentChoice(scope))return "no_visible_chat_choice";
  String wanted=LiveVisibleTargets.normalize(spoken);
  LiveVisibleTargets.Target chosen=null;
  for(LiveVisibleTargets.Target item:chatChoices){
   if((wanted.isEmpty()&&chatChoices.size()==1)||LiveVisibleTargets.directChatTitle(item.label,wanted)){
    if(chosen!=null)return "visible_chat_choice_pending";
    chosen=item;
   }
  }
  if(chosen==null)return "visible_chat_choice_pending";
  selectTarget(target,choiceQuery,chosen,scope,choiceCall);
  return "visible_choice_selected_pending";
 }
 private void selectTarget(String pkg,String query,LiveVisibleTargets.Target item,String scope,String callId){
  long action=++serial;chatChoices=Collections.emptyList();
  clearChoices();panel.setVisibility(View.GONE);
  h.postDelayed(()->completeVisibleChoice(action,pkg,query,item,scope,callId,0),280);
 }
 private String reviewSpokenChat(AccessibilityNodeInfo tree,String pkg,String proposed,String spoken,String scope,String callId){
  if(!directAllowed(scope)||!pkg.equals(target)||!whatsappHeader(tree,pkg).isEmpty())return "navigation_control_changed";
  LiveVisibleTargets.Result scan=LiveVisibleTargets.findSpoken(tree,pkg,spoken);
  if(scan.incomplete)return "visible_target_scan_incomplete";
  if(scan.matches.isEmpty())return "visible_target_not_found";
  LiveVisibleTargets.Target row=scan.unique();
  if(row==null)return "visible_target_ambiguous";
  if(!V3SpokenChat.compatible(proposed,row.label))return "chat_name_not_in_current_request";
  AccessibilityNodeInfo fresh=root();if(fresh==null)return "selected_app_not_visible";
  try{
   if(!directAllowed(scope)||!pkg.equals(target)||!whatsappHeader(fresh,pkg).isEmpty()||!LiveVoiceService.bindSpokenChat(scope,callId,pkg,row.label))return "navigation_control_changed";
   return clickIndexedChat(fresh,pkg,spoken,row,scope,callId,true);
  }finally{fresh.recycle();}
 }
 private String reviewVisibleTarget(AccessibilityNodeInfo r,String requested,String liveId,String callId){
  return reviewVisibleTarget(r,requested,liveId,callId,false);
 }
 private String reviewVisibleTarget(AccessibilityNodeInfo r,String requested,String liveId,String callId,boolean chatOnly){
  if(!directAllowed(liveId)||requested==null||!LiveVisibleTargets.permittedLabel(requested))return "visible_target_not_permitted";
  String pkg=target,header=whatsappHeader(r,pkg);
  if(!header.isEmpty()&&LiveVisibleTargets.directChatTitle(header,requested))return "chat_header_verified";
  LiveVisibleTargets.Result result=LiveVisibleTargets.findExact(r,pkg,requested,chatOnly);
  if(result.incomplete)return "visible_target_scan_incomplete";
  if(result.matches.isEmpty())return "visible_target_not_found";
  LiveVisibleTargets.Target item=result.unique();
  if(item==null)return "visible_target_ambiguous";
  if(chatOnly&&!item.chatTitle)return "visible_target_not_found";
  AccessibilityNodeInfo fresh=root();if(fresh==null)return "selected_app_not_visible";
  try{
   if(!directAllowed(liveId)||!pkg.equals(target)||!header.equals(whatsappHeader(fresh,pkg)))return "navigation_control_changed";
   if(chatOnly)return clickIndexedChat(fresh,pkg,requested,item,liveId,callId,false);
   if(!item.chatTitle&&item.score==0&&LiveVisibleTargets.normalize(requested).equals(LiveVisibleTargets.normalize(item.label)))
    return clickIndexedNavigation(fresh,pkg,requested,item,header,liveId,callId);
   boolean clicked=LiveVisibleTargets.click(fresh,pkg,requested,item);
   if(clicked&&item.chatTitle){forgetDraft();checkChatWindow(++serial,pkg,item.label,liveId,callId,0,null);}
   return clicked?"visible_target_click_requested_not_verified":"navigation_control_changed";
  }finally{fresh.recycle();}
 }
 /** Project only the specialized, locally resolved chat row, not the screen
  * inventory or any message preview, into the V4 planning loop. */
 private V4ScreenIndex.Element chatProjection(LiveVisibleTargets.Target row){
  if(row==null||!row.chatTitle||row.score!=0)return null;
  android.graphics.Rect b=row.bounds;
  return new V4ScreenIndex.Element(row.path,row.window,V4ChatPilot.ROW,row.id,row.cls,b.left,b.top,b.right,b.bottom,V4ScreenIndex.CLICK);
 }
 private String clickIndexedChat(AccessibilityNodeInfo tree,String pkg,String requested,LiveVisibleTargets.Target row,
                                  String scope,String callId,boolean spoken){
  if(row==null||!row.chatTitle||!directAllowed(scope)||!pkg.equals(target)||planBusy||voicePending||pendingV4Chat!=null||
     !whatsappHeader(tree,pkg).isEmpty()||!V4ChatPilot.supported(pkg,row.label))return "navigation_control_changed";
  if(spoken?!V3SpokenChat.compatible(requested,row.label):!V3ChatIdentity.exact(requested,row.label))return "chat_name_not_in_current_request";
  V4ChatPilot pilot=new V4ChatPilot(callId,pkg,row.label,()->directAllowed(scope)&&pkg.equals(target),SystemClock.elapsedRealtime());
  if(!pilot.offer(row.label,chatProjection(row),SystemClock.elapsedRealtime())){pilot.cancel();return "navigation_control_changed";}
  try{
   boolean clicked=LiveVisibleTargets.clickV4Chat(tree,pkg,requested,row,spoken,fresh->
    directAllowed(scope)&&pkg.equals(target)&&pilot.dispatch(fresh.label,chatProjection(fresh),SystemClock.elapsedRealtime()));
   if(!clicked){pilot.cancel();return "navigation_control_changed";}
   forgetDraft();pendingV4Chat=pilot;planBusy=true;
   long action=++serial;
   h.postDelayed(()->verifyIndexedChat(action,pilot,pkg,row.label,scope,callId,0),120);
   return V4ChatPilot.PENDING;
  }catch(RuntimeException ex){
   pilot.cancel();return "navigation_control_changed";
  }
 }
 private void verifyIndexedChat(long action,V4ChatPilot pilot,String pkg,String title,String scope,String callId,int attempt){
  if(pendingV4Chat!=pilot)return;
  if(action!=serial||!pkg.equals(target)||!directAllowed(scope)){
   pilot.cancel();if(pendingV4Chat==pilot){pendingV4Chat=null;planBusy=false;}return;
  }
  boolean header=false;AccessibilityNodeInfo tree=root();
  if(tree!=null)try{header=LiveVisibleTargets.openChatHeader(tree,pkg,title);}finally{tree.recycle();}
  if(pendingV4Chat!=pilot)return;
  if(!header&&attempt<12){h.postDelayed(()->verifyIndexedChat(action,pilot,pkg,title,scope,callId,attempt+1),120);return;}
  boolean verified=pilot.finish(header,SystemClock.elapsedRealtime());
  pendingV4Chat=null;planBusy=false;
  LiveVoiceService.reportNavigationReview(scope,callId,verified?"chat_header_verified":"chat_header_unverified");
 }
 private void checkChatWindow(long action,String pkg,String title,String scope,String callId,int attempt,String original){
  h.postDelayed(()->{
   if(action!=serial||!pkg.equals(target)||!directAllowed(scope))return;
   AccessibilityNodeInfo tree=root();
   if(tree!=null)try{
    if(LiveVisibleTargets.openChatHeader(tree,pkg,title)){
     if(original!=null){
      resetAliases(scope);
      if(confirmedChatNames.size()>=20)confirmedChatNames.remove(confirmedChatNames.keySet().iterator().next());
      confirmedChatNames.put(aliasKey(pkg,original),title);
     }
     LiveVoiceService.reportNavigationReview(scope,callId,"chat_header_verified");
     // No success popup.
     return;
    }
   }finally{tree.recycle();}
   if(attempt<3)checkChatWindow(action,pkg,title,scope,callId,attempt+1,original);
   else {
    LiveVoiceService.reportNavigationReview(scope,callId,"chat_header_unverified");
    // Receipt only.
   }
  },100);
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
  if(ok&&item.chatTitle)checkChatWindow(id,pkg,item.label,liveId,callId,0,requested);
 }
 /** First real multi-step adapter for the common goal runner. The goal is
  * an explicitly named, permitted navigation label in the current eligible
  * foreground app. No app-specific map, no arbitrary coordinates, no private
  * app search and no sending, typing or destructive action. The planner picks
  * click if the unique target is visible, otherwise a unique vertical scroll.
  * It re-observes after verified movement, not after a mere accepted request. */
 boolean hasPendingOpenGoal(String scope){
  return scope!=null&&!scope.isEmpty()&&pendingOpenGoal!=null&&scope.equals(pendingOpenGoal.scope);
 }
 void cancelOpenGoal(String id){
  OpenGoal task=pendingOpenGoal;
  if(task!=null&&(id==null||id.equals(task.id)))task.finish("v4_goal_cancelled");
 }
 boolean eligibleOpenGoalPackage(String pkg){
  return LiveControlPreferences.allowed(this,pkg)&&genericNavigationAllowed(pkg)&&!calculatorPackage(pkg);
 }
 String tryOpenGoal(String label,String scope,String id){return tryOpenGoal(label,scope,id,null);}
 String tryOpenGoal(String label,String scope,String id,String expectedPkg){return tryOpenGoal(label,scope,id,expectedPkg,false);}
 String tryOpenGoal(String label,String scope,String id,String expectedPkg,boolean localOnly){
  if(label==null||!LiveVisibleTargets.permittedLabel(label))return null;
  if(expectedPkg!=null&&(!eligibleOpenGoalPackage(expectedPkg)||!v3ForegroundPackage(expectedPkg)))return "foreground_app_unavailable";
  String prep=prepareForeground(scope);if(!prep.isEmpty())return prep;
  if(expectedPkg!=null&&!expectedPkg.equals(target))return "foreground_app_unavailable";
  if(!genericNavigationAllowed()||calculator())return null;
  String pkg=target;
  if(!navigationPilotAllowed(scope,pkg)||pendingOpenGoal!=null)return "screen_lab_busy";
  OpenGoal task=new OpenGoal(pkg,label,scope,id,localOnly);
  pendingOpenGoal=task;planBusy=true;
  if(!task.subscribe()){pendingOpenGoal=null;planBusy=false;task.close();return null;}
  task.runner=new V4GoalRunner(id,pkg,V4ScreenIndex.CLICK|V4ScreenIndex.SCROLL_FORWARD,4,task,
    screen->null,SystemClock::elapsedRealtime);
  // Post so the original call's pending receipt is recorded before any result.
  h.post(()->task.tick());
  return "v4_goal_pending";
 }
 private final class OpenGoal implements V4GoalRunner.Device {
  final String pkg,label,scope,id;
  final boolean localOnly;
  V4GoalRunner runner;
  V4GoalChoiceClient choiceClient;
  final Set<String> visitedMenus=new HashSet<>();
  String waitingKind="",waitingLabel="";
  AccessibilityNodeInfo scrollNode;
  int oldEventTypes=-1,window=-1,waitingAction,checks;
  long dispatchedAt,lastScrollAt;
  boolean goal,scrollObserved;
  LiveScreenEvidence beforeClick,stageContext;
  boolean stageInvalid;
  OpenGoal(String pkg,String label,String scope,String id,boolean localOnly){this.pkg=pkg;this.label=label;this.scope=scope;this.id=id;this.localOnly=localOnly;}
  boolean subscribe(){
   try{
    android.accessibilityservice.AccessibilityServiceInfo info=getServiceInfo();
    if(info==null)return false;
    oldEventTypes=info.eventTypes;info.eventTypes|=AccessibilityEvent.TYPE_VIEW_SCROLLED;setServiceInfo(info);return true;
   }catch(RuntimeException ex){return false;}
  }
  public boolean active(){
   return pendingOpenGoal==this&&pkg.equals(target)&&directAllowed(scope)&&genericNavigationAllowed();
  }
  public boolean permits(V4ScreenIndex.Element item,int action){
   return active()&&((action==V4ScreenIndex.CLICK&&(V4GoalOptions.TARGET.equals(item.label)||
     ((V4GoalOptions.MENU.equals(item.label)||V4GoalOptions.CATEGORIES.equals(item.label))&&!visitedMenus.contains(item.label))))||
     (action==V4ScreenIndex.SCROLL_FORWARD&&V4GoalOptions.DOWN.equals(item.label)));
  }
  public boolean goalVerified(){return active()&&goal;}
  private V4ScreenIndex.Element tagged(V4ScreenIndex.Element e,String kind){
   return e==null?null:new V4ScreenIndex.Element(e.path(),e.window,kind,e.resource,e.cls,e.left,e.top,e.right,e.bottom,e.actions);
  }
  private String[] aliases(String kind){
   return V4GoalOptions.MENU.equals(kind)?new String[]{"Menu","Open menu","Navigation menu","Open navigation drawer","القائمة","فتح القائمة","فتح قائمة التنقل"}:
    new String[]{"Categories","All categories","الفئات","الأقسام"};
  }
  /** Only fixed common navigation controls; never expose arbitrary observed
   * text to the model. Require a real uniquely resolved ordinary button. */
  private LiveVisibleTargets.Target menu(AccessibilityNodeInfo tree,String kind){
   LiveVisibleTargets.Target found=null;
   for(String alias:aliases(kind)){
    LiveVisibleTargets.Result result=LiveVisibleTargets.findExact(tree,pkg,alias,false);
    if(result.incomplete||result.matches.size()>1)return null;
    LiveVisibleTargets.Target match=result.unique();
    if(match==null)continue;
    if(match.chatTitle||match.score!=0||!match.cls.endsWith("Button")||
      !LiveNavigationPolicy.knownNavigation(LiveVisibleTargets.normalize(match.label)))continue;
    if(found!=null&&!found.same(match))return null;
    found=match;
   }
   return found;
  }
  public boolean pinStaleNavigationTarget(){return true;}
  /** Retain the fixed heading context until a step has independently verified.
   * Missing/incomplete reads may recover; a confirmed different page may not.
   * Identical or absent headings are not proof of page identity. */
  private boolean matchesStage(AccessibilityNodeInfo tree,boolean establish){
   if(stageInvalid||tree==null||!active())return false;
   if(!pkg.contentEquals(String.valueOf(tree.getPackageName()))||!tree.isVisibleToUser()||
      (window>=0&&window!=tree.getWindowId())){stageInvalid=true;return false;}
   LiveScreenEvidence current=LiveScreenEvidence.capture(tree,"");
   if(!LiveScreenEvidence.sameNavigationContext(current,current))return false;
   if(stageContext==null){if(!establish)return false;stageContext=current;return true;}
   if(!LiveScreenEvidence.sameNavigationContext(stageContext,current)){stageInvalid=true;return false;}
   return true;
  }
  private V4ScreenIndex.Snapshot snapshot(AccessibilityNodeInfo tree,long generation,boolean establish){
   if(!matchesStage(tree,establish))return null;
   int w=tree.getWindowId();if(window<0)window=w;
   LiveVisibleTargets.Result matches=LiveVisibleTargets.findExact(tree,pkg,label,false);
   if(matches.matches.size()>1){stageInvalid=true;return null;}
   if(matches.incomplete)return null;
   List<V4ScreenIndex.Element> items=new ArrayList<>();
   if(matches.unique()!=null){
    V4ScreenIndex.Element goalItem=tagged(navigationProjection(matches.unique()),V4GoalOptions.TARGET);
    if(goalItem==null)return null;items.add(goalItem);
   }else{
    for(String kind:new String[]{V4GoalOptions.MENU,V4GoalOptions.CATEGORIES})if(!visitedMenus.contains(kind)){
     LiveVisibleTargets.Target m=menu(tree,kind);
     if(m!=null){V4ScreenIndex.Element e=tagged(navigationProjection(m),kind);if(e!=null)items.add(e);}
    }
    ScrollTarget scroll=scrollScan(tree,pkg,"down").unique();
    if(scroll!=null)items.add(tagged(scroll.element,V4GoalOptions.DOWN));
   }
   return new V4ScreenIndex.Snapshot(pkg,w,generation,SystemClock.elapsedRealtime(),true,items);
  }
  public V4ScreenIndex.Snapshot observe(long generation){
   if(!active())return null;
   AccessibilityNodeInfo tree=root();if(tree==null)return null;
   try{return snapshot(tree,generation,true);}finally{tree.recycle();}
  }
  public boolean canRefreshObservation(){
   // Recover only from a temporarily incomplete read within the same
   // currently visible package/window. Do not follow a user into another app.
   if(!active())return false;
   AccessibilityNodeInfo tree=root();if(tree==null)return false;
   try{
    if(stageInvalid||!active()||!tree.isVisibleToUser()||!pkg.contentEquals(String.valueOf(tree.getPackageName()))||
       (window>=0&&window!=tree.getWindowId()))return false;
    if(stageContext!=null)matchesStage(tree,false);
    return !stageInvalid;
   }
   finally{tree.recycle();}
  }
  public V4GoalRunner.Dispatch dispatch(V4PlanningLoop.Ticket ticket,V4GoalRunner.FreshGate gate){
   if(!active())return V4GoalRunner.Dispatch.FAILED;
   AccessibilityNodeInfo tree=root();if(tree==null)return V4GoalRunner.Dispatch.STALE;
   AccessibilityNodeInfo node=null;
   try{
    V4ScreenIndex.Snapshot fresh=snapshot(tree,ticket.screen.generation,false);
    V4ScreenIndex.Element expected=V4IndexedAction.resolve(ticket.screen,fresh,ticket.number,ticket.action,SystemClock.elapsedRealtime());
    if(expected==null)return stageInvalid?V4GoalRunner.Dispatch.FAILED:V4GoalRunner.Dispatch.STALE;
    String kind=expected.label;
    if(ticket.action==V4ScreenIndex.CLICK){
     LiveVisibleTargets.Target row;
     if(V4GoalOptions.TARGET.equals(kind)){
      LiveVisibleTargets.Result candidates=LiveVisibleTargets.findExact(tree,pkg,label,false);
      if(candidates.matches.size()>1){stageInvalid=true;return V4GoalRunner.Dispatch.FAILED;}
      row=candidates.unique();
     }else row=menu(tree,kind);
     if(row==null||!expected.same(tagged(navigationProjection(row),kind)))return V4GoalRunner.Dispatch.STALE;
     String requested=V4GoalOptions.TARGET.equals(kind)?label:row.label;
     beforeClick=LiveScreenEvidence.capture(tree,LiveVisibleTargets.normalize(requested));
     // Re-read the entire authorized candidate set at the final click boundary.
     final boolean[] authorized={false};
     LiveVisibleTargets.NavigationAttempt outcome=LiveVisibleTargets.attemptV4Navigation(tree,pkg,requested,row,current->{
      V4ScreenIndex.Snapshot again=snapshot(tree,ticket.screen.generation,false);
      V4ScreenIndex.Element finalItem=again==null?null:again.element(ticket.number);
      authorized[0]=active()&&expected.same(finalItem)&&expected.same(tagged(navigationProjection(current),kind))&&gate.authorize(again);
      return authorized[0];
     });
     // Only a proven stale read before dispatch may replan. Ambiguity,
     // invalid context and denied gates are terminal; never replay Android.
     if(outcome!=LiveVisibleTargets.NavigationAttempt.REQUESTED){
      if(authorized[0]||outcome==LiveVisibleTargets.NavigationAttempt.ANDROID_REJECTED)return V4GoalRunner.Dispatch.UNKNOWN;
      return outcome.refreshable()&&!stageInvalid?V4GoalRunner.Dispatch.STALE:V4GoalRunner.Dispatch.FAILED;
     }
     waitingKind=kind;waitingLabel=requested;waitingAction=ticket.action;checks=0;
     if(!V4GoalOptions.TARGET.equals(kind))visitedMenus.add(kind);
     return V4GoalRunner.Dispatch.REQUESTED;
    }
    ScrollTarget targetScroll=scrollScan(tree,pkg,"down").unique();
    if(targetScroll==null||!expected.same(tagged(targetScroll.element,V4GoalOptions.DOWN)))return V4GoalRunner.Dispatch.STALE;
    node=AccessibilityNodeInfo.obtain(tree);
    for(int child:expected.path()){
     if(node==null||!attachmentSafe(node,tree,pkg))return V4GoalRunner.Dispatch.STALE;
     AccessibilityNodeInfo next=node.getChild(child);node.recycle();node=next;
    }
    if(node==null||!node.refresh())return V4GoalRunner.Dispatch.STALE;
    ScrollTarget current=scrollTarget(node,expected.path(),tree.getWindowId(),pkg,"down");
    if(!targetScroll.same(current)||!active())return V4GoalRunner.Dispatch.STALE;
    V4ScreenIndex.Snapshot again=snapshot(tree,ticket.screen.generation,false);
    if(again==null||!expected.same(again.element(ticket.number)))return stageInvalid?V4GoalRunner.Dispatch.FAILED:V4GoalRunner.Dispatch.STALE;
    if(!gate.authorize(again))return V4GoalRunner.Dispatch.FAILED;
    // Bind evidence to this exact source and dispatch time. No event data
    // is retained except the local movement flag and monotonic timestamp.
    scrollNode=AccessibilityNodeInfo.obtain(node);scrollObserved=false;lastScrollAt=0;
    dispatchedAt=SystemClock.uptimeMillis();waitingAction=ticket.action;checks=0;
    if(!node.performAction(current.androidAction)){clearScroll();return V4GoalRunner.Dispatch.UNKNOWN;}
    return V4GoalRunner.Dispatch.REQUESTED;
   }catch(RuntimeException ex){clearScroll();return V4GoalRunner.Dispatch.UNKNOWN;}
   finally{if(node!=null)node.recycle();tree.recycle();}
  }
  void scrollEvent(AccessibilityEvent e){
   if(waitingAction!=V4ScreenIndex.SCROLL_FORWARD||scrollNode==null||!active()||
      e.getEventType()!=AccessibilityEvent.TYPE_VIEW_SCROLLED||e.getWindowId()!=window||
      e.getPackageName()==null||!pkg.contentEquals(e.getPackageName())||
      e.getEventTime()<dispatchedAt||Build.VERSION.SDK_INT<28||e.getScrollDeltaY()<=0)return;
   AccessibilityNodeInfo source=null;
   try{source=e.getSource();if(source!=null&&scrollNode!=null&&scrollNode.equals(source)){scrollObserved=true;lastScrollAt=SystemClock.uptimeMillis();}}
   catch(RuntimeException ignored){}finally{if(source!=null)source.recycle();}
  }
  void clearScroll(){if(scrollNode!=null){scrollNode.recycle();scrollNode=null;}scrollObserved=false;lastScrollAt=0;}
  void tick(){
   if(pendingOpenGoal!=this)return;
   if(!active()){finish("v4_goal_cancelled");return;}
   if(runner.needsStep()){
    V4PlanningLoop.Offer observed=runner.offerStep();
    if(observed!=null){
     if(runner.retrying()){
      // The stale ticket never dispatched. A local unique match is the only
      // permitted replacement, so no new remote planning request is needed.
      runner.choose(observed,runner.retryChoice(observed));
     }else{
     V4GoalOptions.Offer options=V4GoalOptions.from(UUID.randomUUID().toString(),observed.screen);
     if(options==null||options.size()==0)runner.choose(observed,null);
     else{
      V4GoalRunner.Choice direct=options.direct();
      if(direct!=null)runner.choose(observed,direct);
      else if(localOnly)runner.choose(observed,options.legacyFallback());
      else{
       choiceClient=new V4GoalChoiceClient(ScreenLabService.this,h,label,options,choice->{
        choiceClient=null;
        if(pendingOpenGoal!=this||!active()||!runner.awaiting(observed))return;
        runner.choose(observed,choice);tick();
       });
       choiceClient.start();
       h.postDelayed(()->{
        if(pendingOpenGoal==this&&runner.awaiting(observed)){
         if(choiceClient!=null){choiceClient.cancel();choiceClient=null;}
         runner.choose(observed,null);tick();
        }
       },12000);
       return;
      }
     }
     }
    }
   }
   if(pendingOpenGoal!=this)return;
   if(runner.waiting()){V4PlanningLoop.Ticket ticket=runner.pendingTicket();h.postDelayed(()->verify(ticket),200);return;}
   if(runner.needsStep()){h.postDelayed(()->tick(),120);return;}
   finish(runner.completed()?"v4_goal_verified":"v4_goal_stopped_"+runner.code());
  }
  void verify(V4PlanningLoop.Ticket ticket){
   if(pendingOpenGoal!=this||!runner.waitingFor(ticket))return;
   if(!active()){finish("v4_goal_cancelled");return;}
   AccessibilityNodeInfo tree=root();boolean verified=false;
   LiveScreenEvidence verifiedContext=null;
   if(tree!=null)try{
    if(waitingAction==V4ScreenIndex.CLICK){
     LiveScreenEvidence after=LiveScreenEvidence.capture(tree,LiveVisibleTargets.normalize(waitingLabel));
     boolean newHeading=LiveScreenEvidence.newlyVisibleHeading(beforeClick,after);
     if(V4GoalOptions.TARGET.equals(waitingKind)){goal=newHeading;verified=goal;}
     else if(tree.getWindowId()==window){
      // Only continue if this intermediate navigation actually exposed the
      // named target or a new matching heading. A layout hash is insufficient.
      LiveVisibleTargets.Target exposed=LiveVisibleTargets.findExact(tree,pkg,label,false).unique();
      verified=newHeading||exposed!=null;
     }
    }else verified=tree.getWindowId()==window&&scrollObserved&&SystemClock.uptimeMillis()-lastScrollAt>=150&&matchesStage(tree,false);
    if(verified&&!goal){
     verifiedContext=LiveScreenEvidence.capture(tree,"");
     // Bind the next stage to the independently observed resulting page.
     // Do not leave a gap in which an unrelated screen can become its origin.
     verified=LiveScreenEvidence.sameNavigationContext(verifiedContext,verifiedContext)&&
       pkg.contentEquals(String.valueOf(tree.getPackageName()))&&tree.getWindowId()==window;
    }
   }catch(RuntimeException ignored){verified=false;}finally{tree.recycle();}
   if(pendingOpenGoal!=this||!runner.waitingFor(ticket))return;
   if(!verified&&++checks<7){h.postDelayed(()->verify(ticket),200);return;}
   clearScroll();waitingAction=0;waitingKind="";waitingLabel="";beforeClick=null;
   boolean accepted=runner.receipt(ticket,verified?V4PlanningLoop.Outcome.VERIFIED_STEP:V4PlanningLoop.Outcome.UNKNOWN);
   // A verified intermediate action may establish a new page context, but
   // its next observation must still agree with that verified page.
   if(verified&&accepted){stageContext=verifiedContext;stageInvalid=false;}
   tick();
  }
  void finish(String result){
   if(pendingOpenGoal!=this)return;
   pendingOpenGoal=null;planBusy=false;close();LiveVoiceService.reportNavigationReview(scope,id,result);
  }
  void close(){
   if(choiceClient!=null){choiceClient.cancel();choiceClient=null;}
   if(runner!=null)runner.cancel();clearScroll();beforeClick=null;stageContext=null;
   if(oldEventTypes!=-1)try{
    android.accessibilityservice.AccessibilityServiceInfo info=getServiceInfo();
    if(info!=null){info.eventTypes=oldEventTypes;setServiceInfo(info);}
   }catch(RuntimeException ignored){}finally{oldEventTypes=-1;}
  }
 }
 /** Shared local indexed navigation, no app-specific executor. */
 private boolean navigationPilotAllowed(String scope,String pkg){
  return directAllowed(scope)&&pkg.equals(target)&&!planBusy&&!voicePending&&pendingV4Navigation==null;
 }
 static V4ScreenIndex.Element navigationProjection(LiveVisibleTargets.Target item){
  if(item==null||item.chatTitle||item.score!=0)return null;
  android.graphics.Rect b=item.bounds;
  return new V4ScreenIndex.Element(item.path,item.window,V4NavigationPilot.CONTROL,item.id,item.cls,b.left,b.top,b.right,b.bottom,V4ScreenIndex.CLICK);
 }
 private String clickIndexedNavigation(AccessibilityNodeInfo tree,String pkg,String requested,LiveVisibleTargets.Target item,String header,String scope,String id){
  if(!navigationPilotAllowed(scope,pkg)||!LiveVisibleTargets.permittedLabel(requested))return "navigation_control_changed";
  V4NavigationPilot pilot=new V4NavigationPilot(id,pkg,V4ScreenIndex.CLICK,()->directAllowed(scope)&&pkg.equals(target),SystemClock.elapsedRealtime());
  if(!pilot.offer(navigationProjection(item),SystemClock.elapsedRealtime())){pilot.cancel();return "navigation_control_changed";}
  LiveScreenEvidence before=LiveScreenEvidence.capture(tree,"");
  try{
   LiveVisibleTargets.NavigationAttempt outcome=LiveVisibleTargets.attemptV4Navigation(tree,pkg,requested,item,fresh->
    navigationPilotAllowed(scope,pkg)&&header.equals(whatsappHeader(tree,pkg))&&pilot.dispatch(navigationProjection(fresh),SystemClock.elapsedRealtime()));
   if(outcome==LiveVisibleTargets.NavigationAttempt.REQUESTED)return observeNavigation(pilot,before,pkg,scope,id);
   if(outcome.refreshable()&&navigationPilotAllowed(scope,pkg)&&pilot.retryFreshClick(SystemClock.elapsedRealtime())){
    pendingV4Navigation=pilot;planBusy=true;long action=++serial;
    h.postDelayed(()->retryIndexedNavigation(action,pilot,pkg,requested,item.window,header,before,scope,id),120);
    return V4NavigationPilot.PENDING;
   }
   pilot.cancel();return "navigation_control_changed";
  }catch(RuntimeException ex){pilot.cancel();return "navigation_control_changed";}
 }
 /** A fresh exact local offer may have a different path/bounds after scroll.
  * Never substitute it into the original ticket. No action is replayed after
  * a consumed gate, Android rejection, ambiguity, or scope/window change. */
 private boolean indexedRetryActive(long action,V4NavigationPilot pilot,String pkg,String scope){
  return pendingV4Navigation==pilot&&action==serial&&planBusy&&!voicePending&&pkg.equals(target)&&directAllowed(scope);
 }
 private boolean sameIndexedRetryContext(AccessibilityNodeInfo tree,String pkg,String header,LiveScreenEvidence original){
  return header.equals(whatsappHeader(tree,pkg))&&
    LiveScreenEvidence.sameNavigationContext(original,LiveScreenEvidence.capture(tree,""));
 }
 private void retryIndexedNavigation(long action,V4NavigationPilot pilot,String pkg,String requested,int window,String header,LiveScreenEvidence original,String scope,String id){
  if(pendingV4Navigation!=pilot)return;
  if(indexedRetryActive(action,pilot,pkg,scope)){
   AccessibilityNodeInfo tree=root();
   if(tree!=null)try{
    if(tree.getWindowId()==window&&tree.isVisibleToUser()&&indexedRetryActive(action,pilot,pkg,scope)&&sameIndexedRetryContext(tree,pkg,header,original)){
     LiveVisibleTargets.Target fresh=LiveVisibleTargets.findExact(tree,pkg,requested,false).unique();
     if(fresh!=null&&!fresh.chatTitle&&fresh.score==0&&pilot.offer(navigationProjection(fresh),SystemClock.elapsedRealtime())){
      LiveScreenEvidence before=LiveScreenEvidence.capture(tree,"");
      LiveVisibleTargets.NavigationAttempt outcome=LiveVisibleTargets.attemptV4Navigation(tree,pkg,requested,fresh,current->
       indexedRetryActive(action,pilot,pkg,scope)&&sameIndexedRetryContext(tree,pkg,header,original)&&pilot.dispatch(navigationProjection(current),SystemClock.elapsedRealtime()));
      if(outcome==LiveVisibleTargets.NavigationAttempt.REQUESTED){observeNavigation(pilot,before,pkg,scope,id);return;}
      if(outcome.refreshable()&&indexedRetryActive(action,pilot,pkg,scope)&&pilot.retryFreshClick(SystemClock.elapsedRealtime())){
       h.postDelayed(()->retryIndexedNavigation(action,pilot,pkg,requested,window,header,original,scope,id),120);return;
      }
     }
    }
   }catch(RuntimeException ignored){}finally{tree.recycle();}
  }
  if(pendingV4Navigation==pilot){
   pilot.cancel();pendingV4Navigation=null;planBusy=false;
   LiveVoiceService.reportNavigationReview(scope,id,"navigation_control_changed");
  }
 }
 static final class ScrollTarget {
  final V4ScreenIndex.Element element;final int androidAction;
  ScrollTarget(V4ScreenIndex.Element e,int action){element=e;androidAction=action;}
  boolean same(ScrollTarget b){return b!=null&&androidAction==b.androidAction&&element.same(b.element);}
 }
 static final class ScrollScan {
  final List<ScrollTarget> matches=new ArrayList<>();int visited;boolean complete=true;
  ScrollTarget unique(){return complete&&matches.size()==1?matches.get(0):null;}
 }
 private static ScrollTarget scrollTarget(AccessibilityNodeInfo node,int[] path,int window,String pkg,String direction){
  if(node==null||node.getWindowId()!=window||node.getPackageName()==null||!pkg.contentEquals(node.getPackageName())||
     scrollProtected(node)||!node.isVisibleToUser()||!node.isEnabled()||!node.isScrollable())return null;
  boolean down="down".equals(direction);
  int actual=down?AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN.getId():AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP.getId();
  int fallback=down?AccessibilityNodeInfo.ACTION_SCROLL_FORWARD:AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD;
  String cls=String.valueOf(node.getClassName());
  boolean found=false,foundFallback=false,horizontal=false;
  for(AccessibilityNodeInfo.AccessibilityAction action:node.getActionList()){
   if(action.getId()==actual)found=true;
   if(action.getId()==fallback)foundFallback=true;
   if(action.getId()==AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_LEFT.getId()||
      action.getId()==AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_RIGHT.getId())horizontal=true;
  }
  AccessibilityNodeInfo.CollectionInfo collection=node.getCollectionInfo();
  int choice=LiveNavigationPolicy.verticalScrollAction(cls,node.isScrollable(),found,foundFallback,horizontal,
    collection==null?-1:collection.getRowCount(),collection==null?-1:collection.getColumnCount());
  if(choice==0)return null;
  if(choice==2)actual=fallback;
  android.graphics.Rect b=new android.graphics.Rect();node.getBoundsInScreen(b);
  if(b.isEmpty())return null;
  return new ScrollTarget(new V4ScreenIndex.Element(path,window,V4NavigationPilot.SCROLL,node.getViewIdResourceName(),cls,
   b.left,b.top,b.right,b.bottom,down?V4ScreenIndex.SCROLL_FORWARD:V4ScreenIndex.SCROLL_BACKWARD),actual);
 }
 private static boolean scrollProtected(AccessibilityNodeInfo node){
  return node.isPassword()||node.isEditable()||(Build.VERSION.SDK_INT>=34&&node.isAccessibilityDataSensitive());
 }
 private static void collectVerticalScroll(AccessibilityNodeInfo node,int[] path,int window,String pkg,String direction,ScrollScan scan){
  if(!scan.complete||scan.matches.size()>1)return;
  if(++scan.visited>MAX_NODES||path.length>16){scan.complete=false;return;}
  if(scrollProtected(node)||!node.isVisibleToUser()||!node.isEnabled())return;
  if(node.getWindowId()!=window||node.getPackageName()==null||!pkg.contentEquals(node.getPackageName())){scan.complete=false;return;}
  if(node.isScrollable()){
   ScrollTarget t=scrollTarget(node,path,window,pkg,direction);
   // A valid outer container owns its scroll; an unsupported outer container
   // must not hide a nested, uniquely eligible vertical list.
   if(t!=null){scan.matches.add(t);return;}
  }
  for(int i=0;i<node.getChildCount()&&scan.complete&&scan.matches.size()<=1;i++){
   AccessibilityNodeInfo child=node.getChild(i);if(child==null){scan.complete=false;break;}
   int[] next=Arrays.copyOf(path,path.length+1);next[path.length]=i;
   try{collectVerticalScroll(child,next,window,pkg,direction,scan);}finally{child.recycle();}
  }
 }
 static ScrollScan scrollScan(AccessibilityNodeInfo tree,String pkg,String direction){
  ScrollScan scan=new ScrollScan();
  if(tree==null){scan.complete=false;return scan;}
  collectVerticalScroll(tree,new int[0],tree.getWindowId(),pkg,direction,scan);
  return scan;
 }
 private String scrollIndexed(AccessibilityNodeInfo shown,String direction,String scope,String id){
  String pkg=target;
  if(!navigationPilotAllowed(scope,pkg)||!LiveNavigationPolicy.scrollDirection(direction))return "navigation_control_changed";
  ScrollScan initial=scrollScan(shown,pkg,direction);
  if(!initial.complete)return "visible_target_scan_incomplete";
  ScrollTarget original=initial.unique();
  if(original==null)return initial.matches.isEmpty()?"scroll_control_not_found":"scroll_control_ambiguous";
  V4NavigationPilot pilot=new V4NavigationPilot(id,pkg,original.element.actions,()->directAllowed(scope)&&pkg.equals(target),SystemClock.elapsedRealtime());
  if(!pilot.offer(original.element,SystemClock.elapsedRealtime())){pilot.cancel();return "navigation_control_changed";}
  AccessibilityNodeInfo tree=root(),node=null;
  if(tree==null){pilot.cancel();return "navigation_control_changed";}
  try{
   ScrollTarget fresh=scrollScan(tree,pkg,direction).unique();
   if(!original.same(fresh)){pilot.cancel();return "navigation_control_changed";}
   node=AccessibilityNodeInfo.obtain(tree);
   for(int child:fresh.element.path()){
    if(node==null||!attachmentSafe(node,tree,pkg)){pilot.cancel();return "navigation_control_changed";}
    AccessibilityNodeInfo next=node.getChild(child);node.recycle();node=next;
   }
   if(node==null||!node.refresh()){pilot.cancel();return "navigation_control_changed";}
   LiveScreenEvidence before=LiveScreenEvidence.capture(tree,"");
   ScrollTarget current=scrollTarget(node,fresh.element.path(),tree.getWindowId(),pkg,direction);
   if(!fresh.same(current)||!navigationPilotAllowed(scope,pkg)||!pilot.dispatch(current.element,SystemClock.elapsedRealtime())||
      !node.performAction(current.androidAction)){pilot.cancel();return "navigation_control_changed";}
   return observeNavigation(pilot,before,pkg,scope,id);
  }catch(RuntimeException ex){pilot.cancel();return "navigation_control_changed";}
  finally{if(node!=null)node.recycle();tree.recycle();}
 }
 private String observeNavigation(V4NavigationPilot pilot,LiveScreenEvidence before,String pkg,String scope,String id){
  pendingV4Navigation=pilot;planBusy=true;long action=++serial;
  h.postDelayed(()->verifyNavigationObservation(action,pilot,before,pkg,scope,id,0),180);
  return V4NavigationPilot.PENDING;
 }
 private void verifyNavigationObservation(long action,V4NavigationPilot pilot,LiveScreenEvidence before,String pkg,String scope,String id,int attempt){
  if(pendingV4Navigation!=pilot)return;
  if(action!=serial||!pkg.equals(target)||!directAllowed(scope)){
   pilot.cancel();if(pendingV4Navigation==pilot){pendingV4Navigation=null;planBusy=false;}return;
  }
  AccessibilityNodeInfo tree=root();LiveScreenEvidence after=null;
  if(tree!=null)try{after=LiveScreenEvidence.capture(tree,"");}catch(RuntimeException ignored){}finally{tree.recycle();}
  if(pendingV4Navigation!=pilot)return;
  String layout=LiveScreenEvidence.compare(before,after);
  if(!V4NavigationPilot.CHANGED.equals(V4NavigationPilot.observationCode(layout))&&attempt<2){
   h.postDelayed(()->verifyNavigationObservation(action,pilot,before,pkg,scope,id,attempt+1),180);return;
  }
  String result=pilot.finish(layout,SystemClock.elapsedRealtime());
  pendingV4Navigation=null;planBusy=false;
  LiveVoiceService.reportNavigationReview(scope,id,result);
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
 void requestPlan(long id,String command,int retry){
  if(id!=serial||!session()||!planBusy||!calculator())return;
  Map<String,Item> keys=calculatorKeys();
  if(keys==null&&retry<3){h.postDelayed(()->requestPlan(id,command,retry+1),300);return;}
  String expr=normalize(command).replaceFirst("^(?:احسب|calculate)\\s+","")
    .replaceAll("\\s+(?:زائد|plus)\\s+","+").replaceAll("\\s+(?:ناقص|minus)\\s+","-")
    .replaceAll("\\s+(?:ضرب|times)\\s+","*").replaceAll("\\s+(?:تقسيم|علي|divided by)\\s+","/")
    .replace("×","*").replace("÷","/").replace("٫",".").replaceAll("\\s+","");
  if(expr.length()>24||!expr.matches("[0-9]+(?:\\.[0-9]+)?(?:[+*/-][0-9]+(?:\\.[0-9]+)?){1,5}")){
   planError(id,"قل العملية بأرقام، مثلاً ٢ زائد ٣.");return;
  }
  List<String> steps=new ArrayList<>();steps.add("C");
  for(char c:expr.toCharArray())steps.add(String.valueOf(c));
  steps.add("=");
  if(keys==null||!keys.keySet().containsAll(steps)){planError(id,"بعض أزرار الحاسبة غير متاحة.");return;}
  previewPlan(id,expr,steps);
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

