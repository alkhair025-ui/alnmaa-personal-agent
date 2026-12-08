package com.alnmaa.agent;
import java.util.*;

/** Strict window-coordinate mapping. Reject mismatched image dimensions instead
 * of guessing the coordinate transform. */
final class V4WindowFrame {
 static final long CAPTURE_MAX_MS=3000;
 final int left,top,right,bottom,window,display;
 V4WindowFrame(int l,int t,int r,int b,int window,int display){
  left=l;top=t;right=r;bottom=b;this.window=window;this.display=display;
 }
 int width(){return right-left;}
 int height(){return bottom-top;}
 boolean valid(){return window>=0&&display==0&&width()>0&&height()>0&&width()<=8192&&height()<=8192&&(long)width()*height()<=16000000;}
 boolean same(V4WindowFrame b){return b!=null&&left==b.left&&top==b.top&&right==b.right&&bottom==b.bottom&&window==b.window&&display==b.display;}
 boolean matchesPixels(int w,int h){return valid()&&w==width()&&h==height();}
 static boolean accept(V4ScreenIndex.Snapshot before,V4ScreenIndex.Snapshot after,V4WindowFrame a,V4WindowFrame b,int w,int h,long now){
  return a!=null&&a.same(b)&&a.matchesPixels(w,h)&&before!=null&&before.window==a.window&&
   before.size()>0&&now>=before.at&&now-before.at<=CAPTURE_MAX_MS&&V4ScreenIndex.sameScene(before,after,now);
 }
 /** Convert screen bounds into window pixels without changing element numbers. */
 V4ScreenIndex.Snapshot local(V4ScreenIndex.Snapshot s){
  if(!valid()||s==null||!s.complete||s.window!=window)return null;
  List<V4ScreenIndex.Element> elements=new ArrayList<>();
  for(int i=1;i<=s.size();i++){
   V4ScreenIndex.Element e=s.element(i);
   if(e.left<left||e.top<top||e.right>right||e.bottom>bottom)return null;
   elements.add(new V4ScreenIndex.Element(e.path(),e.window,e.label,e.resource,e.cls,e.left-left,e.top-top,e.right-left,e.bottom-top,e.actions));
  }
  return new V4ScreenIndex.Snapshot(s.pkg,s.window,s.generation,s.at,true,elements);
 }
}
