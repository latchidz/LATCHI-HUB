package com.winlator.latchi;

import java.net.URI;

/** No credentials in an update feed. A downloaded APK additionally must match the installed signing certificate. */
public final class HubUpdatePolicy {
    public static final String REPOSITORY="latchidz/LATCHI-RELEASES";
    public static boolean validAsset(String url){try{URI u=new URI(url);String path=u.getPath();return "https".equals(u.getScheme())&&"github.com".equals(u.getHost())&&u.getUserInfo()==null&&u.getPort()==-1&&u.getQuery()==null&&u.getFragment()==null&&path.startsWith("/"+REPOSITORY+"/releases/download/latchi-gamehub-")&&!path.contains("..")&&path.endsWith(".apk");}catch(Exception e){return false;}}
    public static boolean validManifest(long installed,long next,long size,String sha,String url,String pkg){return next>installed&&next<Integer.MAX_VALUE&&size>1024*1024&&size<512L*1024*1024&&sha!=null&&sha.matches("[a-f0-9]{64}")&&"dz.latchi.gh".equals(pkg)&&validAsset(url);}
    public static boolean compatibleDevice(int sdk,String[] supportedAbis,int minimumSdk,String abi){if(minimumSdk<1||sdk<minimumSdk||!"arm64-v8a".equals(abi)||supportedAbis==null)return false;for(String supported:supportedAbis)if(abi.equals(supported))return true;return false;}
    private HubUpdatePolicy(){}
}
