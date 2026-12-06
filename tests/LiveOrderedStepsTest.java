package com.alnmaa.agent;

import java.util.*;

public final class LiveOrderedStepsTest {
 private static LiveOrderedSteps.Step step(String action,String value){return new LiveOrderedSteps.Step(action,value);}
 private static void require(boolean ok,String name){if(!ok)throw new AssertionError(name);}
 private static List<LiveOrderedSteps.Step> plan(LiveOrderedSteps.Step...steps){return Arrays.asList(steps);}
 public static void main(String[] args){
  List<String> calls=new ArrayList<>();
  List<LiveOrderedSteps.Step> valid=plan(step("get_battery_status",""),step("set_media_volume","70"),step("open_app","YouTube"));
  String result=LiveOrderedSteps.execute(valid,s->{
   calls.add(s.action);
   switch(s.action){
    case "get_battery_status":return "battery_percent:80;charging:false";
    case "set_media_volume":return "volume_verified_percent:70";
    default:return "launch_requested_not_verified";
   }
  });
  require(calls.equals(Arrays.asList("get_battery_status","set_media_volume","open_app")),"execution order");
  require(result.startsWith("sequence_final_launch_unverified:"),"external outcome must be unverified");
  calls.clear();
  result=LiveOrderedSteps.execute(valid,s->{calls.add(s.action);return "volume_unavailable";});
  require(calls.size()==1&&result.startsWith("sequence_stopped_at:1:"),"stop immediately on failure");
  calls.clear();
  result=LiveOrderedSteps.execute(plan(step("set_media_volume","70"),step("set_media_volume","101")),s->{calls.add(s.action);return "volume_verified_percent:70";});
  require(calls.isEmpty()&&result.equals("sequence_invalid_not_executed"),"reject complete plan before first effect");
  require(!LiveOrderedSteps.valid(plan(step("open_app","WhatsApp"),step("get_battery_status",""))),"external action must be last");
  require(!LiveOrderedSteps.valid(plan(step("get_media_volume",""),step("compose_sms","hello"))),"no sending");
  require(!LiveOrderedSteps.valid(plan(step("get_media_volume",""),step("start_timer","0"))),"invalid timer");
  require(!LiveOrderedSteps.valid(plan(step("get_media_volume",""),step("open_settings","permissions"))),"protected settings excluded");
  require(!LiveOrderedSteps.valid(plan(step("get_media_volume",""))),"minimum step count");
  result=LiveOrderedSteps.execute(plan(step("get_media_volume",""),step("set_media_volume","50")),s->s.action.equals("get_media_volume")?"media_volume_percent:25":"volume_verified_percent:50");
  require(result.startsWith("sequence_verified:"),"verified local operations");
  result=LiveOrderedSteps.execute(valid,s->{throw new IllegalStateException();});
  require(result.contains("outcome_unknown_do_not_retry")&&result.startsWith("sequence_stopped_at:1:"),"exceptions stop the plan");
  System.out.println("LiveOrderedSteps tests passed");
 }
}
