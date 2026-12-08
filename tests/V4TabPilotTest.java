package com.alnmaa.agent;
public final class V4TabPilotTest {
 private static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 private static V4ScreenIndex.Element tab(String name,int path,int x){
  return new V4ScreenIndex.Element(new int[]{path},5,name,"id/tab","Button",x,300,x+80,350,V4ScreenIndex.CLICK);
 }
 public static void main(String[] args){
  String personal="com.whatsapp",business="com.whatsapp.w4b";
  check(V4TabPilot.supported(personal,"updates")&&V4TabPilot.supported(business,"tools"),"both accounts");
  check(!V4TabPilot.supported(personal,"tools")&&!V4TabPilot.supported("other","calls"),"scope");
  V4TabPilot pilot=new V4TabPilot("a",business,"updates",()->true,100);
  check(pilot.offer(tab("updates",1,20),110),"offer");
  check(!pilot.dispatch(tab("updates",2,20),112),"path changed");
  check(pilot.refresh(113),"preflight replan");
  check(pilot.offer(tab("updates",2,20),114),"fresh offer");
  check(pilot.dispatch(tab("updates",2,20),115),"dispatch");
  check(!pilot.dispatch(tab("updates",2,20),116),"no duplicate dispatch");
  check(pilot.finish(true,120),"verified goal");
  pilot=new V4TabPilot("b",personal,"calls",()->true,100);
  check(!pilot.offer(tab("updates",1,20),110),"wrong tab");
  pilot=new V4TabPilot("c",personal,"chats",()->true,100);
  check(pilot.offer(tab("chats",1,20),110)&&pilot.dispatch(tab("chats",1,20),111),"accepted click");
  check(!pilot.finish(false,120)&&!pilot.refresh(121),"unknown effect not repeated");
  final boolean[] scope={true};
  pilot=new V4TabPilot("d",business,"tools",()->scope[0],100);
  check(pilot.offer(tab("tools",1,20),110),"valid scope");
  scope[0]=false;
  check(!pilot.dispatch(tab("tools",1,20),111),"revoked");
  pilot=new V4TabPilot("e",personal,"calls",()->true,100);
  check(pilot.offer(tab("calls",1,20),110),"before cancellation");
  pilot.cancel();check(!pilot.dispatch(tab("calls",1,20),112),"cancel");
  System.out.println("V4TabPilotTest passed");
 }
}
