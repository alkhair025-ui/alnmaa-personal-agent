package com.alnmaa.agent.v3;
import java.util.List;
/** Normalize equivalent legacy proposals; Android still authorizes each step. */
public final class V3LegacyPlan {
 private V3LegacyPlan(){}
 public static V3TaskPlan map(String tool,String first,String second,boolean eligible,boolean business,boolean chat){
  if(!eligible||tool==null||first==null)return null;
  String action=null,value=first;
  switch(tool){
   case "open_app":action="open_app";break;
   case "open_contact":if(business&&("whatsapp_business".equals(second)||"whatsapp_unspecified".equals(second)))action="open_chat";break;
   case "live_navigate":
    if(!business||second==null)return null;
    if("tab".equals(first)){action="tab";value=second;}
    else if("back".equals(first)&&second.isEmpty()&&chat){action="back";value="";}
    break;
   case "live_write_draft":if(business&&chat)action="write";break;
   default:return null;
  }
  if(action==null)return null;
  try{return new V3TaskPlan(List.of(new V3TaskPlan.Step(action,value)));}catch(IllegalArgumentException ex){return null;}
 }
}
