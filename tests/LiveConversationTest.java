package com.alnmaa.agent;

public final class LiveConversationTest {
 private static void require(boolean value){if(!value)throw new AssertionError();}
 public static void main(String[] args){
  LiveConversation h=new LiveConversation();
  h.append(true,"hel");h.append(true,"lo");h.append(false,"hi");
  require(h.render("U: ","A: ").equals("U: hello\n\nA: hi"));
  h.finish();h.message(true,"typed");h.append(false,"reply");h.finish();
  require(h.render("U: ","A: ").endsWith("U: typed\n\nA: reply"));
  h.clear();require(h.render("U: ","A: ").isEmpty());
  for(int i=0;i<45;i++)h.message(true,"#"+i+";");
  String bounded=h.render("U: ","A: ");require(!bounded.contains("#4;")&&bounded.contains("#5;")&&bounded.contains("#44;"));
  h.clear();h.append(false,"a".repeat(5000));require(h.render("U: ","A: ").length()==4003);
  System.out.println("LiveConversation: all tests passed");
 }
}
