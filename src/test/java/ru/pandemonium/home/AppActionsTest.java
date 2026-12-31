package ru.pandemonium.home;

import android.content.*;
import android.content.pm.*;
import android.app.Activity;
import android.graphics.*;
import android.provider.Settings;
import java.io.*;
import java.util.Arrays;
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
public class AppActionsTest {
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
    int width=720,height=1604;
    void layout(View v){
        v.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
                  View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));
        v.layout(0,0,width,height);
    }
    void position(){
        idle(80);layout(h.root);
        h.topInset=58;h.bottomInset=84;h.place();layout(h.root);
    }
    RoseSheet peek(){
        idle(220);assertTrue(h.overlay instanceof RoseSheet);
        RoseSheet s=(RoseSheet)h.overlay;assertTrue(s.isShowing());
        layout(h.root);layout(s.stage);idle(70);layout(s.stage);
        assertTrue(s.panel.getHeight()>0);
        assertTrue(s.panel.getTop()>=s.stage.getPaddingTop());
        assertTrue(s.panel.getBottom()<=height-s.stage.getPaddingBottom());
        return s;
    }
    RoseSheet shot(String name)throws Exception{
        RoseSheet s=peek();
        Bitmap bmp=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(bmp);h.root.draw(c);s.stage.draw(c);
        try(FileOutputStream file=new FileOutputStream(name+".png")){bmp.compress(Bitmap.CompressFormat.PNG,100,file);}
        bmp.recycle();return s;
    }
    View find(View v,String tag){
        if(tag.contentEquals(v instanceof TextView?((TextView)v).getText():"")||tag.equals(v.getContentDescription()))return v;
        if(v instanceof ViewGroup){
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++){View r=find(group.getChildAt(i),tag);if(r!=null)return r;}
        }
        return null;
    }
    void press(String text){
        View v=find(h.overlay.getWindow().getDecorView(),text);assertNotNull(text,v);
        while(v!=null&&!v.isClickable())v=(View)v.getParent();
        assertNotNull(text,v);assertTrue(text,v.isShown());v.performClick();idle(120);
    }
    void settle(){idle(260);Ready.await(h);idle(70);}
    Home.App telegram(){
        install(TG,"Telegram");settle();position();
        assertNotNull(h.bound[12]);
        return h.bound[12];
    }
    void uninstallPackage(String pkg){
        pm.removeActivity(new ComponentName(pkg,pkg+".Demo"));pm.removePackage(pkg);
    }
    void choose(String what){
        RoseSheet s=peek();
        int i=Arrays.asList(s.spec.items).indexOf(what);
        assertTrue(what+" "+Arrays.toString(s.spec.items),i>=0);
        assertTrue(s.list.performItemClick(null,i,i));idle(120);
    }
    boolean action(String what){return Arrays.asList(peek().spec.items).contains(what);}
    void button(int id){peek().getButton(id).performClick();idle(170);}
    void rename(String title){
        choose("Переименовать");
        EditText text=(EditText)((ViewGroup)peek().spec.custom).getChildAt(1);
        text.setText(title);button(-1);
    }
    ListView drawer(String query){
        h.pick(-1,false);
        LinearLayout box=(LinearLayout)((ViewGroup)h.overlay.findViewById(android.R.id.content)).getChildAt(0);
        ((EditText)box.getChildAt(1)).setText(query);
        return (ListView)box.getChildAt(2);
    }
    void dots(ListView list){
        ViewGroup row=(ViewGroup)list.getAdapter().getView(0,null,list);
        assertTrue(row.getChildAt(2).performClick());
    }
    void verifyIntent(String action,String pkg){
        Intent i=Shadows.shadowOf(h).getNextStartedActivity();
        assertNotNull(i);assertEquals(action,i.getAction());assertEquals("package:"+pkg,i.getDataString());
        if(action.equals(Intent.ACTION_UNINSTALL_PACKAGE))assertTrue(i.getBooleanExtra(Intent.EXTRA_RETURN_RESULT,false));
    }
    @Test public void menuFromDockDetailsAndUninstallCancel()throws Exception{
        Home.App app=telegram();String old=h.board.encode();
        assertTrue(h.cells[12].performLongClick());shot("application");
        assertTrue(action("Скрыть приложение"));assertTrue(action("Переименовать"));
        assertTrue(action("Убрать ярлык"));choose("О приложении");
        verifyIntent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,TG);
        assertTrue(h.cells[12].performLongClick());choose("Удалить приложение");
        verifyIntent(Intent.ACTION_UNINSTALL_PACKAGE,TG);
        assertEquals(old,h.board.encode());
        h.onActivityResult(AppActions.UNINSTALL,Activity.RESULT_CANCELED,null);settle();
        assertEquals(old,h.board.encode());assertSame(app,h.bound[12]);
        assertFalse(h.board.canUndo());
        h.edit(12);choose("Убрать ярлык");assertTrue(h.empty(12));assertTrue(h.apps.contains(app));
        assertNull(Shadows.shadowOf(h).getNextStartedActivity());
        assertEquals(1,drawer("Telegram").getCount());
    }
    @Test public void verifyBeforeCleaningCopiesAndNeverEraseOnUpdate(){
        Home.App a=telegram();install(FF,"Firefox");settle();
        h.assign(26,a);h.assign(145,a);h.edit(26);rename("Работа");
        String before=h.board.encode();
        h.edit(145);choose("Удалить приложение");
        h.onActivityResult(AppActions.UNINSTALL,Activity.RESULT_OK,null);settle();
        launcher.notifyPackageRemoved(TG);launcher.notifyPackageAdded(TG);settle();
        assertEquals(before,h.board.encode());assertEquals("Работа",h.caption(12));
        h.edit(26);choose("Удалить приложение");
        uninstallPackage(TG);h.onActivityResult(AppActions.UNINSTALL,Activity.RESULT_OK,null);settle();
        assertTrue(h.empty(12));assertTrue(h.empty(26));assertTrue(h.empty(145));
        assertEquals(FF,h.bound[9].pkg);assertTrue(h.board.appPrefs.empty());
        assertFalse(h.board.canUndo());assertEquals(0,drawer("Работа").getCount());
        assertEquals(h.board.encode(),new Board(h.prefs).encode());
    }
    @Test public void drawerMenuRenameSearchResetAndPlace()throws Exception{
        Home.App a=telegram();
        ListView list=drawer(TG);assertEquals(1,list.getCount());
        assertTrue(list.getOnItemLongClickListener().onItemLongClick(list,null,0,0));shot("applicationDrawer");
        assertTrue(action("На рабочий стол"));assertFalse(action("Убрать ярлык"));
        choose("Переименовать");RoseSheet rename=shot("applicationRename");
        ((EditText)((ViewGroup)rename.spec.custom).getChildAt(1)).setText("  Друзья  ");
        button(-1);assertEquals("Друзья",h.caption(12));
        assertEquals("Друзья",new Board(h.prefs).appPrefs.names.get(a.id.flattenToString()));
        assertEquals(1,drawer("дРузЬЯ").getCount());assertEquals(1,drawer("telegram").getCount());
        dots(drawer("друзья"));choose("На рабочий стол");
        int slot=-1;for(int i:h.board.desktops.get(0))if(h.bound[i]==a)slot=i;
        assertTrue(slot>=0);assertEquals("Друзья",h.caption(slot));
        h.edit(slot);choose("Переименовать");press("Вернуть исходное название");button(-1);
        assertEquals("Telegram",h.caption(slot));assertTrue(h.board.appPrefs.empty());
        assertEquals(0,drawer("Друзья").getCount());
    }
    @Test public void hideFromFolderRestoreAfterRestartAndKeepArt()throws Exception{
        Home.App a=telegram();h.assign(26,a);h.assign(145,a);
        h.board.at(145).art="key_gold";h.save();h.openFolder(0,0);h.edit(26);rename("Беседы");
        String before=h.board.encode();
        assertTrue(h.tiles[1].performLongClick());choose("Скрыть приложение");shot("applicationHide");
        button(-2);assertEquals(before,h.board.encode());
        h.edit(26);choose("Скрыть приложение");button(-1);
        assertTrue(h.empty(26));assertTrue(h.empty(12));assertTrue(h.empty(145));assertNull(h.bound[12]);
        assertTrue(h.applications.hidden(TG));assertEquals(0,drawer("telegram").getCount());
        assertEquals(0,drawer("Беседы").getCount());h.closePanel();
        h.launch(a);assertNull(Shadows.shadowOf(h).getNextStartedActivity());
        activity.pause().stop().destroy();
        activity=Robolectric.buildActivity(Home.class).setup();h=activity.get();Ready.await(h);position();
        assertTrue(h.applications.hidden(TG));assertTrue(h.empty(12));assertEquals(0,drawer(TG).getCount());h.closePanel();
        h.options();peek();press("Рабочий стол");press("Скрытые приложения");shot("applicationHidden");
        press("Показать");assertFalse(h.applications.hidden(TG));assertEquals("Беседы",h.caption(12));
        assertEquals("key_gold",h.board.at(145).art);assertEquals(before,h.board.encode());
        h.closePanel();h.undoLayout();assertTrue(h.applications.hidden(TG));assertTrue(h.empty(26));
    }
    @Test public void occupiedCellsAndHiddenPackageRemoval(){
        Home.App a=telegram();install(FF,"Firefox");settle();
        Home.App fox=h.bound[9];h.assign(26,a);h.assign(145,a);h.assign(146,a);
        h.applications.hide(a);h.assign(26,fox);h.assign(12,fox);h.assign(145,fox);
        h.applications.reveal(TG);
        assertEquals(FF,h.bound[12].pkg);assertEquals(FF,h.bound[26].pkg);assertEquals(FF,h.bound[145].pkg);
        assertEquals(TG,h.bound[146].pkg);
        int count=0,inside=0;
        for(int i=0;i<h.bound.length;i++)if(h.bound[i]!=null&&TG.equals(h.bound[i].pkg)){
            count++;if(h.board.parent(i)==0)inside++;
        }
        assertEquals(4,count);assertEquals(1,inside);
        h.applications.hide(a);assertTrue(h.applications.hidden(TG));
        uninstallPackage(TG);launcher.notifyPackageRemoved(TG);settle();
        assertFalse(h.applications.hidden(TG));assertFalse(h.board.canUndo());
        assertEquals(FF,h.bound[12].pkg);
    }
    @Test public void requireConfirmationForNameOnlyAndKeepUnknownHarmless(){
        install("test.pin","Pinterest");settle();assertNotNull(h.bound[26]);
        h.edit(26);assertFalse(action("Удалить приложение"));assertFalse(action("Скрыть приложение"));
        choose("Проверить приложение");button(-1);assertTrue(action("Удалить приложение"));
        assertTrue(h.board.at(26).app.startsWith("test.pin/"));h.closePanel();
        h.edit(0);assertFalse(action("Удалить приложение"));assertFalse(action("О приложении"));
        rename("Кино");assertEquals("Кино",h.caption(0));assertEquals("Кино",new Board(h.prefs).at(0).title);
        assertNull(Shadows.shadowOf(h).getNextStartedActivity());
    }
    @Test public void compactSystemMenuRoutesToDetails()throws Exception{
        Home.App a=telegram();a.info.activityInfo.applicationInfo.flags|=ApplicationInfo.FLAG_SYSTEM;
        width=640;height=1136;position();h.edit(12);shot("applicationCompact");
        assertFalse(action("Удалить приложение"));assertTrue(action("Убрать ярлык"));
        choose("О приложении");verifyIntent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,TG);
        h.applications.uninstall(a);verifyIntent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,TG);
    }
    @Test public void deletionSurvivesProcessRestartWithNoMatchingActivity(){
        Home.App a=telegram();h.assign(26,a);
        h.edit(12);choose("Удалить приложение");Bundle state=new Bundle();
        activity.pause().saveInstanceState(state).stop().destroy();
        uninstallPackage(TG);
        activity=Robolectric.buildActivity(Home.class).create(state).start().restoreInstanceState(state).resume().visible();
        h=activity.get();Ready.await(h);
        h.onActivityResult(AppActions.UNINSTALL,Activity.RESULT_OK,null);settle();
        assertTrue(h.empty(12));assertTrue(h.empty(26));assertFalse(h.board.canUndo());
    }
    @Test public void menuWaitsForIdentificationOnColdStart(){
        telegram();
        h.index.ready=false;
        h.bound[12]=null;
        h.cells[12].performLongClick();assertNull(h.overlay);
        h.index.ready=true;h.applyApps();assertTrue(action("Удалить приложение"));
        assertNull(Shadows.shadowOf(h).getNextStartedActivity());
    }
    @Test public void previousFormatWithWidgetsAndNewPlacement()throws Exception{
        Home.App a=telegram();
        h.assign(147,a);h.board.at(147).art="key_gold";
        h.board.groups.get(0).name="Учёба";
        Widget note=Widget.builtIn(Widget.NOTE,"Заметка",2,1).text("Сдать конспект");
        assertTrue(h.board.setWidget(null,note));h.save();
        String old=h.board.encode();
        assertEquals(5,new org.json.JSONArray(old).length());
        h.board=new Board(h.prefs);h.bind();assertEquals(old,h.board.encode());
        h.edit(12);rename("Переписка");h.applications.hide(a);
        assertTrue(h.board.setWidget(null,Widget.builtIn(Widget.POWER,"Батарея",2,1).at(0,2,2,1)));
        h.save();h.board=new Board(h.prefs);h.bind();
        h.applications.reveal(TG);
        assertEquals("Учёба",h.board.groups.get(0).name);
        assertTrue(h.board.covered(147));assertTrue(h.board.at(147).empty());
        assertEquals(2,h.board.widgets.size());assertEquals("Сдать конспект",h.board.widgets.get(0).note);
        boolean found=false;
        for(int i=0;i<h.bound.length;i++)if(h.bound[i]==a&&h.board.screenFor(i)>=0){
            assertEquals("Переписка",h.caption(i));assertEquals("key_gold",h.board.at(i).art);found=true;
        }
        assertTrue(found);assertEquals(h.board.encode(),new Board(h.prefs).encode());
    }
}
