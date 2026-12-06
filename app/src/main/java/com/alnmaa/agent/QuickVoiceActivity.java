package com.alnmaa.agent;

import android.os.Bundle;

/** Opens the system's visible one-shot speech UI when explicitly invoked. */
public class QuickVoiceActivity extends MainActivity {
 private boolean launched;
 @Override public void onCreate(Bundle state){
  super.onCreate(state);launched=state!=null;
 }
 @Override protected void onResume(){
  super.onResume();
  if(!launched){
   launched=true;
   getWindow().getDecorView().post(()->{if(!isFinishing()&&!isDestroyed())requestVoice();});
  }
 }
}
