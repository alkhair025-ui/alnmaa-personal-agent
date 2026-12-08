package com.alnmaa.agent.v3;
import java.util.List;
/** Account-bound navigation; Business alone has the V3 draft/send adapter. */
public final class V3LegacyPlan {
 public static final String PERSONAL="com.whatsapp", BUSINESS="com.whatsapp.w4b";
 private V3LegacyPlan(){}
 public static boolean whatsapp(String pkg){return PERSONAL.equals(pkg)||BUSINESS.equals(pkg);}
 public static String destination(String pkg){return PERSONAL.equals(pkg)?"whatsapp_personal":BUSINESS.equals(pkg)?"whatsapp_business":"";}
 public static boolean destinationMatches(String pkg,String dest){return whatsapp(pkg)&&("whatsapp_unspecified".equals(dest)||destination(pkg).equals(dest));}
 public static boolean stepAllowed(String pkg,V3TaskPlan.Step step,boolean compound){
  if(step==null)return false;
  if("open_app".equals(step.action()))return pkg!=null&&!pkg.isEmpty();
  if(!whatsapp(pkg))return false;
  switch(step.action()){
   case "open_chat":case "back":return true;
   case "tab":return BUSINESS.equals(pkg)||!"tools".equals(step.value());
   case "write":case "append":return BUSINESS.equals(pkg);
   case "send_current":return BUSINESS.equals(pkg)&&compound;
   default:return false;
  }
 }
 public static V3TaskPlan map(String tool,String first,String second,boolean eligible,boolean business,boolean chat){
  return mapForPackage(tool,first,second,eligible,business?BUSINESS:"",chat);
 }
 public static V3TaskPlan mapForPackage(String tool,String first,String second,boolean eligible,String pkg,boolean chat){
  if(!eligible||tool==null||first==null)return null;
  String action=null,value=first;
  switch(tool){
   case "open_app":action="open_app";break;
   case "open_contact":if(destinationMatches(pkg,second))action="open_chat";break;
   case "live_navigate":
    if(!whatsapp(pkg)||second==null)return null;
    if("tab".equals(first)){action="tab";value=second;}
    else if("back".equals(first)&&second.isEmpty()&&chat){action="back";value="";}
    break;
   case "live_write_draft":if(BUSINESS.equals(pkg)&&chat)action="write";break;
   default:return null;
  }
  if(action==null)return null;
  try{
   V3TaskPlan.Step step=new V3TaskPlan.Step(action,value);
   V3TaskPlan p=new V3TaskPlan(List.of(step));
   return "open_app".equals(action)||stepAllowed(pkg,step,false)?p:null;
  }catch(IllegalArgumentException ex){return null;}
 }
}
