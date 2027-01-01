package ru.pandemonium.home;

import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import static android.graphics.drawable.GradientDrawable.Orientation.*;
import static ru.pandemonium.home.Rose.*;

/** One immutable palette for launcher-owned panels. Drafts never mutate the saved palette. */
final class WindowTheme {
    static final int LINKED=0, CUSTOM=1, CLASSIC=2;
    private static final String MODE="windows.mode", KEY="windows.gradient.";
    private static final GradientDrawable.Orientation[] DIRECTIONS={
        LEFT_RIGHT, TL_BR, TOP_BOTTOM, TR_BL, RIGHT_LEFT, BR_TL, BOTTOM_TOP, BL_TR
    };

    final int mode;
    final IconGradient source;
    final GradientDrawable.Orientation direction;
    final int start,end,accentStart,accentEnd,accent,paper,soft,muted,dark,line;

    static WindowTheme read(SharedPreferences prefs,IconGradient icons){
        int mode=prefs.getInt(MODE,LINKED);
        if(mode==CUSTOM)return new WindowTheme(CUSTOM,IconGradient.read(prefs,KEY));
        if(mode==CLASSIC)return new WindowTheme(CLASSIC,null);
        return new WindowTheme(LINKED,icons);
    }
    static void apply(Home h,int mode,IconGradient draft){
        SharedPreferences.Editor edit=h.prefs.edit().putInt(MODE,mode);
        if(mode!=LINKED)IconGradient.put(edit,KEY,mode==CUSTOM?draft:null);
        edit.apply();
        h.windows=read(h.prefs,h.icons.linkedPalette());
    }
    // With no icon gradient yet, open the sampler unless the user chose to follow icons.
    boolean showLinked(SharedPreferences prefs){
        return mode==LINKED&&(source!=null||prefs.contains(MODE));
    }
    static IconGradient savedCustom(SharedPreferences prefs){return IconGradient.read(prefs,KEY);}

    WindowTheme(int mode,IconGradient source){
        this.mode=mode;this.source=source;
        if(source==null){
            direction=TOP_BOTTOM;start=0xff46132f;end=0xff240b20;
            accentStart=0xffffb9d7;accentEnd=0xfff887bc;
            accent=BUD;paper=PAPER;soft=SOFT;muted=MUTED;dark=DARK;line=LINE;
            return;
        }
        direction=DIRECTIONS[source.angle];
        // Preserve the hues of the four samples. Bound the brightness of both
        // ends so the label remains legible even when the ramps would cross.
        start=surfaceTone(source.base(0));
        end=surfaceTone(source.base(255));
        accentStart=highlight(source.ink(0));
        accentEnd=highlight(source.ink(255));
        accent=mix(accentStart,accentEnd,145);
        paper=mix(accent,Color.WHITE,208);
        soft=mix(accent,paper,78);
        muted=mix(accent,Color.BLACK,32);
        dark=mix(start,Color.BLACK,180);
        line=alpha(accent,65);
    }
    private static int surfaceTone(int color){
        int c=mix(color,0xff0a0811,42);
        // Keep saturated dark colors intact, including deep blues and purples.
        double light=Color.luminance(c);
        if(light<=.052)return c;
        return mix(c,Color.BLACK,Math.round(255*(1-(float)Math.sqrt(.052/light))));
    }
    private static int highlight(int color){
        if(Color.luminance(color)>=.56f)return color;
        int lo=0,hi=255;
        while(hi-lo>1){
            int n=(lo+hi)/2;
            if(Color.luminance(mix(color,Color.WHITE,n))<.56f)lo=n;else hi=n;
        }
        return mix(color,Color.WHITE,hi);
    }
    static int alpha(int c,int a){return (a<<24)|(c&0xffffff);}
    static int mix(int a,int b,int amount){
        int keep=255-amount;
        return Color.rgb((Color.red(a)*keep+Color.red(b)*amount)/255,
            (Color.green(a)*keep+Color.green(b)*amount)/255,
            (Color.blue(a)*keep+Color.blue(b)*amount)/255);
    }
    int color(int original){
        switch(original){
            case BUD:return accent;
            case SOFT:return soft;
            case MUTED:return muted;
            case PAPER:return paper;
            case DARK:return dark;
            case LINE:return line;
            default:return original;
        }
    }
    GradientDrawable background(){
        return new GradientDrawable(direction,source==null?
            new int[]{start,0xff2a0d22,0xff1d0a1b,end}:new int[]{start,end});
    }
    GradientDrawable button(Home h,int radius){
        GradientDrawable g=new GradientDrawable(direction,new int[]{accentStart,accentEnd});
        g.setCornerRadius(h.dp(radius));g.setStroke(Math.max(1,h.dp(.65f)),alpha(paper,110));
        return g;
    }
    GradientDrawable card(Home h,int radius,int a,int b,int stroke){
        if(source==null)return Rose.plain(h,radius,a,b,stroke);
        boolean opaque=Color.alpha(a)==255&&Color.alpha(b)==255;
        int first=opaque?mix(start,Color.BLACK,102):alpha(accentStart,Math.min(40,Color.alpha(a)));
        int last=opaque?mix(end,Color.BLACK,102):alpha(accentEnd,Math.min(24,Color.alpha(b)));
        GradientDrawable g=new GradientDrawable(direction,new int[]{first,last});
        g.setCornerRadius(h.dp(radius));
        if(stroke!=0)g.setStroke(Math.max(1,h.dp(.65f)),alpha(accent,Color.alpha(stroke)));
        return g;
    }
}
