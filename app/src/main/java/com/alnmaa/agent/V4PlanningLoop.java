package com.alnmaa.agent;

import java.util.*;

/** Provider-independent, bounded plan/observe loop. All calls are serialized by
 * the host. A model proposes an action on the currently offered observation;
 * only a trusted local gate can authorize that exact target or attest the goal.
 * No Android, network, automatic retry or persistent task state. */
final class V4PlanningLoop {
 static final int MAX_STEPS=8,MAX_REPLANS=2,MAX_TURNS=256;
 static final long MAX_TASK_MS=30000;
 enum State { IDLE, NEED_SCREEN, NEED_PROPOSAL, WAITING_RECEIPT, VERIFY_GOAL, COMPLETED, STOPPED, CANCELLED }
 enum Outcome { VERIFIED_STEP, NOT_DISPATCHED_STALE, FAILED, UNKNOWN }
 interface LocalGate {
  boolean active(String turn,String pkg);
  boolean permits(String turn,String pkg,V4ScreenIndex.Element target,int action);
  boolean goalVerified(String turn,String pkg);
 }
 static final class Offer {
  final long id;
  final V4ScreenIndex.Snapshot screen;
  private Offer(long id,V4ScreenIndex.Snapshot screen){this.id=id;this.screen=screen;}
 }
 static final class Ticket {
  final long id;
  final String turn,pkg;
  final int number,action;
  final V4ScreenIndex.Snapshot screen;
  private Ticket(long id,String turn,String pkg,int number,int action,V4ScreenIndex.Snapshot screen){
   this.id=id;this.turn=turn;this.pkg=pkg;this.number=number;this.action=action;this.screen=screen;
  }
 }
 private final LocalGate gate;
 private final Set<String> usedTurns=new HashSet<>();
 private State state=State.IDLE;
 private String turn="",pkg="",code="idle";
 private long started,lastClock,sequence,lastGeneration=Long.MIN_VALUE;
 private int allowedActions,maxSteps,attempts,replans,verified;
 private boolean appended;
 private Offer offer;
 private Ticket pending;
 V4PlanningLoop(LocalGate gate){this.gate=Objects.requireNonNull(gate);}
 State state(){return state;}
 String code(){return code;}
 int attempts(){return attempts;}
 int verified(){return verified;}
 int replans(){return replans;}
 private boolean running(){return state==State.NEED_SCREEN||state==State.NEED_PROPOSAL||state==State.WAITING_RECEIPT||state==State.VERIFY_GOAL;}
 private static boolean validId(String s){return s!=null&&!s.isBlank()&&s.length()<=200;}
 private boolean active(){
  try{return gate.active(turn,pkg);}catch(RuntimeException e){return false;}
 }
 private boolean permits(V4ScreenIndex.Element target,int action){
  try{return gate.permits(turn,pkg,target,action);}catch(RuntimeException e){return false;}
 }
 private void stop(String reason){offer=null;pending=null;dispatchedTicket=null;state=State.STOPPED;code=reason;}
 private boolean current(long now){
  if(!running())return false;
  if(now<lastClock||now<started||now-started>MAX_TASK_MS||!active()){
   stop("scope_or_deadline_changed");return false;
  }
  lastClock=now;return true;
 }
 /** Explicit local request, never a model-supplied approval or screen string.
  * One active request per engine; a terminal request cannot be reused. */
 boolean begin(String localTurn,String expectedPkg,boolean explicit,int allowed,int budget,long now){
  if(running()||!explicit||!validId(localTurn)||!validId(expectedPkg)||now<0||
     allowed<=0||(allowed&~V4ScreenIndex.ALL_ACTIONS)!=0||budget<1||budget>MAX_STEPS||
     usedTurns.size()>=MAX_TURNS||usedTurns.contains(localTurn))return false;
  try{if(!gate.active(localTurn,expectedPkg))return false;}catch(RuntimeException e){return false;}
  usedTurns.add(localTurn);turn=localTurn;pkg=expectedPkg;started=lastClock=now;allowedActions=allowed;maxSteps=budget;
  attempts=verified=replans=0;appended=false;lastGeneration=Long.MIN_VALUE;offer=null;pending=null;dispatchedTicket=null;
  state=State.NEED_SCREEN;code="awaiting_fresh_screen";return true;
 }
 /** Each proposal consumes one new, complete, current local observation.
  * The host must not expose raw draft state or internal keys to its planner. */
 Offer screen(V4ScreenIndex.Snapshot snapshot,long now){return screen(snapshot,now,false);}
 /** A navigation adapter may request bounded read-only recovery after
  * independently checking its current scope. Never refresh an editor write
  * against a changed field, accept a foreign/stale observation, or replay
  * an action with an uncertain effect. Shares the existing replan budget. */
 Offer screen(V4ScreenIndex.Snapshot snapshot,long now,boolean refreshAllowed){
  if(state!=State.NEED_SCREEN||!current(now))return null;
  if(attempts>=maxSteps){stop("step_budget_exhausted");return null;}
  if(snapshot!=null&&(!pkg.equals(snapshot.pkg)||snapshot.at<started||
     snapshot.at>now||now-snapshot.at>V4ScreenIndex.MAX_AGE_MS||snapshot.generation<=lastGeneration)){
   stop("observation_unavailable");return null;
  }
  boolean readRecovery=refreshAllowed&&(allowedActions&V4ScreenIndex.APPEND_TEXT)==0;
  if(snapshot==null||!snapshot.complete||(readRecovery&&snapshot.size()==0)){
   if(readRecovery&&replans<MAX_REPLANS){
    if(snapshot!=null)lastGeneration=snapshot.generation;
    replans++;code="refresh_observation";return null;
   }
   stop("observation_unavailable");return null;
  }
  lastGeneration=snapshot.generation;offer=new Offer(++sequence,snapshot);state=State.NEED_PROPOSAL;
  code="awaiting_proposal";return offer;
 }
 /** A proposal is index+capability, not coordinates, arbitrary text or permission.
  * The local adapter still resolves the ticket against a fresh tree at dispatch. */
 Ticket propose(Offer expected,int number,int action,long now){
  if(state!=State.NEED_PROPOSAL||!current(now)||expected==null||offer!=expected)return null;
  V4ScreenIndex.Element target=offer.screen.element(number);
  if(target==null||!target.supports(action)||(allowedActions&action)!=action||
     (action==V4ScreenIndex.APPEND_TEXT&&appended)||!permits(target,action)){
   stop("proposal_not_authorized");return null;
  }
  pending=new Ticket(++sequence,turn,pkg,number,action,offer.screen);
  offer=null;attempts++;state=State.WAITING_RECEIPT;code="awaiting_dispatch_receipt";return pending;
 }
 /** Immediately before an adapter acts, require the same pending ticket,
  * complete original scene, local scope and exact fresh target permission.
  * This is single-use: the adapter must dispatch at most once for this ticket. */
 boolean mayDispatch(Ticket ticket,V4ScreenIndex.Snapshot fresh,long now){
  if(state!=State.WAITING_RECEIPT||ticket==null||pending!=ticket||!current(now))return false;
  if(dispatchedTicket==ticket)return false;
  V4ScreenIndex.Element target=V4IndexedAction.resolve(ticket.screen,fresh,ticket.number,ticket.action,now);
  if(target==null||!permits(target,ticket.action))return false;
  dispatchedTicket=ticket;return true;
 }
 private Ticket dispatchedTicket;
 /** Only the trusted device adapter reports outcome. A stale preflight
  * can replan if no dispatch was permitted. Unknown effects stop immediately. */
 boolean receipt(Ticket ticket,Outcome outcome,long now){
  if(state!=State.WAITING_RECEIPT||ticket==null||pending!=ticket||!current(now))return false;
  boolean dispatched=dispatchedTicket==ticket;
  pending=null;dispatchedTicket=null;
  if(outcome==Outcome.NOT_DISPATCHED_STALE&&!dispatched){
   if(replans>=MAX_REPLANS||attempts>=maxSteps){stop("replan_budget_exhausted");return true;}
   replans++;state=State.NEED_SCREEN;code="refresh_and_replan";return true;
  }
  if(outcome!=Outcome.VERIFIED_STEP||!dispatched){
   stop(outcome==Outcome.FAILED?"step_failed":"outcome_unknown_do_not_retry");return true;
  }
  if(ticket.action==V4ScreenIndex.APPEND_TEXT)appended=true;
  verified++;state=State.VERIFY_GOAL;code="step_verified_check_goal";return true;
 }
 /** Never infer completion from model speech or an accepted Android action. */
 boolean checkGoal(long now){
  if(state!=State.VERIFY_GOAL||!current(now))return false;
  boolean done;
  try{done=gate.goalVerified(turn,pkg);}catch(RuntimeException e){stop("goal_evidence_unavailable");return false;}
  if(done){state=State.COMPLETED;code="goal_verified";return true;}
  if(attempts>=maxSteps){stop("step_budget_exhausted");return false;}
  state=State.NEED_SCREEN;code="awaiting_fresh_screen";return false;
 }
 void cancel(){
  if(running()){offer=null;pending=null;dispatchedTicket=null;state=State.CANCELLED;code="cancelled_no_retry";}
 }
}
