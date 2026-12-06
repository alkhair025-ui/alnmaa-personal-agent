package com.alnmaa.agent;

import android.content.Intent;
import android.os.Bundle;
import android.app.KeyguardManager;

/** Activity hosted by the native assistant layer, using the existing command engine. */
public class NativeAssistActivity extends MainActivity {
 static NativeAssistActivity active;
 private boolean fresh;
 @Override public void onCreate(Bundle state){
  super.onCreate(state);active=this;fresh=state==null;
 }
 @Override protected void onNewIntent(Intent intent){
  super.onNewIntent(intent);setIntent(intent);if(!speechPending)fresh=true;
 }
 @Override protected void onResume(){
  super.onResume();
  if(!fresh)return;fresh=false;
  KeyguardManager guard=getSystemService(KeyguardManager.class);
  if(guard==null||guard.isKeyguardLocked()){stopAssistant();return;}
  resetAssistantCommand();
  getWindow().getDecorView().post(()->{if(!isFinishing()&&!isDestroyed())requestVoice();});
 }
 @Override void onActionLaunched(){
  // End this visible turn. Reinvoking the system assistant begins a fresh turn.
  resetAssistantCommand();
  finish();
  AgentSessionService.Session session=AgentSessionService.Session.current;
  if(session!=null)session.close();
 }
 @Override void stopAssistant(){
  super.stopAssistant();
  finish();
  AgentSessionService.Session session=AgentSessionService.Session.current;
  if(session!=null)session.close();
 }
 static void cancelFromSystem(){
  NativeAssistActivity a=active;
  if(a!=null&&!a.isFinishing()){
   a.resetAssistantCommand();
   if(a.speechPending){a.speechPending=false;a.finishActivity(9);}
   a.finish();
  }
 }
 @Override public void onBackPressed(){stopAssistant();}
 @Override protected void onDestroy(){if(active==this)active=null;super.onDestroy();}
}
