package com.alnmaa.agent;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ScrollView;

/** Follow the newest chat content after measurement, without moving input focus.
 *  A deliberate scroll into older messages pauses following until the bottom is reached.
 */
final class ChatHistoryScroll extends ScrollView {
 private boolean followLatest=true,touching=false,layingOut=false;
 ChatHistoryScroll(Context context){super(context);}
 private int bottomY(){
  View child=getChildAt(0);
  if(child==null)return 0;
  return Math.max(0,child.getBottom()+getPaddingBottom()-getHeight());
 }
 private boolean nearBottom(){
  int threshold=Math.round(48*getResources().getDisplayMetrics().density);
  return bottomY()-getScrollY()<=threshold;
 }
 void followLatest(){
  followLatest=true;
  requestLayout();
 }
 @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
  layingOut=true;
  try{
   super.onLayout(changed,l,t,r,b);
   if(followLatest&&!touching)scrollTo(0,bottomY());
  }finally{layingOut=false;}
 }
 @Override public boolean dispatchTouchEvent(MotionEvent event){
  int action=event.getActionMasked();
  if(action==MotionEvent.ACTION_DOWN){touching=true;followLatest=false;}
  boolean consumed=super.dispatchTouchEvent(event);
  if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
   touching=false;followLatest=nearBottom();
  }
  return consumed;
 }
 @Override protected void onScrollChanged(int l,int t,int oldl,int oldt){
  super.onScrollChanged(l,t,oldl,oldt);
  if(!layingOut&&!touching)followLatest=nearBottom();
 }
}
