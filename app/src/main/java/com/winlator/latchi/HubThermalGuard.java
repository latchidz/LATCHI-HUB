package com.winlator.latchi;

import android.content.*;
import android.os.*;
import androidx.preference.PreferenceManager;

/** Lifecycle-scoped low-rate watchdog. Never raises clocks or overrides Android thermal protection. */
public final class HubThermalGuard implements AutoCloseable {
    private final Context context;private final Handler main=new Handler(Looper.getMainLooper());private final Runnable stop;
    private boolean closed,tripped,registered;private Object thermalListener;
    private final BroadcastReceiver battery=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent intent){evaluate(read(intent),status());}};
    private final Runnable tick=new Runnable(){@Override public void run(){if(closed)return;evaluate(batteryTemperature(context),status());if(!closed&&!tripped)main.postDelayed(this,2000);}};
    public HubThermalGuard(Context supplied,Runnable onOverheat){context=supplied.getApplicationContext();stop=onOverheat;}
    public void start(){
        if(closed||registered)return;registered=true;
        Intent initial=context.registerReceiver(battery,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if(Build.VERSION.SDK_INT>=29){PowerManager pm=(PowerManager)context.getSystemService(Context.POWER_SERVICE);PowerManager.OnThermalStatusChangedListener l=n->evaluate(batteryTemperature(context),n);thermalListener=l;if(pm!=null)try{pm.addThermalStatusListener(context.getMainExecutor(),l);}catch(RuntimeException ignored){thermalListener=null;}}
        evaluate(read(initial),status());if(!tripped)main.postDelayed(tick,2000);
    }
    public static int currentStatus(Context c){if(Build.VERSION.SDK_INT>=29){PowerManager pm=(PowerManager)c.getSystemService(Context.POWER_SERVICE);if(pm!=null)try{return pm.getCurrentThermalStatus();}catch(RuntimeException ignored){}}return 0;}
    private int status(){return currentStatus(context);}
    private void evaluate(float c,int platform){if(closed||tripped)return;int limit=PreferenceManager.getDefaultSharedPreferences(context).getInt("hub_thermal_cutoff",43);if(ThermalPolicy.shouldStop(c,limit,platform)){tripped=true;main.post(()->{if(!closed)stop.run();});}}
    private static float read(Intent i){return i==null?Float.NaN:ThermalPolicy.batteryCelsius(i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,0));}
    public static float batteryTemperature(Context c){try{return read(c.registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED)));}catch(RuntimeException e){return Float.NaN;}}
    @Override public void close(){if(closed)return;closed=true;main.removeCallbacksAndMessages(null);if(registered){try{context.unregisterReceiver(battery);}catch(IllegalArgumentException ignored){}registered=false;}if(Build.VERSION.SDK_INT>=29&&thermalListener!=null){PowerManager pm=(PowerManager)context.getSystemService(Context.POWER_SERVICE);if(pm!=null)try{pm.removeThermalStatusListener((PowerManager.OnThermalStatusChangedListener)thermalListener);}catch(RuntimeException ignored){}thermalListener=null;}}
}
