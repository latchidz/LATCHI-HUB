package com.winlator.latchi;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.util.LruCache;
import android.widget.ImageView;
import androidx.preference.PreferenceManager;
import com.winlator.win32.PEParser;
import org.json.*;
import java.io.*;
import java.lang.ref.WeakReference;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** Local-first posters. Optional Wikipedia lookup sends only a cleaned game title, never files or paths.
 * Downloaded art stays in private app storage and is not redistributed as bundled game artwork.
 */
public final class CoverArt {
    private static final ExecutorService IO=Executors.newFixedThreadPool(2);
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static final LruCache<String,Bitmap> CACHE=new LruCache<String,Bitmap>(8*1024*1024){@Override protected int sizeOf(String k,Bitmap b){return b.getByteCount();}};
    private static final Map<String,ArrayList<WeakReference<ImageView>>> WAITERS=new HashMap<>();
    private static final Set<String> PENDING=Collections.synchronizedSet(new HashSet<>());
    private static final String[] LOCAL={"cover.webp","cover.jpg","cover.png","poster.webp","poster.jpg","poster.png","banner.jpg","banner.png","header.jpg","header.png","folder.jpg","folder.png"};
    private CoverArt(){}
    private static File dir(Context c){File d=new File(c.getFilesDir(),"covers");d.mkdirs();return d;}
    private static File file(Context c,String id){return new File(dir(c),UUID.fromString(id).toString()+".webp");}
    public static void bind(Context supplied,ImageView view,HubLibrary.Game game){
        Context c=supplied.getApplicationContext();String key=game.id;view.setTag(key);view.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Bitmap cached=CACHE.get(key);if(cached!=null){view.setImageBitmap(cached);return;}
        GradientDrawable placeholder=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff25493f,0xff14252e,0xff10191f});view.setImageDrawable(placeholder);
        synchronized(WAITERS){ArrayList<WeakReference<ImageView>> waiting=WAITERS.get(key);if(waiting!=null){waiting.add(new WeakReference<>(view));return;}waiting=new ArrayList<>();waiting.add(new WeakReference<>(view));WAITERS.put(key,waiting);}
        IO.execute(()->{Bitmap b=load(c,game);if(b!=null)CACHE.put(key,b);ArrayList<WeakReference<ImageView>> views;synchronized(WAITERS){views=WAITERS.remove(key);}if(b==null||views==null)return;MAIN.post(()->{for(WeakReference<ImageView> ref:views){ImageView target=ref.get();if(target!=null&&key.equals(target.getTag()))target.setImageBitmap(b);}});});
    }
    private static Bitmap load(Context c,HubLibrary.Game game){
        File target=file(c,game.id);
        Bitmap stored=decode(target);if(stored!=null)return stored;
        // One query per game/6h at most, including repeated Recycler-style binds.
        if(!PENDING.add(game.id))return null;
        try{
            File root=new File(game.rootPath).getCanonicalFile();
            for(File d:new File[]{root,new File(root,"art"),new File(root,"images"),new File(root,".meta")}){
                if(!d.getCanonicalPath().startsWith(root.getPath()))continue;
                for(String name:LOCAL){File f=new File(d,name);if(!f.getCanonicalPath().startsWith(root.getPath()+File.separator))continue;Bitmap b=decode(f);if(b!=null){write(target,b);return b;}}
            }
            File tried=new File(dir(c),game.id+".attempt");
            if(PreferenceManager.getDefaultSharedPreferences(c).getBoolean("hub_online_covers",true)&&(!tried.exists()||System.currentTimeMillis()-tried.lastModified()>6*3600_000L)){
                tried.createNewFile();tried.setLastModified(System.currentTimeMillis());
                try{Bitmap online=online(game.title);if(online!=null){write(target,online);return online;}}catch(Exception ignored){/* fully offline fallback below */}
            }
            File exe=new File(game.path);if(exe.isFile()&&exe.length()<128L*1024*1024){
                try{Bitmap icon=PEParser.extractIcon(exe);if(icon!=null){Bitmap poster=Bitmap.createBitmap(480,640,Bitmap.Config.RGB_565);Canvas canvas=new Canvas(poster);Paint p=new Paint(3);p.setShader(new LinearGradient(0,0,480,640,new int[]{0xff234239,0xff121d25},null,Shader.TileMode.CLAMP));canvas.drawRect(0,0,480,640,p);p.setShader(null);canvas.drawBitmap(icon,null,new Rect(96,144,384,432),p);write(target,poster);return poster;}}catch(RuntimeException|OutOfMemoryError ignored){}
            }
        }catch(Exception ignored){}finally{PENDING.remove(game.id);}
        return null;
    }
    private static Bitmap decode(File path){if(!path.isFile()||path.length()>16L*1024*1024)return null;try(InputStream in=new FileInputStream(path)){return decode(read(in,16*1024*1024));}catch(IOException|RuntimeException|OutOfMemoryError e){return null;}}
    private static Bitmap decode(byte[] bytes){BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);if(o.outWidth<=0||o.outHeight<=0||o.outWidth>20000||o.outHeight>20000)return null;int sample=1;while(Math.max(o.outWidth,o.outHeight)/sample>960)sample*=2;o.inJustDecodeBounds=false;o.inSampleSize=sample;o.inPreferredConfig=Bitmap.Config.RGB_565;return BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);}
    private static void write(File target,Bitmap bitmap)throws IOException{File tmp=new File(target.getPath()+".tmp");synchronized(CoverArt.class){try(FileOutputStream out=new FileOutputStream(tmp)){if(!bitmap.compress(Bitmap.CompressFormat.WEBP,85,out))throw new IOException("Image encoding failed");out.getFD().sync();}if(!tmp.renameTo(target))throw new IOException("Cover commit failed");}}
    public static void custom(Context c,String gameId,Uri uri)throws IOException{try(InputStream in=c.getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("Cannot open artwork");Bitmap b=decode(read(in,16*1024*1024));if(b==null)throw new IOException("Unsupported or oversized image");write(file(c,gameId),b);CACHE.remove(gameId);}}
    public static void reset(Context c,String id){file(c,id).delete();new File(dir(c),id+".attempt").delete();CACHE.remove(id);}
    public static String cleanTitle(String input){return PerformancePlan.sanitizeTitle(input).replaceAll("(?i)(?:win32|win64|x64|x86|shipping|_64|_32|launcher|setup)"," ").replace('_',' ').replaceAll("\\s+"," ").trim();}
    private static Bitmap online(String title)throws Exception{
        String cleaned=cleanTitle(title);if(cleaned.length()<3)return null;
        String q=URLEncoder.encode(cleaned+" video game",StandardCharsets.UTF_8.name());
        String api="https://en.wikipedia.org/w/api.php?action=query&format=json&generator=search&gsrnamespace=0&gsrlimit=3&gsrsearch="+q+"&prop=pageimages&piprop=thumbnail&pithumbsize=720";
        JSONObject data=new JSONObject(new String(fetch(api,1024*1024,false),StandardCharsets.UTF_8));JSONObject pages=data.optJSONObject("query");if(pages==null)return null;pages=pages.optJSONObject("pages");if(pages==null)return null;
        for(Iterator<String> it=pages.keys();it.hasNext();){JSONObject page=pages.getJSONObject(it.next());String found=page.optString("title","").toLowerCase(Locale.ROOT);String[] words=cleaned.toLowerCase(Locale.ROOT).split(" ");int hits=0;for(String w:words)if(w.length()>2&&found.contains(w))hits++;if(hits==0)continue;JSONObject thumb=page.optJSONObject("thumbnail");if(thumb==null)continue;String url=thumb.optString("source","");Uri parsed=Uri.parse(url);String host=parsed.getHost();if(!"https".equals(parsed.getScheme())||host==null||!(host.equals("upload.wikimedia.org")||host.endsWith(".wikimedia.org")))continue;Bitmap b=decode(fetch(url,6*1024*1024,true));if(b!=null)return b;}
        return null;
    }
    private static byte[] fetch(String url,int max,boolean image)throws IOException{
        HttpURLConnection con=(HttpURLConnection)new URL(url).openConnection();con.setConnectTimeout(5000);con.setReadTimeout(7000);con.setInstanceFollowRedirects(false);con.setRequestProperty("User-Agent","LATCHI-HUB/0.2.0 (personal local-game cover lookup)");
        try{if(con.getResponseCode()!=200)throw new IOException("Cover service unavailable");if(image&&!con.getContentType().toLowerCase(Locale.ROOT).startsWith("image/"))throw new IOException("Not an image");try(InputStream in=con.getInputStream()){return read(in,max);}}finally{con.disconnect();}
    }
    private static byte[] read(InputStream in,int limit)throws IOException{ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[16384];int n;while((n=in.read(b))!=-1){if(out.size()+n>limit)throw new IOException("Artwork limit exceeded");out.write(b,0,n);}return out.toByteArray();}
}
