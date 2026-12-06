package com.alnmaa.agent;

import java.util.ArrayDeque;

/** In-memory transcript for the current live session. Never persisted or replayed. */
final class LiveConversation {
 private static final int MAX_MESSAGES=40,MAX_CHARS=4000;
 private final ArrayDeque<Entry> entries=new ArrayDeque<>();
 private Entry draft;
 private static final class Entry {
  final boolean user;
  final StringBuilder text=new StringBuilder();
  Entry(boolean user){this.user=user;}
 }
 synchronized void append(boolean user,String chunk){
  if(chunk==null||chunk.isEmpty())return;
  if(draft==null||draft.user!=user){finish();draft=new Entry(user);}
  int remaining=MAX_CHARS-draft.text.length();
  if(remaining>0)draft.text.append(chunk,0,Math.min(remaining,chunk.length()));
 }
 synchronized void message(boolean user,String text){finish();append(user,text);finish();}
 synchronized void finish(){
  if(draft!=null&&draft.text.length()>0){entries.addLast(draft);while(entries.size()>MAX_MESSAGES)entries.removeFirst();}
  draft=null;
 }
 synchronized void clear(){entries.clear();draft=null;}
 synchronized String render(String userLabel,String assistantLabel){
  StringBuilder out=new StringBuilder();
  for(Entry entry:entries)renderEntry(out,entry,userLabel,assistantLabel);
  if(draft!=null&&draft.text.length()>0)renderEntry(out,draft,userLabel,assistantLabel);
  return out.toString();
 }
 private void renderEntry(StringBuilder out,Entry entry,String userLabel,String assistantLabel){
  if(out.length()>0)out.append("\n\n");
  out.append(entry.user?userLabel:assistantLabel).append(entry.text);
 }
}
