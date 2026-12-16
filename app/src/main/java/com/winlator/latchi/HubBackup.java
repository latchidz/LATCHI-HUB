package com.winlator.latchi;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.preference.PreferenceManager;
import com.winlator.core.FileUtils;
import com.winlator.inputcontrols.Binding;
import com.winlator.inputcontrols.ControlElement;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

/** Single-JSON settings backup: no arbitrary ZIP extraction, Wine prefixes or executable imports.
 * Controls and supported app preferences are staged and validated before replacement.
 * A private rollback journal recovers an interrupted multi-file restore on next startup.
 */
public final class HubBackup {
    private static final String JOURNAL="latchi-restore-journal.json";
    private static final String OLD_PROFILES="latchi-restore-old-profiles";
    private static final Set<String> BOOLEANS=set("move_cursor_to_touchpoint","capture_pointer_on_external_mouse",
        "open_android_browser_from_wine","use_android_clipboard_on_wine","enable_background_protection",
        "enable_background_wakelock","enable_wine_debug","save_logs_to_file","show_shortcuts_first","hub_fill_screen","hub_hud_enabled","hub_hud_ram","hub_hud_temp","hub_hud_gpu","hub_hud_locked","hub_online_covers","hub_auto_updates");
    private static final Set<String> INTS=set("app_theme","lc_index","cursor_color","box64_logs","hub_hud_layout","hub_rotation","hub_thermal_cutoff");
    private static final Set<String> FLOATS=set("cursor_speed","cursor_scale","overlay_opacity","hub_hud_size","hub_hud_opacity","hub_hud_x","hub_hud_y");
    private static final Set<String> STRINGS=set("soundfont","box64_version","box64_preset","box64_custom_presets",
        "gamepad_model","gamepad_player1","gamepad_player2","gamepad_player3","gamepad_player4",
        "midi_input_device","wine_debug_channels","log_file","shortcuts_view_style",
        "container_file_manager_view_style","magnifier_view","hub_language");
    private static Set<String> set(String... values){return new HashSet<>(Arrays.asList(values));}
    private HubBackup(){}

    public static synchronized String exportJson(Context context,HubLibrary library)throws Exception{
        JSONObject result=new JSONObject(library.exportJson());
        JSONObject customization=new JSONObject().put("version",1).put("preferences",preferences(context));
        JSONArray profiles=new JSONArray();File directory=new File(context.getFilesDir(),"profiles");
        File[] files=directory.listFiles((dir,name)->name.matches("controls-[0-9]+\\.icp"));
        if(files!=null){
            Arrays.sort(files,Comparator.comparing(File::getName));
            if(files.length>256)throw new IOException("Too many control profiles for a settings backup");
            for(File file:files){
                if(Files.isSymbolicLink(file.toPath()))throw new IOException("Unsupported profile link");
                profiles.put(new JSONObject(readLimited(file,512*1024)));
            }
        }
        validateProfiles(profiles);
        customization.put("profiles",profiles);result.put("customizations",customization);
        String json=result.toString(2);
        if(json.getBytes(StandardCharsets.UTF_8).length>SettingsArchive.MAX_BYTES)throw new IOException("Settings exceed ZIP size limit");
        return json;
    }

    public static synchronized void restore(Context context,HubLibrary library,String json)throws Exception{
        recover(context,library);
        if(json.getBytes(StandardCharsets.UTF_8).length>SettingsArchive.MAX_BYTES)throw new IOException("Settings too large");
        JSONObject root=new JSONObject(json);library.validate(json);
        // Backward-compatible dashboard-only backups do not replace controls or advanced preferences.
        if(!root.has("customizations")){library.restore(json);return;}
        JSONObject custom=root.getJSONObject("customizations");
        if(custom.getInt("version")!=1)throw new IOException("Unsupported customization backup version");
        JSONObject prefs=custom.getJSONObject("preferences");validatePreferences(prefs);
        JSONArray profiles=custom.getJSONArray("profiles");validateProfiles(profiles);
        File directory=new File(context.getFilesDir(),"profiles"),old=new File(context.getFilesDir(),OLD_PROFILES);
        File stage=new File(context.getFilesDir(),"latchi-restore-new-profiles");
        if(Files.isSymbolicLink(directory.toPath()))throw new IOException("Unsafe controls directory");
        if(old.exists()&&!FileUtils.delete(old))throw new IOException("Cannot clean previous controls backup");
        if(stage.exists()&&!FileUtils.delete(stage))throw new IOException("Cannot prepare controls restore");
        if(!stage.mkdirs())throw new IOException("Cannot stage controls restore");
        try{
            for(int i=0;i<profiles.length();i++){
                JSONObject profile=profiles.getJSONObject(i);
                writeSynced(new File(stage,"controls-"+profile.getInt("id")+".icp"),profile.toString());
            }
            JSONObject journal=new JSONObject().put("library",new JSONObject(library.exportJson()))
                .put("preferences",preferences(context)).put("hadProfiles",directory.exists());
            File journalFile=new File(context.getFilesDir(),JOURNAL),journalStage=new File(context.getFilesDir(),JOURNAL+".tmp");
            writeSynced(journalStage,journal.toString());
            if(!journalStage.renameTo(journalFile))throw new IOException("Cannot preserve rollback journal");
            if(directory.exists()&&!directory.renameTo(old))throw new IOException("Cannot preserve existing controls");
            if(!stage.renameTo(directory))throw new IOException("Cannot activate restored controls");
            replacePreferences(context,prefs);
            library.restore(json);
            if(!new File(context.getFilesDir(),JOURNAL).delete())throw new IOException("Cannot complete settings restore");
            FileUtils.delete(old);
        }catch(Exception failure){
            try{recover(context,library);}catch(Exception recovery){failure.addSuppressed(recovery);}
            throw failure;
        }finally{FileUtils.delete(stage);}
    }

    public static synchronized void recover(Context context,HubLibrary library)throws Exception{
        File journalFile=new File(context.getFilesDir(),JOURNAL);if(!journalFile.isFile())return;
        JSONObject journal=new JSONObject(readLimited(journalFile,SettingsArchive.MAX_BYTES+65536));
        JSONObject prefs=journal.getJSONObject("preferences");validatePreferences(prefs);
        String oldLibrary=journal.getJSONObject("library").toString();library.validate(oldLibrary);
        File directory=new File(context.getFilesDir(),"profiles"),old=new File(context.getFilesDir(),OLD_PROFILES);
        if(old.isDirectory()){
            if(directory.exists()&&!FileUtils.delete(directory))throw new IOException("Cannot roll back controls restore");
            if(!old.renameTo(directory))throw new IOException("Cannot recover original controls");
        }else if(!journal.getBoolean("hadProfiles")&&directory.exists()&&!FileUtils.delete(directory))
            throw new IOException("Cannot undo incomplete controls restore");
        replacePreferences(context,prefs);library.restore(oldLibrary);
        if(!journalFile.delete())throw new IOException("Cannot finish settings recovery");
    }

    private static JSONObject preferences(Context context)throws Exception{
        JSONObject result=new JSONObject();
        for(Map.Entry<String,?> entry:PreferenceManager.getDefaultSharedPreferences(context).getAll().entrySet()){
            String key=entry.getKey();if(BOOLEANS.contains(key)||INTS.contains(key)||FLOATS.contains(key)||STRINGS.contains(key))result.put(key,entry.getValue());
        }
        validatePreferences(result);return result;
    }
    private static void validatePreferences(JSONObject prefs)throws Exception{
        if(prefs.length()>64)throw new IOException("Too many preference entries");
        for(Iterator<String> it=prefs.keys();it.hasNext();){
            String key=it.next();Object value=prefs.get(key);
            if(BOOLEANS.contains(key)){if(!(value instanceof Boolean))throw new IOException("Invalid boolean preference");}
            else if(INTS.contains(key)){
                if(!(value instanceof Integer || value instanceof Long) || ((Number)value).longValue()<Integer.MIN_VALUE || ((Number)value).longValue()>Integer.MAX_VALUE)throw new IOException("Invalid integer preference");
                int n=((Number)value).intValue();
                if((key.equals("hub_hud_layout")||key.equals("hub_rotation"))&&(n<0||n>2)||key.equals("hub_thermal_cutoff")&&n!=40&&n!=42&&n!=43)throw new IOException("Invalid HUD/thermal preference");
                if(key.equals("app_theme")&&(n<0||n>2)||key.equals("lc_index")&&(n<0||n>200)||key.equals("box64_logs")&&(n<0||n>3))throw new IOException("Preference out of range");
            }else if(FLOATS.contains(key)){
                if(!(value instanceof Number))throw new IOException("Invalid numeric preference");
                double n=((Number)value).doubleValue();double min=key.equals("overlay_opacity")||key.equals("hub_hud_x")||key.equals("hub_hud_y")?0:key.equals("hub_hud_opacity")?0.2:key.equals("hub_hud_size")?0.6:0.05,max=key.equals("overlay_opacity")||key.equals("hub_hud_opacity")||key.equals("hub_hud_x")||key.equals("hub_hud_y")?1:key.equals("hub_hud_size")?1.6:20;
                if(!Double.isFinite(n)||n<min-0.000001||n>max+0.000001)throw new IOException("Preference out of range");
            }else if(STRINGS.contains(key)){
                if(key.equals("hub_language")&&!value.equals("ar")&&!value.equals("en"))throw new IOException("Unsupported language");
                if(!(value instanceof String)||((String)value).length()>(key.equals("box64_custom_presets")?32768:4096)||((String)value).indexOf('\0')>=0)throw new IOException("Invalid string preference");
                if(key.equals("box64_version")&&(!((String)value).matches("[A-Za-z0-9_.-]{1,64}")||((String)value).contains("..")))throw new IOException("Unsafe component version");
            }else throw new IOException("Unsupported preference: "+key);
        }
    }
    private static void replacePreferences(Context context,JSONObject values)throws Exception{
        SharedPreferences.Editor editor=PreferenceManager.getDefaultSharedPreferences(context).edit();
        Set<String> keys=new HashSet<>();keys.addAll(BOOLEANS);keys.addAll(INTS);keys.addAll(FLOATS);keys.addAll(STRINGS);
        for(String key:keys)editor.remove(key);
        for(Iterator<String> it=values.keys();it.hasNext();){String key=it.next();Object value=values.get(key);
            if(BOOLEANS.contains(key))editor.putBoolean(key,(Boolean)value);
            else if(INTS.contains(key))editor.putInt(key,((Number)value).intValue());
            else if(FLOATS.contains(key))editor.putFloat(key,((Number)value).floatValue());
            else editor.putString(key,(String)value);
        }
        if(!editor.commit())throw new IOException("Could not save restored preferences");
    }
    private static void validateProfiles(JSONArray profiles)throws Exception{
        if(profiles.length()>256)throw new IOException("Too many control profiles");Set<Integer> ids=new HashSet<>();
        for(int i=0;i<profiles.length();i++){
            JSONObject profile=profiles.getJSONObject(i);int id=profile.getInt("id");
            if(id<1||id>1000000||!ids.add(id))throw new IOException("Invalid or duplicate controls ID");
            if(profile.getString("name").length()>160||profile.getString("name").trim().isEmpty())throw new IOException("Invalid controls name");
            numeric(profile,"cursorSpeed",0.05,20,1);
            JSONArray elements=profile.getJSONArray("elements");if(elements.length()>512)throw new IOException("Too many touch controls");
            for(int j=0;j<elements.length();j++){
                JSONObject element=elements.getJSONObject(j);
                try{ControlElement.Type.valueOf(element.getString("type"));ControlElement.Shape.valueOf(element.getString("shape"));if(element.has("range"))ControlElement.Range.valueOf(element.getString("range"));}
                catch(IllegalArgumentException e){throw new IOException("Unknown control element",e);}
                numeric(element,"x",-4,4,0);numeric(element,"y",-4,4,0);numeric(element,"scale",0.05,20,1);numeric(element,"opacity",0,1,1);
                if(element.getString("text").length()>256||element.getInt("iconId")<0||element.getInt("iconId")>17)throw new IOException("Invalid touch control");
                element.getBoolean("toggleSwitch");bindings(element.getJSONArray("bindings"));
            }
            JSONArray controllers=profile.optJSONArray("controllers");if(controllers==null)continue;
            if(controllers.length()>16)throw new IOException("Too many controllers");
            for(int j=0;j<controllers.length();j++){
                JSONObject controller=controllers.getJSONObject(j);
                if(controller.getString("id").length()>256||controller.getString("name").length()>256)throw new IOException("Invalid controller name");
                JSONArray bindings=controller.getJSONArray("controllerBindings");if(bindings.length()>256)throw new IOException("Too many controller bindings");
                for(int k=0;k<bindings.length();k++){
                    JSONObject b=bindings.getJSONObject(k);int code=b.getInt("keyCode");if(code<0||code>65535)throw new IOException("Invalid controller key");
                    binding(b.getString("binding"));
                }
            }
        }
    }
    private static void bindings(JSONArray values)throws Exception{if(values.length()<1||values.length()>64)throw new IOException("Too many control bindings");for(int i=0;i<values.length();i++)binding(values.getString(i));}
    private static void binding(String value)throws IOException{try{Binding.fromString(value);}catch(IllegalArgumentException e){throw new IOException("Unknown control binding",e);}}
    private static void numeric(JSONObject object,String key,double low,double high,double fallback)throws Exception{
        double n=object.has(key)?object.getDouble(key):fallback;if(!Double.isFinite(n)||n<low||n>high)throw new IOException("Invalid control coordinate/scale");
    }
    private static String readLimited(File file,int max)throws IOException{
        if(!file.isFile()||file.length()>max)throw new IOException("Settings file too large or missing");
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[16384];int n;
        try(InputStream in=new FileInputStream(file)){while((n=in.read(buffer))!=-1){if(out.size()+n>max)throw new IOException("Settings file too large");out.write(buffer,0,n);}}
        return out.toString("UTF-8");
    }
    private static void writeSynced(File file,String value)throws IOException{
        try(FileOutputStream out=new FileOutputStream(file)){out.write(value.getBytes(StandardCharsets.UTF_8));out.getFD().sync();}
    }
}
