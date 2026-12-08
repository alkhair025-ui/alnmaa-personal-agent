package com.alnmaa.agent;
public final class V3ScreenEvidenceTest {
 static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);}
 public static void main(String[] args){
  check(V3ScreenEvidence.tabVerified(true,false,false,"chats",false,true),"visible chat rows verify list even without selected property");
  check(V3ScreenEvidence.tabVerified(true,false,false,"chats",true,false),"selected empty chat list");
  check(!V3ScreenEvidence.tabVerified(true,false,false,"chats",false,false),"missing header alone insufficient");
  check(!V3ScreenEvidence.tabVerified(true,true,false,"chats",true,true),"chat still open");
  check(!V3ScreenEvidence.tabVerified(true,false,true,"chats",true,true),"composer still open");
  check(!V3ScreenEvidence.tabVerified(false,false,false,"chats",true,true),"wrong or excluded app");
  check(!V3ScreenEvidence.tabVerified(true,false,false,"calls",false,true),"chat rows cannot verify calls");
  check(V3ScreenEvidence.tabVerified(true,false,false,"calls",true,false),"selected calls");
  for(String kind:new String[]{"menu","image","file"})check(V3ScreenEvidence.attachmentKind(kind),"allowed "+kind);
  for(String kind:new String[]{"send","delete","latest","",null})check(!V3ScreenEvidence.attachmentKind(kind),"not permitted");
  System.out.println("V3ScreenEvidenceTest passed");
 }
}
