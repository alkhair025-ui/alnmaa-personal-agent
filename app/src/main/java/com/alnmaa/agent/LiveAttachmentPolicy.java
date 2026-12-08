package com.alnmaa.agent;
import java.util.*;
import java.text.Normalizer;

/** No fuzzy or ordinal file selection. Only exact visible filename (or a
 * unique basename) and a recipient-bound, short-lived attachment flow. */
final class LiveAttachmentPolicy {
 static final String WA="com.whatsapp.w4b";
 static final long TTL=90000;
 static boolean pickerPackage(String pkg){
  return Arrays.asList(WA,"com.android.documentsui","com.google.android.documentsui","com.google.android.providers.media.module","com.android.providers.media.module").contains(pkg);
 }
 static String fileNorm(String raw){
  if(raw==null)return "";
  return Normalizer.normalize(raw.trim(),Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
    .replaceAll("[\\u200e\\u200f\\u202a-\\u202e\\u2066-\\u2069]","");
 }
 static boolean validName(String name){
  return name!=null&&!name.trim().isEmpty()&&name.length()<=160&&!name.contains("/")&&!name.contains("\\")&&!name.contains("\n")&&!name.contains("\r")
   &&!Arrays.asList("الصوره","الصورة","ملف","الملف","هذه","هاي","هذي","هدا","هذا","اخر صوره","آخر صورة","latest","first","last","image","file").contains(LiveCommandIntent.norm(name));
 }
 static boolean matchesName(String requested,String actual){
  if(!validName(requested)||!validName(actual))return false;
  String a=fileNorm(actual),q=fileNorm(requested);
  if(q.equals(a))return true;
  int dot=a.lastIndexOf('.');
  return q.indexOf('.')<0&&dot>0&&q.equals(a.substring(0,dot));
 }
 static boolean exactLabel(String actual,String... allowed){
  String n=LiveCommandIntent.norm(actual);if(n.isEmpty())return false;
  for(String label:allowed)if(n.equals(LiveCommandIntent.norm(label)))return true;
  return false;
 }
 static boolean live(String scope,String remembered,long now,long until){return scope!=null&&!scope.isEmpty()&&scope.equals(remembered)&&now<until;}
 static boolean headerMatches(String expected,String current){return expected!=null&&!expected.isEmpty()&&expected.equals(current);}
}
