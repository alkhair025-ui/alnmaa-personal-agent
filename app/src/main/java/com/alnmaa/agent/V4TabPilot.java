package com.alnmaa.agent;

import java.util.*;

/** Narrow V4 adapter for a single already-authorized WhatsApp tab goal.
 * Its observation contains only the uniquely resolved specialized tab control,
 * not a general screen inventory. The Android host must prove uniqueness and
 * re-resolve the path and target before dispatch. No generic click exposure. */
final class V4TabPilot {
 private final String turn,pkg,tab;
 private final V4PlanningLoop loop;
 private boolean goal;
 private V4PlanningLoop.Ticket ticket;
 private long generation;
 interface Scope { boolean active(); }
 V4TabPilot(String turn,String pkg,String tab,Scope scope,long now){
  this(turn,pkg,tab,false,scope,now);
 }
 V4TabPilot(String turn,String pkg,String tab,boolean named,Scope scope,long now){
  this.turn=turn;this.pkg=pkg;this.tab=tab;
  boolean supported=named?!tab.isEmpty():supported(pkg,tab);
  loop=new V4PlanningLoop(new V4PlanningLoop.LocalGate(){
   public boolean active(String t,String p){return turn.equals(t)&&pkg.equals(p)&&scope.active();}
   public boolean permits(String t,String p,V4ScreenIndex.Element e,int action){
    return supported&&action==V4ScreenIndex.CLICK&&tab.equals(e.label)&&e.actions==V4ScreenIndex.CLICK;
   }
   public boolean goalVerified(String t,String p){return goal;}
  });
  if(supported)loop.begin(turn,pkg,true,V4ScreenIndex.CLICK,3,now);
 }
 static boolean supported(String pkg,String tab){
  boolean business="com.whatsapp.w4b".equals(pkg);
  return (business||"com.whatsapp".equals(pkg))&&("chats".equals(tab)||"updates".equals(tab)||"calls".equals(tab)||(business&&"tools".equals(tab)));
 }
 private V4ScreenIndex.Snapshot snapshot(V4ScreenIndex.Element element,long now){
  return element==null?null:new V4ScreenIndex.Snapshot(pkg,element.window,generation,now,true,Collections.singletonList(element));
 }
 boolean offer(V4ScreenIndex.Element element,long now){
  generation++;
  V4PlanningLoop.Offer offer=loop.screen(snapshot(element,now),now);
  ticket=offer==null?null:loop.propose(offer,1,V4ScreenIndex.CLICK,now);
  return ticket!=null;
 }
 boolean dispatch(V4ScreenIndex.Element fresh,long now){return ticket!=null&&loop.mayDispatch(ticket,snapshot(fresh,now),now);}
 boolean refresh(long now){
  return loop.receipt(ticket,V4PlanningLoop.Outcome.NOT_DISPATCHED_STALE,now)&&loop.state()==V4PlanningLoop.State.NEED_SCREEN;
 }
 boolean finish(boolean verified,long now){
  goal=verified;
  if(!loop.receipt(ticket,verified?V4PlanningLoop.Outcome.VERIFIED_STEP:V4PlanningLoop.Outcome.UNKNOWN,now))return false;
  return verified&&loop.checkGoal(now)&&loop.state()==V4PlanningLoop.State.COMPLETED;
 }
 void cancel(){loop.cancel();ticket=null;}
}
