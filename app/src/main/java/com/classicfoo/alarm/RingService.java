package com.classicfoo.alarm;
import android.app.*;import android.content.*;import android.media.*;import android.net.Uri;import android.os.*;
public class RingService extends Service{
 static final int ID=51001;static final String CHANNEL="alarm-ring";static volatile boolean ringing;static volatile String label="Alarm";
 private final Handler h=new Handler(Looper.getMainLooper());private Ringtone tone;private PowerManager.WakeLock wake;private long started;
 public IBinder onBind(Intent i){return null;}
 static void channel(Context c){NotificationChannel n=new NotificationChannel(CHANNEL,"Alarm ringing",NotificationManager.IMPORTANCE_HIGH);n.setSound(null,null);n.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);c.getSystemService(NotificationManager.class).createNotificationChannel(n);}
 static Notification note(Context c,String label){
    channel(c);PendingIntent ring=PendingIntent.getActivity(c,1,new Intent(c,RingActivity.class).putExtra("label",label).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP),Alarms.FLAGS);
    PendingIntent stop=PendingIntent.getService(c,2,new Intent(c,RingService.class).setAction(Alarms.STOP),Alarms.FLAGS);
    PendingIntent snooze=PendingIntent.getService(c,3,new Intent(c,RingService.class).setAction(Alarms.SNOOZE),Alarms.FLAGS);
    Notification.Builder n=new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_notification).setContentTitle(label).setContentText("Alarm ringing").setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(ring).setFullScreenIntent(ring,true).setOngoing(true).addAction(new Notification.Action.Builder(null,"Dismiss",stop).build()).addAction(new Notification.Action.Builder(null,"Snooze 5 min",snooze).build());
    if(Build.VERSION.SDK_INT>=31)n.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);return n.build();
 }
 static void fallback(Context c,String name){NotificationManager nm=c.getSystemService(NotificationManager.class);NotificationChannel ch=new NotificationChannel("alarm-fallback","Alarm alerts",NotificationManager.IMPORTANCE_HIGH);ch.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());nm.createNotificationChannel(ch);nm.notify(ID,new Notification.Builder(c,"alarm-fallback").setSmallIcon(R.drawable.ic_notification).setContentTitle(name).setCategory(Notification.CATEGORY_ALARM).setAutoCancel(true).build());}
 public int onStartCommand(Intent i,int flags,int startId){
    if(i==null||Alarms.STOP.equals(i.getAction())){stopRing();return START_NOT_STICKY;}
    if(Alarms.SNOOZE.equals(i.getAction())){if(ringing)Alarms.snooze(this,label);stopRing();return START_NOT_STICKY;}
    String s=i.getStringExtra("label");label=s==null?"Alarm":s;
    try{startForeground(ID,note(this,label));}catch(Exception e){fallback(this,label);stopRing();return START_NOT_STICKY;}
    if(!ringing){ringing=true;started=SystemClock.elapsedRealtime();try{wake=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Alarm:Ring");wake.acquire(120000);Uri uri=RingtoneManager.getActualDefaultRingtoneUri(this,RingtoneManager.TYPE_ALARM);if(uri==null)uri=RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);tone=RingtoneManager.getRingtone(this,uri);if(tone!=null){tone.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());tone.setLooping(true);tone.setVolume(AlarmMath.gain(0));tone.play();}else fallback(this,label);}catch(Exception e){fallback(this,label);}h.post(ramp);}
    return START_NOT_STICKY;
 }
 private final Runnable ramp=new Runnable(){public void run(){long ms=SystemClock.elapsedRealtime()-started;if(ms>=120000||!ringing){stopRing();return;}if(tone!=null)try{tone.setVolume(AlarmMath.gain(ms));}catch(Exception ignored){}h.postDelayed(this,250);}};
 void release(){ringing=false;h.removeCallbacks(ramp);if(tone!=null){try{tone.stop();}catch(Exception ignored){}tone=null;}if(wake!=null){if(wake.isHeld())wake.release();wake=null;}}
 void stopRing(){release();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
 public void onDestroy(){release();super.onDestroy();}
}
