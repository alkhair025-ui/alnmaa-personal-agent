package com.alnmaa.agent;
import java.util.*;

public final class V4GoalRunnerTest {
 static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 static final class Fake implements V4GoalRunner.Device {
  String pkg;long now=100;int page,dispatches;boolean active=true,goal,stale,unknown,denied;
  Fake(String pkg){this.pkg=pkg;}
  V4ScreenIndex.Element item(){
   return page<2?new V4ScreenIndex.Element(new int[]{1},4,"Scroll container","list","View",0,0,200,400,V4ScreenIndex.SCROLL_FORWARD):
      new V4ScreenIndex.Element(new int[]{3},4,"Navigation control","row","View",0,0,200,80,V4ScreenIndex.CLICK);
  }
  public boolean active(){return active;}
  public boolean permits(V4ScreenIndex.Element e,int a){return !denied&&e.supports(a);}
  public V4ScreenIndex.Snapshot observe(long gen){return new V4ScreenIndex.Snapshot(pkg,4,gen,++now,true,List.of(item()));}
  public V4GoalRunner.Dispatch dispatch(V4PlanningLoop.Ticket t,V4GoalRunner.FreshGate gate){
   V4ScreenIndex.Snapshot fresh=observe(t.screen.generation);
   if(stale){stale=false;return V4GoalRunner.Dispatch.STALE;}
   if(!gate.authorize(fresh))return V4GoalRunner.Dispatch.STALE;
   check(!gate.authorize(fresh),"single-use final dispatch");
   dispatches++;
   if(unknown)return V4GoalRunner.Dispatch.UNKNOWN;
   return V4GoalRunner.Dispatch.REQUESTED;
  }
  public boolean goalVerified(){return goal;}
 }
 static V4GoalRunner runner(Fake f,int budget){
  return new V4GoalRunner("turn",f.pkg,V4ScreenIndex.CLICK|V4ScreenIndex.SCROLL_FORWARD,budget,f,
   screen->{V4ScreenIndex.Element e=screen.element(1);return new V4GoalRunner.Choice(1,e.actions);},()->++f.now);
 }
 public static void main(String[] args){
  for(String pkg:List.of("example.reader","example.catalog")){
   Fake f=new Fake(pkg);V4GoalRunner run=runner(f,5);
   run.step();check(run.waiting()&&f.dispatches==1,"first step");
   run.step();check(f.dispatches==1,"wait for actual receipt");
   f.page++;check(run.receipt(V4PlanningLoop.Outcome.VERIFIED_STEP)&&run.needsStep(),"read new page");
   run.step();f.page++;run.receipt(V4PlanningLoop.Outcome.VERIFIED_STEP);
   check(run.needsStep()&&!run.completed(),"intermediate effect is not goal");
   run.step();check(run.waiting()&&f.dispatches==3,"choose different action on new observation");
   f.goal=true;run.receipt(V4PlanningLoop.Outcome.VERIFIED_STEP);
   check(run.completed()&&!run.needsStep(),"goal verified");
   run.step();check(f.dispatches==3,"no post-goal action");
  }
  Fake f=new Fake("example.app");f.stale=true;V4GoalRunner run=runner(f,4);
  run.step();check(run.needsStep()&&f.dispatches==0,"stale preflight refresh");
  run.step();check(run.waiting()&&f.dispatches==1,"new observation dispatch");
  run.receipt(V4PlanningLoop.Outcome.UNKNOWN);run.step();check(f.dispatches==1&&!run.needsStep(),"unknown effect never retry");
  f=new Fake("example.app");f.denied=true;run=runner(f,4);run.step();check(f.dispatches==0&&!run.needsStep(),"authorization");
  f=new Fake("example.app");run=runner(f,4);run.step();f.active=false;
  check(!run.receipt(V4PlanningLoop.Outcome.VERIFIED_STEP)&&!run.needsStep(),"revocation");
  f=new Fake("example.app");run=runner(f,1);run.step();run.receipt(V4PlanningLoop.Outcome.VERIFIED_STEP);
  check(!run.completed()&&!run.needsStep(),"budget without goal");
  f=new Fake("example.app");run=runner(f,4);run.step();run.cancel();run.step();check(f.dispatches==1&&!run.waiting(),"cancel");
  f=new Fake("example.app");run=runner(f,4);
  V4PlanningLoop.Offer offered=run.offerStep();
  check(offered!=null&&run.awaiting(offered)&&f.dispatches==0,"wait asynchronously for planner");
  run.step();check(f.dispatches==0,"no parallel observation");
  run.choose(offered,new V4GoalRunner.Choice(1,V4ScreenIndex.SCROLL_FORWARD));
  check(run.waiting()&&f.dispatches==1,"current offer accepted once");
  run.choose(offered,new V4GoalRunner.Choice(1,V4ScreenIndex.SCROLL_FORWARD));
  check(f.dispatches==1,"duplicate proposal ignored");
  f.page++;run.receipt(V4PlanningLoop.Outcome.VERIFIED_STEP);
  V4PlanningLoop.Offer fresh=run.offerStep();
  run.choose(offered,new V4GoalRunner.Choice(1,V4ScreenIndex.SCROLL_FORWARD));
  check(run.awaiting(fresh)&&f.dispatches==1,"old offer cannot consume new screen");
  run.cancel();run.choose(fresh,new V4GoalRunner.Choice(1,V4ScreenIndex.SCROLL_FORWARD));
  check(f.dispatches==1,"late model result after cancel ignored");
  f=new Fake("example.app");run=runner(f,4);offered=run.offerStep();f.now+=31000;
  run.choose(offered,new V4GoalRunner.Choice(1,V4ScreenIndex.SCROLL_FORWARD));
  check(f.dispatches==0&&!run.waiting(),"late beyond task deadline");
  System.out.println("V4GoalRunnerTest passed");
 }
}
