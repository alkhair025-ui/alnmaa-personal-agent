package com.alnmaa.agent.v3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Platform-independent ordered task state machine. No Android or network calls.
 * A trusted local adapter, NOT the model, supplies authorization and verification.
 * The caller serializes access. There is no automatic retry of any dispatched step. */
public final class V3TaskEngine {
 public enum State { IDLE, READY, WAITING, COMPLETED, STOPPED, CANCELLED }
 public enum Verdict { VERIFIED, FAILED, UNKNOWN }
 public record Ticket(String taskId,int stepIndex,V3TaskPlan.Step step){}
 public record Receipt(String taskId,State state,int verifiedSteps,int totalSteps,String code){}
 public interface LocalGate {
  boolean sessionAllowed();
  boolean stepAllowed(V3TaskPlan.Step step);
 }
 private static final int MAX_TASKS=256;
 private final Set<String> acceptedIds=new HashSet<>();
 private final Set<String> usedTurns=new HashSet<>();
 private V3TaskPlan plan;
 private String taskId="",code="idle";
 private State state=State.IDLE;
 private int index;
 /** One explicit current user turn, not a Gemini-supplied ID, authorizes at most one plan. */
 public boolean accept(String callId,String localTurnId,boolean explicitCurrentRequest,V3TaskPlan next,LocalGate gate){
  if(state==State.READY||state==State.WAITING||!explicitCurrentRequest||!validId(callId)||!validId(localTurnId)
    ||next==null||gate==null||acceptedIds.contains(callId)||usedTurns.contains(localTurnId)||acceptedIds.size()>=MAX_TASKS)return false;
  if(!allowed(gate,next.steps()))return false;
  acceptedIds.add(callId);usedTurns.add(localTurnId);taskId=callId;plan=next;index=0;state=State.READY;code="accepted";return true;
 }
 private boolean validId(String s){return s!=null&&!s.isBlank()&&s.length()<=200;}
 private boolean allowed(LocalGate gate,List<V3TaskPlan.Step> steps){
  try{return gate.sessionAllowed()&&steps.stream().allMatch(gate::stepAllowed);}catch(RuntimeException e){return false;}
 }
 /** Poll once; WAITING prevents redispatch. The adapter must revalidate the actual target before acting. */
 public Ticket next(LocalGate gate){
  if(state!=State.READY)return null;
  V3TaskPlan.Step step=plan.steps().get(index);
  if(gate==null||!allowed(gate,List.of(step))){stop("permission_or_context_changed");return null;}
  state=State.WAITING;code="awaiting_local_verification";return new Ticket(taskId,index,step);
 }
 public boolean observe(Ticket ticket,Verdict verdict,LocalGate gate){
  if(state!=State.WAITING||ticket==null||!taskId.equals(ticket.taskId())||ticket.stepIndex()!=index||!plan.steps().get(index).equals(ticket.step()))return false;
  if(gate==null||!allowed(gate,List.of(plan.steps().get(index)))){stop("permission_or_context_changed");return true;}
  if(verdict!=Verdict.VERIFIED){stop(verdict==Verdict.FAILED?"step_failed":"outcome_unknown_do_not_retry");return true;}
  index++;
  state=index==plan.steps().size()?State.COMPLETED:State.READY;
  code=state==State.COMPLETED?"all_steps_verified":"step_verified";
  return true;
 }
 private void stop(String reason){state=State.STOPPED;code=reason;}
 public void cancel(){
  if(state==State.READY||state==State.WAITING){state=State.CANCELLED;code="cancelled_no_retry";}
 }
 public Receipt receipt(){return new Receipt(taskId,state,index,plan==null?0:plan.steps().size(),code);}
}
