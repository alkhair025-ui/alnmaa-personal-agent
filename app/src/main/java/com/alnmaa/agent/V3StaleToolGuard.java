package com.alnmaa.agent;
/** Bounded recovery from consecutive model-only tool requests. All calls
 * still receive terminal receipts; at most one recovery per fresh input
 * generation, at most two per session, spaced by a cooldown. */
final class V3StaleToolGuard {
 private static final int THRESHOLD=4,MAX_RECOVERIES=2;
 private static final long WINDOW_MS=12000,COOLDOWN_MS=30000;
 private long generation,windowStart,lastRecovery=-1;
 private int count,recoveries;
 synchronized void freshInput(){generation++;count=0;windowStart=0;}
 synchronized long rejectedBatch(long now){
  if(count==0||now-windowStart>WINDOW_MS){windowStart=now;count=0;}
  count++;
  return count>=THRESHOLD&&recoveries<MAX_RECOVERIES&&(lastRecovery<0||now-lastRecovery>=COOLDOWN_MS)?generation:-1;
 }
 synchronized boolean recover(long ticket,long now){
  if(ticket<0||ticket!=generation||count<THRESHOLD||now-windowStart>WINDOW_MS||recoveries>=MAX_RECOVERIES||
    (lastRecovery>=0&&now-lastRecovery<COOLDOWN_MS))return false;
  count=0;windowStart=0;lastRecovery=now;recoveries++;generation++;return true;
 }
 synchronized int recoveries(){return recoveries;}
 synchronized void reset(){generation=0;windowStart=0;lastRecovery=-1;count=0;recoveries=0;}
}
