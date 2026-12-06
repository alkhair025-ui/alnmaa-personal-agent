package com.alnmaa.agent;
public final class LiveActionHistoryTest {
 private static void require(boolean value){if(!value)throw new AssertionError();}
 public static void main(String[] args){
  LiveActionHistory h=new LiveActionHistory();
  require(h.reserve("1","start_timer"));
  require(!h.reserve("1","start_timer"));
  require(h.find("1").result.equals("outcome_unknown_do_not_retry"));
  h.finish("1","timer_requested_not_verified");
  require(h.find("1").result.equals("timer_requested_not_verified"));
  for(int i=2;i<=10;i++){require(h.reserve(""+i,"open_app"));h.finish(""+i,"launch_requested_not_verified");}
  require(h.summarize().split("\n").length==8);
  require(!h.summarize().contains("start_timer"));
  h.clear();require(h.find("1")==null);
  for(int i=0;i<256;i++)require(h.reserve(""+i,"open_app"));
  require(!h.reserve("overflow","open_app"));
  System.out.println("LiveActionHistory tests passed");
 }
}
