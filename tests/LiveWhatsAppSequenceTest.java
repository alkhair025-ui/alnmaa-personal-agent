package com.alnmaa.agent;
import java.util.*;
public final class LiveWhatsAppSequenceTest {
 private static LiveWhatsAppSequence.Step step(String a,String v){return new LiveWhatsAppSequence.Step(a,v);}
 private static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
 private static boolean valid(LiveWhatsAppSequence.Step... steps){return LiveWhatsAppSequence.valid(Arrays.asList(steps));}
 public static void main(String[] args){
  check(valid(step("open_business",""),step("tab","chats"),step("chat","أحمد 2"),step("write","مرحبا، شلونك؟")),"launch/chat/write");
  check(valid(step("tab","updates"),step("tab","calls")),"two tabs");
  check(valid(step("chat","سارة"),step("write","اختبار")),"verified chat then draft");
  check(!valid(step("tab","calls")),"one step");
  check(!valid(step("tab","calls"),step("open_business","")),"launch only first");
  check(!valid(step("tab","calls"),step("write","خطأ")),"no unbound draft");
  check(!valid(step("chat","سارة"),step("write","نص"),step("tab","calls")),"draft only last");
  check(!valid(step("chat","سارة"),step("send","")),"no send");
  check(!valid(step("tab","updates"),step("delete","anything")),"no delete");
  check(!valid(step("tab","calls"),step("tab","send")),"invalid tab");
  check(LiveWhatsAppSequence.pending("open_business","launch_requested_not_verified"),"launch pending");
  check(LiveWhatsAppSequence.pending("chat","chat_switch_pending"),"chat pending");
  check(LiveWhatsAppSequence.pending("chat","v4_chat_click_requested_not_verified"),"V4 waits for verified header");
  check(!LiveWhatsAppSequence.verified("chat","v4_chat_click_requested_not_verified"),"V4 click not a completed chat");
  check(!LiveWhatsAppSequence.verified("chat","visible_target_click_requested_not_verified"),"click not verified");
  check(!LiveWhatsAppSequence.verified("write","draft_text_requested_not_verified"),"write not verified");
  check(LiveWhatsAppSequence.verified("chat","chat_header_verified"),"verified header");
  check(LiveWhatsAppSequence.verified("tab","tab_verified"),"verified tab");
  check(LiveWhatsAppSequence.verified("write","draft_appended_verified_not_sent"),"verified draft");
  check(!LiveWhatsAppSequence.pending("tab","navigation_control_changed"),"stop on failure");
  check(LiveSemanticRouting.politeActionQuestion("هل فيك تفتح واتساب"),"polite request");
  check(!LiveSemanticRouting.politeActionQuestion("كيف افتح واتساب"),"instruction question");
  System.out.println("LiveWhatsAppSequenceTest passed");
 }
}
