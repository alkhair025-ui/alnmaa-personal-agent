package com.alnmaa.agent;

import android.content.*;
import android.app.KeyguardManager;
import android.os.Bundle;
import android.service.voice.VoiceInteractionSession;
import android.service.voice.VoiceInteractionSessionService;
import android.view.View;
import android.widget.*;

/** Native assistant window. No assist data, screenshots or background mic are read. */
public class AgentSessionService extends VoiceInteractionSessionService {
 @Override public VoiceInteractionSession onNewSession(Bundle args){return new Session(this);}
 static class Session extends VoiceInteractionSession {
  static Session current;
  private boolean shown;
  private TextView status;
  Session(Context c){super(c);}
  @Override public View onCreateContentView(){
   LinearLayout root=new LinearLayout(getContext());
   root.setOrientation(LinearLayout.VERTICAL);root.setPadding(32,24,32,24);
   root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
   status=new TextView(getContext());status.setText("مساعد النماء");status.setTextSize(22);root.addView(status);
   Button speak=new Button(getContext());speak.setText("افتح المحادثة المباشرة");speak.setOnClickListener(v->openVoice());root.addView(speak);
   Button stop=new Button(getContext());stop.setText("إيقاف وإغلاق");stop.setOnClickListener(v->{getContext().stopService(new Intent(getContext(),LiveVoiceService.class));close();});root.addView(stop);
   return root;
  }
  @Override public void onShow(Bundle args,int flags){
   super.onShow(args,flags);shown=true;current=this;
   if(status!=null)status.setText("مساعد النماء — جاهز للاستماع");
   openVoice();
  }
  private void openVoice(){
   KeyguardManager guard=getContext().getSystemService(KeyguardManager.class);
   if(!shown||guard==null||guard.isKeyguardLocked()){if(status!=null)status.setText("افتح قفل الهاتف أولاً.");return;}
   try{
    Intent i=new Intent(getContext(),LiveVoiceActivity.class).putExtra("assistant_shortcut",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
    startAssistantActivity(i);
   }catch(Exception e){if(status!=null)status.setText("تعذر فتح الجلسة؛ جرّب زر Alnmaa Live.");}
  }
  void close(){shown=false;finish();}
  @Override public void onHide(){shown=false;if(current==this)current=null;NativeAssistActivity.cancelFromSystem();super.onHide();}
  @Override public void onDestroy(){shown=false;if(current==this)current=null;NativeAssistActivity.cancelFromSystem();super.onDestroy();}
  @Override public void onLockscreenShown(){close();}
 }
}
