package com.alnmaa.agent;
import java.util.*;

public final class V4GoalRunnerTest {
 static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 static final class Fake implements V4GoalRunner.Device {
  String pkg;long now=100;int page,dispatches,missing,empty;boolean active=true,goal,stale,unknown,denied,refresh,pin;
  V4ScreenIndex.Element replacement;
  List<V4ScreenIndex.Element> alternatives;
  Fake(String pkg){this.pkg=pkg;}
  V4ScreenIndex.Element item(){
   if(replacement!=null)return replacement;
   return page<2?new V4ScreenIndex.Element(new int[]{1},4,"Scroll container","list","View",0,0,200,400,V4ScreenIndex.SCROLL_FORWARD):
      new V4ScreenIndex.Element(new int[]{3},4,"Navigation control","row","View",0,0,200,80,V4ScreenIndex.CLICK);
  }
  public boolean active(){return active;}
  public boolean permits(V4ScreenIndex.Element e,int a){return !denied&&e.supports(a);}
  public V4ScreenIndex.Snapshot observe(long gen){
   ++now;
   if(missing>0){missing--;return null;}
   if(empty>0){empty--;return new V4ScreenIndex.Snapshot(pkg,4,gen,now,true,List.of());}
   return new V4ScreenIndex.Snapshot(pkg,4,gen,now,true,alternatives==null?List.of(item()):alternatives);
  }
  public boolean canRefreshObservation(){return refresh&&active;}
  public boolean pinStaleNavigationTarget(){return pin;}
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
  f=new Fake("example.app");run=runner(f,4);
  run.step();V4PlanningLoop.Ticket firstTicket=run.pendingTicket();
  check(firstTicket!=null&&run.waitingFor(firstTicket),"first receipt identity");
  f.page++;check(run.receipt(firstTicket,V4PlanningLoop.Outcome.VERIFIED_STEP),"first verified action");
  run.step();V4PlanningLoop.Ticket secondTicket=run.pendingTicket();
  check(secondTicket!=null&&secondTicket!=firstTicket,"new receipt identity");
  check(!run.receipt(firstTicket,V4PlanningLoop.Outcome.VERIFIED_STEP),"late duplicate cannot complete second action");
  check(!run.receipt(firstTicket,V4PlanningLoop.Outcome.UNKNOWN),"late unknown cannot stop second action");
  check(run.waitingFor(secondTicket)&&f.dispatches==2,"current action still awaits its own evidence");
  f.goal=true;
  check(run.receipt(secondTicket,V4PlanningLoop.Outcome.VERIFIED_STEP)&&run.completed(),"only current evidence completes goal");
  check(!run.receipt(secondTicket,V4PlanningLoop.Outcome.VERIFIED_STEP),"terminal receipt single use");
  f=new Fake("example.app");run=runner(f,4);run.step();
  V4PlanningLoop.Ticket cancelledTicket=run.pendingTicket();run.cancel();
  check(!run.receipt(cancelledTicket,V4PlanningLoop.Outcome.VERIFIED_STEP),"late receipt after cancellation ignored");
  f=new Fake("example.app");f.refresh=true;f.missing=1;f.empty=1;run=runner(f,4);
  run.step();check(run.needsStep()&&f.dispatches==0,"missing read does not dispatch");
  run.step();check(run.needsStep()&&f.dispatches==0,"empty read does not dispatch");
  run.step();check(run.waiting()&&f.dispatches==1,"recovered observation dispatches once");
  run.receipt(V4PlanningLoop.Outcome.UNKNOWN);
  run.step();check(f.dispatches==1&&!run.needsStep(),"no replay after unknown effect");
  f=new Fake("example.app");f.refresh=true;f.missing=3;run=runner(f,4);
  run.step();run.step();run.step();
  check(!run.needsStep()&&!run.completed()&&f.dispatches==0,"read recovery exhausted");
  f=new Fake("example.app");f.missing=1;run=runner(f,4);
  run.step();check(!run.needsStep()&&f.dispatches==0,"recovery requires adapter opt-in");
  f=new Fake("example.app");f.refresh=true;f.missing=1;run=runner(f,4);
  run.step();run.cancel();run.step();check(f.dispatches==0&&!run.needsStep(),"cancel during recovery");
  // A stale observation is not a new task stage. A pinned navigation
  // may move geometrically, but cannot change its semantic target or action.
  f=new Fake("example.app");f.pin=true;f.stale=true;f.page=2;run=runner(f,4);
  run.step();check(run.needsStep()&&f.dispatches==0,"pinned preflight did not dispatch");
  f.replacement=new V4ScreenIndex.Element(new int[]{9},4,"Navigation control","row","View",0,90,200,170,V4ScreenIndex.CLICK);
  run.step();check(run.waiting()&&f.dispatches==1,"same role at fresh geometry dispatches once");
  check(run.receipt(V4PlanningLoop.Outcome.VERIFIED_STEP)&&run.needsStep(),"verified step releases stage pin");
  f.page=0;f.replacement=null;run.step();check(run.waiting()&&f.dispatches==2,"verified new stage can choose scroll");
  for(V4ScreenIndex.Element changedRole:List.of(
   new V4ScreenIndex.Element(new int[]{9},4,"Navigation control","other","View",0,90,200,170,V4ScreenIndex.CLICK),
   new V4ScreenIndex.Element(new int[]{9},4,"Navigation control","row","Button",0,90,200,170,V4ScreenIndex.CLICK),
   new V4ScreenIndex.Element(new int[]{9},4,"Other control","row","View",0,90,200,170,V4ScreenIndex.CLICK),
   new V4ScreenIndex.Element(new int[]{9},4,"Navigation control","row","View",0,90,200,170,V4ScreenIndex.SCROLL_FORWARD))){
   f=new Fake("example.app");f.pin=true;f.stale=true;f.page=2;run=runner(f,4);
   run.step();f.replacement=changedRole;run.step();
   check(f.dispatches==0&&!run.needsStep()&&"goal_target_changed_before_dispatch".equals(run.code()),"changed role or action rejected");
  }
  // A retry never calls the planner again, even if the same control moves
  // to a different ordinal and another action is available.
  Fake pinnedDevice=new Fake("example.app");pinnedDevice.pin=true;pinnedDevice.stale=true;pinnedDevice.page=2;
  int[] plannerCalls={0};
  V4GoalRunner pinnedRun=new V4GoalRunner("local-retry",pinnedDevice.pkg,V4ScreenIndex.CLICK|V4ScreenIndex.SCROLL_FORWARD,4,pinnedDevice,
   screen->{plannerCalls[0]++;return new V4GoalRunner.Choice(1,screen.element(1).actions);},()->++pinnedDevice.now);
  pinnedRun.step();
  check(pinnedRun.retrying()&&plannerCalls[0]==1&&pinnedDevice.dispatches==0,"pre-dispatch retry is pinned");
  V4ScreenIndex.Element moved=new V4ScreenIndex.Element(new int[]{9},4,"Navigation control","row","View",0,90,200,170,V4ScreenIndex.CLICK);
  V4ScreenIndex.Element scroll=new V4ScreenIndex.Element(new int[]{8},4,"Scroll container","list","View",0,0,200,400,V4ScreenIndex.SCROLL_FORWARD);
  pinnedDevice.alternatives=List.of(scroll,moved);
  pinnedRun.step();check(pinnedRun.waiting()&&pinnedDevice.dispatches==1&&plannerCalls[0]==1,"unique moved control chosen locally without model");
  check(pinnedRun.receipt(V4PlanningLoop.Outcome.VERIFIED_STEP)&&!pinnedRun.retrying(),"verified result releases pin");
  pinnedDevice.alternatives=List.of(scroll);pinnedRun.step();
  check(pinnedRun.waiting()&&pinnedDevice.dispatches==2&&plannerCalls[0]==2,"only next verified stage calls planner again");
  f=new Fake("example.app");f.pin=true;f.stale=true;f.page=2;run=runner(f,4);
  run.step();
  f.alternatives=List.of(moved,new V4ScreenIndex.Element(new int[]{7},4,"Navigation control","row","View",0,170,200,250,V4ScreenIndex.CLICK));
  run.step();check(f.dispatches==0&&!run.needsStep(),"ambiguous pinned control never dispatches");
  f=new Fake("example.app");f.pin=true;f.stale=true;f.page=2;run=runner(f,4);
  run.step();f.alternatives=List.of(scroll,moved);
  V4PlanningLoop.Offer retryOffer=run.offerStep();
  check(run.retryChoice(retryOffer).number==2,"retry identity independent of ordinal");
  run.choose(retryOffer,new V4GoalRunner.Choice(1,V4ScreenIndex.SCROLL_FORWARD));
  check(f.dispatches==0&&!run.needsStep(),"external alternate proposal cannot replace pinned step");
  f=new Fake("example.app");f.pin=true;f.stale=true;f.page=2;run=runner(f,4);
  run.step();f.active=false;run.step();check(f.dispatches==0&&!run.needsStep(),"revoked stage cannot dispatch");
  // The same runner handles a local editor without exposing its contents.
  final long[] draftClock={100};
  final int[] writes={0};
  final String[] raw={"existing"};
  final boolean[] changed={false},goal={false},authorized={true};
  V4GoalRunner.Device editor=new V4GoalRunner.Device(){
   public boolean active(){return authorized[0];}
   public boolean permits(V4ScreenIndex.Element e,int a){return a==V4ScreenIndex.APPEND_TEXT&&"Text field".equals(e.label);}
   public V4ScreenIndex.Snapshot observe(long gen){
    String state=V4DraftText.fingerprint(new byte[32],raw[0],false);
    V4ScreenIndex.Element e=new V4ScreenIndex.Element(new int[]{2},7,"Text field","editor","EditText",0,0,100,30,V4ScreenIndex.APPEND_TEXT,state);
    return new V4ScreenIndex.Snapshot("editor.app",7,gen,++draftClock[0],true,List.of(e));
   }
   public V4GoalRunner.Dispatch dispatch(V4PlanningLoop.Ticket ticket,V4GoalRunner.FreshGate gate){
    if(changed[0])raw[0]="user typed meanwhile";
    if(!gate.authorize(observe(ticket.screen.generation)))return V4GoalRunner.Dispatch.FAILED;
    writes[0]++;raw[0]=V4DraftText.merge(raw[0],"added");
    goal[0]=true;return V4GoalRunner.Dispatch.REQUESTED;
   }
   public boolean goalVerified(){return goal[0];}
  };
  V4GoalRunner edit=new V4GoalRunner("write1","editor.app",V4ScreenIndex.APPEND_TEXT,1,editor,
   screen->new V4GoalRunner.Choice(1,V4ScreenIndex.APPEND_TEXT),()->++draftClock[0]);
  edit.step();check(edit.waiting()&&writes[0]==1,"same goal runner performs one write");
  check(edit.receipt(V4PlanningLoop.Outcome.VERIFIED_STEP)&&edit.completed()&&raw[0].equals("existing added"),"preserve existing characters");
  changed[0]=true;goal[0]=false;
  edit=new V4GoalRunner("write2","editor.app",V4ScreenIndex.APPEND_TEXT,1,editor,
   screen->new V4GoalRunner.Choice(1,V4ScreenIndex.APPEND_TEXT),()->++draftClock[0]);
  edit.step();check(!edit.waiting()&&writes[0]==1&&raw[0].equals("user typed meanwhile"),"changed editor rejected, no retry");
  System.out.println("V4GoalRunnerTest passed");
 }
}
