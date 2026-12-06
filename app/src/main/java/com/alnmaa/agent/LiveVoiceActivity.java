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
 private TextView state,task;
 private Button start,stop,review;
 private boolean visible=false,pendingLaunch=false,shortcutConsumed=false;
 private final Runnable refresh=new Runnable(){public void run(){
  if(!visible||isFinishing()||isDestroyed())return;
  boolean running=LiveVoiceService.running;
  state.setText(LiveVoiceService.state);
  start.setEnabled(!running);
  stop.setEnabled(running);
  String command=LiveVoiceService.peekTask();
  task.setText(command.isEmpty()?"لا توجد مهمة بانتظار المراجعة.":"مهمة مقترحة: "+command);
  review.setEnabled(running&&!command.isEmpty());
  ui.postDelayed(this,400);
 }};
 @Override public void onCreate(Bundle b){
  super.onCreate(b);
  LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(28,56,28,28);
  root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);root.setBackgroundColor(0xffeff5f2);
  TextView title=new TextView(this);title.setText("Alnmaa Live");title.setTextSize(30);title.setTextColor(0xff124739);root.addView(title);
  TextView desc=new TextView(this);desc.setText("ابدأ المحادثة مرة واحدة، ثم انتقل لأي تطبيق. يُبث صوت الميكروفون إلى Gemini أثناء الجلسة. لا تُحفظ التسجيلات داخل التطبيق. أوقف المحادثة بقول وقف المساعد أو من الإشعار أو الزر أدناه. تتوقف الجلسة عند إطفاء الشاشة.");root.addView(desc);
  state=new TextView(this);state.setTextSize(19);state.setPadding(0,24,0,24);root.addView(state);
  start=new Button(this);start.setText("ابدأ المحادثة المباشرة");start.setOnClickListener(v->confirmStart());root.addView(start);
  Switch auto=new Switch(this);auto.setText("بدء Live عند استدعاء المساعد بعد الموافقة الأولى");auto.setChecked(getPreferences(MODE_PRIVATE).getBoolean("shortcut_auto",true));auto.setOnCheckedChangeListener((v,on)->getPreferences(MODE_PRIVATE).edit().putBoolean("shortcut_auto",on).apply());root.addView(auto);
  stop=new Button(this);stop.setText("إيقاف الميكروفون والمحادثة");stop.setOnClickListener(v->{stop.setEnabled(false);stopService(new Intent(this,LiveVoiceService.class));});root.addView(stop);
  Button leave=new Button(this);leave.setText("العودة للتطبيقات — المحادثة تبقى فعّالة");leave.setOnClickListener(v->finish());root.addView(leave);
  task=new TextView(this);task.setPadding(0,24,0,12);root.addView(task);
  review=new Button(this);review.setText("مراجعة المهمة وتنفيذها");review.setOnClickListener(v->{
   String command=LiveVoiceService.takeTask();
   if(!command.isEmpty())startActivity(new Intent(this,LiveTaskActivity.class).putExtra("command",command));
  });root.addView(review);
  Button settings=new Button(this);settings.setText("الأوامر والإعدادات السابقة");settings.setOnClickListener(v->startActivity(new Intent(this,MainActivity.class)));root.addView(settings);
  ScrollView scroll=new ScrollView(this);scroll.addView(root);setContentView(scroll);
 }
 private void confirmStart(){
  if(LiveVoiceService.running)return;
  String token=AgentSecrets.load(this);if(token.isEmpty())token=MainActivity.agentToken;
  if(token==null||token.length()<32){LiveVoiceService.state="اربط مفتاح AGENT_TOKEN من الإعدادات أولاً.";return;}
  new AlertDialog.Builder(this).setTitle("بدء محادثة Live")
    .setMessage("الميكروفون سيبقى فعالاً حتى أثناء الانتقال بين التطبيقات، ويرسل الصوت مباشرة إلى Google. ستظهر إشارة الميكروفون وإشعار إيقاف. لا تستخدمه قرب محادثات خاصة دون إذن أصحابها. قد تُحسب تكلفة API.")
    .setNegativeButton("إلغاء",null).setPositiveButton("ابدأ",(d,w)->{getPreferences(MODE_PRIVATE).edit().putBoolean("live_consent",true).apply();checkPermissions();}).show();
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
 @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);shortcutConsumed=false;handleShortcut();}
 @Override protected void onResume(){super.onResume();visible=true;ui.removeCallbacks(refresh);ui.post(refresh);if(pendingLaunch)launch();else handleShortcut();}
 @Override protected void onPause(){visible=false;ui.removeCallbacks(refresh);super.onPause();}
}
