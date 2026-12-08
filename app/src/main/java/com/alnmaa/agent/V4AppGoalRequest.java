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
