package com.alnmaa.agent;

public final class V4FastNavigationTest {
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 static V4RequestInput typed(String s){return V4RequestInput.capture(s,"",false,true,false,false,false);}
 static V4FastNavigation parse(String s){return V4FastNavigation.parse(typed(s),true,true);}
 static void expect(String raw,String operation,String value){
  V4FastNavigation a=parse(raw);
  check(a!=null&&operation.equals(a.operation)&&value.equals(a.value),"navigation: "+raw);
  V4FastNavigation b=V4FastNavigation.parse(V4RequestInput.capture("",raw,false,true,false,true,true),true,true);
  check(b!=null&&operation.equals(b.operation)&&value.equals(b.value),"same voice route: "+raw);
 }
 public static void main(String[] args){
  expect("روح للتحديثات","tab","updates");
  expect("يا نما، لو سمحت روح للمكالمات","tab","calls");
  expect("ارجع للمحادثات","tab","chats");
  expect("افتح أدوات الأعمال","tab","tools");
  expect("اطلع من المحادثة","back","");
  expect("ارجع لورا","back","");
  expect("go back","back","");
  expect("اطلع من التطبيق","home","");
  expect("طيب، اطلع من التطبيق.","home","");
  expect("أهلاً. ارجع لورا.","back","");
  check(parse("طيب، اطلع من التطبيق؟")==null,"question not navigation");
  check(parse("أهلاً. اطلع من التطبيق. افتح تلغرام.")==null,"combined speech not navigation");
  expect("مرر لتحت","scroll","down");
  expect("scroll up","scroll","up");
  for(String raw:new String[]{"المكالمات","تحديثات","اطلع","كيف اروح للمكالمات","روح للمكالمات؟","لا تروح للمكالمات","روح للمكالمات وبعدين ابعت رسالة","افتح واتساب","اضغط زر الارسال","احذف رسالة","اكتب مرحبا","ارجع، وبعدين افتح التطبيق","انزل لتحت وبعدين لفوق","هل تعرف التحديثات","مرحبا"})
   check(parse(raw)==null,"leave non-simple request to planner: "+raw);
  V4FastNavigation tab=parse("روح للمكالمات");
  check(tab.eligible("com.whatsapp")&&tab.eligible("com.whatsapp.w4b")&&!tab.eligible("example.app"),"account bound tab");
  check(!parse("افتح أدوات الأعمال").eligible("com.whatsapp"),"no cross-account tools");
  check(parse("مرر لتحت").eligible("example.app")&&!parse("مرر لتحت").eligible(""),"general scroll needs foreground");
  check(V4FastNavigation.parse(typed("مرر لتحت"),true,false)==null,"no text-only navigation grant");
  check(V4FastNavigation.parse(typed("مرر لتحت"),false,true)==null,"no partial input");
  check(V4FastNavigation.parse(V4RequestInput.capture("ارجع","ارجع",false,true,false,true,true),true,true)==null,"mixed source refused");
  check(V4FastNavigation.parse(V4RequestInput.capture("","ارجع",false,true,true,true,true),true,true)==null,"truncated voice refused");
  check(V4FastNavigation.parse(V4RequestInput.capture("","ارجع",false,true,false,true,false),true,true)==null,"voice action quarantine respected");
  System.out.println("V4FastNavigationTest passed");
 }
}
