package com.alnmaa.agent;

import java.util.ArrayDeque;

/** Session-local rate budget for automatic reconnect starts. Setup success
 * does not erase recent churn. The host calls this at actual attempt time,
 * on its serialized handler, after the existing consecutive-failure backoff.
 * No network, session authorization, or command replay belongs here. */
final class LiveReconnectBudget {
 static final int MAX_STARTS=8;
 static final long WINDOW_MS=5*60*1000L;
 private final ArrayDeque<Long> starts=new ArrayDeque<>();
 private long last=-1;
 /** Returns zero and reserves exactly one start, or a positive delay without
  * reserving a start. A delayed callback must check again at its actual time. */
 long reserveOrWait(long now){
  if(now<0||now<last)return WINDOW_MS;
  last=now;
  while(!starts.isEmpty()&&now-starts.peekFirst()>=WINDOW_MS)starts.removeFirst();
  if(starts.size()>=MAX_STARTS)return WINDOW_MS-(now-starts.peekFirst());
  starts.addLast(now);return 0;
 }
 void reset(){starts.clear();last=-1;}
}
