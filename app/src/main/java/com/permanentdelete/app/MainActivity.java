package com.permanentdelete.app;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public final class MainActivity extends Activity {
    private int BG,PANEL,WHITE,MUTED,MINT,ACCENT,RESERVED,OCCUPIED;
    private TextView space, progressText, state, metrics, health, lastRun, chartLabel;
    private LinearLayout chart;
    private Button start,stop,clean,trial;
    private ProgressBar progress;
    private Handler handler;
    private String page="home";
    private static final int EXPORT=91;
    private final Runnable refreshTask=new Runnable(){public void run(){if("home".equals(page))refresh();handler.postDelayed(this,1000);}};
    private String tr(String en,String es){return AppSettings.tr(this,en,es);}
    private void palette(){
        boolean light="light".equals(AppSettings.theme(this)), amoled="amoled".equals(AppSettings.theme(this));
        BG=light?0xfff5f8f7:amoled?0xff000000:0xff0e161b;
        PANEL=light?0xffffffff:amoled?0xff141414:0xff19262d;
        WHITE=light?0xff142520:0xffedf7f5; MUTED=light?0xff465a54:0xffa9bdc0;
        if(AppSettings.contrast(this)) MUTED=WHITE;
        MINT=light?0xff00694f:0xff62e6bd; ACCENT=light?0xffffffff:0xff0e161b;
        RESERVED=light?0xffa56c13:0xffbc995c; OCCUPIED=light?0xff8c9b95:0xff52616b;
    }
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    TextView text(String s,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(size*(AppSettings.large(this)?1.2f:1f));v.setTextColor(color);if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);v.setTextIsSelectable(false);return v;}
    GradientDrawable bg(int color){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(16));return d;}
    void add(LinearLayout l,View v,int top){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(top);l.addView(v,p);}
    Button button(String label,int color,int fg){Button b=new Button(this);b.setText(label);b.setTextColor(fg);b.setAllCaps(false);b.setTextSize(AppSettings.large(this)?19:16);b.setMinHeight(dp(54));b.setBackground(bg(color));return b;}
    void action(LinearLayout root,String name,Runnable run){Button b=button(name,PANEL,WHITE);add(root,b,10);b.setOnClickListener(v->run.run());}
    @Override public void onCreate(Bundle saved){
        setTheme("light".equals(AppSettings.theme(this))?android.R.style.Theme_Material_Light_NoActionBar:android.R.style.Theme_Material_NoActionBar);
        super.onCreate(saved);handler=new Handler(Looper.getMainLooper());
        if(saved!=null)page=saved.getString("page","home");
        if(!WipeService.running&&!WipeService.pending){try{OperationHistory.recover(this);}catch(RuntimeException e){WipeService.status="History unavailable";}}
        show(page);
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED&&!AppSettings.prefs(this).getBoolean("asked",false)){
            AppSettings.prefs(this).edit().putBoolean("asked",true).apply();requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},12);
        }
    }
    @Override protected void onSaveInstanceState(Bundle out){out.putString("page",page);super.onSaveInstanceState(out);}
    private void show(String where){
        page=where;palette();
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(18),dp(18),dp(18),dp(24));scroll.addView(root);setContentView(scroll);
        root.setOnApplyWindowInsetsListener((v,insets)->{v.setPadding(dp(18)+insets.getSystemWindowInsetLeft(),dp(18)+insets.getSystemWindowInsetTop(),dp(18)+insets.getSystemWindowInsetRight(),dp(24)+insets.getSystemWindowInsetBottom());return insets;});
        add(root,text("TraceLess",30,WHITE,true),0);add(root,text(tr("FREE-SPACE PRIVACY","PRIVACIDAD DEL ESPACIO LIBRE")+" / 2.0",12,MINT,true),4);
        LinearLayout nav=new LinearLayout(this);nav.setOrientation(LinearLayout.HORIZONTAL);add(root,nav,14);
        String[] ids={"home","history","privacy","settings"},labels={tr("Home","Inicio"),tr("History","Historial"),tr("Privacy","Privacidad"),tr("Settings","Ajustes")};
        for(int i=0;i<ids.length;i++){final String id=ids[i];Button b=button(labels[i],where.equals(id)?MINT:PANEL,where.equals(id)?ACCENT:WHITE);b.setTextSize(AppSettings.large(this)?14:12);b.setPadding(0,0,0,0);b.setContentDescription(labels[i]+(where.equals(id)?tr(", selected",", seleccionado"):""));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(52),1);lp.setMargins(dp(2),0,dp(2),0);nav.addView(b,lp);b.setOnClickListener(v->show(id));}
        if("history".equals(where))history(root);else if("privacy".equals(where))privacy(root);else if("settings".equals(where))settings(root);else home(root);
    }
    private void home(LinearLayout root){
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(16),dp(16),dp(16),dp(16));panel.setBackground(bg(PANEL));add(root,panel,20);
        add(panel,text(tr("Internal storage","Almacenamiento interno"),18,WHITE,true),0);
        chartLabel=text("",26,WHITE,true);add(panel,chartLabel,8);
        chart=new LinearLayout(this);chart.setOrientation(LinearLayout.HORIZONTAL);chart.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,dp(18));cp.topMargin=dp(12);panel.addView(chart,cp);
        space=text("",15,MUTED,false);add(panel,space,12);
        health=text("",15,MUTED,false);add(panel,health,14);
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(1000);progress.setProgressTintList(android.content.res.ColorStateList.valueOf(MINT));add(panel,progress,14);
        progressText=text("",16,WHITE,true);add(panel,progressText,8);state=text("",14,MUTED,false);add(panel,state,8);metrics=text("",14,MUTED,false);add(panel,metrics,8);
        lastRun=text("",14,MUTED,false);add(panel,lastRun,8);
        start=button(tr("Start free-space pass","Iniciar pasada de espacio libre"),MINT,ACCENT);add(root,start,18);
        trial=button(tr("Run 256 MiB diagnostic trial","Prueba de diagnóstico de 256 MiB"),PANEL,WHITE);add(root,trial,8);
        stop=button(tr("Stop and release space","Detener y liberar espacio"),PANEL,WHITE);add(root,stop,8);
        clean=button(tr("Emergency recovery / cleanup","Recuperación de emergencia"),PANEL,WHITE);add(root,clean,8);
        start.setOnClickListener(v->confirm(false));trial.setOnClickListener(v->confirm(true));stop.setOnClickListener(v->{WipeService.stopping=true;refresh();});clean.setOnClickListener(v->launch(WipeService.CLEAN));
        add(root,text(tr("Only the app's temporary files are removed. Back up important files. Physical flash erasure is not guaranteed.","Solo se eliminan archivos temporales de la aplicación. Haz copias de seguridad. No se garantiza el borrado físico de la memoria."),14,MUTED,false),16);
        refresh();
    }
    private void confirm(boolean small){new AlertDialog.Builder(this).setTitle(small?tr("Run diagnostic trial?","¿Ejecutar prueba?"):tr("Start one free-space pass?","¿Iniciar una pasada?"))
        .setMessage(small?tr("Writes at most 256 MiB of temporary data and checks cleanup. This is not an erasure test.","Escribe hasta 256 MiB de datos temporales y comprueba la limpieza. No verifica el borrado físico."):tr("Large writes use battery and wear flash. Back up important files first. A safety reserve is kept. Physical erasure is not guaranteed.","Las escrituras grandes consumen batería y desgastan la memoria. Haz una copia de seguridad. Se mantiene una reserva. No se garantiza el borrado físico."))
        .setNegativeButton(tr("Cancel","Cancelar"),null).setPositiveButton(tr("Start","Iniciar"),(d,w)->launch(small?WipeService.TRIAL:WipeService.START)).show();}
    private void launch(String action){
        if(WipeService.pending||WipeService.running)return;
        String issue=WipeService.safetyIssue(this);
        if(!WipeService.CLEAN.equals(action)&&issue!=null){WipeService.status=issue;if("home".equals(page))refresh();return;}
        WipeService.pending=true;
        try{startForegroundService(new Intent(this,WipeService.class).setAction(action));}catch(RuntimeException e){WipeService.pending=false;WipeService.status="Could not start service: "+e.getClass().getSimpleName();}
        if("home".equals(page))refresh();
    }
    private void segment(long n,long total,int color){if(n<=0||total<=0)return;View v=new View(this);v.setBackgroundColor(color);chart.addView(v,new LinearLayout.LayoutParams(0,-1,(float)(n/(double)total)));}
    private void refresh(){
        if(space==null||!"home".equals(page))return;
        String issue=WipeService.safetyIssue(this);int battery=WipeService.batteryPercent(this),temp=WipeService.batteryTemp(this);
        health.setText(tr("Battery: ","Batería: ")+(battery<0?"—":battery+"%")+"  ·  "+tr("Temperature: ","Temperatura: ")+(temp==Integer.MIN_VALUE?"—":String.format(Locale.US,"%.1f°C",temp/10.0))+"\n"+(issue==null?tr("Pre-flight safety checks passed","Controles de seguridad aprobados"):issue)+"\n"+(AppSettings.gentle(this)?tr("Low-impact mode enabled","Modo de bajo impacto activo"):tr("Standard mode","Modo estándar")));
        lastRun.setText(getSharedPreferences("summary",MODE_PRIVATE).getString("last",tr("No previous pass recorded","Sin pasadas registradas")));
        long free,total,reserve;
        try{free=WipeService.free(this);total=WipeService.total(this);reserve=WipeService.reserve(this);}catch(RuntimeException e){space.setText(tr("Storage unavailable","Almacenamiento no disponible"));chartLabel.setText("—");chart.removeAllViews();start.setEnabled(false);trial.setEnabled(false);clean.setEnabled(!WipeService.running&&!WipeService.pending);stop.setEnabled(WipeService.running);return;}
        free=Math.max(0,Math.min(free,total));long usable=Math.max(0,free-reserve),held=Math.min(free,reserve),used=Math.max(0,total-free);
        chartLabel.setText(WipeService.size(usable)+" "+tr("available","disponibles"));chart.removeAllViews();segment(usable,total,MINT);segment(held,total,RESERVED);segment(used,total,OCCUPIED);
        String breakdown=tr("Available","Disponible")+": "+WipeService.size(usable)+"\n"+tr("Reserved (currently free)","Reservado (libre)")+": "+WipeService.size(held)+"\n"+tr("Occupied","Ocupado")+": "+WipeService.size(used)+"\n"+tr("Total","Total")+": "+WipeService.size(total);
        chart.setContentDescription(breakdown);space.setText(breakdown);
        long w=WipeService.written,t=WipeService.target;progress.setProgress(t>0?(int)Math.min(1000,1000.0*w/t):0);progressText.setText(WipeService.size(w)+" "+tr("written","escritos")+(t>0?" / "+WipeService.size(t):""));
        state.setText(WipeService.pending?tr("Starting…","Iniciando…"):WipeService.stopping&&WipeService.running?tr("Stopping and cleaning up…","Deteniendo y limpiando…"):WipeService.status);
        long elapsed=Math.max(1,SystemClock.elapsedRealtime()-WipeService.startedAt);double speed=w*1000.0/elapsed/WipeEngine.MIB;
        metrics.setText(WipeService.running&&w>0?String.format(Locale.US,"%.1f MiB/s · ~%.0f min",speed,Math.max(0,t-w)/(Math.max(.001,speed)*WipeEngine.MIB*60)):tr("Speed and ETA appear during a pass","Velocidad y tiempo durante la pasada"));
        boolean idle=!WipeService.running&&!WipeService.pending;start.setEnabled(idle&&usable>0&&issue==null);trial.setEnabled(start.isEnabled());stop.setEnabled(WipeService.running&&!WipeService.stopping);clean.setEnabled(idle);
        for(Button b:new Button[]{start,trial,stop,clean})b.setAlpha(b.isEnabled()?1f:.5f);
    }
    private void history(LinearLayout root){
        add(root,text(tr("Operation history","Historial de operaciones"),22,WHITE,true),20);
        TextView log=text(OperationHistory.report(this),14,MUTED,false);log.setTextIsSelectable(true);add(root,log,10);
        action(root,tr("Refresh history","Actualizar historial"),()->show("history"));
        action(root,tr("Export report","Exportar informe"),()->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain").putExtra(Intent.EXTRA_TITLE,"TraceLess-report.txt");try{startActivityForResult(i,EXPORT);}catch(ActivityNotFoundException e){toast(tr("No document provider found","No hay proveedor de documentos"));}});
        action(root,tr("Clear local history","Borrar historial local"),()->new AlertDialog.Builder(this).setMessage(tr("Clear local reports only?","¿Borrar solo informes locales?")).setNegativeButton(tr("Cancel","Cancelar"),null).setPositiveButton(tr("Clear","Borrar"),(d,w)->{if(!WipeService.running&&!WipeService.pending){OperationHistory.clear(this);getSharedPreferences("summary",MODE_PRIVATE).edit().remove("last").apply();show("history");}else toast(tr("Stop the current operation first","Detén la operación primero"));}).show());
    }
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==EXPORT&&result==RESULT_OK&&data!=null&&data.getData()!=null){final android.net.Uri uri=data.getData();final byte[] report=OperationHistory.report(this).getBytes(StandardCharsets.UTF_8);new Thread(()->{try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new java.io.IOException("No output stream");out.write(report);runOnUiThread(()->toast(tr("Report saved","Informe guardado")));}catch(Exception e){runOnUiThread(()->toast(tr("Export failed","Error al exportar")));}},"report-export").start();}}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private void privacy(LinearLayout root){
        add(root,text(tr("Privacy and permissions","Privacidad y permisos"),22,WHITE,true),20);
        add(root,text(tr("No internet permission, advertising, trackers, root access or broad storage access. Temporary files and reports stay in private app storage. Export only to the location you select.","Sin permiso de internet, anuncios, rastreadores, acceso root ni acceso amplio al almacenamiento. Los archivos temporales e informes son privados. Solo se exportan al destino seleccionado."),16,WHITE,false),12);
        add(root,text(tr("Foreground service: keeps an active operation visible. Wake lock: keeps the CPU awake during a pass. Notifications: show progress and allow stopping. No access to photos or contacts is requested.","Servicio en primer plano: muestra la operación activa. Bloqueo de suspensión: mantiene la CPU activa. Notificaciones: progreso y cancelación. No se solicita acceso a fotos ni contactos."),15,MUTED,false),12);
        add(root,text(tr("Limits: Flash remapping, encryption, TRIM, backups and other partitions are outside the app's control. Cleanup verification checks app-owned temporary files only. Battery changes are estimates of overall device usage, not app energy attribution.","Límites: La reasignación de memoria, el cifrado, TRIM, las copias y otras particiones están fuera del control de la aplicación. La verificación solo comprueba archivos temporales propios. La batería refleja el uso total del dispositivo."),15,MUTED,false),12);
        action(root,tr("Open Android app settings","Abrir ajustes de Android"),()->startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName()))));
    }
    private void settings(LinearLayout root){
        add(root,text(tr("Appearance and accessibility","Apariencia y accesibilidad"),22,WHITE,true),20);
        action(root,tr("Theme: ","Tema: ")+AppSettings.theme(this),()->new AlertDialog.Builder(this).setTitle(tr("Choose theme","Elegir tema")).setItems(new String[]{tr("Light","Claro"),tr("Dark","Oscuro"),"AMOLED"},(d,i)->{AppSettings.prefs(this).edit().putString("theme",new String[]{"light","dark","amoled"}[i]).apply();recreate();}).show());
        toggle(root,tr("Larger text","Texto grande"),"large");toggle(root,tr("High contrast","Alto contraste"),"contrast");
        action(root,tr("Language: English / Español","Idioma: English / Español"),()->new AlertDialog.Builder(this).setItems(new String[]{"English","Español"},(d,i)->{AppSettings.prefs(this).edit().putString("language",i==0?"en":"es").apply();show("settings");}).show());
        add(root,text(tr("Operation preferences","Preferencias de operación"),19,WHITE,true),20);
        toggle(root,tr("Low-impact mode (slower writes)","Modo de bajo impacto (más lento)"),"gentle");
        add(root,text(tr("Low-impact mode applies a short delay between chunks. It does not guarantee lower energy use. Changes apply to the next operation.","El modo de bajo impacto añade una pausa entre bloques. No garantiza un consumo menor. Se aplica a la próxima operación."),14,MUTED,false),8);
    }
    private void toggle(LinearLayout root,String label,String key){Switch sw=new Switch(this);sw.setText(label);sw.setTextColor(WHITE);sw.setMinHeight(dp(54));sw.setTextSize(AppSettings.large(this)?19:16);sw.setChecked(AppSettings.prefs(this).getBoolean(key,false));add(root,sw,8);sw.setOnCheckedChangeListener((b,on)->{AppSettings.prefs(this).edit().putBoolean(key,on).apply();if(!"gentle".equals(key))show("settings");});}
    @Override protected void onResume(){super.onResume();handler.removeCallbacks(refreshTask);handler.post(refreshTask);if(!WipeService.running&&!WipeService.pending&&WipeService.hasTemporaryFiles(this))launch(WipeService.CLEAN);}
    @Override protected void onPause(){handler.removeCallbacks(refreshTask);super.onPause();}
}
