package com.winlator.latchi;

import android.content.Context;
import android.util.AtomicFile;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class HubLibrary {
    public static final class Game {
        public final String id, path, rootPath;
        public String title, mode, resolution, api, driver;
        public boolean sharpen;
        Game(String id, String title, String path, String rootPath, String mode, String resolution, String api, boolean sharpen,String driver) {
            this.id = id; this.title = PerformancePlan.sanitizeTitle(title); this.path = path; this.rootPath = rootPath;
            PerformancePlan p = new PerformancePlan(mode, resolution, api, sharpen,driver);
            this.mode = p.mode; this.resolution = p.screenSize; this.api = p.dxWrapper; this.sharpen = sharpen; this.driver=p.graphicsDriver;
        }
        public JSONObject json() throws JSONException {
            return new JSONObject().put("id", id).put("title", title).put("path", path).put("rootPath", rootPath).put("mode", mode)
                .put("resolution", resolution).put("api", api).put("sharpen", sharpen).put("driver",driver);
        }
    }
    private final AtomicFile file;
    private final ArrayList<Game> games = new ArrayList<>();
    public String mode = "performance", resolution = "1280x720", api = "dxvk", driver=PerformancePlan.DEFAULT_DRIVER;
    public boolean sharpen = false;
    public HubLibrary(Context context) {
        file = new AtomicFile(new File(context.getFilesDir(), "latchi-library.json"));
        if (file.getBaseFile().exists()) {
            try (InputStream input = file.openRead()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream(); byte[] b = new byte[16384]; int n;
                while ((n = input.read(b)) != -1) { if (out.size() + n > SettingsArchive.MAX_BYTES) throw new IOException("Library too large"); out.write(b, 0, n); }
                parseAndReplace(out.toString("UTF-8"));
            } catch (Exception ignored) { /* Keep damaged file intact; user can restore an exported archive. */ }
        }
    }
    public synchronized ArrayList<Game> games() { return new ArrayList<>(games); }
    public synchronized Game add(String title, String path) throws IOException {
        return add(title, path, new File(path).getParent());
    }
    public synchronized Game add(String title, String path, String rootPath) throws IOException {
        if (!PerformancePlan.validExecutablePath(path) || !PerformancePlan.validGameRoot(rootPath, path)) throw new IOException("Invalid Windows game directory/path");
        for (Game game : games) if (game.path.equals(path)) return game;
        if (games.size() >= 2000) throw new IOException("Library limit reached");
        Game game = new Game(UUID.randomUUID().toString(), title, path, rootPath, mode, resolution, api, sharpen,driver);
        games.add(game);try{save();}catch(IOException e){games.remove(game);throw e;}return game;
    }
    public synchronized void remove(Game game) throws IOException { int index=games.indexOf(game);games.remove(game);try{save();}catch(IOException e){if(index>=0)games.add(index,game);throw e;} }
    public synchronized String exportJson() throws JSONException {
        JSONArray array = new JSONArray(); for (Game game : games) array.put(game.json());
        return new JSONObject().put("format", "dz.latchi.gamehub.settings").put("schema", 1)
            .put("defaults", new JSONObject().put("mode",mode).put("resolution",resolution).put("api",api).put("sharpen",sharpen).put("driver",driver))
            .put("games", array).toString(2);
    }
    private final class Snapshot {
        final ArrayList<Game> items = new ArrayList<>(games);
        final String m=mode,r=resolution,a=api,d=driver;final boolean s=sharpen;
        void apply(){games.clear();games.addAll(items);mode=m;resolution=r;api=a;driver=d;sharpen=s;}
    }
    public synchronized void validate(String json) throws Exception {
        Snapshot previous=new Snapshot();
        try { parseAndReplace(json); } finally { previous.apply(); }
    }
    public synchronized void restore(String json) throws Exception {
        Snapshot previous=new Snapshot();
        try { parseAndReplace(json); save(); }
        catch (Exception e) { previous.apply(); throw e; }
    }
    private void parseAndReplace(String json) throws Exception {
        JSONObject root = new JSONObject(json);
        if (!"dz.latchi.gamehub.settings".equals(root.getString("format")) || root.getInt("schema") != 1) throw new IOException("Unsupported settings format");
        JSONArray array = root.getJSONArray("games"); if (array.length() > 2000) throw new IOException("Too many games");
        JSONObject defaults = root.getJSONObject("defaults");
        PerformancePlan plan = validatePlan(defaults);
        ArrayList<Game> staged = new ArrayList<>(); HashSet<String> paths = new HashSet<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.getJSONObject(i); String path = item.getString("path");
            if (!PerformancePlan.validExecutablePath(path)) throw new IOException("Invalid game path in backup");
            PerformancePlan p = validatePlan(item);
            String title = item.getString("title"); if (title.length() > 120) throw new IOException("Invalid game title");
            if (!paths.add(path)) continue;
            String rootPath = item.optString("rootPath", new File(path).getParent());
            if (!PerformancePlan.validGameRoot(rootPath, path)) throw new IOException("Invalid game directory in backup");
            String id=item.optString("id","");
            try{id=UUID.fromString(id).toString();}catch(IllegalArgumentException e){id=UUID.randomUUID().toString();}
            staged.add(new Game(id, title, path, rootPath, p.mode, p.screenSize, p.dxWrapper, p.sharpen,p.graphicsDriver));
        }
        // Commit only after the complete archive validates. No imported commands, environment, or files are executed.
        games.clear(); games.addAll(staged); mode=plan.mode; resolution=plan.screenSize; api=plan.dxWrapper; sharpen=plan.sharpen;driver=plan.graphicsDriver;
    }
    private static PerformancePlan validatePlan(JSONObject value) throws Exception {
        String mode = value.getString("mode"), size = value.getString("resolution"), api = value.getString("api");
        if (!PerformancePlan.contains(PerformancePlan.MODES,mode) || !PerformancePlan.contains(PerformancePlan.SIZES,size)
            || !(api.equals("dxvk") || api.equals("wined3d"))) throw new IOException("Unsupported performance settings");
        String driver=value.optString("driver",PerformancePlan.DEFAULT_DRIVER);if(!PerformancePlan.contains(PerformancePlan.DRIVERS,driver))throw new IOException("Unsupported graphics driver");
        return new PerformancePlan(mode,size,api,value.optBoolean("sharpen",false),driver);
    }
    public synchronized void save() throws IOException {
        FileOutputStream output = null;
        try { output=file.startWrite(); output.write(exportJson().getBytes(StandardCharsets.UTF_8)); file.finishWrite(output); }
        catch (Exception e) { if (output != null) file.failWrite(output); throw new IOException("Could not save library", e); }
    }
}
