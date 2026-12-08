package com.alnmaa.agent;

import java.util.*;

/** Planner wire projection. Only fixed semantic navigation kinds and ephemeral
 * ordinal IDs leave this class; no UI text, app identity, coordinates, paths,
 * accessibility IDs, editor contents, screenshots or local fingerprints. */
final class V4GoalOptions {
 static final String TARGET="open_target",MENU="open_menu",CATEGORIES="open_categories",DOWN="scroll_down";
 static final class Offer {
  final String id;
  private final List<String> kinds;
  private final List<V4GoalRunner.Choice> choices;
  Offer(String id,List<String> kinds,List<V4GoalRunner.Choice> choices){
   this.id=id;this.kinds=List.copyOf(kinds);this.choices=List.copyOf(choices);
  }
  int size(){return kinds.size();}
  String kind(int number){return number>=1&&number<=size()?kinds.get(number-1):"";}
  V4GoalRunner.Choice select(String responseId,int number){
   return id.equals(responseId)&&number>=1&&number<=size()?choices.get(number-1):null;
  }
  V4GoalRunner.Choice direct(){
   for(int i=1;i<=size();i++)if(TARGET.equals(kind(i)))return select(id,i);
   return size()==1?select(id,1):null;
  }
  /** Preserve the previously supported verified-scroll route if the optional
   * experimental planner is not advertised by the server. No guessed click. */
  V4GoalRunner.Choice legacyFallback(){
   for(int i=1;i<=size();i++)if(DOWN.equals(kind(i)))return select(id,i);
   return null;
  }
 }
 static Offer from(String id,V4ScreenIndex.Snapshot screen){
  if(id==null||!id.matches("[a-f0-9-]{36}")||screen==null||!screen.complete||screen.size()>4)return null;
  List<String> kinds=new ArrayList<>();List<V4GoalRunner.Choice> choices=new ArrayList<>();
  Set<String> seen=new HashSet<>();
  for(int i=1;i<=screen.size();i++){
   V4ScreenIndex.Element e=screen.element(i);if(e==null)return null;
   String kind=e.label;
   int expected=DOWN.equals(kind)?V4ScreenIndex.SCROLL_FORWARD:V4ScreenIndex.CLICK;
   if(!(TARGET.equals(kind)||MENU.equals(kind)||CATEGORIES.equals(kind)||DOWN.equals(kind))||
      !seen.add(kind)||e.actions!=expected)return null;
   kinds.add(kind);choices.add(new V4GoalRunner.Choice(i,expected));
  }
  return new Offer(id,kinds,choices);
 }
 private V4GoalOptions(){}
}
