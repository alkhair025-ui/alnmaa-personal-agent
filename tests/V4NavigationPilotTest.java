package com.alnmaa.agent;
public final class V4NavigationPilotTest {
 private static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 private static V4ScreenIndex.Element node(String label,int action,int window,int path,int y){
  return new V4ScreenIndex.Element(new int[]{path},window,label,"id/node","View",10,y,100,y+80,action);
 }
 public static void main(String[] args){
  int click=V4ScreenIndex.CLICK,down=V4ScreenIndex.SCROLL_FORWARD,up=V4ScreenIndex.SCROLL_BACKWARD;
  String c=V4NavigationPilot.CONTROL,s=V4NavigationPilot.SCROLL;
  V4NavigationPilot a=new V4NavigationPilot("click","example.app",click,()->true,100);
  check(a.offer(node(c,click,5,1,100),110),"offer a generic control");
  check(!a.dispatch(node(c,click,6,1,100),111),"window");
  check(!a.dispatch(node(c,click,5,2,100),112),"path");
  check(!a.dispatch(node(c,click,5,1,101),113),"bounds");
  check(a.dispatch(node(c,click,5,1,100),114),"fresh exact click");
  check(!a.dispatch(node(c,click,5,1,100),115),"no duplicate");
  check(V4NavigationPilot.CHANGED.equals(a.finish("layout_changed",120)),"changed is not verified");
  check(!a.dispatch(node(c,click,5,1,100),121),"no retry after unknown");
  check(!a.retryFreshClick(122),"unknown result cannot replan");
  V4NavigationPilot moved=new V4NavigationPilot("moved","example.app",click,()->true,100);
  check(moved.offer(node(c,click,5,1,100),110),"offer original row");
  check(!moved.dispatch(node(c,click,5,2,80),111),"moved row cannot use original ticket");
  check(moved.retryFreshClick(112),"known non-dispatch permits new offer");
  check(!moved.dispatch(node(c,click,5,1,100),113),"retired ticket unavailable");
  check(!moved.offer(node(c,click,6,2,80),114),"replan cannot cross window");
  check(!moved.offer(new V4ScreenIndex.Element(new int[]{2},5,c,"id/other","View",10,80,100,160,click),114),"same label with different resource must not replace row");
  check(!moved.offer(new V4ScreenIndex.Element(new int[]{2},5,c,"id/node","Button",10,80,100,160,click),114),"same label with different role must not replace row");
  check(moved.offer(node(c,click,5,2,80),115),"fresh exact row in same window");
  check(!moved.dispatch(node(c,click,5,1,100),116),"old geometry cannot authorize new ticket");
  check(moved.dispatch(node(c,click,5,2,80),117),"new exact geometry dispatches");
  check(!moved.retryFreshClick(118),"consumed dispatch cannot be reissued");
  check(!moved.offer(node(c,click,5,2,80),119),"no post-dispatch offer");
  V4NavigationPilot capped=new V4NavigationPilot("capped","example.app",click,()->true,100);
  for(int i=0;i<3;i++){
   check(capped.offer(node(c,click,5,i,100),110+i*10),"bounded fresh offer");
   check(!capped.dispatch(node(c,click,5,i,101),111+i*10),"reject changing row");
   check(capped.retryFreshClick(112+i*10)==(i<2),"at most two proven non-dispatch replans");
  }
  check(!capped.offer(node(c,click,5,1,100),145),"replan cap stops");
  V4NavigationPilot b=new V4NavigationPilot("scroll","another.app",down,()->true,100);
  check(b.offer(node(s,down,5,1,100),110),"app-independent scroll");
  check(!b.dispatch(node(s,up,5,1,100),111),"direction changed");
  check(!b.retryFreshClick(112),"scroll does not gain click retry authority");
  check(!b.dispatch(node(c,click,5,1,100),112),"wrong capability");
  check(b.dispatch(node(s,down,5,1,100),113),"directional scroll");
  check(V4NavigationPilot.UNCHANGED.equals(b.finish("same_layout",120)),"unchanged is not verified");
  check(V4NavigationPilot.UNAVAILABLE.equals(V4NavigationPilot.observationCode("foreground_app_changed")),"cross-app evidence not accepted");
  check(V4NavigationPilot.UNAVAILABLE.equals(V4NavigationPilot.observationCode("layout_inconclusive")),"incomplete evidence");
  final boolean[] active={true};
  V4NavigationPilot d=new V4NavigationPilot("revoke","example.app",click,()->active[0],100);
  check(d.offer(node(c,click,5,1,100),110),"active");
  active[0]=false;check(!d.dispatch(node(c,click,5,1,100),111),"revoked");
  check(!V4NavigationPilot.supported(V4ScreenIndex.APPEND_TEXT),"not an editor");
  check(!V4NavigationPilot.supported(7),"no compound bitmask");
  check(V4NavigationPilot.terminal(V4NavigationPilot.PENDING),"no model retry pending");
  System.out.println("V4NavigationPilotTest passed");
 }
}
