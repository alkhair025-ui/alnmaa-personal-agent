package com.alnmaa.agent;
import com.alnmaa.agent.v3.V3TaskPlan;
import java.util.List;

public final class V4PlanBridgeTest {
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 static V3TaskPlan plan(String action,String value){return new V3TaskPlan(List.of(new V3TaskPlan.Step(action,value)));}
 static V4RequestInput typed(String text){return V4RequestInput.capture(text,"",false,true,false,false,false);}
 static V4RequestInput voice(String text){return V4RequestInput.capture("",text,false,true,false,true,true);}
 static void both(String raw,String action,String value,String pkg,V4PlanBridge.Route route){
  check(V4PlanBridge.choose(plan(action,value),typed(raw),pkg)==route,"typed "+action+" "+raw);
  check(V4PlanBridge.choose(plan(action,value),voice(raw),pkg)==route,"voice "+action+" "+raw);
 }
 public static void main(String[] args){
  final String tg="org.telegram.messenger",wa="com.whatsapp.w4b",fb="com.facebook.katana";
  final V4PlanBridge.Route none=V4PlanBridge.Route.NONE,back=V4PlanBridge.Route.BACK,saved=V4PlanBridge.Route.TELEGRAM_SAVED;
  both("افتح الرسائل المحفوظة.","open_chat","الرسائل المحفوظة",tg,saved);
  both("افتح الرسائل المحفوظة","open_chat","Saved Messages",tg,saved);
  both("open Saved Messages","open_chat","الرسائل المحفوظة",tg,saved);
  both("افتح رسائل محفوظة","open_chat","Saved Messages",tg,saved);
  both("open Saved Messages","open_chat","Saved Messages","org.telegram.messenger.web",saved);
  both("افتح الرسائل المحفوظة","open_chat","الرسائل المحفوظة",wa,none);
  both("افتح الرسائل المحفوظة","open_chat","الرسائل المحفوظة",fb,none);
  both("افتح محادثة مثال","open_chat","مثال",tg,none);
  both("لا تفتح الرسائل المحفوظة","open_chat","Saved Messages",tg,none);
  both("افتح الرسائل المحفوظة؟","open_chat","Saved Messages",tg,none);
  both("افتح الرسائل المحفوظة وبعدين اكتب مثال","open_chat","Saved Messages",tg,none);
  both("افتح محادثة مثال","open_chat","Saved Messages",tg,none);
  both("ارجع","back","",fb,back);
  both("اطلع من المحادثة","back","",tg,back);
  both("اطلع من المحادثة","back","",wa,none);
  both("ارجع؟","back","",fb,none);
  both("اطلع","back","",fb,none);
  both("اطلع من التطبيق","back","",fb,none);
  both("روح على المكالمات","tab","calls",fb,none);
  both("اكتب مثال","write","مثال",tg,none);
  both("ارسلها","send_current","",tg,none);
  check(V4PlanBridge.choose(new V3TaskPlan(List.of(new V3TaskPlan.Step("back",""),new V3TaskPlan.Step("open_app","Example"))),typed("ارجع"),fb)==none,"no partial compound execution");
  check(V4PlanBridge.choose(plan("back",""),V4RequestInput.capture("","ارجع",false,false,false,false,true),fb)==none,"no incomplete input");
  check(V4PlanBridge.choose(plan("back",""),V4RequestInput.capture("ارجع","ارجع",false,true,false,true,true),fb)==none,"no mixed input");
  check(V4PlanBridge.choose(plan("back",""),typed("ارجع"),"")==none,"no foreground");
  for(String s:new String[]{"روح على الصفحة الرئيسية","يا نما، افتح الصَّفحة الرَّئيسيّة","روح على الصفحة الرئيسية للفيسبوك","go to the home page","افتح الصفحة الرئيسية داخل التطبيق"})
   check(V4PlanBridge.pageNotPhoneHome(s),"in-app "+s);
  for(String s:new String[]{"اطلع من كروم، روح على الصفحة الرئيسية","روح على الشاشة الرئيسية للهاتف","ارجع للصفحة الرئيسية للهاتف","exit app","home screen"})
   check(!V4PlanBridge.pageNotPhoneHome(s),"device "+s);
  for(String s:new String[]{"تمام، طلعت من التطبيق. شو حابب تعمل هلأ؟","تم الخروج من التطبيق","انتقلت إلى الصفحة الرئيسية","خرجت من المحادثة","I left the app","I went back","تمام تم التنفيذ","فتحت التطبيق"})
   check(LiveFastCommand.completionClaim(s),"unverified completion "+s);
  for(String s:new String[]{"طلعت من البيت","كيف بدك أساعدك؟","شو رأيك بالتطبيق؟","ما طلعت من التطبيق","فيك ترجع للتطبيق","عذراً ما قدرت انتقل"})
   check(!LiveFastCommand.completionClaim(s),"ordinary dialogue "+s);
  System.out.println("V4PlanBridgeTest passed");
 }
}
