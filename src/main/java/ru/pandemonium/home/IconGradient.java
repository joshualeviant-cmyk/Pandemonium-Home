package ru.pandemonium.home;

import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.Drawable;

/** A committed palette is immutable. Workers can finish rendering it after a new edit. */
final class IconGradient {
    private static final String KEY="iconGradient.";
    static final String PINK_KEY="pinkGradient.";
    static final int PINK_INK=0xffad1465,PINK_BASE=0xffffa6c9;
    static final float[] START={.32f,.42f,.68f,.48f,.28f,.72f,.72f,.65f};
    private static final int[] DX={1,1,0,-1,-1,-1,0,1}, DY={0,1,1,1,0,-1,-1,-1};
    final int angle;
    final boolean contrast;
    private final int[] colors;
    private final float[] positions;
    private final int[] ink=new int[256],base=new int[256];

    IconGradient(int[] picked,float[] points,int angle,boolean contrast){
        this.angle=angle&7;this.contrast=contrast;
        colors=picked.clone();positions=points.clone();
        int[] c=colors.clone();
        // Both endpoints use the same polarity so the two ramps never cross
        // halfway through the symbol. Leave already distinct pairs untouched.
        boolean light=luma(c[0])+luma(c[1])>=luma(c[2])+luma(c[3]);
        for(int i=0;i<2&&contrast;i++){
            int high=light?i:i+2,low=light?i+2:i;
            int gap=luma(c[high])-luma(c[low]);
            if(gap<126){
                int t=(126-gap)*256/(255-gap);
                c[high]=mix(c[high],Color.WHITE,t);
                c[low]=mix(c[low],Color.BLACK,t);
            }
        }
        for(int i=0;i<256;i++){
            int t=i+i/128;
            ink[i]=mix(c[0],c[1],t);
            base[i]=mix(c[2],c[3],t);
        }
    }
    int[] colors(){return colors.clone();}
    float[] positions(){return positions.clone();}
    int ink(int step){return ink[step];}
    int base(int step){return base[step];}
    Shader shader(int size,boolean symbol){
        int[] colors=symbol?ink:base;
        float half=size/2f,dx=DX[angle]*half,dy=DY[angle]*half;
        return new LinearGradient(half-dx,half-dy,half+dx,half+dy,colors[0],colors[255],Shader.TileMode.CLAMP);
    }
    static int luma(int c){return (Color.red(c)*3+Color.green(c)*6+Color.blue(c))/10;}
    // Fixed point, including both endpoints. Alpha comes from the original artwork.
    private static int mix(int a,int b,int t){
        int u=256-t;
        int rb=(((a&0xff00ff)*u+(b&0xff00ff)*t)>>>8)&0xff00ff;
        int g=(((a&0xff00)*u+(b&0xff00)*t)>>>8)&0xff00;
        return 0xff000000|rb|g;
    }

    static IconGradient read(SharedPreferences prefs){
        return read(prefs,KEY);
    }
    static IconGradient read(SharedPreferences prefs,String key){
        if(!prefs.getBoolean(key+"enabled",false))return null;
        int[] colors=new int[4];float[] positions=START.clone();
        for(int i=0;i<4;i++)colors[i]=prefs.getInt(key+"color"+i,i<2?Color.WHITE:Color.BLACK);
        for(int i=0;i<8;i++)positions[i]=prefs.getFloat(key+"point"+i,START[i]);
        return new IconGradient(colors,positions,prefs.getInt(key+"angle",1),prefs.getBoolean(key+"contrast",true));
    }
    static void save(SharedPreferences prefs,IconGradient value){
        SharedPreferences.Editor e=prefs.edit();
        put(e,KEY,value);e.apply();
    }
    static void put(SharedPreferences.Editor e,String key,IconGradient value){
        e.putBoolean(key+"enabled",value!=null);
        if(value!=null){
            e.putInt(key+"angle",value.angle).putBoolean(key+"contrast",value.contrast);
            for(int i=0;i<4;i++)e.putInt(key+"color"+i,value.colors[i]);
            for(int i=0;i<8;i++)e.putFloat(key+"point"+i,value.positions[i]);
        }
    }

    /** Cache coverage and alpha for the live preview. The original WebP is never mutated. */
    static final class Artwork {
        final Bitmap bitmap;
        final int n;
        private final int[] coverage,pixels;
        Artwork(Drawable drawable,int size){this(drawable,size,false);}
        Artwork(Drawable drawable,int size,boolean pink){
            n=size;
            bitmap=Bitmap.createBitmap(n,n,Bitmap.Config.ARGB_8888);
            drawable.setBounds(0,0,n,n);
            drawable.draw(new Canvas(bitmap));
            coverage=new int[n*n];pixels=new int[n*n];
            bitmap.getPixels(coverage,0,n,0,0,n,n);
            for(int i=0;i<coverage.length;i++){
                int c=coverage[i];
                // The two flat pink colors differ most in green. Recover the dark
                // symbol and its antialiased edges independently of the tile alpha.
                int shade=pink?(Color.green(PINK_BASE)-Color.green(c))*256/
                    (Color.green(PINK_BASE)-Color.green(PINK_INK)):(luma(c)-25)*256/188;
                coverage[i]=(c&0xff000000)|Math.max(0,Math.min(256,shade));
            }
        }
        Bitmap render(IconGradient g){
            int dx=DX[g.angle],dy=DY[g.angle];
            int span=(n-1)*(Math.abs(dx)+Math.abs(dy));
            int origin=(n-1)*((dx<0?1:0)+(dy<0?1:0));
            int k=0;
            for(int y=0;y<n;y++){
                int step=origin+y*dy;
                for(int x=0;x<n;x++,k++,step+=dx){
                    int p=coverage[k],t=step*255/span;
                    pixels[k]=(p&0xff000000)|(mix(g.base[t],g.ink[t],p&511)&0xffffff);
                }
            }
            bitmap.setPixels(pixels,0,n,0,0,n,n);
            return bitmap;
        }
    }
}
