package com.alnmaa.agent;

public final class LiveNavigationPolicyTest {
 private static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
 public static void main(String[] args){
  for(String label:new String[]{"menu","search","navigate up","more options","القائمه","بحث","رجوع"})
   check(LiveNavigationPolicy.knownNavigation(label),"known navigation: "+label);
  for(String label:new String[]{"send","delete","pay","buy","allow","confirm","install","search and send","ارسال","حذف","شراء","سماح","123","",null})
   check(!LiveNavigationPolicy.knownNavigation(label),"unknown or sensitive control rejected: "+label);
  check(LiveNavigationPolicy.scrollDirection("up"),"up supported");
  check(LiveNavigationPolicy.scrollDirection("down"),"down supported");
  for(String d:new String[]{"left","right","any","DOWN","",null})
   check(!LiveNavigationPolicy.scrollDirection(d),"unsupported direction rejected");
  System.out.println("LiveNavigationPolicy tests passed");
 }
}
