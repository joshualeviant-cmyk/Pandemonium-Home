package ru.pandemonium.home;

import android.animation.*;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.animation.PathInterpolator;
import android.widget.*;

/** Reversible folder reveal. Only view properties change between display frames. */
final class Motion {
    private final Home h;
    private static final PathInterpolator EASE=new PathInterpolator(.20f,0f,.16f,1f);
    private ValueAnimator reveal;
    private boolean inside;
    private float fraction;
    private View landing;
    Motion(Home home){h=home;}
    static void enter(View panel,int rise,float alpha){
        if(!ValueAnimator.areAnimatorsEnabled())return;
        // A newly shown dialog may not yet be attached to its accelerated window.
        panel.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){
            @Override public boolean onPreDraw(){
                panel.getViewTreeObserver().removeOnPreDrawListener(this);
                if(panel.isShown()&&panel.isHardwareAccelerated()&&ValueAnimator.areAnimatorsEnabled()){
                    panel.setTranslationY(rise);panel.setAlpha(alpha);
                    panel.animate().translationY(0).alpha(1).setDuration(200).setInterpolator(EASE).start();
                }
                return true;
            }
        });
    }
    boolean switching(){return reveal!=null;}
    private boolean enabled(){
        return h.root.isLaidOut()&&h.root.isAttachedToWindow()&&h.hasWindowFocus()
            &&ValueAnimator.areAnimatorsEnabled();
    }
    void display(boolean next){
        if(inside==next)return;
        inside=next;
        cancelReveal();
        h.surface.setImportantForAccessibility(inside?View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS:View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        h.sheet.setImportantForAccessibility(inside?View.IMPORTANT_FOR_ACCESSIBILITY_AUTO:View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        float end=inside?1f:0f;
        if(!enabled()||Math.abs(end-fraction)<.01f){complete();return;}
        if(inside){
            int anchor=h.board.anchor(h.group);
            float px=h.root.getWidth()*.5f,py=h.root.getHeight()*.5f;
            for(int i=0;i<h.cells.length;i++)if(h.slot(i)==anchor){
                FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)h.cells[i].getLayoutParams();
                px=p.leftMargin+p.width*.5f;py=p.topMargin+p.height*.5f;break;
            }
            h.swipe.folder.setPivotX(px);h.swipe.folder.setPivotY(py);
        }
        h.surface.setVisibility(View.VISIBLE);h.sheet.setVisibility(View.VISIBLE);
        frame(fraction);
        int millis=inside?208:h.moves.dragging?135:175;
        reveal=ValueAnimator.ofFloat(fraction,end);
        reveal.setDuration(Math.max(60,Math.round(millis*Math.abs(end-fraction))));
        reveal.setInterpolator(EASE);
        reveal.addUpdateListener(a->frame((float)a.getAnimatedValue()));
        reveal.addListener(new AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(Animator a){
                if(a!=reveal)return;
                reveal=null;complete();
                h.swipe.schedule();
            }
        });
        reveal.start();
    }
    private void frame(float f){
        fraction=f;
        if(h.screen!=0&&!h.swipe.moving())h.swipe.dim(1f-f);
        h.sheet.setAlpha(f);h.surface.setAlpha(1f-f);
        float scale=.93f+.07f*f;
        h.swipe.folder.setScaleX(scale);h.swipe.folder.setScaleY(scale);
    }
    private void complete(){
        h.sheet.setVisibility(inside?View.VISIBLE:View.INVISIBLE);
        h.surface.setVisibility(inside?View.INVISIBLE:View.VISIBLE);
        frame(inside?1f:0f);
    }
    private void cancelReveal(){
        if(reveal==null)return;
        ValueAnimator old=reveal;reveal=null;
        old.removeAllListeners();old.removeAllUpdateListeners();old.cancel();
    }
    void lift(View ghost){
        if(!enabled())return;
        ghost.setScaleX(.9f);ghost.setScaleY(.9f);
        ghost.animate().scaleX(1f).scaleY(1f).setDuration(110).setInterpolator(EASE).start();
    }
    void land(int dst,float x,float y){
        if(!enabled())return;
        for(LinearLayout cell:h.group>=0?h.tiles:h.cells){
            if(cell.getVisibility()!=View.VISIBLE||!(cell.getTag() instanceof Integer)||(Integer)cell.getTag()!=dst)continue;
            FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)cell.getLayoutParams();
            int label=cell.getChildAt(1).getVisibility()==View.GONE?0:cell.getChildAt(1).getLayoutParams().height;
            float dx=x-p.leftMargin-p.width*.5f,dy=y-p.topMargin-(p.height-label)*.5f;
            // Keep automatic placement local even when the pointer was far outside the grid.
            float limit=h.dp(45),distance=(float)Math.hypot(dx,dy);
            float factor=distance>limit?limit/distance:1f;
            View icon=cell.getChildAt(0);
            landing=icon;
            icon.setTranslationX(dx*factor);icon.setTranslationY(dy*factor);
            icon.setScaleX(1.09f);icon.setScaleY(1.09f);
            icon.animate().translationX(0).translationY(0).scaleX(1).scaleY(1)
                .setDuration(160).setInterpolator(EASE).withEndAction(()->landing=null).start();
            break;
        }
    }
    void endLanding(){
        if(landing==null)return;
        View v=landing;landing=null;
        v.animate().cancel();v.setTranslationX(0);v.setTranslationY(0);v.setScaleX(1);v.setScaleY(1);
    }
    void stop(){cancelReveal();complete();endLanding();}
}
