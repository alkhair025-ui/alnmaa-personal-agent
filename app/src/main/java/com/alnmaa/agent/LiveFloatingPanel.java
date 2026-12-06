package com.alnmaa.agent;

import android.content.Context;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;

/** Optional, visible session controls. Does not inspect or interact with other apps. */
final class LiveFloatingPanel {
 private final Context context;
 private final WindowManager windows;
 private final BooleanSupplier usable;
 private final Function<String,Boolean> send;
 private final Runnable stop;
 private final Supplier<String> latestAction;
 private View window;

 LiveFloatingPanel(Context context,BooleanSupplier usable,Function<String,Boolean> send,Runnable stop,Supplier<String> latestAction){
  this.context=context;
  this.windows=context.getSystemService(WindowManager.class);
  this.usable=usable;this.send=send;this.stop=stop;this.latestAction=latestAction;
 }
 private int dp(int n){return Math.round(n*context.getResources().getDisplayMetrics().density);}
 boolean showing(){return window!=null&&Settings.canDrawOverlays(context);}
 boolean show(){return showing()||render(false);}
 void hide(){
  View previous=window;window=null;
  if(previous!=null&&windows!=null)try{windows.removeViewImmediate(previous);}catch(RuntimeException ignored){}
 }
 private Button button(String label,Runnable action){
  Button b=new Button(context);
  b.setText(label);b.setAllCaps(false);b.setOnClickListener(v->action.run());
  return b;
 }
 private boolean render(boolean expanded){
  hide();
  if(windows==null||!usable.getAsBoolean()||!Settings.canDrawOverlays(context))return false;
  LinearLayout panel=new LinearLayout(context);
  panel.setOrientation(LinearLayout.VERTICAL);panel.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
  panel.setPadding(dp(6),dp(6),dp(6),dp(6));
  GradientDrawable background=new GradientDrawable();
  background.setColor(0xffeff5f2);background.setCornerRadius(dp(16));background.setStroke(dp(1),0xff124739);
  panel.setBackground(background);
  if(!expanded){
   Button live=button("Live",()->render(true));live.setContentDescription("فتح لوحة النماء المباشرة");
   panel.addView(live);
  }else{
   TextView title=new TextView(context);title.setText("النماء Live — المحادثة مستمرة");
   title.setTextColor(0xff124739);title.setTextSize(16);panel.addView(title);
   TextView receipt=new TextView(context);receipt.setText(latestAction.get());receipt.setTextColor(0xff124739);receipt.setTextSize(13);panel.addView(receipt);
   EditText input=new EditText(context);input.setHint("اكتب للمساعد");input.setTextSize(16);
   input.setMaxLines(3);input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(1000)});
   panel.addView(input,new LinearLayout.LayoutParams(-1,-2));
   panel.addView(button("إرسال",()->{
    String text=input.getText().toString().trim();
    if(text.isEmpty())return;
    if(!usable.getAsBoolean()){hide();return;}
    if(Boolean.TRUE.equals(send.apply(text))){input.setText("");if(usable.getAsBoolean())render(false);else hide();}
    else Toast.makeText(context,"لم يُرسل الطلب؛ تحقق من الاتصال.",Toast.LENGTH_SHORT).show();
   }));
   LinearLayout row=new LinearLayout(context);row.setOrientation(LinearLayout.HORIZONTAL);
   row.addView(button("طي",()->render(false)),new LinearLayout.LayoutParams(0,-2,1));
   row.addView(button("إخفاء",this::hide),new LinearLayout.LayoutParams(0,-2,1));
   panel.addView(row);
   panel.addView(button("إيقاف المحادثة",stop));
  }
  int flags=WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL|WindowManager.LayoutParams.FLAG_SECURE;
  if(!expanded)flags|=WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
  int width=expanded?Math.max(dp(180),Math.min(dp(310),context.getResources().getDisplayMetrics().widthPixels-dp(24))):WindowManager.LayoutParams.WRAP_CONTENT;
  WindowManager.LayoutParams params=new WindowManager.LayoutParams(width,WindowManager.LayoutParams.WRAP_CONTENT,
    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,flags,PixelFormat.TRANSLUCENT);
  params.gravity=Gravity.TOP|Gravity.END;params.x=dp(6);params.y=dp(72);
  params.softInputMode=WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;
  try{windows.addView(panel,params);window=panel;return true;}
  catch(RuntimeException e){window=null;return false;}
 }
}
