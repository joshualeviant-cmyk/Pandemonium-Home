package ru.pandemonium.home;

import android.animation.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import static ru.pandemonium.home.Home.MATCH;

/**
 * Two pre-laid-out neighbours and a single translation for the live page. No bitmap
 * screenshots, per-item animations, or launcher queries on the gesture path.
 */
final class Swipe {
    final Home h;
    final FrameLayout desk, folder;
    // Keep folder and desktop layouts distinct. Opening a folder no longer tears
    // down a desktop full of views and builds it again on the next horizontal drag.
    private final Side[] desktops=new Side[2],folders=new Side[2];
    Side[] sides=desktops;
    private final View shade;
    private final GradientDrawable veil=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
        new int[]{0x12100512,0x40100512,0x88100512,0x64100512,0x00100512,0x00100512,0x00100512,0x00100512});
    private ValueAnimator settle;
    private Side neighbour;
    private int direction;
    private float offset,excursion;
    final int slop;
    private int lastWidth,lastHeight,lastTop,lastBottom;
    Swipe(Home home,FrameLayout desktop,FrameLayout sheet){
        h=home;desk=desktop;folder=sheet;
        slop=Math.max(h.dp(5),ViewConfiguration.get(h).getScaledTouchSlop());
        // Animate a separate layer. The static full-screen bitmap stays untouched.
        shade=new View(h);
        shade.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        shade.setBackground(veil);shade.setAlpha(0);
        h.root.addView(shade,h.root.indexOfChild(h.wall)+1,new FrameLayout.LayoutParams(MATCH,MATCH));
    }
    int page(){return h.group>=0?h.leaf:h.screen;}
    int count(){return h.group>=0?h.board.groups.get(h.group).pages():h.board.desktops.size();}
    boolean valid(int p){return p>=0&&p<count();}
    FrameLayout live(){return h.group>=0?folder:desk;}
    boolean settling(){return settle!=null;}
    boolean moving(){return direction!=0||settling();}
    void dim(float fraction){
        float alpha=Math.max(0f,Math.min(1f,fraction));
        if(shade.getAlpha()!=alpha)shade.setAlpha(alpha);
    }
    /** The preview views never receive taps, focus or accessibility actions. */
    final class Side extends FrameLayout {
        final LinearLayout[] views=new LinearLayout[24];
        TextView time,day;
        int target=-1,owner=-2;
        Side(){
            super(h);
            setVisibility(INVISIBLE);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
        }
        void mirror(TextView to,TextView from){
            to.setTypeface(from.getTypeface());
            to.setGravity(from.getGravity());to.setIncludeFontPadding(false);
            to.setTextColor(from.getCurrentTextColor());
            boolean fit=from.getAutoSizeTextType()!=TextView.AUTO_SIZE_TEXT_TYPE_NONE;
            Fonts.fit(to,fit,fit?from.getAutoSizeMaxTextSize():Math.round(from.getTextSize()));
            to.setShadowLayer(h.dp(4),0,1,0x990c0311);
            to.setLayoutParams(new FrameLayout.LayoutParams((FrameLayout.LayoutParams)from.getLayoutParams()));
        }
        void prepare(int index){
            if(index==target&&owner==h.group)return;
            boolean inside=h.group>=0;
            FrameLayout host=inside?h.sheet:h.surface;
            if(getParent()==null){
                host.addView(this,host.indexOfChild(live()),new FrameLayout.LayoutParams(MATCH,MATCH));
            }
            target=index;owner=h.group;
            boolean first=!inside&&index==0;
            if(first&&time==null){
                time=h.clock(R.font.sul_dial,"HH:mm",0xffffe1f2);day=h.clock(R.font.pandemonium,"EEE ✦ d MMMM",Home.PINK);
                time.setClickable(false);day.setClickable(false);
                addView(time);addView(day);
            }
            if(time!=null){
                time.setVisibility(first?VISIBLE:GONE);day.setVisibility(first?VISIBLE:GONE);
                if(first){mirror(time,h.dial);mirror(day,h.date);}
            }
            boolean labels=inside||(first?h.labels():h.secondLabels());
            int n=0;
            LinearLayout[] source=inside?h.tiles:h.cells;
            for(int i=0;i<source.length;i++){
                if(!inside&&i>=8&&i<=12)continue; // shared dock
                int id=inside?h.board.groups.get(owner).slots.get(index*12+i):h.slot(i,index);
                if(id<0||h.board.covered(id)||h.empty(id))continue;
                LinearLayout cell=views[n];
                if(cell==null){views[n]=cell=h.buildCell(inside,false);addView(cell);}
                n++;
                cell.setVisibility(VISIBLE);
                FrameLayout.LayoutParams want=(FrameLayout.LayoutParams)source[i].getLayoutParams();
                FrameLayout.LayoutParams have=(FrameLayout.LayoutParams)cell.getLayoutParams();
                if(have.width!=want.width||have.height!=want.height||have.leftMargin!=want.leftMargin||
                    have.topMargin!=want.topMargin||have.gravity!=want.gravity)
                    cell.setLayoutParams(new FrameLayout.LayoutParams(want));
                View name=cell.getChildAt(1);
                int labelHeight=source[i].getChildAt(1).getLayoutParams().height;
                if(name.getLayoutParams().height!=labelHeight){
                    name.getLayoutParams().height=labelHeight;name.requestLayout();
                }
                h.bindCell(cell,id,labels);

            }
            for(int k=n;k<views.length&&views[k]!=null;k++)views[k].setVisibility(GONE);
            if(!inside)h.widgets.mount(this,index);
            measure(MeasureSpec.makeMeasureSpec(h.root.getWidth(),MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(h.root.getHeight(),MeasureSpec.EXACTLY));
            layout(0,0,h.root.getWidth(),h.root.getHeight());
        }
    }
    Side side(int dir){
        int pos=dir>0?1:0;
        if(sides[pos]==null)sides[pos]=new Side();
        Side view=sides[pos];view.prepare(page()+dir);return view;
    }
    private boolean paused;
    final Runnable warm=this::preload;
    private void preload(){
        if(paused||h.isFinishing()||h.isDestroyed()||h.root.getWidth()==0||h.bound==null)return;
        if(moving()||h.motion.switching()||h.moves.dragging)return;
        // Spread preparation over separate vsync callbacks, never catch up in a drag.
        if(needsSide(1))side(1);
        else if(needsSide(-1))side(-1);
        if(needsSide(1)||needsSide(-1))h.root.postOnAnimation(warm);
    };
    void placed(){
        int width=h.root.getWidth(),height=h.root.getHeight();
        if(width!=lastWidth||height!=lastHeight||lastTop!=h.topInset||lastBottom!=h.bottomInset){
            lastWidth=width;lastHeight=height;lastTop=h.topInset;lastBottom=h.bottomInset;
            invalidatePages();reset();
        }
        if(!paused)schedule();
    }
    boolean needsSide(int dir){
        int page=page()+dir;
        if(!valid(page))return false;
        Side s=sides[dir>0?1:0];
        return s==null||s.target!=page||s.owner!=h.group;
    }
    void schedule(){
        paused=false;
        h.root.removeCallbacks(warm);
        if(h.root.getWidth()>0&&(needsSide(1)||needsSide(-1)))
            h.root.postOnAnimationDelayed(warm,32);
    }
    void afterDrag(){if(!paused)schedule();}
    void pause(){
        paused=true;
        reset();
    }
    void invalidatePages(){
        for(Side view:desktops)if(view!=null)view.target=-1;
        for(Side view:folders)if(view!=null)view.target=-1;
    }
    void reset(){
        h.root.removeCallbacks(warm);
        stop();
        for(Side view:sides)if(view!=null)view.setVisibility(View.INVISIBLE);
        sides=h.group>=0?folders:desktops;
        // A widget belongs to a single live host and must be remounted on return.
        if(!h.board.widgets.isEmpty())for(Side view:desktops)if(view!=null)view.target=-1;
        desk.setTranslationX(0);folder.setTranslationX(0);
        neighbour=null;direction=0;offset=excursion=0;
        dim(h.group<0&&h.screen!=0?1:0);
    }
    private void stop(){
        if(settle!=null){
            ValueAnimator a=settle;settle=null;
            a.removeAllListeners();a.removeAllUpdateListeners();a.cancel();
        }
    }
    private static final float RESISTANCE=.19f;
    float takeOver(){
        stop();excursion=Math.abs(offset);
        // Invert the elastic boundary before feeding the position back into drag().
        // A second touch must not compress an already resisted displacement again.
        if(neighbour==null)return offset/Math.max(.001f,RESISTANCE-Math.abs(offset)/width());
        return offset;
    }
    int width(){return Math.max(1,h.root.getWidth());}
    void drag(float delta){
        int dir=delta<0?1:-1;
        if(direction!=dir){
            if(neighbour!=null)neighbour.setVisibility(View.INVISIBLE);
            direction=dir;excursion=0;
            neighbour=valid(page()+dir)?side(dir):null;
            if(neighbour!=null){
                neighbour.setVisibility(View.VISIBLE);
            }
        }
        int width=width();
        if(neighbour==null)delta=delta*RESISTANCE/(1f+Math.abs(delta)/width);
        position(Math.min(width,Math.max(-width,delta)));
        excursion=Math.max(excursion,Math.abs(offset));
    }
    private void position(float x){
        offset=x;live().setTranslationX(x);
        if(neighbour!=null)neighbour.setTranslationX(x+direction*width());
        if(h.group<0)dim(neighbour==null?h.screen:h.screen-x/width());
    }
    void release(float velocity,boolean cancel){
        float abs=Math.abs(offset),along=velocity*Math.signum(offset);
        // Some trackers average the outgoing fling and the final reversal.
        // Pulling back most of the distance must still return to the original page.
        boolean returning=abs<width()*.46f && abs<excursion*.68f && excursion-abs>slop*1.5f;
        boolean commit=!cancel&&!returning&&neighbour!=null&&along>-h.dp(540)&&
            (abs>=width()*.235f||(abs>=h.dp(16)&&along>h.dp(500)));
        int next=page()+(commit?direction:0);
        float start=offset,end=commit?-direction*width():0;
        float remain=Math.abs(end-start);
        float speed=Math.max(0,Math.signum(end-start)*velocity);
        int duration=(int)Math.max(92,Math.min(315,
            Math.min(106+215*Math.sqrt(remain/width()),2250*remain/Math.max(1,speed))));
        if(!ValueAnimator.areAnimatorsEnabled()||remain<1f){
            finish(next);return;
        }
        // Match the release speed, including a stationary finger. Both velocity and
        // acceleration approach zero at the destination, without a bounce.
        final float slope=Math.min(3f,speed*duration/(1000*remain));
        settle=ValueAnimator.ofFloat(start,end);
        settle.setDuration(duration);
        settle.setInterpolator(t->ease(t,slope));
        settle.addUpdateListener(a->position((float)a.getAnimatedValue()));
        settle.addListener(new AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(Animator a){
                if(a!=settle)return;
                settle=null;finish(next);
            }
        });
        settle.start();
    }
    static float ease(float t,float slope){
        float u=1-t;
        return 1f-u*u*u*(1f+(3f-slope)*t);
    }
    void finish(int next){
        if(page()==next){
            position(0);if(neighbour!=null)neighbour.setVisibility(View.INVISIBLE);
            neighbour=null;direction=0;excursion=0;
            if(!paused)schedule();
            return;
        }
        if(h.group>=0)h.openFolder(h.group,next);
        else h.showDesk(next);
    }
}
