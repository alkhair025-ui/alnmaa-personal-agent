package com.alnmaa.agent;

import java.util.*;

/** Bounded ordered execution. Validate the entire plan before doing anything.
 * External launches can only be the final step because their completion cannot be verified.
 * No messaging, calls, payments, permission changes or accessibility actions are accepted.
 */
final class LiveOrderedSteps {
 static final class Step {
  final String action,value;
  Step(String action,String value){this.action=action;this.value=value;}
 }
 interface Runner {String run(Step step);}
 private static final Set<String> READ_ONLY=new HashSet<>(Arrays.asList("get_media_volume","get_battery_status"));
 private static final Set<String> TERMINAL=new HashSet<>(Arrays.asList("open_app","open_settings","start_timer","show_alarms","web_search","map_search"));
 static boolean valid(List<Step> steps){
  if(steps==null||steps.size()<2||steps.size()>5)return false;
  for(int i=0;i<steps.size();i++){
   Step s=steps.get(i);if(s==null||s.action==null||s.value==null)return false;
   String v=s.value;
   if(TERMINAL.contains(s.action)&&i!=steps.size()-1)return false;
   switch(s.action){
    case "get_media_volume":case "get_battery_status":case "show_alarms":
     if(!v.isEmpty())return false;break;
    case "set_media_volume":
     if(!v.matches("[0-9]{1,3}")||Integer.parseInt(v)>100)return false;break;
    case "start_timer":
     if(!v.matches("[0-9]{1,5}")||Integer.parseInt(v)<1||Integer.parseInt(v)>86400)return false;break;
    case "open_app":
     if(v.trim().isEmpty()||v.length()>100)return false;break;
    case "open_settings":
     if(!Arrays.asList("wifi","bluetooth","display","sound","battery","general").contains(v))return false;break;
    case "web_search":case "map_search":
     if(v.trim().isEmpty()||v.length()>500)return false;break;
    default:return false;
   }
  }
  return true;
 }
 private static boolean verified(String action,String result){
  if("get_media_volume".equals(action))return result.matches("media_volume_percent:[0-9]{1,3}");
  if("get_battery_status".equals(action))return result.matches("battery_percent:[0-9]{1,3};charging:(true|false)");
  if("set_media_volume".equals(action))return result.matches("volume_verified_percent:[0-9]{1,3}");
  return false;
 }
 static String execute(List<Step> steps,Runner runner){
  if(!valid(steps))return "sequence_invalid_not_executed";
  StringBuilder receipts=new StringBuilder();
  for(int i=0;i<steps.size();i++){
   Step s=steps.get(i);String result;
   try{result=runner.run(s);}catch(RuntimeException ex){result="outcome_unknown_do_not_retry";}
   if(result==null)result="outcome_unknown_do_not_retry";
   receipts.append(i==0?"":" | ").append(i+1).append(". ").append(s.action).append(": ").append(result);
   if(verified(s.action,result))continue;
   if(TERMINAL.contains(s.action)&&i==steps.size()-1&&result.endsWith("_not_verified"))
    return "sequence_final_launch_unverified: "+receipts;
   return "sequence_stopped_at:"+ (i+1)+": "+receipts;
  }
  return "sequence_verified: "+receipts;
 }
}
