package com.alnmaa.agent;
import java.util.*;
public final class V4WindowFrameTest {
 private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 private static V4ScreenIndex.Snapshot snap(long at,int x,boolean complete){return new V4ScreenIndex.Snapshot("test.app",5,9,at,complete,Arrays.asList(new V4ScreenIndex.Element(new int[]{0},5,"Search","id/search","Button",x,120,x+80,180)));}
 public static void main(String[] args){
  V4WindowFrame f=new V4WindowFrame(20,100,420,900,5,0);
  V4ScreenIndex.Snapshot before=snap(100,40,true),after=snap(200,40,true);
  check(V4WindowFrame.accept(before,after,f,f,400,800,210),"exact window image");
  V4ScreenIndex.Snapshot local=f.local(before);
  check(local!=null&&local.element(1).left==20&&local.element(1).top==20,"offset coordinates");
  check(!V4WindowFrame.accept(before,after,f,f,440,900,210),"display-size mismatch");
  check(!V4WindowFrame.accept(before,after,f,new V4WindowFrame(30,100,430,900,5,0),400,800,210),"window moved");
  check(!V4WindowFrame.accept(before,snap(200,41,true),f,f,400,800,210),"element moved");
  check(!V4WindowFrame.accept(before,snap(200,40,false),f,f,400,800,210),"incomplete");
  check(!V4WindowFrame.accept(before,after,f,f,400,800,3101),"late callback");
  check(f.local(snap(100,10,true))==null,"partially clipped");
  check(!new V4WindowFrame(20,100,420,900,5,1).valid(),"other display");
  check(!new V4WindowFrame(0,0,8000,8000,5,0).valid(),"oversized frame");
  System.out.println("V4WindowFrameTest passed");
 }
}
