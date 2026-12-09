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
  require(h.latestExecutionContext().evidence.equals("no_receipt"));
  require(h.reserve("old","open_app"));
  require(h.latestExecutionContext().evidence.equals("receipt_not_yet_available"));
  require(h.reserve("new","v4_app_goal"));h.finish("new","v4_goal_pending");
  h.finish("old","app_foreground_verified");
  require(h.latestExecutionContext().action.equals("v4_app_goal"));
  require(h.latestExecutionContext().evidence.equals("pending"));
  require(h.reserve("read","get_execution_context"));h.finish("read","context_read_only");
  require(h.latestExecutionContext().evidence.equals("pending"));
  h.finish("new","v4_goal_verified");
  require(h.latestExecutionContext().evidence.equals("goal_verified"));
  require(h.reserve("nav","v4_fast_navigation"));h.finish("nav","v4_navigation_layout_changed_not_verified");
  require(h.latestExecutionContext().evidence.equals("layout_changed_goal_unverified"));
  require(h.reserve("draft","live_write_draft"));h.finish("draft","draft_text_verified_not_sent");
  require(h.latestExecutionContext().evidence.equals("editor_verified_not_sent"));
  require(h.reserve("send","send_current_draft"));h.finish("send","send_composer_cleared_not_delivery_verified");
  require(h.latestExecutionContext().evidence.equals("composer_cleared_delivery_unverified"));
  require(h.reserve("unknown","v4_app_goal"));h.finish("unknown","arbitrary_result_verified");
  require(h.latestExecutionContext().evidence.equals("unverified"));
  require(h.reserve("cancel","v4_app_goal"));h.finish("cancel","v4_goal_cancelled");
  require(h.latestExecutionContext().evidence.equals("cancelled"));
  h.clear();
  require(h.latestExecutionContext().evidence.equals("no_receipt"));
  for(int i=0;i<256;i++)require(h.reserve(""+i,"open_app"));
  require(!h.reserve("overflow","open_app"));
  System.out.println("LiveActionHistory tests passed");
 }
}
