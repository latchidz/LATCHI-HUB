package com.winlator.latchi;

import android.app.Activity;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;
import androidx.preference.PreferenceManager;
import org.json.*;
import java.io.*;
import java.lang.ref.WeakReference;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Optional app-only updates. No game login, analytics, forced updates, background installer or bundled token. */
public final class HubUpdates {
    private static final ExecutorService IO=Executors.newSingleThreadExecutor();private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static volatile boolean downloading,checking;
    private static final String API="https://api.github.com/repos/"+HubUpdatePolicy.REPOSITORY+"/releases?per_page=30";
    private HubUpdates(){}
    private static String t(Context c,String ar,String en){return HubLocale.t(c,ar,en);}
    private static boolean alive(Activity a){return a!=null&&!a.isFinishing()&&!a.isDestroyed();}
    private static long code(PackageInfo p){return Build.VERSION.SDK_INT>=28?p.getLongVersionCode():p.versionCode;}
    private static long installed(Context c)throws PackageManager.NameNotFoundException{return code(c.getPackageManager().getPackageInfo(c.getPackageName(),0));}
    public static void check(Activity supplied,boolean manual){
        if(checking)return;Context c=supplied.getApplicationContext();SharedPreferences prefs=PreferenceManager.getDefaultSharedPreferences(c);
        if(!manual&&(!prefs.getBoolean("hub_auto_updates",true)||System.currentTimeMillis()-prefs.getLong("hub_update_check",0)<24*3600_000L))return;
        checking=true;WeakReference<Activity> ref=new WeakReference<>(supplied);
        IO.execute(()->{JSONObject best=null;Exception failure=null;
            try{long current=installed(c);JSONArray releases=new JSONArray(new String(get(API,3*1024*1024),StandardCharsets.UTF_8));
                for(int i=0;i<releases.length();i++){JSONObject release=releases.getJSONObject(i);if(release.optBoolean("draft")||!release.optString("tag_name").startsWith("latchi-gamehub-"))continue;
                    JSONArray assets=release.getJSONArray("assets");for(int j=0;j<assets.length();j++){JSONObject a=assets.getJSONObject(j);if(!"latchi-gamehub-update.json".equals(a.optString("name")))continue;
                        String uri=a.optString("browser_download_url");if(!uri.startsWith("https://github.com/"+HubUpdatePolicy.REPOSITORY+"/releases/download/latchi-gamehub-")||!uri.endsWith("/latchi-gamehub-update.json"))continue;
                        JSONObject v=new JSONObject(new String(get(uri,65536),StandardCharsets.UTF_8));long n=v.getLong("version_code");
                        if(HubUpdatePolicy.compatibleDevice(Build.VERSION.SDK_INT,Build.SUPPORTED_ABIS,v.getInt("min_sdk"),v.getString("abi"))&&HubUpdatePolicy.validManifest(current,n,v.getLong("bytes"),v.getString("sha256"),v.getString("apk_url"),v.getString("application_id"))&&(best==null||n>best.getLong("version_code")))best=v;
                    }
                }prefs.edit().putLong("hub_update_check",System.currentTimeMillis()).apply();
            }catch(Exception e){failure=e;}finally{checking=false;}
            JSONObject candidate=best;Exception problem=failure;MAIN.post(()->{Activity a=ref.get();if(!alive(a))return;if(candidate!=null){String version=candidate.optString("version_name","");new AlertDialog.Builder((androidx.appcompat.app.AppCompatActivity)a).setTitle(t(a,"تحديث متاح","Update available")+" · "+version).setMessage(candidate.optString(HubLocale.ar(a)?"notes_ar":"notes_en","")).setNegativeButton(t(a,"لاحقًا","Later"),null).setPositiveButton(t(a,"تنزيل","Download"),(d,w)->download(a,candidate)).show();}else if(manual)Toast.makeText(a,problem==null?t(a,"أنت تستخدم أحدث نسخة في قناة التطبيق","Your app is up to date"):t(a,"تعذر التحقق من التحديثات؛ يمكنك اللعب دون إنترنت","Could not check updates; offline play is available"),Toast.LENGTH_LONG).show();});
        });
    }
    private static void download(Activity supplied,JSONObject info){
        if(downloading)return;downloading=true;Context c=supplied.getApplicationContext();WeakReference<Activity> ref=new WeakReference<>(supplied);AtomicBoolean cancel=new AtomicBoolean();
        LinearLayout content=new LinearLayout(supplied);content.setOrientation(LinearLayout.VERTICAL);int pad=(int)(24*supplied.getResources().getDisplayMetrics().density);content.setPadding(pad,pad/2,pad,pad/2);
        ProgressBar progress=new ProgressBar(supplied,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(100);TextView label=new TextView(supplied);content.addView(progress);content.addView(label);
        AlertDialog dialog=new AlertDialog.Builder((androidx.appcompat.app.AppCompatActivity)supplied).setTitle(t(c,"تنزيل التحديث","Downloading update")).setView(content).setCancelable(false).setNegativeButton(t(c,"إلغاء","Cancel"),(d,w)->cancel.set(true)).create();dialog.show();
        IO.execute(()->{File part=null;try{
            long current=installed(c),next=info.getLong("version_code"),size=info.getLong("bytes");String sha=info.getString("sha256"),url=info.getString("apk_url");if(!HubUpdatePolicy.compatibleDevice(Build.VERSION.SDK_INT,Build.SUPPORTED_ABIS,info.getInt("min_sdk"),info.getString("abi"))||!HubUpdatePolicy.validManifest(current,next,size,sha,url,info.getString("application_id")))throw new IOException("Invalid update manifest");
            File directory=new File(c.getFilesDir(),"updates");directory.mkdirs();if(directory.getUsableSpace()<size+128L*1024*1024)throw new IOException("Not enough storage");
            File destination=new File(directory,"latchi-hub-"+next+".apk");part=new File(directory,"latchi-hub-"+next+".download.apk");MessageDigest digest=MessageDigest.getInstance("SHA-256");long total=0,last=0;HttpURLConnection connection=open(url);
            try(InputStream in=connection.getInputStream();FileOutputStream out=new FileOutputStream(part)){byte[] buffer=new byte[65536];int n;while((n=in.read(buffer))!=-1){if(cancel.get())throw new InterruptedIOException("Cancelled");total+=n;if(total>size)throw new IOException("Oversized update");out.write(buffer,0,n);digest.update(buffer,0,n);if(SystemClock.elapsedRealtime()-last>250){last=SystemClock.elapsedRealtime();int percent=(int)(total*100/size);long bytes=total;MAIN.post(()->{if(alive(ref.get())){progress.setProgress(percent);label.setText(String.format(Locale.US,"%.1f / %.1f MB",bytes/1e6,size/1e6));}});}}out.getFD().sync();}finally{connection.disconnect();}
            if(total!=size||!hex(digest.digest()).equals(sha))throw new IOException("Update checksum failed");
            verifyPackage(c,part,next);
            if(!part.renameTo(destination))throw new IOException("Cannot save update");
            PreferenceManager.getDefaultSharedPreferences(c).edit().putString("hub_pending_update",destination.getName()).putLong("hub_pending_version",next).apply();
            MAIN.post(()->{Activity a=ref.get();if(!alive(a))return;dialog.dismiss();new AlertDialog.Builder((androidx.appcompat.app.AppCompatActivity)a).setTitle(t(a,"التحديث جاهز","Update ready")).setMessage(t(a,"تم التحقق من الملف وتوقيعه. التثبيت يتم بموافقتك عبر Android.","Checksum and signing identity verified. Android will ask your permission to install.")).setNegativeButton(t(a,"لاحقًا","Later"),null).setPositiveButton(t(a,"تثبيت","Install"),(d,w)->installPending(a)).show();});
        }catch(Exception e){if(part!=null)part.delete();MAIN.post(()->{Activity a=ref.get();if(alive(a)){dialog.dismiss();if(!cancel.get())new AlertDialog.Builder((androidx.appcompat.app.AppCompatActivity)a).setTitle(t(a,"لم يكتمل التحديث","Update not completed")).setMessage(t(a,"لم يُثبّت أي ملف. ","Nothing was installed. ")+e.getMessage()).setPositiveButton("OK",null).show();}});}finally{downloading=false;}});
    }
    private static Set<String> signers(PackageInfo p)throws Exception{android.content.pm.Signature[] ss=Build.VERSION.SDK_INT>=28&&p.signingInfo!=null?p.signingInfo.getApkContentsSigners():p.signatures;if(ss==null||ss.length==0)throw new IOException("Missing signing certificate");Set<String> out=new HashSet<>();for(android.content.pm.Signature s:ss)out.add(hex(MessageDigest.getInstance("SHA-256").digest(s.toByteArray())));return out;}
    private static void verifyPackage(Context c,File apk,long next)throws Exception{int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;PackageManager pm=c.getPackageManager();PackageInfo candidate=pm.getPackageArchiveInfo(apk.getPath(),flags),own=pm.getPackageInfo(c.getPackageName(),flags);if(candidate==null||!c.getPackageName().equals(candidate.packageName)||code(candidate)!=next||next<=code(own)||!signers(own).equals(signers(candidate)))throw new IOException("Package, version or signing certificate mismatch");}
    public static boolean hasPending(Context c){String name=PreferenceManager.getDefaultSharedPreferences(c).getString("hub_pending_update","");return name.matches("latchi-hub-[0-9]+\\.apk")&&new File(c.getFilesDir(),"updates/"+name).isFile();}
    public static void installPending(Activity a){
        SharedPreferences p=PreferenceManager.getDefaultSharedPreferences(a);String name=p.getString("hub_pending_update","");if(!name.matches("latchi-hub-[0-9]+\\.apk"))return;File apk=new File(a.getFilesDir(),"updates/"+name);
        try{verifyPackage(a,apk,p.getLong("hub_pending_version",0));if(Build.VERSION.SDK_INT>=26&&!a.getPackageManager().canRequestPackageInstalls()){
                new AlertDialog.Builder((androidx.appcompat.app.AppCompatActivity)a).setTitle(t(a,"السماح بالتثبيت","Installation permission")).setMessage(t(a,"اسمح لهذا التطبيق بتثبيت تحديثاته من إعدادات Android، ثم ارجع واضغط تثبيت التحديث.","Allow this app to install its updates in Android settings, then return and tap Install update.")).setNegativeButton(t(a,"لاحقًا","Later"),null).setPositiveButton(t(a,"الإعدادات","Settings"),(d,w)->a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())))).show();return;}
            Uri uri=FileProvider.getUriForFile(a,a.getPackageName()+".FileProvider",apk);a.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        }catch(Exception e){Toast.makeText(a,t(a,"تعذر تثبيت التحديث: ","Cannot install update: ")+e.getMessage(),Toast.LENGTH_LONG).show();}
    }
    private static byte[] get(String uri,int max)throws IOException{HttpURLConnection c=open(uri);try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[16384];int n;while((n=in.read(b))!=-1){if(out.size()+n>max)throw new IOException("Update metadata exceeded limit");out.write(b,0,n);}return out.toByteArray();}finally{c.disconnect();}}
    private static HttpURLConnection open(String uri)throws IOException{
        URL url=new URL(uri);for(int redirect=0;redirect<6;redirect++){String host=url.getHost();if(!"https".equals(url.getProtocol())||!(host.equals("api.github.com")||host.equals("github.com")||host.equals("release-assets.githubusercontent.com")||host.equals("objects.githubusercontent.com")))throw new IOException("Untrusted update host");HttpURLConnection c=(HttpURLConnection)url.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(30000);c.setRequestProperty("User-Agent","LATCHI-HUB/0.2.0");c.setRequestProperty("Accept",host.equals("api.github.com")?"application/vnd.github+json":"application/octet-stream");int status=c.getResponseCode();if(status==200)return c;String location=c.getHeaderField("Location");c.disconnect();if((status==301||status==302||status==303||status==307||status==308)&&location!=null){url=new URL(url,location);continue;}throw new IOException("Update service HTTP "+status);}throw new IOException("Too many update redirects");
    }
    private static String hex(byte[] bytes){StringBuilder h=new StringBuilder();for(byte b:bytes)h.append(String.format(Locale.ROOT,"%02x",b&255));return h.toString();}
}
