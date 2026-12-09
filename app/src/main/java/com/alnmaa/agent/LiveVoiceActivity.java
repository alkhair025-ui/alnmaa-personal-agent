package com.alnmaa.agent;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Native conversation-first surface. Service owns the visible, revocable Live session. */
public final class LiveVoiceActivity extends Activity {
 private final Handler ui=new Handler(Looper.getMainLooper());
 private static final int SCREEN_REQUEST=46,CHAT_EXPORT=49;
 private String pendingExport="";
 private TextView state,latestAction,task,diagnostics,audioIndicator;
 private LinearLayout messages,taskCard;
 private ChatHistoryScroll historyScroll;
 private EditText typed;
 private Button send,voice,shareScreen,review,discard;
 private String reviewRequested="",displayedTaskId="";
 private boolean visible=false,pendingLaunch=false,shortcutConsumed=false;
 private long pendingScreenUntil=0;
 private static volatile LiveVoiceActivity visibleChat;
 static boolean chatVisible(){LiveVoiceActivity a=visibleChat;return a!=null&&a.visible&&!a.isFinishing()&&!a.isDestroyed()&&a.hasWindowFocus();}
 private void contactPermission(){
  if(checkSelfPermission(Manifest.permission.READ_CONTACTS)==PackageManager.PERMISSION_GRANTED){Toast.makeText(this,"إذن جهات الاتصال مفعّل.",Toast.LENGTH_SHORT).show();return;}
  new AlertDialog.Builder(this).setTitle("جهات الاتصال")
   .setMessage("يستخدم المساعد جهات الاتصال على هاتفك فقط للعثور على الاسم الذي تطلبه. لا يرفع قائمة الأسماء أو الأرقام إلى السيرفر.")
   .setNegativeButton("إلغاء",null).setPositiveButton("السماح",(d,w)->requestPermissions(new String[]{Manifest.permission.READ_CONTACTS},47)).show();
 }
 private List<LiveConversation.Message> rendered=new ArrayList<>();
 private AlertDialog options;
 private boolean bound=false,connected=false;
 private String pendingText="";
 private final ServiceConnection chatConnection=new ServiceConnection(){
  public void onServiceConnected(ComponentName name,IBinder binder){connected=true;if(!pendingText.isEmpty())LiveVoiceService.startTextChat();}
  public void onServiceDisconnected(ComponentName name){connected=false;}
 };
 private void sendMessage(){
  String value=typed.getText().toString().trim();
  if(value.isEmpty()||!pendingText.isEmpty()||LiveVoiceService.waitingForTextReply())return;
  if(LiveVoiceService.chatReady()){
   if(LiveVoiceService.submitText(value)){typed.setText("");historyScroll.followLatest();}
   else Toast.makeText(this,"تعذر إرسال الطلب.",Toast.LENGTH_SHORT).show();
   return;
  }
  if(!connected){Toast.makeText(this,"الاتصال بالخدمة غير جاهز.",Toast.LENGTH_SHORT).show();return;}
  pendingText=value;
  if(!LiveVoiceService.startTextChat()){pendingText="";return;}
  final String request=value;
  ui.postDelayed(()->{if(pendingText.equals(request)){pendingText="";Toast.makeText(this,"تعذر الاتصال؛ الطلب ما زال في حقل الكتابة.",Toast.LENGTH_SHORT).show();}},30000);
 }

 private int bg,surface,ink,muted,line,accent,accentInk,userBubble;
 private final Runnable refresh=new Runnable(){public void run(){
  if(!visible||isFinishing()||isDestroyed())return;
  boolean running=LiveVoiceService.running,sharing=LiveVoiceService.screenSharing(),voiceOn=LiveVoiceService.voiceRunning();
  if(!pendingText.isEmpty()&&LiveVoiceService.chatReady()&&!LiveVoiceService.waitingForTextReply()){
   String request=pendingText;pendingText="";if(LiveVoiceService.submitText(request)){if(typed.getText().toString().trim().equals(request))typed.setText("");historyScroll.followLatest();}
  }
  state.setText(running?LiveVoiceService.state:"جاهز • ابدأ محادثة");
  state.setTextColor(running?accentInk:muted);
  if(!running&&!LiveVoiceService.state.equals("متوقف"))state.setText(LiveVoiceService.state);
  voice.setText(voiceOn?"■ إيقاف الصوت":"◉ بدء الصوت");
  audioIndicator.setText(LiveVoiceService.voiceIndicator());
  voice.setContentDescription(voiceOn?"إيقاف المحادثة الصوتية":"بدء المحادثة الصوتية المباشرة");
  send.setEnabled(pendingText.isEmpty()&&!LiveVoiceService.waitingForTextReply());
  typed.setHint("اسألني أو اطلب تنفيذ أمر…");
  if(pendingScreenUntil>0){
   if(SystemClock.elapsedRealtime()>=pendingScreenUntil){
    pendingScreenUntil=0;Toast.makeText(LiveVoiceActivity.this,"تعذر تجهيز Live. يمكنك المحاولة مرة أخرى.",Toast.LENGTH_SHORT).show();
   }else if(LiveVoiceService.screenReady()&&hasWindowFocus()){
    pendingScreenUntil=0;requestScreen();
   }
  }
  shareScreen.setEnabled(true);
  shareScreen.setText(sharing?"إيقاف الشاشة":pendingScreenUntil>0?"إلغاء الطلب":"▣ Live");
  shareScreen.setContentDescription(sharing?"إيقاف مشاركة الشاشة مع استمرار الصوت":"Live: محادثة صوتية مع مشاركة الشاشة");
  latestAction.setText(LiveVoiceService.latestActionLabel());
  String command=LiveVoiceService.peekTask();
  displayedTaskId=LiveVoiceService.pendingTaskId();
  taskCard.setVisibility(running&&!displayedTaskId.isEmpty()?View.VISIBLE:View.GONE);
  task.setText(command);
  review.setText(LiveVoiceService.isRecipientTask(displayedTaskId)?"اختيار المستلم":"مراجعة وتنفيذ");
  if(diagnostics!=null)diagnostics.setText(LiveVoiceService.voiceStatus()+"\n"+LiveVoiceService.screenStatus());
  renderMessages(LiveVoiceService.conversationMessages());
  ui.postDelayed(this,300);
 }};
 private String installedVersion(){
  try{
   android.content.pm.PackageInfo info=getPackageManager().getPackageInfo(getPackageName(),0);
   long code=Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode;
   return info.versionName+" ("+code+")";
  }catch(PackageManager.NameNotFoundException ex){return "غير معروف";}
 }
 private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private void palette(){
  boolean dark=(getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
  bg=dark?0xff141918:0xfff9faf9;surface=dark?0xff202826:0xffffffff;
  ink=dark?0xffedf5f0:0xff18221e;muted=dark?0xffa3b4aa:0xff66736d;
  line=dark?0xff36443e:0xffe2e9e4;accent=dark?0xff80d5ab:0xff165c42;
  accentInk=dark?0xff9be0bc:0xff165c42;userBubble=dark?0xff263d33:0xffe3f0e8;
 }
 private GradientDrawable rounded(int color,int radius,boolean border){
  GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));
  if(border)d.setStroke(dp(1),line);return d;
 }
 private TextView text(String value,int size,int color){
  TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);
  t.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);return t;
 }
 private TextView strong(String value,int size,int color){TextView t=text(value,size,color);t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
 private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
 private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 private Button button(String label,boolean primary,Runnable action){
  Button b=new Button(this);b.setAllCaps(false);b.setText(label);b.setTextSize(14);
  b.setTextColor(primary?0xffffffff:ink);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
  b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(dp(44));b.setMinimumHeight(dp(44));
  b.setPadding(dp(12),dp(8),dp(12),dp(8));
  int fill=primary?0xff165c42:surface;
  b.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x22000000),rounded(fill,22,!primary),null));
  b.setOnClickListener(v->action.run());return b;
 }
 private void gap(LinearLayout l,int height){View spacer=new View(this);l.addView(spacer,new LinearLayout.LayoutParams(1,dp(height)));}
 private void weighted(LinearLayout r,View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(3),0,dp(3),0);r.addView(v,p);}
 private void renderMessages(List<LiveConversation.Message> next){
  if(next.equals(rendered)&&messages.getChildCount()>0)return;
  boolean initial=rendered.isEmpty();
  int common=0;
  while(common<rendered.size()&&common<next.size()&&rendered.get(common).equals(next.get(common)))common++;
  if(initial||next.isEmpty()){messages.removeAllViews();common=0;}
  else while(messages.getChildCount()>common)messages.removeViewAt(messages.getChildCount()-1);
  if(next.isEmpty()){
   LinearLayout welcome=column();welcome.setGravity(Gravity.CENTER_HORIZONTAL);welcome.setPadding(dp(16),dp(42),dp(16),dp(24));
   TextView logo=strong("✳",32,accentInk);logo.setGravity(Gravity.CENTER);logo.setBackground(rounded(userBubble,32,false));
   welcome.addView(logo,new LinearLayout.LayoutParams(dp(64),dp(64)));gap(welcome,18);
   TextView heading=strong("كيف فيني ساعدك اليوم؟",23,ink);heading.setGravity(Gravity.CENTER);welcome.addView(heading);
   gap(welcome,8);TextView desc=text("احكي معي، اكتب طلبك، أو شاركني الشاشة.\nمساعدك الشخصي للتنفيذ والمحادثة.",15,muted);desc.setGravity(Gravity.CENTER);welcome.addView(desc);
   gap(welcome,22);
   for(String suggestion:new String[]{"افتح واتساب","حط مؤقت خمس دقائق","قديش شحن البطارية؟"}){
    Button hint=button(suggestion,false,()->{typed.setText(suggestion);typed.setSelection(typed.length());typed.requestFocus();});
    LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(4),0,dp(4));welcome.addView(hint,p);
   }
   messages.addView(welcome);
  }else for(int i=common;i<next.size();i++){
   LiveConversation.Message m=next.get(i);
   LinearLayout group=column();group.setGravity(m.user?Gravity.START:Gravity.END);
   group.setPadding(0,dp(8),0,dp(12));
   TextView label=strong(m.user?"أنت":"نما",12,muted);group.addView(label);
   gap(group,6);
   TextView body=text(m.text,17,ink);body.setTextIsSelectable(true);body.setLineSpacing(dp(4),1);
   body.setMaxWidth(Math.max(dp(120),getResources().getDisplayMetrics().widthPixels-dp(m.user?64:40)));
   if(m.user){body.setBackground(rounded(userBubble,20,false));body.setPadding(dp(16),dp(11),dp(16),dp(11));}
   else{body.setPadding(dp(2),dp(3),dp(2),dp(3));}
   group.addView(body,new LinearLayout.LayoutParams(-2,-2));messages.addView(group,new LinearLayout.LayoutParams(-1,-2));
  }
  rendered=new ArrayList<>(next);
  historyScroll.requestLayout();
 }
 @Override public void onCreate(Bundle b){
  super.onCreate(b);palette();
  getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
  reviewRequested=b==null?taskIdFrom(getIntent()):"";
  LinearLayout root=column();root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);root.setBackgroundColor(bg);
  // Respect Android's status/navigation bar insets, including edge-to-edge on Android 15.
  root.setOnApplyWindowInsetsListener((v,insets)->{
   int top=insets.getSystemWindowInsetTop(),bottom=insets.getSystemWindowInsetBottom();
   v.setPadding(0,top,0,bottom);return insets;
  });
  LinearLayout header=row();header.setPadding(dp(16),dp(8),dp(16),dp(8));
  LinearLayout brand=column();brand.addView(strong("نما · NAMA",23,ink));brand.addView(text("V"+installedVersion(),10,muted));state=text("جاهز",12,muted);state.setMaxLines(2);brand.addView(state);
  header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
  Button history=button("☰",false,this::showChatHistory);history.setContentDescription("الدردشات المحفوظة");header.addView(history,new LinearLayout.LayoutParams(dp(48),dp(44)));
  Button fresh=button("+",false,this::newChat);fresh.setContentDescription("دردشة جديدة");header.addView(fresh,new LinearLayout.LayoutParams(dp(48),dp(44)));
  Button menu=button("⋯",false,this::showOptions);menu.setContentDescription("خيارات وإعدادات المساعد");header.addView(menu,new LinearLayout.LayoutParams(dp(48),dp(44)));
  root.addView(header,new LinearLayout.LayoutParams(-1,-2));
  View divider=new View(this);divider.setBackgroundColor(line);root.addView(divider,new LinearLayout.LayoutParams(-1,dp(1)));
  historyScroll=new ChatHistoryScroll(this);historyScroll.setFillViewport(true);historyScroll.setClipToPadding(false);
  messages=column();messages.setPadding(dp(20),dp(12),dp(20),dp(16));historyScroll.addView(messages,new ScrollView.LayoutParams(-1,-2));
  root.addView(historyScroll,new LinearLayout.LayoutParams(-1,0,1));
  taskCard=column();taskCard.setBackground(rounded(surface,16,true));taskCard.setPadding(dp(12),dp(10),dp(12),dp(10));
  taskCard.addView(strong("إجراء بانتظار موافقتك",14,accentInk));task=text("",15,ink);task.setMaxLines(3);taskCard.addView(task);
  LinearLayout reviewRow=row();review=button("مراجعة وتنفيذ",true,()->openReview(displayedTaskId));discard=button("إلغاء",false,()->LiveVoiceService.discardTask(displayedTaskId));
  weighted(reviewRow,review);weighted(reviewRow,discard);taskCard.addView(reviewRow);taskCard.setVisibility(View.GONE);
  LinearLayout.LayoutParams taskParams=new LinearLayout.LayoutParams(-1,-2);taskParams.setMargins(dp(16),0,dp(16),dp(6));root.addView(taskCard,taskParams);
  LinearLayout bottom=column();bottom.setPadding(dp(14),dp(4),dp(14),dp(8));bottom.setBackgroundColor(bg);
  latestAction=text("",11,muted);latestAction.setMaxLines(2);bottom.addView(latestAction);gap(bottom,6);
  LinearLayout composer=column();composer.setPadding(dp(10),dp(6),dp(10),dp(8));composer.setBackground(rounded(surface,26,true));
  typed=new EditText(this);typed.setTextColor(ink);typed.setHintTextColor(muted);typed.setTextSize(16);typed.setBackgroundColor(android.graphics.Color.TRANSPARENT);
  typed.setPadding(dp(10),dp(8),dp(10),dp(4));typed.setMinHeight(dp(48));typed.setMaxLines(4);
  typed.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
  typed.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(1000)});
  typed.setHint("اكتب طلبك…");composer.addView(typed,new LinearLayout.LayoutParams(-1,-2));
  LinearLayout controls=row();shareScreen=button("▣ Live",false,this::requestLive);shareScreen.setContentDescription("Live: محادثة صوتية مع مشاركة الشاشة");
  voice=button("◉ بدء الصوت",true,()->{if(LiveVoiceService.voiceRunning()){pendingScreenUntil=0;if(!LiveVoiceService.returnToText())startService(new Intent(this,LiveVoiceService.class).setAction(LiveVoiceService.STOP));}else confirmStart();});
  send=button("↑",true,this::sendMessage);
  send.setTextSize(23);send.setContentDescription("إرسال الطلب المكتوب");weighted(controls,shareScreen);weighted(controls,voice);controls.addView(send,new LinearLayout.LayoutParams(dp(46),dp(46)));
  composer.addView(controls);audioIndicator=text("الميكروفون متوقف",12,muted);audioIndicator.setPadding(dp(8),dp(4),dp(8),dp(2));composer.addView(audioIndicator);bottom.addView(composer,new LinearLayout.LayoutParams(-1,-2));
  TextView footer=text("التنفيذ بحسب صلاحيات الهاتف • سجل الدردشات من ☰",11,muted);footer.setGravity(Gravity.CENTER);gap(bottom,6);bottom.addView(footer);root.addView(bottom,new LinearLayout.LayoutParams(-1,-2));
  root.setFocusableInTouchMode(true);setContentView(root);root.requestFocus();
  root.requestApplyInsets();renderMessages(LiveVoiceService.conversationMessages());
  bound=bindService(new Intent(this,LiveVoiceService.class),chatConnection,Context.BIND_AUTO_CREATE);
 }
 private void requestLive(){
  if(LiveVoiceService.screenSharing()){requestScreen();return;}
  if(pendingScreenUntil>0){pendingScreenUntil=0;return;}
  if(LiveVoiceService.screenReady()){requestScreen();return;}
  if(LiveVoiceService.voiceRunning()){
   pendingScreenUntil=SystemClock.elapsedRealtime()+45000;
   return;
  }
  confirmStart(true);
 }
 private void requestScreen(){
  if(LiveVoiceService.screenSharing()){startService(new Intent(this,LiveVoiceService.class).setAction(LiveVoiceService.SCREEN_STOP));return;}
  if(!LiveVoiceService.screenReady()){Toast.makeText(this,"الاتصال الصوتي غير جاهز.",Toast.LENGTH_SHORT).show();return;}
  new AlertDialog.Builder(this).setTitle("Live — مشاركة الشاشة")
   .setMessage("ستُرسل صور الشاشة إلى Google أثناء المشاركة. إذا أردت التنقّل بين عدة تطبيقات، اختر مشاركة الشاشة بالكامل في نافذة Android. اختر تطبيقاً واحداً إذا كنت تريد حصر المشاركة فيه. تجنب البيانات الحساسة وكلمات المرور. قد يوقف Android المشاركة عند بدء تسجيل شاشة آخر أو قفل الهاتف؛ عندها يبقى الصوت ويمكنك إعادة طلب المشاركة. يمكنك إيقافها من الإشعار. قد تزيد تكلفة API.")
   .setNegativeButton("إلغاء",null).setPositiveButton("متابعة",(d,w)->{
    android.media.projection.MediaProjectionManager manager=getSystemService(android.media.projection.MediaProjectionManager.class);
    if(manager!=null&&LiveVoiceService.screenReady())try{startActivityForResult(manager.createScreenCaptureIntent(),SCREEN_REQUEST);}
    catch(RuntimeException e){Toast.makeText(this,"تعذر طلب مشاركة الشاشة.",Toast.LENGTH_SHORT).show();}
   }).show();
 }
 private void showFloatingPanel(){
  if(!LiveVoiceService.running){Toast.makeText(this,"ابدأ محادثة Live أولاً.",Toast.LENGTH_SHORT).show();return;}
  if(!android.provider.Settings.canDrawOverlays(this)){
   new AlertDialog.Builder(this).setTitle("اللوحة العائمة الاختيارية")
    .setMessage("إظهار زر نما والكتابة فوق التطبيقات فقط. بعد منح الإذن ارجع واضغط الخيار مرة ثانية.")
    .setNegativeButton("إلغاء",null).setPositiveButton("فتح الإعدادات",(d,w)->{
     try{startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,android.net.Uri.parse("package:"+getPackageName())));}catch(RuntimeException e){Toast.makeText(this,"تعذر فتح إعدادات الإذن.",Toast.LENGTH_SHORT).show();}
    }).show();
  }else if(LiveVoiceService.showFloating())finish();
  else Toast.makeText(this,"تعذر إظهار اللوحة.",Toast.LENGTH_SHORT).show();
 }
 private void newChat(){
  pendingText="";pendingScreenUntil=0;pendingLaunch=false;shortcutConsumed=true;
  LiveVoiceService.newConversation();typed.setText("");renderMessages(LiveVoiceService.conversationMessages());historyScroll.followLatest();
 }
 private void showChatHistory(){
  if(isFinishing()||isDestroyed())return;
  LinearLayout content=column();content.setPadding(dp(16),dp(8),dp(16),dp(12));
  Switch save=new Switch(this);save.setText("حفظ الدردشات على الهاتف");save.setChecked(V3ChatArchive.enabled(this));
  content.addView(save);content.addView(text("الحفظ المشفّر يبدأ مع الدردشة التالية. يحفظ نص الكلام المفرّغ والردود ونتائج التنفيذ والتوقيت. لا يحفظ الصوت أو صور الشاشة. تجنّب إدخال بيانات خاصة. الحفظ اختياري، والمشاركة بموافقتك فقط.",13,muted));
  save.setOnCheckedChangeListener((v,on)->{V3ChatArchive.setEnabled(this,on);Toast.makeText(this,"ينطبق على الدردشة التالية.",Toast.LENGTH_SHORT).show();});
  String warning=V3ChatArchive.status();if(!warning.isEmpty())content.addView(text(warning,13,ink));
  LinearLayout rows=column();content.addView(rows);rows.addView(text("جارٍ قراءة السجل…",13,muted));
  ScrollView scroll=new ScrollView(this);scroll.addView(content);
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle("الدردشات المحفوظة").setView(scroll).setPositiveButton("تم",null).create();dialog.show();
  V3ChatArchive.list(this,items->{if(!dialog.isShowing()||isFinishing()||isDestroyed())return;rows.removeAllViews();
   if(items.isEmpty())rows.addView(text("لا توجد دردشات محفوظة بعد.",14,muted));
   for(V3ChatArchive.Summary item:items){Button b=button(item.label(),false,()->{dialog.dismiss();openSavedChat(item);});rows.addView(b);gap(rows,5);}
  });
 }
 private void openSavedChat(V3ChatArchive.Summary item){
  V3ChatArchive.report(this,item.id,report->{if(isFinishing()||isDestroyed())return;
   if(report.isEmpty()){Toast.makeText(this,"تعذر قراءة الدردشة.",Toast.LENGTH_SHORT).show();return;}
   LinearLayout content=column();content.setPadding(dp(12),dp(8),dp(12),dp(8));
   if(!item.id.equals(LiveVoiceService.activeArchiveId()))content.addView(button("متابعة الدردشة مع Gemini",true,()->resumeSavedChat(item)));
   String exported=item.id.equals(LiveVoiceService.activeArchiveId())?report+"\n\n[active_session_diagnostics — snapshot at export]\n"+LiveVoiceService.voiceStatus()+"\n"+LiveVoiceService.screenStatus()+"\n":report;
   TextView body=text(exported,14,ink);body.setTextIsSelectable(true);content.addView(body);ScrollView scroll=new ScrollView(this);scroll.addView(content);
   AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(item.title).setView(scroll).setPositiveButton("مشاركة التقرير",(d,w)->shareChatReport(exported)).setNegativeButton("إغلاق",null);
   if(!item.id.equals(LiveVoiceService.activeArchiveId()))b.setNeutralButton("حذف",(d,w)->new AlertDialog.Builder(this).setTitle("حذف الدردشة؟").setMessage("سيُحذف السجل المحلي لهذه الدردشة نهائياً.").setNegativeButton("إلغاء",null).setPositiveButton("حذف",(dd,ww)->{if(item.id.equals(LiveVoiceService.activeArchiveId()))return;V3ChatArchive.delete(this,item.id,ok->{Toast.makeText(this,ok?"تم حذف الدردشة":"تعذر حذفها",Toast.LENGTH_SHORT).show();});}).show());
   b.show();
  });
 }
 private void resumeSavedChat(V3ChatArchive.Summary item){
  new AlertDialog.Builder(this).setTitle("متابعة الدردشة")
   .setMessage("ستبدأ جلسة جديدة مرتبطة بهذه الدردشة. عند بدء الصوت أو إرسال طلب جديد، تُرسل آخر 12 رسالة بحد أقصى 6000 حرف إلى Gemini كسياق تاريخي. لن تُعاد الأوامر القديمة ولن يبدأ الصوت تلقائياً.")
   .setNegativeButton("إلغاء",null).setPositiveButton("متابعة",(d,w)->V3ChatArchive.loadHistory(this,item.id,history->{
    if(isFinishing()||isDestroyed()||!visible)return;
    if(history==null){Toast.makeText(this,"لا يوجد سياق قابل للاستعادة.",Toast.LENGTH_SHORT).show();return;}
    pendingText="";pendingScreenUntil=0;pendingLaunch=false;shortcutConsumed=true;
    if(LiveVoiceService.prepareContinuation(history)){typed.setText("");renderMessages(LiveVoiceService.conversationMessages());historyScroll.followLatest();Toast.makeText(this,"جاهز لاستكمال الدردشة بطلب جديد.",Toast.LENGTH_SHORT).show();}
   })).show();
 }
 private void shareChatReport(String report){
  new AlertDialog.Builder(this).setTitle("مشاركة الدردشة والتشخيص").setMessage("قد يتضمن التقرير كلامك وأسماء أشخاص ونصوص رسائل. راجعه قبل المشاركة. لا تُرسل أي بيانات تلقائياً.")
   .setNegativeButton("إلغاء",null).setPositiveButton("مشاركة نص",(d,w)->{
    if(report.length()>120000){saveChatReport(report);return;}
    Intent share=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT,"NAMA — chat QA").putExtra(Intent.EXTRA_TEXT,report);
    try{startActivity(Intent.createChooser(share,"مشاركة التقرير"));}catch(RuntimeException e){saveChatReport(report);}
   }).setNeutralButton("حفظ ملف",(d,w)->saveChatReport(report)).show();
 }
 private void saveChatReport(String report){
  pendingExport=report;
  Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain").putExtra(Intent.EXTRA_TITLE,"alnmaa-chat-qa-"+System.currentTimeMillis()+".txt");
  try{startActivityForResult(intent,CHAT_EXPORT);}catch(RuntimeException e){pendingExport="";Toast.makeText(this,"تعذر فتح مكان الحفظ.",Toast.LENGTH_SHORT).show();}
 }
 private void showOptions(){
  LinearLayout content=column();content.setPadding(dp(18),dp(12),dp(18),dp(18));
  content.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
  TextView version=new TextView(this);version.setText("الإصدار المثبّت: "+installedVersion());content.addView(version);
  Button control=new Button(this);control.setAllCaps(false);control.setText("التنقّل العام: "+(LiveControlPreferences.enabled(this)?"مفعّل":"متوقف")+" — إعدادات واستثناءات");control.setOnClickListener(v->{if(options!=null)options.dismiss();startActivity(new Intent(this,ScreenLabActivity.class));});content.addView(control);
  SharedPreferences prefs=getSharedPreferences(LiveVoiceService.AUDIO_PREFS,MODE_PRIVATE);
  Switch stable=new Switch(this);stable.setText("تجربة المقاطعة الصوتية بسماعات الرأس");stable.setChecked(prefs.getBoolean(LiveVoiceService.HEADSET_BARGE_IN,false));stable.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean(LiveVoiceService.HEADSET_BARGE_IN,on).apply();Toast.makeText(this,"يطبّق على الدردشة التالية.",Toast.LENGTH_SHORT).show();});content.addView(stable);
  TextView note=new TextView(this);note.setText("الوضع الافتراضي يحجب الميكروفون أثناء الرد لتقليل الصدى. التجربة تسمح بالمقاطعة للمحادثة عند التحقق من سماعات سلكية أو USB. الأوامر أثناء التداخل لا تنفذ؛ أعد الأمر بعد انتهاء الرد. عند فصل السماعات يرجع الحجب تلقائياً. تحتاج تجربة فعلية على الهاتف.");note.setTextSize(13);content.addView(note);gap(content,10);
  Switch speakerTest=new Switch(this);speakerTest.setText("تجربة إلغاء الصدى بدون سماعات (محادثة فقط)");speakerTest.setChecked(prefs.getBoolean(LiveVoiceService.SPEAKER_AEC_TEST,false));speakerTest.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean(LiveVoiceService.SPEAKER_AEC_TEST,on).apply();Toast.makeText(this,"يطبّق على الدردشة التالية.",Toast.LENGTH_SHORT).show();});content.addView(speakerTest);
  TextView speakerNote=new TextView(this);speakerNote.setText("اختبار اختياري للمقاطعة دون سماعات. إذا لم يدعم الجهاز إلغاء الصدى يعود حجب التداخل تلقائياً. خلال التجربة الأوامر الصوتية التي تتحكم بالهاتف متوقفة، والأوامر المكتوبة تخضع للتحقق المعتاد. أوقف التجربة وابدأ محادثة جديدة لاستعادة تنفيذ الأوامر بالصوت. استخدم زر الإيقاف لإنهاء الجلسة. هذا الخيار له الأولوية على تجربة السماعات.");speakerNote.setTextSize(13);content.addView(speakerNote);gap(content,10);
  Switch enhancedCapture=new Switch(this);enhancedCapture.setText("تحسين التقاط الأوامر الصوتية (تجريبي)");
  enhancedCapture.setChecked(prefs.getBoolean(LiveVoiceService.ENHANCED_COMMAND_CAPTURE,false));
  enhancedCapture.setOnCheckedChangeListener((view,on)->{prefs.edit().putBoolean(LiveVoiceService.ENHANCED_COMMAND_CAPTURE,on).apply();Toast.makeText(this,"يطبّق على الدردشة التالية.",Toast.LENGTH_SHORT).show();});
  content.addView(enhancedCapture);
  TextView enhancedNote=new TextView(this);
  enhancedNote.setText("يجرّب معالجة الصدى والضوضاء التي يدعمها الجهاز لتحسين وضوح الكلام، مع استمرار تنفيذ الأوامر العادية. حجب الميكروفون أثناء الرد يبقى كما هو. عند عدم توفر معالجة صالحة يرجع الالتقاط الأصلي. خيار المقاطعة بالسماعات وتجربة المحادثة فقط لهما الأولوية؛ أوقفهما لاختبار هذا الخيار. قد يتغير مسار الصوت؛ قارن النتيجة مع الوضع العادي.");
  enhancedNote.setTextSize(13);content.addView(enhancedNote);gap(content,10);
  Switch auto=new Switch(this);auto.setText("بدء الصوت عند استدعاء المساعد");auto.setChecked(getPreferences(MODE_PRIVATE).getBoolean("shortcut_auto",true));auto.setOnCheckedChangeListener((v,on)->getPreferences(MODE_PRIVATE).edit().putBoolean("shortcut_auto",on).apply());content.addView(auto);
  String[] labels={"إظهار اللوحة فوق التطبيقات","إخفاء اللوحة العائمة","إذن جهات الاتصال","إعدادات الربط والأوامر التقليدية","العودة للتطبيقات"};
  Runnable[] actions={this::showFloatingPanel,LiveVoiceService::hideFloating,this::contactPermission,()->startActivity(new Intent(this,MainActivity.class)),this::finish};
  for(int i=0;i<labels.length;i++){final Runnable action=actions[i];Button b=new Button(this);b.setAllCaps(false);b.setText(labels[i]);b.setOnClickListener(v->{if(options!=null)options.dismiss();action.run();});content.addView(b);}
  TextView title=new TextView(this);title.setText("تشخيص الصوت والشاشة");title.setTypeface(Typeface.DEFAULT,Typeface.BOLD);gap(content,12);content.addView(title);
  diagnostics=new TextView(this);diagnostics.setText(LiveVoiceService.voiceStatus()+"\n"+LiveVoiceService.screenStatus());diagnostics.setTextSize(12);content.addView(diagnostics);
  ScrollView sc=new ScrollView(this);sc.addView(content);
  options=new AlertDialog.Builder(this).setTitle("إعدادات نما").setView(sc).setPositiveButton("تم",null).create();
  options.setOnDismissListener(d->{diagnostics=null;options=null;});options.show();
 }
 private static String taskIdFrom(Intent intent){
  String id=intent==null?null:intent.getStringExtra("review_id");
  return id==null?"":id;
 }
 private void openReview(String id){
  if(!visible||isFinishing()||isDestroyed())return;
  if(LiveVoiceService.isRecipientTask(id)){
   startActivity(new Intent(this,LiveRecipientReviewActivity.class).putExtra("review_id",id));
   return;
  }
  String command=LiveVoiceService.takeTask(id);
  if(!command.isEmpty())startActivity(new Intent(this,LiveTaskActivity.class).putExtra("command",command));
 }
 private void requestedReview(){
  String id=reviewRequested;reviewRequested="";ui.post(()->openReview(id));
 }
 private void confirmStart(){confirmStart(false);}
 private void confirmStart(boolean withScreen){
  if(LiveVoiceService.voiceRunning())return;
  String token=AgentSecrets.load(this);if(token.isEmpty())token=MainActivity.agentToken;
  if(token==null||token.length()<32){LiveVoiceService.state="اربط مفتاح AGENT_TOKEN من الإعدادات أولاً.";return;}
  new AlertDialog.Builder(this).setTitle(withScreen?"بدء Live — الصوت والشاشة":"بدء محادثة صوتية")
    .setMessage("الميكروفون سيبقى فعالاً حتى أثناء الانتقال بين التطبيقات، ويرسل الصوت مباشرة إلى Google. ستظهر إشارة الميكروفون وإشعار إيقاف. لا تستخدمه قرب محادثات خاصة دون إذن أصحابها. قد تُحسب تكلفة API.")
    .setNegativeButton("إلغاء",null).setPositiveButton("ابدأ",(d,w)->{pendingScreenUntil=withScreen?SystemClock.elapsedRealtime()+45000:0;getPreferences(MODE_PRIVATE).edit().putBoolean("live_consent",true).apply();checkPermissions();}).show();
 }
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request==CHAT_EXPORT){String report=pendingExport;pendingExport="";if(result==RESULT_OK&&data!=null&&data.getData()!=null&&!report.isEmpty()){
   android.net.Uri uri=data.getData();new Thread(()->{boolean ok=false;try(java.io.OutputStream out=getContentResolver().openOutputStream(uri,"w")){if(out!=null){out.write(report.getBytes(java.nio.charset.StandardCharsets.UTF_8));ok=true;}}catch(Exception ignored){}boolean saved=ok;runOnUiThread(()->Toast.makeText(this,saved?"تم حفظ التقرير":"تعذر حفظ التقرير",Toast.LENGTH_SHORT).show());},"chat-report-export").start();
  }return;}
  if(request!=SCREEN_REQUEST||result!=RESULT_OK||data==null)return;
  Intent command=LiveVoiceService.screenIntent(this,data);
  if(command==null){Toast.makeText(this,"ابدأ المحادثة قبل مشاركة الشاشة.",Toast.LENGTH_SHORT).show();return;}
  try{startService(command);}catch(RuntimeException ex){Toast.makeText(this,"تعذر بدء المشاركة.",Toast.LENGTH_SHORT).show();}
 }
 private void checkPermissions(){
  ArrayList<String> missing=new ArrayList<>();
  if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)missing.add(Manifest.permission.RECORD_AUDIO);
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)missing.add(Manifest.permission.POST_NOTIFICATIONS);
  if(!missing.isEmpty()){requestPermissions(missing.toArray(new String[0]),41);return;}
  launch();
 }
 @Override public void onRequestPermissionsResult(int request,String[] names,int[] results){
  super.onRequestPermissionsResult(request,names,results);
  if(request==47){Toast.makeText(this,results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED?"تم منح إذن جهات الاتصال.":"لم يُمنح إذن جهات الاتصال.",Toast.LENGTH_SHORT).show();return;}
  if(request!=41)return;
  if(results.length==0){pendingScreenUntil=0;LiveVoiceService.state="لم تُمنح الصلاحيات.";return;}
  for(int result:results)if(result!=PackageManager.PERMISSION_GRANTED){pendingScreenUntil=0;LiveVoiceService.state="يلزم إذن الميكروفون والإشعار المرئي.";return;}
  launch();
 }
 private void launch(){
  if(isFinishing()||isDestroyed()||LiveVoiceService.voiceRunning())return;
  if(!visible){pendingLaunch=true;return;}
  pendingLaunch=false;
  try{LiveVoiceService.state="جاري بدء المحادثة...";startForegroundService(new Intent(this,LiveVoiceService.class).setAction(LiveVoiceService.START));}
  catch(Exception e){pendingScreenUntil=0;LiveVoiceService.state="تعذر بدء خدمة المحادثة. تحقق من الصلاحيات.";}
 }
 private void handleShortcut(){
  if(shortcutConsumed||!getIntent().getBooleanExtra("assistant_shortcut",false)||!visible)return;
  shortcutConsumed=true;
  if(LiveVoiceService.voiceRunning())return;
  if(getPreferences(MODE_PRIVATE).getBoolean("shortcut_auto",true)&&getPreferences(MODE_PRIVATE).getBoolean("live_consent",false)){
   String token=AgentSecrets.load(this);if(token.isEmpty())token=MainActivity.agentToken;
   if(token!=null&&token.length()>=32&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED
      &&(Build.VERSION.SDK_INT<33||checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED))launch();
  }
 }
 @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);shortcutConsumed=false;reviewRequested=taskIdFrom(intent);if(visible&&!reviewRequested.isEmpty())requestedReview();else handleShortcut();}
 @Override protected void onResume(){super.onResume();visible=true;visibleChat=this;ui.removeCallbacks(refresh);ui.post(refresh);if(!reviewRequested.isEmpty())requestedReview();else if(pendingLaunch)launch();else handleShortcut();}
 @Override protected void onPause(){visible=false;if(visibleChat==this)visibleChat=null;ui.removeCallbacks(refresh);super.onPause();}
 @Override protected void onDestroy(){ui.removeCallbacksAndMessages(null);pendingText="";pendingScreenUntil=0;if(bound){unbindService(chatConnection);bound=false;}super.onDestroy();}
}
