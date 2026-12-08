package com.alnmaa.agent;

import java.util.ArrayDeque;

/** Current chat bubbles; optional archive listener receives finalized messages before eviction. */
final class LiveConversation {
 private static final int MAX_MESSAGES=40,MAX_CHARS=4000;
 private final ArrayDeque<Entry> entries=new ArrayDeque<>();
 private Entry draft;
 private java.util.function.BiConsumer<Boolean,String> journal;
 synchronized void setJournal(java.util.function.BiConsumer<Boolean,String> next){journal=next;}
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
  if(draft!=null&&draft.text.length()>0){
   if(journal!=null)journal.accept(draft.user,draft.text.toString());
   entries.addLast(draft);while(entries.size()>MAX_MESSAGES)entries.removeFirst();
  }
  draft=null;
 }
 synchronized void clear(){entries.clear();draft=null;}
 synchronized void restoreHistory(java.util.List<Message> history){
  clear();
  // Display history without firing the journal or supplying current input evidence.
  for(Message m:history){Entry e=new Entry(m.user);e.text.append(m.text);entries.addLast(e);while(entries.size()>MAX_MESSAGES)entries.removeFirst();}
 }
 static final class Message {
  final boolean user;
  final String text;
  Message(boolean user,String text){this.user=user;this.text=text;}
  @Override public boolean equals(Object other){
   if(!(other instanceof Message))return false;
   Message m=(Message)other;return user==m.user&&text.equals(m.text);
  }
  @Override public int hashCode(){return 31*Boolean.hashCode(user)+text.hashCode();}
 }
 /** Immutable view for chat bubbles; does not persist or expose mutable transcript entries. */
 synchronized java.util.List<Message> snapshot(){
  java.util.List<Message> result=new java.util.ArrayList<>(entries.size()+1);
  for(Entry e:entries)result.add(new Message(e.user,e.text.toString()));
  if(draft!=null&&draft.text.length()>0)result.add(new Message(draft.user,draft.text.toString()));
  return java.util.Collections.unmodifiableList(result);
 }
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
