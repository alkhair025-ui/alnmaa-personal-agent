package com.alnmaa.agent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Bounded historical context only. Never carries tool calls or execution authority. */
final class V3HistoryContext {
 static final int MAX_MESSAGES=12,MAX_CHARS=6000;
 final String archiveId;
 final List<LiveConversation.Message> messages;
 V3HistoryContext(String archiveId,List<LiveConversation.Message> source){
  this.archiveId=archiveId==null?"":archiveId;
  ArrayList<LiveConversation.Message> out=new ArrayList<>();
  int remaining=MAX_CHARS;
  for(int i=source.size()-1;i>=0&&out.size()<MAX_MESSAGES&&remaining>0;i--){
   LiveConversation.Message m=source.get(i);
   if(m==null||m.text==null||m.text.trim().isEmpty())continue;
   // Do not split a surrogate pair when trimming the oldest included text.
   int cut=Math.max(0,m.text.length()-remaining);
   if(cut>0&&Character.isLowSurrogate(m.text.charAt(cut)))cut++;
   String tail=m.text.substring(cut);
   if(!tail.isEmpty()){out.add(new LiveConversation.Message(m.user,tail));remaining-=tail.length();}
  }
  Collections.reverse(out);
  messages=Collections.unmodifiableList(out);
 }
 static V3HistoryContext forConnection(V3HistoryContext selected, LiveConversation conversation,
     boolean reconnecting, boolean hasResumeHandle, boolean recoveringToolLoop){
  if(hasResumeHandle || recoveringToolLoop) return null;
  if(!reconnecting) return selected;
  String archiveId = selected == null ? "" : selected.archiveId;
  return new V3HistoryContext(archiveId, conversation.snapshot());
 }
 boolean empty(){return messages.isEmpty();}
}
