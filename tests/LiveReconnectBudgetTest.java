package com.alnmaa.agent;

public final class LiveReconnectBudgetTest {
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 public static void main(String[] args){
  LiveReconnectBudget budget=new LiveReconnectBudget();
  long start=1000;
  // Repeated short-lived successful setups would reset the old consecutive
  // failure counter every 20 seconds. They cannot reset this budget.
  for(int i=0;i<LiveReconnectBudget.MAX_STARTS;i++)
   check(budget.reserveOrWait(start+i*25000L)==0,"ordinary bounded reconnect "+i);
  long ninth=start+8*25000L;
  check(budget.reserveOrWait(ninth)==100000,"churn waits for first slot");
  check(budget.reserveOrWait(ninth)==100000,"denied start consumes no slot");
  check(budget.reserveOrWait(start+LiveReconnectBudget.WINDOW_MS-1)==1,"boundary remains closed");
  check(budget.reserveOrWait(start+LiveReconnectBudget.WINDOW_MS)==0,"oldest slot expires");
  check(budget.reserveOrWait(start+LiveReconnectBudget.WINDOW_MS)==25000,"only one slot released");
  check(budget.reserveOrWait(start+2*LiveReconnectBudget.WINDOW_MS)==0,"long stable period naturally recovers");
  check(budget.reserveOrWait(0)==LiveReconnectBudget.WINDOW_MS,"clock regression does not authorize");
  budget.reset();
  check(budget.reserveOrWait(0)==0,"new explicit session gets new budget");
  budget.reset();
  // Normal planned renewals well outside the window remain unlimited.
  for(int i=0;i<100;i++)
   check(budget.reserveOrWait(i*LiveReconnectBudget.WINDOW_MS)==0,"normal renewal "+i);
  System.out.println("LiveReconnectBudgetTest passed");
 }
}
