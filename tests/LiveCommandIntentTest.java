package com.alnmaa.agent;
public final class LiveCommandIntentTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args){
  check(LiveCommandIntent.currentSend("اضغط على زر الإرسال"));
  check(LiveCommandIntent.currentSend("يا نما، اضغط على زر الإرسال"));
  check(!LiveCommandIntent.sendRequest("يا نما"));
  check(!LiveCommandIntent.sendRequest("يا نما، لا تبعتها"));
  check("يا نما مرحبا".equals(LiveCommandIntent.directText("يا نما، ابعت رسالة: يا نما مرحبا")));
  check(LiveFastCommand.informative("يا نما، كيف أرسل الرسالة؟"));
  check(LiveCommandIntent.currentSend("كذا خلي نشوف. اضغط على زر الإرسال."));
  check(LiveCommandIntent.currentSend("طيب خلينا نشوف اضغط على زر الإرسال"));
  check(!LiveCommandIntent.currentSend("لا تضغط على زر الإرسال"));
  check(!LiveCommandIntent.currentSend("اكتب اضغط على زر الإرسال"));
  check(!LiveCommandIntent.currentSend("كذا خلي نشوف. لا تضغط على زر الإرسال"));
  check(LiveCommandIntent.currentSend("ابعتها"));
  check(LiveCommandIntent.currentSend("لو سمحت أرسلها"));
  check("مرحبا، شلونك؟".equals(LiveCommandIntent.directText("ابعت رسالة مرحبا، شلونك؟")));
  check("مرحبا!".equals(LiveCommandIntent.directText("أرسل رسالة: مرحبا!")));
  check("لا تنسى الموعد".equals(LiveCommandIntent.directText("أرسل رسالة: لا تنسى الموعد")));
  check("لا تنسى الموعد".equals(LiveCommandIntent.directText("ابعت رسالة نصها لا تنسى الموعد")));
  check("Hello!".equals(LiveCommandIntent.directText("send message Hello!")));
  check("".equals(LiveCommandIntent.directText("ابعت رسالة لفلان مرحبا")));
  check("".equals(LiveCommandIntent.directText("أرسل رسالة")));
  check(!LiveCommandIntent.sendRequest("كيف أرسل رسالة"));
  check(!LiveCommandIntent.sendRequest("لا تبعت الرسالة"));
  check(!LiveCommandIntent.sendRequest("اكتب ابعتها"));
  check(LiveCommandIntent.actionLike("افتح واتساب الأعمال"));
  check(LiveCommandIntent.actionLike("جهز مسودة رسالة"));
  check(!LiveCommandIntent.actionLike("شو أخبارك"));
  check(!LiveCommandIntent.noSpeechForTool("get_battery_status"));
  check(LiveCommandIntent.noSpeechForTool("open_contact"));
  check(LiveCommandIntent.currentSend("أهلاً. اضغط على زر الإرسال."));
  check(LiveCommandIntent.currentSend("طيب، اضغط على زر الإرسال."));
  check(LiveCommandIntent.currentSend("يا نما، مرحبا. أرسلها."));
  check(!LiveCommandIntent.currentSend("أهلاً. لا تضغط على زر الإرسال."));
  check(!LiveCommandIntent.currentSend("أهلاً. اضغط على زر الإرسال؟"));
  check(!LiveCommandIntent.currentSend("يا نما؟ أرسلها."));
  check(!LiveCommandIntent.currentSend("أرسلها؟"));
  check(!LiveCommandIntent.currentSend("أهلاً. اكتب اضغط على زر الإرسال."));
  check(!LiveCommandIntent.currentSend("أهلاً. أرسلها. افتح تلغرام."));
  check(!LiveCommandIntent.currentSend("مرحبا. «أرسلها»."));
  check("مرحبا، شلونك؟".equals(LiveCommandIntent.directText("ابعت رسالة: مرحبا، شلونك؟")));
  System.out.println("LiveCommandIntent tests passed");
 }
}
