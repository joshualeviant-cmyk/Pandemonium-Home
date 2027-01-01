package ru.pandemonium.home;

import android.content.res.ColorStateList;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import static ru.pandemonium.home.Home.*;
import static ru.pandemonium.home.Rose.*;

/** The large sample, shape choices and final PNG share the same geometry. */
final class IconCrop {
    static final int FULL=0,ROUNDED=1,CIRCLE=2;
    private static final String[] NAMES={"Целиком","Скруглить","Круг"};
    private final Home h;
    private final Bitmap source;
    private final Paint bitmapPaint=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Matrix transform=new Matrix();
    final View preview;
    private final LinearLayout[] choices=new LinearLayout[3];
    private final TextView hint;
    int shape;
    float zoom=1,dx,dy;

    IconCrop(Home home,Bitmap picture){
        h=home;source=picture;
        paint.setShader(new BitmapShader(source,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP));
        shape=source.hasAlpha()?FULL:ROUNDED;
        preview=new View(h){
            float x,y;
            @Override protected void onDraw(Canvas canvas){render(canvas,getWidth(),shape);}
            @Override public boolean onTouchEvent(MotionEvent event){
                float nx=event.getX(),ny=event.getY();
                switch(event.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:
                        getParent().requestDisallowInterceptTouchEvent(true);break;
                    case MotionEvent.ACTION_MOVE:
                        dx+=(nx-x)/getWidth();dy+=(ny-y)/getHeight();update();break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        getParent().requestDisallowInterceptTouchEvent(false);break;
                }
                x=nx;y=ny;return true;
            }
        };
        preview.setContentDescription("Предпросмотр значка. Перетащи изображение для кадрирования.");
        hint=h.text("",13,h.windows.soft);hint.setMaxLines(2);
    }
    private float scale(int mode){
        return zoom/(mode==FULL?Math.max(source.getWidth(),source.getHeight()):Math.min(source.getWidth(),source.getHeight()));
    }
    private float limit(float offset,float extent){
        float max=Math.max(0,(extent-1)/2);
        return Math.max(-max,Math.min(max,offset));
    }
    private void update(){
        float scale=scale(shape);
        dx=limit(dx,source.getWidth()*scale);dy=limit(dy,source.getHeight()*scale);
        boolean pan=source.getWidth()*scale>1.001f||source.getHeight()*scale>1.001f;
        hint.setText(pan?"Перетащи картинку на образце выше.":"Увеличь картинку, чтобы сдвинуть её.");
        preview.invalidate();
        for(LinearLayout choice:choices)if(choice!=null)choice.getChildAt(0).invalidate();
    }
    void render(Canvas c,int size,int mode){
        float s=scale(mode),w=source.getWidth()*s,height=source.getHeight()*s;
        float left=size*((1-w)*.5f+limit(dx,w)),top=size*((1-height)*.5f+limit(dy,height));
        transform.setScale(size*s,size*s);
        transform.postTranslate(left,top);
        if(mode==FULL){
            c.save();c.clipRect(0,0,size,size);
            c.drawBitmap(source,transform,bitmapPaint);c.restore();
        }else{
            paint.getShader().setLocalMatrix(transform);
            float radius=size*(mode==CIRCLE?.5f:.24f);
            c.drawRoundRect(0,0,size,size,radius,radius,paint);
        }
    }
    Bitmap result(){
        Bitmap b=Bitmap.createBitmap(256,256,Bitmap.Config.ARGB_8888);
        render(new Canvas(b),b.getWidth(),shape);return b;
    }
    void controls(LinearLayout body,boolean compact){
        body.addView(section(h,"Форма",compact));
        LinearLayout row=row(h);
        for(int i=0;i<choices.length;i++){
            int index=i;
            LinearLayout tile=choices[i]=col(h);tile.setGravity(Gravity.CENTER);
            View sample=new View(h){
                @Override protected void onDraw(Canvas c){render(c,getWidth(),index);}
            };
            int side=h.dp(compact?28:38);
            tile.addView(sample,lp(side,side));
            TextView title=h.text(NAMES[i],13,h.windows.paper);
            title.setPadding(0,h.dp(4),0,0);tile.addView(title,lp(MATCH,WRAP));
            tile.setOnClickListener(v->select(index));tile.setContentDescription(NAMES[i]);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,h.dp(compact?65:86),1);
            if(i!=0)p.leftMargin=h.dp(7);
            row.addView(tile,p);
        }
        body.addView(row,lp(MATCH,WRAP));select(shape);
        LinearLayout line=row(h);line.setPadding(h.dp(4),h.dp(compact?4:9),h.dp(4),0);
        line.addView(label(h,"Масштаб",14,PAPER));
        SeekBar scale=new SeekBar(h);scale.setMax(200);scale.setContentDescription("Масштаб значка");
        scale.setProgressTintList(ColorStateList.valueOf(h.windows.accent));
        scale.setThumbTintList(ColorStateList.valueOf(h.windows.accent));
        line.addView(scale,new LinearLayout.LayoutParams(0,h.dp(46),1));
        TextView value=h.text("100%",13,h.windows.accent);value.setTypeface(MEDIUM);
        value.setContentDescription("Сбросить масштаб и положение");
        value.setOnClickListener(v->{dx=dy=0;scale.setProgress(0);update();});
        line.addView(value,lp(h.dp(49),h.dp(46)));
        scale.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar bar){}
            public void onStopTrackingTouch(SeekBar bar){}
            public void onProgressChanged(SeekBar bar,int progress,boolean user){
                zoom=1+progress/100f;value.setText((100+progress)+"%");update();
            }
        });
        body.addView(line,lp(MATCH,WRAP));body.addView(hint,lp(MATCH,WRAP));
    }
    void select(int selected){
        shape=selected;
        for(int i=0;i<choices.length;i++){
            boolean on=i==shape;LinearLayout tile=choices[i];
            tile.setSelected(on);
            tile.setBackground(ripple(h,plain(h,16,WindowTheme.alpha(h.windows.accentStart,on?60:21),
                WindowTheme.alpha(h.windows.accentEnd,on?37:11),on?h.windows.accent:h.windows.line),16));
            TextView name=(TextView)tile.getChildAt(1);
            name.setTextColor(on?h.windows.accent:h.windows.paper);
            name.setTypeface(h.fonts.menu(on?MEDIUM:Typeface.DEFAULT));
        }
        update();
    }
}
