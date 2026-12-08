package com.alnmaa.agent;
import java.util.*;
public final class V4DraftTextTest {
 private static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 private static V4ScreenIndex.Element editor(String state){return new V4ScreenIndex.Element(new int[]{2},4,"Text field","id/entry","EditText",20,20,220,80,V4ScreenIndex.APPEND_TEXT,state);}
 private static V4ScreenIndex.Snapshot snap(long t,V4ScreenIndex.Element e){return new V4ScreenIndex.Snapshot("test.app",4,8,t,true,Collections.singletonList(e));}
 public static void main(String[] args){
  check("أهلا وسهلا".equals(V4DraftText.merge("أهلا","وسهلا")),"preserve and append");
  check("مرحبا، كيفك".equals(V4DraftText.merge("مرحبا","، كيفك")),"Arabic punctuation");
  check("a  b".equals(V4DraftText.merge("a "," b")),"preserve whitespace");
  check("a\nb".equals(V4DraftText.merge("a\n","b")),"preserve newline");
  check("abc".equals(V4DraftText.merge("","abc")),"empty field");
  check(V4DraftText.merge("abc","   ")==null,"blank rejected");
  check(V4DraftText.merge("x".repeat(64000),"y")==null,"size limit");
  check(!V4DraftText.withinLimit("abcdef",5),"field max");
  check(V4DraftText.withinLimit("abc",-1),"unspecified max");
  byte[] key=new byte[32],other=new byte[32];other[0]=1;
  String state=V4DraftText.fingerprint(key,"مسودة",false);
  check(state.length()==64,"valid fingerprint");
  check(!state.equals(V4DraftText.fingerprint(key,"مسودة جديدة",false)),"changed content");
  check(!state.equals(V4DraftText.fingerprint(key,"مسودة",true)),"hint status");
  check(!state.equals(V4DraftText.fingerprint(other,"مسودة",false)),"session isolation");
  check(!V4DraftText.fingerprint(key,"\ud800",false).equals(V4DraftText.fingerprint(key,"\ud801",false)),"exact code units");
  check(V4DraftText.fingerprint(key,null,false).isEmpty(),"unavailable");
  V4ScreenIndex.Element a=editor(state);
  V4ScreenIndex.Snapshot shown=snap(100,a),fresh=snap(200,editor(state));
  check(V4IndexedAction.resolve(shown,fresh,1,V4ScreenIndex.APPEND_TEXT,210)!=null,"append capability");
  check(V4IndexedAction.resolve(shown,fresh,1,V4ScreenIndex.CLICK,210)==null,"not generic click");
  check(V4IndexedAction.resolve(shown,snap(200,editor(V4DraftText.fingerprint(key,"edited",false))),1,V4ScreenIndex.APPEND_TEXT,210)==null,"changed draft");
  check(!snap(100,editor("")).complete,"missing fingerprint");
  V4ScreenIndex.Snapshot local=new V4WindowFrame(10,10,300,300,4,0).local(shown);
  check(local!=null&&local.element(1).draftMatches(state)&&local.element(1).left==10,"coordinate mapping preserves identity");
  System.out.println("V4DraftTextTest passed");
 }
}
