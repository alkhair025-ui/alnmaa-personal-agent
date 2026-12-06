package com.alnmaa.agent;

import android.service.voice.VoiceInteractionService;
import android.service.voice.VoiceInteractionSession;

/** System-selected assistant, not an always-recording service. */
public class AgentVoiceService extends VoiceInteractionService {
 @Override public void onReady(){
  super.onReady();
  setDisabledShowContext(VoiceInteractionSession.SHOW_WITH_ASSIST|VoiceInteractionSession.SHOW_WITH_SCREENSHOT);
 }
}
