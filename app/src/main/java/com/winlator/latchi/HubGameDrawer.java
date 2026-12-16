package com.winlator.latchi;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.view.*;
import android.widget.*;
import androidx.preference.PreferenceManager;

/** Original console-style in-game controls. Opening this drawer does not pause the game. */
public final class HubGameDrawer extends ScrollView {
    public interface Actions {void close();void keyboard();void controls();void tasks();void exit();void fill(boolean fill);void zoom(float n);void sharpen(boolean yes);void look(int preset);}
    private final Activity activity;private final HubUi ui;private final SharedPreferences prefs;private final Actions actions;
    private int page,look;private float zoom=1f;private boolean sharpen;private LinearLayout body;
    public HubGameDrawer(Activity a,Actions callbacks,boolean sharpenDefault){super(a);activity=a;actions=callbacks;sharpen=sharpenDefault;ui=new HubUi(a);prefs=PreferenceManager.getDefaultSharedPreferences(a);setFillViewport(true);setOverScrollMode(OVER_SCROLL_NEVER);setBackgroundColor(HubUi.BG);setLayoutDirection(HubLocale.ar(a)?LAYOUT_DIRECTION_RTL:LAYOUT_DIRECTION_LTR);render();}
    private String t(String ar,String en){return HubLocale.t(activity,ar,en);}
    private void render(){removeAllViews();body=ui.col();body.setPadding(ui.dp(20),ui.dp(22),ui.dp(20),ui.dp(20));addView(body,new LayoutParams(-1,-2));
        LinearLayout header=ui.row();ui.weight(header,ui.text("LATCHI HUB",18,HubUi.TEXT,true),0);header.addView(ui.button("×",false,actions::close),new LinearLayout.LayoutParams(ui.dp(44),ui.dp(44)));ui.add(body,header,-2);body.addView(ui.gap(5));ui.add(body,ui.text(t("لوحة اللعب","GAME PANEL"),10,HubUi.ACCENT,true),-2);body.addView(ui.gap(18));
        LinearLayout tabs=ui.row();ui.weight(tabs,ui.button(t("الشاشة","Display"),page==0,()->{page=0;render();}),0);ui.weight(tabs,ui.button("HUD",page==1,()->{page=1;render();}),6);ui.weight(tabs,ui.button(t("التحكم","Control"),page==2,()->{page=2;render();}),6);ui.add(body,tabs,-2);
        if(page==0)display();else if(page==1)hud();else controls();
        body.addView(ui.gap(22));ui.add(body,ui.button(t("خروج من اللعبة","Exit game"),false,actions::exit),-2);
    }
    private void toggle(String label,boolean initial,java.util.function.Consumer<Boolean> callback){Switch s=new Switch(activity);s.setText(label);s.setTextColor(HubUi.TEXT);s.setTextSize(13);s.setMinHeight(ui.dp(48));s.setPadding(0,ui.dp(4),0,ui.dp(4));s.setChecked(initial);ui.add(body,s,-2);s.setOnCheckedChangeListener((v,yes)->callback.accept(yes));}
    private void options(String label,String[] names,int chosen,java.util.function.IntConsumer callback){ui.add(body,ui.text(label,12,HubUi.MUTED,false),-2);Spinner s=ui.spinner(names,chosen);ui.add(body,s,48);final boolean[] first={true};s.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){}public void onItemSelected(AdapterView<?> p,View v,int n,long id){if(first[0]){first[0]=false;return;}callback.accept(n);}});}
    private void display(){
        ui.section(body,t("العرض","DISPLAY"));boolean fill=prefs.getBoolean("hub_fill_screen",true);
        options(t("مقاس الصورة","Image scaling"),new String[]{t("ملء الشاشة · دون قص","Fill screen · no crop"),t("النسبة الأصلية","Fit · original aspect")},fill?0:1,n->{prefs.edit().putBoolean("hub_fill_screen",n==0).apply();actions.fill(n==0);});
        ui.slider(body,t("تكبير الصورة","Image zoom"),100,Math.round((zoom-1f)*100),n->{zoom=1f+n/100f;actions.zoom(zoom);});
        float brightness=activity.getWindow().getAttributes().screenBrightness;ui.slider(body,t("سطوع الشاشة","Screen brightness"),90,brightness<0?70:Math.round(brightness*100)-10,n->{android.view.WindowManager.LayoutParams q=activity.getWindow().getAttributes();q.screenBrightness=(n+10)/100f;activity.getWindow().setAttributes(q);});
        AudioManager audio=(AudioManager)activity.getSystemService(Context.AUDIO_SERVICE);if(audio!=null)ui.slider(body,t("الصوت","Media volume"),audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC),audio.getStreamVolume(AudioManager.STREAM_MUSIC),n->audio.setStreamVolume(AudioManager.STREAM_MUSIC,n,0));
        ui.section(body,t("الصورة","PICTURE"));toggle(t("حدة إضافية","Spatial sharpening"),sharpen,yes->{sharpen=yes;actions.sharpen(yes);});
        options(t("ألوان SDR","SDR colour look"),new String[]{t("طبيعي","Natural"),t("حيوي","Vivid"),t("سينمائي ناعم","Soft cinema")},look,n->{look=n;actions.look(n);});
    }
    private void hud(){
        ui.section(body,t("مؤشرات الأداء","PERFORMANCE OVERLAY"));
        toggle(t("إظهار HUD","Show HUD"),prefs.getBoolean("hub_hud_enabled",true),yes->prefs.edit().putBoolean("hub_hud_enabled",yes).apply());
        options(t("التصميم","Layout"),new String[]{t("أفقي","Horizontal"),t("عمودي","Vertical"),t("مصغّر","Compact")},prefs.getInt("hub_hud_layout",0),n->prefs.edit().putInt("hub_hud_layout",n).apply());
        ui.slider(body,t("الحجم","Size"),100,Math.round((prefs.getFloat("hub_hud_size",1)-.6f)*100),n->prefs.edit().putFloat("hub_hud_size",.6f+n/100f).apply());
        ui.slider(body,t("الوضوح","Opacity"),80,Math.round(prefs.getFloat("hub_hud_opacity",.9f)*100)-20,n->prefs.edit().putFloat("hub_hud_opacity",(n+20)/100f).apply());
        toggle(t("ذاكرة النظام","System RAM"),prefs.getBoolean("hub_hud_ram",true),yes->prefs.edit().putBoolean("hub_hud_ram",yes).apply());
        toggle(t("حرارة البطارية","Battery temperature"),prefs.getBoolean("hub_hud_temp",true),yes->prefs.edit().putBoolean("hub_hud_temp",yes).apply());
        toggle(t("اسم GPU من اللعبة","Guest GPU info"),prefs.getBoolean("hub_hud_gpu",false),yes->prefs.edit().putBoolean("hub_hud_gpu",yes).apply());
        toggle(t("قفل موضع HUD","Lock HUD position"),prefs.getBoolean("hub_hud_locked",false),yes->prefs.edit().putBoolean("hub_hud_locked",yes).apply());
        body.addView(ui.gap(8));ui.add(body,ui.button(t("إعادة الموضع والحجم","Reset position & size"),false,()->prefs.edit().remove("hub_hud_x").remove("hub_hud_y").remove("hub_hud_size").remove("hub_hud_opacity").apply()),-2);
    }
    private void controls(){
        ui.section(body,t("الجلسة","SESSION"));ui.add(body,ui.button(t("أزرار اللمس ووحدة التحكم","Touch & controller"),false,actions::controls),-2);body.addView(ui.gap(8));ui.add(body,ui.button(t("لوحة المفاتيح","Keyboard"),false,actions::keyboard),-2);body.addView(ui.gap(8));ui.add(body,ui.button(t("مدير العمليات","Task manager"),false,actions::tasks),-2);
        ui.section(body,t("الحماية الحرارية","THERMAL GUARD"));int cutoff=ThermalPolicy.cutoff(prefs.getInt("hub_thermal_cutoff",43));options(t("إيقاف اللعبة عند حرارة البطارية","Stop game at battery temperature"),new String[]{"40°C","42°C","43°C"},cutoff==40?0:cutoff==42?1:2,n->prefs.edit().putInt("hub_thermal_cutoff",new int[]{40,42,43}[n]).apply());
        ui.add(body,ui.text(t("القراءة من حساس البطارية، لا من المعالج. الإغلاق التلقائي قد يفقد تقدمًا لم يُحفظ.","Battery sensor, not CPU temperature. Automatic exit can lose unsaved progress."),11,HubUi.MUTED,false),-2);
    }
}
