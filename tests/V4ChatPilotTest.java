package com.alnmaa.agent;
public final class V4ChatPilotTest {
 private static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 private static V4ScreenIndex.Element row(int window,int path,int y){
  return new V4ScreenIndex.Element(new int[]{path},window,V4ChatPilot.ROW,"id/row","ViewGroup",20,y,380,y+50,V4ScreenIndex.CLICK);
 }
 public static void main(String[] args){
  String personal="com.whatsapp",business="com.whatsapp.w4b";
  check(V4ChatPilot.supported(personal,"أمل")&&V4ChatPilot.supported(business,"أمل"),"both accounts");
  check(!V4ChatPilot.supported("other.app","أمل")&&!V4ChatPilot.supported(business," "),"unsupported");
  V4ChatPilot pilot=new V4ChatPilot("one",business,"أمل",()->true,100);
  check(pilot.offer("أمل",row(5,1,100),110),"authorized unique row");
  check(!pilot.dispatch("آمال",row(5,1,100),111),"different name");
  check(!pilot.dispatch("أمل",row(6,1,100),112),"different window");
  check(!pilot.dispatch("أمل",row(5,2,100),113),"different path");
  check(!pilot.dispatch("أمل",row(5,1,101),114),"moved row");
  check(pilot.dispatch("أمل",row(5,1,100),115),"matching row");
  check(!pilot.dispatch("أمل",row(5,1,100),116),"single use");
  check(pilot.finish(true,120),"verified header");
  pilot=new V4ChatPilot("two",personal,"أمل",()->true,100);
  check(!pilot.offer("Sara",row(5,1,100),110),"wrong offered title");
  pilot=new V4ChatPilot("three",personal,"أمل",()->true,100);
  check(pilot.offer("أمل",row(5,1,100),110)&&pilot.dispatch("أمل",row(5,1,100),111),"before unknown");
  check(!pilot.finish(false,120),"unverified header");
  check(!pilot.dispatch("أمل",row(5,1,100),121),"no repeated click");
  pilot=new V4ChatPilot("four",business,"أمل",()->true,100);
  check(pilot.offer("أمل",row(5,1,100),110),"before cancel");
  pilot.cancel();check(!pilot.dispatch("أمل",row(5,1,100),111),"cancel");
  final boolean[] scope={true};
  pilot=new V4ChatPilot("five",business,"أمل",()->scope[0],100);
  check(pilot.offer("أمل",row(5,1,100),110),"active");
  scope[0]=false;check(!pilot.dispatch("أمل",row(5,1,100),111),"revoked");
  pilot=new V4ChatPilot("six",personal,"أمل",()->true,100);
  check(pilot.offer("أمل",row(5,1,100),110),"offer");
  check(!pilot.finish(true,111),"no success before dispatch");
  System.out.println("V4ChatPilotTest passed");
 }
}
