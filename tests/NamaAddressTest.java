package com.alnmaa.agent;
public final class NamaAddressTest {
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 public static void main(String[] args){
  check(NamaAddress.command("يا نما، افتح واتساب").equals("افتح واتساب"),"Arabic address");
  check(NamaAddress.command("نما اضغط على زر الإرسال").equals("اضغط على زر الإرسال"),"bare leading address");
  check(NamaAddress.command("NAMA, open WhatsApp").equals("open WhatsApp"),"English address");
  check(!NamaAddress.hasCommandText("يا نما؟"),"name alone is not a command");
  check(!NamaAddress.hasCommandText("NAMA"),"English name alone");
  check(NamaAddress.command("افتح محادثة نما").equals("افتح محادثة نما"),"literal contact unchanged");
  check(NamaAddress.command("اكتب يا نما مرحبا").equals("اكتب يا نما مرحبا"),"literal dictated name unchanged");
  check(NamaAddress.command("نماز").equals("نماز"),"no partial word match");
  check(NamaAddress.command("يا نما، لا ترسل").equals("لا ترسل"),"preserve negation");
  check(NamaAddress.command("افتح واتساب").equals("افتح واتساب"),"name not required");
  System.out.println("NamaAddressTest passed");
 }
}
