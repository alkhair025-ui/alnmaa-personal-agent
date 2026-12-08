package com.alnmaa.agent;

import java.util.regex.Pattern;
import java.util.regex.Matcher;

/** Optional conversational address, not a wake word or an action authorization.
 * Remove only the exact leading name and its separator for intent checks;
 * never change dictated content, recipients, or the archived utterance. */
final class NamaAddress {
 private static final Pattern ADDRESS=Pattern.compile("(?iu)^\\s*(?:يا\\s+)?(?:نما|NAMA)(?=$|[\\s،,.:!؟?؛;：])[\\s،,.:!؟?؛;：]*");
 private NamaAddress(){}
 static String command(String raw){
  if(raw==null)return "";
  Matcher match=ADDRESS.matcher(raw);
  return match.find()?raw.substring(match.end()):raw;
 }
 static boolean hasCommandText(String raw){return !command(raw).trim().isEmpty();}
}
