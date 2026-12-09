package com.alnmaa.agent;
import java.util.*;

public final class V4PlanningLoopTest {
 private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 private static final class Gate implements V4PlanningLoop.LocalGate {
  boolean active=true,allow=true,goal;
  public boolean active(String t,String p){return active&&p.equals("example.app");}
  public boolean permits(String t,String p,V4ScreenIndex.Element e,int action){return allow&&!e.label.equals("Denied");}
  public boolean goalVerified(String t,String p){return goal;}
 }
 private static V4ScreenIndex.Element control(String label,int action){
  return new V4ScreenIndex.Element(new int[]{1},7,label,"id/control","Button",10,10,90,90,action,
   action==V4ScreenIndex.APPEND_TEXT?"a".repeat(64):"");
 }
 private static V4ScreenIndex.Snapshot screen(long gen,long at,String label,int action){
  return new V4ScreenIndex.Snapshot("example.app",7,gen,at,true,List.of(control(label,action)));
 }
 private static V4PlanningLoop start(Gate g,String turn,int allowed,int budget){
  V4PlanningLoop loop=new V4PlanningLoop(g);
  check(loop.begin(turn,"example.app",true,allowed,budget,100),"start authorized turn");
  return loop;
 }
 private static V4PlanningLoop.Ticket propose(V4PlanningLoop loop,long gen,long at,String label,int action){
  V4PlanningLoop.Offer offer=loop.screen(screen(gen,at,label,action),at);
  check(offer!=null,"offer fresh screen");
  return loop.propose(offer,1,action,at+1);
 }
 public static void main(String[] args){
  int click=V4ScreenIndex.CLICK,scroll=V4ScreenIndex.SCROLL_FORWARD,append=V4ScreenIndex.APPEND_TEXT;
  Gate g=new Gate();V4PlanningLoop loop=start(g,"turn1",click|scroll,5);
  check(!loop.begin("other","example.app",true,click,2,101),"one active turn");
  V4PlanningLoop.Ticket t=propose(loop,1,110,"Search",click);
  check(t!=null&&loop.mayDispatch(t,screen(1,112,"Search",click),113),"first dispatch");
  check(!loop.mayDispatch(t,screen(1,114,"Search",click),115),"single use ticket");
  check(loop.receipt(t,V4PlanningLoop.Outcome.VERIFIED_STEP,116),"first receipt");
  check(!loop.checkGoal(117)&&loop.state()==V4PlanningLoop.State.NEED_SCREEN,"not completed just by step");
  V4PlanningLoop.Ticket second=propose(loop,2,120,"List",scroll);
  check(!loop.receipt(t,V4PlanningLoop.Outcome.VERIFIED_STEP,121),"old receipt rejected");
  check(loop.mayDispatch(second,screen(2,122,"List",scroll),123),"next step");
  check(loop.receipt(second,V4PlanningLoop.Outcome.VERIFIED_STEP,124),"second receipt");
  g.goal=true;check(loop.checkGoal(125)&&loop.verified()==2,"independent goal proof");
  check(!loop.begin("turn1","example.app",true,click,2,130),"no turn reuse");
  check(!loop.begin("turn2","example.app",false,click,2,130),"no model-only authorization");
  g=new Gate();loop=start(g,"stale",click,4);
  t=propose(loop,1,110,"Search",click);
  check(!loop.mayDispatch(t,screen(1,112,"Changed",click),113),"stale screen rejected");
  check(loop.receipt(t,V4PlanningLoop.Outcome.NOT_DISPATCHED_STALE,114)&&loop.replans()==1,"bounded replan");
  t=propose(loop,2,120,"New",click);
  check(!loop.mayDispatch(t,screen(2,122,"Other",click),123),"second stale");
  check(loop.receipt(t,V4PlanningLoop.Outcome.NOT_DISPATCHED_STALE,124),"second refresh");
  t=propose(loop,3,130,"New",click);
  check(loop.receipt(t,V4PlanningLoop.Outcome.NOT_DISPATCHED_STALE,132)&&loop.state()==V4PlanningLoop.State.STOPPED,"replan cap");
  g=new Gate();loop=start(g,"unknown",click,4);t=propose(loop,1,110,"Search",click);
  check(loop.mayDispatch(t,screen(1,112,"Search",click),113),"dispatch before unknown");
  check(loop.receipt(t,V4PlanningLoop.Outcome.UNKNOWN,114)&&loop.state()==V4PlanningLoop.State.STOPPED,"no retry unknown");
  g=new Gate();loop=start(g,"false-stale",click,4);t=propose(loop,1,110,"Search",click);
  check(loop.mayDispatch(t,screen(1,112,"Search",click),113),"dispatch before stale claim");
  check(loop.receipt(t,V4PlanningLoop.Outcome.NOT_DISPATCHED_STALE,114)&&loop.state()==V4PlanningLoop.State.STOPPED,"no false preflight replan");
  g=new Gate();loop=start(g,"denied",click,4);check(propose(loop,1,110,"Denied",click)==null&&loop.state()==V4PlanningLoop.State.STOPPED,"local target authorization");
  g=new Gate();loop=start(g,"revoked",click,4);t=propose(loop,1,110,"Search",click);g.active=false;
  check(!loop.mayDispatch(t,screen(1,112,"Search",click),113)&&loop.state()==V4PlanningLoop.State.STOPPED,"revoked scope");
  g=new Gate();loop=start(g,"expired",click,4);
  check(loop.screen(screen(1,30101,"Search",click),30101)==null&&loop.state()==V4PlanningLoop.State.STOPPED,"deadline");
  g=new Gate();loop=start(g,"cancel",click,4);t=propose(loop,1,110,"Search",click);loop.cancel();
  check(!loop.mayDispatch(t,screen(1,112,"Search",click),113)&&loop.state()==V4PlanningLoop.State.CANCELLED,"cancel blocks late dispatch");
  g=new Gate();loop=start(g,"budget",click,1);t=propose(loop,1,110,"Search",click);
  check(loop.mayDispatch(t,screen(1,112,"Search",click),113),"budget step");
  check(loop.receipt(t,V4PlanningLoop.Outcome.VERIFIED_STEP,114),"budget receipt");
  check(!loop.checkGoal(115)&&loop.state()==V4PlanningLoop.State.STOPPED,"step cap not success");
  g=new Gate();loop=start(g,"append",append,4);t=propose(loop,1,110,"Text field",append);
  check(loop.mayDispatch(t,screen(1,112,"Text field",append),113),"append dispatch");
  check(loop.receipt(t,V4PlanningLoop.Outcome.VERIFIED_STEP,114),"append receipt");
  loop.checkGoal(115);check(propose(loop,2,120,"Text field",append)==null,"no duplicate append");
  g=new Gate();loop=start(g,"unverified",click,4);t=propose(loop,1,110,"Search",click);
  check(loop.receipt(t,V4PlanningLoop.Outcome.VERIFIED_STEP,112)&&loop.state()==V4PlanningLoop.State.STOPPED,"no success before permitted dispatch");
  // Read-only recovery shares the same total replan and deadline limits.
  g=new Gate();loop=start(g,"read-recovery",click,4);
  check(loop.screen(null,110,true)==null&&loop.state()==V4PlanningLoop.State.NEED_SCREEN&&loop.replans()==1,"missing observation refresh");
  check(loop.attempts()==0,"no proposal or action on missing screen");
  V4ScreenIndex.Snapshot empty=new V4ScreenIndex.Snapshot("example.app",7,1,111,true,List.of());
  check(loop.screen(empty,112,true)==null&&loop.replans()==2,"empty observation refresh");
  V4ScreenIndex.Snapshot ready=screen(2,120,"Search",click);
  V4PlanningLoop.Offer recovered=loop.screen(ready,120,true);
  check(recovered!=null&&loop.attempts()==0,"fresh screen can proceed");
  t=loop.propose(recovered,1,click,121);
  check(t!=null&&!loop.mayDispatch(t,screen(2,122,"Other",click),123),"changed preflight");
  check(loop.receipt(t,V4PlanningLoop.Outcome.NOT_DISPATCHED_STALE,124)&&loop.state()==V4PlanningLoop.State.STOPPED,"shared refresh budget");
  g=new Gate();loop=start(g,"read-exhausted",click,4);
  loop.screen(null,110,true);loop.screen(null,111,true);
  check(loop.screen(null,112,true)==null&&loop.state()==V4PlanningLoop.State.STOPPED&&loop.attempts()==0,"bounded missing observation");
  g=new Gate();loop=start(g,"read-revoked",click,4);g.active=false;
  check(loop.screen(null,110,true)==null&&loop.state()==V4PlanningLoop.State.STOPPED&&loop.replans()==0,"revocation forbids refresh");
  g=new Gate();loop=start(g,"read-foreign",click,4);
  V4ScreenIndex.Snapshot foreign=new V4ScreenIndex.Snapshot("other.app",7,1,110,false,List.of());
  check(loop.screen(foreign,110,true)==null&&loop.state()==V4PlanningLoop.State.STOPPED&&loop.replans()==0,"foreign screen fails closed");
  g=new Gate();loop=start(g,"read-editor",append,4);
  check(loop.screen(null,110,true)==null&&loop.state()==V4PlanningLoop.State.STOPPED&&loop.replans()==0,"editor never refreshes its target");
  g=new Gate();loop=start(g,"read-deadline",click,4);
  check(loop.screen(null,30101,true)==null&&loop.state()==V4PlanningLoop.State.STOPPED,"refresh honors deadline");
  System.out.println("V4PlanningLoopTest passed");
 }
}
