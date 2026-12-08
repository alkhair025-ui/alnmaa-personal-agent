package com.alnmaa.agent;
import java.util.*;
public final class V4IndexedActionTest {
 private static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 private static V4ScreenIndex.Element e(int path,String label,int flags){
  return new V4ScreenIndex.Element(new int[]{path},4,label,"id/"+path,"View",10,20,110,120,flags);
 }
 private static V4ScreenIndex.Snapshot s(String pkg,long gen,long at,boolean complete,V4ScreenIndex.Element... elements){
  return new V4ScreenIndex.Snapshot(pkg,4,gen,at,complete,Arrays.asList(elements));
 }
 public static void main(String[] args){
  V4ScreenIndex.Element click=e(0,"Search",V4ScreenIndex.CLICK),scroll=e(1,"Scroll container",V4ScreenIndex.SCROLL_FORWARD|V4ScreenIndex.SCROLL_BACKWARD);
  V4ScreenIndex.Snapshot before=s("test.app",7,100,true,click,scroll),fresh=s("test.app",7,200,true,click,scroll);
  check(V4IndexedAction.resolve(before,fresh,1,V4ScreenIndex.CLICK,210)==click,"click");
  check(V4IndexedAction.resolve(before,fresh,2,V4ScreenIndex.SCROLL_FORWARD,210)==scroll,"forward");
  check(V4IndexedAction.resolve(before,fresh,2,V4ScreenIndex.SCROLL_BACKWARD,210)==scroll,"backward");
  check(V4IndexedAction.resolve(before,fresh,2,V4ScreenIndex.CLICK,210)==null,"never click scroll-only control");
  check(V4IndexedAction.resolve(before,fresh,1,V4ScreenIndex.SCROLL_FORWARD,210)==null,"never scroll click-only control");
  check(V4IndexedAction.resolve(before,fresh,2,V4ScreenIndex.ALL_ACTIONS,210)==null,"compound bitmask is not an action");
  check(V4IndexedAction.resolve(before,fresh,2,99,210)==null,"unknown action");
  V4ScreenIndex.Snapshot changed=s("test.app",7,200,true,click,e(1,"Scroll container",V4ScreenIndex.SCROLL_BACKWARD));
  check(V4IndexedAction.resolve(before,changed,2,V4ScreenIndex.SCROLL_FORWARD,210)==null,"scroll capability changed");
  check(V4IndexedAction.observe(before,fresh,210)==V4IndexedAction.Observation.INDEX_UNCHANGED,"same scene only");
  check(V4IndexedAction.observe(before,changed,210)==V4IndexedAction.Observation.INDEX_CHANGED,"capability changed");
  check(V4IndexedAction.observe(before,s("test.app",7,200,false,click),210)==V4IndexedAction.Observation.UNAVAILABLE,"incomplete");
  check(V4IndexedAction.observe(before,s("other.app",7,200,true,click,scroll),210)==V4IndexedAction.Observation.UNAVAILABLE,"package switch");
  check(V4IndexedAction.observe(before,s("test.app",8,200,true,click,scroll),210)==V4IndexedAction.Observation.UNAVAILABLE,"generation switch");
  check(V4IndexedAction.observe(before,fresh,30101)==V4IndexedAction.Observation.UNAVAILABLE,"expired");
  check(!s("test.app",7,100,true,e(0,"bad",0)).complete,"no capability");
  V4ScreenIndex.Snapshot local=new V4WindowFrame(0,0,400,400,4,0).local(before);
  check(local!=null&&local.element(2).actions==scroll.actions,"coordinate map preserves capabilities");
  System.out.println("V4IndexedActionTest passed");
 }
}
