package com.winlator.latchi;

import android.app.Activity;
import android.os.Build;
import android.os.PowerManager;
import android.os.SystemClock;
import android.widget.Toast;

/** Public Android APIs only; no governor writes, package spoofing, rooting or disabled thermals. */
public final class SessionHints implements AutoCloseable {
    private final Activity activity;
    private PowerManager manager;
    private Object listener;
    private long lastWarning;
    public SessionHints(Activity activity, String mode) {
        this.activity=activity;
        manager=(PowerManager)activity.getSystemService(Activity.POWER_SERVICE);
        if(manager!=null && manager.isSustainedPerformanceModeSupported())
            activity.getWindow().setSustainedPerformanceMode("balanced".equals(mode));
        if(Build.VERSION.SDK_INT>=29 && manager!=null){
            PowerManager.OnThermalStatusChangedListener l=status->{
                long now=SystemClock.elapsedRealtime();
                if(status>=PowerManager.THERMAL_STATUS_SEVERE && now-lastWarning>60000){
                    lastWarning=now;
                    activity.runOnUiThread(()->Toast.makeText(activity,com.winlator.latchi.HubLocale.t(activity,"حرارة الهاتف مرتفعة؛ اتركه يبرد.","Device temperature is high; let it cool."),Toast.LENGTH_LONG).show());
                }
            };
            listener=l;
            try{manager.addThermalStatusListener(activity.getMainExecutor(),l);}catch(RuntimeException ignored){listener=null;}
        }
    }
    @Override public void close(){
        if(Build.VERSION.SDK_INT>=29 && manager!=null && listener!=null){
            try{manager.removeThermalStatusListener((PowerManager.OnThermalStatusChangedListener)listener);}catch(RuntimeException ignored){}
        }
        listener=null;manager=null;
    }
}
