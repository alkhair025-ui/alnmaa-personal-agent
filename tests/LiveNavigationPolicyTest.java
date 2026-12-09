package com.alnmaa.agent;

public final class LiveNavigationPolicyTest {
 private static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
 public static void main(String[] args){
  for(String label:new String[]{"menu","search","navigate up","more options","القائمه","بحث","رجوع"})
   check(LiveNavigationPolicy.knownNavigation(label),"known navigation: "+label);
  for(String label:new String[]{"send","delete","pay","buy","allow","confirm","install","search and send","ارسال","حذف","شراء","سماح","123","",null})
   check(!LiveNavigationPolicy.knownNavigation(label),"unknown or sensitive control rejected: "+label);
  for(String s:new String[]{"back","go back","navigate up","رجوع","الرجوع","ارجع","اطلع من المحادثه"})
   check(LiveNavigationPolicy.backLabel(s),"explicit back: "+s);
  for(String s:new String[]{"send","delete","back and send","ارجع وابعث","",null})
   check(!LiveNavigationPolicy.backLabel(s),"non-back rejected: "+s);
  for(String s:new String[]{"saved messages","الرسايل المحفوظه","رسايل محفوظه","المحفوظات"})
   check(LiveNavigationPolicy.savedMessagesLabel(s),"saved chat alias: "+s);
  for(String s:new String[]{"message","send","رساله","",null})
   check(!LiveNavigationPolicy.savedMessagesLabel(s),"unrelated saved chat alias rejected: "+s);
  check(LiveNavigationPolicy.scrollDirection("up"),"up supported");
  check(LiveNavigationPolicy.scrollDirection("down"),"down supported");
  for(String d:new String[]{"left","right","any","DOWN","",null})
   check(!LiveNavigationPolicy.scrollDirection(d),"unsupported direction rejected");
  check(LiveNavigationPolicy.knownNavigation("navigation drawer"),"navigation drawer");
  check(LiveNavigationPolicy.knownNavigation("open side menu"),"open side menu");
  check(LiveNavigationPolicy.knownNavigation("القائمه الجانبيه"),"Arabic side menu");
  check(!LiveNavigationPolicy.knownNavigation("delete"),"sensitive action rejected");
  System.out.println("LiveNavigationPolicy tests passed");
 }
}
