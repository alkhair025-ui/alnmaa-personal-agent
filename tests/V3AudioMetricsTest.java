package com.alnmaa.agent;
public final class V3AudioMetricsTest {
 static void check(boolean ok,String detail){if(!ok)throw new AssertionError(detail);}
 public static void main(String[] args){
  V3AudioMetrics m=new V3AudioMetrics();
  m.captured(1280,false,500);m.forwarded(1280);
  m.captured(1280,true,500,true,false);m.captured(640,true,100,false,true);
  m.bufferWait(120);m.bufferWait(0);
  String report=m.report();
  check(report.contains("capture_ms=100"),report);
  check(report.contains("forwarded_ms=40"),report);
  check(report.contains("blocked_ms=60"),report);
  check(report.contains("blocked_high_energy_ms=40"),report);
  check(report.contains("blocked_task_only_ms=40"),report);
  check(report.contains("blocked_playback_only_ms=20"),report);
  m.captured(320,true,100,true,true);m.captured(320,true,100,false,false);
  check(m.report().contains("blocked_task_and_playback_ms=10"),m.report());
  check(m.report().contains("blocked_transition_ms=10"),m.report());
  check(report.contains("playback_buffer_wait_ms=120"),report);
  check(report.contains("playback_buffer_starts=2"),report);
  m.reset();check(m.report().contains("capture_ms=0"),"reset");
  V3AudioMetrics.Jitter j=new V3AudioMetrics.Jitter();
  check(j.targetMs()==240,"initial");
  j.observe(0,0);j.observe(1,100);check(j.targetMs()==320,"underrun");
  for(int i=2;i<12;i++)j.observe(i,100*i);
  check(j.targetMs()==600,"bounded increase");
  j.observe(11,22000);check(j.targetMs()==560,"stable decreases");
  for(int i=1;i<=20;i++)j.observe(11,22000+20000L*i);
  check(j.targetMs()==240,"bounded decrease");
  j.observe(0,500000);check(j.targetMs()==240,"counter reset");
  System.out.println("V3AudioMetricsTest passed");
 }
}
