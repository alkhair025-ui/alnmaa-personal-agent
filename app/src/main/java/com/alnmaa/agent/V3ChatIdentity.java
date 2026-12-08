package com.alnmaa.agent;
import java.text.Normalizer;
/** Conservative display-title equality, not proof of a globally unique recipient. */
final class V3ChatIdentity {
 static String key(String raw){
  if(raw==null)return "";
  String value=Normalizer.normalize(raw,Normalizer.Form.NFC)
   .replaceAll("[\\u200e\\u200f\\u061c\\u202a-\\u202e\\u2066-\\u2069]","");
  StringBuilder b=new StringBuilder();
  for(int i=0;i<value.length();i++){
   char ch=value.charAt(i);int digit=Character.digit(ch,10);
   b.append(digit>=0?(char)('0'+digit):ch);
  }
  return b.toString().replaceAll("[\\s\\p{Z}]+"," ").trim();
 }
 static boolean exact(String actual,String requested){
  String a=key(actual),b=key(requested);
  return !a.isEmpty()&&a.equals(b);
 }
}
