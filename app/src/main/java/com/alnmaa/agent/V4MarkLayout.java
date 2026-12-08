package com.alnmaa.agent;
import java.util.*;
import java.util.function.Function;

/*
 * Adapted from OpenPhoneUse MarkLayout.kt at commit
 * 474af3dc172fb3580f23f5e2a819eb62d79c866d.
 * Copyright (c) 2026 joungminsung. MIT License.
 * See third_party/OpenPhoneUse-LICENSE.txt.
 *
 * Java port of the corner-placement geometry, with bounded input and clipping.
 * No screenshot capture or upload is implemented here.
 */
final class V4MarkLayout {
 static final class Box {
  final float left,top,right,bottom;
  Box(float l,float t,float r,float b){left=l;top=t;right=r;bottom=b;}
  boolean overlaps(Box o){return left<o.right&&o.left<right&&top<o.bottom&&o.top<bottom;}
 }
 static final class Tag {
  final int index;final String label;final Box box,tag;final float pad;
  Tag(int i,String l,Box b,Box t,float p){index=i;label=l;box=b;tag=t;pad=p;}
 }
 static float textSize(int width,int height){return clamp(Math.max(width,height)/60f,11f,28f);}
 private static float clamp(float v,float min,float max){return Math.max(min,Math.min(max,v));}
 static List<Tag> place(V4ScreenIndex.Snapshot snapshot,float scale,int width,int height,Function<String,Float> measure){
  List<Tag> placed=new ArrayList<>();
  if(snapshot==null||!snapshot.complete||!Float.isFinite(scale)||scale<=0||width<=0||height<=0||measure==null)return placed;
  float size=textSize(width,height),pad=size/6f,tagH=size+2*pad;
  if(tagH>height)return placed;
  for(int i=1;i<=snapshot.size();i++){
   V4ScreenIndex.Element e=snapshot.element(i);
   Box box=new Box(clamp(e.left*scale,0,width),clamp(e.top*scale,0,height),clamp(e.right*scale,0,width),clamp(e.bottom*scale,0,height));
   if(box.right-box.left<1||box.bottom-box.top<1)continue;
   String label=Integer.toString(i);Float measured=measure.apply(label);
   if(measured==null||!Float.isFinite(measured)||measured<0)continue;
   float tagW=measured+2*pad;
   if(tagW>width)continue;
   float[][] corners={{box.left,box.top},{box.right-tagW,box.top},{box.left,box.bottom-tagH},{box.right-tagW,box.bottom-tagH},{box.left,box.top-tagH}};
   Box chosen=null;
   for(float[] xy:corners){
    float x=clamp(xy[0],0,width-tagW),y=clamp(xy[1],0,height-tagH);
    Box candidate=new Box(x,y,x+tagW,y+tagH);
    boolean free=true;
    for(Tag prior:placed)if(prior.tag.overlaps(candidate)){free=false;break;}
    if(free){chosen=candidate;break;}
   }
   // Unlike the upstream fallback, omit a mark rather than draw over another
   // number. Future image integration must report missing marks explicitly.
   if(chosen!=null)placed.add(new Tag(i,label,box,chosen,pad));
  }
  return Collections.unmodifiableList(placed);
 }
 private V4MarkLayout(){}
}
