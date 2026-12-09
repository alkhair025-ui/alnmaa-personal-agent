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
 private long fixedHeadings=1;
 private int fixedHeadingCount;
 private boolean complete=true;

 private LiveScreenEvidence(String pkg,int window,String expected){this.pkg=pkg;this.window=window;expectedHeading=expected;}

 static LiveScreenEvidence capture(AccessibilityNodeInfo root,String expected){
  if(root==null||root.getPackageName()==null||!root.isVisibleToUser())return null;
  LiveScreenEvidence sample=new LiveScreenEvidence(root.getPackageName().toString(),root.getWindowId(),expected);
  sample.visit(root,0,false);
  return sample;
 }
 private void visit(AccessibilityNodeInfo node,int depth,boolean inCollection){
  if(!complete)return;
  if(++nodes>500||depth>32){complete=false;return;}
  if(!node.isVisibleToUser()||!pkg.contentEquals(String.valueOf(node.getPackageName())))return;
  if(node.isEditable()||node.isPassword()||(Build.VERSION.SDK_INT>=34&&node.isAccessibilityDataSensitive()))return;
  boolean insideList=inCollection||node.isScrollable()||node.getCollectionInfo()!=null;
  if(Build.VERSION.SDK_INT>=28&&node.isHeading()){
   CharSequence heading=node.getText();
   if(heading!=null&&heading.length()<=120){
    String normalized=LiveVisibleTargets.normalize(heading.toString());
    if(!expectedHeading.isEmpty()&&expectedHeading.equals(normalized))headingVisible=true;
    // A heading in a scrolling list may move or disappear. Only fixed
    // headings can supply an additional local context-change signal.
    if(!insideList&&!normalized.isEmpty()){
     fixedHeadingCount++;
     fixedHeadings=31*fixedHeadings+normalized.hashCode();
    }
   }
  }
  String id=node.getViewIdResourceName();
  layout=31*layout+(id==null?0:id.hashCode());
  layout=31*layout+String.valueOf(node.getClassName()).hashCode();
  layout=31*layout+node.getChildCount();
  for(int i=0;i<node.getChildCount()&&complete;i++){
   AccessibilityNodeInfo child=node.getChild(i);
   if(child!=null)try{visit(child,depth+1,insideList);}finally{child.recycle();}
  }
 }
 String expected(){return expectedHeading;}
 /** A supplementary rejection signal, never proof of the page or authority
  * to click. A page without fixed headings has no positive heading evidence. */
 static boolean sameNavigationContext(LiveScreenEvidence before,LiveScreenEvidence after){
  return before!=null&&after!=null&&before.complete&&after.complete&&
    before.pkg.equals(after.pkg)&&before.window==after.window&&
    before.fixedHeadingCount==after.fixedHeadingCount&&before.fixedHeadings==after.fixedHeadings;
 }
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
