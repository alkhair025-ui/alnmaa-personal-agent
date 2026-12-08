package com.alnmaa.agent;
public final class LiveExecutionMemoryTest {
 private static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
 public static void main(String[] args){
  LiveExecutionMemory m=new LiveExecutionMemory();
  m.requestChat("a","Ahmad");m.receipt("a","chat_switch_pending");
  check(m.lastVerifiedChat().isEmpty(),"pending");
  m.receipt("b","chat_header_verified");check(m.lastVerifiedChat().isEmpty(),"unrelated");
  m.receipt("a","chat_header_verified");check(m.lastVerifiedChat().equals("Ahmad"),"verified");
  m.requestChat("c","Sara");m.receipt("c","chat_header_unverified");
  check(m.lastVerifiedChat().equals("Ahmad"),"failure");
  m.requestChat("d","Sara");m.cancelPending();m.receipt("d","chat_header_verified");
  check(m.lastVerifiedChat().equals("Ahmad"),"cancelled");
  m.clear();check(m.lastVerifiedChat().isEmpty(),"cleared");
 }
}
