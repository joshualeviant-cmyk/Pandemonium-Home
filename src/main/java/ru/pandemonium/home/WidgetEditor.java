package ru.pandemonium.home;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import static ru.pandemonium.home.Home.*;

/** Actual home geometry under a modal editor. A proposed extra page is virtual until Save. */
final class WidgetEditor extends FrameLayout {
    final Widgets owner;
    final Home h;
    final Widget old;
    final int original;
    final int[] limit;
    Widget draft;
    final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    final LinearLayout bar;
    final TextView smaller,narrower,wider,taller,prev,next,number,width,height,save;
    boolean valid,dragging;
    int grabX,grabY;

    static FrameLayout.LayoutParams slot(Home h,int page,int index){
        int view=page==0?(index<8?25+index:index-8):(index<12?13+index:33+index-12);
        return (FrameLayout.LayoutParams)h.cells[view].getLayoutParams();
    }
    static Rect cell(Home h,int page,int i){
        FrameLayout.LayoutParams v=slot(h,page,i);
        int pair=page==0&&i>=8?8:0;
        int step=slot(h,page,pair+4).topMargin-slot(h,page,pair).topMargin;
        int grow=Math.max(0,(step-v.height)/2-h.dp(5));
        return new Rect(v.leftMargin+h.dp(3),v.topMargin-grow,
                v.leftMargin+v.width-h.dp(3),v.topMargin+v.height+grow);
    }
    static Rect bounds(Home home,Widget w){
        Rect a=cell(home,w.page,w.pos);
        a.union(cell(home,w.page,w.pos+(w.h-1)*4+w.w-1));
        // The two open rows on the first page are much taller than a normal phone cell.
        // Leave the central part of the wallpaper clear for compact local widgets.
        if(!w.external()&&w.h==1){
            int cap=home.dp(w.type.equals(Widget.SEARCH)?58:92);
            int spare=Math.max(0,a.height()-cap);
            int inset=w.page==0&&w.pos<8?(w.pos<4?0:spare):spare/2;
            a.top+=inset;a.bottom-=spare-inset;
        }
        return a;
    }
    WidgetEditor(Widgets manager,Widget from,Widget seed,int page,int desired,int[] limits){
        super(manager.h);owner=manager;h=owner.h;old=from;limit=limits;
        original=h.screen;draft=seed;
        setWillNotDraw(false);setClickable(true);
        bar=new LinearLayout(h);bar.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg=h.windows.source==null?h.rounded(0xfa250d20,21):h.windows.background();
        bg.setCornerRadius(h.dp(21));
        bg.setStroke(h.dp(1),WindowTheme.alpha(h.windows.accent,136));bar.setBackground(bg);
        bar.setPadding(h.dp(5),h.dp(4),h.dp(5),h.dp(4));
        addView(bar);
        LinearLayout sizes=row(),pages=row();
        narrower=button(sizes,"−","Уменьшить ширину",1,()->resize(-1,0));
        width=label(sizes,"",1.56f);
        wider=button(sizes,"+","Увеличить ширину",1,()->resize(1,0));
        label(sizes,"×",.54f).setTextColor(0xffb47799);
        smaller=button(sizes,"−","Уменьшить высоту",1,()->resize(0,-1));
        height=label(sizes,"",1.56f);
        taller=button(sizes,"+","Увеличить высоту",1,()->resize(0,1));
        button(pages,"Отмена","Отменить",2,()->close(false));
        prev=button(pages,"‹","Предыдущий экран",1,()->switchPage(-1));
        number=label(pages,"",1.7f);
        next=button(pages,"›","Следующий экран",1,()->switchPage(1));
        save=button(pages,"Готово","Сохранить виджет",2,()->close(true));
        save.setBackground(h.windows.button(h,18));save.setTextColor(h.windows.dark);
        int count=h.board.desktops.size();
        choose(page,Math.max(0,desired));
        for(int i=1;!valid&&i<count;i++)choose((page+i)%count,0);
        if(!valid)choose(count,0);
    }
    LinearLayout row(){
        LinearLayout line=new LinearLayout(h);
        line.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(line,new LinearLayout.LayoutParams(MATCH,0,1));
        return line;
    }
    TextView label(LinearLayout line,String label,float weight){
        TextView v=h.text(label,14,LIGHT);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,MATCH,weight);
        p.setMargins(h.dp(1),h.dp(1),h.dp(1),h.dp(1));
        line.addView(v,p);return v;
    }
    TextView button(LinearLayout line,String text,String title,float weight,Runnable run){
        TextView v=label(line,text,weight);
        v.setTextSize(text.length()==1?22:14);v.setTextColor(h.windows.accent);
        v.setContentDescription(title);v.setOnClickListener(x->run.run());
        v.setBackground(Rose.surface(h,18,0x664a1b37,0x664a1b37,0));return v;
    }
    void enable(TextView b,boolean on){b.setEnabled(on);b.setAlpha(on?1:.32f);}
    void arrange(){
        FrameLayout.LayoutParams dots=(FrameLayout.LayoutParams)h.deskDots.getLayoutParams();
        int bottom=h.root.getHeight()-h.bottomInset-h.dp(5);
        int barHeight=Math.min(h.dp(110),Math.max(h.dp(72),bottom-dots.topMargin));
        Home.put(bar,h.root.getWidth()/2,bottom-barHeight/2,
                Math.min(h.root.getWidth()-h.dp(14),h.dp(445)),barHeight);
        invalidate();
    }
    void show(){
        int n=h.board.desktops.size();
        h.showDesk(Math.min(n-1,draft.page));
        h.swipe.desk.setVisibility(draft.page==n?INVISIBLE:VISIBLE);
        h.deskDots.setVisibility(INVISIBLE);h.handle.setVisibility(INVISIBLE);
        for(int k=8;k<=12;k++)h.cells[k].setVisibility(INVISIBLE);
        arrange();refresh();
    }
    void refresh(){
        int n=h.board.desktops.size();
        width.setText("↔  "+draft.w);height.setText("↕  "+draft.h);
        number.setText(draft.page==n?"Новый":(draft.page+1)+" / "+n);
        next.setText(draft.page==n-1?"+":"›");
        next.setContentDescription(draft.page==n-1?"Новый экран":"Следующий экран");
        enable(prev,draft.page>0);enable(next,draft.page<n);
        enable(smaller,draft.h>limit[2]);enable(taller,draft.h<limit[3]);
        enable(narrower,draft.w>limit[0]);enable(wider,draft.w<limit[1]);enable(save,valid);
        invalidate();
    }
    void choose(int page,int desired){
        valid=false;int best=Integer.MAX_VALUE;
        draft=draft.at(page,0,draft.w,draft.h);
        for(int i=0;i<Widget.rows(page)*4;i++){
            int score=Math.abs(desired/4-i/4)*4+Math.abs(desired%4-i%4);
            Widget test=draft.at(page,i,draft.w,draft.h);
            if(score<best&&h.board.room(test,old)){best=score;valid=true;draft=test;}
        }
    }
    void resize(int dx,int dy){
        Widget before=draft;
        int w=draft.w+dx,ht=draft.h+dy;
        if(w<limit[0]||w>limit[1]||ht<limit[2]||ht>limit[3])return;
        draft=draft.at(draft.page,draft.pos,w,ht);
        choose(draft.page,draft.pos);
        if(!valid&&h.board.room(before,old)){
            draft=before;valid=true;
            h.notice("Мало места. Можно выбрать другой экран стрелкой внизу.");
        }
        refresh();
    }
    void switchPage(int change){
        int p=draft.page+change;if(p<0||p>h.board.desktops.size())return;
        choose(p,draft.pos);show();
    }
    void close(boolean commit){
        if(owner.editor!=this||commit&&!valid)return;
        owner.editor=null;
        h.root.removeView(this);h.swipe.desk.setVisibility(VISIBLE);
        h.showDesk(original);
        if(commit)owner.place(old,draft);
        h.index.editorClosed();
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        c.drawColor(0x42110713);
        ink.setStyle(Paint.Style.FILL);
        for(int i=0;i<4*Widget.rows(draft.page);i++){
            if(!h.board.room(draft.at(draft.page,i,1,1),old))continue;
            Rect r=cell(h,draft.page,i);
            ink.setColor(0x584b1b38);ink.setStyle(Paint.Style.FILL);
            float corner=h.dp(13);
            c.drawRoundRect(new RectF(r),corner,corner,ink);
            ink.setStyle(Paint.Style.STROKE);ink.setColor(0xa6ffb4d7);ink.setStrokeWidth(h.dp(1));
            c.drawRoundRect(new RectF(r),corner,corner,ink);
            c.drawCircle(r.centerX(),r.centerY(),h.dp(2),ink);
        }
        ink.setStyle(Paint.Style.FILL);ink.setTextAlign(Paint.Align.CENTER);
        if(!valid){
            float y=getHeight()*.46f;
            ink.setColor(0xf12a0d21);c.drawRoundRect(h.dp(8),y-h.dp(24),getWidth()-h.dp(8),y+h.dp(22),h.dp(14),h.dp(14),ink);
            ink.setColor(LIGHT);ink.setTextSize(h.dp(14));
            c.drawText("Не помещается. Смени размер или экран",getWidth()/2f,y+h.dp(5),ink);return;
        }
        Rect r=bounds(h,draft);
        float radius=h.dp(16);
        ink.setColor(0xf26c1a47);c.drawRoundRect(new RectF(r),radius,radius,ink);
        ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(h.dp(2));
        ink.setColor(0xffffafcf);c.drawRoundRect(new RectF(r),radius,radius,ink);
        ink.setStyle(Paint.Style.FILL);ink.setColor(LIGHT);
        ink.setTextSize(h.dp(16));String tag=draft.w+" × "+draft.h;
        String t=draft.label+"  ·  "+tag;
        boolean hint=r.width()>h.dp(135)&&r.height()>=h.dp(51);
        c.drawText(ink.measureText(t)<r.width()-h.dp(12)?t:tag,r.centerX(),r.centerY()+h.dp(hint?-2:5),ink);
        if(hint){
            ink.setTextSize(h.dp(12));ink.setColor(0xffffc5dc);
            c.drawText("Перетащи рамку",r.centerX(),r.centerY()+h.dp(15),ink);
        }
    }
    int near(float x,float y){
        float best=Float.MAX_VALUE;int hit=-1;
        for(int i=0;i<4*Widget.rows(draft.page);i++){
            Rect r=cell(h,draft.page,i);
            float dx=x-r.centerX(),dy=y-r.centerY(),v=dx*dx+dy*dy;
            if(v<best&&Math.abs(dx)<r.width()/2+h.dp(9)&&Math.abs(dy)<r.height()/2+h.dp(13)){
                best=v;hit=i;
            }
        }
        return hit;
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        int a=e.getActionMasked();
        if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL){dragging=false;return true;}
        if(!valid)return true;
        int i=near(e.getX(),e.getY());
        if(a==MotionEvent.ACTION_DOWN){
            dragging=i>=0;
            grabX=draft.covers(draft.page,i)&&i>=0?i%4-draft.pos%4:0;
            grabY=draft.covers(draft.page,i)&&i>=0?i/4-draft.pos/4:0;
        }
        if(!dragging||i<0)return true;
        int col=Math.max(0,Math.min(4-draft.w,i%4-grabX));
        int row=Math.max(0,Math.min(Widget.rows(draft.page)-draft.h,i/4-grabY));
        Widget w=draft.at(draft.page,4*row+col,draft.w,draft.h);
        if(w.pos!=draft.pos&&h.board.room(w,old)){draft=w;invalidate();}
        return true;
    }
}
