package com.alnmaa.agent;
import java.util.ArrayList;
import java.util.List;
public final class V3HistoryContextTest {
 private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
 public static void main(String[] args){
  List<LiveConversation.Message> all=new ArrayList<>();
  for(int i=0;i<20;i++)all.add(new LiveConversation.Message(i%2==0,"message "+i));
  V3HistoryContext history=new V3HistoryContext("old",all);
  check(history.messages.size()==12,"bounded message count");
  check(history.messages.get(0).text.equals("message 8")&&history.messages.get(11).text.equals("message 19"),"chronological latest history");
  List<LiveConversation.Message> big=new ArrayList<>();
  big.add(new LiveConversation.Message(true,"x".repeat(5000)));
  big.add(new LiveConversation.Message(false,"y".repeat(5000)));
  V3HistoryContext trimmed=new V3HistoryContext("old",big);
  check(trimmed.messages.stream().mapToInt(m->m.text.length()).sum()==6000,"bounded chars");
  LiveConversation chat=new LiveConversation();List<String> journal=new ArrayList<>();
  chat.setJournal((u,t)->journal.add(t));
  chat.restoreHistory(history.messages);
  check(journal.isEmpty(),"history cannot become fresh journal event");
  chat.message(true,"new request");
  check(journal.equals(List.of("new request")),"only fresh messages journaled");
  check(chat.snapshot().size()==13,"historical display followed by new request");
  check(new V3HistoryContext("empty",List.of()).empty(),"empty history");
  LiveConversation current = new LiveConversation();
  current.message(true, "مرر الشاشة لتحت");
  current.message(false, "تم التمرير");
  V3HistoryContext reconnect = V3HistoryContext.forConnection(null, current, true, false, false);
  check(reconnect != null && reconnect.messages.equals(current.snapshot()), "fresh session retains dialogue across reconnect");
  check(V3HistoryContext.forConnection(null, current, false, false, false) == null, "new session has no implicit prior history");
  check(V3HistoryContext.forConnection(history, current, false, false, false) == history, "explicit archive available on first connection");
  check(V3HistoryContext.forConnection(history, current, true, false, false).messages.equals(current.snapshot()), "reconnect uses latest dialogue");
  check(V3HistoryContext.forConnection(null, current, true, true, false) == null, "provider resumption avoids duplicate history");
  check(V3HistoryContext.forConnection(history, current, true, false, true) == null, "tool-loop recovery does not reintroduce history");
  System.out.println("V3HistoryContextTest passed");
 }
}
