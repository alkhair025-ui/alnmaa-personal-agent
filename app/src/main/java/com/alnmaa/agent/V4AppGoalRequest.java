package com.alnmaa.agent;

import java.util.regex.*;

/** A first offline, explicit app + page request. The app and page are literal
 * user-supplied names; the screen goal runner decides the actual UI steps.
 * No package-specific command list and no parsing of screen/model instructions. */
final class V4AppGoalRequest {
 final String app,goal;
 private V4AppGoalRequest(String app,String goal){this.app=app;this.goal=goal;}
 private static final String AOPEN="(?:افتح(?:لي| لي)?|فتاح|شغل(?:لي| لي)?)";
 private static final String PAGE="(?:افتح(?:لي| لي)?|(?:روح(?:لي| لي)?|ادخل(?:لي| لي)?|فوت(?:لي| لي)?)\\s+(?:على|ع|الى))";
 private static final Pattern AR=Pattern.compile("^(?:(?:لو سمحت|طيب|يلا)\\s+)*"+AOPEN+
  "\\s+(?:(?:تطبيق|برنامج)\\s+)?(.{2,100}?)\\s+(?:و(?:\\s*بعدين\\s+|\\s*بعدها\\s+|\\s*)|بعدين\\s+|ثم\\s+|بعدها\\s+)"+PAGE+"\\s+(.{1,120})$");
 private static final Pattern EN=Pattern.compile("^(?:please\\s+)?(?:open|launch)\\s+(?:the\\s+)?(.{2,100}?)\\s+(?:and\\s+(?:then\\s+)?|then\\s+)(?:open|go to)\\s+(.{1,120})$",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
 private static final Pattern EXTRA=Pattern.compile("(?:^|\\s)(?:وبعدين|بعدين|وبعدها|بعدها|ثم|وافتح|افتح|واروح|وروح|روح|وشغل|شغل|واكتب|اكتب|وابعت|ابعت|وارسل|ارسل|واحذف|احذف|وانشر|انشر|and|then|send|write|delete|open|launch|publish)(?:\\s|$)",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
 private static final Pattern FOREGROUND=Pattern.compile(
  "^(?:(?:لو سمحت|طيب|يلا|ممكن|please)\\s+)*(?:(?:[اأإ]فتح(?:لي| لي)?|فتاح|روح(?:لي| لي)?|فوت(?:لي| لي)?|[اأإ]دخل(?:لي| لي)?|انتقل)(?:\\s+(?:على|علي|ع|الى|إلى|ل))?\\s+(?:صفحة|صفحه|قسم|تبويب)|(?:open|go to)\\s+(?:the\\s+)?(?:page|section|tab))\\s+(.{1,120})$",
  Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
 private static final Pattern TAB=Pattern.compile(
  "^(?:(?:لو سمحت|طيب|يلا|ممكن|please)\\s+)*(?:(?:[اأإ]فتح(?:لي| لي)?|فتاح|روح(?:لي| لي)?|فوت(?:لي| لي)?|[اأإ]دخل(?:لي| لي)?|انتقل|اضغط|اكبس)(?:\\s+(?:على|علي|ع|الى|إلى|ل))?\\s+(?:ال)?تبويب|(?:open|go to|switch to)\\s+(?:the\\s+)?tab)\\s+(.{1,120})$",
  Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
 /** An explicit named page, not an app launch or inferred chat recipient.
  * Retain the literal spelling; do not infer a target from history or screen.
  * The host independently checks the foreground, permission and label. */
 static String foregroundPage(V4RequestInput input,boolean closed,boolean live){
  return foregroundTarget(input,closed,live,FOREGROUND);
 }
 static String foregroundTab(V4RequestInput input,boolean closed,boolean live){
  return foregroundTarget(input,closed,live,TAB);
 }
 private static String foregroundTarget(V4RequestInput input,boolean closed,boolean live,Pattern pattern){
  if(input==null||!input.ready()||!closed||!live)return "";
  String raw=NamaAddress.command(input.text).trim();
  if(raw.isEmpty()||raw.length()>220||raw.matches("(?s).*[\\p{Cntrl}؟?؛;،,\\\"«»].*"))return "";
  Matcher match=pattern.matcher(raw.replaceFirst("[.!]+$","").trim());
  if(!match.matches())return "";
  String name=match.group(1).trim();
  String folded=name.replaceAll("[\\p{M}\\u0640]","").replace('أ','ا').replace('إ','ا').replace('آ','ا').replace('ة','ه').replace('ى','ي');
  if(name.isEmpty()||!name.codePoints().anyMatch(Character::isLetter)||EXTRA.matcher(folded).find()||
     folded.contains(" و ")||folded.matches("(?iu).*(?:^|\\s)(?:لا|بدون|وبعد|وابعث|ابعث|ارسال|اضغط|اكبس|وانتقل|انتقل|انزل|مرر|وحدد|حدد|واغلق|اغلق|ارسلها|وابعتها|send|click|tap|scroll|submit|confirm|without|not)(?:\\s|$).*")||
     folded.matches("(?iu)^(?:هاي|هذي|هذه|هذا|نفس(?: .*)?|السابقه|السابق|اللي قبل|there|it|this|that|previous(?: .*)?)$"))return "";
  return name;
 }
 static V4AppGoalRequest parse(String raw){
  if(raw==null||raw.length()>300||raw.matches("(?s).*[\\p{Cntrl}؟?؛;،,].*"))return null;
  String text=NamaAddress.command(raw).trim().replaceAll("[\\p{M}\\u0640]","")
   .replace('أ','ا').replace('إ','ا').replace('آ','ا').replaceAll("\\s+"," ").replaceFirst("[.!]+$","");
  Matcher m=AR.matcher(text);
  if(!m.matches()){m=EN.matcher(text);if(!m.matches())return null;}
  String app=m.group(1).trim(),goal=m.group(2).trim();
  if(app.isEmpty()||goal.isEmpty()||EXTRA.matcher(app).find()||EXTRA.matcher(goal).find()||
     app.length()>100||goal.length()>120||goal.contains(" و "))return null;
  return new V4AppGoalRequest(app,goal);
 }
}
