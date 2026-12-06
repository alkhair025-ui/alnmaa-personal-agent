package com.alnmaa.agent;

import java.util.ArrayDeque;
import java.util.concurrent.TimeUnit;

/** Bounded, in-memory PCM queue. Reset invalidates already dequeued audio. */
final class LiveAudioQueue {
 static final int MAX_BYTES=2_880_000; // At most 60 seconds of 24 kHz mono PCM16.
 static final int MAX_CHUNKS=2048;
 static final class Chunk {
  final byte[] pcm;
  final long generation;
  Chunk(byte[] pcm,long generation){this.pcm=pcm;this.generation=generation;}
 }
 private final ArrayDeque<Chunk> queue=new ArrayDeque<>();
 private int bytes;
 private long generation;
 synchronized boolean offer(byte[] pcm){
  if(pcm==null||pcm.length==0||(pcm.length&1)!=0||pcm.length>MAX_BYTES-bytes||queue.size()>=MAX_CHUNKS)return false;
  queue.addLast(new Chunk(pcm,generation));bytes+=pcm.length;notifyAll();return true;
 }
 synchronized Chunk take(long timeoutMs)throws InterruptedException{
  long startGeneration=generation;
  long deadline=System.nanoTime()+TimeUnit.MILLISECONDS.toNanos(timeoutMs);
  while(queue.isEmpty()&&startGeneration==generation){
   long remaining=deadline-System.nanoTime();
   if(remaining<=0)return null;
   TimeUnit.NANOSECONDS.timedWait(this,remaining);
  }
  if(startGeneration!=generation)return null;
  Chunk chunk=queue.pollFirst();
  if(chunk!=null)bytes-=chunk.pcm.length;
  return chunk;
 }
 synchronized boolean current(Chunk chunk){return chunk!=null&&chunk.generation==generation;}
 synchronized void reset(){generation++;queue.clear();bytes=0;notifyAll();}
 synchronized int sizeBytes(){return bytes;}
}
