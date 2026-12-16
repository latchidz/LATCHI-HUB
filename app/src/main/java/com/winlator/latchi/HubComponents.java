package com.winlator.latchi;

import android.content.Context;
import androidx.preference.PreferenceManager;
import com.winlator.core.FileUtils;
import com.winlator.xenvironment.RootFS;
import java.io.*;
import java.nio.file.Files;
import java.util.*;

/** Only app-owned optional packages and rebuildable caches may be removed. Never games/prefixes/saves. */
public final class HubComponents {
    public static final class Entry {public final String name;public final File file;public final long bytes;Entry(String n,File f){name=n;file=f;bytes=size(f);} }
    private HubComponents(){}
    public static ArrayList<Entry> removable(Context c)throws IOException{
        ArrayList<Entry> out=new ArrayList<>();File base=new File(c.getFilesDir(),"installed_components");
        File[] types=base.listFiles();if(types!=null)for(File type:types){if(Files.isSymbolicLink(type.toPath())||!type.isDirectory())continue;File[] items=type.listFiles();if(items!=null)for(File f:items){if(!Files.isSymbolicLink(f.toPath())&&inside(base,f))out.add(new Entry(type.getName()+" / "+f.getName(),f));}}
        File runtime=HubRuntime.archive(c);if(runtime.isFile())out.add(new Entry(HubLocale.t(c,"نسخة أرشيف التهيئة المؤقتة","Runtime setup archive cache"),runtime));
        return out;
    }
    public static long size(File f){if(Files.isSymbolicLink(f.toPath()))return 0;if(f.isFile())return f.length();long n=0;File[] items=f.listFiles();if(items!=null)for(File p:items)n+=size(p);return n;}
    private static boolean inside(File root,File f)throws IOException{return f.getCanonicalPath().startsWith(root.getCanonicalPath()+File.separator);}
    public static void remove(Context c,Entry entry)throws IOException{
        File optional=new File(c.getFilesDir(),"installed_components");
        boolean archive=entry.file.getCanonicalFile().equals(HubRuntime.archive(c).getCanonicalFile());
        if(!archive&&!inside(optional,entry.file))throw new IOException("Refusing non-component path");
        if(Files.isSymbolicLink(entry.file.toPath()))throw new IOException("Refusing a component symlink");
        deleteNoFollow(entry.file);
    }
    private static void deleteNoFollow(File f)throws IOException{if(Files.isSymbolicLink(f.toPath())||f.isFile()){if(!f.delete())throw new IOException("Cannot remove component file");return;}File[] a=f.listFiles();if(a!=null)for(File x:a)deleteNoFollow(x);if(f.exists()&&!f.delete())throw new IOException("Cannot remove component directory");}
    public static long clearExpandedGraphics(Context c)throws IOException{
        File root=RootFS.find(c).getRootDir(),lib=RootFS.find(c).getLibDir();long bytes=0;
        if(!root.isDirectory())return 0;
        for(String n:new String[]{"libvulkan_freedreno.so","libvulkan_vortek.so","libGL.so.1.7.0"}){
            File f=new File(lib,n);if(!inside(root,f)&&!Files.isSymbolicLink(f.toPath()))throw new IOException("Unexpected graphics path");bytes+=f.length();if(f.exists()&&!f.delete())throw new IOException("Cannot clear expanded driver");
        }
        PreferenceManager.getDefaultSharedPreferences(c).edit().remove("current_graphics_driver").apply();return bytes;
    }
}
