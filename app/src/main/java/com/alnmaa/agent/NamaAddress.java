package com.alnmaa.agent;

import java.util.regex.Pattern;
import java.util.regex.Matcher;

/** Optional conversational address, not a wake word or an action authorization.
 * Remove only the exact leading name and its separator for intent checks;
 * never change dictated content, recipients, or the archived utterance. */
final class NamaAddress {
 private static final Pattern ADDRESS=Pattern.compile("(?iu)^\\s*(?:يا\\s+)?(?:نما|NAMA)(?=$|[\\s،,.:!؟?؛;：])[\\s،,.:!؟?؛;：]*");
 // Only explicit leading conversational separators. Never search later
 // sentences for a command or strip arbitrary text, quoted dictation or negation.
 private static final Pattern LEADING_FILLER=Pattern.compile(
   "(?iu)^\\s*(?:(?:[اأإآ]هل[ا\\p{M}]*|مرحبا[\\p{M}]*|hello|hi)\\s*[.!،,]+\\s*|(?:طيب|تمام|يلا|لو سمحت|please)\\s*[،,]+\\s*)");
 private NamaAddress(){}
 static String command(String raw){
  if(raw==null)return "";
  Matcher match=ADDRESS.matcher(raw);
  return match.find()?raw.substring(match.end()):raw;
 }
 /** Intent-only projection. The original transcript and literal arguments
  * are unchanged. At most two explicitly separated leading fillers. */
 static String actionClause(String raw){
  String s=command(raw);
  if(s.indexOf('?')>=0||s.indexOf('؟')>=0)return s;
  for(int i=0;i<2;i++){
   Matcher m=LEADING_FILLER.matcher(s);
   if(!m.find())break;
   s=s.substring(m.end());
  }
  return s;
 }
 static boolean hasCommandText(String raw){return !command(raw).trim().isEmpty();}
}
