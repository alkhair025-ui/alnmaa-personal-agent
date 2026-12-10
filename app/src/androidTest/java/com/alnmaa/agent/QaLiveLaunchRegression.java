package com.alnmaa.agent;

import android.accessibilityservice.AccessibilityService;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.content.Intent;
import android.os.SystemClock;
import android.os.ParcelFileDescriptor;
import android.content.pm.ApplicationInfo;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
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
 private static final String BUSINESS="com.whatsapp.w4b", TELEGRAM="org.telegram.messenger", FACEBOOK="com.facebook.katana";
 private static final String TYPED_BUSINESS="فتاح واتساب للاعمال";
 private final Instrumentation device;
 private final UiAutomation ui;
 private final RecordedTransport transport=new RecordedTransport();
 private LiveVoiceActivity chat;
 private LiveVoiceService service;
 private LiveActionHistory receipts;
 private Method receive;
 private int epoch,tabCases;
 int tabCases(){return tabCases;}

 QaLiveLaunchRegression(Instrumentation device,UiAutomation ui){this.device=device;this.ui=ui;}

 int run()throws Exception{
  String own=device.getTargetContext().getPackageName();
  chat=(LiveVoiceActivity)device.startActivitySync(new Intent(device.getTargetContext(),LiveVoiceActivity.class)
   .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
  require(await(LiveVoiceActivity::chatVisible),"NAMA chat did not get Android window focus");
  require(await(()->read(field(LiveVoiceService.class,"instance"),null)!=null),"NAMA chat did not bind the Live service");
  boolean enabled=LiveControlPreferences.enabled(device.getTargetContext());
  try{
   ensureEmulatorScreenLab();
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

   testTab(BUSINESS,"chats","calls","روح على المكالمات.","tab","calls","qa-business-tab");

   require(ui.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK),"could not return from the Business probe");
   require(await(LiveVoiceActivity::chatVisible),"NAMA chat did not return to foreground");

   receiveLaunch("qa-wrong-account","افتح واتساب أعمال.","WhatsApp");
   require(await(()->"launch_app_not_requested".equals(receipt("qa-wrong-account"))),"mismatched voice proposal was not rejected, receipt="+receipt("qa-wrong-account"));
   require(own.equals(foreground()),"mismatched voice proposal changed foreground");
   onUi(()->receive.invoke(service,epoch,transport,"{\"serverContent\":{\"turnComplete\":true}}"));

   receiveLaunch("qa-voice-telegram","افتح تليجرام.","Telegram");
   require(await(()->TELEGRAM.equals(foreground())),"voice transcript did not launch Telegram, receipt="+receipt("qa-voice-telegram"));
   require(await(()->"app_foreground_verified".equals(receipt("qa-voice-telegram"))),"voice launch did not verify foreground, receipt="+receipt("qa-voice-telegram"));
   completeTurn();
   // Deliberate denial: the disposable emulator does not grant NAMA the
   // assistant role. Keep the background launch boundary intact.
   android.app.role.RoleManager role=chat.getSystemService(android.app.role.RoleManager.class);
   require(role==null||!role.isRoleHeld(android.app.role.RoleManager.ROLE_ASSISTANT),
    "background-denial fixture requires no assistant role");
   require(TELEGRAM.equals(foreground())&&!LiveVoiceActivity.chatVisible(),
    "background-denial fixture requires Telegram foreground");
   receiveLaunch("qa-background-facebook-denied","افتح فيسبوك.","Facebook");
   require(await(()->"launch_requires_foreground".equals(receipt("qa-background-facebook-denied"))),
    "background launch gate not enforced: "+receipt("qa-background-facebook-denied"));
   require(TELEGRAM.equals(foreground()),"denied launch changed foreground");
   completeTurn();
   // A fresh, independent request from the visible chat, not a retry or
   // a permission workaround. The existing tab test follows unchanged.
   require(ui.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK),
    "could not return from the Telegram probe");
   require(await(()->LiveVoiceActivity.chatVisible()&&own.equals(foreground())),
    "NAMA chat not visible before fresh foreground launch");
   receiveLaunch("qa-voice-facebook","افتح فيسبوك.","Facebook");
   require(await(()->FACEBOOK.equals(foreground())),"isolated generic navigation probe did not open, receipt="+receipt("qa-voice-facebook"));
   require(await(()->"app_foreground_verified".equals(receipt("qa-voice-facebook"))),"generic probe launch not verified");
   completeTurn();
   testTab(FACEBOOK,"home","notifications","روح على تبويب الإشعارات.","open","الإشعارات","qa-generic-tab");
   return 4; // Original four launch cases; tab cases are reported separately.
  }finally{
   onUi(()->{LiveControlPreferences.setEnabled(chat,enabled);LiveVoiceService.newConversation();chat.finish();});
  }
 }

 /** am instrument may force-stop the target and revoke its earlier service
  * registration. Establish the fixture after instrumentation and UiAutomation
  * are active, and after Android starts the target Activity. This is only
  * for the disposable debug emulator; never modify a real device's settings. */
 private void ensureEmulatorScreenLab()throws Exception{
  require((device.getTargetContext().getApplicationInfo().flags&ApplicationInfo.FLAG_DEBUGGABLE)!=0,
   "launch regression requires a debug APK");
  require("1".equals(shell("getprop ro.kernel.qemu"))||"1".equals(shell("getprop ro.boot.qemu")),
   "launch regression may configure only an emulator");
  String component=device.getTargetContext().getPackageName()+"/.ScreenLabService";
  String full=device.getTargetContext().getPackageName()+"/"+ScreenLabService.class.getName();
  String before=shell("settings get secure enabled_accessibility_services");
  require(before.isEmpty()||"null".equals(before)||component.equals(before)||full.equals(before),
   "refusing to change unrelated accessibility services");
  if(screenLabConnected())return;
  // Force a fresh settings transition only before any action under test.
  // Do not fake service state, inject an AccessibilityService instance or
  // relax foreground verification. The actual framework must connect it.
  shell("settings delete secure enabled_accessibility_services");
  shell("settings put secure enabled_accessibility_services "+component);
  shell("settings put secure accessibility_enabled 1");
  require(await(this::screenLabConnected),
   "emulator Screen Lab service did not bind after instrumentation; enabled="+
    shell("settings get secure enabled_accessibility_services")+
    ", accessibility_enabled="+shell("settings get secure accessibility_enabled"));
 }
 private boolean screenLabConnected(){
  AtomicBoolean connected=new AtomicBoolean();
  device.runOnMainSync(()->connected.set(ScreenLabService.active!=null));
  return connected.get();
 }
 private String shell(String command)throws Exception{
  ParcelFileDescriptor fd=ui.executeShellCommand(command);
  try(ParcelFileDescriptor.AutoCloseInputStream input=new ParcelFileDescriptor.AutoCloseInputStream(fd);
      ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
   byte[] chunk=new byte[4096];int n;
   while((n=input.read(chunk))!=-1)bytes.write(chunk,0,n);
   return new String(bytes.toByteArray(),StandardCharsets.UTF_8).trim();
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

 /** Full service path: completed input -> local router -> real accessibility
  * action -> independently visible page/click count -> verified receipt.
  * A subsequent provider proposal, and a stale proposal after turnComplete,
  * must not repeat the physical click. No actual vendor app or Gemini call. */
 private void testTab(String pkg,String initial,String destination,String utterance,String op,String value,String id)throws Exception{
  require(await(()->tabState(pkg,initial,0)),"initial tab fixture not visible: "+id);
  JSONObject transcript=new JSONObject().put("serverContent",new JSONObject()
    .put("inputTranscription",new JSONObject().put("text",utterance).put("finished",true)));
  onUi(()->receive.invoke(service,epoch,transport,transcript.toString()));
  require(await(()->tabState(pkg,destination,1)&&
    "v4_fast_navigation".equals(receipts.latestExecutionContext().action)&&
    "navigation_verified".equals(receipts.latestExecutionContext().evidence)),
    "real service did not verify one tab transition: "+id+", receipts="+receipts.summarize());
  navigationProposal(id+"-duplicate",op,value);
  require(await(()->"local_command_no_spoken_reply".equals(receipt(id+"-duplicate"))||
                   "execution_goal_busy".equals(receipt(id+"-duplicate"))),
    "provider duplicate not fenced: "+receipt(id+"-duplicate"));
  require(tabState(pkg,destination,1),"provider duplicate changed tab or click count");
  completeTurn();
  navigationProposal(id+"-stale",op,value);
  require(await(()->"explicit_command_required".equals(receipt(id+"-stale"))),
    "stale proposal not rejected: "+receipt(id+"-stale"));
  require(tabState(pkg,destination,1),"stale proposal changed tab or click count");
  tabCases++;
 }
 private void completeTurn(){
  onUi(()->receive.invoke(service,epoch,transport,"{\"serverContent\":{\"turnComplete\":true}}"));
 }
 private void navigationProposal(String id,String op,String value)throws Exception{
  JSONObject call=new JSONObject().put("id",id).put("name","live_navigate").put("args",
    new JSONObject().put("operation",op).put("value",value));
  JSONObject event=new JSONObject().put("toolCall",new JSONObject().put("functionCalls",new JSONArray().put(call)));
  onUi(()->receive.invoke(service,epoch,transport,event.toString()));
 }
 private boolean tabState(String pkg,String page,int clicks){
  AccessibilityNodeInfo root=ui.getRootInActiveWindow();
  if(root==null)return false;
  try{return pkg.equals(String.valueOf(root.getPackageName()))&&visibleText(root,"QA page: "+page)&&
    visibleText(root,"QA tab clicks: "+clicks);}
  finally{root.recycle();}
 }
 private static boolean visibleText(AccessibilityNodeInfo root,String expected){
  java.util.List<AccessibilityNodeInfo> nodes=root.findAccessibilityNodeInfosByText(expected);
  if(nodes==null)return false;
  boolean found=false;
  for(AccessibilityNodeInfo node:nodes){
   try{if(node.isVisibleToUser()&&expected.contentEquals(String.valueOf(node.getText())))found=true;}
   finally{node.recycle();}
  }
  return found;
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
