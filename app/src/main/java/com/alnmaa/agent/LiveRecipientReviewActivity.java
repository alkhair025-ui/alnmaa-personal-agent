package com.alnmaa.agent;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.WindowManager;
import android.widget.*;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Private on-device continuation of a WhatsApp request; never sends a message. */
public final class LiveRecipientReviewActivity extends Activity {
 static final class Request {
  final String recipient,text,app,scope,callId;
  final long expires;
  Request(String recipient,String text,String app,String scope,String callId){
   this.recipient=recipient;this.text=text;this.app=app;this.scope=scope;this.callId=callId;
   expires=SystemClock.elapsedRealtime()+180000L;
  }
  boolean valid(){return SystemClock.elapsedRealtime()<expires&&LiveVoiceService.isLiveSession(scope);}
 }
 private static final int CONTACTS_PERMISSION=73;
 private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private Request request;
 private EditText query;
 private TextView status;
 private LinearLayout choices;
 private int generation;
 private boolean completed=false,busy=false;
 private final android.os.Handler ui=new android.os.Handler(android.os.Looper.getMainLooper());
 private final Runnable reviewWatch=new Runnable(){
  @Override public void run(){
   if(isFinishing()||isDestroyed()||completed)return;
   if(!valid()){closeInvalidReview();return;}
   ui.postDelayed(this,500);
  }
 };
 private void closeInvalidReview(){
  if(request!=null&&!completed){
   String result=SystemClock.elapsedRealtime()>=request.expires?"contact_selection_expired":"contact_selection_cancelled";
   completed=true;generation++;
   LiveVoiceService.reportRecipientReview(request,result);
  }
  finish();
 }
 @Override protected void onCreate(Bundle saved){
  super.onCreate(saved);
  getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  request=LiveVoiceService.takeRecipientTask(getIntent().getStringExtra("review_id"));
  if(request==null||!request.valid()){finish();return;}
  LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setLayoutDirection(LinearLayout.LAYOUT_DIRECTION_RTL);
  int padding=Math.round(20*getResources().getDisplayMetrics().density);body.setPadding(padding,padding,padding,padding);
  TextView title=new TextView(this);title.setText("اختيار المستلم");title.setTextSize(24);body.addView(title);
  TextView draft=new TextView(this);draft.setText(request.text.isEmpty()?"فتح المحادثة فقط":"الرسالة المحفوظة:\n"+request.text+"\n\nستفتح مسودة فقط، ولن تُرسل تلقائياً.");draft.setTextSize(16);body.addView(draft);
  query=new EditText(this);query.setSingleLine(true);query.setHint("الاسم أو الرقم الدولي");query.setText(request.recipient);
  query.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(120)});body.addView(query);
  Button search=new Button(this);search.setText("بحث عن جهة الاتصال");search.setOnClickListener(v->search());body.addView(search);
  status=new TextView(this);status.setTextSize(15);body.addView(status);
  choices=new LinearLayout(this);choices.setOrientation(LinearLayout.VERTICAL);body.addView(choices);
  Button close=new Button(this);close.setText("إلغاء");close.setOnClickListener(v->closeInvalidReview());body.addView(close);
  ScrollView scroll=new ScrollView(this);scroll.addView(body);setContentView(scroll);
  search();
 }
 private boolean valid(){
  KeyguardManager k=getSystemService(KeyguardManager.class);
  return !isFinishing()&&!isDestroyed()&&!completed&&request!=null&&request.valid()&&LiveVoiceService.recipientRequestActive(request)&&k!=null&&!k.isKeyguardLocked();
 }
 private void search(){
  if(!valid()){closeInvalidReview();return;}
  String wanted=query.getText().toString().trim();
  if(wanted.isEmpty()){status.setText("اكتب جزءاً من الاسم أو الرقم.");return;}
  if(LiveContactLookup.international(wanted).isEmpty()&&checkSelfPermission(Manifest.permission.READ_CONTACTS)!=PackageManager.PERMISSION_GRANTED){
   status.setText("يلزم إذن جهات الاتصال للبحث بالاسم.");
   requestPermissions(new String[]{Manifest.permission.READ_CONTACTS},CONTACTS_PERMISSION);return;
  }
  int revision=++generation;choices.removeAllViews();status.setText("جارٍ البحث محلياً...");
  worker.execute(()->{
   LiveContactLookup.Result result=LiveContactLookup.search(this,wanted);
   runOnUiThread(()->{
    if(!valid()||revision!=generation)return;
    choices.removeAllViews();
    if(result.entries.isEmpty()){
     switch(result.status){
      case "contact_international_number_required":status.setText("الرقم الدولي غير متوفر. أدخل الرقم مع رمز الدولة (+).");break;
      case "contact_permission_required":status.setText("إذن جهات الاتصال غير ممنوح.");break;
      case "contact_not_found":status.setText("لم أجد الاسم. جرّب جزءاً آخر منه أو أدخل الرقم الدولي.");break;
      default:status.setText("تعذر إكمال البحث. جرّب الاسم أو الرقم الدولي.");
     }
     return;
    }
    status.setText("اختر جهة الاتصال الصحيحة. الأرقام والأسماء لا تُرسل إلى السيرفر.");
    for(LiveContactLookup.Entry entry:result.entries){
     Button button=new Button(this);button.setAllCaps(false);button.setText((request.text.isEmpty()?"فتح محادثة ":"")+entry.name+"\n"+entry.number);
     button.setOnClickListener(v->chooseApp(entry));choices.addView(button);
    }
   });
  });
 }
 @Override public void onRequestPermissionsResult(int code,String[] p,int[] results){
  super.onRequestPermissionsResult(code,p,results);
  if(code==CONTACTS_PERMISSION&&valid()){
   if(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)search();
   else status.setText("لم يُمنح الإذن. يمكنك إدخال الرقم الدولي مباشرة.");
  }
 }
 private void chooseApp(LiveContactLookup.Entry entry){
  if(!valid()||busy)return;
  List<String> installed=new ArrayList<>();
  Intent q=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
  for(ResolveInfo r:getPackageManager().queryIntentActivities(q,0)){
   if(r.activityInfo==null)continue;String pkg=r.activityInfo.packageName;
   if(("com.whatsapp".equals(pkg)||"com.whatsapp.w4b".equals(pkg))&&!installed.contains(pkg))installed.add(pkg);
  }
  String wanted="personal".equals(request.app)?"com.whatsapp":"business".equals(request.app)?"com.whatsapp.w4b":"";
  if(!wanted.isEmpty()&&installed.contains(wanted)){confirm(entry,wanted);return;}
  if(installed.isEmpty()){status.setText("واتساب غير مثبت.");return;}
  if(wanted.isEmpty()&&installed.size()==1){confirm(entry,installed.get(0));return;}
  String[] labels=new String[installed.size()];for(int i=0;i<labels.length;i++)labels[i]=appName(installed.get(i));
  new AlertDialog.Builder(this).setTitle("اختر تطبيق واتساب").setItems(labels,(d,i)->confirm(entry,installed.get(i))).setNegativeButton("إلغاء",null).show();
 }
 private static String appName(String pkg){return "com.whatsapp.w4b".equals(pkg)?"WhatsApp Business":"WhatsApp";}
 private void confirm(LiveContactLookup.Entry entry,String pkg){
  if(!valid()||busy)return;
  if(request.text.isEmpty()){launch(entry,pkg);return;}
  new AlertDialog.Builder(this).setTitle("فتح "+appName(pkg))
   .setMessage(entry.name+"\n"+entry.number+(request.text.isEmpty()?"":"\n\n"+request.text+"\n\nلن تُرسل الرسالة تلقائياً."))
   .setNegativeButton("إلغاء",null)
   .setPositiveButton(request.text.isEmpty()?"فتح المحادثة":"فتح المسودة",(d,w)->launch(entry,pkg)).show();
 }
 private void launch(LiveContactLookup.Entry entry,String pkg){
  if(!valid()||busy||!entry.number.equals(LiveContactLookup.international(entry.number)))return;
  busy=true;
  try{
   Uri.Builder b=Uri.parse("https://wa.me/").buildUpon().appendPath(entry.number.substring(1));
   if(!request.text.isEmpty())b.appendQueryParameter("text",request.text);
   startActivity(new Intent(Intent.ACTION_VIEW,b.build()).setPackage(pkg));
   completed=true;
   LiveVoiceService.reportRecipientReview(request,request.text.isEmpty()?"contact_chat_launch_requested_not_verified":"draft_launch_requested_not_sent");
   finish();
  }catch(RuntimeException ex){busy=false;status.setText("تعذر فتح واتساب؛ لم تُرسل الرسالة.");}
 }
 @Override protected void onResume(){
  super.onResume();ui.removeCallbacks(reviewWatch);ui.post(reviewWatch);
 }
 @Override protected void onPause(){
  ui.removeCallbacks(reviewWatch);super.onPause();
 }
 @Override protected void onDestroy(){
  ui.removeCallbacksAndMessages(null);generation++;worker.shutdownNow();
  if(request!=null&&!completed)LiveVoiceService.reportRecipientReview(request,"contact_selection_cancelled");
  request=null;super.onDestroy();
 }
}
