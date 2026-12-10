package com.alnmaa.agent;

/** Immutable input provenance for the local action boundary. Both input modes
 * use the same execution policy after source checks. Conversation can continue
 * even when overlapping text/audio cannot authorize a mutation. */
final class V4RequestInput {
 enum Source { NONE, TYPED, VOICE, MIXED }
 final Source source;
 final String text;
 private final boolean ready;
 private V4RequestInput(Source source,String text,boolean ready){
  this.source=source;this.text=text;this.ready=ready;
 }
 static V4RequestInput capture(String typed,String spoken,boolean textOnly,boolean closed,
     boolean truncated,boolean audioEvidence,boolean voiceAllowed){
  String t=typed==null?"":typed.trim(),v=spoken==null?"":spoken.trim();
  if(!t.isEmpty()&&!v.isEmpty())return new V4RequestInput(Source.MIXED,"",false);
  if(!t.isEmpty())return new V4RequestInput(Source.TYPED,t,closed&&!truncated);
  if(!v.isEmpty())return new V4RequestInput(Source.VOICE,v,!textOnly&&!truncated&&voiceAllowed&&(closed||audioEvidence));
  return new V4RequestInput(Source.NONE,"",false);
 }
 boolean ready(){return ready&&NamaAddress.hasCommandText(text);}
 /** Same deterministic fast lane for an explicit, uniquely resolvable app
  * request; the caller separately checks installed identity and local consent.
  * Do not use a partial voice transcript, even if the model proposes a tool. */
 String launchQuery(boolean closed){
  return ready()&&closed?AppNameMatcher.typedOpen(text):"";
 }
 /** Live sometimes omits a final-transcript marker. Only an evidenced turn
  * with a settled transcript and no newer speech-energy frame can substitute. */
 boolean launchSettled(boolean closed,long transcriptAt,long energyAt,long now){
  if(!ready())return false;
  if(source==Source.TYPED||closed)return true;
  return transcriptAt>0&&now-transcriptAt>=450&&energyAt<=transcriptAt&&
   (energyAt<=0||now-energyAt>=650);
 }
}
