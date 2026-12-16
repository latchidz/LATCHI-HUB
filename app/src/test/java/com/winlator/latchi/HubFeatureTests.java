package com.winlator.latchi;

import android.app.Activity;
import android.content.*;
import android.content.pm.ActivityInfo;
import android.os.*;
import android.view.*;
import android.widget.*;
import androidx.preference.PreferenceManager;
import com.winlator.XServerDisplayActivity;
import com.winlator.core.FileUtils;
import com.winlator.widget.FrameRating;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** Framework/host tests only: no ARM JNI, phone GPU, Wine executable, game or hardware sensor is emulated here. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,shadows=HubTests.HostOs.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class HubFeatureTests {
    Context context;HubLibrary library;
    @Before public void setup()throws Exception{context=RuntimeEnvironment.getApplication();FileUtils.clear(context.getFilesDir());PreferenceManager.getDefaultSharedPreferences(context).edit().clear().putBoolean("hub_auto_updates",false).putBoolean("hub_online_covers",false).putString("hub_language","ar").commit();library=new HubLibrary(context);HubTests.setRuntimeState(new HubRuntime.State("Ready",100,true,null));}
    @Test public void allBaselineArchivesAndRuntimeAreAvailableOffline()throws Exception{
        JSONObject manifest;try(InputStream in=context.getAssets().open("offline-bundle.json")){manifest=new JSONObject(new String(in.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8));}
        assertFalse(manifest.getBoolean("first_run_requires_network"));JSONArray entries=manifest.getJSONArray("components");assertTrue(entries.length()>=15);
        for(int i=0;i<entries.length();i++){JSONObject e=entries.getJSONObject(i);try(InputStream in=context.getAssets().open(e.getString("asset"))){assertTrue(in.read()>=0);}}
        Method copy=HubRuntime.class.getDeclaredMethod("copyEmbedded",Context.class,File.class);copy.setAccessible(true);File archive=HubRuntime.archive(context);copy.invoke(null,context,archive);
        assertEquals(HubRuntime.ARCHIVE_BYTES,archive.length());MessageDigest digest=MessageDigest.getInstance("SHA-256");try(InputStream in=new FileInputStream(archive)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)digest.update(b,0,n);}StringBuilder h=new StringBuilder();for(byte b:digest.digest())h.append(String.format(java.util.Locale.ROOT,"%02x",b&255));assertEquals(HubRuntime.ARCHIVE_SHA256,h.toString());assertFalse(new File(archive.getPath()+".part").exists());
    }
    @Test public void upgradePreservesOldGameSettingsAndFreshInstallsDefaultTo720p()throws Exception{
        assertEquals("1280x720",library.resolution);library.resolution="960x540";library.add("Existing","/storage/Existing/game.exe");String old=library.exportJson();HubLibrary loaded=new HubLibrary(context);assertEquals("960x540",loaded.games().get(0).resolution);assertEquals(old,loaded.exportJson());
    }
    @Test public void hudThermalLanguageBackupRoundtripAndNoUpdaterState()throws Exception{
        SharedPreferences p=PreferenceManager.getDefaultSharedPreferences(context);p.edit().putFloat("hub_hud_size",1.6f).putFloat("hub_hud_opacity",.2f).putFloat("hub_hud_x",0).putFloat("hub_hud_y",1).putInt("hub_thermal_cutoff",42).putInt("hub_hud_layout",1).putString("hub_language","en").putString("hub_pending_update","DO-NOT-EXPORT").commit();String backup=HubBackup.exportJson(context,library);JSONObject prefs=new JSONObject(backup).getJSONObject("customizations").getJSONObject("preferences");assertFalse(prefs.has("hub_pending_update"));p.edit().putInt("hub_thermal_cutoff",43).putString("hub_language","ar").commit();HubBackup.restore(context,library,backup);assertEquals(42,p.getInt("hub_thermal_cutoff",0));assertEquals("en",p.getString("hub_language",""));assertEquals(1.6f,p.getFloat("hub_hud_size",0),.00001f);assertEquals(0,p.getFloat("hub_hud_x",-1),.00001f);
    }
    @Test public void invalidThermalAndHudPreferencesAreRejectedAtomically()throws Exception{
        String original=HubBackup.exportJson(context,library);for(String key:new String[]{"hub_thermal_cutoff","hub_hud_size","hub_language"}){JSONObject root=new JSONObject(original);JSONObject p=root.getJSONObject("customizations").getJSONObject("preferences");p.put(key,key.equals("hub_language")?"unexpected":99);assertThrows(Exception.class,()->HubBackup.restore(context,library,root.toString()));assertEquals("ar",PreferenceManager.getDefaultSharedPreferences(context).getString("hub_language",""));}
    }
    @Test public void batteryWatchdogTripsOnlyOnceAndUnregisters()throws Exception{
        context.sendStickyBroadcast(new Intent(Intent.ACTION_BATTERY_CHANGED).putExtra(BatteryManager.EXTRA_TEMPERATURE,390));AtomicInteger stops=new AtomicInteger();HubThermalGuard guard=new HubThermalGuard(context,stops::incrementAndGet);guard.start();shadowOf(Looper.getMainLooper()).idle();assertEquals(0,stops.get());context.sendStickyBroadcast(new Intent(Intent.ACTION_BATTERY_CHANGED).putExtra(BatteryManager.EXTRA_TEMPERATURE,430));shadowOf(Looper.getMainLooper()).idle();assertEquals(1,stops.get());context.sendStickyBroadcast(new Intent(Intent.ACTION_BATTERY_CHANGED).putExtra(BatteryManager.EXTRA_TEMPERATURE,450));shadowOf(Looper.getMainLooper()).idle();assertEquals(1,stops.get());guard.close();context.sendStickyBroadcast(new Intent(Intent.ACTION_BATTERY_CHANGED).putExtra(BatteryManager.EXTRA_TEMPERATURE,470));shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(3));assertEquals(1,stops.get());
    }
    @Test public void optionalComponentDeletionDoesNotTouchGamesOrFollowLinks()throws Exception{
        File game=new File(context.getFilesDir(),"Game/keep-save.dat");HubTests.put(game,"keep");File optional=new File(context.getFilesDir(),"installed_components/dxvk/dxvk-optional.tzst");HubTests.put(optional,"optional");File link=new File(optional.getParentFile(),"escape");Files.createSymbolicLink(link.toPath(),game.getParentFile().toPath());java.util.ArrayList<HubComponents.Entry> entries=HubComponents.removable(context);assertEquals(1,entries.size());HubComponents.remove(context,entries.get(0));assertFalse(optional.exists());assertTrue(game.isFile());assertTrue(Files.isSymbolicLink(link.toPath()));
    }
    @Test public void gameActivityIsLandscapeOnlyAndLibraryRotationIsSeparate()throws Exception{
        ActivityInfo info=context.getPackageManager().getActivityInfo(new ComponentName(context,XServerDisplayActivity.class),0);assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,info.screenOrientation);try(ActivityController<GameHubActivity> c=Robolectric.buildActivity(GameHubActivity.class).setup()){GameHubActivity a=c.get();shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1200));assertEquals(ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR,a.getRequestedOrientation());HubTests.findText(a.getWindow().getDecorView(),"↻ A").performClick();assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,a.getRequestedOrientation());HubTests.findText(a.getWindow().getDecorView(),"↻ L").performClick();assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT,a.getRequestedOrientation());}
    }
    @Test public void hudUsesBatteryValueAndRespondsToRealPreferences()throws Exception{
        context.sendStickyBroadcast(new Intent(Intent.ACTION_BATTERY_CHANGED).putExtra(BatteryManager.EXTRA_TEMPERATURE,395));try(ActivityController<Activity> c=Robolectric.buildActivity(Activity.class).setup()){Activity a=c.get();FrameLayout host=new FrameLayout(a);a.setContentView(host);FrameRating hud=new FrameRating(a);hud.setMode(FrameRating.Mode.FULL);host.addView(hud);hud.run();assertNotNull(HubTests.findText(host,"BAT 39.5°C"));PreferenceManager.getDefaultSharedPreferences(a).edit().putInt("hub_hud_layout",1).putFloat("hub_hud_opacity",.5f).commit();assertEquals(.5f,hud.getAlpha(),.001f);Field p=FrameRating.class.getDeclaredField("panel");p.setAccessible(true);assertEquals(LinearLayout.VERTICAL,((LinearLayout)p.get(hud)).getOrientation());host.measure(View.MeasureSpec.makeMeasureSpec(800,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(400,View.MeasureSpec.EXACTLY));host.layout(0,0,800,400);shadowOf(Looper.getMainLooper()).idle();SharedPreferences preferences=PreferenceManager.getDefaultSharedPreferences(a);preferences.edit().putFloat("hub_hud_x",.8f).putFloat("hub_hud_y",.8f).commit();shadowOf(Looper.getMainLooper()).idle();assertTrue(hud.getX()>100&&hud.getY()>100);preferences.edit().remove("hub_hud_x").remove("hub_hud_y").commit();shadowOf(Looper.getMainLooper()).idle();assertTrue(hud.getX()<100&&hud.getY()<100);}
    }
    @Test public void oneTapLanguageAlsoLocalizesAdvancedFrameworkResources()throws Exception{
        Context ar=HubLocale.wrap(context);assertEquals("الإعدادات",ar.getString(com.winlator.R.string.settings));assertEquals("وحدة التحكم",ar.getString(com.winlator.R.string.gamepad));
        HubLocale.toggle(context);Context en=HubLocale.wrap(context);assertEquals("Settings",en.getString(com.winlator.R.string.settings));assertEquals("Gamepad",en.getString(com.winlator.R.string.gamepad));assertFalse(HubLocale.ar(en));
    }
    /** Synthetic PackageManager metadata validates the refusal logic, not the real Android APK parser/installer. */
    @Test public void updaterRequiresSameIdentityNewerVersionAndSigningCertificate()throws Exception{
        android.content.pm.PackageManager pm=context.getPackageManager();org.robolectric.shadows.ShadowPackageManager shadow=shadowOf(pm);
        android.content.pm.PackageInfo own=shadow.getInternalMutablePackageInfo(context.getPackageName());own.setLongVersionCode(33002);
        own.signingInfo=org.robolectric.shadow.api.Shadow.newInstanceOf(android.content.pm.SigningInfo.class);shadowOf(own.signingInfo).setSignatures(new android.content.pm.Signature[]{new android.content.pm.Signature(new byte[]{1,2,3,4})});
        android.content.pm.PackageInfo candidate=new android.content.pm.PackageInfo();candidate.packageName=context.getPackageName();candidate.setLongVersionCode(33003);candidate.signingInfo=org.robolectric.shadow.api.Shadow.newInstanceOf(android.content.pm.SigningInfo.class);shadowOf(candidate.signingInfo).setSignatures(new android.content.pm.Signature[]{new android.content.pm.Signature(new byte[]{1,2,3,4})});
        File apk=new File(context.getFilesDir(),"updates/fixture.download.apk");HubTests.put(apk,"framework metadata fixture, not an APK");shadow.setPackageArchiveInfo(apk.getPath(),candidate);
        Method verify=HubUpdates.class.getDeclaredMethod("verifyPackage",Context.class,File.class,long.class);verify.setAccessible(true);verify.invoke(null,context,apk,33003L);
        shadowOf(candidate.signingInfo).setSignatures(new android.content.pm.Signature[]{new android.content.pm.Signature(new byte[]{9,9,9,9})});assertThrows(InvocationTargetException.class,()->verify.invoke(null,context,apk,33003L));
        shadowOf(candidate.signingInfo).setSignatures(new android.content.pm.Signature[]{new android.content.pm.Signature(new byte[]{1,2,3,4})});candidate.packageName="other.package";assertThrows(InvocationTargetException.class,()->verify.invoke(null,context,apk,33003L));
        candidate.packageName=context.getPackageName();candidate.setLongVersionCode(33002);assertThrows(InvocationTargetException.class,()->verify.invoke(null,context,apk,33002L));
    }
    @Test public void updateFileProviderAndPendingPathAreBounded()throws Exception{
        File apk=new File(context.getFilesDir(),"updates/latchi-hub-33003.apk");HubTests.put(apk,"provider fixture, not an APK");
        android.net.Uri uri=androidx.core.content.FileProvider.getUriForFile(context,context.getPackageName()+".FileProvider",apk);assertEquals("content",uri.getScheme());assertEquals(context.getPackageName()+".FileProvider",uri.getAuthority());
        android.content.pm.ProviderInfo provider=context.getPackageManager().resolveContentProvider(uri.getAuthority(),0);assertNotNull(provider);assertFalse(provider.exported);assertTrue(provider.grantUriPermissions);
        SharedPreferences p=PreferenceManager.getDefaultSharedPreferences(context);p.edit().putString("hub_pending_update",apk.getName()).commit();assertTrue(HubUpdates.hasPending(context));p.edit().putString("hub_pending_update","../"+apk.getName()).commit();assertFalse(HubUpdates.hasPending(context));
        File outside=new File(context.getFilesDir().getParentFile(),"not-shared.apk");assertThrows(IllegalArgumentException.class,()->androidx.core.content.FileProvider.getUriForFile(context,uri.getAuthority(),outside));
    }

}
