package com.alnmaa.agent;
public final class V3SendGateTest {
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 public static void main(String[] args){
  check(V3SendGate.allowed(true,true,true,false,false,false),"explicit fresh send");
  check(!V3SendGate.allowed(false,true,true,false,false,false),"no current evidence");
  check(!V3SendGate.allowed(true,false,true,false,false,false),"no explicit send");
  check(!V3SendGate.allowed(true,true,false,false,false,false),"no extra arguments");
  check(!V3SendGate.allowed(true,true,true,true,false,false),"not an attachment send");
  check(!V3SendGate.allowed(true,true,true,false,true,false),"no duplicate");
  check(!V3SendGate.allowed(true,true,true,false,false,true),"no pending task");
  System.out.println("V3SendGateTest passed");
 }
}
