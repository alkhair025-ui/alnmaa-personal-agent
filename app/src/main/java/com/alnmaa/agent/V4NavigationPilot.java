package com.alnmaa.agent;
import java.util.*;

/** Shared local ticket for an already-authorized, unique visible control.
 * A structural change is not independent evidence of the intended goal. */
final class V4NavigationPilot {
 static final String CONTROL="Navigation control",SCROLL="Scroll container";
 static final String PENDING="v4_navigation_requested_not_verified";
 static final String CHANGED="v4_navigation_layout_changed_not_verified";
 static final String UNCHANGED="v4_navigation_layout_unchanged_not_verified";
 static final String UNAVAILABLE="v4_navigation_observation_unavailable";
 private final String pkg,label;
 private final int action;
 private final V4PlanningLoop loop;
 private V4PlanningLoop.Ticket ticket;
 interface Scope { boolean active(); }
 V4NavigationPilot(String turn,String pkg,int action,Scope scope,long now){
  this.pkg=pkg;this.action=action;label=action==V4ScreenIndex.CLICK?CONTROL:SCROLL;
  loop=new V4PlanningLoop(new V4PlanningLoop.LocalGate(){
   public boolean active(String t,String p){return turn.equals(t)&&pkg.equals(p)&&scope.active();}
   public boolean permits(String t,String p,V4ScreenIndex.Element e,int a){return a==action&&supported(a)&&label.equals(e.label)&&e.actions==a;}
   public boolean goalVerified(String t,String p){return false;}
  });
  if(supported(action))loop.begin(turn,pkg,true,action,1,now);
 }
 /** Android explicitly advertises a vertical action, or a known vertical
  * platform widget advertises its sequential equivalent. Do not infer
  * orientation from bounds or a RecyclerView's generic forward action. */
 enum ScrollCapability { DIRECTIONAL, VERTICAL_SEQUENTIAL, NONE }
 static ScrollCapability scrollCapability(String cls,boolean directional,boolean sequential){
  if(directional)return ScrollCapability.DIRECTIONAL;
  if(!sequential||cls==null)return ScrollCapability.NONE;
  return Arrays.asList("android.widget.ScrollView","android.widget.ListView","android.widget.ExpandableListView","androidx.core.widget.NestedScrollView").contains(cls)
    ?ScrollCapability.VERTICAL_SEQUENTIAL:ScrollCapability.NONE;
 }
 static boolean supported(int a){return a==V4ScreenIndex.CLICK||a==V4ScreenIndex.SCROLL_FORWARD||a==V4ScreenIndex.SCROLL_BACKWARD;}
 private V4ScreenIndex.Snapshot snapshot(V4ScreenIndex.Element e,long now){
  return e==null?null:new V4ScreenIndex.Snapshot(pkg,e.window,1,now,true,Collections.singletonList(e));
 }
 boolean offer(V4ScreenIndex.Element e,long now){
  V4PlanningLoop.Offer offer=loop.screen(snapshot(e,now),now);
  ticket=offer==null?null:loop.propose(offer,1,action,now);
  return ticket!=null;
 }
 boolean dispatch(V4ScreenIndex.Element e,long now){return ticket!=null&&loop.mayDispatch(ticket,snapshot(e,now),now);}
 static String observationCode(String layout){
  if("layout_changed".equals(layout)||"window_changed".equals(layout))return CHANGED;
  if("same_layout".equals(layout))return UNCHANGED;
  return UNAVAILABLE;
 }
 static boolean terminal(String result){return PENDING.equals(result)||CHANGED.equals(result)||UNCHANGED.equals(result)||UNAVAILABLE.equals(result);}
 String finish(String layout,long now){
  return loop.receipt(ticket,V4PlanningLoop.Outcome.UNKNOWN,now)?observationCode(layout):UNAVAILABLE;
 }
 void cancel(){loop.cancel();ticket=null;}
}
