package com.classicfoo.alarm;
import android.app.Activity;import android.content.Intent;import android.os.*;import android.view.Gravity;import android.widget.*;import android.graphics.Color;
public class RingActivity extends Activity{
 final Handler h=new Handler(Looper.getMainLooper());public void onCreate(Bundle b){super.onCreate(b);setShowWhenLocked(true);setTurnScreenOn(true);LinearLayout r=new LinearLayout(this);r.setOrientation(1);r.setGravity(Gravity.CENTER);r.setBackgroundColor(Color.WHITE);r.setPadding(24,24,24,24);TextView t=new TextView(this);t.setText(getIntent().getStringExtra("label"));t.setTextSize(36);t.setGravity(Gravity.CENTER);t.setTextColor(Color.BLACK);r.addView(t);Button d=new Button(this);d.setText("Dismiss");d.setOnClickListener(v->finishWith(Alarms.STOP));r.addView(d);Button s=new Button(this);s.setText("Snooze 5 min");s.setOnClickListener(v->finishWith(Alarms.SNOOZE));r.addView(s);setContentView(r);h.postDelayed(check,1000);}
 final Runnable check=new Runnable(){public void run(){if(!RingService.ringing)finish();else h.postDelayed(this,1000);}};
 void finishWith(String action){try{startService(new Intent(this,RingService.class).setAction(action));}catch(Exception ignored){}finish();}
 public void onDestroy(){h.removeCallbacks(check);super.onDestroy();}
}
