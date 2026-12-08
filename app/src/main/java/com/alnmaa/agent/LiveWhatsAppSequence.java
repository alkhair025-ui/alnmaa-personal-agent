package com.alnmaa.agent;
import java.util.*;
/** Bounded explicit WhatsApp Business navigation. Never sends or deletes. */
final class LiveWhatsAppSequence {
 static final String PACKAGE="com.whatsapp.w4b";
 static final class Step {
  final String action,value;
  Step(String action,String value){this.action=action;this.value=value;}
 }
 static boolean valid(List<Step> steps){
  if(steps==null||steps.size()<2||steps.size()>5)return false;
  for(int i=0;i<steps.size();i++){
   Step step=steps.get(i);
   if(step==null||step.action==null||step.value==null)return false;
   switch(step.action){
    case "open_business": if(i!=0||!step.value.isEmpty())return false;break;
    case "tab": if(!LiveSemanticRouting.canonicalTab(step.value))return false;break;
    case "chat": if(step.value.trim().isEmpty()||step.value.length()>120)return false;break;
    case "write":
     if(i!=steps.size()-1||i==0||!"chat".equals(steps.get(i-1).action)
       ||step.value.trim().isEmpty()||step.value.length()>1000)return false;
     break;
    default:return false;
   }
  }
  return true;
 }
 static String receiptName(String action){
  switch(action){
   case "open_business":return "open_app";
   case "tab":return "live_navigate";
   case "chat":return "open_contact";
   case "write":return "live_write_draft";
   default:return "";
  }
 }
 static boolean verified(String action,String result){
  switch(action){
   case "open_business":return "app_foreground_verified".equals(result);
   case "tab":return "tab_verified".equals(result);
   case "chat":return "chat_header_verified".equals(result);
   case "write":return "draft_text_verified_not_sent".equals(result)||"draft_appended_verified_not_sent".equals(result);
   default:return false;
  }
 }
 static boolean pending(String action,String result){
  switch(action){
   case "open_business":return "launch_requested_not_verified".equals(result);
   case "tab":return "tab_switch_pending".equals(result)||"tab_click_requested_not_verified".equals(result);
   case "chat":return "chat_switch_pending".equals(result)||"visible_target_click_requested_not_verified".equals(result)||"v4_chat_click_requested_not_verified".equals(result);
   default:return false;
  }
 }
}
