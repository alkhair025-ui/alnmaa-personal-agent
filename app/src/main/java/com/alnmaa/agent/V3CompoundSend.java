package com.alnmaa.agent;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.alnmaa.agent.v3.V3TaskPlan;

/** Narrow local authorization of an externally visible effect in a model
 * plan. The model chooses the steps; the current utterance must independently
 * support the actual new text, explicit send and any following navigation.
 * Never use old context as authorization to open a different recipient. */
final class V3CompoundSend {
 private static final String FILLER="(?:(?:يعني|طيب|تمام|يلا|ممكن|لو سمحت|هلق|هلا|please|okay) )*";
 private static final Pattern WRITE=Pattern.compile("(?iu)(?<![\\p{L}\\p{N}])(?:[اأإآ]كتب(?:لي|له|لها| لي| له| لها)?|write|type)\\s*[:،,：]?\\s+");
 private static final Pattern SEND=Pattern.compile("^(?:و(?:ابعثها|ابعتها|ابعتا|ارسلها|ارسله|بعتها|ابعته|ابعت الرساله|ارسل الرساله|اضغط (?:على |علي |ع )?زر الارسال)|(?:وبعدين|بعدين|وبعدها|بعدها|ثم|ومن ثم) (?:ابعثها|ابعتها|ابعتا|ارسلها|ارسله|ابعته|ابعت الرساله|ارسل الرساله|اضغط (?:على |علي |ع )?زر الارسال)|and send it|then send it)(?: |$)");
 private static String words(String raw){
  return V3ChatIdentity.key(raw).toLowerCase(Locale.ROOT)
   .replaceAll("[^\\p{L}\\p{M}\\p{N}]+"," ").replaceAll("\\s+"," ").trim();
 }
 private static String command(String raw){
  return java.text.Normalizer.normalize(words(raw),java.text.Normalizer.Form.NFD)
   .replaceAll("\\p{M}+","").replace('ة','ه').replace('ى','ي');
 }
 static boolean hasSend(V3TaskPlan plan){
  return plan!=null&&plan.steps().stream().anyMatch(step->step.externalEffect());
 }
 private static boolean opening(String raw,String target){
  String prefix=words(raw),name=words(target);
  if(name.isEmpty())return false;
  // Preserve the complete recipient name as literal evidence; only normalize
  // the command words around it, never derive a target from the message body.
  int at=prefix.lastIndexOf(name);
  if(at<0||(at>0&&prefix.charAt(at-1)!=' '))return false;
  String before=command(prefix.substring(0,at));
  String after=command(prefix.substring(at+name.length()));
  return (before+" ").matches("^"+FILLER+"(?:افتح(?:لي| لي)?|ادخل(?:لي| لي)?|فوت(?:لي| لي)?|روح(?:لي| لي)?(?: على| علي| ع| ل)?|open) (?:المحادثه |محادثه |الدردشه |دردشه |الشات |شات |chat (?:with )?)?$")&&
   after.matches("^(?:وبعدين|بعدين|وبعدها|بعدها|ثم|ومن ثم|و|and then|then)?$");
 }
 private static boolean suffix(String raw,V3TaskPlan.Step step){
  String tail=command(raw).replaceFirst(" (?:طيب|تمام|لو سمحت|please|okay)$","").trim();
  if(step==null)return tail.isEmpty()||tail.matches("^(?:طيب|تمام|لو سمحت|please|okay)$");
  tail=tail.replaceFirst("^(?:وبعدين |وبعدها |بعدين |بعدها |ثم |ومن ثم |and then |then |و(?=انتقل|روح|ارجع|افتح|اطلع|اخرج))","").trim();
  if("back".equals(step.action()))return tail.matches("^(?:اطلع من المحادثه|اخرج من المحادثه|ارجع للمحادثات|ارجع لقائمه المحادثات|go back)$");
  if(!"tab".equals(step.action()))return false;
  // Arabic combines the preposition with the definite article: للمكالمات.
  // Expand only this command prefix, never the dictated text or recipient.
  tail=tail.replaceFirst("^(انتقل|روح|ارجع|فوت) لل","$1 ل ال")
   .replaceFirst("^(انتقل|روح|ارجع|فوت) عال","$1 ع ال");
  String label=switch(step.value()){
   case "calls"->"(?:المكالمات|مكالمات|calls)";
   case "chats"->"(?:المحادثات|الدردشات|chats)";
   case "updates"->"(?:التحديثات|الحالات|updates|status)";
   case "tools"->"(?:الادوات|ادوات الاعمال|tools)";
   default->"(?!)";
  };
  return tail.matches("^(?:انتقل(?: الى| الي| ل| على| علي| ع)?|روح(?: على| علي| ع| ل)?|افتح|فوت(?: على| علي| ع| ل)?|ارجع(?: الى| الي| ل| ع)?|go to|open|switch to) ?"+label+"$")||
   tail.matches("^(?:انتقل|روح|ارجع) ل"+label+"$");
 }
 static boolean allowed(String raw,V3TaskPlan plan){
  if(raw==null||plan==null)return false;
  raw=NamaAddress.command(raw);
  List<V3TaskPlan.Step> steps=plan.steps();
  int start="open_chat".equals(steps.get(0).action())?1:0;
  if(steps.size()<start+2||steps.size()>start+3)return false;
  V3TaskPlan.Step write=steps.get(start),send=steps.get(start+1),next=steps.size()==start+3?steps.get(start+2):null;
  if(!"write".equals(write.action())||!"send_current".equals(send.action())||
     (next!=null&&!List.of("tab","back").contains(next.action())))return false;
  String wanted=words(write.value());
  if(wanted.isEmpty())return false;
  Matcher action=WRITE.matcher(raw);
  while(action.find()){
   String before=raw.substring(0,action.start());
   if(start==0&&!((command(before)+" ").trim().isEmpty()||(command(before)+" ").matches("^"+FILLER+"$")))continue;
   if(start==1&&!opening(before,steps.get(0).value()))continue;
   String remainder=raw.substring(action.end()).trim(),after;
   if(remainder.isEmpty())continue;
   char first=remainder.charAt(0);
   if(first=='"'||first=='«'||first=='“'){
    char close=first=='«'?'»':first=='“'?'”':'"';
    int end=remainder.indexOf(close,1);
    if(end<0||!words(remainder.substring(1,end)).equals(wanted))continue;
    after=command(remainder.substring(end+1));
   }else{
    String body=words(remainder);
    if(!body.startsWith(wanted+" "))continue;
    after=command(body.substring(wanted.length()+1));
   }
   Matcher explicit=SEND.matcher(after);
   if(!explicit.find())continue;
   if(suffix(after.substring(explicit.end()),next))return true;
  }
  return false;
 }
}
