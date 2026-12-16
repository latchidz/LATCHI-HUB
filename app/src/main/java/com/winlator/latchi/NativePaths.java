package com.winlator.latchi;

import android.content.Context;
import android.system.Os;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.Locale;

/** Relocates upstream's embedded absolute data paths for a side-by-side application ID.
 * Byte length is invariant; each affected runtime file is checked against before/after hashes.
 * No instruction bytes, ELF offsets, DRM or game authentication logic are modified.
 */
public final class NativePaths {
    private static final byte[] OLD="/data/data/com.winlator".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] NEW="/data/data/dz.latchi.gh".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] OLD_USER="/data/user/0/com.winlator".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] NEW_USER="/data/user/0/dz.latchi.gh".getBytes(StandardCharsets.US_ASCII);
    public static void relocateRootfs(Context context,File stage) throws Exception {
        String manifest;
        try(InputStream in=context.getAssets().open("runtime-relocations.json")){
            ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[16384];int n;
            while((n=in.read(b))!=-1){if(out.size()+n>1024*1024)throw new IOException("Runtime manifest too large");out.write(b,0,n);}manifest=out.toString("UTF-8");
        }
        JSONObject root=new JSONObject(manifest);
        if(!context.getPackageName().equals(root.getString("package")))throw new IOException("Runtime package mismatch");
        JSONArray files=root.getJSONArray("files");String allowed=stage.getCanonicalPath()+File.separator;
        for(int i=0;i<files.length();i++){
            JSONObject item=files.getJSONObject(i);String relative=item.getString("path");
            if(relative.startsWith("/") || relative.contains("../"))throw new IOException("Unsafe runtime manifest path");
            File file=new File(stage,relative);
            if(item.has("link_before")){
                String link=Os.readlink(file.getAbsolutePath());
                if(link.equals(item.getString("link_after")))continue;
                if(!link.equals(item.getString("link_before")))throw new IOException("Unexpected runtime link");
                if(!file.delete())throw new IOException("Unable to replace runtime symlink");Os.symlink(item.getString("link_after"),file.getAbsolutePath());continue;
            }
            if(!file.getCanonicalPath().startsWith(allowed) || !file.isFile() || file.length()!=item.getLong("bytes") || file.length()>128L*1024*1024)
                throw new IOException("Unexpected runtime file: "+relative);
            byte[] data=Files.readAllBytes(file.toPath());String hash=sha256(data);
            if(hash.equals(item.getString("after")))continue;
            if(!hash.equals(item.getString("before")))throw new IOException("Runtime file integrity mismatch: "+relative);
            replace(data,OLD,NEW);replace(data,OLD_USER,NEW_USER);
            if(!sha256(data).equals(item.getString("after")))throw new IOException("Runtime relocation integrity mismatch: "+relative);
            try(FileOutputStream out=new FileOutputStream(file)){out.write(data);}
        }
    }
    static void replace(byte[] data,byte[] old,byte[] value){
        if(old.length!=value.length)throw new IllegalArgumentException("Relocation must preserve byte length");
        for(int i=0;i<=data.length-old.length;i++){
            boolean match=true;for(int j=0;j<old.length;j++)if(data[i+j]!=old[j]){match=false;break;}
            if(match){System.arraycopy(value,0,data,i,value.length);i+=old.length-1;}
        }
    }
    private static String sha256(byte[] data)throws Exception{
        byte[] digest=MessageDigest.getInstance("SHA-256").digest(data);StringBuilder out=new StringBuilder();
        for(byte b:digest)out.append(String.format(Locale.ROOT,"%02x",b&255));return out.toString();
    }
}
