package com.winlator.latchi;

import android.content.Context;
import android.os.*;
import com.winlator.container.Container;
import com.winlator.container.ContainerManager;
import com.winlator.core.FileUtils;
import com.winlator.core.TarCompressorUtils;
import com.winlator.xenvironment.RootFS;
import com.winlator.xenvironment.RootFSInstaller;
import org.json.JSONObject;
import java.io.*;
import java.lang.ref.WeakReference;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.concurrent.*;

/** Offline, hash-verified, staged bootstrap. Existing working prefixes and user game settings are preserved. */
public final class HubRuntime {
    public interface Listener{void onRuntimeState(State state);}
    public static final class State{public final String message,error;public final int progress;public final boolean ready;State(String m,int p,boolean r,String e){message=m;progress=p;ready=r;error=e;}}
    public static final String SOURCE_COMMIT="3981d86efa4f333b2a34a7da8b6521476cd8c8b9";
    public static final long ARCHIVE_BYTES=65254618L;
    public static final String ARCHIVE_SHA256="aeea2938cc63b0708cb2da999b5a0e3915229b6ab4eac13de061c87f34ffc1dc";
    private static final ExecutorService WORKER=Executors.newSingleThreadExecutor();private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static WeakReference<Listener> listener=new WeakReference<>(null);private static volatile State state=new State("",0,false,null);private static boolean running;
    public static synchronized void attach(Listener l){listener=new WeakReference<>(l);MAIN.post(()->l.onRuntimeState(state));}
    public static synchronized void detach(Listener l){if(listener.get()==l)listener.clear();}
    public static State state(){return state;}
    private static void update(String msg,int p,boolean ready,String error){state=new State(msg,p,ready,error);MAIN.post(()->{Listener l=listener.get();if(l!=null)l.onRuntimeState(state);});}
    public static File archive(Context c){return new File(c.getFilesDir(),"runtime/rootfs.tzst");}
    private static String t(Context c,String ar,String en){return HubLocale.t(c,ar,en);}
    public static synchronized void ensure(Context supplied){
        if(running||state.ready)return;running=true;Context c=supplied.getApplicationContext();WORKER.execute(()->{
            try{RootFS root=RootFS.find(c);
                if(!root.isValid()){
                    update(t(c,"تجهيز الموارد دون إنترنت…","Preparing offline resources…"),0,false,null);
                    if(c.getFilesDir().getUsableSpace()<2L*1024*1024*1024)throw new IOException(t(c,"تحتاج التهيئة إلى 2 GB متاحة.","Setup needs 2 GB of available storage."));
                    File source=archive(c);if(!verified(source))copyEmbedded(c,source);
                    File target=root.getRootDir(),stage=new File(c.getFilesDir(),"rootfs-installing");
                    if(target.exists()&&target.list()!=null&&target.list().length>0)throw new IOException(t(c,"توجد تهيئة غير مكتملة. لم تُحذف بياناتك؛ راجع أدوات الإصلاح.","An incomplete installation exists. No user data was removed; check repair tools."));
                    if(stage.exists())FileUtils.delete(stage);if(!stage.mkdirs())throw new IOException("Cannot create runtime staging directory");
                    update(t(c,"فك موارد التشغيل…","Unpacking runtime…"),65,false,null);long[] count={0};
                    boolean ok=TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD,source,stage,(file,size)->{if(++count[0]%300==0)update(t(c,"تجهيز الملفات: ","Preparing files: ")+count[0],-1,false,null);return file;});
                    if(!ok||!new File(stage,"opt/wine").isDirectory()||!new File(stage,"usr").isDirectory())throw new IOException("Runtime extraction failed");
                    update(t(c,"إكمال التهيئة…","Finalizing setup…"),90,false,null);NativePaths.relocateRootfs(c,stage);File marker=new File(stage,".winlator/.rfs_version");marker.getParentFile().mkdirs();try(FileOutputStream out=new FileOutputStream(marker)){out.write(String.valueOf(RootFSInstaller.LATEST_VERSION).getBytes("UTF-8"));out.getFD().sync();}
                    if(target.exists()&&!target.delete())throw new IOException("Cannot commit runtime");if(!stage.renameTo(target))throw new IOException("Runtime commit failed");
                }
                update(t(c,"تجهيز مساحة اللعب…","Preparing game space…"),95,false,null);ContainerManager manager=new ContainerManager(c);
                if(managedContainer(manager)==null){JSONObject data=new JSONObject().put("name","LATCHI HUB").put("screenSize","1280x720").put("graphicsDriver",PerformancePlan.DEFAULT_DRIVER).put("extraData",new JSONObject().put("latchiManaged","1").put("appVersion","33")).put("box64Preset","PERFORMANCE").put("envVars",new PerformancePlan("performance",null,null,false).environment());Container container=manager.createContainer(data);if(container==null)throw new IOException("Cannot create game container");container.putExtra("latchiManaged","1");container.saveData();}
                update(t(c,"جاهز","Ready"),100,true,null);
            }catch(Exception e){update(t(c,"تعذرت التهيئة","Setup failed"),0,false,e.getMessage()==null?e.getClass().getSimpleName():e.getMessage());}
            finally{synchronized(HubRuntime.class){running=false;}}
        });
    }
    public static Container managedContainer(ContainerManager m){for(Container c:m.getContainers())if("1".equals(c.getExtra("latchiManaged")))return c;return null;}
    private static boolean verified(File file)throws Exception{if(!file.isFile()||file.length()!=ARCHIVE_BYTES)return false;MessageDigest d=MessageDigest.getInstance("SHA-256");byte[] b=new byte[65536];int n;try(InputStream in=new FileInputStream(file)){while((n=in.read(b))!=-1)d.update(b,0,n);}return ARCHIVE_SHA256.equals(hex(d.digest()));}
    private static String hex(byte[] bytes){StringBuilder h=new StringBuilder();for(byte b:bytes)h.append(String.format(Locale.ROOT,"%02x",b&255));return h.toString();}
    private static void copyEmbedded(Context c,File destination)throws Exception{
        destination.getParentFile().mkdirs();File partial=new File(destination.getPath()+".part");long total=0,last=0;MessageDigest digest=MessageDigest.getInstance("SHA-256");
        try(InputStream in=c.getAssets().open("runtime/rootfs.tzst");FileOutputStream out=new FileOutputStream(partial)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){total+=n;if(total>ARCHIVE_BYTES)throw new IOException("Bundled runtime exceeds pinned size");out.write(b,0,n);digest.update(b,0,n);if(SystemClock.uptimeMillis()-last>200){last=SystemClock.uptimeMillis();update(t(c,"نسخ الموارد المضمّنة…","Copying bundled runtime…"),(int)(total*60/ARCHIVE_BYTES),false,null);}}out.getFD().sync();}
        if(total!=ARCHIVE_BYTES||!ARCHIVE_SHA256.equals(hex(digest.digest()))){partial.delete();throw new IOException("Bundled runtime SHA-256 mismatch; reinstall the complete application package");}
        if(destination.exists()&&!destination.delete())throw new IOException("Cannot replace invalid runtime archive");if(!partial.renameTo(destination))throw new IOException("Cannot commit runtime archive");
    }
}
