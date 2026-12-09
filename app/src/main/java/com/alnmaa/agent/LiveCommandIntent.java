package com.alnmaa.agent;
import java.util.*;
import java.util.regex.*;
import java.text.Normalizer;

/** Explicit local send commands, independent of the model. Never infer a
 * recipient or execute a partial transcription. Preserve literal message text. */
final class LiveCommandIntent {
 private static final String PREFIX="(?:(?:لو سمحت|ممكن|طيب)\\s+)*";
 private static final String SEND="(?:[اأإآ]?بعت|[اأإآ]?بعث|[اأإآ]رسل|بعت|send)";
 private static final Pattern DIRECT=Pattern.compile("^"+PREFIX+SEND+"(?:له|لها|لي)?\\s+(?:رسالة|رساله|مسج|message)(?=\\s|[:：،,]|$)(\\s*[:：]\\s*|\\s*[،,]\\s*|\\s+)?(.*)$",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE|Pattern.DOTALL);
 private static final Pattern TEXT_MARKER=Pattern.compile("^(?:نصها|محتواها|text)\\s*[:：،,]?\\s+",Pattern.CASE_INSENSITIVE);
 private static final Set<String> CURRENT=new HashSet<>(Arrays.asList(
  "ابعته","ابعتها","ابعت الرساله","ابعثها","ابعث الرساله","ارسلها","ارسله","ارسل الرساله","اضغط ارسال","اضغط زر الارسال","اضغط علي زر الارسال","اضغط علي زر ارسال","اضغط علي الارسال","اضغط علي ارسال","اكبس ارسال","اكبس زر الارسال","اكبس علي زر الارسال","ابعت","ابعث","ارسل","بعت","ارسل الرساله المكتوبه","send","send it","send the message","ابعتلي ياها","ابعتله ياها","ابعتلها ياها","ابعتا","ابعتهاله","ارسللي ياها","بعتها","ارسل","دزها"));
 static String norm(String s){
  if(s==null)return "";
  return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}+","")
    .replace('ة','ه').replace('ى','ي').replace("ـ","")
    .toLowerCase(Locale.ROOT).replaceAll("[،,.!؟?]+"," ").replaceAll("\\s+"," ").trim();
 }
 static boolean currentSend(String raw){
  // A question or mixed utterance is not authorization to send.
  if(raw==null||raw.indexOf('?')>=0||raw.indexOf('؟')>=0||
     raw.matches("(?s).*[;؛\"«»“”\\p{Cntrl}].*"))return false;
  raw=NamaAddress.actionClause(raw);
  String n=norm(raw).replaceFirst("^(?:لو سمحت |ممكن |طيب |تمام |يلا |هلا |هلق |كذا خلي نشوف |خلي نشوف |خلينا نشوف |خليني شوف )+","").replaceFirst(" (?:لو سمحت|هلا)$","").trim();
  return CURRENT.contains(n)||LiveDirectNavigation.sendButton(raw);
 }
 static boolean directSend(String raw){return DIRECT.matcher(NamaAddress.command(raw).trim()).matches();}
 static boolean sendRequest(String raw){return currentSend(raw)||directSend(raw);}
 /** null means not a direct send; empty means missing/ambiguous content. */
 static String directText(String raw){
  if(raw==null)return null;
  Matcher m=DIRECT.matcher(NamaAddress.command(raw).trim());if(!m.matches())return null;
  String separator=m.group(1),text=m.group(2).trim();
  Matcher marker=TEXT_MARKER.matcher(text);
  if(marker.find())text=text.substring(marker.end()).trim();
  else if(separator==null||(!separator.contains(":")&&!separator.contains("："))){
   String n=norm(text);
   // A recipient-qualified command is not a current-chat literal.
   if(n.matches("^(?:ل\\S+|ل|الي|الى|إلى|to|علي|على)(?:\\s.*)?$")||n.startsWith("واتساب ")||n.startsWith("whatsapp "))return "";
  }
  return text.length()>1000?"":text;
 }
 static boolean actionLike(String raw){
  raw=NamaAddress.command(raw);
  if(sendRequest(raw)||LiveFastCommand.parse(raw)!=null)return true;
  String n=norm(raw).replaceFirst("^(?:لو سمحت |ممكن |طيب )+","");
  return n.matches("^(?:افتح|افتحلي|فتح|ادخل|ادخللي|دخل|فوت|فوتلي|اطلع|ارجع|روح|اكتب|اكتبلي|اكتبله|كتب|جهز|جهزلي|حط|حطلي|ضيف|ضيفلي|اضف|زيد|كمل|اضغط|اكبس|حدد|اختار|اختر|سكر|وقف|شغل|امسح|احذف|ابعت|ابعث|ارسل|بعت|open|write|type|append|click|go back|send|scroll|select|choose)(?:\\s.*)?$");
 }
 static boolean noSpeechForTool(String name){
  return !Arrays.asList("get_device_time","get_media_volume","get_battery_status","recent_action_receipts","recipient_review_status","inspect_current_screen","get_execution_context").contains(name);
 }
}
