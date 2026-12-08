package com.alnmaa.agent;
import java.util.*;
public final class V4ScreenIndexTest {
 private static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
 private static V4ScreenIndex.Element element(int path,String label,int x){return new V4ScreenIndex.Element(new int[]{path},7,label,"id/"+label,"Button",x,20,x+100,120);}
 private static V4ScreenIndex.Snapshot scan(String pkg,int window,long gen,long time,boolean complete,V4ScreenIndex.Element... elements){return new V4ScreenIndex.Snapshot(pkg,window,gen,time,complete,Arrays.asList(elements));}
 public static void main(String[] args){
  V4ScreenIndex.Element a=element(0,"Search",0),b=element(1,"Chats",120);
  V4ScreenIndex.Snapshot shown=scan("example.app",7,3,100,true,a,b),live=scan("example.app",7,3,200,true,a,b);
  check(V4ScreenIndex.resolve(shown,live,2,210)==b,"valid index");
  check(V4ScreenIndex.resolve(shown,live,0,210)==null,"zero");
  check(V4ScreenIndex.resolve(shown,live,3,210)==null,"out of range");
  check(V4ScreenIndex.resolve(shown,scan("other.app",7,3,200,true,a,b),2,210)==null,"package switch");
  check(V4ScreenIndex.resolve(shown,scan("example.app",8,3,200,true,a,b),2,210)==null,"window switch");
  check(V4ScreenIndex.resolve(shown,scan("example.app",7,4,200,true,a,b),2,210)==null,"new scan");
  check(V4ScreenIndex.resolve(shown,scan("example.app",7,3,200,true,b,a),2,210)==null,"reorder");
  check(V4ScreenIndex.resolve(shown,scan("example.app",7,3,200,true,a),2,210)==null,"missing control");
  check(V4ScreenIndex.resolve(shown,scan("example.app",7,3,200,true,a,element(1,"Calls",120)),2,210)==null,"label changed");
  check(V4ScreenIndex.resolve(shown,scan("example.app",7,3,200,true,a,element(1,"Chats",121)),2,210)==null,"bounds changed");
  check(V4ScreenIndex.resolve(shown,scan("example.app",7,3,200,false,a,b),2,210)==null,"partial tree");
  check(V4ScreenIndex.resolve(shown,live,2,30101)==null,"expired");
  check(V4ScreenIndex.resolve(shown,live,2,199)==null,"clock before fresh scan");
  check(!scan("example.app",7,3,100,true,a,a).complete,"duplicate path");
  int[] path=a.path();path[0]=9;check(a.path()[0]==0,"immutable path");
  List<V4MarkLayout.Tag> tags=V4MarkLayout.place(shown,1,400,400,x->12f);
  check(tags.size()==2&&tags.get(0).index==1&&tags.get(1).index==2,"stable numbered marks");
  check(!tags.get(0).tag.overlaps(tags.get(1).tag),"no overlap");
  List<V4MarkLayout.Tag> crowded=V4MarkLayout.place(scan("example.app",7,3,100,true,element(0,"A",0),element(1,"B",0)),1,400,400,x->12f);
  check(crowded.size()==2&&!crowded.get(0).tag.overlaps(crowded.get(1).tag),"alternate corner");
  check(V4MarkLayout.place(shown,1,2,2,x->12f).isEmpty(),"too small");
  check(V4MarkLayout.place(shown,Float.NaN,400,400,x->12f).isEmpty(),"invalid scale");
  System.out.println("V4ScreenIndexTest passed");
 }
}
