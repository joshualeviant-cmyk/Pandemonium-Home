package ru.pandemonium.home;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import static ru.pandemonium.home.Home.*;
import static ru.pandemonium.home.Rose.*;

/** Four wallpaper samples, two for the symbol and two for the tile. Only Apply commits. */
final class GradientEditor {
    private static final String[] SYMBOLS={"phone","firefox","messages","camera","telegram"};
    private static final String[] ARROWS={"→","↘","↓","↙","←","↖","↑","↗"};
    static View entry(Home h){
        LinearLayout row=row(h);
        row.setPadding(h.dp(12),h.dp(3),h.dp(9),0);row.setMinimumHeight(h.dp(50));
        row.setBackground(tap(h,14));
        int mode=h.icons.style();
        IconGradient g=h.icons.palette(mode);
        int[] colors=g!=null?new int[]{g.ink(0),g.ink(255),g.base(0),g.base(255)}:
            mode==1?new int[]{IconGradient.PINK_INK,IconGradient.PINK_BASE}:
            new int[]{0xffffdaed,0xffff85bb,0xff812050,0xff3d092b};
        View ramp=new View(h);
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,colors);
        d.setCornerRadius(h.dp(12));d.setStroke(1,WindowTheme.alpha(h.windows.accent,102));ramp.setBackground(d);
        row.addView(ramp,lp(h.dp(52),h.dp(22)));
        TextView title=label(h,"Градиент значков",15,PAPER);
        title.setTypeface(h.fonts.menu(MEDIUM));title.setPadding(h.dp(12),0,h.dp(4),0);
        row.addView(title,weight());more(h,row,false);
        row.setOnClickListener(v->h.wallpapers.editColors(false));
        return row;
    }

    static View windowEntry(Home h){
        WindowTheme theme=h.windows;
        LinearLayout row=row(h);
        row.setMinimumHeight(h.dp(54));row.setPadding(h.dp(12),h.dp(3),h.dp(9),h.dp(3));
        row.setBackground(tap(h,14));
        // A tiny window shows both ramps, including their direction.
        LinearLayout tile=row(h);
        GradientDrawable bg=theme.background();
        bg.setCornerRadius(h.dp(9));bg.setStroke(Math.max(h.dp(1),1),WindowTheme.alpha(theme.accent,158));
        tile.setBackground(bg);tile.setGravity(Gravity.TOP);
        tile.setPadding(h.dp(5),h.dp(5),h.dp(5),h.dp(5));
        View pill=new View(h);pill.setBackground(theme.button(h,5));
        tile.addView(pill,lp(h.dp(22),h.dp(8)));
        View other=new View(h);other.setBackground(h.rounded(WindowTheme.alpha(theme.paper,50),5));
        LinearLayout.LayoutParams right=lp(h.dp(14),h.dp(8));right.leftMargin=h.dp(4);tile.addView(other,right);
        row.addView(tile,lp(h.dp(52),h.dp(31)));
        LinearLayout labels=col(h);labels.setPadding(h.dp(12),0,h.dp(4),0);
        TextView title=label(h,"Градиент окон",15,PAPER);title.setTypeface(h.fonts.menu(MEDIUM));
        labels.addView(title);
        labels.addView(label(h,theme.showLinked(h.prefs)?"Как у значков":theme.source==null?"Классика":"Свой",12,SOFT));
        row.addView(labels,weight());more(h,row,false);
        row.setOnClickListener(v->h.wallpapers.editColors(true));
        return row;
    }

    final Home h;
    private final boolean windows;
    private final int iconStyle;
    private boolean linked;
    private RoseSheet sheet;
    private LinearLayout rail;
    private TextView sync,own,hint,resample;
    private WindowTheme previewTheme;
    final Bitmap crop;
    final int[] colors;
    final float[] points;
    int angle;
    boolean contrast;
    private final int width,height;
    private final boolean compact;
    private final ImageView[] examples=new ImageView[SYMBOLS.length];
    private final IconGradient.Artwork[] drawings=new IconGradient.Artwork[SYMBOLS.length];
    private final TextView[] buttons=new TextView[4];
    private final View[] ramps=new View[2];
    private TextView direction;
    Sampler sampler;
    IconGradient draft;

    GradientEditor(Home home,Bitmap source){this(home,source,false);}
    GradientEditor(Home home,Bitmap source,boolean windows){
        h=home;this.windows=windows;iconStyle=windows?h.icons.linkedStyle():h.icons.style();
        linked=windows&&h.windows.showLinked(h.prefs);
        compact=h.root.getHeight()-h.topInset-h.bottomInset<h.dp(620);
        float aspect=h.wall.getWidth()>0&&h.wall.getHeight()>0?
            (float)h.wall.getWidth()/h.wall.getHeight():.46f;
        int maxWidth=Math.max(h.dp(80),Math.round((Math.min(h.root.getWidth(),h.dp(492))-h.dp(58))*.49f));
        height=Math.min(h.dp(compact?200:288),Math.round(maxWidth/aspect));
        width=Math.max(1,Math.round(height*aspect));
        // Match ImageView.CENTER_CROP, including landscape imports. Read a small
        // software bitmap rather than re-opening the photo whenever a point moves.
        int ch=720,cw=Math.max(1,Math.round(ch*aspect));
        crop=Bitmap.createBitmap(cw,ch,Bitmap.Config.ARGB_8888);
        float scale=Math.max((float)cw/source.getWidth(),(float)ch/source.getHeight());
        float w=source.getWidth()*scale,ht=source.getHeight()*scale;
        new Canvas(crop).drawBitmap(source,null,new RectF((cw-w)/2,(ch-ht)/2,(cw+w)/2,(ch+ht)/2),
            new Paint(Paint.FILTER_BITMAP_FLAG));
        IconGradient current=windows?WindowTheme.savedCustom(h.prefs):null;
        if(current==null)current=h.icons.palette(iconStyle);
        colors=current==null?new int[4]:current.colors();
        points=current==null?IconGradient.START.clone():current.positions();
        angle=current==null?1:current.angle;
        contrast=current==null||current.contrast;
        if(current==null)fromWallpaper();
        if(!windows)for(int i=0;i<drawings.length;i++){
            Catalog.Entry e=Catalog.key(SYMBOLS[i]);
            int res=iconStyle==1?e.pink:e.drawable;
            drawings[i]=new IconGradient.Artwork(h.getResources().getDrawable(res,null),Math.min(144,h.dp(51)),iconStyle==1);
        }
    }
    private int sample(float x,float y){
        int ix=Math.round(x*(crop.getWidth()-1)),iy=Math.round(y*(crop.getHeight()-1));
        int r=0,g=0,b=0,n=0;
        for(int j=Math.max(0,iy-2);j<=Math.min(crop.getHeight()-1,iy+2);j++)
            for(int i=Math.max(0,ix-2);i<=Math.min(crop.getWidth()-1,ix+2);i++){
                int c=crop.getPixel(i,j);r+=Color.red(c);g+=Color.green(c);b+=Color.blue(c);n++;
            }
        return Color.rgb(r/n,g/n,b/n);
    }
    private void fromWallpaper(){
        // Separate the four regions to start with usable touch targets.
        for(int i=0;i<4;i++){
            // Pink symbols are dark on light tiles. Keep the point numbers tied to
            // their roles while sampling the opposite pair of wallpaper regions.
            int target=!windows&&iconStyle==1?(i+2)%4:i;
            float best=Float.NEGATIVE_INFINITY;
            for(int col=0;col<6;col++)for(int row=0;row<7;row++){
                float x=((i&1)==0?.13f:.58f)+col*.058f;
                float y=(i<2?.30f:.61f)+row*.037f;
                int c=sample(x,y),v=IconGradient.luma(c);
                int chroma=Math.max(Color.red(c),Math.max(Color.green(c),Color.blue(c)))-
                    Math.min(Color.red(c),Math.min(Color.green(c),Color.blue(c)));
                float score=(i==0?v:i==1?v*.65f+chroma:i==2?-v:chroma-Math.abs(v-74))
                    -30f*(Math.abs(x-IconGradient.START[i*2])+Math.abs(y-IconGradient.START[i*2+1]));
                if(score>best){
                    best=score;points[target*2]=x;points[target*2+1]=y;colors[target]=c;
                }
            }
        }
    }
    void open(){
        sheet=new RoseSheet.Builder(h).setTitle(windows?"Градиент окон":"Градиент значков").back(h::options)
            .body(dialog->content())
            .setNegativeButton("Сбросить",(d,k)->commit(true))
            .setPositiveButton("Применить",(d,k)->commit(false)).create();
        refresh();
        h.present(sheet);
    }
    private void commit(boolean reset){
        if(windows){
            int mode=reset?WindowTheme.CLASSIC:linked?WindowTheme.LINKED:WindowTheme.CUSTOM;
            WindowTheme.apply(h,mode,draft);
        }else h.icons.applyGradient(iconStyle,reset?null:draft);
        h.options();
    }
    private void modes(LinearLayout body){
        rail=row(h);tabs(h,rail);
        sync=h.text("Как у значков",14,PAPER);own=h.text("Свой",14,PAPER);
        for(TextView tab:new TextView[]{sync,own}){
            tab.setMaxLines(2);tab.setMinHeight(h.dp(42));tab.setPadding(h.dp(4),0,h.dp(4),0);
            rail.addView(tab,weight());
            tab.setOnClickListener(v->{
                if(linked==(v==sync))return;
                linked=v==sync;
                open();
            });
        }
        body.addView(rail,lp(MATCH,WRAP));
    }
    private LinearLayout content(){
        LinearLayout body=col(h);
        if(windows)modes(body);
        if(!windows||linked)body.addView(iconStrip(),lp(MATCH,WRAP));
        if(linked){
            String message=h.icons.palette(iconStyle)==null?
                "Пока используется классика. Когда ты задашь градиент значков, окна получат те же цвета и направление.":
                "Фон окна повторяет фон значков, а кнопки и вкладки — цвета рисунка. Изменения градиента значков применяются к окнам автоматически.";
            hint=label(h,message,14,SOFT);hint.setMaxLines(Integer.MAX_VALUE);
            hint.setPadding(h.dp(5),h.dp(10),h.dp(5),h.dp(6));
            body.addView(hint,lp(MATCH,WRAP));return body;
        }
        String instructions=compact?"Перетаскивай точки или нажми на цвет.":
            "Перетаскивай точки на обоях или нажми на цвет справа, чтобы выбрать оттенок.";
        if(!windows&&iconStyle==1&&!compact)instructions="Стиль «Розовые». Перетаскивай точки на обоях или нажми на цвет справа.";
        hint=label(h,instructions,compact?12:13,SOFT);
        hint.setPadding(h.dp(3),h.dp(compact?3:10),h.dp(3),h.dp(compact?3:12));
        hint.setMaxLines(Integer.MAX_VALUE);body.addView(hint,lp(MATCH,WRAP));
        body.addView(picker(),lp(MATCH,WRAP));
        if(!windows){
            Switch protect=HomeSettings.switchView(h,"Автоконтраст",contrast,true);
            protect.setOnCheckedChangeListener((v,enabled)->{contrast=enabled;refresh();});
            body.addView(protect,lp(MATCH,WRAP));
        }
        return body;
    }
    private LinearLayout iconStrip(){
        LinearLayout preview=row(h);preview.setGravity(Gravity.CENTER);
        if(!windows)preview.setBackground(surface(h,18,0x42ae4977,0x26180616,LINE));
        int inset=h.dp(compact?3:9);preview.setPadding(h.dp(4),windows?h.dp(20):inset,h.dp(4),inset);
        for(int i=0;i<drawings.length;i++){
            ImageView example=examples[i]=new ImageView(h);
            if(windows)example.setImageDrawable(h.icons.themed(Catalog.key(SYMBOLS[i]),null,true,iconStyle));
            else example.setImageBitmap(drawings[i].bitmap);
            example.setScaleType(ImageView.ScaleType.FIT_CENTER);
            example.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            preview.addView(example,new LinearLayout.LayoutParams(0,h.dp(compact?36:45),1));
        }
        return preview;
    }
    private LinearLayout picker(){
        LinearLayout editor=row(h);
        sampler=new Sampler();
        editor.addView(sampler,lp(width,height));
        LinearLayout controls=col(h);
        int gap=h.dp(15);controls.setPadding(gap,0,0,0);
        controls.setMinimumHeight(height);
        for(int i=0;i<2;i++){
            TextView label=label(h,i==0?(windows?"Кнопки":"Рисунок"):"Фон",14,PAPER);
            label.setTypeface(h.fonts.menu(MEDIUM));controls.addView(label,lp(MATCH,WRAP));
            FrameLayout ramp=new FrameLayout(h);
            View line=ramps[i]=new View(h);
            FrameLayout.LayoutParams bar=new FrameLayout.LayoutParams(MATCH,h.dp(15),Gravity.CENTER);
            bar.leftMargin=bar.rightMargin=h.dp(23);ramp.addView(line,bar);
            for(int j=0;j<2;j++){
                final int index=i*2+j;
                TextView swatch=buttons[index]=h.text(String.valueOf(index+1),13,PAPER);
                swatch.setTypeface(h.fonts.menu(MEDIUM));
                swatch.setOnClickListener(v->chooseColor(index));
                ramp.addView(swatch,new FrameLayout.LayoutParams(h.dp(48),h.dp(48),
                    Gravity.CENTER_VERTICAL|(j==0?Gravity.START:Gravity.END)));
            }
            controls.addView(ramp,lp(MATCH,h.dp(compact?43:48)));controls.addView(new Space(h),new LinearLayout.LayoutParams(MATCH,0,1));
        }
        // The arrow and angle already identify the rotation control on short screens.
        if(!compact||windows){
            TextView title=label(h,"Направление",14,PAPER);title.setTypeface(h.fonts.menu(MEDIUM));
            controls.addView(title,lp(MATCH,WRAP));
        }
        direction=h.text("",17,BUD);direction.setTypeface(h.fonts.menu(MEDIUM));
        direction.setBackground(ripple(h,surface(h,14,0x29ff98c3,0x11ec92ca,LINE),14));
        direction.setOnClickListener(v->{angle=(angle+1)%8;refresh();});
        LinearLayout.LayoutParams p=lp(MATCH,h.dp(compact?40:44));p.topMargin=h.dp(compact?2:5);
        controls.addView(direction,p);
        resample=h.text("С обоев",14,BUD);
        resample.setContentDescription("Заново подобрать цвета обоев");resample.setTypeface(h.fonts.menu(MEDIUM));
        resample.setCompoundDrawablesRelative(glyph(h,R.drawable.ui_undo,16,BUD),null,null,null);
        resample.setCompoundDrawablePadding(h.dp(6));resample.setPadding(h.dp(5),0,h.dp(5),0);
        resample.setBackground(tap(h,14));
        resample.setOnClickListener(v->{fromWallpaper();refresh();});
        LinearLayout.LayoutParams rp=lp(WRAP,h.dp(compact?40:44));rp.gravity=Gravity.CENTER_HORIZONTAL;
        controls.addView(resample,rp);editor.addView(controls,weight());
        return editor;
    }
    private void refresh(){
        draft=new IconGradient(colors,points,angle,!windows&&contrast);
        if(windows){
            previewTheme=new WindowTheme(linked?WindowTheme.LINKED:WindowTheme.CUSTOM,linked?h.icons.palette(iconStyle):draft);
            sheet.preview(previewTheme);
            rail.setBackground(previewTheme.card(h,24,0xff1e0719,0xff220b1e,0x43f48cb8));
            tab(h,sync,linked,previewTheme);tab(h,own,!linked,previewTheme);
            hint.setTextColor(previewTheme.soft);
            if(linked)return;
            direction.setTextColor(previewTheme.accent);
            direction.setBackground(ripple(h,previewTheme.card(h,14,0x29ff98c3,0x11ec92ca,LINE),14));
            resample.setTextColor(previewTheme.accent);
            resample.getCompoundDrawablesRelative()[0].setTint(previewTheme.accent);
        }else for(int i=0;i<drawings.length;i++){
            drawings[i].render(draft);examples[i].invalidate();
        }
        for(int i=0;i<2;i++){
            GradientDrawable bar=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{colors[2*i],colors[2*i+1]});
            bar.setStroke(1,LINE);ramps[i].setBackground(bar);
        }
        for(int i=0;i<4;i++){
            GradientDrawable dot=h.rounded(colors[i],20);dot.setStroke(h.dp(1.5f),PAPER);
            buttons[i].setBackground(new android.graphics.drawable.InsetDrawable(dot,h.dp(7)));
            buttons[i].setTextColor(foreground(colors[i]));
            buttons[i].setContentDescription("Цвет "+(i+1)+", "+(i<2?(windows?"кнопки":"рисунок"):"фон")+", "+hex(colors[i]));
        }
        direction.setText(ARROWS[angle]+"   "+(angle*45)+"°");
        direction.setContentDescription("Повернуть градиент. Сейчас "+angle*45+"°");
        sampler.invalidate();
    }
    static int foreground(int c){return IconGradient.luma(c)>145?0xff230e1b:Color.WHITE;}
    static String hex(int c){return String.format(java.util.Locale.ROOT,"#%06X",c&0xffffff);}
    final class Sampler extends View {
        final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint filter=new Paint(Paint.FILTER_BITMAP_FLAG);
        final Path clip=new Path();
        final RectF rect=new RectF();
        int moving=-1,last=-1;
        float savedX,savedY;
        int savedColor;
        Sampler(){
            super(h);setContentDescription("Обои. Перемещай точки для выбора цвета.");
            ink.setTextSize(h.dp(11));ink.setTextAlign(Paint.Align.CENTER);ink.setTypeface(h.fonts.menu(MEDIUM));
        }
        @Override protected void onSizeChanged(int w,int ht,int ow,int oh){
            rect.set(0,0,w,ht);clip.reset();clip.addRoundRect(rect,h.dp(17),h.dp(17),Path.Direction.CW);
        }
        private float handle(float position,int span){
            float pad=h.dp(12);return Math.max(pad,Math.min(span-pad,position*span));
        }
        private void dot(Canvas c,int index){
            float x=handle(points[index*2],getWidth()),y=handle(points[index*2+1],getHeight());
            float r=h.dp(moving==index?14:11);
            ink.setColor(0x770c0410);c.drawCircle(x,y+1,r+h.dp(3),ink);
            ink.setColor(Color.WHITE);c.drawCircle(x,y,r+h.dp(1.6f),ink);
            ink.setColor(colors[index]);c.drawCircle(x,y,r,ink);
            ink.setColor(foreground(colors[index]));
            c.drawText(String.valueOf(index+1),x,y-(ink.ascent()+ink.descent())/2,ink);
        }
        @Override protected void onDraw(Canvas c){
            c.save();c.clipPath(clip);c.drawBitmap(crop,null,rect,filter);c.restore();
            ink.setStyle(Paint.Style.STROKE);ink.setColor(LINE);ink.setStrokeWidth(h.dp(1));
            c.drawPath(clip,ink);ink.setStyle(Paint.Style.FILL);
            for(int i=0;i<4;i++)if(i!=moving)dot(c,i);
            if(moving!=-1)dot(c,moving);
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            int action=e.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){
                float distance=h.dp(25);moving=-1;
                for(int j=1;j<=4;j++){
                    int i=(last+j)%4;
                    float d=(float)Math.hypot(e.getX()-handle(points[2*i],getWidth()),e.getY()-handle(points[2*i+1],getHeight()));
                    if(d<distance){moving=i;distance=d;}
                }
                if(moving<0)return false;
                savedX=points[2*moving];savedY=points[2*moving+1];savedColor=colors[moving];
                getParent().requestDisallowInterceptTouchEvent(true);invalidate();return true;
            }
            if(moving<0)return false;
            int i=2*moving;
            if(action==MotionEvent.ACTION_CANCEL){
                points[i]=savedX;points[i+1]=savedY;colors[moving]=savedColor;
            }else if(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP){
                points[i]=Math.max(0f,Math.min(1f,e.getX()/getWidth()));
                points[i+1]=Math.max(0f,Math.min(1f,e.getY()/getHeight()));
                colors[moving]=sample(points[i],points[i+1]);
            }else return true;
            if(action!=MotionEvent.ACTION_MOVE){
                last=moving;moving=-1;getParent().requestDisallowInterceptTouchEvent(false);
                if(action==MotionEvent.ACTION_UP)performClick();
            }
            refresh();return true;
        }
        @Override public boolean performClick(){super.performClick();return true;}
    }
    private void chooseColor(int index){
        new ShadePicker(h,colors[index],color->{colors[index]=color;open();},this::open).show(index,windows?previewTheme:h.windows);
    }
}
