package ru.pandemonium.home;

import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Build;
import android.view.*;
import android.widget.*;
import static ru.pandemonium.home.Home.*;

/** Shared materials, controls and small ornaments for launcher-owned windows. */
final class Rose {
    static final int PAPER=0xffffeef7, BUD=0xffffa7ce, SOFT=0xffdbacc4, MUTED=0xffc798b5;
    static final int DARK=0xff360d25, DANGER=0xffff90aa, LINE=0x38ffacd1;
    static final Typeface MEDIUM=Typeface.create("sans-serif-medium",Typeface.NORMAL);

    static LinearLayout col(Home h){
        LinearLayout l=new LinearLayout(h);l.setOrientation(LinearLayout.VERTICAL);return l;
    }
    static LinearLayout row(Home h){
        LinearLayout r=new LinearLayout(h);r.setGravity(Gravity.CENTER_VERTICAL);return r;
    }
    static LinearLayout.LayoutParams lp(int w,int ht){return new LinearLayout.LayoutParams(w,ht);}
    static LinearLayout.LayoutParams weight(){return new LinearLayout.LayoutParams(0,WRAP,1);}
    static TextView label(Home h,String text,int size,int tint){
        TextView t=h.text(text,size,h.windows.color(tint));
        t.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);t.setMaxLines(3);
        return t;
    }
    static TextView section(Home h,String text,boolean compact){
        TextView v=label(h,text,13,BUD);v.setTypeface(h.fonts.menu(MEDIUM));
        v.setPadding(h.dp(4),h.dp(compact?9:15),0,h.dp(compact?5:8));return v;
    }
    static GradientDrawable surface(Home h,int radius,int a,int b,int stroke){
        return h.windows.card(h,radius,a,b,stroke);
    }
    static GradientDrawable plain(Home h,int radius,int a,int b,int stroke){
        GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{a,b});
        g.setCornerRadius(h.dp(radius));
        if(stroke!=0)g.setStroke(Math.max(1,h.dp(.65f)),stroke);
        return g;
    }
    static RippleDrawable ripple(Home h,Drawable d,int radius){
        return new RippleDrawable(ColorStateList.valueOf(h.windows.source==null?0x34ffacd5:WindowTheme.alpha(h.windows.accent,52)),d,h.rounded(Color.WHITE,radius));
    }
    static Drawable tap(Home h,int radius){
        return ripple(h,null,radius);
    }
    static Drawable glyph(Home h,int res,int size,int tint){
        Drawable d=h.getResources().getDrawable(res,null).mutate();
        d.setTint(h.windows.color(tint));d.setBounds(0,0,h.dp(size),h.dp(size));return d;
    }
    static ImageView image(Home h,int res,int tint){
        ImageView v=new ImageView(h);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);v.setImageResource(res);v.setColorFilter(h.windows.color(tint));
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return v;
    }
    static ImageView badge(Home h,int symbol,boolean danger){
        ImageView v=image(h,symbol,danger?DANGER:BUD);
        int p=h.dp(7);v.setPadding(p,p,p,p);
        v.setBackground(danger?plain(h,12,0xff601f35,0xff381327,0x44f99cc9):
            surface(h,12,0xff59203f,0xff37132e,0x44f99cc9));
        return v;
    }
    static void more(Home h,LinearLayout row,boolean external){
        ImageView arrow=image(h,external?R.drawable.ui_open:R.drawable.ui_right,MUTED);
        row.addView(arrow,lp(h.dp(17),h.dp(17)));
    }
    static void divider(Home h,LinearLayout parent,int inset){
        View line=new View(h);line.setBackgroundColor(h.windows.line);
        LinearLayout.LayoutParams p=lp(MATCH,1);p.leftMargin=h.dp(inset);p.rightMargin=h.dp(8);
        parent.addView(line,p);
    }
    static void field(Home h,EditText e){
        int pad=h.dp(14);
        e.setTypeface(h.fonts.menu(e.getTypeface()));
        e.setTextColor(h.windows.paper);e.setHintTextColor(h.windows.muted);
        e.setHighlightColor(h.windows.source==null?0x7ab93878:WindowTheme.alpha(h.windows.accent,90));
        e.setBackground(surface(h,16,0xff1a0715,0xff2a0d21,0x99db6f9e));
        e.setPadding(pad,h.dp(13),pad,h.dp(13));
        e.setMinHeight(h.dp(50));
    }
    static void tab(Home h,TextView t,boolean active){
        tab(h,t,active,h.windows);
    }
    static void tab(Home h,TextView t,boolean active,WindowTheme colors){
        t.setSelected(active);t.setGravity(Gravity.CENTER);
        t.setTextColor(active?colors.dark:colors.soft);
        t.setTypeface(h.fonts.menu(active?MEDIUM:Typeface.DEFAULT));
        t.setBackground(ripple(h,active?(colors.source==null?plain(h,22,0xffffb9d7,0xfff887bc,0x69ffe2ef):
            colors.button(h,22)):null,22));
    }
    static void tabs(Home h,LinearLayout rail){
        rail.setBackground(surface(h,24,0xff1e0719,0xff220b1e,0x43f48cb8));
        int gap=h.dp(4);rail.setPadding(gap,gap,gap,gap);
    }
    static void page(Home h,LinearLayout box){
        GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xff360d28,0xff1b0a1a,0xff130915});
        box.setBackground(h.windows.source==null?g:h.windows.background());
    }
    static TextView pageTitle(Home h,String title){
        TextView text=label(h,title,21,PAPER);text.setMaxLines(1);
        text.setTypeface(h.fonts.menu(h.getResources().getFont(R.font.pandemonium)));
        text.setCompoundDrawablesRelative(glyph(h,R.drawable.ui_left,20,BUD),null,null,null);
        text.setCompoundDrawablePadding(h.dp(8));text.setBackground(tap(h,14));
        if(Build.VERSION.SDK_INT>=28)text.setAccessibilityHeading(true);
        return text;
    }

    /** A mirrored briar and a four-point glint, matching the dial's date separator. */
    static final class Crest extends View {
        final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path sprig=new Path(),leaves=new Path(),star=new Path();
        WindowTheme colors;
        Crest(Home h){
            super(h);colors=h.windows;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            ink.setStrokeCap(Paint.Cap.ROUND);
            sprig.moveTo(10,0);sprig.cubicTo(32,-.5f,37,5,50,1);sprig.cubicTo(56,-1,64,-1,81,0);
            sprig.moveTo(26,1);sprig.cubicTo(32,2,38,-6,44,-4);sprig.cubicTo(49,-2,43,1,42,-2);
            leaves.moveTo(21,0);leaves.quadTo(24,-4,30,-4);leaves.quadTo(27,-.8f,21,0);
            leaves.moveTo(31,2);leaves.quadTo(38,2,43,7);leaves.quadTo(35,6,31,2);
            leaves.moveTo(50,1);leaves.quadTo(51,-4,59,-5);leaves.quadTo(56,-1,50,1);
            leaves.moveTo(14,0);leaves.lineTo(18,-2);leaves.lineTo(22,0);leaves.lineTo(18,2);leaves.close();
            star.moveTo(0,-9);star.cubicTo(1,-2,2,-1,8,0);star.cubicTo(2,1,1,2,0,9);
            star.cubicTo(-1,2,-2,1,-8,0);star.cubicTo(-2,-1,-1,-2,0,-9);
        }
        @Override public void onDraw(Canvas c){
            float s=Math.min(getWidth()/188f,getHeight()/25f);
            c.translate(getWidth()/2f,getHeight()/2f);c.scale(s,s);
            ink.setStyle(Paint.Style.FILL);ink.setColor(colors.source==null?0xffffc9e2:colors.paper);c.drawPath(star,ink);
            ink.setColor(colors.source==null?0xff7c1b50:colors.dark);c.drawCircle(0,0,1.35f,ink);
            for(int i=0;i<2;i++){
                c.scale(-1,1);ink.setColor(colors.source==null?0xffdf7fa9:colors.accentStart);ink.setStrokeWidth(.8f);
                ink.setStyle(Paint.Style.STROKE);c.drawPath(sprig,ink);
                ink.setStyle(Paint.Style.FILL);ink.setColor(colors.source==null?0xffef92bd:colors.accentEnd);c.drawPath(leaves,ink);
                c.drawCircle(86,0,1,ink);c.drawCircle(31,-5,1,ink);
                c.save();c.translate(65,0);c.scale(.45f,.45f);c.drawPath(star,ink);c.restore();
            }
        }
    }

    /** A single clipped surface. The rim catches light at the top and the foot. */
    static class Panel extends LinearLayout {
        final Paint rim=new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF rect=new RectF();
        final float radius;
        WindowTheme colors;
        Panel(Home h){
            super(h);setOrientation(VERTICAL);setClickable(true);
            radius=h.dp(26);
            setClipToOutline(true);setElevation(h.dp(14));
            rim.setStyle(Paint.Style.STROKE);rim.setStrokeWidth(Math.max(1,h.dp(.92f)));
            paint(h.windows);
        }
        void paint(WindowTheme theme){
            colors=theme;
            GradientDrawable g=colors.background();g.setCornerRadius(radius);
            setBackground(g);updateRim(getHeight());invalidate();
        }
        private void updateRim(int height){
            if(height<=0)return;
            int[] stops=colors.source==null?new int[]{0xfff390bf,0xaaae517d,0x99ab4874,0xb7ec80b4}:
                new int[]{colors.accentStart,WindowTheme.alpha(colors.accentStart,100),
                    WindowTheme.alpha(colors.accentEnd,78),WindowTheme.alpha(colors.accentEnd,186)};
            rim.setShader(new LinearGradient(0,0,0,height,stops,new float[]{0,.17f,.8f,1},Shader.TileMode.CLAMP));
        }
        @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
            super.onSizeChanged(w,h,oldW,oldH);float m=rim.getStrokeWidth()/2;
            if(h==0||w==0)return;
            rect.set(m,m,w-m,h-m);
            updateRim(h);
        }
        @Override protected void dispatchDraw(Canvas canvas){
            super.dispatchDraw(canvas);
            canvas.drawRoundRect(rect,radius,radius,rim);
        }
    }
}
