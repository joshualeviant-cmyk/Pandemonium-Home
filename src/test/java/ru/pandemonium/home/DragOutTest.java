package ru.pandemonium.home;

import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.concurrent.TimeUnit;
import java.io.FileOutputStream;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import static org.junit.Assert.*;
import static android.view.MotionEvent.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="ru-rRU-w360dp-h802dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DragOutTest {
    ActivityController<Home> activity;
    Home h;
    Board b;
    long down;
    final ComponentName threads=new ComponentName("com.instagram.barcelona","com.instagram.barcelona.Main");
    void idle(long ms){
        ShadowLooper main=Shadows.shadowOf(Looper.getMainLooper());
        // A paused display emits one vsync at a time as the test clock advances.
        if(ShadowChoreographer.isPaused())while(ms>=16){
            main.idleFor(16,TimeUnit.MILLISECONDS);ms-=16;
        }
        main.idleFor(ms,TimeUnit.MILLISECONDS);
    }
    @Before public void setup(){
        Context app=RuntimeEnvironment.getApplication();
        app.getSharedPreferences("desk",0).edit().clear().commit();
        ShadowPackageManager pm=Shadows.shadowOf(app.getPackageManager());
        ActivityInfo info=pm.addActivityIfNotPresent(threads);
        info.exported=true;info.enabled=true;info.nonLocalizedLabel="Threads";
        IntentFilter filter=new IntentFilter(Intent.ACTION_MAIN);
        filter.addCategory(Intent.CATEGORY_LAUNCHER);pm.addIntentFilterForActivity(threads,filter);
        activity=Robolectric.buildActivity(Home.class).setup();
        activity.windowFocusChanged(true);
        h=activity.get();b=h.board;Ready.await(h);idle(120);
        h.topInset=58;h.bottomInset=90;h.place();idle(40);
    }
    @After public void close(){activity.pause().stop().destroy();}
    void shot(String name)throws Exception{
        Bitmap bmp=Bitmap.createBitmap(h.root.getWidth(),h.root.getHeight(),Bitmap.Config.ARGB_8888);
        h.root.draw(new Canvas(bmp));
        try(FileOutputStream s=new FileOutputStream(name+".png")){
            bmp.compress(Bitmap.CompressFormat.PNG,100,s);
        }
        bmp.recycle();
    }
    void send(int action,float x,float y){
        long now=SystemClock.uptimeMillis();
        if(action==ACTION_DOWN)down=now;
        int[] loc=new int[2];h.root.getLocationInWindow(loc);
        MotionEvent e=MotionEvent.obtain(down,now,action,x+loc[0],y+loc[1],0);
        h.dispatchTouchEvent(e);e.recycle();
    }
    void at(int action,View v){
        FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)v.getLayoutParams();
        send(action,p.leftMargin+p.width*.5f,p.topMargin+p.height*.5f);
    }
    void press(int slot){
        at(ACTION_DOWN,h.tiles[slot]);idle(ViewConfiguration.getLongPressTimeout()+140);
        assertEquals((int)(Integer)h.tiles[slot].getTag(),h.moves.armed);
    }
    void open(int g,int p){h.openFolder(g,p);idle(350);assertEquals(g,h.group);assertEquals(p,h.leaf);}
    void leaveDown(){
        send(ACTION_MOVE,h.root.getWidth()*.28f,h.root.getHeight()*.84f);
        assertEquals(-1,h.group);assertTrue(h.moves.pulled());assertTrue(h.moves.dragging);
        assertEquals(View.VISIBLE,h.moves.ghost.getVisibility());
    }
    void setThreads(){
        Board.Item item=b.at(130);
        item.app=threads.flattenToString();item.label="Threads";
        h.save();h.showDesk(1);open(2,3);
        assertEquals(threads,h.bound[130].id);
    }
    @Test public void threadsFromFourthPageToExactCell()throws Exception{
        setThreads();
        String original=b.encode();int count=b.appCount(2);
        press(9);leaveDown();
        assertEquals(1,h.screen);assertEquals(130,h.moves.selected);
        assertEquals(original,b.encode());assertEquals(original,h.prefs.getString(Board.STATE,""));
        int target=h.slot(36);
        at(ACTION_MOVE,h.cells[36]);idle(200);assertEquals(target,h.moves.hover);
        assertEquals(View.INVISIBLE,h.sheet.getVisibility());assertEquals(View.VISIBLE,h.surface.getVisibility());
        shot("dragFromFolder");
        at(ACTION_UP,h.cells[36]);idle(220);
        assertFalse(h.moves.dragging);assertEquals(View.INVISIBLE,h.moves.ghost.getVisibility());
        assertEquals(count-1,b.appCount(2));assertTrue(b.blank(130));
        assertEquals(threads,h.bound[target].id);
        assertEquals(threads.flattenToString(),new Board(h.prefs).at(target).app);
        assertEquals(0,h.cells[36].getChildAt(0).getTranslationY(),.001f);
        int copies=0;
        for(Board.Item item:b.items)if(item.app.equals(threads.flattenToString()))copies++;
        assertEquals(1,copies);
        shot("onDesktop");
        h.cells[36].performClick();
        assertEquals(threads,Shadows.shadowOf(h).getNextStartedActivity().getComponent());
        h.undoLayout();assertEquals(original,b.encode());
    }
    @Test public void cancelAcrossDesktopBoundaryReturnsToOriginalLeaf(){
        setThreads();String before=b.encode();
        press(9);send(ACTION_MOVE,4,h.root.getHeight()*.55f);
        assertEquals(-1,h.group);assertEquals(1,h.screen);
        idle(540);assertEquals(0,h.screen);
        send(ACTION_CANCEL,2,810);idle(930);
        assertEquals(1,h.screen);assertEquals(2,h.group);assertEquals(3,h.leaf);
        assertEquals(before,b.encode());assertEquals(before,h.prefs.getString(Board.STATE,""));
        assertEquals(1,h.tiles[9].getAlpha(),.001f);assertFalse(h.busyGesture());
        assertEquals(View.GONE,h.moves.hint.getVisibility());
        press(9);leaveDown();at(ACTION_UP,h.cells[19]);idle(300);
        assertEquals(2,h.group);assertEquals(3,h.leaf);assertEquals(before,b.encode());
    }
    @Test public void bothSideEdgesKeepTheGestureAndCanCrossDesks(){
        open(3,0);
        press(1);send(ACTION_MOVE,h.root.getWidth()-2,h.root.getHeight()*.5f);
        assertTrue(h.moves.pulled());assertEquals(0,h.screen);
        idle(520);assertEquals(1,h.screen);
        int target=h.slot(42);
        at(ACTION_MOVE,h.cells[42]);at(ACTION_UP,h.cells[42]);idle(500);
        assertEquals("chrome",b.at(target).key);assertTrue(b.blank(134));
        assertEquals(1,h.screen);
    }
    @Test public void immediateReleaseIntoVacantDockBeforeNextFrame(){
        h.remove(10);open(3,0);press(0);
        at(ACTION_UP,h.cells[10]);
        assertEquals(-1,h.group);assertTrue(b.blank(133));assertEquals("google",b.at(10).key);
        idle(300);assertEquals("google",new Board(h.prefs).at(10).key);
    }
    @Test public void releaseOverBusyDockAndWidgetDoesNotSwapAnything(){
        Widget note=Widget.builtIn(Widget.NOTE,"Заметка",2,1).at(0,4,2,1).text("Планы");
        assertTrue(b.setWidget(null,note));h.save();
        open(3,0);press(0);leaveDown();
        at(ACTION_MOVE,h.cells[8]);assertEquals(151,h.moves.hover);
        at(ACTION_UP,h.cells[8]);idle(200);
        assertEquals("phone",b.at(8).key);assertEquals("google",b.at(151).key);
        open(3,0);press(1);leaveDown();idle(180);
        at(ACTION_UP,h.widgets.frames.get(note));idle(220);
        assertEquals("chrome",b.at(152).key);assertTrue(b.blank(134));
        assertTrue(b.covered(149));assertTrue(b.covered(150));
        assertEquals("Планы",new Board(h.prefs).widgets.get(0).note);
    }
    @Test public void topExitIntoAnotherFolderAndReturnWithUndo(){
        open(0,1);String before=b.encode();int count=b.appCount(1);
        press(1);send(ACTION_MOVE,400,137);assertTrue(h.moves.pulled());
        at(ACTION_MOVE,h.cells[18]);assertEquals(18,h.moves.hover);
        at(ACTION_UP,h.cells[18]);idle(230);
        assertEquals(count+1,b.appCount(1));assertTrue(b.blank(38));
        assertEquals("github",b.at(79).key);
        h.undoLayout();assertEquals(before,b.encode());
    }
    @Test public void sideBandStillTurnsPagesInsideFolder(){
        open(0,0);press(0);
        send(ACTION_MOVE,h.root.getWidth()-h.dp(21),h.root.getHeight()*.48f);
        idle(550);assertEquals(0,h.group);assertEquals(1,h.leaf);assertTrue(h.moves.dragging);
        at(ACTION_UP,h.tiles[11]);idle(220);
        assertEquals("lords",b.at(48).key);assertTrue(b.blank(25));assertEquals(0,h.group);
    }
    @Test public void fullBoardAddsPageOnlyAtDrop(){
        for(java.util.List<Integer> page:b.desktops)for(int slot:page)if(b.blank(slot))b.at(slot).key="phone";
        h.save();open(3,0);String before=b.encode();
        press(0);leaveDown();assertEquals(2,b.desktops.size());assertEquals(-1,h.moves.hover);
        send(ACTION_CANCEL,112,1300);idle(280);assertEquals(before,b.encode());
        press(0);leaveDown();send(ACTION_UP,140,h.root.getHeight()*.84f);idle(240);
        assertEquals(3,b.desktops.size());assertEquals(2,h.screen);
        assertTrue(b.blank(133));assertEquals("google",b.at(h.slot(13)).key);
        h.undoLayout();assertEquals(before,b.encode());
    }
    @Test public void withdrawalRetiresNewPageWithoutRebuildingUnrelatedFolders(){
        h.showDesk(1);idle(130);
        int src=b.into(0,3);
        b.at(src).app=threads.flattenToString();b.at(src).label="Threads";
        h.save();idle(120);
        assertEquals(2,b.groups.get(3).pages());assertTrue(src>=165);
        h.icons.preview(0);Bitmap keep=h.icons.previews.get(0);
        h.icons.preview(3);Bitmap change=h.icons.previews.get(3);
        h.showDesk(0);open(3,1);press(0);leaveDown();
        at(ACTION_UP,h.cells[25]);idle(300);
        assertEquals(1,b.groups.get(3).pages());assertTrue(src>=b.size());
        assertEquals(b.size(),h.bound.length);assertEquals(threads,h.bound[145].id);
        assertSame(keep,h.icons.previews.get(0));assertNotSame(change,h.icons.previews.get(3));
        h.undoLayout();assertEquals(threads,h.bound[src].id);
        assertEquals(2,b.groups.get(3).pages());assertTrue(b.blank(145));
    }
    @Test public void backRestoresFolderAndCancelsPendingEdgeTurn(){
        open(3,0);String before=b.encode();press(5);
        send(ACTION_MOVE,h.root.getWidth()-2,h.root.getHeight()*.6f);
        assertTrue(h.moves.pulled());h.onBackPressed();idle(950);
        assertEquals(3,h.group);assertEquals(0,h.screen);assertEquals(0,h.leaf);
        assertEquals(before,b.encode());assertFalse(h.busyGesture());
        assertEquals(View.GONE,h.moves.hint.getVisibility());
    }
    @Test public void animatorScaleZeroStillAllowsOneGesture(){
        float scale=android.animation.ValueAnimator.getDurationScale();
        try{
            org.robolectric.util.ReflectionHelpers.callStaticMethod(android.animation.ValueAnimator.class,
                "setDurationScale",org.robolectric.util.ReflectionHelpers.ClassParameter.from(float.class,0f));
            assertFalse(android.animation.ValueAnimator.areAnimatorsEnabled());
            h.openFolder(3,0);assertFalse(h.motion.switching());
            idle(40);press(2);leaveDown();
            assertFalse(h.motion.switching());assertEquals(View.INVISIBLE,h.sheet.getVisibility());
            at(ACTION_UP,h.cells[27]);assertEquals("gmail",b.at(147).key);
            assertEquals(0f,h.cells[27].getChildAt(0).getTranslationY(),.001f);
            h.swipe.drag(-448);h.swipe.release(-1000,false);
            assertFalse(h.swipe.settling());assertEquals(1,h.screen);
        }finally{
            org.robolectric.util.ReflectionHelpers.callStaticMethod(android.animation.ValueAnimator.class,
                "setDurationScale",org.robolectric.util.ReflectionHelpers.ClassParameter.from(float.class,scale));
        }
    }
    void frameClock(){
        // Drive vsync explicitly. The default shadow runs animations to completion on idle().
        ShadowChoreographer.setPaused(true);
        ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16));
    }
    @Test public void reversibleFolderRevealAndPause(){
        frameClock();
        h.openFolder(3,0);
        assertTrue(h.motion.switching());
        idle(64);
        float f=h.sheet.getAlpha();
        assertTrue("intermediate alpha "+f,f>0f&&f<1f);
        assertEquals(1f-f,h.surface.getAlpha(),.001f);
        h.closeFolder();assertEquals(f,h.sheet.getAlpha(),.001f);
        idle(48);assertTrue(h.sheet.getAlpha()<f);
        h.openFolder(3,0);idle(300);
        assertEquals(View.INVISIBLE,h.surface.getVisibility());assertEquals(1f,h.sheet.getAlpha(),.001f);
        assertEquals(1f,h.swipe.folder.getScaleX(),.001f);
        press(1);leaveDown();
        activity.pause();idle(750);
        assertEquals(3,h.group);assertEquals("chrome",b.at(134).key);assertFalse(h.motion.switching());
        assertFalse(h.busyGesture());assertEquals(View.INVISIBLE,h.moves.ghost.getVisibility());
        activity.resume().visible();
    }
    @Test public void previewReuseAndStableOutlines(){
        h.showDesk(1);idle(100);
        Swipe.Side desk=h.swipe.side(-1);
        View first=desk.views[0];Object params=first.getLayoutParams();
        open(2,1);Swipe.Side folder=h.swipe.side(1);
        assertNotSame(desk,folder);View firstTile=folder.views[0];
        h.closeFolder();idle(300);
        assertSame(desk,h.swipe.side(-1));assertSame(first,desk.views[0]);assertSame(params,first.getLayoutParams());
        open(2,1);assertSame(firstTile,h.swipe.side(1).views[0]);
        press(0);leaveDown();idle(230);
        at(ACTION_MOVE,h.cells[33]);Drawable target=h.cells[33].getBackground();
        Drawable other=h.cells[40].getBackground();assertNotNull(target);assertNotNull(other);
        for(int i=0;i<30;i++){
            at(ACTION_MOVE,h.cells[34]);at(ACTION_MOVE,h.cells[33]);
            assertSame(target,h.cells[33].getBackground());assertSame(other,h.cells[40].getBackground());
        }
        send(ACTION_CANCEL,240,250);idle(280);
        h.closeFolder();idle(280);h.showDesk(0);h.remove(13);
        assertEquals(14,(int)(Integer)h.swipe.side(1).views[0].getTag());
    }
    @Test public void slowFastAndInterruptedSwipes(){
        for(float slope:new float[]{0f,.65f,1f,2.4f,3f}){
            float prev=Swipe.ease(0,slope);assertEquals(0,prev,.00001f);
            for(int i=1;i<=200;i++){
                float value=Swipe.ease(i/200f,slope);
                assertTrue(value>=prev&&value<=1f);prev=value;
            }
            assertEquals(1,prev,.00001f);
            assertEquals(slope,Swipe.ease(.001f,slope)*1000,.008f);
            assertTrue(1-Swipe.ease(.99f,slope)<.00001f);
        }
        frameClock();
        h.swipe.drag(328);float resisted=h.swipe.desk.getTranslationX();
        h.swipe.release(0,false);idle(32);
        float prior=h.swipe.desk.getTranslationX();
        assertTrue(prior>0&&prior<=resisted);
        h.swipe.drag(h.swipe.takeOver());assertEquals(prior,h.swipe.desk.getTranslationX(),.01f);
        h.swipe.release(0,true);idle(410);assertEquals(0,h.screen);
        assertEquals(0,h.swipe.desk.getTranslationX(),.001f);
    }
}
