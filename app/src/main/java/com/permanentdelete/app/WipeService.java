package com.permanentdelete.app;

import android.app.*;
import android.content.*;
import android.os.*;
import java.io.File;
import java.util.Locale;

public final class WipeService extends Service {
    static final String START="start", STOP="stop", CLEAN="clean", TRIAL="trial";
    static final String CHANNEL="overwrite_progress";
    static volatile boolean running, stopping, pending;
    private static WipeService owner;
    private boolean destroyed;
    static volatile long written, target, startedAt;
    private long lastSafetyCheck;
    private String safetyStop;
    static volatile String status="Ready";
    private volatile Thread worker;
    private PowerManager.WakeLock lock;
    private long lastNotification;
    static File folder(Context c) { return new File(c.getNoBackupFilesDir(), "permanentdelete-temp"); }
    static long free(Context c) { return new StatFs(c.getFilesDir().getAbsolutePath()).getAvailableBytes(); }
    static long total(Context c) { return new StatFs(c.getFilesDir().getAbsolutePath()).getTotalBytes(); }
    static long reserve(Context c) { return WipeEngine.reserve(total(c)) + 64 * WipeEngine.MIB; }
    static String size(long n) { return String.format(Locale.US,"%.2f GiB", n/(double)WipeEngine.GIB); }
    static String safetyIssue(Context c) {
        try {
            Intent battery=c.registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if(battery==null) return "Battery status unavailable";
            int level=battery.getIntExtra(BatteryManager.EXTRA_LEVEL,-1), scale=battery.getIntExtra(BatteryManager.EXTRA_SCALE,-1);
            if(level<0 || scale<=0) return "Battery status unavailable";
            if(level*100.0/scale<20) return "Charge battery to at least 20%";
            int temp=battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,-1);
            if(temp>=450) return "Battery too warm — allow phone to cool";
            if(Build.VERSION.SDK_INT>=29 && c.getSystemService(PowerManager.class).getCurrentThermalStatus()>=PowerManager.THERMAL_STATUS_SEVERE)
                return "Device thermal warning — allow phone to cool";
            return null;
        } catch(RuntimeException e) { return "Device safety status unavailable"; }
    }
    private boolean shouldStop() {
        if(stopping) return true;
        long now=SystemClock.elapsedRealtime();
        if(now-lastSafetyCheck>=1000 || lastSafetyCheck==0) {
            lastSafetyCheck=now;
            safetyStop=safetyIssue(this);
            if(safetyStop!=null) stopping=true;
        }
        return stopping;
    }
    @Override public void onCreate() {
        super.onCreate();
        NotificationManager nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Free-space operation",NotificationManager.IMPORTANCE_LOW));
    }
    @Override public int onStartCommand(Intent i,int flags,int id) {
        String action=i==null?null:i.getAction();
        pending=false;
        if (STOP.equals(action)) { stopping=true; if (!running) stopSelf(); return START_NOT_STICKY; }
        if (!START.equals(action) && !CLEAN.equals(action) && !TRIAL.equals(action)) { if(!running) stopSelf(); return START_NOT_STICKY; }
        if (running) { if (owner != this) stopSelf(); return START_NOT_STICKY; }
        owner=this; running=true; stopping=false; written=0; target=0; startedAt=SystemClock.elapsedRealtime(); lastSafetyCheck=0; safetyStop=null; status="Preparing…";
        try {
            startForeground(10,notification());
            lock=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"PermanentDelete:storage");
            lock.setReferenceCounted(false); lock.acquire(5L*60*60*1000);
            final boolean cleanOnly=CLEAN.equals(action);
            final boolean trial=TRIAL.equals(action);
            worker=new Thread(() -> {
                try {
                    if(cleanOnly) { status=WipeEngine.cleanup(folder(this))?"Temporary files removed":"Cleanup incomplete — try again"; }
                    else {
                        status="Writing temporary data…";
                        WipeEngine.Result result=WipeEngine.run(folder(this),()->free(this),reserve(this),trial?256*WipeEngine.MIB:Long.MAX_VALUE,this::shouldStop,(w,t)->{
                            written=w; target=t;
                            long now=SystemClock.elapsedRealtime();
                            if(!stopping && now-lastNotification>1000) { lastNotification=now; try { getSystemService(NotificationManager.class).notify(10,notification()); } catch(RuntimeException ignored) {} }
                        });
                        written=result.written; target=result.target;
                        if(!result.cleaned) status="Cleanup incomplete — tap Recover temporary space";
                        else if(result.error!=null) status=result.error+". Temporary files removed.";
                        else if(result.cancelled) status=(safetyStop==null?"Cancelled":safetyStop)+". Temporary files removed.";
                        else if(result.target==0) status="Not enough free storage above the safety reserve.";
                        else status=(trial?"Trial finished":"Pass finished")+". Temporary files removed.";
                        getSharedPreferences("summary",MODE_PRIVATE).edit().putString("last",(trial?"Trial: ":"Last pass: ")+size(written)+" / "+size(target)+" · "+status+" · Logical writes only; physical erasure not verified.").apply();
                    }
                } catch(RuntimeException e) { status="Operation stopped: "+e.getClass().getSimpleName(); }
                finally {
                    releaseLock();
                    new Handler(Looper.getMainLooper()).post(()->{
                        if(owner==this) {
                            if(destroyed) { try { getSystemService(NotificationManager.class).cancel(10); } catch(RuntimeException ignored) {} }
                            owner=null; running=false; stopping=false;
                        }
                        worker=null;
                        if(!destroyed) { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); }
                    });
                }
            },"overwrite-worker");
            worker.start();
        } catch(RuntimeException e) { status="Could not start: "+e.getClass().getSimpleName(); running=false; owner=null; releaseLock(); stopSelf(); }
        return START_NOT_STICKY;
    }
    private void releaseLock() { try { if(lock!=null && lock.isHeld()) lock.release(); } catch(RuntimeException ignored) {} }
    static boolean hasTemporaryFiles(Context c) { File[] list=folder(c).listFiles(); if(list==null) return false; for(File f:list) if(WipeEngine.owned(f)) return true; return false; }
    private Notification notification() {
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,WipeService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        int pct=target>0?(int)Math.min(100,100.0*written/target):0;
        return new Notification.Builder(this,CHANNEL).setSmallIcon(com.permanentdelete.app.R.drawable.ic_shield).setContentTitle("PermanentDelete")
            .setContentText(stopping?"Stopping and releasing storage":size(written)+" written · "+status)
            .setContentIntent(open).setOnlyAlertOnce(true).setOngoing(true).setProgress(100,pct,target==0)
            .addAction(new Notification.Action.Builder(null,"Stop",stop).build()).build();
    }
    @Override public void onTimeout(int startId,int fgsType) { if(owner==this) stopping=true; stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); }
    @Override public void onDestroy() { destroyed=true; if(owner==this) stopping=true; super.onDestroy(); }
    @Override public IBinder onBind(Intent i) { return null; }
}
