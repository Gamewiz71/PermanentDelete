package com.permanentdelete.app;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;

public final class MainActivity extends Activity {
    private final int BG=0xff0e161b, PANEL=0xff19262d, WHITE=0xffedf7f5, MUTED=0xffa9bdc0, MINT=0xff62e6bd;
    private TextView space, progressText, state, metrics, health, lastRun;
    private Button trial;
    private ProgressBar progress;
    private Button start,stop,clean;
    private Handler handler;
    private final Runnable refreshTask=new Runnable(){ public void run(){ refresh(); handler.postDelayed(this,500); } };
    int dp(int n){ return Math.round(n*getResources().getDisplayMetrics().density); }
    TextView text(String s,int size,int color,boolean bold){ TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color); if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD); return v; }
    GradientDrawable bg(int color){ GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(16));return d; }
    void add(LinearLayout l,View v,int top){ LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(top);l.addView(v,p); }
    Button button(String label,int color,int fg){ Button b=new Button(this);b.setText(label);b.setTextColor(fg);b.setAllCaps(false);b.setTextSize(16);b.setMinHeight(dp(54));b.setBackground(bg(color));return b; }
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved); handler=new Handler(Looper.getMainLooper());
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(22),dp(24),dp(22),dp(30));
        scroll.addView(root);setContentView(scroll);
        root.setOnApplyWindowInsetsListener((v,insets)->{v.setPadding(dp(22),dp(24)+insets.getSystemWindowInsetTop(),dp(22),dp(30)+insets.getSystemWindowInsetBottom());return insets;});
        add(root,text("PermanentDelete",30,WHITE,true),0);
        add(root,text("FREE-SPACE PRIVACY  /  v1.2",12,MINT,true),6);
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(1);panel.setPadding(dp(18),dp(18),dp(18),dp(18));panel.setBackground(bg(PANEL));add(root,panel,24);
        add(panel,text("Internal storage",16,WHITE,true),0);
        space=text("Reading storage…",15,MUTED,false);add(panel,space,12);
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(1000);progress.setProgressTintList(android.content.res.ColorStateList.valueOf(MINT));add(panel,progress,18);
        progressText=text("0.00 GiB written",16,WHITE,true);add(panel,progressText,12);
        state=text("Ready",14,MUTED,false);add(panel,state,8);
        metrics=text("Speed and time appear during a pass",14,MUTED,false);add(panel,metrics,8);
        health=text("Checking battery and temperature…",14,MUTED,false);add(panel,health,8);
        lastRun=text("",14,MUTED,false);add(panel,lastRun,8);
        start=button("Start free-space pass",MINT,BG);add(root,start,20);
        trial=button("Run a 256 MiB trial",PANEL,WHITE);add(root,trial,10);
        trial.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Run a small storage trial?").setMessage("Writes at most 256 MiB of temporary data and releases it. This checks basic operation, not data erasure.").setNegativeButton("Cancel",null).setPositiveButton("Run trial",(d,w)->launch(WipeService.TRIAL)).show());
        stop=button("Stop and release space",PANEL,WHITE);add(root,stop,10);
        clean=button("Recover temporary space",PANEL,WHITE);add(root,clean,10);
        add(root,text("What this does",17,WHITE,true),24);
        add(root,text("Writes random temporary data to available internal storage, then deletes only those temporary files. Existing files are not opened or overwritten. The app reserves at least 5 GiB or 10% of the volume, plus a 64 MiB buffer.",14,MUTED,false),8);
        add(root,text("Important: flash wear leveling, TRIM, encryption and Android storage limits mean this is not a guaranteed physical erase. Copies in trash, backups or other apps are not removed. Large writes consume battery and flash endurance; back up important files first.",14,MUTED,false),12);
        start.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Start one free-space pass?").setMessage("This writes temporary data and may take a long time, use battery, and wear flash storage. Existing files are not intentionally modified. Recovery prevention is not guaranteed. Keep your phone charged and avoid other large downloads.").setNegativeButton("Cancel",null).setPositiveButton("Start",(d,w)->launch(WipeService.START)).show());
        stop.setOnClickListener(v->{WipeService.stopping=true;refresh();});
        clean.setOnClickListener(v->launch(WipeService.CLEAN));
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},12);
    }
    private void launch(String action){
        if(WipeService.pending || WipeService.running) return;
        if(!WipeService.CLEAN.equals(action) && WipeService.safetyIssue(this)!=null){WipeService.status=WipeService.safetyIssue(this);refresh();return;}
        WipeService.pending=true;
        try{startForegroundService(new Intent(this,WipeService.class).setAction(action));}catch(RuntimeException e){WipeService.pending=false;WipeService.status="Could not start service: "+e.getClass().getSimpleName();}refresh();
    }
    private void refresh(){
        String issue=WipeService.safetyIssue(this);
        health.setText(issue==null?"Battery and thermal checks: ready":issue);
        lastRun.setText(getSharedPreferences("summary",MODE_PRIVATE).getString("last","No previous operation recorded"));
        long free,total,reserve;
        try { free=WipeService.free(this);total=WipeService.total(this);reserve=WipeService.reserve(this); } catch(RuntimeException e) {space.setText("Storage information unavailable");start.setEnabled(false);trial.setEnabled(false);stop.setEnabled(WipeService.running);clean.setEnabled(!WipeService.running&&!WipeService.pending);return;}
        space.setText("Total: "+WipeService.size(total)+"\nAvailable now: "+WipeService.size(free)+"\nSafety reserve: "+WipeService.size(reserve)+"\nAvailable above reserve: "+WipeService.size(Math.max(0,free-reserve)));
        long w=WipeService.written,t=WipeService.target;
        progress.setProgress(t>0?(int)Math.min(1000,1000.0*w/t):0);
        progressText.setText(WipeService.size(w)+" written"+(t>0?" / "+WipeService.size(t):""));
        state.setText(WipeService.pending?"Starting…":WipeService.stopping&&WipeService.running?"Stopping; temporary files will be removed…":WipeService.status);
        long elapsed=Math.max(1,SystemClock.elapsedRealtime()-WipeService.startedAt);
        double speed=w*1000.0/elapsed/WipeEngine.MIB;
        metrics.setText(WipeService.running&&w>0?String.format(java.util.Locale.US,"%.1f MiB/s average · approx. %.0f min remaining",speed,Math.max(0,t-w)/(Math.max(.001,speed)*WipeEngine.MIB*60)):"Speed and time appear during a pass");
        start.setEnabled(!WipeService.running&&!WipeService.pending&&free>reserve&&issue==null);trial.setEnabled(start.isEnabled());trial.setAlpha(trial.isEnabled()?1f:.4f);stop.setEnabled(WipeService.running&&!WipeService.stopping);clean.setEnabled(!WipeService.running&&!WipeService.pending);
        start.setAlpha(start.isEnabled()?1f:.4f);stop.setAlpha(stop.isEnabled()?1f:.4f);clean.setAlpha(clean.isEnabled()?1f:.4f);
    }
    @Override protected void onResume(){super.onResume();handler.post(refreshTask);if(!WipeService.running&&!WipeService.pending&&WipeService.hasTemporaryFiles(this)) launch(WipeService.CLEAN);}
    @Override protected void onPause(){handler.removeCallbacks(refreshTask);super.onPause();}
}
