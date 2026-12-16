package com.winlator.latchi;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.*;
import android.os.*;
import android.util.LruCache;
import android.view.*;
import android.widget.*;
import androidx.preference.PreferenceManager;
import com.winlator.core.FileUtils;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
import java.lang.reflect.Field;
import java.time.Duration;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** Real Android framework drawing on JVM, with explicitly fictional poster fixtures. NOT phone/game screenshots. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="ar-rDZ-w411dp-h891dp-port")
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class HubModernUiTest {
    @Before public void prepare()throws Exception{
        Context context=RuntimeEnvironment.getApplication();FileUtils.clear(context.getFilesDir());PreferenceManager.getDefaultSharedPreferences(context).edit().clear().putBoolean("hub_auto_updates",false).putBoolean("hub_online_covers",false).putString("hub_language","ar").commit();HubTests.setRuntimeState(new HubRuntime.State("Ready",100,true,null));
        HubLibrary library=new HubLibrary(context);String[] names={"NEON DRIVE","SKYLINE","VECTOR OPS","AFTERLIGHT"};int[] colors={0xff156756,0xff29556e,0xff824e35,0xff4e4279};Field f=CoverArt.class.getDeclaredField("CACHE");f.setAccessible(true);LruCache<String,Bitmap> cache=(LruCache<String,Bitmap>)f.get(null);
        for(int i=0;i<names.length;i++){HubLibrary.Game g=library.add(names[i],"/storage/Games/"+i+"/game.exe");Bitmap image=Bitmap.createBitmap(480,680,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(image);Paint p=new Paint(3);p.setShader(new LinearGradient(0,0,480,680,new int[]{colors[i],0xff0e151c},null,Shader.TileMode.CLAMP));canvas.drawRect(0,0,480,680,p);p.setShader(null);p.setColor(0x5573e7bb);for(int n=0;n<7;n++){canvas.drawLine(20+n*80,0,-200+n*120,680,p);p.setStrokeWidth(12+n*2);}p.setColor(0xffeef5f2);p.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD));p.setTextSize(51);canvas.drawText(names[i].split(" ")[0],30,480,p);p.setTextSize(23);canvas.drawText("ARTWORK TEST FIXTURE",30,525,p);cache.put(g.id,image);}
    }
    @Test public void bilingualPosterLibraryDetailsProfilesAndRotation()throws Exception{
        try(ActivityController<GameHubActivity> c=Robolectric.buildActivity(GameHubActivity.class).setup()){
            GameHubActivity a=c.get();capture(a,"splash-portrait",411,891);shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1200));assertNotNull(HubTests.findText(a.getWindow().getDecorView(),"ألعابي"));assertNull(HubTests.findText(a.getWindow().getDecorView(),"●  وضع الزائر"));capture(a,"library-portrait-ar",411,891);
            ((View)HubTests.findText(a.getWindow().getDecorView(),"NEON DRIVE").getParent()).performClick();androidx.appcompat.app.AlertDialog detail=(androidx.appcompat.app.AlertDialog)org.robolectric.shadows.ShadowDialog.getLatestDialog();assertTrue(detail.isShowing());assertNotNull(HubTests.findText(detail.getWindow().getDecorView(),"▶  العب"));captureView(detail.getWindow().getDecorView(),"game-details-ar",390,640);HubTests.findText(detail.getWindow().getDecorView(),"الإعدادات").performClick();androidx.appcompat.app.AlertDialog profile=(androidx.appcompat.app.AlertDialog)org.robolectric.shadows.ShadowDialog.getLatestDialog();assertNotNull(HubTests.findText(profile.getWindow().getDecorView(),"الدقة الداخلية"));captureView(profile.getWindow().getDecorView(),"game-profile-ar",390,640);profile.getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick();
            landscape(a);capture(a,"library-landscape-ar",891,411);HubTests.findText(a.getWindow().getDecorView(),"EN").performClick();assertNotNull(HubTests.findText(a.getWindow().getDecorView(),"My games"));capture(a,"library-landscape-en",891,411);HubTests.findText(a.getWindow().getDecorView(),"Settings").performClick();assertNotNull(HubTests.findText(a.getWindow().getDecorView(),"App updates"));capture(a,"settings-landscape-en",891,411);
        }
    }
    @Test public void gameSidebarAndHudAreNativeAndScrollable()throws Exception{
        try(ActivityController<GameHubActivity> c=Robolectric.buildActivity(GameHubActivity.class).setup()){
            GameHubActivity a=c.get();shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1200));landscape(a);FrameLayout root=new FrameLayout(a);root.setBackgroundColor(0xff121a21);a.setContentView(root);
            HubGameDrawer.Actions actions=new HubGameDrawer.Actions(){public void close(){}public void keyboard(){}public void controls(){}public void tasks(){}public void exit(){}public void fill(boolean b){}public void zoom(float n){}public void sharpen(boolean b){}public void look(int n){}};
            HubGameDrawer drawer=new HubGameDrawer(a,actions,false);root.addView(drawer,new FrameLayout.LayoutParams(340,-1,Gravity.RIGHT));assertNotNull(HubTests.findText(root,"الشاشة"));captureView(root,"game-drawer-display-ar",891,411);assertNotNull(HubTests.findText(root,"ملء الشاشة · دون قص  ▾"));HubTests.findText(root,"HUD").performClick();captureView(root,"game-drawer-hud-ar",891,411);assertNotNull(HubTests.findText(root,"التصميم"));assertNotNull(HubTests.findText(root,"أفقي  ▾"));
        }
    }
    private void landscape(GameHubActivity a){RuntimeEnvironment.setQualifiers("ar-rDZ-w891dp-h411dp-land");Configuration config=new Configuration(a.getResources().getConfiguration());config.orientation=Configuration.ORIENTATION_LANDSCAPE;config.screenWidthDp=891;config.screenHeightDp=411;a.getResources().updateConfiguration(config,a.getResources().getDisplayMetrics());a.onConfigurationChanged(config);}
    private void capture(GameHubActivity a,String name,int w,int h)throws Exception{captureView(a.getWindow().getDecorView(),name,w,h);}
    private void captureView(View v,String name,int w,int h)throws Exception{for(int i=0;i<3;i++){shadowOf(Looper.getMainLooper()).idle();v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));v.layout(0,0,w,h);}Bitmap bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);v.draw(new Canvas(bitmap));java.io.File dir=new java.io.File("../.cache/ui-captures-v020");dir.mkdirs();try(java.io.FileOutputStream out=new java.io.FileOutputStream(new java.io.File(dir,"simulated-api35-"+name+".png"))){assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,out));}bitmap.recycle();}
}
