package com.alnmaa.agent;
public final class V3ChatIdentityTest {
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 public static void main(String[] args){
  check(V3ChatIdentity.exact("رقم سوري ١٩٨٠","رقم سوري 1980"),"digit presentation");
  check(V3ChatIdentity.exact("  رقم سوري  1980 ","رقم سوري 1980"),"spacing");
  check(!V3ChatIdentity.exact("رقم سوري 1981","رقم سوري 1980"),"different digits");
  check(!V3ChatIdentity.exact("أحمد","احمد"),"preserve hamza");
  check(!V3ChatIdentity.exact("هبة","هبه"),"preserve letters");
  check(!V3ChatIdentity.exact("محادثة سامر","سامر"),"do not strip title prefix");
  check(!V3ChatIdentity.exact("سامر (أنت)","سامر"),"do not strip identity suffix");
  check(!V3ChatIdentity.exact("سامر-1","سامر 1"),"preserve punctuation");
  check(!V3ChatIdentity.exact("",""),"nonempty only");
  System.out.println("V3ChatIdentityTest passed");
 }
}
