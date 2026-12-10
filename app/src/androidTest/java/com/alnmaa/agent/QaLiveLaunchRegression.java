package com.alnmaa.agent;

import android.accessibilityservice.AccessibilityService;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.content.Intent;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.EditText;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import okhttp3.Request;
import okhttp3.WebSocket;
import okio.ByteString;
import org.json.JSONArray;
import org.json.JSONObject;

/** Exercises the real chat and service through a synthetic provider boundary. */
final class QaLiveLaunchRegression {
 private static final String BUSINESS="com.whatsapp.w4b", TELEGRAM="org.telegram.messenger";
 private static final String TYPED_BUSINESS="فتاح واتساب للاعمال";
 private final Instrumentation device;
 private final UiAutomation ui;
 private final RecordedTransport transport=new RecordedTransport();
 private LiveVoiceActivity chat;
 private LiveVoiceService service;
 private LiveActionHistory receipts;
 private Method receive;
 private int epoch;

 QaLiveLaunchRegression(Instrumentation device,UiAutomation ui){this.device=device;this.ui=ui;}

 int run()throws Exception{
  require(await(()->ScreenLabService.active!=null),"emulator Screen Lab service did not bind");
  String own=device.getTargetContext().getPackageName();
  chat=(LiveVoiceActivity)device.startActivitySync(new Intent(device.getTargetContext(),LiveVoiceActivity.class)
   .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
  require(await(LiveVoiceActivity::chatVisible),"NAMA chat did not get Android window focus");
  require(await(()->read(field(LiveVoiceService.class,"instance"),null)!=null),"NAMA chat did not bind the Live service");
  boolean enabled=LiveControlPreferences.enabled(device.getTargetContext());
  try{
   onUi(()->{
    service=(LiveVoiceService)read(field(LiveVoiceService.class,"instance"),null);
    method("initializeSession").invoke(service);
    field(LiveVoiceService.class,"socket").set(service,transport);
    field(LiveVoiceService.class,"ready").setBoolean(service,true);
    epoch=field(LiveVoiceService.class,"epoch").getInt(service);
    receipts=(LiveActionHistory)read(field(LiveVoiceService.class,"actionHistory"),null);
    receive=method("message",int.class,WebSocket.class,String.class);
   });

   onUi(()->LiveControlPreferences.setEnabled(chat,false));
   sendThroughChat(TYPED_BUSINESS);
   require(await(()->receipts.summarize().contains("open_app: app_control_disabled")),"disabled app control did not return its receipt");
   require(own.equals(foreground())&&transport.outbound.isEmpty(),"disabled launch reached Android or the provider");

   onUi(()->{
    LiveControlPreferences.setEnabled(chat,true);
    field(LiveVoiceService.class,"utteranceActive").setBoolean(service,true);
   });
   sendThroughChat(TYPED_BUSINESS);
   require(await(()->BUSINESS.equals(foreground())),"typed Live command did not launch Business, receipts="+receipts.summarize());
   require(await(()->"foreground_verified".equals(receipts.latestExecutionContext().evidence)),"typed launch did not verify foreground, receipts="+receipts.summarize());
   require(transport.outbound.size()==1&&transport.outbound.get(0).contains("\"audioStreamEnd\":true"),
    "typed launch did not close the old stream locally");

   require(ui.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK),"could not return from the Business probe");
   require(await(LiveVoiceActivity::chatVisible),"NAMA chat did not return to foreground");

   receiveLaunch("qa-wrong-account","افتح واتساب أعمال.","WhatsApp");
   require(await(()->"launch_app_not_requested".equals(receipt("qa-wrong-account"))),"mismatched voice proposal was not rejected, receipt="+receipt("qa-wrong-account"));
   require(own.equals(foreground()),"mismatched voice proposal changed foreground");
   onUi(()->receive.invoke(service,epoch,transport,"{\"serverContent\":{\"turnComplete\":true}}"));

   receiveLaunch("qa-voice-telegram","افتح تليجرام.","Telegram");
   require(await(()->TELEGRAM.equals(foreground())),"voice transcript did not launch Telegram, receipt="+receipt("qa-voice-telegram"));
   require(await(()->"app_foreground_verified".equals(receipt("qa-voice-telegram"))),"voice launch did not verify foreground, receipt="+receipt("qa-voice-telegram"));
   return 4;
  }finally{
   onUi(()->{LiveControlPreferences.setEnabled(chat,enabled);LiveVoiceService.newConversation();chat.finish();});
  }
 }

 private void sendThroughChat(String text)throws Exception{
  onUi(()->{
   EditText editor=(EditText)read(field(LiveVoiceActivity.class,"typed"),chat);
   Button send=(Button)read(field(LiveVoiceActivity.class,"send"),chat);
   editor.setText(text);
   require(send.performClick(),"NAMA send button did not handle the click");
  });
 }

 private void receiveLaunch(String id,String transcript,String proposal)throws Exception{
  JSONObject step=new JSONObject().put("action","open_app").put("value",proposal);
  JSONObject call=new JSONObject().put("id",id).put("name","submit_phone_task_v3")
   .put("args",new JSONObject().put("steps",new JSONArray().put(step)));
  JSONObject event=new JSONObject()
   .put("serverContent",new JSONObject().put("inputTranscription",new JSONObject().put("text",transcript)))
   .put("toolCall",new JSONObject().put("functionCalls",new JSONArray().put(call)));
  onUi(()->receive.invoke(service,epoch,transport,event.toString()));
 }

 private String receipt(String id){
  LiveActionHistory.Receipt value=receipts.find(id);
  return value==null?"no_receipt":value.result;
 }

 private String foreground(){
  AccessibilityNodeInfo root=ui.getRootInActiveWindow();
  if(root==null)return "";
  try{return String.valueOf(root.getPackageName());}finally{root.recycle();}
 }

 private static boolean await(BooleanSupplier observed){
  long deadline=SystemClock.elapsedRealtime()+7000;
  do{if(observed.getAsBoolean())return true;SystemClock.sleep(70);}while(SystemClock.elapsedRealtime()<deadline);
  return false;
 }

 private static void require(boolean condition,String message){if(!condition)throw new AssertionError(message);}

 private interface UiStep {void run()throws Exception;}
 private void onUi(UiStep action){
  AtomicReference<Throwable> failure=new AtomicReference<>();
  device.runOnMainSync(()->{try{action.run();}catch(Throwable thrown){failure.set(thrown);}});
  if(failure.get()!=null)throw new AssertionError("NAMA UI test failed",failure.get());
 }

 private static Field field(Class<?> type,String name){
  try{Field f=type.getDeclaredField(name);f.setAccessible(true);return f;}
  catch(ReflectiveOperationException ex){throw new AssertionError(name,ex);}
 }

 private static Object read(Field field,Object receiver){
  try{return field.get(receiver);}catch(ReflectiveOperationException ex){throw new AssertionError(field.getName(),ex);}
 }

 private static Method method(String name,Class<?>... parameters)throws Exception{
  Method m=LiveVoiceService.class.getDeclaredMethod(name,parameters);m.setAccessible(true);return m;
 }

 private static final class RecordedTransport implements WebSocket {
  final CopyOnWriteArrayList<String> outbound=new CopyOnWriteArrayList<>();
  @Override public Request request(){return new Request.Builder().url("https://localhost/").build();}
  @Override public long queueSize(){return 0;}
  @Override public boolean send(String text){outbound.add(text);return true;}
  @Override public boolean send(ByteString bytes){throw new AssertionError("unexpected audio or network transfer");}
  @Override public boolean close(int code,String reason){return true;}
  @Override public void cancel(){}
 }
}
