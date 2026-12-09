package com.alnmaa.agent;
public final class V4ContextEvidenceTest {
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 public static void main(String[] args){
  for(String pkg:new String[]{"example.reader","example.catalog","example.notes"}){
   String observed=V4ContextEvidence.stablePackage(pkg,pkg,"other_authorized_app");
   check(pkg.equals(observed),"common foreground identity");
   check("foreground_identity_only".equals(V4ContextEvidence.scope(observed)),"not content proof");
  }
  check(V4ContextEvidence.stablePackage("example.reader","example.catalog","other_authorized_app").isEmpty(),"foreground changed");
  check(V4ContextEvidence.stablePackage("example.reader","example.reader","unavailable").isEmpty(),"unavailable");
  check(V4ContextEvidence.stablePackage("","","other_authorized_app").isEmpty(),"no identity");
  check(V4ContextEvidence.stablePackage("screen text","screen text","other_authorized_app").isEmpty(),"no UI text");
  check("unavailable".equals(V4ContextEvidence.scope("")),"no evidence");
  System.out.println("V4ContextEvidenceTest passed");
 }
}
