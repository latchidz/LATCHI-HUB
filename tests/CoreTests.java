import com.winlator.latchi.PerformancePlan;
import com.winlator.latchi.DisplayGeometry;
import com.winlator.latchi.ThermalPolicy;
import com.winlator.latchi.HubUpdatePolicy;
import com.winlator.math.XForm;
import com.winlator.latchi.SettingsArchive;
import java.io.*;
import java.util.zip.*;
import java.nio.charset.StandardCharsets;

public class CoreTests {
    static int count;
    static void check(boolean condition, String name) { if (!condition) throw new AssertionError(name); System.out.println("PASS " + name); count++; }
    static void reject(byte[] data, String name) throws Exception {
        try { SettingsArchive.read(new ByteArrayInputStream(data)); throw new AssertionError("Accepted: " + name); }
        catch (IOException expected) { check(true, name); }
    }
    static byte[] zip(String[] names, byte[] bytes) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(out)) { for (String name : names) { z.putNextEntry(new ZipEntry(name)); z.write(bytes); z.closeEntry(); } }
        return out.toByteArray();
    }
    public static void main(String[] args) throws Exception {
        check(new PerformancePlan("performance", null, null, false).screenSize.equals("960x540"), "performance is 540p, not a fake FPS target");
        check(new PerformancePlan("balanced", null, null, false).box64Preset.equals("INTERMEDIATE"), "balanced fallback");
        check(new PerformancePlan("compatibility", "1280x720", "wined3d", false).box64Preset.equals("STABILITY"), "compatibility fallback");
        check(new PerformancePlan("bad", "99999x1", "command", false).dxWrapper.equals("dxvk"), "unsupported configuration rejected");
        check(new PerformancePlan("performance",null,null,false).graphicsDriver.equals("turnip,gladio"), "default uses upstream Adreno OpenGL path");
        check(new PerformancePlan("balanced",null,null,false,"turnip,zink").graphicsDriver.equals("turnip,zink"), "Zink remains selectable as compatibility alternative");
        check(!PerformancePlan.validGameRoot("/storage/Other", "/storage/Game/bin/game.exe"), "EXE must stay inside selected game directory");
        check(PerformancePlan.validGameRoot("/storage/Game", "/storage/Game/bin/game.exe"), "subdirectory EXE preserves parent game data");
        check(!PerformancePlan.validExecutablePath("/storage/Game/../Other/game.exe"), "traversal segments rejected");
        check(!PerformancePlan.validExecutablePath("/storage/Game/\tgame.exe"), "all control characters rejected");
        check(!PerformancePlan.validExecutablePath("../../bad.exe"), "relative executable paths rejected");
        check(!PerformancePlan.validExecutablePath("/storage/game.exe\n"), "control characters rejected");
        check(PerformancePlan.validExecutablePath("/storage/emulated/0/Games/لعبتي/Game.EXE"), "Unicode/space-safe absolute game path accepted");
        check(PerformancePlan.safeFileName("../../bad:name").indexOf('/') < 0, "import folder names cannot traverse");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        String content = "{\"schema\":1,\"title\":\"لعبتي\"}";
        SettingsArchive.write(out, content);
        check(content.equals(SettingsArchive.read(new ByteArrayInputStream(out.toByteArray()))), "Arabic ZIP roundtrip");
        reject(zip(new String[]{"../escaped.json"}, "{}".getBytes()), "ZIP traversal rejected");
        reject(zip(new String[]{SettingsArchive.ENTRY,"extra.exe"}, "{}".getBytes()), "extra executable entry rejected");
        reject(zip(new String[]{SettingsArchive.ENTRY}, new byte[SettingsArchive.MAX_BYTES+1]), "decompression bomb rejected");
        reject(new byte[]{1,2,3,4}, "invalid archive rejected");
        DisplayGeometry fill=new DisplayGeometry(2400,1080,1280,720,true);
        check(Math.abs(fill.x(2400)-1280)<.001f&&Math.abs(fill.y(1080)-720)<.001f,"fullscreen maps both lower-right axes exactly");
        check(Math.abs(fill.x(1200)-640)<.001f&&Math.abs(fill.y(540)-360)<.001f,"fullscreen center maps to guest center");
        DisplayGeometry fit=new DisplayGeometry(2400,1080,1280,720,false);
        check(Math.abs(fit.ox-240)<.01f&&Math.abs(fit.x(240))<.001f,"fit keeps aspect and removes letterbox from touch origin");
        float[] transform=XForm.getInstance();XForm.set(transform,-fit.ox*fit.sx,-fit.oy*fit.sy,fit.sx,fit.sy);float[] point=XForm.transformPoint(transform,2160,1080);
        check(Math.abs(point[0]-1280)<.001f&&Math.abs(point[1]-720)<.001f,"actual affine matrix matches fit geometry");
        int[] automatic=DisplayGeometry.auto720(1080,2400);check(automatic[0]==1600&&automatic[1]==720,"automatic 720p uses physical landscape aspect");
        check(new PerformancePlan("performance","auto720",null,false).resolvedSize(2400,1080).equals("1600x720"),"automatic screen token resolves before Wine receives dimensions");
        check(ThermalPolicy.cutoff(90)==43&&ThermalPolicy.cutoff(40)==40,"thermal threshold limited to owner-requested safe choices");
        check(Math.abs(ThermalPolicy.batteryCelsius(425)-42.5f)<.001f,"battery tenths converted to real Celsius");
        check(Float.isNaN(ThermalPolicy.batteryCelsius(0))&&Float.isNaN(ThermalPolicy.batteryCelsius(-1)),"missing battery sensor stays unknown");
        check(!ThermalPolicy.shouldStop(42.9f,43,2)&&ThermalPolicy.shouldStop(43f,43,0),"cutoff boundary is exact");
        check(ThermalPolicy.shouldStop(Float.NaN,43,4),"Android critical thermal status stops without a battery value");
        String asset="https://github.com/latchidz/LATCHI-RELEASES/releases/download/latchi-gamehub-v0.2.1/LATCHI-HUB.apk",hash="a".repeat(64);
        check(HubUpdatePolicy.validManifest(33002,33003,170000000,hash,asset,"dz.latchi.gh"),"valid future signed-update metadata accepted for download validation");
        check(!HubUpdatePolicy.validManifest(33002,33002,170000000,hash,asset,"dz.latchi.gh"),"no same-version or downgrade update");
        check(!HubUpdatePolicy.validAsset(asset+"?token=bad")&&!HubUpdatePolicy.validAsset(asset.replace("https://","http://")),"no cleartext or credential-query update URL");
        check(!HubUpdatePolicy.validAsset(asset.replace("latchidz/","stranger/"))&&!HubUpdatePolicy.validAsset(asset.replace("github.com/","github.com:444/")),"updates restricted to owner's repository and standard HTTPS");
        check(!HubUpdatePolicy.validManifest(33002,33003,9999999999L,hash,asset,"dz.latchi.gh"),"oversized update blocked before allocation");
        check(!HubUpdatePolicy.validManifest(33002,33003,170000000,"bad",asset,"other.app"),"foreign package and malformed digest blocked");
        check(HubUpdatePolicy.compatibleDevice(35,new String[]{"arm64-v8a","armeabi-v7a"},26,"arm64-v8a"),"ARM64 update compatible with declared Android version");
        check(!HubUpdatePolicy.compatibleDevice(25,new String[]{"arm64-v8a"},26,"arm64-v8a")&&!HubUpdatePolicy.compatibleDevice(35,new String[]{"arm64-v8a"},99,"arm64-v8a"),"updates requiring a newer Android version are not offered");
        check(!HubUpdatePolicy.compatibleDevice(35,new String[]{"x86_64"},26,"arm64-v8a")&&!HubUpdatePolicy.compatibleDevice(35,null,26,"arm64-v8a"),"incompatible or unknown device ABI is not offered an update");
        System.out.println("TOTAL " + count + " PASS");
    }
}
