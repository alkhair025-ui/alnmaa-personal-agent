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
 private long generation;
 private int window=-1;
 private String originalResource,originalClass;
 interface Scope { boolean active(); }
 V4NavigationPilot(String turn,String pkg,int action,Scope scope,long now){
  this.pkg=pkg;this.action=action;label=action==V4ScreenIndex.CLICK?CONTROL:SCROLL;
  loop=new V4PlanningLoop(new V4PlanningLoop.LocalGate(){
   public boolean active(String t,String p){return turn.equals(t)&&pkg.equals(p)&&scope.active();}
   public boolean permits(String t,String p,V4ScreenIndex.Element e,int a){return a==action&&supported(a)&&label.equals(e.label)&&e.actions==a;}
   public boolean goalVerified(String t,String p){return false;}
  });
  // Click proposals may re-read after proven non-dispatch, within the existing
  // two-replan bound. At most one action can be authorized; scroll stays single-step.
  if(supported(action))loop.begin(turn,pkg,true,action,action==V4ScreenIndex.CLICK?1+V4PlanningLoop.MAX_REPLANS:1,now);
 }
 static boolean supported(int a){return a==V4ScreenIndex.CLICK||a==V4ScreenIndex.SCROLL_FORWARD||a==V4ScreenIndex.SCROLL_BACKWARD;}
 private V4ScreenIndex.Snapshot snapshot(V4ScreenIndex.Element e,long now){
  return e==null?null:new V4ScreenIndex.Snapshot(pkg,e.window,generation,now,true,Collections.singletonList(e));
 }
 boolean offer(V4ScreenIndex.Element e,long now){
  if(loop.state()!=V4PlanningLoop.State.NEED_SCREEN||e==null)return false;
  if(window>=0&&(window!=e.window||!Objects.equals(originalResource,e.resource)||
     !Objects.equals(originalClass,e.cls)))return false;
  generation++;
  V4PlanningLoop.Offer offer=loop.screen(snapshot(e,now),now);
  ticket=offer==null?null:loop.propose(offer,1,action,now);
  if(ticket!=null&&window<0){window=e.window;originalResource=e.resource;originalClass=e.cls;}
  return ticket!=null;
 }
 boolean dispatch(V4ScreenIndex.Element e,long now){return ticket!=null&&loop.mayDispatch(ticket,snapshot(e,now),now);}
 /** Call only after an adapter proves the click never reached its final gate.
  * The loop independently refuses a replan after an authorized dispatch. */
 boolean retryFreshClick(long now){
  if(action!=V4ScreenIndex.CLICK||ticket==null)return false;
  boolean recorded=loop.receipt(ticket,V4PlanningLoop.Outcome.NOT_DISPATCHED_STALE,now);
  if(recorded)ticket=null;
  return recorded&&loop.state()==V4PlanningLoop.State.NEED_SCREEN;
 }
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
