package com.alnmaa.agent;
public final class LiveExecutionMemoryTest {
 private static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
 public static void main(String[] args){
  LiveExecutionMemory m=new LiveExecutionMemory();
  check(m.permitsCurrentChat("Manual chat"),"initial manually opened chat");
  check(!m.permitsCurrentChat(""),"no header");
  m.requestChat("a","Ahmad");m.receipt("a","chat_switch_pending");m.receipt("a","v4_chat_click_requested_not_verified");
  check(m.lastVerifiedChat().isEmpty(),"pending");
  check(!m.permitsCurrentChat("Ahmad"),"pending target is not yet verified");
  check(!m.permitsCurrentChat("Other"),"pending blocks unrelated chat");
  m.receipt("b","chat_header_verified");check(m.lastVerifiedChat().isEmpty(),"unrelated");
  m.receipt("a","chat_header_verified");check(m.lastVerifiedChat().equals("Ahmad"),"verified");
  check(m.permitsCurrentChat("Ahmad"),"verified intended chat");
  check(!m.permitsCurrentChat("Other"),"verified target cannot be replaced by unrelated chat");
  m.requestChat("c","Sara");m.receipt("c","chat_header_unverified");
  check(m.lastVerifiedChat().equals("Ahmad"),"failure");
  check(!m.permitsCurrentChat("Ahmad"),"failed new target does not authorize old chat");
  check(!m.permitsCurrentChat("Sara"),"failed target cannot authorize edits");
  m.requestChat("d","Sara");m.cancelPending();m.receipt("d","chat_header_verified");
  check(m.lastVerifiedChat().equals("Ahmad"),"cancelled");
  check(!m.permitsCurrentChat("Sara"),"cancelled open cannot authorize edits");
  m.requestChat("e","Sara");m.receipt("e","contact_chat_launch_requested_not_verified");
  check(!m.permitsCurrentChat("Sara"),"contact launch pending");
  m.receipt("e","chat_header_verified");check(m.permitsCurrentChat("Sara"),"new verified target");
  m.verifiedExit();check(m.permitsCurrentChat("Manual chat"),"verified exit releases binding");
  check(m.lastVerifiedChat().equals("Sara"),"exit retains history");
  m.blockUnverifiedTarget();check(!m.permitsCurrentChat("Manual chat"),"rejected unverified named request blocks mutations");
  m.requestChat("late","Exact Name");m.lateLaunch("Exact Name",100);m.cancelPending();
  check(!m.confirmLateLaunch("Other",200),"no late wrong chat");
  check(m.confirmLateLaunch("Exact Name",200)&&m.permitsCurrentChat("Exact Name"),"late exact evidence");
  m.requestChat("late2","Other");m.lateLaunch("Other",300);m.cancelPending();
  check(!m.confirmLateLaunch("Other",20301),"late expires");
  m.requestChat("late3","Other");m.lateLaunch("Other",400);m.requestChat("new","New");
  check(!m.confirmLateLaunch("Other",500),"new request invalidates old launch");
  m.clear();check(m.lastVerifiedChat().isEmpty(),"cleared");
 }
}
