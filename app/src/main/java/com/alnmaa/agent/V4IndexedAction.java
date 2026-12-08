package com.alnmaa.agent;

/** Independent local action contract for the indexed pilot.
 * An index alone is never permission. The caller supplies a fresh snapshot
 * under the still-active, explicit request scope; the exact supported action
 * and complete original observation must match. No retries or gestures here. */
final class V4IndexedAction {
 enum Observation { INDEX_CHANGED, INDEX_UNCHANGED, UNAVAILABLE }
 static V4ScreenIndex.Element resolve(V4ScreenIndex.Snapshot shown,V4ScreenIndex.Snapshot fresh,int number,int action,long now){
  V4ScreenIndex.Element target=V4ScreenIndex.resolve(shown,fresh,number,now);
  return target!=null&&target.supports(action)?target:null;
 }
 /** Evidence that the indexed scene changed, not proof of the intended task.
  * A different package/window or partial scan is not comparable. */
 static Observation observe(V4ScreenIndex.Snapshot before,V4ScreenIndex.Snapshot after,long now){
  if(before==null||after==null||!before.complete||!after.complete||!before.pkg.equals(after.pkg)||
     before.window!=after.window||before.generation!=after.generation||after.at<before.at||
     now<after.at||now-before.at>V4ScreenIndex.MAX_AGE_MS)return Observation.UNAVAILABLE;
  return V4ScreenIndex.sameScene(before,after,now)?Observation.INDEX_UNCHANGED:Observation.INDEX_CHANGED;
 }
 private V4IndexedAction(){}
}
