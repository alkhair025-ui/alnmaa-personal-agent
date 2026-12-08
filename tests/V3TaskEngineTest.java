package com.alnmaa.agent.v3;
import java.util.List;
import java.util.ArrayList;

public final class V3TaskEngineTest {
 static void check(boolean v,String name){if(!v)throw new AssertionError(name);}
 static final class Gate implements V3TaskEngine.LocalGate{
  boolean enabled=true,external=false;
  public boolean sessionAllowed(){return enabled;}
  public boolean stepAllowed(V3TaskPlan.Step step){return !step.externalEffect()||external;}
 }
 static V3TaskPlan.Step s(String a,String v){return new V3TaskPlan.Step(a,v);}
 static V3TaskPlan plan(V3TaskPlan.Step... steps){return new V3TaskPlan(List.of(steps));}
 static void invalid(V3TaskPlan.Step step){
  try{plan(step);throw new AssertionError("invalid step accepted");}catch(IllegalArgumentException expected){}
 }
 public static void main(String[] args){
  invalid(s("unknown",""));invalid(s("tab","invented"));invalid(s("send_current","recipient"));invalid(s("write",""));invalid(s("back","x"));
  Gate gate=new Gate();V3TaskEngine e=new V3TaskEngine();
  var ordered=plan(s("open_app","واتساب الأعمال"),s("open_chat","سامر الاختبار"),s("write","مرحبا، كيفك؟"),s("append","  شو أخبارك"));
  check(!e.accept("a","turn1",false,ordered,gate),"no explicit current user input");
  check(!e.accept("a","turn1",true,plan(s("write","hi"),s("send_current","")),gate),"whole plan rejected without external effect authorization");
  check(e.accept("a","turn1",true,ordered,gate),"accept");
  check(!e.accept("b","turn2",true,ordered,gate),"no parallel execution");
  for(int i=0;i<ordered.steps().size();i++){
   var ticket=e.next(gate);
   check(ticket!=null&&ticket.stepIndex()==i&&ticket.step().equals(ordered.steps().get(i)),"step order and literal text");
   check(e.next(gate)==null,"no duplicate dispatch");
   check(!e.observe(new V3TaskEngine.Ticket("stale",i,ticket.step()),V3TaskEngine.Verdict.VERIFIED,gate),"stale result ignored");
   check(e.observe(ticket,V3TaskEngine.Verdict.VERIFIED,gate),"verified receipt");
  }
  check(e.receipt().state()==V3TaskEngine.State.COMPLETED&&e.receipt().verifiedSteps()==4,"complete");
  check(!e.accept("a","turn2",true,ordered,gate),"duplicate call");
  check(!e.accept("b","turn1",true,ordered,gate),"same user turn");
  check(e.accept("b","turn2",true,ordered,gate),"next command");
  var ticket=e.next(gate);e.observe(ticket,V3TaskEngine.Verdict.UNKNOWN,gate);
  check(e.receipt().state()==V3TaskEngine.State.STOPPED&&e.next(gate)==null,"uncertain action stops no retry");
  check(e.accept("c","turn3",true,ordered,gate),"new explicit command");
  ticket=e.next(gate);e.cancel();
  check(!e.observe(ticket,V3TaskEngine.Verdict.VERIFIED,gate)&&e.next(gate)==null,"cancel ignores late result");
  check(e.accept("d","turn4",true,ordered,gate),"new plan");
  gate.enabled=false;check(e.next(gate)==null&&e.receipt().state()==V3TaskEngine.State.STOPPED,"revoked permission stops");
  System.out.println("V3TaskEngineTest passed");
 }
}
