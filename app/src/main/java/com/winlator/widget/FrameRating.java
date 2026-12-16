package com.winlator.widget;

import android.app.ActivityManager;
import android.content.*;
import android.graphics.Typeface;
import android.os.*;
import android.util.AttributeSet;
import android.view.*;
import android.widget.*;
import androidx.preference.PreferenceManager;
import com.winlator.latchi.*;
import java.util.Locale;

/** Native lightweight HUD. FPS counts updates of the selected guest X11 surface, not invented display Hz.
 * RAM is whole-system used/total; temperature is explicitly Android's battery sensor, never a claimed SoC value.
 */
public class FrameRating extends FrameLayout implements Runnable, SharedPreferences.OnSharedPreferenceChangeListener {
    public enum Mode {DISABLED,SIMPLE,FULL}
    private final SharedPreferences prefs;private final HubUi ui;private final Handler handler=new Handler(Looper.getMainLooper());
    private final ActivityManager.MemoryInfo memory=new ActivityManager.MemoryInfo();private final ActivityManager am;
    private volatile float lastFPS;private long sampleStart,lastFrame;private int frameCount;
    private Mode mode=Mode.SIMPLE;private LinearLayout panel;private TextView fps,ram,temp,gpu;
    private String gpuInfo="";private boolean attached;private float downX,downY,startX,startY;
    public FrameRating(Context c){this(c,null);}
    public FrameRating(Context c,AttributeSet a){this(c,a,0);}
    public FrameRating(Context c,AttributeSet a,int d){super(c,a,d);ui=new HubUi(c);prefs=PreferenceManager.getDefaultSharedPreferences(c);am=(ActivityManager)c.getSystemService(Context.ACTIVITY_SERVICE);setLayoutDirection(LAYOUT_DIRECTION_LTR);setLayoutParams(new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.LEFT));build();setOnTouchListener(this::drag);}
    private float number(String key,float fallback,float min,float max){float n=prefs.getFloat(key,fallback);return Float.isFinite(n)?Math.max(min,Math.min(max,n)):fallback;}
    private TextView metric(String label){TextView v=ui.text(label,12,HubUi.TEXT,true);v.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return v;}
    private void build(){
        removeAllViews();panel=ui.col();int layout=prefs.getInt("hub_hud_layout",0);panel.setOrientation(layout==1?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);panel.setGravity(Gravity.CENTER_VERTICAL);panel.setPadding(ui.dp(12),ui.dp(8),ui.dp(12),ui.dp(8));panel.setBackground(ui.shape(0xf0141b22,12,true));
        fps=metric("— FPS");ram=metric("RAM —");temp=metric("BAT —°C");gpu=metric("");
        float scale=number("hub_hud_size",1,.6f,1.6f);for(TextView v:new TextView[]{fps,ram,temp,gpu}){v.setTextSize((layout==2?10:12)*scale);v.setPadding(ui.dp(6),ui.dp(3),ui.dp(6),ui.dp(3));panel.addView(v,new LinearLayout.LayoutParams(-2,-2));}
        ram.setVisibility(mode==Mode.FULL&&prefs.getBoolean("hub_hud_ram",true)?VISIBLE:GONE);temp.setVisibility(prefs.getBoolean("hub_hud_temp",true)?VISIBLE:GONE);gpu.setVisibility(mode==Mode.FULL&&prefs.getBoolean("hub_hud_gpu",false)?VISIBLE:GONE);
        addView(panel,new FrameLayout.LayoutParams(-2,-2));setAlpha(number("hub_hud_opacity",.9f,.2f,1));setVisibility(mode==Mode.DISABLED||!prefs.getBoolean("hub_hud_enabled",true)?GONE:VISIBLE);post(this::position);
    }
    public Mode getMode(){return mode;}
    public void setMode(Mode value){mode=value;build();}
    public void setGPUInfo(String value){gpuInfo=value==null?"":value.substring(0,Math.min(value.length(),100));}
    public synchronized void reset(){post(()->{if(mode!=Mode.DISABLED&&prefs.getBoolean("hub_hud_enabled",true))setVisibility(VISIBLE);});frameCount=0;sampleStart=SystemClock.elapsedRealtime();lastFrame=0;lastFPS=0;}
    public synchronized void update(){long now=SystemClock.elapsedRealtime();if(sampleStart==0)sampleStart=now;frameCount++;lastFrame=now;long elapsed=now-sampleStart;if(elapsed>=500){lastFPS=frameCount*1000f/elapsed;frameCount=0;sampleStart=now;}}
    @Override public void run(){
        if(mode!=Mode.DISABLED&&prefs.getBoolean("hub_hud_enabled",true)){
            long idle; synchronized(this){idle=lastFrame==0?Long.MAX_VALUE:SystemClock.elapsedRealtime()-lastFrame;}
            fps.setText(idle==Long.MAX_VALUE?"— FPS":String.format(Locale.US,"%.1f FPS",idle>1500?0:lastFPS));
            if(mode==Mode.FULL&&am!=null){am.getMemoryInfo(memory);ram.setText(String.format(Locale.US,"RAM %.1f/%.1fG",(memory.totalMem-memory.availMem)/1073741824d,memory.totalMem/1073741824d));}
            float c=HubThermalGuard.batteryTemperature(getContext());temp.setText(Float.isFinite(c)?String.format(Locale.US,"BAT %.1f°C",c):"BAT —°C");temp.setTextColor(Float.isFinite(c)&&c>=40?HubUi.GOLD:HubUi.ACCENT);gpu.setText(gpuInfo);
            setContentDescription(HubLocale.t(getContext(),"إطارات سطح اللعبة، ذاكرة النظام، حرارة البطارية","Guest-surface FPS, system RAM, battery temperature"));
        }
        if(attached)handler.postDelayed(this,1000);
    }
    private void position(){if(!(getParent()instanceof View))return;View parent=(View)getParent();setX(number("hub_hud_x",.02f,0,1)*Math.max(0,parent.getWidth()-getWidth()));setY(number("hub_hud_y",.025f,0,1)*Math.max(0,parent.getHeight()-getHeight()));}
    private boolean drag(View v,MotionEvent e){if(prefs.getBoolean("hub_hud_locked",false))return false;switch(e.getActionMasked()){
        case MotionEvent.ACTION_DOWN:downX=e.getRawX();downY=e.getRawY();startX=getX();startY=getY();getParent().requestDisallowInterceptTouchEvent(true);return true;
        case MotionEvent.ACTION_MOVE:if(getParent()instanceof View){View p=(View)getParent();setX(Math.max(0,Math.min(p.getWidth()-getWidth(),startX+e.getRawX()-downX)));setY(Math.max(0,Math.min(p.getHeight()-getHeight(),startY+e.getRawY()-downY)));}return true;
        case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:if(getParent()instanceof View){View p=(View)getParent();prefs.edit().putFloat("hub_hud_x",getX()/Math.max(1,p.getWidth()-getWidth())).putFloat("hub_hud_y",getY()/Math.max(1,p.getHeight()-getHeight())).apply();}getParent().requestDisallowInterceptTouchEvent(false);return true;
    }return false;}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();attached=true;prefs.registerOnSharedPreferenceChangeListener(this);handler.post(this);post(this::position);}
    @Override protected void onDetachedFromWindow(){attached=false;handler.removeCallbacksAndMessages(null);prefs.unregisterOnSharedPreferenceChangeListener(this);super.onDetachedFromWindow();}
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){super.onSizeChanged(w,h,ow,oh);post(this::position);}
    @Override public void onSharedPreferenceChanged(SharedPreferences p,String key){if(key!=null&&key.startsWith("hub_hud_")){if(key.equals("hub_hud_x")||key.equals("hub_hud_y"))position();else build();}}
}
