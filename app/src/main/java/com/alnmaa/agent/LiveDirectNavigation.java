package com.alnmaa.agent;
import java.util.*;
import java.util.regex.*;
final class LiveDirectNavigation {
 static String norm(String raw){
  String n=LiveCommandIntent.norm(raw);
  StringBuilder b=new StringBuilder();
  for(char c:n.toCharArray()){int d=Character.digit(c,10);b.append(d>=0?(char)('0'+d):c);}
  return b.toString();
 }
 static String clean(String raw){return norm(raw).replaceFirst("^(?:(?:لو سمحت|ممكن|طيب|يلا|هلا|بدي ياك|بدي اياك) )+","").trim();}
 static String tab(String raw){
  String n=clean(raw).replaceFirst("^(?:افتح(?:لي)?|روح(?:لي)?|فوت(?:لي)?|ادخل(?:لي)?|انتقل|حول(?:ني)?|اضغط|اكبس|اختار|اختر|رجعني|وديني)(?: (?:على|علي|ع|ل|الى|الي|لعند|عند|تبويب|قسم))* ","").replaceFirst("^لل","ال").replaceFirst("^(?:ع|ل)(?=ال)","").replaceFirst("^(?:تبويب|قسم) ","").trim();
  if(Arrays.asList("التحديثات","تحديثات","الحالات","حالات","الحاله","ستاتوس","updates","status").contains(n))return "updates";
  if(Arrays.asList("المكالمات","مكالمات","الاتصالات","اتصالات","سجل المكالمات","calls","call log").contains(n))return "calls";
  if(Arrays.asList("الدردشات","دردشات","المحادثات","محادثات","قائمه المحادثات","قائمه الدردشات","الشاتات","chats","chat list").contains(n))return "chats";
  if(Arrays.asList("الادوات","ادوات","ادوات الاعمال","business tools","tools").contains(n))return "tools";
  return "";
 }
 static String[] labels(String tab){
  switch(tab){
   case "chats":return new String[]{"Chats","الدردشات","المحادثات"};
   case "updates":return new String[]{"Updates","Status","التحديثات","الحالات"};
   case "calls":return new String[]{"Calls","المكالمات"};
   case "tools":return new String[]{"Tools","Business tools","الأدوات","أدوات الأعمال"};
   default:return new String[0];
  }
 }
 static String[] ids(String tab){
  switch(tab){
   case "chats":return new String[]{"nav_chats","navigation_chats","chats_tab","tab_chats","chats"};
   case "updates":return new String[]{"nav_status","nav_updates","navigation_updates","updates_tab","tab_updates","status_tab"};
   case "calls":return new String[]{"nav_calls","navigation_calls","calls_tab","tab_calls"};
   case "tools":return new String[]{"nav_business_tools","nav_tools","navigation_tools","business_tools_tab","tools_tab"};
   default:return new String[0];
  }
 }
 static boolean tabLabel(String raw,String tab){for(String label:labels(tab))if(norm(label).equals(norm(raw)))return true;return false;}
 private static final Set<String> PHONE_HOME_COMMANDS=Set.of(
  "home screen","go to the home screen","exit app","exit the app","leave app","leave the app");
 private static final Pattern EXIT_APP_AR=Pattern.compile("^(?:(?:اطلع|اخرج) (?:من|برا)|سكر|اغلق) (?:التطبيق|البرنامج)$");
 private static final String PHONE_HOME_VERB="^(?:ارجع|روح|اطلع) ";
 private static final String PHONE_QUALIFIER=" (?:للهاتف|للموبايل|للجهاز)";
 private static final String MAIN=norm("الرئيسية");
 private static final Pattern PHONE_HOME_AR=Pattern.compile(PHONE_HOME_VERB
  +"(?:(?:علي |ع ?|ل )الشاشه|للشاشه) "+MAIN+"(?:"+PHONE_QUALIFIER+")?$");
 private static final Pattern PHONE_HOME_PAGE_AR=Pattern.compile(PHONE_HOME_VERB
  +"(?:(?:علي |ع ?|ل )الصفحه|للصفحه) "+MAIN+PHONE_QUALIFIER+"$");
 static boolean home(String raw){
  if(raw==null||raw.matches("(?s).*[؟?؛;،,\\p{Cntrl}].*"))return false;
  String command=clean(raw);
  return PHONE_HOME_COMMANDS.contains(command)||EXIT_APP_AR.matcher(command).matches()
   ||PHONE_HOME_AR.matcher(command).matches()||PHONE_HOME_PAGE_AR.matcher(command).matches();
 }
 static boolean back(String raw){return Arrays.asList("ارجع","رجوع","ارجع لورا","ارجع للخلف","رجعني لورا","اطلع","اطلع من المحادثه","اطلع برا المحادثه","اخرج من المحادثه","سكر المحادثه","ارجع من المحادثه","اطلع من الدردشه","اخرج من الدردشه","ارجع خطوه","go back","back").contains(clean(raw));}
 static boolean sendButton(String raw){return clean(raw).matches("^(?:اضغط(?:لي)?|اكبس(?:لي)?|انقر)(?: نص| بس)?(?: على| علي| ع)?(?: زر| ايقونه| ايكونه)? (?:الارسال|ارسال|ارسال الرساله|ابعث|ابعت)$")||Arrays.asList("press send","tap send","click send","press the send button").contains(clean(raw));}
 static String clickLabel(String raw){
  if(raw==null)return null;
  Matcher m=Pattern.compile("^(?:(?:لو سمحت|ممكن|طيب|يلا)\\s+)*(?:اضغط(?:لي)?|اكبس(?:لي)?|انقر|click|tap)\\s+(?:(?:على|علي|ع|زر|أيقونة|ايقونة|ايكونة)\\s+)*(.+)$",Pattern.CASE_INSENSITIVE|Pattern.DOTALL).matcher(raw.trim());
  if(!m.matches())return null;String value=m.group(1).trim();
  return value.isEmpty()||value.length()>120||norm(value).matches(".*(?:^| )(?:وبعدين|بعدين|وبعدها|ثم|and then)(?: |$).*")?null:value;
 }
 static String deleteText(String raw){
  if(raw==null)return null;
  Matcher m=Pattern.compile("^(?:(?:لو سمحت|ممكن|طيب|يلا)\\s+)*(?:احذف(?:لي)?|أحذف(?:لي)?|امسح(?:لي)?|delete)\\s+(?:الرسالة|الرساله|رسالة|رساله|message)(?:\\s+(?:اللي نصها|التي نصها|نصها|text))?\\s*[:：]?\\s+(.+)$",Pattern.CASE_INSENSITIVE|Pattern.DOTALL).matcher(raw.trim());
  if(!m.matches())return null;String val=m.group(1).trim();
  if(val.isEmpty()||val.length()>1000||Arrays.asList("الاخيره","الاولي","هذه","هاي","هذي","اللي فوق","المرسله","المكتوبه","كلها","للجميع","عند الكل","عندي","لي","لدي").contains(norm(val)))return null;
  return val;
 }
}
