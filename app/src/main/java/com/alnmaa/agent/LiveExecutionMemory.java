package com.alnmaa.agent;
/** Session-only context from verified user-requested chat opens. */
final class LiveExecutionMemory {
 private String pendingId="",pendingChat="",verifiedChat="";
 synchronized void requestChat(String id,String name){
  pendingId="";pendingChat="";
  if(id!=null&&!id.isEmpty()&&name!=null&&!name.trim().isEmpty()&&name.length()<=120){
   pendingId=id;pendingChat=name.trim();
  }
 }
 synchronized void receipt(String id,String result){
  if(id==null||id.isEmpty()||!id.equals(pendingId))return;
  if("chat_header_verified".equals(result))verifiedChat=pendingChat;
  else if("chat_switch_pending".equals(result)||"visible_target_click_requested_not_verified".equals(result)||"contact_chat_launch_requested_not_verified".equals(result))return;
  pendingId="";pendingChat="";
 }
 synchronized String lastVerifiedChat(){return verifiedChat;}
 synchronized void cancelPending(){pendingId="";pendingChat="";}
 synchronized void clear(){cancelPending();verifiedChat="";}
}
