package com.alnmaa.agent;
public final class V4RequestInputTest {
 private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 public static void main(String[] args){
  V4RequestInput typed=V4RequestInput.capture("فتاح واتساب للأعمال","",true,true,false,false,false);
  V4RequestInput voice=V4RequestInput.capture("","افتح واتساب للأعمال.",false,true,false,true,true);
  check(typed.ready()&&voice.ready(),"same local entry for both sources");
  check(typed.source==V4RequestInput.Source.TYPED&&voice.source==V4RequestInput.Source.VOICE,"provenance");
  check(!typed.launchQuery(true).isEmpty()&&AppNameMatcher.norm(typed.launchQuery(true)).equals(AppNameMatcher.norm(voice.launchQuery(true))),"same literal app alias");
  check(V4RequestInput.capture("افتح واتساب","مرحبا",false,true,false,true,true).source==V4RequestInput.Source.MIXED,"mixed source");
  check(!V4RequestInput.capture("افتح واتساب","مرحبا",false,true,false,true,true).ready(),"mixed source not authorization");
  check(!V4RequestInput.capture("","افتح واتساب",false,true,false,true,false).ready(),"echo quarantine");
  check(!V4RequestInput.capture("","افتح واتساب",true,true,false,true,true).ready(),"no microphone in text mode");
  check(!V4RequestInput.capture("","افتح واتساب",false,false,false,false,true).ready(),"no input evidence");
  V4RequestInput partial=V4RequestInput.capture("","افتح واتساب",false,false,false,true,true);
  check(partial.ready()&&partial.launchQuery(false).isEmpty(),"no fast path on partial transcript");
  check(!V4RequestInput.capture("","افتح واتساب",false,true,true,true,true).ready(),"truncated voice");
  check(!V4RequestInput.capture("يا نما","",true,true,false,false,false).ready(),"name only");
  check(V4RequestInput.capture("كيف افتح واتساب؟","",true,true,false,false,false).launchQuery(true).isEmpty(),"ordinary question not local launch");
  check(V4RequestInput.capture("افتح واتساب وبعدين اكتب رسالة","",true,true,false,false,false).launchQuery(true).isEmpty(),"compound not downgraded");
  V4RequestInput liveVoice=V4RequestInput.capture("","افتح واتساب أعمال.",false,false,false,true,true);
  check(liveVoice.launchSettled(false,1000,750,1450),"settled voice with missing final marker");
  check(!liveVoice.launchSettled(false,1000,750,1449),"wait for transcript to settle");
  check(!liveVoice.launchSettled(false,1000,900,1450),"wait for audio to settle");
  check(!liveVoice.launchSettled(false,1000,1100,1800),"newer speech requires new evidence");
  check(liveVoice.launchSettled(true,1000,990,1010),"explicitly finalized voice needs no extra wait");
  check(typed.launchSettled(true,0,0,0),"typed request does not need an audio boundary");
  check(!V4RequestInput.capture("","افتح تليجرام.",false,false,false,false,true).launchSettled(false,1000,750,1500),"no transcript authority");
  System.out.println("V4RequestInputTest passed");
 }
}
