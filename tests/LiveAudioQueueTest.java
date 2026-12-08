package com.alnmaa.agent;

public final class LiveAudioQueueTest {
 private static void require(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  LiveAudioQueue q=new LiveAudioQueue();
  require(!q.offer(new byte[3]));require(!q.offer(new byte[0]));
  byte[] a=new byte[480],b=new byte[960];
  require(q.offer(a));require(q.offer(b));require(q.sizeBytes()==1440);
  LiveAudioQueue.Chunk c=q.take(5);require(c.pcm==a&&q.current(c));
  require(q.take(5).pcm==b);require(q.sizeBytes()==0);require(q.take(1)==null);
  q.reset();require(!q.current(c));
  require(q.offer(new byte[LiveAudioQueue.MAX_BYTES]));
  require(!q.offer(a));require(q.sizeBytes()==LiveAudioQueue.MAX_BYTES);
  q.reset();require(q.sizeBytes()==0);
  require(q.offer(a));require(q.take(5).pcm==a);
  q.reset();require(q.offer(a));LiveAudioQueue.Chunk shortReply=q.take(5);
  require(q.needsStartupBuffer(shortReply,11520));
  q.finishTurn();require(!q.needsStartupBuffer(shortReply,11520));
  require(q.offer(b));LiveAudioQueue.Chunk next=q.take(5);
  require(q.needsStartupBuffer(next,11520));
  require(q.offer(new byte[11520]));require(!q.needsStartupBuffer(next,11520));
  q.reset();require(!q.needsStartupBuffer(next,11520));
  require(q.offer(a));require(q.needsStartupBuffer(q.take(5),11520));
  System.out.println("LiveAudioQueue tests passed");
 }
}
