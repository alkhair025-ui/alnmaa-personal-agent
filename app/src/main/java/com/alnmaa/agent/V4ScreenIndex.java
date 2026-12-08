package com.alnmaa.agent;
import java.util.*;

/** Local screen observation contract. Indices are scoped to one complete scan;
 * they are never selectors by themselves. No Android nodes, screenshots or remote
 * transport are retained here. Inspired by OpenPhoneUse's numbered tree and
 * live re-check, with stricter exact identity matching for the NAMA pilot. */
final class V4ScreenIndex {
 static final int MAX_ELEMENTS=48;
 static final long MAX_AGE_MS=30000;
 static final int CLICK=1,SCROLL_FORWARD=2,SCROLL_BACKWARD=4,APPEND_TEXT=8,ALL_ACTIONS=15;
 static final class Element {
  private final int[] path;
  final int window,left,top,right,bottom,actions;
  final String label,resource,cls;
  private final String draftState;
  Element(int[] path,int window,String label,String resource,String cls,int left,int top,int right,int bottom){
   this(path,window,label,resource,cls,left,top,right,bottom,CLICK);
  }
  Element(int[] path,int window,String label,String resource,String cls,int left,int top,int right,int bottom,int actions){
   this(path,window,label,resource,cls,left,top,right,bottom,actions,"");
  }
  Element(int[] path,int window,String label,String resource,String cls,int left,int top,int right,int bottom,int actions,String draftState){
   this.path=path.clone();this.window=window;this.label=label;this.resource=resource;this.cls=cls;
   this.left=left;this.top=top;this.right=right;this.bottom=bottom;this.actions=actions;this.draftState=draftState;
  }
  Element offset(int x,int y){return new Element(path,window,label,resource,cls,left+x,top+y,right+x,bottom+y,actions,draftState);}
  boolean draftMatches(String state){return actions==APPEND_TEXT&&!draftState.isEmpty()&&draftState.equals(state);}
  boolean supports(int action){return (action==CLICK||action==SCROLL_FORWARD||action==SCROLL_BACKWARD||action==APPEND_TEXT)&&(actions&action)==action;}
  int[] path(){return path.clone();}
  boolean usable(){return window>=0&&path.length<=16&&label!=null&&!label.trim().isEmpty()&&label.length()<=80&&cls!=null&&!cls.isEmpty()&&right>left&&bottom>top&&actions>0&&(actions&~ALL_ACTIONS)==0&&draftState!=null&&((actions&APPEND_TEXT)==0?draftState.isEmpty():actions==APPEND_TEXT&&draftState.length()==64);}
  boolean same(Element b){return b!=null&&window==b.window&&Arrays.equals(path,b.path)&&Objects.equals(label,b.label)&&Objects.equals(resource,b.resource)&&Objects.equals(cls,b.cls)&&left==b.left&&top==b.top&&right==b.right&&bottom==b.bottom&&actions==b.actions&&Objects.equals(draftState,b.draftState);}
 }
 static final class Snapshot {
  final String pkg;final int window;final long generation,at;final boolean complete;
  private final List<Element> elements;
  Snapshot(String pkg,int window,long generation,long at,boolean complete,List<Element> elements){
   this.pkg=pkg;this.window=window;this.generation=generation;this.at=at;
   this.elements=Collections.unmodifiableList(new ArrayList<>(elements));
   boolean valid=complete&&pkg!=null&&!pkg.isEmpty()&&window>=0&&elements.size()<=MAX_ELEMENTS;
   Set<String> paths=new HashSet<>();
   for(Element e:elements)if(e==null||!e.usable()||e.window!=window||!paths.add(Arrays.toString(e.path)))valid=false;
   this.complete=valid;
  }
  int size(){return elements.size();}
  Element element(int number){return complete&&number>=1&&number<=elements.size()?elements.get(number-1):null;}
 }
 /** Compare the complete ordered list, not just the chosen label. No fallback
  * to an adjacent element, coordinates, or similar text if the screen changed. */
 static boolean sameScene(Snapshot shown,Snapshot live,long now){
  if(shown==null||live==null||!shown.complete||!live.complete||shown.generation!=live.generation||
     !Objects.equals(shown.pkg,live.pkg)||shown.window!=live.window||now<live.at||live.at<shown.at||
     now-shown.at>MAX_AGE_MS||shown.size()!=live.size())return false;
  for(int i=1;i<=shown.size();i++)if(!shown.element(i).same(live.element(i)))return false;
  return true;
 }
 static Element resolve(Snapshot shown,Snapshot live,int number,long now){
  return sameScene(shown,live,now)?live.element(number):null;
 }
 private V4ScreenIndex(){}
}
