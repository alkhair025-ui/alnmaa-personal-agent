package com.alnmaa.agent;
public final class V4AppGoalTaskTest {
 static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 static final class Fake implements V4AppGoalTask.Device {
  boolean active=true,foreground;
  int launches,goals;
  String launchResult="launch_requested_not_verified",goalResult="v4_goal_pending";
  public boolean active(){return active;}
  public boolean foreground(){return foreground;}
  public String launch(){launches++;return launchResult;}
  public String startGoal(){check(foreground,"destination foreground");goals++;return goalResult;}
 }
 public static void main(String[] args){
  V4AppGoalRequest request=V4AppGoalRequest.parse("افتح تطبيق يوتيوب وروح على المكتبة");
  check(request!=null&&request.app.equals("يوتيوب")&&request.goal.equals("المكتبة"),"Arabic app and page");
  request=V4AppGoalRequest.parse("افتح Spotify وبعدين افتح المكتبة");
  check(request!=null&&request.app.equals("Spotify"),"mixed names");
  request=V4AppGoalRequest.parse("open Example Reader and then go to Library");
  check(request!=null&&request.goal.equals("Library"),"English");
  for(String invalid:new String[]{"كيف افتح يوتيوب وروح على المكتبة","افتح يوتيوب؟ وروح على المكتبة","افتح يوتيوب","افتح يوتيوب وروح على المكتبة وبعدين ابعت رسالة","لا تفتح يوتيوب وروح على المكتبة","open Reader and then open Library and send"})
   check(V4AppGoalRequest.parse(invalid)==null,"reject question, incomplete or extra task");
  Fake f=new Fake();V4AppGoalTask t=new V4AppGoalTask("one",f);
  t.start(100);check(t.waiting()&&f.launches==1&&f.goals==0,"await actual destination");
  t.start(101);t.poll(250);check(f.launches==1&&f.goals==0,"no duplicate or early goal");
  f.foreground=true;t.poll(400);check(t.state()==V4AppGoalTask.State.HANDED_OFF&&f.goals==1,"verified foreground handoff");
  t.poll(500);check(f.goals==1,"single handoff");
  f=new Fake();f.foreground=true;t=new V4AppGoalTask("already",f);t.start(100);
  check(f.launches==0&&f.goals==1,"skip needless launch");
  f=new Fake();t=new V4AppGoalTask("late",f);t.start(100);f.foreground=true;t.poll(4101);
  check(t.state()==V4AppGoalTask.State.STOPPED&&f.goals==0,"late foreground does not act");
  f=new Fake();t=new V4AppGoalTask("cancel",f);t.start(100);t.cancel();f.foreground=true;t.poll(200);
  check(f.goals==0&&t.state()==V4AppGoalTask.State.CANCELLED,"new request cancels pending launch");
  f=new Fake();t=new V4AppGoalTask("revoke",f);t.start(100);f.active=false;f.foreground=true;t.poll(200);
  check(f.goals==0&&t.state()==V4AppGoalTask.State.STOPPED,"permission loss stops");
  f=new Fake();f.launchResult="requires_user_review";t=new V4AppGoalTask("blocked",f);t.start(100);
  check(!t.waiting()&&f.goals==0,"blocked launch stops");
  f=new Fake();f.foreground=true;f.goalResult=null;t=new V4AppGoalTask("no goal",f);t.start(100);
  check(t.state()==V4AppGoalTask.State.STOPPED,"unavailable page route never reports success");
  System.out.println("V4AppGoalTaskTest passed");
 }
}
