package com.alnmaa.agent;

/** Common foreground identity evidence. Never a claim about screen contents. */
final class V4ContextEvidence {
 private V4ContextEvidence(){}
 static String stablePackage(String before,String after,String screen){
  if(before==null||after==null||!before.equals(after)||before.length()>200||
    screen==null||screen.isEmpty()||"unavailable".equals(screen)||
    !before.matches("[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)+"))return "";
  return before;
 }
 static String scope(String pkg){return pkg==null||pkg.isEmpty()?"unavailable":"foreground_identity_only";}
}
