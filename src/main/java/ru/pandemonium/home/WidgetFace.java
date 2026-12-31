package ru.pandemonium.home;

import android.graphics.*;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.StaticLayout;
import android.view.View;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import static ru.pandemonium.home.Home.*;

/** Local widgets use a consistent face and never need a network connection. */
final class WidgetFace extends View {
    final Widgets owner;
    final Widget t;
    final Home h;
    final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    final TextPaint writing=new TextPaint(Paint.ANTI_ALIAS_FLAG);
    final Typeface plain=Typeface.create("sans-serif-medium",Typeface.NORMAL);
    final Typeface type;
    final int rose=0xffff9bc6,silver=0xffffedf7,muted=0xffdbafc7;
    final Path path=new Path();
    float width,height;
    private LinearGradient background;
    private static final String[] DAYS={"Пн","Вт","Ср","Чт","Пт","Сб","Вс"};
    private static final String[] NUMBERS=new String[32];
    static {for(int i=1;i<=31;i++)NUMBERS[i]=Integer.toString(i);}
    private StaticLayout memoLayout;
    private String memoText;
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        super.onSizeChanged(w,h,oldW,oldH);
        memoLayout=null;
        if(w>0&&h>0)background=new LinearGradient(0,0,w,h,new int[]{0xf4551136,0xf52c0a23,0xf01b071a},null,Shader.TileMode.CLAMP);
    }
    WidgetFace(Widgets owner,Widget t){
        super(owner.h);this.owner=owner;this.h=owner.h;this.t=t;
        type=h.getResources().getFont(R.font.pandemonium);
        setContentDescription(t.label);
        setOnClickListener(v->owner.tap(t));
        setOnLongClickListener(v->{owner.menu(t);return true;});
    }
    float d(float dp){return dp*getResources().getDisplayMetrics().density;}
    void txt(String s,float x,float y,float sp,int color,Paint.Align a,Typeface f){
        ink.setTextSize(d(sp));ink.setTextAlign(a);ink.setTypeface(f);ink.setColor(color);
        ink.setStyle(Paint.Style.FILL);ink.setStrokeWidth(0);
        canvas.drawText(s,x,y-(ink.ascent()+ink.descent())*.5f,ink);
    }
    Canvas canvas;
    void sparkle(float x,float y,float radius){
        path.reset();path.moveTo(x,y-radius);
        path.quadTo(x,y,x+radius*.8f,y);path.quadTo(x,y,x,y+radius);
        path.quadTo(x,y,x-radius*.8f,y);path.quadTo(x,y,x,y-radius);
        ink.setStyle(Paint.Style.FILL);ink.setColor(rose);canvas.drawPath(path,ink);
    }
    void stroke(int color,float dp){
        ink.setStyle(Paint.Style.STROKE);ink.setStrokeCap(Paint.Cap.ROUND);
        ink.setColor(color);ink.setStrokeWidth(d(dp));
    }
    @Override protected void onDraw(Canvas c){
        canvas=c;width=getWidth();height=getHeight();
        float round=Math.min(d(21),height*.34f);
        ink.setShader(background);
        ink.setStyle(Paint.Style.FILL);c.drawRoundRect(0,0,width,height,round,round,ink);ink.setShader(null);
        stroke(0xc3ee82b0,1.1f);
        c.drawRoundRect(d(.7f),d(.7f),width-d(.7f),height-d(.7f),round,round,ink);
        stroke(0x456f3356,.8f);
        c.drawRoundRect(d(4),d(4),width-d(4),height-d(4),round-d(3),round-d(3),ink);
        sparkle(width*.5f,d(4),d(3.2f));
        if(t.type.equals(Widget.POWER))power();
        if(t.type.equals(Widget.MONTH))month();
        if(t.type.equals(Widget.NOTE))memo();
        if(t.type.equals(Widget.SEARCH))search();
        canvas=null;
    }
    void power(){
        boolean compact=width<d(126);
        float radius=Math.min(Math.min(width,height)*.345f,d(compact?35:32));
        if(!compact)radius=Math.min(radius,(width-d(96))*.5f+d(4));
        float x=compact?width/2:radius+d(12),y=height/2;
        stroke(0x7d9e4270,4.2f);canvas.drawCircle(x,y,radius,ink);
        if(owner.percent>=0){
            stroke(rose,3.8f);canvas.drawArc(x-radius,y-radius,x+radius,y+radius,-90,3.6f*owner.percent,false,ink);
        }
        String percent=owner.percent>=0?owner.percent+"%":"—";
        txt(percent,x,y,Math.min(18f,radius/d(1)*.52f),silver,Paint.Align.CENTER,plain);
        if(!compact){
            float left=x+radius+d(12),space=(width-left-d(6))/d(1);
            txt("Заряд",left,y-d(10),Math.min(19f,space/3.5f),silver,Paint.Align.LEFT,type);
            String note=owner.charging?"Заряжается":"От батареи";
            txt(note,left,y+d(10),Math.min(12f,space/6.25f),muted,Paint.Align.LEFT,Typeface.DEFAULT);
            if(width> d(222))sparkle(width-d(23),y,d(9));
        }
    }
    void month(){
        Calendar now=Calendar.getInstance();
        int today=now.get(Calendar.DAY_OF_MONTH);
        String label=new SimpleDateFormat("LLLL yyyy",RU).format(now.getTime());
        label=label.substring(0,1).toUpperCase(RU)+label.substring(1);
        now.set(Calendar.DAY_OF_MONTH,1);
        int start=(now.get(Calendar.DAY_OF_WEEK)+5)%7;
        int days=now.getActualMaximum(Calendar.DAY_OF_MONTH);
        float left=d(9),dx=(width-2*left)/7f;
        float top=Math.min(d(38),height*.23f);
        float dy=(height-top-d(7))/(1+(days+start+6)/7);
        float font=Math.min(14,Math.min(dx/d(1)*.61f,dy/d(1)*.69f));
        txt(label,width/2,top*.58f,Math.min(19,Math.min(top/d(2.4f),width/d(10.5f))),silver,Paint.Align.CENTER,type);

        for(int i=0;i<7;i++)txt(DAYS[i],left+(i+.5f)*dx,top+dy*.5f,font*.88f,i<5?muted:rose,Paint.Align.CENTER,plain);
        for(int i=1;i<=days;i++){
            int k=i+start-1;
            float x=left+(k%7+.5f)*dx,y=top+(k/7+1.5f)*dy;
            if(today==i){
                ink.setStyle(Paint.Style.FILL);ink.setColor(rose);
                canvas.drawCircle(x,y,Math.min(dx,dy)*.49f,ink);
            }
            txt(NUMBERS[i],x,y,font,i==today?0xff330923:(k%7>=5?rose:silver),Paint.Align.CENTER,plain);
        }
    }
    void memo(){
        float left=d(14),top=Math.min(d(35),height*.41f);
        txt("Заметка",left,top*.61f,Math.min(16f,top/d(2.2f)),rose,Paint.Align.LEFT,type);
        sparkle(width-d(20),top*.62f,d(5));
        if(memoLayout==null||!t.note.equals(memoText)){
            memoText=t.note;
            String text=t.note.trim().isEmpty()?"Коснись, чтобы написать":t.note;
            float size=Math.max(11,Math.min(height<d(100)?13:15, (height-top-d(6))/d(1.34f)));
            writing.setTypeface(Typeface.DEFAULT);writing.setTextSize(d(size));writing.setColor(t.note.isEmpty()?muted:silver);
            int lines=Math.max(1,(int)((height-top-d(7))/writing.getFontSpacing()));
            memoLayout=StaticLayout.Builder.obtain(text,0,text.length(),writing,Math.max(1,(int)(width-2*left)))
                .setIncludePad(false).setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).build();
        }
        canvas.save();canvas.translate(left,top);memoLayout.draw(canvas);canvas.restore();
    }
    void search(){
        float x=d(26),y=height/2;
        stroke(rose,2.1f);canvas.drawCircle(x,y,d(7.5f),ink);
        canvas.drawLine(x+d(5.5f),y+d(5.5f),x+d(11),y+d(11),ink);
        boolean wide=width>=d(230);
        txt(wide?"Найти приложение":"Поиск",d(47),y,15,silver,Paint.Align.LEFT,plain);
        sparkle(width-d(23),y,d(7));
    }
}
