package com.winlator.latchi;

/** Renderer/touch mapping share the same geometry. Fill stretches without cropping; fit preserves aspect. */
public final class DisplayGeometry {
    public final float sx,sy,ox,oy;
    public DisplayGeometry(int surfaceW,int surfaceH,int guestW,int guestH,boolean fill){
        if(surfaceW<=0||surfaceH<=0||guestW<=0||guestH<=0)throw new IllegalArgumentException("Invalid surface dimensions");
        if(fill){sx=(float)guestW/surfaceW;sy=(float)guestH/surfaceH;ox=oy=0;}
        else {float scale=Math.min((float)surfaceW/guestW,(float)surfaceH/guestH);sx=sy=1f/scale;ox=(surfaceW-guestW*scale)/2f;oy=(surfaceH-guestH*scale)/2f;}
    }
    public float x(float x){return(x-ox)*sx;}
    public float y(float y){return(y-oy)*sy;}
    public static int[] auto720(int width,int height){int w=Math.max(width,height),h=Math.max(1,Math.min(width,height));int result=Math.round(720f*w/h);result=Math.max(960,Math.min(2560,result));return new int[]{result-result%2,720};}
}
