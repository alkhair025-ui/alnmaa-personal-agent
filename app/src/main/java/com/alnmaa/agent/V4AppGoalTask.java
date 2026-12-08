package com.alnmaa.agent;

import java.util.Objects;

/** Package transition precondition for the shared task runner. This layer is
 * platform independent; a device adapter resolves the app and proves foreground
 * identity. One launch at most. Do not run the page goal until the destination
 * is actually foreground. The page goal independently verifies its result. */
final class V4AppGoalTask {
 static final long MAX_LAUNCH_MS=4000;
 enum State { NEW, WAIT_FOREGROUND, HANDED_OFF, STOPPED, CANCELLED }
 interface Device {
  boolean active();
  boolean foreground();
  String launch();
  String startGoal();
 }
 final String id;
 private final Device device;
 private State state=State.NEW;
 private String result="v4_goal_app_launch_pending";
 private long started=-1,last=-1;
 V4AppGoalTask(String id,Device device){this.id=Objects.requireNonNull(id);this.device=Objects.requireNonNull(device);}
 State state(){return state;}
 String result(){return result;}
 boolean waiting(){return state==State.WAIT_FOREGROUND;}
 private void stop(String code){state=State.STOPPED;result="v4_goal_stopped_"+code;}
 private boolean check(long now){
  if(now<0||now<last||!device.active()){stop("app_scope_changed");return false;}
  last=now;return true;
 }
 void start(long now){
  if(state!=State.NEW)return;
  try{
   if(!check(now))return;started=now;
   if(device.foreground()){handoff();return;}
   String launch=device.launch();
   if(!"launch_requested_not_verified".equals(launch)){stop("app_launch_unavailable");return;}
   state=State.WAIT_FOREGROUND;
  }catch(RuntimeException ex){stop("app_launch_unavailable");}
 }
 void poll(long now){
  if(!waiting())return;
  try{
   if(!check(now))return;
   if(now-started>MAX_LAUNCH_MS){stop("app_foreground_unverified");return;}
   if(device.foreground())handoff();
  }catch(RuntimeException ex){stop("app_foreground_unverified");}
 }
 private void handoff(){
  if(!device.active()||!device.foreground()){stop("app_scope_changed");return;}
  String next=device.startGoal();
  if("v4_goal_pending".equals(next)){state=State.HANDED_OFF;result=next;}
  else stop("page_goal_unavailable");
 }
 void cancel(){
  if(state==State.NEW||state==State.WAIT_FOREGROUND){state=State.CANCELLED;result="v4_goal_cancelled";}
 }
}
