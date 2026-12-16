package com.winlator.latchi;

import android.content.Context;
import android.content.res.Configuration;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.preference.PreferenceManager;
import com.winlator.container.*;
import com.winlator.core.*;
import com.winlator.inputcontrols.*;
import com.winlator.widget.InputControlsView;
import com.winlator.xenvironment.RootFS;
import java.io.*;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.time.Duration;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** JVM Android framework tests, NOT physical-phone/Adreno/FPS validation. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,qualifiers="w411dp-h891dp-port",shadows=HubTests.HostOs.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class HubTests {
    /** Robolectric's default Os shim does not create symlinks. Use real host POSIX file I/O.
     * This deliberately does not claim that Bionic/JNI or guest ARM binaries were executed. */
    @Implements(android.system.Os.class)
    public static class HostOs {
        @Implementation protected static void symlink(String target,String link)throws android.system.ErrnoException{
            try{Files.createSymbolicLink(new File(link).toPath(),new File(target).toPath());}
            catch(IOException e){throw new android.system.ErrnoException("symlink",5,e);}
        }
        @Implementation protected static String readlink(String path)throws android.system.ErrnoException{
            try{return Files.readSymbolicLink(new File(path).toPath()).toString();}
            catch(IOException e){throw new android.system.ErrnoException("readlink",5,e);}
        }
        @Implementation protected static void chmod(String path,int mode)throws android.system.ErrnoException{
            java.util.Set<java.nio.file.attribute.PosixFilePermission> permissions=java.util.EnumSet.noneOf(java.nio.file.attribute.PosixFilePermission.class);
            java.nio.file.attribute.PosixFilePermission[] bits={java.nio.file.attribute.PosixFilePermission.OTHERS_EXECUTE,java.nio.file.attribute.PosixFilePermission.OTHERS_WRITE,java.nio.file.attribute.PosixFilePermission.OTHERS_READ,java.nio.file.attribute.PosixFilePermission.GROUP_EXECUTE,java.nio.file.attribute.PosixFilePermission.GROUP_WRITE,java.nio.file.attribute.PosixFilePermission.GROUP_READ,java.nio.file.attribute.PosixFilePermission.OWNER_EXECUTE,java.nio.file.attribute.PosixFilePermission.OWNER_WRITE,java.nio.file.attribute.PosixFilePermission.OWNER_READ};
            for(int i=0;i<bits.length;i++)if((mode&(1<<i))!=0)permissions.add(bits[i]);
            try{Files.setPosixFilePermissions(new File(path).toPath(),permissions);}
            catch(IOException e){throw new android.system.ErrnoException("chmod",5,e);}
        }
    }
    Context context;HubLibrary library;
    @Before public void prepare()throws Exception{
        context=RuntimeEnvironment.getApplication();FileUtils.clear(context.getFilesDir());
        PreferenceManager.getDefaultSharedPreferences(context).edit().clear().putBoolean("hub_auto_updates",false).putBoolean("hub_online_covers",false).putString("hub_language","ar").commit();
        library=new HubLibrary(context);
        setRuntimeState(new HubRuntime.State("TEST READY",100,true,null));
    }
    static void setRuntimeState(HubRuntime.State state)throws Exception{Field f=HubRuntime.class.getDeclaredField("state");f.setAccessible(true);f.set(null,state);}
    static TextView findText(View view,String value){
        if(view instanceof TextView&&value.equals(((TextView)view).getText().toString()))return (TextView)view;
        if(view instanceof ViewGroup)for(int i=0;i<((ViewGroup)view).getChildCount();i++){TextView v=findText(((ViewGroup)view).getChildAt(i),value);if(v!=null)return v;}
        return null;
    }
    static void put(File file,String value)throws Exception{file.getParentFile().mkdirs();Files.write(file.toPath(),value.getBytes(StandardCharsets.UTF_8));}
    JSONObject sampleProfile()throws Exception{
        try(InputStream in=context.getAssets().open("inputcontrols/profiles/controls-4.icp")){
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)bytes.write(b,0,n);
            return new JSONObject(bytes.toString("UTF-8"));
        }
    }
    @Test public void dashboardGuestSplashSettingsAndRotation()throws Exception{
        try(ActivityController<GameHubActivity> c=Robolectric.buildActivity(GameHubActivity.class).setup()){
            GameHubActivity a=c.get();assertNotNull(findText(a.getWindow().getDecorView(),"HUB"));
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1200));
            assertNotNull(findText(a.getWindow().getDecorView(),"LATCHI HUB"));
            assertNotNull(findText(a.getWindow().getDecorView(),"إضافة لعبة"));
            assertNull(findText(a.getWindow().getDecorView(),"ALPHA 01"));
            findText(a.getWindow().getDecorView(),"الإعدادات").performClick();
            assertNotNull(findText(a.getWindow().getDecorView(),"حفظ الإعدادات ZIP"));
            Configuration landscape=new Configuration(a.getResources().getConfiguration());landscape.orientation=Configuration.ORIENTATION_LANDSCAPE;
            a.getResources().updateConfiguration(landscape,a.getResources().getDisplayMetrics());a.onConfigurationChanged(landscape);
            assertNotNull(findText(a.getWindow().getDecorView(),"الموارد"));
            findText(a.getWindow().getDecorView(),"الألعاب").performClick();assertNotNull(findText(a.getWindow().getDecorView(),"ألعابي"));
            findText(a.getWindow().getDecorView(),"EN").performClick();assertNotNull(findText(a.getWindow().getDecorView(),"My games"));
        }
    }
    @Test public void gameFolderAndDosSubdirectoryArePreserved()throws Exception{
        HubLibrary.Game g=library.add("Game","/storage/1234-ABCD/Game/bin/game.exe","/storage/1234-ABCD/Game");
        HubLibrary loaded=new HubLibrary(context);assertEquals(g.rootPath,loaded.games().get(0).rootPath);
        Container container=new Container(1);container.setDrives("D:"+g.rootPath);
        assertEquals("D:\\bin\\game.exe",WineUtils.unixToDOSPath(g.path,container));
        assertEquals("turnip",GraphicsDrivers.parseIdentifiers(new PerformancePlan(null,null,null,false).graphicsDriver)[0]);
        assertEquals("gladio",GraphicsDrivers.parseIdentifiers(new PerformancePlan(null,null,null,false).graphicsDriver)[1]);
        assertEquals("zink",GraphicsDrivers.parseIdentifiers(new PerformancePlan(null,null,null,false,"turnip,zink").graphicsDriver)[1]);
    }
    @Test public void invalidLibraryDoesNotReplaceMemoryOrDisk()throws Exception{
        HubLibrary.Game g=library.add("Keep","/storage/Games/keep.exe");String previous=library.exportJson();
        JSONObject invalid=new JSONObject(previous);invalid.getJSONArray("games").getJSONObject(0).put("rootPath","/storage/Other");
        assertThrows(Exception.class,()->library.restore(invalid.toString()));assertSame(g,library.games().get(0));
        assertEquals(previous,library.exportJson());assertEquals(previous,new HubLibrary(context).exportJson());
    }
    @Test public void oldDashboardBackupStillImportsWithoutTouchingControls()throws Exception{
        library.add("Old","/storage/Old/game.exe");String backup=library.exportJson();
        put(new File(context.getFilesDir(),"profiles/controls-4.icp"),sampleProfile().toString());
        PreferenceManager.getDefaultSharedPreferences(context).edit().putFloat("cursor_speed",1.75f).commit();
        HubBackup.restore(context,library,backup);
        assertTrue(new File(context.getFilesDir(),"profiles/controls-4.icp").isFile());
        assertEquals(1.75f,PreferenceManager.getDefaultSharedPreferences(context).getFloat("cursor_speed",1),0.001f);
    }
    @Test public void settingsControlsAndPreferencesRoundTrip()throws Exception{
        library.add("لعبتي","/storage/Game/bin/Game.exe","/storage/Game");
        put(new File(context.getFilesDir(),"profiles/controls-4.icp"),sampleProfile().toString());
        PreferenceManager.getDefaultSharedPreferences(context).edit().putFloat("cursor_speed",1.5f).putBoolean("move_cursor_to_touchpoint",true).putString("current_graphics_driver","DEVICE-CACHE-NOT-BACKED-UP").commit();
        String backup=HubBackup.exportJson(context,library);ByteArrayOutputStream archive=new ByteArrayOutputStream();SettingsArchive.write(archive,backup);
        library.remove(library.games().get(0));FileUtils.delete(new File(context.getFilesDir(),"profiles"));
        PreferenceManager.getDefaultSharedPreferences(context).edit().putFloat("cursor_speed",.5f).commit();
        HubBackup.restore(context,library,SettingsArchive.read(new ByteArrayInputStream(archive.toByteArray())));
        assertEquals("لعبتي",library.games().get(0).title);assertEquals("/storage/Game",library.games().get(0).rootPath);
        assertEquals(1.5f,PreferenceManager.getDefaultSharedPreferences(context).getFloat("cursor_speed",1),0.001f);
        assertTrue(PreferenceManager.getDefaultSharedPreferences(context).getBoolean("move_cursor_to_touchpoint",false));
        assertTrue(new File(context.getFilesDir(),"profiles/controls-4.icp").isFile());
        assertFalse(new JSONObject(backup).getJSONObject("customizations").getJSONObject("preferences").has("current_graphics_driver"));
        assertFalse(new File(context.getFilesDir(),"latchi-restore-journal.json").exists());
    }
    @Test public void invalidCustomizationsCannotPartiallyRestore()throws Exception{
        library.add("Keep","/storage/Keep/game.exe");String before=library.exportJson();
        JSONObject root=new JSONObject(HubBackup.exportJson(context,library));
        root.getJSONObject("customizations").getJSONObject("preferences").put("arbitrary_command","do not execute");
        final String invalidPreferences=root.toString();assertThrows(Exception.class,()->HubBackup.restore(context,library,invalidPreferences));assertEquals(before,library.exportJson());
        root=new JSONObject(HubBackup.exportJson(context,library));JSONObject p=sampleProfile();p.getJSONArray("elements").getJSONObject(0).put("bindings",new JSONArray().put("UNKNOWN_BINDING"));
        root.getJSONObject("customizations").put("profiles",new JSONArray().put(p));final String broken=root.toString();
        assertThrows(Exception.class,()->HubBackup.restore(context,library,broken));assertEquals(before,library.exportJson());
        assertFalse(new File(context.getFilesDir(),"latchi-restore-journal.json").exists());
    }
    @Test public void interruptedRestoreRollsBackOnStartup()throws Exception{
        library.add("Before","/storage/Before/game.exe");JSONObject oldLibrary=new JSONObject(library.exportJson());
        put(new File(context.getFilesDir(),"latchi-restore-old-profiles/controls-4.icp"),sampleProfile().toString());
        put(new File(context.getFilesDir(),"profiles/controls-99.icp"),sampleProfile().put("id",99).toString());
        JSONObject journal=new JSONObject().put("library",oldLibrary).put("preferences",new JSONObject().put("cursor_speed",1.25)).put("hadProfiles",true);
        put(new File(context.getFilesDir(),"latchi-restore-journal.json"),journal.toString());
        library.add("During interrupted import","/storage/During/game.exe");
        PreferenceManager.getDefaultSharedPreferences(context).edit().putFloat("cursor_speed",3f).commit();
        HubBackup.recover(context,library);
        assertEquals(1,library.games().size());assertEquals("Before",library.games().get(0).title);
        assertTrue(new File(context.getFilesDir(),"profiles/controls-4.icp").isFile());assertFalse(new File(context.getFilesDir(),"profiles/controls-99.icp").exists());
        assertEquals(1.25f,PreferenceManager.getDefaultSharedPreferences(context).getFloat("cursor_speed",1),.001f);
    }
    @Test public void controlsRescaleOnPortraitLandscapeChange()throws Exception{
        InputControlsView view=new InputControlsView(context);ControlsProfile profile=new ControlsProfile(context,1);profile.setName("Test");view.setEditMode(true);view.setProfile(profile);
        view.layout(0,0,1000,600);ControlElement element=new ControlElement(view);element.setX(200);element.setY(450);profile.addElement(element);
        view.layout(0,0,600,1000);
        assertEquals(120,element.getX());assertEquals(750,element.getY());assertTrue(view.getSnappingSize()>0);
        view.layout(0,0,1000,600);assertEquals(200,element.getX());assertEquals(450,element.getY());
    }
    @Test public void localScanDoesNotLoopOrEscapeThroughSymlinks()throws Exception{
        File root=new File(context.getFilesDir(),"Game"),outside=new File(context.getFilesDir(),"Other");
        put(new File(root,"bin/game.exe"),"test fixture, not an executable");put(new File(outside,"other.exe"),"test fixture");
        Files.createSymbolicLink(new File(root,"loop").toPath(),root.toPath());Files.createSymbolicLink(new File(root,"outside").toPath(),outside.toPath());
        assertEquals(1,GameFiles.scan(root).size());
    }
    @Test public void rootfsExtractionRelocationContainerAndRetryOnHost()throws Exception{
        File archive=new File("../.cache/original-assets/rootfs.tzst");Assume.assumeTrue("prepare_assets.py provides the pinned rootfs fixture",archive.isFile());
        assertEquals(HubRuntime.ARCHIVE_BYTES,archive.length());
        File stage=new File(context.getFilesDir(),"rootfs");assertTrue(stage.mkdirs());
        assertTrue("actual Java tar/zstd extraction",TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD,archive,stage));
        NativePaths.relocateRootfs(context,stage);NativePaths.relocateRootfs(context,stage); // idempotent retry
        JSONObject manifest;
        try(InputStream in=context.getAssets().open("runtime-relocations.json")){ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)out.write(b,0,n);manifest=new JSONObject(out.toString("UTF-8"));}
        JSONArray files=manifest.getJSONArray("files");assertEquals(165,files.length());
        for(int i=0;i<files.length();i++){
            JSONObject f=files.getJSONObject(i);byte[] data=Files.readAllBytes(new File(stage,f.getString("path")).toPath());
            StringBuilder hex=new StringBuilder();for(byte v:MessageDigest.getInstance("SHA-256").digest(data))hex.append(String.format(java.util.Locale.ROOT,"%02x",v&255));
            assertEquals(f.getString("after"),hex.toString());
        }
        assertTrue(Files.isSymbolicLink(new File(stage,"etc/fonts/conf.d/80-delicious.conf").toPath()));
        RootFS.find(context).createRFSVersionFile(23);ContainerManager manager=new ContainerManager(context);
        Container container=manager.createContainer(new JSONObject().put("name","LATCHI test").put("extraData",new JSONObject().put("latchiManaged","1")));
        assertNotNull("real bundled container extraction",container);assertNotNull(HubRuntime.managedContainer(new ContainerManager(context)));
        assertTrue(new File(container.getRootDir(),".wine/drive_c/windows/system32/kernel32.dll").isFile());
        assertEquals("/data/data/dz.latchi.gh/files/rootfs",Files.readSymbolicLink(new File(container.getRootDir(),".wine/dosdevices/z:").toPath()).toString());
        File incomplete=new File(stage,"home/xuser-99");assertTrue(incomplete.mkdir());put(new File(incomplete,"keep-save.dat"),"preserve");
        ContainerManager afterCrash=new ContainerManager(context);assertEquals(100,afterCrash.getNextContainerId());assertEquals(1,afterCrash.getContainers().size());assertTrue(new File(incomplete,"keep-save.dat").isFile());
        JSONObject first=files.getJSONObject(0);File damaged=new File(stage,first.getString("path"));byte[] bytes=Files.readAllBytes(damaged.toPath());bytes[0]^=1;Files.write(damaged.toPath(),bytes);
        assertThrows(Exception.class,()->NativePaths.relocateRootfs(context,stage));
    }
}
