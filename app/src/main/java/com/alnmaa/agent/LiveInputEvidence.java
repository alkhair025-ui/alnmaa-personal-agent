package com.alnmaa.agent;
/** Input transcription and tool calls may arrive independently. A tool call
 * alone or assistant-generated text is never evidence of a user request. */
final class LiveInputEvidence {
 private boolean audioEvidence;
 void observe(String text,boolean hasFinished,boolean finished){
  if(hasFinished&&!finished){audioEvidence=false;return;}
  if((text!=null&&!text.trim().isEmpty())||(hasFinished&&finished))audioEvidence=true;
 }
 boolean ready(boolean explicitlyClosed,boolean truncated,String text){
  return !truncated&&(explicitlyClosed||audioEvidence)&&text!=null&&!text.trim().isEmpty();
 }
 void reset(){audioEvidence=false;}
}
