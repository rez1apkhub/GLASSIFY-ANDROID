import com.example.wallpaperapp.RegionGeometry;
public final class GeometryTest {
    private static int n=0;
    private static void check(boolean ok,String text){if(!ok)throw new AssertionError(text);System.out.println("PASS "+text);n++;}
    private static boolean near(float a,float b){return Math.abs(a-b)<.0001f;}
    public static void main(String[] args){
        float[] b=RegionGeometry.box(.8f,.7f,.2f,.1f);
        check(near(b[0],.2f)&&near(b[1],.1f)&&near(b[2],.8f)&&near(b[3],.7f),"reverse drag normalization");
        b=RegionGeometry.box(.99f,.99f,1f,1f);
        check(b[2]<=1f&&b[3]<=1f&&b[2]-b[0]>=.019f,"edge minimum size");
        b=RegionGeometry.box(-1,-1,2,3);
        check(near(b[0],0)&&near(b[1],0)&&near(b[2],1)&&near(b[3],1),"clip bounds");
        b=RegionGeometry.move(.1f,.2f,.4f,.5f,1,1);
        check(near(b[2],1)&&near(b[3],1)&&near(b[2]-b[0],.3f),"move lower right preserves size");
        b=RegionGeometry.move(.4f,.4f,.8f,.7f,-1,-1);
        check(near(b[0],0)&&near(b[1],0)&&near(b[2],.4f),"move upper left");
        check(RegionGeometry.page(Float.NaN,4)==0,"missing offset first page");
        check(RegionGeometry.page(0,4)==0&&RegionGeometry.page(1,4)==3,"four page endpoints");
        check(RegionGeometry.page(1f/3f,4)==1&&RegionGeometry.page(2f/3f,4)==2,"four page intermediate offsets");
        check(RegionGeometry.page(.9f,1)==0,"single page");
        check(RegionGeometry.page(-10f,4)==0&&RegionGeometry.page(10f,4)==3,"offset clamp");
        int[] d=RegionGeometry.boundedSize(1080,2400,4320,9000000);
        check(d[0]==1080&&d[1]==2400,"native resolution");
        d=RegionGeometry.boundedSize(2160,3840,2560,9000000);
        check(d[0]==1440&&d[1]==2560,"live render memory cap");
        d=RegionGeometry.boundedSize(4320,7680,4320,9000000);
        check((long)d[0]*d[1]<=9000000&&d[1]<=4320,"pixel allocation cap");
        check(RegionGeometry.clamp(Float.NaN,0f,1f)==0f,"nonfinite clamp");
        boolean invalid=false;try{RegionGeometry.boundedSize(0,100,900,1000);}catch(IllegalArgumentException e){invalid=true;}
        check(invalid,"invalid dimensions rejected");
        System.out.println(n+" geometry assertions passed.");
    }
}
