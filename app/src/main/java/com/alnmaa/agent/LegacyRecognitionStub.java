package com.alnmaa.agent;

import android.content.Intent;
import android.speech.RecognitionService;
import android.speech.SpeechRecognizer;

/** Compatibility metadata only. On Android 12+ the assistant does not select this recognizer.
 * No audio is collected by this service. */
public class LegacyRecognitionStub extends RecognitionService {
 @Override protected void onStartListening(Intent intent,Callback listener){
  try{listener.error(SpeechRecognizer.ERROR_CLIENT);}catch(Exception ignored){}
 }
 @Override protected void onStopListening(Callback listener){}
 @Override protected void onCancel(Callback listener){}
}
