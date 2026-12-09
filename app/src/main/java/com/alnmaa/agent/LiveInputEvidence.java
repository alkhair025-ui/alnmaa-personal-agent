package com.alnmaa.agent;
/** Input transcription and tool calls may arrive independently. A tool call
 * alone or assistant-generated text is never evidence of a user request. */
final class LiveInputEvidence {
 private boolean audioEvidence,explicitUnfinished,conflicted;
 // Conservative fallback thresholds, not a second VAD or evidence of actual
 // acoustic silence. Use only after a provider turnComplete notification.
 static final long MIN_TEXT_STABLE_MS=450,MIN_VOICE_QUIET_MS=650;
 void observe(String text,boolean hasFinished,boolean finished){
  if(hasFinished)explicitUnfinished=!finished;
  else if(text!=null&&!text.trim().isEmpty())explicitUnfinished=false;
  if(hasFinished&&!finished){audioEvidence=false;return;}
  if((text!=null&&!text.trim().isEmpty())||(hasFinished&&finished))audioEvidence=true;
 }
 boolean ready(boolean explicitlyClosed,boolean truncated,String text){
  return !truncated&&!conflicted&&(explicitlyClosed||audioEvidence)&&text!=null&&!text.trim().isEmpty();
 }
 /** The provider already closed this input; do not let subsequent text
  * authorize an action in the same turn. Preserve it for display/QA only. */
 void lateText(){conflicted=true;}
 boolean conflicted(){return conflicted;}
 /** Missing final marker is recoverable only for a clean, completed provider
  * turn, exact local non-destructive navigation and independently stable input.
  * Never use this as authorization for a send, write or arbitrary click. */
 boolean completedNavigation(boolean completed,boolean interrupted,boolean voiceAllowed,
    boolean typed,boolean truncated,String text,long now,long lastText,long lastVoice){
  return completed&&!interrupted&&voiceAllowed&&!typed&&!explicitUnfinished&&ready(false,truncated,text)&&
    lastText>0&&lastVoice>0&&lastVoice<=lastText&&now>=lastText&&
    now-lastText>=MIN_TEXT_STABLE_MS&&now-lastVoice>=MIN_VOICE_QUIET_MS;
 }
 void reset(){audioEvidence=false;explicitUnfinished=false;conflicted=false;}
}
