package com.alnmaa.agent;

/** Playback-only decision. This does not grant permission to execute a tool.
 * A typed turn is current user input even in a voice session. */
final class V3DialogueRelease {
 private V3DialogueRelease(){}
 private static boolean present(String input){return input!=null&&!input.trim().isEmpty();}
 static boolean closedQuestion(String input,boolean finished,boolean truncated,boolean question){
  return finished&&!truncated&&question&&present(input);
 }
 /** Early release is limited to the explicit speech-only dialogue trial. */
 static boolean trialReply(boolean trial,String typed,String spoken,boolean truncated,boolean actionLike,boolean unverifiedCompletionClaim){
  return trial&&!present(typed)&&present(spoken)&&!truncated&&!actionLike&&!unverifiedCompletionClaim;
 }
 /** Generation completion is only a playback boundary, never action authorization. */
 static boolean generatedReply(boolean generated,boolean interrupted,String typed,String spoken,boolean inputReady,
      boolean truncated,boolean actionLike,boolean actionPending,boolean hasOutputText,boolean hasAudio,
      boolean unverifiedCompletionClaim){
  return generated&&!interrupted&&inputReady&&!truncated&&present(typed)!=present(spoken)&&
    !actionLike&&!actionPending&&hasOutputText&&hasAudio&&!unverifiedCompletionClaim;
 }
 static boolean completedReply(String typed,String spoken,boolean unverifiedCompletionClaim){
  return !unverifiedCompletionClaim&&(present(typed)||present(spoken));
 }
}
