package com.classicfoo.alarm;
import android.app.job.*;import android.content.*;import java.net.*;import java.io.*;import java.nio.charset.StandardCharsets;import org.json.*;import java.util.concurrent.atomic.AtomicBoolean;
public class SyncJob extends JobService{
 static final String BASE="https://alarm-sync.classicfoo.com";static final int NOW=49510,PERIODIC=49511;static final AtomicBoolean running=new AtomicBoolean();
 static volatile String status="";private volatile AtomicBoolean stop;private Thread worker;
 static boolean paired(Context c){return !Credentials.get(c).isEmpty();}
 static void schedule(Context c){if(!paired(c))return;JobScheduler j=c.getSystemService(JobScheduler.class);ComponentName cn=new ComponentName(c,SyncJob.class);
 if(j.getPendingJob(PERIODIC)==null)j.schedule(new JobInfo.Builder(PERIODIC,cn).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(15*60*1000).setPersisted(true).build());
 if(!running.get()&&j.getPendingJob(NOW)==null)j.schedule(new JobInfo.Builder(NOW,cn).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).setBackoffCriteria(30000,JobInfo.BACKOFF_POLICY_EXPONENTIAL).build());}
 static void disconnect(Context c){Credentials.clear(c);c.getSharedPreferences("change-receipts",0).edit().clear().commit();JobScheduler j=c.getSystemService(JobScheduler.class);j.cancel(NOW);j.cancel(PERIODIC);status="Disconnected";}
 static JSONObject call(String path,String token,JSONObject body)throws Exception{HttpURLConnection c=(HttpURLConnection)new URL(BASE+path).openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(15000);c.setRequestProperty("User-Agent","ClassicfooAlarm/0.1");if(!token.isEmpty())c.setRequestProperty("Authorization","Bearer "+token);
 try{if(body!=null){c.setRequestMethod("POST");c.setRequestProperty("Content-Type","application/json");c.setDoOutput(true);byte[] b=body.toString().getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(b.length);try(OutputStream out=c.getOutputStream()){out.write(b);}}
 int code=c.getResponseCode();if(code==401)throw new SecurityException();if(code!=200)throw new IOException("Server unavailable");try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];for(int n;(n=in.read(b))!=-1;){out.write(b,0,n);if(out.size()>65536)throw new IOException();}return new JSONObject(out.toString(StandardCharsets.UTF_8.name()));}}finally{c.disconnect();}}
 static void pair(Context c,String code)throws Exception{Credentials.save(c,call("/v1/pair","",new JSONObject().put("code",code)).getString("token"));c.getSharedPreferences("change-receipts",0).edit().clear().commit();schedule(c);}
 public boolean onStartJob(JobParameters p){String token=Credentials.get(this);if(token.isEmpty()||!running.compareAndSet(false,true))return false;AtomicBoolean cancel=new AtomicBoolean(false);stop=cancel;worker=new Thread(()->{boolean retry=false;try{status="Checking…";JSONArray a=call("/v1/pending",token,null).getJSONArray("alarms");for(int k=0;k<a.length()&&!cancel.get();k++){Alarms.A entry=Alarms.A.from(a.getJSONObject(k));if(Alarms.importRemote(this,entry)){if(cancel.get())break;call("/v1/ack",token,new JSONObject().put("id",entry.id));}else status="Alarm waiting for permission or expired";}if(!cancel.get()&&token.equals(Credentials.get(this))){
        // Retry acknowledgements for a previously applied change before taking more.
        android.content.SharedPreferences receipts=getSharedPreferences("change-receipts",0);
        for(java.util.Map.Entry<String,?> entry:receipts.getAll().entrySet()){
            if(cancel.get())break;
            call("/v2/change-ack",token,new JSONObject().put("id",entry.getKey()).put("result",entry.getValue()));
            receipts.edit().remove(entry.getKey()).commit();
        }
        JSONArray changes=call("/v2/changes",token,null).getJSONArray("changes");
        for(int k=0;k<changes.length()&&!cancel.get()&&token.equals(Credentials.get(this));k++){
            JSONObject change=changes.getJSONObject(k);String result=Alarms.applyRemoteChange(this,change);String id=change.getString("id");
            if(result==null){status="Alarm change waiting for permission or expired";continue;}
            if(cancel.get())break;
            call("/v2/change-ack",token,new JSONObject().put("id",id).put("result",result));
            receipts.edit().remove(id).commit();
            if(!"applied".equals(result))status="Alarm change not applied";
        }
    }
    if(status.equals("Checking…"))status="Up to date";}
 catch(SecurityException e){status="Pair again";if(token.equals(Credentials.get(this)))Credentials.clear(this);}
 catch(Exception e){status="Waiting for connection";retry=true;}finally{running.set(false);if(!cancel.get())jobFinished(p,retry);}},"alarm-sync");worker.start();return true;}
 public boolean onStopJob(JobParameters p){if(stop!=null)stop.set(true);if(worker!=null)worker.interrupt();return true;}
}
