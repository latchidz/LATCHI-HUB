package com.winlator.latchi;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

/** Small native design system: no WebView, UI network assets, animation loop or external font. */
public final class HubUi {
    public static final int BG=0xff0a0e12, PANEL=0xff141b22, LIFT=0xff1c2630, LINE=0xff28353d;
    public static final int TEXT=0xffeef5f2, MUTED=0xff91a3ad, ACCENT=0xff73e7bb, GOLD=0xffffc776;
    public final Context c;
    public HubUi(Context context){c=context;}
    public int dp(float n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
    public GradientDrawable shape(int color,int radius,boolean border){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(border)d.setStroke(dp(1),LINE);return d;}
    public TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(c);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setFontFeatureSettings("kern");if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return t;}
    public LinearLayout col(){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.VERTICAL);return l;}
    public LinearLayout row(){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    public View gap(int n){View v=new View(c);v.setLayoutParams(new LinearLayout.LayoutParams(1,dp(n)));return v;}
    public void add(LinearLayout p,View v,int h){p.addView(v,new LinearLayout.LayoutParams(-1,h<0?h:dp(h)));}
    public void weight(LinearLayout p,View v,int margin){LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(0,-2,1);q.setMarginStart(dp(margin));p.addView(v,q);}
    public TextView button(String s,boolean primary,Runnable action){TextView t=text(s,13,primary?BG:TEXT,true);t.setGravity(Gravity.CENTER);t.setMinHeight(dp(46));t.setPadding(dp(14),dp(10),dp(14),dp(10));t.setBackground(shape(primary?ACCENT:LIFT,13,false));t.setContentDescription(s);t.setClickable(true);t.setFocusable(true);t.setOnClickListener(v->action.run());return t;}
    /** Explicitly styled selected/dropdown rows, independent of the Activity's platform Spinner theme. */
    public Spinner spinner(String[] items,int selected){
        Spinner spinner=new Spinner(c,Spinner.MODE_DROPDOWN);
        spinner.setAdapter(new ArrayAdapter<String>(c,android.R.layout.simple_spinner_item,items){
            private View label(int position,boolean dropdown){TextView v=text(items[position]+(dropdown?"":"  ▾"),13,TEXT,false);v.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);v.setMinHeight(dp(48));v.setPadding(dp(12),dp(6),dp(12),dp(6));v.setMaxLines(1);v.setEllipsize(android.text.TextUtils.TruncateAt.END);v.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG_LTR);v.setBackgroundColor(dropdown?PANEL:LIFT);return v;}
            @Override public View getView(int position,View recycled,ViewGroup parent){return label(position,false);}
            @Override public View getDropDownView(int position,View recycled,ViewGroup parent){return label(position,true);}
        });
        spinner.setClipToOutline(true);spinner.setPopupBackgroundDrawable(shape(PANEL,10,true));spinner.setBackground(shape(LIFT,10,true));spinner.setSelection(Math.max(0,Math.min(items.length-1,selected)));return spinner;
    }
    public void section(LinearLayout p,String title){p.addView(gap(18));add(p,text(title,12,ACCENT,true),-2);p.addView(gap(10));}
    public void slider(LinearLayout p,String title,int max,int initial,java.util.function.IntConsumer action){TextView label=text(title,12,MUTED,false);add(p,label,-2);SeekBar seek=new SeekBar(c);seek.setMax(max);seek.setProgress(initial);add(p,seek,40);seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}public void onProgressChanged(SeekBar s,int n,boolean user){if(user)action.accept(n);}});}
}
