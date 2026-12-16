package com.winlator.latchi;

import android.content.Context;
import android.net.Uri;
import android.os.Environment;
import android.provider.DocumentsContract;
import androidx.documentfile.provider.DocumentFile;
import java.io.*;
import java.util.*;

/** SAF supports phone storage, removable volumes and document providers without all-files access. */
public final class GameFiles {
    public interface Progress { void update(String message); }
    public static File directlyReadableDirectory(Uri uri) {
        try {
            if(!"com.android.externalstorage.documents".equals(uri.getAuthority()))return null;
            String[] parts=DocumentsContract.getTreeDocumentId(uri).split(":",2);
            if(parts.length!=2)return null;
            File base="primary".equalsIgnoreCase(parts[0])?Environment.getExternalStorageDirectory():new File("/storage",parts[0]);
            File result=new File(base,parts[1]);
            String root=base.getCanonicalPath(),path=result.getCanonicalPath();
            if(!(path.equals(root)||path.startsWith(root+File.separator)))return null;
            return result.isDirectory() && result.canRead() && result.list()!=null?result:null;
        }catch(Exception e){return null;}
    }
    public static ArrayList<File> scan(File root) throws IOException {
        ArrayList<File> result=new ArrayList<>();ArrayDeque<File> queue=new ArrayDeque<>();queue.add(root);int count=0;HashSet<String> visited=new HashSet<>();
        String canonical=root.getCanonicalPath()+File.separator;
        while(!queue.isEmpty()){
            File dir=queue.removeFirst();if(!visited.add(dir.getCanonicalPath()))continue;File[] files=dir.listFiles();if(files==null)continue;
            for(File file:files){
                if(++count>150000)throw new IOException("المجلد كبير جدًا. اختر مجلد لعبة واحدة فقط.");
                if(!file.getCanonicalPath().startsWith(canonical))continue;
                if(file.isDirectory())queue.addLast(file);
                else if(file.getName().toLowerCase(Locale.ROOT).endsWith(".exe"))result.add(file);
                if(result.size()>3000)throw new IOException("اختر مجلد لعبة واحدة، وليس الذاكرة كاملة.");
            }
        }
        result.sort((a,b)->a.getAbsolutePath().compareToIgnoreCase(b.getAbsolutePath()));return result;
    }
    private static final class Entry {DocumentFile source;String relative;long size;Entry(DocumentFile s,String r,long z){source=s;relative=r;size=z;}}
    public static File copyTree(Context context,Uri uri,Progress progress) throws Exception {
        DocumentFile root=DocumentFile.fromTreeUri(context,uri);if(root==null||!root.isDirectory())throw new IOException("تعذر قراءة المجلد المختار.");
        ArrayList<Entry> entries=new ArrayList<>();collect(root,"",entries,0);
        long total=0;for(Entry e:entries)total+=Math.max(0,e.size);
        File base=context.getExternalFilesDir("Games");if(base==null)throw new IOException("ذاكرة الهاتف غير متاحة.");
        if(base.getUsableSpace()<total+512L*1024*1024)throw new IOException("لا توجد مساحة كافية لنسخ مجلد اللعبة إلى ذاكرة التطبيق.");
        File destination=new File(base,PerformancePlan.safeFileName(root.getName())+"-"+UUID.randomUUID().toString().substring(0,8));
        File stage=new File(base,".import-"+UUID.randomUUID());if(!stage.mkdirs())throw new IOException("تعذر إنشاء مجلد الاستيراد.");
        long copied=0,last=0;byte[] buffer=new byte[256*1024];
        try {
            for(Entry entry:entries){
                File target=new File(stage,entry.relative);String allowed=stage.getCanonicalPath()+File.separator;
                if(!target.getCanonicalPath().startsWith(allowed))throw new IOException("Unsafe document name");
                if(entry.source.isDirectory()){if(!target.isDirectory()&&!target.mkdirs())throw new IOException("Cannot create game directory");continue;}
                if(!target.getParentFile().isDirectory()&&!target.getParentFile().mkdirs())throw new IOException("Cannot create game directory");
                try(InputStream in=context.getContentResolver().openInputStream(entry.source.getUri());OutputStream out=new FileOutputStream(target)){
                    if(in==null)throw new IOException("تعذر قراءة أحد ملفات اللعبة.");int n;
                    while((n=in.read(buffer))!=-1){out.write(buffer,0,n);copied+=n;
                        if(android.os.SystemClock.uptimeMillis()-last>250){last=android.os.SystemClock.uptimeMillis();progress.update(String.format(Locale.ROOT,"نسخ مجلد اللعبة: %.1f / %.1f GB",copied/1e9,total/1e9));}
                    }
                }
            }
            if(!stage.renameTo(destination))throw new IOException("تعذر إتمام استيراد اللعبة.");return destination;
        }catch(Exception e){deleteOwnedStage(stage);throw e;}
    }
    private static void collect(DocumentFile directory,String path,ArrayList<Entry> entries,int depth)throws IOException{
        if(depth>48)throw new IOException("Game folder nesting is too deep");HashSet<String> names=new HashSet<>();
        for(DocumentFile file:directory.listFiles()){
            String name=file.getName();if(name==null||name.isEmpty()||name.equals(".")||name.equals("..")||name.contains("/")||name.contains("\\")||name.indexOf('\0')>=0)throw new IOException("Unsupported game file name");
            if(!names.add(name))throw new IOException("Duplicate document names cannot be copied safely");
            if(entries.size()>150000)throw new IOException("اختر مجلد لعبة واحدة فقط.");
            if(file.isDirectory()){entries.add(new Entry(file,path+name,0));collect(file,path+name+"/",entries,depth+1);}else if(file.isFile())entries.add(new Entry(file,path+name,file.length()));
        }
    }
    private static void deleteOwnedStage(File stage){File[] children=stage.listFiles();if(children!=null)for(File f:children){if(f.isDirectory())deleteOwnedStage(f);else f.delete();}stage.delete();}
}
