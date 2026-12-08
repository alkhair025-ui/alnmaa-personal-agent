package com.alnmaa.agent;
/** Historical context plus a write target bound to the latest explicit
 * chat-open attempt. A failed or cancelled open must not authorize edits
 * in the chat that happens to remain visible. */
final class LiveExecutionMemory {
 private String pendingId="",pendingChat="",verifiedChat="",writeTarget="";
 private boolean writeTargetVerified;
 private String lateTitle="";private long lateUntil;
 synchronized void requestChat(String id,String name){
  cancelPending();clearLate();
  if(id!=null&&!id.isEmpty()&&name!=null&&!name.trim().isEmpty()&&name.length()<=120){
   pendingId=id;pendingChat=name.trim();writeTarget=pendingChat;writeTargetVerified=false;
  }
 }
 synchronized void receipt(String id,String result){
  if(id==null||id.isEmpty()||!id.equals(pendingId))return;
  if("chat_header_verified".equals(result)){
   verifiedChat=pendingChat;writeTarget=pendingChat;writeTargetVerified=true;
  }else if("chat_switch_pending".equals(result)||"visible_target_click_requested_not_verified".equals(result)||"v4_chat_click_requested_not_verified".equals(result)||"contact_chat_launch_requested_not_verified".equals(result))return;
  pendingId="";pendingChat="";
 }
 synchronized void blockUnverifiedTarget(){cancelPending();clearLate();writeTarget="unverified_target";writeTargetVerified=false;}
 synchronized boolean permitsCurrentChat(String actual){
  if(actual==null||actual.trim().isEmpty())return false;
  return writeTarget.isEmpty()||(writeTargetVerified&&V3ChatIdentity.exact(actual,writeTarget));
 }
 /** Only an explicitly requested, verified exit from the chat releases the
  * binding. Historical lastVerifiedChat remains available for reopening. */
 synchronized void verifiedExit(){cancelPending();clearLate();writeTarget="";writeTargetVerified=false;}
 synchronized String lastVerifiedChat(){return verifiedChat;}
 synchronized void cancelPending(){pendingId="";pendingChat="";}
 private void clearLate(){lateTitle="";lateUntil=0;}
 synchronized void lateLaunch(String expected,long now){
  clearLate();if(!writeTargetVerified&&V3ChatIdentity.exact(writeTarget,expected)){lateTitle=expected;lateUntil=now+20000;}
 }
 synchronized boolean confirmLateLaunch(String actual,long now){
  if(lateTitle.isEmpty()||now>lateUntil||!V3ChatIdentity.exact(lateTitle,actual))return false;
  clearLate();verifiedChat=actual;writeTarget=actual;writeTargetVerified=true;return true;
 }
 synchronized void clear(){verifiedExit();verifiedChat="";}
}
