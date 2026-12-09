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
  check(LiveNavigationPolicy.verticalScrollAction("android.widget.ListView",true,false,true,false,-1,-1)==2,"native list generic action");
  check(LiveNavigationPolicy.verticalScrollAction("androidx.recyclerview.widget.RecyclerView",true,false,true,false,100,1)==2,"vertical collection generic action");
  check(LiveNavigationPolicy.verticalScrollAction("custom.Widget",true,true,false,false,-1,-1)==1,"explicit vertical action");
  check(LiveNavigationPolicy.verticalScrollAction("android.widget.ScrollView",true,false,true,false,-1,-1)==2,"existing scroll view");
  check(LiveNavigationPolicy.verticalScrollAction("android.widget.HorizontalScrollView",true,false,true,false,100,1)==0,"horizontal class rejected");
  check(LiveNavigationPolicy.verticalScrollAction("androidx.recyclerview.widget.RecyclerView",true,false,true,true,100,1)==0,"horizontal action rejected");
  check(LiveNavigationPolicy.verticalScrollAction("androidx.recyclerview.widget.RecyclerView",true,false,true,false,1,100)==0,"horizontal collection rejected");
  check(LiveNavigationPolicy.verticalScrollAction("androidx.recyclerview.widget.RecyclerView",true,false,true,false,-1,-1)==0,"unknown orientation rejected");
  check(LiveNavigationPolicy.verticalScrollAction("android.widget.ListView",false,true,true,false,100,1)==0,"non-scrollable rejected");
  check(LiveNavigationPolicy.verticalScrollAction("android.widget.ListView",true,false,false,false,100,1)==0,"no matching action rejected");
  System.out.println("LiveNavigationPolicy tests passed");
 }
}
