package com.example.wallpaperapp;

/** Shared normalized region math; tested independently of Android. */
public final class RegionGeometry {
    private RegionGeometry() {}
    public static float clamp(float v,float lo,float hi) {
        if (!Float.isFinite(v)) return lo;
        return Math.max(lo,Math.min(hi,v));
    }
    public static float[] box(float a,float b,float c,float d) {
        float left=clamp(Math.min(a,c),0,.98f), top=clamp(Math.min(b,d),0,.98f);
        return new float[]{left,top,clamp(Math.max(a,c),left+.02f,1),clamp(Math.max(b,d),top+.02f,1)};
    }
    public static float[] move(float l,float t,float r,float b,float dx,float dy) {
        float w=r-l,h=b-t;
        float x=clamp(l+dx,0,Math.max(0,1-w)),y=clamp(t+dy,0,Math.max(0,1-h));
        return new float[]{x,y,x+w,y+h};
    }
    public static int page(float offset,int count) {
        return count<=1?0:Math.round(clamp(offset,0,1)*(count-1));
    }
    public static int[] boundedSize(int w,int h,int maxEdge,long maxPixels) {
        if(w<1||h<1||maxEdge<1||maxPixels<1) throw new IllegalArgumentException("Invalid image size");
        double s=Math.min(1d,Math.min((double)maxEdge/Math.max(w,h),Math.sqrt((double)maxPixels/((long)w*h))));
        return new int[]{Math.max(1,(int)Math.floor(w*s)),Math.max(1,(int)Math.floor(h*s))};
    }
}
