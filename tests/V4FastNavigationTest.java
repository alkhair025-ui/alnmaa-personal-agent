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
  expect("روح عالشاشة الرئيسية","home","");
  expect("ارجع للصفحة الرئيسية للهاتف","home","");
  expect("مرر لتحت","scroll","down");
  expect("scroll up","scroll","up");
  // Both input paths should retain the same direction for an explicit scroll.
  // Include one phrasing previously recognized only by each of the two paths.
  String[][] scrollCases = {
   {"مرر الشاشة لتحت", "down"},
   {"مرر الشاشة لفوق", "up"},
   {"اطلع شوي لفوق", "up"},
   {"مرر للأسفل شوي", "down"}
  };
  for (String[] example : scrollCases) {
   expect(example[0], "scroll", example[1]);
   V4FastNavigation.TypedScroll route = V4FastNavigation.typedScroll(typed(example[0]));
   check(route != null && route.app.isEmpty() && example[1].equals(route.direction),
     "explicit foreground scroll through typed path: " + example[0]);
  }
  for(String raw:new String[]{"المكالمات","تحديثات","اطلع","كيف اروح للمكالمات","روح للمكالمات؟","لا تروح للمكالمات","روح للمكالمات وبعدين ابعت رسالة","افتح واتساب","اضغط زر الارسال","احذف رسالة","اكتب مرحبا","ارجع، وبعدين افتح التطبيق","انزل لتحت وبعدين لفوق","هل تعرف التحديثات","مرحبا","روح على الصفحة الرئيسية","ارجع للرئيسية","اطلع من التطبيق؟","لا تطلع من التطبيق"})
   check(parse(raw)==null,"leave non-simple request to planner: "+raw);
  V4FastNavigation tab=parse("روح للمكالمات");
  check(tab.eligible("com.whatsapp")&&tab.eligible("com.whatsapp.w4b")&&!tab.eligible("example.app"),"account bound tab");
  check(!parse("افتح أدوات الأعمال").eligible("com.whatsapp"),"no cross-account tools");
  check(parse("مرر لتحت").eligible("example.app")&&!parse("مرر لتحت").eligible(""),"general scroll needs foreground");
  check(V4FastNavigation.parse(typed("مرر لتحت"),true,false)==null,"no text-only navigation grant");
  check(V4FastNavigation.parse(typed("مرر لتحت"),false,true)==null,"no partial input");
  for(String raw:new String[]{"روح على تبويب المواعيد","يا نما، افتح التبويب المواعيد"}){
   V4FastNavigation fromText=V4FastNavigation.namedTab(typed(raw),true,true);
   V4FastNavigation fromVoice=V4FastNavigation.namedTab(V4RequestInput.capture("",raw,false,true,false,true,true),true,true);
   check(fromText!=null&&"named_tab".equals(fromText.operation)&&"المواعيد".equals(fromText.value),"literal typed tab: "+raw);
   check(fromVoice!=null&&fromText.value.equals(fromVoice.value),"same voice tab: "+raw);
  }
  for(String raw:new String[]{"تبويب المواعيد","افتح تبويب المواعيد؟","لا تفتح تبويب المواعيد","افتح تبويب المواعيد وبعدين اكتب شي"})
   check(V4FastNavigation.namedTab(typed(raw),true,true)==null,"not a standalone tab request: "+raw);
  check(V4FastNavigation.namedTab(typed("افتح تبويب المواعيد"),false,true)==null,"no partial named tab");
  check(V4FastNavigation.parse(V4RequestInput.capture("ارجع","ارجع",false,true,false,true,true),true,true)==null,"mixed source refused");
  check(V4FastNavigation.parse(V4RequestInput.capture("","ارجع",false,true,true,true,true),true,true)==null,"truncated voice refused");
  check(V4FastNavigation.parse(V4RequestInput.capture("","ارجع",false,true,false,true,false),true,true)==null,"voice action quarantine respected");
  V4FastNavigation.TypedScroll local=V4FastNavigation.typedScroll(V4RequestInput.capture("افتح تلغرام ومرر لتحت","",true,true,false,false,false));
  check(local!=null&&local.app.equals("تلغرام")&&local.direction.equals("down"),"typed explicit app and one scroll");
  local=V4FastNavigation.typedScroll(V4RequestInput.capture("افتح واتساب للأعمال وبعدين مرر الشاشة لفوق","",true,true,false,false,false));
  check(local!=null&&local.app.equals("واتساب للاعمال")&&local.direction.equals("up"),"typed explicit variant and direction");
  local=V4FastNavigation.typedScroll(V4RequestInput.capture("مرر الشاشة لتحت","",true,true,false,false,false));
  check(local!=null&&local.app.isEmpty()&&local.direction.equals("down"),"foreground-only scroll");
  for(String raw:new String[]{"لا تمرر لتحت","هل تمرر لتحت؟","اكتب مرر لتحت","افتح تلغرام ومرر لتحت وبعدين ابعت رسالة","افتح تلغرام ومرر لتحت ومرر لفوق","افتح تلغرام ومرر لآخر المحادثات","افتح تلغرام","اضغط إرسال"})
   check(V4FastNavigation.typedScroll(V4RequestInput.capture(raw,"",true,true,false,false,false))==null,"no extra or ambiguous action: "+raw);
  check(V4FastNavigation.typedScroll(V4RequestInput.capture("","مرر لتحت",false,true,false,true,true))==null,"no typed scope from voice");
  check(V4FastNavigation.typedScroll(V4RequestInput.capture("مرر لتحت","مرر لتحت",false,true,false,true,true))==null,"no mixed input");
  check(V4FastNavigation.typedScroll(V4RequestInput.capture("مرر لتحت","",true,false,false,false,false))==null,"no unfinished typed input");
  System.out.println("V4FastNavigationTest passed");
 }
}
