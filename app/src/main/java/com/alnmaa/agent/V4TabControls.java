package com.alnmaa.agent;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/** Resolves a fresh tab from its label or resource and its navigation group. */
final class V4TabControls {
 private static final int MAX_NODES=600;
 private static final Pattern SELECTED_PREFIX=Pattern.compile("^(?:selected|محدد) ");
 private static final Pattern TAB_SUFFIX=Pattern.compile("(?: (?:selected|محدد|tab(?: [0-9]+ of [0-9]+)?|تبويب(?: [0-9]+ من [0-9]+)?))+$");
 private static final Pattern TAB_POSITION=Pattern.compile(".+ (?:tab [0-9]+ of [0-9]+|تبويب [0-9]+ من [0-9]+)(?: (?:selected|محدد))?$");
 private final String pkg;
 private final Set<String> labels=new HashSet<>();
 private final String[] ids;
 private final Predicate<AccessibilityNodeInfo> safe;
 private final Rect window=new Rect();
 private final int maxHeight;
 private int remaining=MAX_NODES,priority;
 private AccessibilityNodeInfo found;
 private boolean ambiguous;

 private V4TabControls(AccessibilityNodeInfo root,String pkg,String[] labels,String[] ids,
                       Predicate<AccessibilityNodeInfo> safe,int maxHeight){
  this.pkg=pkg;this.ids=ids;this.safe=safe;this.maxHeight=maxHeight;
  for(String label:labels)this.labels.add(text(label));
  root.getBoundsInScreen(window);
 }

 static AccessibilityNodeInfo find(AccessibilityNodeInfo root,String pkg,String[] labels,String[] ids,
                                   Predicate<AccessibilityNodeInfo> safe,int maxHeight){
  V4TabControls search=new V4TabControls(root,pkg,labels,ids,safe,maxHeight);
  if(!search.window.isEmpty())search.visit(root,0);
  if(search.ambiguous||search.remaining<0){
   if(search.found!=null)search.found.recycle();
   return null;
  }
  return search.found;
 }

 private static String text(CharSequence value){
  return value==null?"":LiveDirectNavigation.norm(value.toString());
 }

 private boolean labelMatches(CharSequence value){
  if(value==null||value.length()==0)return false;
  String actual=text(value);
  if(labels.contains(actual))return true;
  String unqualified=SELECTED_PREFIX.matcher(actual).replaceFirst("");
  return labels.contains(TAB_SUFFIX.matcher(unqualified).replaceFirst(""));
 }

 private boolean idMatches(AccessibilityNodeInfo node){
  String resource=node.getViewIdResourceName();
  for(String id:ids)if((pkg+":id/"+id).equals(resource))return true;
  return false;
 }

 private static boolean tabSemantics(AccessibilityNodeInfo node){
  String cls=String.valueOf(node.getClassName()).toLowerCase(Locale.ROOT);
  String id=String.valueOf(node.getViewIdResourceName()).toLowerCase(Locale.ROOT);
  return cls.endsWith("tabwidget")||cls.endsWith("tablayout")||cls.endsWith("tabview")||
   cls.endsWith("tabitem")||cls.endsWith("navigationbarview")||cls.endsWith("navigationbaritemview")||
   cls.endsWith("bottomnavigationview")||cls.endsWith("bottomnavigationitemview")||
   TAB_POSITION.matcher(text(node.getContentDescription())).matches()||
   id.contains("tab_bar")||id.contains("tab_layout")||id.contains("tab_strip")||id.contains("bottom_nav")||
   id.contains("navigation_bar")||id.contains("top_tabs");
 }

 private Rect bounds(AccessibilityNodeInfo node){
  Rect box=new Rect();node.getBoundsInScreen(box);return box;
 }

 private boolean compact(Rect box){
  return !box.isEmpty()&&window.contains(box.centerX(),box.centerY())&&
   box.height()<=maxHeight&&box.width()<window.width();
 }

 private boolean bar(AccessibilityNodeInfo node,boolean knownId){
  Rect box=bounds(node);
  if(!compact(box))return false;
  if(tabSemantics(node))return true;
  AccessibilityNodeInfo parent=node.getParent();
  if(parent==null)return false;
  try{
   if(!safe.test(parent))return false;
   if(tabSemantics(parent))return true;
   if(ids.length==0)return false;
   int y=box.centerY()-window.top;
   if(y>=window.height()*0.62)return true;
   if(y>window.height()*0.35)return false;
   if(knownId)return true;
   Rect bar=bounds(parent);
   if(bar.height()>maxHeight||parent.isScrollable()||parent.getChildCount()>12)return false;
   for(int i=0;i<parent.getChildCount();i++){
    AccessibilityNodeInfo peer=parent.getChild(i);
    if(peer==null)continue;
    try{
     if(peer.equals(node)||!safe.test(peer)||!peer.isClickable())continue;
     Rect other=bounds(peer);
     if(compact(other)&&Math.abs(box.centerY()-other.centerY())<=Math.min(box.height(),other.height())/2&&
        (box.right<=other.left||other.right<=box.left))return true;
    }finally{peer.recycle();}
   }
   return false;
  }finally{parent.recycle();}
 }

 private void match(AccessibilityNodeInfo label,boolean knownId){
  AccessibilityNodeInfo button=AccessibilityNodeInfo.obtain(label);
  try{
   for(int depth=0;button!=null&&depth<4;depth++){
    if(!safe.test(button)||button.isScrollable()||button.getCollectionInfo()!=null)return;
    if(button.isClickable()){
     int matching=knownId||idMatches(button)?2:1;
     if(matching<priority||!bar(button,matching==2))return;
     if(matching>priority||found==null){
      if(found!=null)found.recycle();
      found=AccessibilityNodeInfo.obtain(button);priority=matching;ambiguous=false;
     }else if(!found.equals(button))ambiguous=true;
     return;
    }
    AccessibilityNodeInfo parent=button.getParent();button.recycle();button=parent;
   }
  }finally{if(button!=null)button.recycle();}
 }

 private void visit(AccessibilityNodeInfo node,int depth){
  if(--remaining<0||!safe.test(node))return;
  boolean knownId=idMatches(node);
  if(knownId||labelMatches(node.getText())||labelMatches(node.getContentDescription()))match(node,knownId);
  if(node.isScrollable()&&bounds(node).height()>2*maxHeight)return;
  if(depth>=20){if(node.getChildCount()>0)remaining=-1;return;}
  for(int i=0;i<node.getChildCount()&&remaining>=0;i++){
   AccessibilityNodeInfo child=node.getChild(i);
   if(child!=null)try{visit(child,depth+1);}finally{child.recycle();}
  }
 }

 static boolean selected(AccessibilityNodeInfo node){return selected(node,0);}
 private static boolean selected(AccessibilityNodeInfo node,int depth){
  if(!node.isVisibleToUser()||!node.isEnabled())return false;
  AccessibilityNodeInfo.CollectionItemInfo item=node.getCollectionItemInfo();
  if(node.isSelected()||node.isChecked()||(item!=null&&item.isSelected()))return true;
  if(depth>=2||node.getChildCount()>12)return false;
  for(int i=0;i<node.getChildCount();i++){
   AccessibilityNodeInfo child=node.getChild(i);
   if(child!=null)try{if(!child.isClickable()&&selected(child,depth+1))return true;}finally{child.recycle();}
  }
  return false;
 }
}
