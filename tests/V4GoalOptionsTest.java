package com.alnmaa.agent;
import java.util.*;
public final class V4GoalOptionsTest {
 static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 static final String ID="12345678-1234-1234-1234-123456789abc";
 static V4ScreenIndex.Element item(String label,int p,int action){
  return new V4ScreenIndex.Element(new int[]{p},7,label,"local/resource","Button",0,p*20,100,p*20+20,action);
 }
 static V4ScreenIndex.Snapshot screen(V4ScreenIndex.Element... e){return new V4ScreenIndex.Snapshot("example.app",7,1,100,true,List.of(e));}
 public static void main(String[] args){
  int c=V4ScreenIndex.CLICK,s=V4ScreenIndex.SCROLL_FORWARD;
  V4GoalOptions.Offer o=V4GoalOptions.from(ID,screen(item(V4GoalOptions.MENU,1,c),item(V4GoalOptions.DOWN,2,s)));
  check(o!=null&&o.size()==2&&o.direct()==null,"two alternatives need planner");
  check(o.select(ID,1).action==c&&o.select(ID,2).action==s,"exact permitted choices");
  check(o.select("stale",1)==null&&o.select(ID,0)==null&&o.select(ID,3)==null,"reject stale or invented choices");
  check(o.legacyFallback().number==2,"legacy fallback only verified scroll");
  o=V4GoalOptions.from(ID,screen(item(V4GoalOptions.TARGET,1,c)));
  check(o!=null&&o.direct().number==1,"literal target local fast path");
  check(V4GoalOptions.from(ID,screen(item("Private contact",1,c)))==null,"no arbitrary labels on wire");
  check(V4GoalOptions.from(ID,screen(item(V4GoalOptions.MENU,1,c),item(V4GoalOptions.MENU,2,c)))==null,"duplicate kind");
  check(V4GoalOptions.from(ID,screen(item(V4GoalOptions.DOWN,1,c)))==null,"wrong capability");
  check(V4GoalOptions.from(ID,screen(item(V4GoalOptions.TARGET,1,V4ScreenIndex.APPEND_TEXT)))==null,"no writing");
  System.out.println("V4GoalOptionsTest passed");
 }
}
