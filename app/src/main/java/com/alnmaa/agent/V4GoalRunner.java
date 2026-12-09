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
  // Optional read-only recovery, not authority to execute. The device must
  // independently prove the same eligible foreground scope.
  default boolean canRefreshObservation(){return false;}
  // Only navigation adapters with independent local page-context checks opt in.
  default boolean pinStaleNavigationTarget(){return false;}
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
 private V4PlanningLoop.Offer awaiting;
 private V4ScreenIndex.Element retryTarget;
 private int retryAction;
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
 V4PlanningLoop.Ticket pendingTicket(){return waiting()?pending:null;}
 boolean waitingFor(V4PlanningLoop.Ticket ticket){return ticket!=null&&waiting()&&pending==ticket;}
 boolean needsStep(){return terminal.isEmpty()&&state()==V4PlanningLoop.State.NEED_SCREEN;}
 boolean completed(){return state()==V4PlanningLoop.State.COMPLETED;}
 /** Capture a new observation, then allow asynchronous model selection.
  * The caller must retain the exact Offer object, never recreate it from wire
  * data. A delayed/cancelled/duplicate proposal cannot consume another offer. */
 V4PlanningLoop.Offer offerStep(){
  if(!needsStep())return null;
  try{
   V4ScreenIndex.Snapshot observed=device.observe(++generation);
   boolean incomplete=observed==null||!observed.complete||observed.size()==0;
   boolean refresh=incomplete&&device.canRefreshObservation();
   awaiting=loop.screen(observed,clock.getAsLong(),refresh);
   return awaiting;
  }catch(RuntimeException ex){terminal="goal_observation_unavailable";loop.cancel();return null;}
 }
 boolean awaiting(V4PlanningLoop.Offer offer){
  return offer!=null&&awaiting==offer&&state()==V4PlanningLoop.State.NEED_PROPOSAL;
 }
 /** Resolve the same pinned local control on a newly authorized offer.
  * Never ask a planner to guess its replacement. A different index is fine
  * only when exactly one candidate retains the original semantic identity.
  * An absent or ambiguous candidate cannot supply a retry action. */
 boolean retrying(){return retryTarget!=null;}
 Choice retryChoice(V4PlanningLoop.Offer offer){
  if(!retrying()||!awaiting(offer))return null;
  Choice found=null;
  for(int i=1;i<=offer.screen.size();i++){
   V4ScreenIndex.Element next=offer.screen.element(i);
   if(next==null||!Objects.equals(next.label,retryTarget.label))continue;
   if(found!=null||!sameRetryTarget(next,retryAction))return null;
   found=new Choice(i,retryAction);
  }
  return found;
 }
 void choose(V4PlanningLoop.Offer offer,Choice choice){
  if(!awaiting(offer))return;
  if(retrying()){
   Choice pinned=retryChoice(offer);
   if(pinned==null||choice==null||pinned.number!=choice.number||pinned.action!=choice.action){
    awaiting=null;terminal="goal_target_changed_before_dispatch";loop.cancel();return;
   }
  }
  awaiting=null;
  if(choice==null){terminal="goal_no_authorized_step";loop.cancel();return;}
  try{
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
   pending=null;
   if(loop.receipt(ticket,outcome,clock.getAsLong())&&loop.state()==V4PlanningLoop.State.NEED_SCREEN&&
      outcome==V4PlanningLoop.Outcome.NOT_DISPATCHED_STALE&&device.pinStaleNavigationTarget()&&
      ticket.action!=V4ScreenIndex.APPEND_TEXT){
    retryTarget=ticket.screen.element(ticket.number);retryAction=ticket.action;
   }
  }catch(RuntimeException ex){
   if(pending!=null){V4PlanningLoop.Ticket ticket=pending;pending=null;loop.receipt(ticket,V4PlanningLoop.Outcome.UNKNOWN,clock.getAsLong());}
   else{terminal="goal_observation_unavailable";loop.cancel();}
  }
 }
 /** A fresh geometry may be offered, but never a different local action or
  * control role as a substitute for a proven non-dispatched navigation step.
  * The host still verifies exact labels and page context independently. */
 private boolean sameRetryTarget(V4ScreenIndex.Element next,int action){
  return next!=null&&action==retryAction&&next.window==retryTarget.window&&
   next.actions==retryTarget.actions&&Objects.equals(next.label,retryTarget.label)&&
   Objects.equals(next.resource,retryTarget.resource)&&Objects.equals(next.cls,retryTarget.cls);
 }
 /** Synchronous compatibility for local deterministic planners. */
 void step(){
  V4PlanningLoop.Offer offer=offerStep();if(offer==null)return;
  Choice choice=null;try{choice=retrying()?retryChoice(offer):planner.choose(offer.screen);}catch(RuntimeException ignored){}
  choose(offer,choice);
 }
 /** The trusted device, not the planner, reports an observed effect. */
 // Synchronous callers may consume their current ticket immediately.
 boolean receipt(V4PlanningLoop.Outcome outcome){return receipt(pendingTicket(),outcome);}
 // Delayed observations must carry their original ticket, never the latest one.
 boolean receipt(V4PlanningLoop.Ticket ticket,V4PlanningLoop.Outcome outcome){
  if(!waitingFor(ticket)||(outcome!=V4PlanningLoop.Outcome.VERIFIED_STEP&&outcome!=V4PlanningLoop.Outcome.UNKNOWN&&outcome!=V4PlanningLoop.Outcome.FAILED))return false;
  pending=null;
  if(!loop.receipt(ticket,outcome,clock.getAsLong()))return false;
  if(state()==V4PlanningLoop.State.VERIFY_GOAL){
   retryTarget=null;retryAction=0;loop.checkGoal(clock.getAsLong());
  }
  return true;
 }
 void cancel(){awaiting=null;pending=null;retryTarget=null;retryAction=0;loop.cancel();}
}
