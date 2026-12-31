package ru.pandemonium.home;

import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.IdentityHashMap;

/** One gesture owns the icon from the initial hold until drop, even across surfaces. */
final class Move {
    final Home h;
    final TextView hint;
    final ImageView ghost;
    int armed=-1,selected=-1,hover=-1;
    boolean dragging;
    private int edge,origin=-1,originPage,originScreen;
    private final int rim,turnBand,padX,padY,lift;
    private final IdentityHashMap<View,GradientDrawable> outlines=new IdentityHashMap<>();
    private final IdentityHashMap<View,GradientDrawable> targets=new IdentityHashMap<>();
    float x,y;
    final int[] loc=new int[2];
    Move(Home home){
        h=home;
        rim=h.dp(13);turnBand=h.dp(29);padX=h.dp(8);padY=h.dp(10);lift=h.dp(19);
        hint=h.text("",13,Home.LIGHT);
        hint.setBackground(h.rounded(0xf348102e,22));
        hint.setPadding(h.dp(8),0,h.dp(8),0);
        hint.setAutoSizeTextTypeUniformWithConfiguration(9,13,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        hint.setVisibility(View.GONE);
        hint.setOnClickListener(v->cancel());
        h.root.addView(hint);
        ghost=new ImageView(h);
        ghost.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ghost.setElevation(h.dp(14));ghost.setAlpha(.96f);
        ghost.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        ghost.setVisibility(View.INVISIBLE);
        int s=h.dp(60);
        h.root.addView(ghost,new FrameLayout.LayoutParams(s,s));
    }
    void arm(int id,View v){
        h.tracking=false;armed=id;v.setAlpha(.63f);
        String msg=h.group<0?"Потяни, чтобы переместить · Отпусти для меню":"За край сетки — на экран · Отпусти для меню";
        hint.setText(msg);hint.setVisibility(View.VISIBLE);
    }
    private Drawable copyIcon(int id){
        // Reuse the already loaded image without sharing ImageView drawable callbacks.
        for(LinearLayout cell:h.group<0?h.cells:h.tiles){
            if(cell.getVisibility()!=View.VISIBLE||!(cell.getTag() instanceof Integer)||(Integer)cell.getTag()!=id)continue;
            Drawable d=((ImageView)cell.getChildAt(0)).getDrawable();
            if(d!=null&&d.getConstantState()!=null)return d.getConstantState().newDrawable(h.getResources());
        }
        return h.iconAt(id);
    }
    void begin(int id,boolean touch){
        armed=-1;selected=id;dragging=touch;hover=-1;
        origin=touch?h.group:-1;originPage=h.leaf;originScreen=h.screen;
        if(touch){
            ghost.setImageDrawable(copyIcon(id));ghost.setVisibility(View.VISIBLE);
            h.motion.lift(ghost);
        }
        paint();
    }
    boolean pulled(){return origin>=0&&h.group<0;}
    void cancel(){
        if(selected<0&&armed<0&&!dragging&&edge==0)return;
        int original=origin;
        reset();
        if(original>=0&&h.board.groups.containsKey(original)&&(h.group!=original||h.leaf!=originPage)){
            h.screen=originScreen;h.openFolder(original,originPage);
        }
    }
    private void reset(){
        h.root.removeCallbacks(turn);edge=0;
        selected=-1;armed=-1;hover=-1;dragging=false;origin=-1;
        ghost.animate().cancel();ghost.setScaleX(1);ghost.setScaleY(1);
        ghost.setImageDrawable(null);ghost.setVisibility(View.INVISIBLE);
        hint.setVisibility(View.GONE);
        for(LinearLayout v:h.cells)clear(v);
        for(LinearLayout v:h.tiles)clear(v);
        h.swipe.afterDrag();
    }
    static void clear(View v){v.setAlpha(1f);if(v.getBackground()!=null)v.setBackground(null);}
    private GradientDrawable highlight(View v,boolean hot){
        IdentityHashMap<View,GradientDrawable> cache=hot?targets:outlines;
        GradientDrawable bg=cache.get(v);
        if(bg!=null)return bg;
        bg=h.rounded(hot?0x9ac52872:0x52320a23,15);
        if(hot)bg.setStroke(h.dp(2),0xffffcbe5);
        else bg.setStroke(h.dp(1),0xbcffacd4,h.dp(4),h.dp(3));
        cache.put(v,bg);return bg;
    }
    private String guidance(){
        if(!dragging)return "Выбери место    ·    Отмена";
        if(h.group>=0)return "За край сетки — на рабочий стол";
        if(hover>=0&&h.folder(hover)&&!h.folder(selected))
            return h.board.folder(hover)==origin?"Отпусти, чтобы вернуть в папку":"В папку «"+h.caption(hover)+"»";
        if(pulled())return hover<0?"Найду место на другой странице":"Отпусти в подсвеченной ячейке";
        if(hover>=0&&!h.empty(hover)&&hover!=selected)
            return h.folder(selected)?"Поменять местами":"Поменять местами или создать папку";
        return "Для смены экрана задержи у края";
    }
    void paint(){
        if(selected<0){if(armed<0)hint.setVisibility(View.GONE);return;}
        hint.setVisibility(View.VISIBLE);
        String msg=guidance();
        if(!TextUtils.equals(hint.getText(),msg))hint.setText(msg);
        for(LinearLayout v:h.group<0?h.cells:h.tiles){
            if(v.getVisibility()!=View.VISIBLE||!(v.getTag() instanceof Integer))continue;
            int k=(Integer)v.getTag();
            boolean hot=k==hover,blank=h.empty(k);
            float alpha=k==selected?.35f:1f;
            if(v.getAlpha()!=alpha)v.setAlpha(alpha);
            Drawable bg=(hot||blank||k==selected)?highlight(v,hot):null;
            if(v.getBackground()!=bg)v.setBackground(bg);
        }
    }
    // Read the target layout, not last frame's bounds. A fast MOVE and UP can
    // arrive together before Android has measured the newly exposed desktop.
    private boolean outside(){
        FrameLayout.LayoutParams first=(FrameLayout.LayoutParams)h.tiles[0].getLayoutParams();
        FrameLayout.LayoutParams last=(FrameLayout.LayoutParams)h.tiles[11].getLayoutParams();
        float margin=Math.min(x,h.root.getWidth()-x);
        return y<first.topMargin-padY||y>last.topMargin+last.height+padY||
            margin<=Math.min(rim,h.root.getWidth()*.055f);
    }
    int hit(){
        int target=-1;float best=Float.MAX_VALUE;
        for(LinearLayout v:h.group<0?h.cells:h.tiles){
            if(v.getVisibility()!=View.VISIBLE||!(v.getTag() instanceof Integer))continue;
            FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)v.getLayoutParams();
            float dx=x-p.leftMargin-p.width*.5f,dy=y-p.topMargin-p.height*.5f;
            float d=dx*dx+dy*dy;
            if(d<best&&Math.abs(dx)<p.width*.5f+padX&&Math.abs(dy)<p.height*.5f+padY){
                best=d;target=(Integer)v.getTag();
            }
        }
        // Never exchange an unrelated desktop app with the contents of a folder.
        // On the background or an occupied cell, show the actual free destination.
        if(pulled()&&(target<0||(!h.empty(target)&&!h.folder(target))))return h.board.vacant(h.screen);
        return target;
    }
    private void stopTurning(){
        if(edge!=0)h.root.removeCallbacks(turn);
        edge=0;
    }
    private final Runnable turn=new Runnable(){public void run(){
        if(!dragging||edge==0)return;
        int direction=edge;
        if(!h.swipe.valid(h.swipe.page()+direction))return;
        hover=-1;
        if(h.group>=0)h.openFolder(h.group,h.leaf+direction);
        else h.showDesk(h.screen+direction);
        hover=hit();paint();
        h.root.postDelayed(this,850);
    }};
    void follow(MotionEvent e){
        h.root.getLocationInWindow(loc);
        x=e.getX()-loc[0];y=e.getY()-loc[1];
        ghost.setX(x-ghost.getLayoutParams().width*.5f);
        ghost.setY(y-ghost.getLayoutParams().height*.5f-lift);
        if(h.group>=0&&outside()){
            stopTurning();hover=-1;
            // Do not touch the model here. The finger still owns the original slot.
            h.closeFolder();
        }
        int next=x<turnBand?-1:x>h.root.getWidth()-turnBand?1:0;
        if(edge!=next){
            stopTurning();edge=next;
            if(edge!=0)h.root.postDelayed(turn,490);
        }
        int k=hit();
        if(k!=hover){hover=k;paint();}
    }
    void finish(){drop(hit());}
    void drop(int dst){
        int src=selected;
        boolean out=pulled();
        if(out&&dst>=0&&h.board.folder(dst)==origin){cancel();return;}
        boolean land=dragging&&dst>=0&&h.empty(dst);
        reset();
        if(src<0||dst==src)return;
        if(dst<0){
            if(out)h.takeOut(src);
            return;
        }
        h.moveTo(src,dst);
        if(land)h.motion.land(dst,x,y-lift);
    }
}
