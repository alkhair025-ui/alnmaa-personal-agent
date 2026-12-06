package com.alnmaa.agent;

import android.os.Bundle;

/** Explicit review handoff; never executes a model-suggested command automatically. */
public final class LiveTaskActivity extends MainActivity {
 @Override public void onCreate(Bundle b){
  super.onCreate(b);
  if(b==null){
   String command=getIntent().getStringExtra("command");
   if(command!=null&&!command.isEmpty()&&command.length()<=600){input.setText(command);String app=AppNameMatcher.simpleOpen(command);if(!app.isEmpty()){getWindow().getDecorView().post(()->{if(!isFinishing()&&!isDestroyed())openNamedApp(app,true);});}else say("راجع الأمر المقترح ثم اضغط نفّذ بالذكاء الاصطناعي.");}
  }
 }
 @Override void onActionLaunched(){finish();}
}
