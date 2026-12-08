package com.alnmaa.agent;

import java.util.*;

/** Single already-authorized WhatsApp chat-row navigation pilot.
 * The host must resolve one real visible conversation row using its existing
 * recipient gates. An index or a matching label alone is not authorization.
 * The row projection carries no message preview or dictated text. */
final class V4ChatPilot {
 static final String ROW="Chat row";
 static final String PENDING="v4_chat_click_requested_not_verified";
 private final String turn,pkg,title;
 private final V4PlanningLoop loop;
 private boolean goal;
 private V4PlanningLoop.Ticket ticket;
 interface Scope { boolean active(); }
 V4ChatPilot(String turn,String pkg,String title,Scope scope,long now){
  this.turn=turn;this.pkg=pkg;this.title=title;
  loop=new V4PlanningLoop(new V4PlanningLoop.LocalGate(){
   public boolean active(String t,String p){return turn.equals(t)&&pkg.equals(p)&&scope.active();}
   public boolean permits(String t,String p,V4ScreenIndex.Element e,int action){
    return supported(pkg,title)&&action==V4ScreenIndex.CLICK&&ROW.equals(e.label)&&e.actions==V4ScreenIndex.CLICK;
   }
   public boolean goalVerified(String t,String p){return goal;}
  });
  if(supported(pkg,title))loop.begin(turn,pkg,true,V4ScreenIndex.CLICK,1,now);
 }
 static boolean supported(String pkg,String title){
  return ("com.whatsapp".equals(pkg)||"com.whatsapp.w4b".equals(pkg))&&
   title!=null&&!V3ChatIdentity.key(title).isEmpty()&&title.length()<=120;
 }
 private V4ScreenIndex.Snapshot snapshot(String actual,V4ScreenIndex.Element e,long now){
  if(e==null||!V3ChatIdentity.exact(actual,title)||!ROW.equals(e.label))return null;
  return new V4ScreenIndex.Snapshot(pkg,e.window,1,now,true,Collections.singletonList(e));
 }
 boolean offer(String actual,V4ScreenIndex.Element element,long now){
  V4PlanningLoop.Offer offer=loop.screen(snapshot(actual,element,now),now);
  ticket=offer==null?null:loop.propose(offer,1,V4ScreenIndex.CLICK,now);
  return ticket!=null;
 }
 boolean dispatch(String actual,V4ScreenIndex.Element fresh,long now){
  return ticket!=null&&loop.mayDispatch(ticket,snapshot(actual,fresh,now),now);
 }
 /** Only a local, same-account header check may attest success. */
 boolean finish(boolean headerVerified,long now){
  goal=headerVerified;
  if(!loop.receipt(ticket,headerVerified?V4PlanningLoop.Outcome.VERIFIED_STEP:V4PlanningLoop.Outcome.UNKNOWN,now))return false;
  return headerVerified&&loop.checkGoal(now)&&loop.state()==V4PlanningLoop.State.COMPLETED;
 }
 void cancel(){loop.cancel();ticket=null;}
}
