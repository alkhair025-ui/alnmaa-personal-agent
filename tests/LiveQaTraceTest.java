package com.alnmaa.agent;
public final class LiveQaTraceTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args){
  LiveQaTrace q=new LiveQaTrace();
  q.frame(100,1000,false);q.frame(180,1000,false);q.frame(220,1000,true);
  q.transcript(230,true,true);q.start("a","open_contact",400);
  q.result("a","chat_switch_pending");q.finish();q.result("a","chat_header_verified");
  check(q.report().contains("220 ms"));check(q.report().contains("chat_header_verified"));
  q.frame(700,500,false);q.finish();check(q.report().contains("audio_energy_no_transcript"));
  q.transcript(1000,true,true);q.finish();check(q.report().contains("recognized_no_execution"));
  q.typed(1200);q.start("b","live_write_draft",1210);q.result("b","draft_text_verified_not_sent");q.finish();
  check(q.report().contains("10 ms"));check(q.report().contains("draft_text_verified_not_sent"));
  q.clear();check(!q.report().contains("chat_header_verified"));
  check(WhatsAppBusinessTrial.allowed("com.whatsapp.w4b","اختبار النماء 1"));
  check(WhatsAppBusinessTrial.allowed("com.whatsapp.w4b","اختبار النماء ٢"));
  check(!WhatsAppBusinessTrial.allowed("com.whatsapp","اختبار النماء 1"));
  check(!WhatsAppBusinessTrial.allowed("com.whatsapp.w4b","اختبار النماء 10"));
  check(!WhatsAppBusinessTrial.allowed("com.whatsapp.w4b","عميل حقيقي"));
  System.out.println("QA trace and trial recipient tests passed");
 }
}
