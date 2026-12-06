package com.alnmaa.agent;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.view.View;
import android.widget.*;
import java.util.ArrayList;

/** A visible start/stop surface. Leaving this activity does not stop the live service. */
public final class LiveVoiceActivity extends Activity {
 private final Handler ui=new Handler(Looper.getMainLooper());
 private TextView state,task,history,latestAction,voiceState;
 private Switch stableVoice;
 private ScrollView historyScroll;
 private String renderedHistory="";
 private EditText typed;
 private Button send;
 private String reviewRequested="",displayedTaskId="";
 private Button start,stop,review,discard,floating,shareScreen;
 private static final int SCREEN_REQUEST=46;
 private boolean visible=false,pendingLaunch=false,shortcutConsumed=false;
 private final Runnable refresh=new Runnable(){public void run(){
  if(!visible||isFinishing()||isDestroyed())return;
  boolean running=LiveVoiceService.running;
  state.setText(LiveVoiceService.state);
  voiceState.setText(running?LiveVoiceService.voiceStatus()+"\n"+LiveVoiceService.screenStatus():"اختر طريقة المحادثة قبل تشغيلها.");
  stableVoice.setEnabled(!running);
  latestAction.setText(LiveVoiceService.latestActionLabel());
  start.setEnabled(!running);
  stop.setEnabled(running);
  send.setEnabled(running);
  floating.setEnabled(running);
  boolean sharing=LiveVoiceService.screenSharing();
  shareScreen.setEnabled(sharing||LiveVoiceService.screenReady());
  shareScreen.setText(sharing?"إيقاف مشاركة الشاشة":"مشاركة الشاشة مع المساعد");
  String transcript=LiveVoiceService.conversationText();
  String display=transcript.isEmpty()?"لا توجد محادثة بعد.":transcript;
  if(!renderedHistory.equals(display)){
   boolean follow=history.getHeight()-historyScroll.getHeight()-historyScroll.getScrollY()<=24;
   renderedHistory=display;history.setText(display);
   if(follow)historyScroll.post(()->historyScroll.scrollTo(0,Math.max(0,history.getHeight()-historyScroll.getHeight())));
  }
  String command=LiveVoiceService.peekTask();
  task.setText(command.isEmpty()?"لا توجد مهمة بانتظار المراجعة.":"مهمة مقترحة: "+command);
  displayedTaskId=LiveVoiceService.pendingTaskId();
  review.setEnabled(running&&!displayedTaskId.isEmpty());
  discard.setEnabled(running&&!displayedTaskId.isEmpty());
  ui.postDelayed(this,400);
 }};
 @Override public void onCreate(Bundle b){
  super.onCreate(b);
  reviewRequested=b==null?taskIdFrom(getIntent()):"";
  LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(28,56,28,28);
  root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);root.setBackgroundColor(0xffeff5f2);
  TextView title=new TextView(this);title.setText("Alnmaa Live");title.setTextSize(30);title.setTextColor(0xff124739);root.addView(title);
  TextView desc=new TextView(this);desc.setText("ابدأ المحادثة مرة واحدة، ثم انتقل لأي تطبيق. يُبث صوت الميكروفون والنص الذي تكتبه إلى Gemini ضمن الجلسة نفسها. ويمكنك الكتابة من الإشعار. لا تُحفظ التسجيلات؛ يظهر سجل المحادثة مؤقتاً ويُمسح عند إيقاف الجلسة. أوقف المحادثة بقول وقف المساعد أو من الإشعار أو الزر أدناه. تتوقف الجلسة عند إطفاء الشاشة.");root.addView(desc);
  state=new TextView(this);state.setTextSize(19);state.setPadding(0,24,0,24);root.addView(state);
  voiceState=new TextView(this);voiceState.setTextColor(0xff124739);voiceState.setTextSize(14);root.addView(voiceState);
  stableVoice=new Switch(this);stableVoice.setText("الوضع المستقر — انتظر نهاية رد المساعد");
  SharedPreferences audioPrefs=getSharedPreferences(LiveVoiceService.AUDIO_PREFS,MODE_PRIVATE);
  stableVoice.setChecked(audioPrefs.getBoolean(LiveVoiceService.STABLE_VOICE,true));
  stableVoice.setOnCheckedChangeListener((v,on)->audioPrefs.edit().putBoolean(LiveVoiceService.STABLE_VOICE,on).apply());
  root.addView(stableVoice);
  TextView voiceHelp=new TextView(this);voiceHelp.setText("أوقف الجلسة لتغيير الوضع. عند تفعيل الوضع المستقر يتوقف إرسال صوت الميكروفون مؤقتاً أثناء الرد؛ يمكنك الكتابة أو الإيقاف من الإشعار. عند تعطيله يمكنك المقاطعة بالصوت.");voiceHelp.setTextSize(13);root.addView(voiceHelp);
  latestAction=new TextView(this);latestAction.setTextColor(0xff124739);latestAction.setTextSize(14);root.addView(latestAction);
  TextView historyLabel=new TextView(this);historyLabel.setText("المحادثة الحالية");historyLabel.setTextSize(18);root.addView(historyLabel);
  historyScroll=new ScrollView(this);historyScroll.setFillViewport(true);
  history=new TextView(this);history.setTextIsSelectable(true);history.setTextSize(16);history.setPadding(12,12,12,12);historyScroll.addView(history);
  root.addView(historyScroll,new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,(int)(210*getResources().getDisplayMetrics().density)));
  typed=new EditText(this);typed.setHint("اكتب طلبك أو أكمل المحادثة");typed.setMaxLines(4);typed.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(1000)});root.addView(typed);
  send=new Button(this);send.setText("إرسال للمساعد");send.setOnClickListener(v->{if(LiveVoiceService.submitText(typed.getText().toString()))typed.setText("");else android.widget.Toast.makeText(this,"الجلسة غير جاهزة أو الطلب فارغ.",android.widget.Toast.LENGTH_SHORT).show();});root.addView(send);
  start=new Button(this);start.setText("ابدأ المحادثة المباشرة");start.setOnClickListener(v->confirmStart());root.addView(start);
  Switch auto=new Switch(this);auto.setText("بدء Live عند استدعاء المساعد بعد الموافقة الأولى");auto.setChecked(getPreferences(MODE_PRIVATE).getBoolean("shortcut_auto",true));auto.setOnCheckedChangeListener((v,on)->getPreferences(MODE_PRIVATE).edit().putBoolean("shortcut_auto",on).apply());root.addView(auto);
  stop=new Button(this);stop.setText("إيقاف الميكروفون والمحادثة");stop.setOnClickListener(v->{stop.setEnabled(false);stopService(new Intent(this,LiveVoiceService.class));});root.addView(stop);
  shareScreen=new Button(this);shareScreen.setText("مشاركة الشاشة مع المساعد");shareScreen.setEnabled(false);
  shareScreen.setOnClickListener(v->{
   if(LiveVoiceService.screenSharing()){
    startService(new Intent(this,LiveVoiceService.class).setAction(LiveVoiceService.SCREEN_STOP));return;
   }
   if(!LiveVoiceService.screenReady())return;
   new AlertDialog.Builder(this).setTitle("مشاركة الشاشة مع Gemini")
    .setMessage("ستُرسل صور الشاشة مباشرة إلى Google أثناء المشاركة. اختر تطبيقاً واحداً إن أمكن، وتجنب البيانات الحساسة وكلمات المرور. يمكنك إيقاف المشاركة من الإشعار، وتبقى المحادثة الصوتية فعالة. قد تزيد تكلفة API.")
    .setNegativeButton("إلغاء",null).setPositiveButton("متابعة",(d,w)->{
     android.media.projection.MediaProjectionManager manager=getSystemService(android.media.projection.MediaProjectionManager.class);
     if(manager!=null&&LiveVoiceService.screenReady())try{startActivityForResult(manager.createScreenCaptureIntent(),SCREEN_REQUEST);}
     catch(RuntimeException ex){Toast.makeText(this,"تعذر طلب مشاركة الشاشة.",Toast.LENGTH_SHORT).show();}
    }).show();
  });root.addView(shareScreen);
  floating=new Button(this);floating.setText("إظهار لوحة Live فوق التطبيقات");floating.setOnClickListener(v->{
   if(!LiveVoiceService.running)return;
   if(!android.provider.Settings.canDrawOverlays(this)){
    new AlertDialog.Builder(this).setTitle("اللوحة العائمة الاختيارية")
     .setMessage("يسمح هذا الإذن بإظهار زر النماء والكتابة فوق التطبيقات. لا نقرأ محتوى التطبيقات. بعد منح الإذن ارجع واضغط الزر مرة ثانية.")
     .setNegativeButton("إلغاء",null).setPositiveButton("فتح الإعدادات",(d,w)->{
      try{startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,android.net.Uri.parse("package:"+getPackageName())));}
      catch(RuntimeException e){Toast.makeText(this,"تعذر فتح إعدادات الإذن.",Toast.LENGTH_SHORT).show();}
     }).show();
   }else if(LiveVoiceService.showFloating())finish();
   else Toast.makeText(this,"تعذر إظهار اللوحة؛ تأكد من استمرار الجلسة.",Toast.LENGTH_SHORT).show();
  });root.addView(floating);
  Button hideFloating=new Button(this);hideFloating.setText("إخفاء اللوحة العائمة");hideFloating.setOnClickListener(v->LiveVoiceService.hideFloating());root.addView(hideFloating);
  Button leave=new Button(this);leave.setText("العودة للتطبيقات — المحادثة تبقى فعّالة");leave.setOnClickListener(v->finish());root.addView(leave);
  task=new TextView(this);task.setPadding(0,24,0,12);root.addView(task);
  review=new Button(this);review.setText("مراجعة المهمة وتنفيذها");review.setOnClickListener(v->openReview(displayedTaskId));root.addView(review);
  discard=new Button(this);discard.setText("إلغاء المهمة المقترحة");discard.setOnClickListener(v->LiveVoiceService.discardTask(displayedTaskId));root.addView(discard);
  Button settings=new Button(this);settings.setText("الأوامر والإعدادات السابقة");settings.setOnClickListener(v->startActivity(new Intent(this,MainActivity.class)));root.addView(settings);
  ScrollView scroll=new ScrollView(this);scroll.addView(root);setContentView(scroll);
 }
 private static String taskIdFrom(Intent intent){
  String id=intent==null?null:intent.getStringExtra("review_id");
  return id==null?"":id;
 }
 private void openReview(String id){
  if(!visible||isFinishing()||isDestroyed())return;
  String command=LiveVoiceService.takeTask(id);
  if(!command.isEmpty())startActivity(new Intent(this,LiveTaskActivity.class).putExtra("command",command));
 }
 private void requestedReview(){
  String id=reviewRequested;reviewRequested="";ui.post(()->openReview(id));
 }
 private void confirmStart(){
  if(LiveVoiceService.running)return;
  String token=AgentSecrets.load(this);if(token.isEmpty())token=MainActivity.agentToken;
  if(token==null||token.length()<32){LiveVoiceService.state="اربط مفتاح AGENT_TOKEN من الإعدادات أولاً.";return;}
  new AlertDialog.Builder(this).setTitle("بدء محادثة Live")
    .setMessage("الميكروفون سيبقى فعالاً حتى أثناء الانتقال بين التطبيقات، ويرسل الصوت مباشرة إلى Google. ستظهر إشارة الميكروفون وإشعار إيقاف. لا تستخدمه قرب محادثات خاصة دون إذن أصحابها. قد تُحسب تكلفة API.")
    .setNegativeButton("إلغاء",null).setPositiveButton("ابدأ",(d,w)->{getPreferences(MODE_PRIVATE).edit().putBoolean("live_consent",true).apply();checkPermissions();}).show();
 }
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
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
  super.onRequestPermissionsResult(request,names,results);if(request!=41)return;
  if(results.length==0){LiveVoiceService.state="لم تُمنح الصلاحيات.";return;}
  for(int result:results)if(result!=PackageManager.PERMISSION_GRANTED){LiveVoiceService.state="يلزم إذن الميكروفون والإشعار المرئي.";return;}
  launch();
 }
 private void launch(){
  if(isFinishing()||isDestroyed()||LiveVoiceService.running)return;
  if(!visible){pendingLaunch=true;return;}
  pendingLaunch=false;
  try{LiveVoiceService.state="جاري بدء المحادثة...";startForegroundService(new Intent(this,LiveVoiceService.class).setAction(LiveVoiceService.START));}
  catch(Exception e){LiveVoiceService.state="تعذر بدء خدمة المحادثة. تحقق من الصلاحيات.";}
 }
 private void handleShortcut(){
  if(shortcutConsumed||!getIntent().getBooleanExtra("assistant_shortcut",false)||!visible)return;
  shortcutConsumed=true;
  if(LiveVoiceService.running)return;
  if(getPreferences(MODE_PRIVATE).getBoolean("shortcut_auto",true)&&getPreferences(MODE_PRIVATE).getBoolean("live_consent",false)){
   String token=AgentSecrets.load(this);if(token.isEmpty())token=MainActivity.agentToken;
   if(token!=null&&token.length()>=32&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED
      &&(Build.VERSION.SDK_INT<33||checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED))launch();
  }
 }
 @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);shortcutConsumed=false;reviewRequested=taskIdFrom(intent);if(visible&&!reviewRequested.isEmpty())requestedReview();else handleShortcut();}
 @Override protected void onResume(){super.onResume();visible=true;ui.removeCallbacks(refresh);ui.post(refresh);if(!reviewRequested.isEmpty())requestedReview();else if(pendingLaunch)launch();else handleShortcut();}
 @Override protected void onPause(){visible=false;ui.removeCallbacks(refresh);super.onPause();}
}
