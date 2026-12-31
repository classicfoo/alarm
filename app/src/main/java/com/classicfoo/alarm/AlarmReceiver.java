package com.classicfoo.alarm;
import android.content.*;
public class AlarmReceiver extends BroadcastReceiver{
 public void onReceive(Context c,Intent i){
    if(Alarms.FIRE.equals(i.getAction())){Alarms.A a=Alarms.fired(c,i.getStringExtra("id"),i.getLongExtra("at",0));if(a!=null){Intent service=new Intent(c,RingService.class).setAction(Alarms.RING).putExtra("label",a.label);try{c.startForegroundService(service);}catch(Exception ex){RingService.fallback(c,a.label);}}}
    else {Alarms.rearm(c);SyncJob.schedule(c);}
 }
}
