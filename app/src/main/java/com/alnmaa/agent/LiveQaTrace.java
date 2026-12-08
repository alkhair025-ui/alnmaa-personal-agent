package com.alnmaa.agent;
import java.util.ArrayDeque;
/** Bounded local timing, without transcripts, recipients or audio. Speech end
 * is an estimate from the last forwarded high-energy PCM frame. */
final class LiveQaTrace {
 private static final int MAX=12,VOICE_RMS=280;
 private final ArrayDeque<Sample> history=new ArrayDeque<>();
 private Sample current;
 private java.util.function.Consumer<String> journal;
 synchronized void setJournal(java.util.function.Consumer<String> next){journal=next;}
 private static final class Sample {
  String source="voice",id="",action="",result="";
  long lastVoice=-1,firstText=-1,start=-1,end=-1;
  boolean finished;
 }
 private Sample sample(){if(current==null)current=new Sample();return current;}
 synchronized void clear(){history.clear();current=null;}
 synchronized void frame(long now,int rms,boolean blocked){
  if(blocked||rms<VOICE_RMS)return;
  Sample t=sample();
  if(t.source.equals("voice")&&t.start<0&&t.end<0)t.lastVoice=now;
 }
 synchronized void typed(long now){
  if(current!=null)finish();
  Sample t=sample();t.source="typed";t.firstText=now;t.end=now;
 }
 synchronized void transcript(long now,boolean present,boolean finished){
  if(!present&&!finished)return;
  Sample t=sample();
  if(!t.source.equals("voice"))return;
  if(present&&t.firstText<0)t.firstText=now;
  if(finished)t.end=now;
 }
 synchronized void start(String id,String action,long now){
  Sample t=sample();
  if(t.start<0){t.id=id;t.action=action;t.start=now;}
 }
 synchronized void result(String id,String result){
  if(current!=null&&current.id.equals(id)){current.result=result;return;}
  for(Sample t:history)if(t.id.equals(id)){t.result=result;return;}
 }
 synchronized void note(String result){sample().result=result;}
 synchronized void finish(){
  if(current==null)return;
  current.finished=true;
  if(journal!=null)journal.accept(line(current));
  history.addLast(current);
  while(history.size()>MAX)history.removeFirst();current=null;
 }
 synchronized void interrupted(){
  if(current!=null){if(current.result.isEmpty())current.result="connection_or_turn_interrupted";finish();}
 }
 private static String phase(Sample t){
  if(t.start>=0)return "execution";
  if(t.firstText>=0)return "recognized_no_execution";
  if(t.lastVoice>=0)return "audio_energy_no_transcript";
  return "no_audio_evidence";
 }
 private static String duration(long from,long to){return from>=0&&to>=from?(to-from)+" ms":"n/a";}
 private static String line(Sample t){
  long end=t.source.equals("typed")?t.end:t.lastVoice;
  String latency=t.start>=0&&end>=0&&t.start>=end?(t.start-end)+" ms":"n/a";
  return t.source+" | "+phase(t)+" | "+(t.action.isEmpty()?"—":t.action)
   +" | "+(t.result.isEmpty()?(t.finished?"no_receipt":"pending"):t.result)
   +" | end-to-dispatch ~"+latency
   +" | first-text-to-dispatch "+duration(t.firstText,t.start)
   +" | final-transcript-to-dispatch "+duration(t.end,t.start);
 }
 synchronized String report(){
  StringBuilder b=new StringBuilder("QA — آخر 12 دوراً؛ نهاية الصوت تقديرية");
  if(history.isEmpty()&&current==null)return b.append("\nلا توجد قياسات بعد").toString();
  for(Sample t:history)b.append('\n').append(line(t));
  if(current!=null)b.append("\nCurrent: ").append(line(current));
  return b.toString();
 }
}
