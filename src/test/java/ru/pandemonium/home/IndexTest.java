package ru.pandemonium.home;

import android.content.*;
import android.content.pm.*;
import android.graphics.drawable.Drawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="ru-rRU-w360dp-h802dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class IndexTest {
    private static final String TG="org.telegram.messenger",FF="org.mozilla.firefox";
    Home h;
    ActivityController<Home> activity;
    ShadowPackageManager pm;
    ShadowLauncherApps launcher;
    void idle(long ms){Shadows.shadowOf(Looper.getMainLooper()).idleFor(ms,TimeUnit.MILLISECONDS);}
    @Before public void setup(){
        RuntimeEnvironment.getApplication().getSharedPreferences("desk",0).edit().clear().commit();
        activity=Robolectric.buildActivity(Home.class).setup();
        h=activity.get();Ready.await(h);idle(100);
        pm=Shadows.shadowOf(h.getPackageManager());
        launcher=Shadows.shadowOf(h.getSystemService(LauncherApps.class));
    }
    @After public void close(){activity.pause().stop().destroy();}
    void install(String pkg,String name){
        ComponentName id=new ComponentName(pkg,pkg+".Demo");
        ActivityInfo info=pm.addActivityIfNotPresent(id);
        info.exported=true;info.enabled=true;info.nonLocalizedLabel=name;
        IntentFilter filter=new IntentFilter(Intent.ACTION_MAIN);
        filter.addCategory(Intent.CATEGORY_LAUNCHER);
        pm.addIntentFilterForActivity(id,filter);
        launcher.notifyPackageAdded(pkg);
    }
    @Test public void installRemoveAndDrawer(){
        h.pick(-1,false);
        LinearLayout box=(LinearLayout)((ViewGroup)h.overlay.findViewById(android.R.id.content)).getChildAt(0);
        ListView list=(ListView)box.getChildAt(2);
        ((EditText)box.getChildAt(1)).setText("telegram");
        assertEquals(0,list.getCount());
        install(TG,"Telegram");install(FF,"Firefox");idle(240);Ready.await(h);
        assertEquals(1,list.getCount());
        assertEquals(TG,h.bound[12].pkg);assertEquals(FF,h.bound[9].pkg);
        Home.App firefox=h.bound[9];
        pm.removeActivity(new ComponentName(TG,TG+".Demo"));pm.removePackage(TG);
        assertTrue(h.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(TG),0).isEmpty());
        launcher.notifyPackageRemoved(TG);idle(240);Ready.await(h);
        assertNull(h.bound[12]);assertSame(firefox,h.bound[9]);
        assertEquals(0,list.getCount());assertTrue(h.apps.contains(firefox));
    }
    @Test public void changeInBackgroundAndResume(){
        Home.App[] before=h.bound;
        activity.pause().stop();
        install(TG,"Telegram");idle(400);
        assertSame(before,h.bound);
        activity.restart().start().resume().visible();
        Ready.await(h);
        assertEquals(TG,h.bound[12].pkg);
        assertEquals(0,h.screen);
    }
    @Test public void indexWaitsForGesture(){
        long t=SystemClock.uptimeMillis();
        touch(t,0,612,MotionEvent.ACTION_DOWN);touch(t,90,184,MotionEvent.ACTION_MOVE);
        assertEquals(-428,h.swipe.desk.getTranslationX(),.1f);
        install(TG,"Telegram");idle(205);Ready.await(h);
        assertNull(h.bound[12]);assertEquals(-428,h.swipe.desk.getTranslationX(),.1f);
        touch(t,250,125,MotionEvent.ACTION_UP);idle(600);
        assertEquals(1,h.screen);assertEquals(TG,h.bound[12].pkg);
        assertEquals(0,h.swipe.desk.getTranslationX(),.1f);
    }
    void touch(long t,int dt,int x,int action){
        MotionEvent e=MotionEvent.obtain(t,t+dt,action,x,865,0);
        h.dispatchTouchEvent(e);e.recycle();
    }
    @Test public void reuseAcrossPagesAndInvalidateOnEdit(){
        Drawable dock=((ImageView)h.cells[8].getChildAt(0)).getDrawable();
        Drawable video=((ImageView)h.cells[0].getChildAt(0)).getDrawable();
        Object dot=h.deskDots.getChildAt(0);
        h.showDesk(1);h.openFolder(0,0);h.openFolder(0,1);h.closeFolder();h.showDesk(0);
        assertSame(dock,((ImageView)h.cells[8].getChildAt(0)).getDrawable());
        assertSame(video,((ImageView)h.cells[0].getChildAt(0)).getDrawable());
        assertSame(dot,h.deskDots.getChildAt(0));
        h.board.at(0).art="key_gold";h.save();
        assertNotSame(video,((ImageView)h.cells[0].getChildAt(0)).getDrawable());
        h.remove(0);assertNull(((ImageView)h.cells[0].getChildAt(0)).getDrawable());
        h.undoLayout();assertNotNull(((ImageView)h.cells[0].getChildAt(0)).getDrawable());
    }
    @Test public void savedStateAfterProcessRestart(){
        h.board.at(0).art="key_gold";
        h.save();h.openFolder(2,2);
        String board=h.board.encode();Bundle state=new Bundle();
        activity.pause().saveInstanceState(state).stop().destroy();
        assertTrue(h.index.worker.isShutdown());assertTrue(h.icons.worker.isShutdown());
        activity=Robolectric.buildActivity(Home.class).create(state).start().restoreInstanceState(state).resume().visible();
        h=activity.get();Ready.await(h);idle(100);
        assertEquals(board,h.board.encode());
        assertEquals(2,h.group);assertEquals(2,h.leaf);
        assertNotNull(h.wall.getDrawable());
        assertEquals("key_gold",h.board.at(0).art);
    }
    @Test public void listenerAndPressure(){
        assertFalse(h.widgets.receiving);assertFalse(h.widgets.system.listening);
        for(int i=0;i<10;i++)h.icons.cache.put("bulk"+i,
            android.graphics.Bitmap.createBitmap(300,300,android.graphics.Bitmap.Config.ARGB_8888));
        assertTrue(h.icons.cache.size()>1024*1024);
        h.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW);
        assertTrue(h.icons.cache.size()<=1024*1024);
        assertNotNull(((ImageView)h.cells[0].getChildAt(0)).getDrawable());
    }
}
