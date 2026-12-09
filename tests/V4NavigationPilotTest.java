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
  V4NavigationPilot b=new V4NavigationPilot("scroll","another.app",down,()->true,100);
  check(b.offer(node(s,down,5,1,100),110),"app-independent scroll");
  check(!b.dispatch(node(s,up,5,1,100),111),"direction changed");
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
  check(V4NavigationPilot.scrollCapability("android.widget.ScrollView",false,true)==V4NavigationPilot.ScrollCapability.VERTICAL_SEQUENTIAL,"platform vertical scroll");
  check(V4NavigationPilot.scrollCapability("android.widget.ListView",false,true)==V4NavigationPilot.ScrollCapability.VERTICAL_SEQUENTIAL,"vertical list fallback");
  check(V4NavigationPilot.scrollCapability("android.widget.ExpandableListView",false,true)==V4NavigationPilot.ScrollCapability.VERTICAL_SEQUENTIAL,"vertical expandable list");
  check(V4NavigationPilot.scrollCapability("androidx.core.widget.NestedScrollView",false,true)==V4NavigationPilot.ScrollCapability.VERTICAL_SEQUENTIAL,"nested vertical scroll");
  check(V4NavigationPilot.scrollCapability("android.widget.HorizontalScrollView",false,true)==V4NavigationPilot.ScrollCapability.NONE,"no horizontal forward substitution");
  check(V4NavigationPilot.scrollCapability("androidx.recyclerview.widget.RecyclerView",false,true)==V4NavigationPilot.ScrollCapability.NONE,"unknown orientation remains unavailable");
  check(V4NavigationPilot.scrollCapability("example.CustomView",true,false)==V4NavigationPilot.ScrollCapability.DIRECTIONAL,"explicit directional capability");
  check(V4NavigationPilot.scrollCapability("android.widget.ListView",false,false)==V4NavigationPilot.ScrollCapability.NONE,"no advertised action");
  System.out.println("V4NavigationPilotTest passed");
 }
}
