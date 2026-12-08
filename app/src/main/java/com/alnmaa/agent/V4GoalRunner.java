package com.alnmaa.agent;

import java.util.Objects;
import java.util.function.LongSupplier;

/** Provider/device independent orchestration. One current goal; each iteration
 * reads a new observation, asks a planner, dispatches one fresh authorized
 * action, and waits for independent device evidence. A device adapter cannot
 * dispatch until its one-use freshness gate is consumed. Unknown effects stop. */
final class V4GoalRunner {
 enum Dispatch { REQUESTED, STALE, FAILED, UNKNOWN }
 interface FreshGate { boolean authorize(V4ScreenIndex.Snapshot fresh); }
 interface Device {
  boolean active();
  boolean permits(V4ScreenIndex.Element target,int action);
  V4ScreenIndex.Snapshot observe(long generation);
  Dispatch dispatch(V4PlanningLoop.Ticket ticket,FreshGate gate);
  boolean goalVerified();
 }
 interface Planner { Choice choose(V4ScreenIndex.Snapshot screen); }
 static final class Choice {
  final int number,action;
  Choice(int number,int action){this.number=number;this.action=action;}
 }
 private final Device device;
 private final Planner planner;
 private final LongSupplier clock;
 private final V4PlanningLoop loop;
 private long generation;
 private V4PlanningLoop.Ticket pending;
 private String terminal="";
 V4GoalRunner(String turn,String deviceScope,int allowed,int budget,Device device,Planner planner,LongSupplier clock){
  this.device=Objects.requireNonNull(device);this.planner=Objects.requireNonNull(planner);this.clock=Objects.requireNonNull(clock);
  loop=new V4PlanningLoop(new V4PlanningLoop.LocalGate(){
   public boolean active(String t,String p){return turn.equals(t)&&deviceScope.equals(p)&&device.active();}
   public boolean permits(String t,String p,V4ScreenIndex.Element e,int a){return device.permits(e,a);}
   public boolean goalVerified(String t,String p){return device.goalVerified();}
  });
  if(!loop.begin(turn,deviceScope,true,allowed,budget,clock.getAsLong()))terminal="goal_scope_unavailable";
 }
 V4PlanningLoop.State state(){return loop.state();}
 String code(){return terminal.isEmpty()?loop.code():terminal;}
 int attempts(){return loop.attempts();}
 boolean waiting(){return state()==V4PlanningLoop.State.WAITING_RECEIPT&&pending!=null;}
 boolean needsStep(){return terminal.isEmpty()&&state()==V4PlanningLoop.State.NEED_SCREEN;}
 boolean completed(){return state()==V4PlanningLoop.State.COMPLETED;}
 /** Host calls once per iteration; never busy-loop or execute a batch blindly. */
 void step(){
  if(!needsStep())return;
  try{
   V4ScreenIndex.Snapshot observed=device.observe(++generation);
   V4PlanningLoop.Offer offer=loop.screen(observed,clock.getAsLong());
   if(offer==null)return;
   Choice choice=planner.choose(offer.screen);
   if(choice==null){terminal="goal_no_authorized_step";loop.cancel();return;}
   V4PlanningLoop.Ticket ticket=loop.propose(offer,choice.number,choice.action,clock.getAsLong());
   if(ticket==null)return;
   pending=ticket;
   final boolean[] consumed={false};
   Dispatch result=device.dispatch(ticket,fresh->{
    if(consumed[0]||pending!=ticket)return false;
    consumed[0]=loop.mayDispatch(ticket,fresh,clock.getAsLong());
    return consumed[0];
   });
   if(result==Dispatch.REQUESTED&&consumed[0])return;
   V4PlanningLoop.Outcome outcome=result==Dispatch.STALE&&!consumed[0]?V4PlanningLoop.Outcome.NOT_DISPATCHED_STALE:
     result==Dispatch.FAILED&&!consumed[0]?V4PlanningLoop.Outcome.FAILED:V4PlanningLoop.Outcome.UNKNOWN;
   pending=null;loop.receipt(ticket,outcome,clock.getAsLong());
  }catch(RuntimeException ex){
   if(pending!=null){V4PlanningLoop.Ticket ticket=pending;pending=null;loop.receipt(ticket,V4PlanningLoop.Outcome.UNKNOWN,clock.getAsLong());}
   else{terminal="goal_observation_unavailable";loop.cancel();}
  }
 }
 /** The trusted device, not the planner, reports an observed effect. */
 boolean receipt(V4PlanningLoop.Outcome outcome){
  if(!waiting()||(outcome!=V4PlanningLoop.Outcome.VERIFIED_STEP&&outcome!=V4PlanningLoop.Outcome.UNKNOWN&&outcome!=V4PlanningLoop.Outcome.FAILED))return false;
  V4PlanningLoop.Ticket ticket=pending;pending=null;
  if(!loop.receipt(ticket,outcome,clock.getAsLong()))return false;
  if(state()==V4PlanningLoop.State.VERIFY_GOAL)loop.checkGoal(clock.getAsLong());
  return true;
 }
 void cancel(){pending=null;loop.cancel();}
}
