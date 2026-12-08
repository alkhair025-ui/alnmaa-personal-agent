package com.alnmaa.agent;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Append-only text policy. Existing characters are preserved. A local keyed
 * fingerprint binds the raw field and hint state to a single observation;
 * neither text nor fingerprint belongs in model-visible screen descriptions. */
final class V4DraftText {
 static final int MAX_TEXT=16000,MAX_DRAFT=64000;
 static boolean validRequest(String addition){return addition!=null&&!addition.trim().isEmpty()&&addition.length()<=MAX_TEXT;}
 static String merge(String before,String addition){
  if(before==null||before.length()>MAX_DRAFT||!validRequest(addition))return null;
  if(before.isEmpty())return addition;
  char last=before.charAt(before.length()-1),first=addition.charAt(0);
  boolean separator=!Character.isWhitespace(last)&&!Character.isWhitespace(first)&&
   ",.،؛;:!?؟)]}".indexOf(first)<0;
  if((long)before.length()+addition.length()+(separator?1:0)>MAX_DRAFT)return null;
  return before+(separator?" ":"")+addition;
 }
 static boolean withinLimit(String combined,int max){return combined!=null&&combined.length()<=MAX_DRAFT&&(max<0||combined.length()<=max);}
 static String fingerprint(byte[] key,String raw,boolean hint){
  if(key==null||key.length<16||raw==null||raw.length()>MAX_DRAFT)return "";
  try{
   MessageDigest d=MessageDigest.getInstance("SHA-256");
   d.update(key);d.update((byte)(hint?1:0));
   // Preserve exact UTF-16 code units, including unusual surrogate sequences.
   for(int i=0;i<raw.length();i++){char c=raw.charAt(i);d.update((byte)(c>>>8));d.update((byte)c);}
   byte[] hash=d.digest();char[] hex="0123456789abcdef".toCharArray(),out=new char[64];
   for(int i=0;i<hash.length;i++){int b=hash[i]&255;out[i*2]=hex[b>>>4];out[i*2+1]=hex[b&15];}
   return new String(out);
  }catch(NoSuchAlgorithmException impossible){return "";}
 }
 private V4DraftText(){}
}
