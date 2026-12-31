package ru.pandemonium.home;

import android.content.*;
import android.content.pm.*;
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
public class AutoAddTest {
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
        register(pkg,name);
        launcher.notifyPackageAdded(pkg);
    }
    ActivityInfo register(String pkg,String name){
        ComponentName id=new ComponentName(pkg,pkg+".Demo");
        ActivityInfo info=pm.addActivityIfNotPresent(id);
        info.exported=true;info.enabled=true;info.nonLocalizedLabel=name;
        IntentFilter filter=new IntentFilter(Intent.ACTION_MAIN);
        filter.addCategory(Intent.CATEGORY_LAUNCHER);
        pm.addIntentFilterForActivity(id,filter);
        return info;
    }
    static final String CHESS="com.chess",CHECKERS="com.russians.checkers";
    void settle(){idle(250);Ready.await(h);idle(80);}
    void stop(){activity.pause().stop().destroy();}
    void start(){
        activity=Robolectric.buildActivity(Home.class).setup();
        h=activity.get();Ready.await(h);idle(100);
        pm=Shadows.shadowOf(h.getPackageManager());
        launcher=Shadows.shadowOf(h.getSystemService(LauncherApps.class));
    }
    void uninstall(String pkg){
        pm.removeActivity(new ComponentName(pkg,pkg+".Demo"));
        pm.removePackage(pkg);launcher.notifyPackageRemoved(pkg);
    }
    int copies(String pkg){
        int count=0;
        for(int i=0;i<h.bound.length;i++){
            Home.App app=h.applications.certain(i);
            if(app!=null&&app.pkg.equals(pkg))count++;
        }
        return count;
    }
    int only(String pkg){
        assertEquals(pkg,1,copies(pkg));
        for(int i=0;i<h.bound.length;i++){
            Home.App app=h.applications.certain(i);
            if(app!=null&&app.pkg.equals(pkg))return i;
        }
        throw new AssertionError(pkg);
    }
    @Test public void playStoreToHomeThenLaunchAndRestart(){
        activity.pause().stop();
        install(CHESS,"Шахматы");idle(320);
        assertEquals(0,copies(CHESS));
        Intent home=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        activity.restart().start().newIntent(home).resume().visible();
        Ready.await(h);idle(120);
        int slot=only(CHESS);assertEquals(0,h.board.screenFor(slot));
        assertEquals("Шахматы",h.caption(slot));
        assertEquals(slot,h.slot(29));
        assertEquals(View.VISIBLE,h.cells[29].getVisibility());
        assertEquals("Шахматы",h.cells[29].getContentDescription());
        assertNotNull(((ImageView)h.cells[29].getChildAt(0)).getDrawable());
        assertTrue(h.cells[29].performClick());
        Intent opened=Shadows.shadowOf(h).getNextStartedActivity();
        assertEquals(new ComponentName(CHESS,CHESS+".Demo"),opened.getComponent());
        stop();start();assertEquals(slot,only(CHESS));
    }
    @Test public void migrationLeavesInstalledAppsAloneAndDiscoversColdInstall(){
        h.board.at(0).art="key_gold";h.save();
        String grid=h.board.encode();
        stop();
        h.prefs.edit().remove(InstallShortcuts.KNOWN).commit(); // 1.7 preferences
        install(CHECKERS,"Шашки");
        start();assertEquals(grid,h.board.encode());
        assertNotNull(h.packages.get(CHECKERS));assertEquals(0,copies(CHECKERS));
        stop();install(CHESS,"Шахматы");start();
        assertEquals(0,h.board.screenFor(only(CHESS)));
        assertEquals("key_gold",h.board.at(0).art);assertEquals(0,copies(CHECKERS));
        stop();start();only(CHESS);assertEquals(0,copies(CHECKERS));
    }
    @Test public void noRepinningAfterManualRemovalAndReplacementButReinstallWorks(){
        install(CHESS,"Шахматы");settle();h.remove(only(CHESS));
        launcher.notifyPackageRemoved(CHESS);launcher.notifyPackageAdded(CHESS);
        h.index.changed(CHESS);settle();assertEquals(0,copies(CHESS));
        stop();start();assertEquals(0,copies(CHESS));
        uninstall(CHESS);settle();
        assertFalse(h.prefs.getStringSet(InstallShortcuts.KNOWN,null).contains(CHESS));
        install(CHESS,"Шахматы");settle();only(CHESS);
        uninstall(CHESS);install(CHECKERS,"Шашки");settle();
        assertEquals(0,copies(CHESS));only(CHECKERS);assertFalse(h.board.canUndo());
        assertEquals(h.board.encode(),new Board(h.prefs).encode());
    }
    @Test public void sameNameMultipleActivitiesFolderAndDock(){
        h.showDesk(1);
        install(TG,"Telegram");install("com.google.android.gm","Gmail");
        install(CHESS,"Шахматы");install(CHECKERS,"Шахматы");
        ComponentName alias=new ComponentName(CHESS,CHESS+".Also");
        ActivityInfo info=pm.addActivityIfNotPresent(alias);
        info.exported=true;info.enabled=true;info.nonLocalizedLabel="Шахматы 2";
        IntentFilter f=new IntentFilter(Intent.ACTION_MAIN);f.addCategory(Intent.CATEGORY_LAUNCHER);
        pm.addIntentFilterForActivity(alias,f);
        launcher.notifyPackageAdded(CHESS);settle();
        assertEquals(12,only(TG));assertEquals(3,h.board.parent(only("com.google.android.gm")));
        assertEquals(1,h.board.screenFor(only(CHESS)));
        assertEquals(1,h.board.screenFor(only(CHECKERS)));
        assertEquals(2,h.apps.stream().filter(a->a.pkg.equals(CHESS)).count());
        assertEquals("Шахматы",h.caption(only(CHECKERS)));
        assertEquals(1,h.screen);
    }
    @Test public void fullPagesKeepNoteAndDockAndUndoDoesNotReAdd(){
        Board b=h.board;
        Widget note=Widget.builtIn(Widget.NOTE,"Заметка",4,2).text("Сохранить");
        assertTrue(h.widgets.store(null,note));
        for(int id:b.desktops.get(1))if(b.blank(id))b.items.set(id,new Board.Item("chrome"));
        h.save();String before=b.encode();h.openFolder(3,0);
        install(CHESS,"Шахматы");settle();
        assertEquals(3,h.group);assertEquals(3,b.desktops.size());
        assertEquals(2,b.screenFor(only(CHESS)));assertEquals("Сохранить",b.widgets.get(0).note);
        assertEquals("telegram",b.at(12).key);
        h.closeFolder();h.showDesk(2);assertEquals(only(CHESS),h.slot(13));
        h.undoLayout();assertEquals(before,b.encode());
        h.index.changed(CHESS);settle();stop();start();assertEquals(0,copies(CHESS));
    }
    @Test public void switchAndHiddenSurviveRestart(){
        HomeSettings config=new HomeSettings(h);config.open(1);idle(180);
        Switch sw=(Switch)config.pages[1].getChildAt(0);
        assertTrue(sw.isChecked());sw.performClick();assertFalse(sw.isChecked());
        h.closePanel();idle(100);
        install(CHESS,"Шахматы");settle();assertEquals(0,copies(CHESS));
        stop();start();config=new HomeSettings(h);config.open(1);idle(180);
        sw=(Switch)config.pages[1].getChildAt(0);assertFalse(sw.isChecked());
        sw.performClick();h.closePanel();
        h.index.changed(CHESS);install(CHECKERS,"Шашки");settle();
        assertEquals(0,copies(CHESS));only(CHECKERS);
        h.applications.hide(h.packages.get(CHECKERS));assertEquals(0,copies(CHECKERS));
        // Even a new discovery should respect a hidden-app record.
        stop();h.prefs.edit().putStringSet(InstallShortcuts.KNOWN,java.util.Collections.singleton(CHESS)).commit();
        start();assertEquals(0,copies(CHECKERS));assertTrue(h.applications.hidden(CHECKERS));
        assertEquals(0,copies(CHESS));h.applications.reveal(CHECKERS);only(CHECKERS);
    }
    @Test public void stagingWaitsForWidgetAndHandlesLargeInstallBatch(){
        Widget note=Widget.builtIn(Widget.NOTE,"Запись",2,1);
        h.widgets.edit(null,note,4);
        for(int n=0;n<26;n++)install("test.batch"+n,"Игра "+n);
        settle();assertEquals(0,copies("test.batch0"));
        h.widgets.editor.close(true);settle();
        assertEquals(4,h.board.widgets.get(0).pos);
        for(int n=0;n<26;n++){
            int slot=only("test.batch"+n);
            assertFalse(h.board.covered(slot));assertTrue(h.board.screenFor(slot)>=0);
        }
        assertEquals(3,h.board.desktops.size());
        assertEquals(h.board.encode(),new Board(h.prefs).encode());
    }
    @Test public void delayedLauncherAndGestureDoNotLoseInstall(){
        launcher.notifyPackageAdded(CHESS);settle();
        assertEquals(0,copies(CHESS));assertFalse(h.prefs.getStringSet(InstallShortcuts.KNOWN,null).contains(CHESS));
        long t=SystemClock.uptimeMillis();
        touch(t,0,612,MotionEvent.ACTION_DOWN);touch(t,90,184,MotionEvent.ACTION_MOVE);
        register(CHESS,"Шахматы"); // no second system notification
        idle(1250);Ready.await(h);assertEquals(0,copies(CHESS));
        assertEquals(-428,h.swipe.desk.getTranslationX(),.1f);
        touch(t,1340,125,MotionEvent.ACTION_UP);idle(620);Ready.await(h);
        assertEquals(1,h.screen);assertEquals(1,h.board.screenFor(only(CHESS)));
    }
    @Test public void missingLaunchActivityAndSystemUpdateDoNotPin(){
        register("test.sys","Служба").applicationInfo.flags|=ApplicationInfo.FLAG_SYSTEM;
        launcher.notifyPackageAdded("test.sys");
        register("test.private","Внутренняя").exported=false;
        launcher.notifyPackageAdded("test.private");
        launcher.notifyPackageAdded("test.widget");
        settle();idle(1450);Ready.await(h);
        assertTrue(h.packages.containsKey("test.sys"));assertEquals(0,copies("test.sys"));
        assertFalse(h.packages.containsKey("test.private"));assertEquals(0,copies("test.private"));
        assertEquals(0,copies("test.widget"));assertFalse(h.board.canUndo());
    }
    @Test public void manuallyPlacedAndHiddenPackagesAreNotBroughtBackByColdScans(){
        install(CHESS,"Шахматы");settle();
        int pos=h.board.into(only(CHESS),0);assertTrue(pos>=0);h.save();
        String old=h.board.encode();
        stop();h.prefs.edit().putStringSet(InstallShortcuts.KNOWN,java.util.Collections.emptySet()).commit();
        start();assertEquals(old,h.board.encode());assertEquals(pos,only(CHESS));
        assertTrue(ShadowToast.getTextOfLatestToast().toString().contains(h.board.groups.get(0).name));
        h.remove(pos);stop();uninstall(CHESS);start();
        assertFalse(h.prefs.getStringSet(InstallShortcuts.KNOWN,null).contains(CHESS));
        stop();install(CHESS,"Шахматы");start();assertEquals(0,h.board.screenFor(only(CHESS)));
    }
    @Test public void installWhileInitialBoardIsLoading(){
        stop();
        h.prefs.edit().remove(InstallShortcuts.KNOWN).commit();
        register(CHECKERS,"Шашки");
        activity=Robolectric.buildActivity(Home.class).create().start();
        h=activity.get();pm=Shadows.shadowOf(h.getPackageManager());
        launcher=Shadows.shadowOf(h.getSystemService(LauncherApps.class));
        install(CHESS,"Шахматы");idle(240);
        activity.resume().visible();settle();Ready.await(h);
        assertEquals(0,copies(CHECKERS));only(CHESS);
    }
    void touch(long t,int dt,int x,int action){
        MotionEvent e=MotionEvent.obtain(t,t+dt,action,x,865,0);
        h.dispatchTouchEvent(e);e.recycle();
    }
}
