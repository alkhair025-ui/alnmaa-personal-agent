package com.alnmaa.agent;

import android.os.Build;
import android.view.accessibility.AccessibilityNodeInfo;

/** Session-local layout comparison. Checks a requested heading locally. Never retains observed text or form values. */
final class LiveScreenEvidence {
 private final String pkg;
 private final int window;
 private long layout=1;
 private int nodes;
 private final String expectedHeading;
 private boolean headingVisible;
 private boolean complete=true;

 private LiveScreenEvidence(String pkg,int window,String expected){this.pkg=pkg;this.window=window;expectedHeading=expected;}

 static LiveScreenEvidence capture(AccessibilityNodeInfo root,String expected){
  if(root==null||root.getPackageName()==null||!root.isVisibleToUser())return null;
  LiveScreenEvidence sample=new LiveScreenEvidence(root.getPackageName().toString(),root.getWindowId(),expected);
  sample.visit(root,0);
  return sample;
 }
 private void visit(AccessibilityNodeInfo node,int depth){
  if(!complete)return;
  if(++nodes>500||depth>32){complete=false;return;}
  if(!node.isVisibleToUser()||!pkg.contentEquals(String.valueOf(node.getPackageName())))return;
  if(node.isEditable()||node.isPassword()||(Build.VERSION.SDK_INT>=34&&node.isAccessibilityDataSensitive()))return;
  if(!expectedHeading.isEmpty()&&Build.VERSION.SDK_INT>=28&&node.isHeading()){
   CharSequence heading=node.getText();
   if(heading!=null&&heading.length()<=120&&expectedHeading.equals(LiveVisibleTargets.normalize(heading.toString())))headingVisible=true;
  }
  String id=node.getViewIdResourceName();
  layout=31*layout+(id==null?0:id.hashCode());
  layout=31*layout+String.valueOf(node.getClassName()).hashCode();
  layout=31*layout+node.getChildCount();
  for(int i=0;i<node.getChildCount()&&complete;i++){
   AccessibilityNodeInfo child=node.getChild(i);
   if(child!=null)try{visit(child,depth+1);}finally{child.recycle();}
  }
 }
 String expected(){return expectedHeading;}
 static boolean newlyVisibleHeading(LiveScreenEvidence before,LiveScreenEvidence after){
  return before!=null&&after!=null&&before.complete&&after.complete&&before.pkg.equals(after.pkg)
    &&!before.expectedHeading.isEmpty()&&before.expectedHeading.equals(after.expectedHeading)
    &&!before.headingVisible&&after.headingVisible;
 }
 static String compare(LiveScreenEvidence before,LiveScreenEvidence after){
  if(before==null||after==null)return "layout_unavailable";
  if(!before.pkg.equals(after.pkg))return "foreground_app_changed";
  if(before.window!=after.window)return "window_changed";
  if(!before.complete||!after.complete)return "layout_inconclusive";
  return before.layout==after.layout?"same_layout":"layout_changed";
 }
}
