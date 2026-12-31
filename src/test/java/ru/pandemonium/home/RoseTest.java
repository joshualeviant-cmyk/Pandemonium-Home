package ru.pandemonium.home;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import android.view.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.io.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="ru-rRU-w360dp-h802dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class RoseTest {
    Home h;
    int width=720,height=1604;
    void idle(long ms){Shadows.shadowOf(Looper.getMainLooper()).idleFor(ms,TimeUnit.MILLISECONDS);}
    void layout(View v){
        v.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
                  View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));
        v.layout(0,0,width,height);
    }
    void position(){
        idle(80);layout(h.root);
        h.topInset=58;h.bottomInset=84;h.place();layout(h.root);
    }
    @Before public void init(){
        RuntimeEnvironment.getApplication().getSharedPreferences("desk",0).edit().clear().commit();
        android.os.SystemClock.setCurrentTimeMillis(new GregorianCalendar(2026,Calendar.DECEMBER,29,15,47,0).getTimeInMillis());
        h=Robolectric.buildActivity(Home.class).setup().get();position();
    }
    @After public void close(){h.closePanel();h.widgets.stop();h.icons.release();}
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
        if(h.wallpapers.strip!=null&&h.wallpapers.strip.isShown()){
            // Thumbnail loads start on layout. Capture after the worker and the UI finish.
            Ready.await(h);s=peek();
        }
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
    @Test public void desktopAndStyle()throws Exception{
        String old=h.board.encode();
        h.emptyMenu(-1);RoseSheet r=shot("quick");assertEquals(4,r.list.getCount());
        r.list.performItemClick(null,3,3);
        RoseSheet prefs=shot("look");assertEquals("Настройки",prefs.heading.getText().toString());
        assertTrue(h.secondLabels());assertFalse(h.labels());
        press("На первом экране");assertTrue(h.labels());press("На остальных экранах");assertFalse(h.secondLabels());
        press("Обои «У двери»");assertTrue(h.prefs.getBoolean("door",false));assertTrue(prefs.isShowing());
        press("Стиль значков");RoseSheet icons=shot("styles");assertEquals(3,icons.list.getCount());
        icons.list.performItemClick(null,1,1);idle(130);
        assertEquals(1,h.icons.style());shot("roseStyle");
        press("Стиль значков");peek().onBackPressed();peek();
        press("Закрыть");idle(50);assertNull(h.overlay);
        assertEquals(old,h.board.encode());
    }
    @Test public void settingsEntries()throws Exception{
        h.dial.performClick();peek();press("Рабочий стол");shot("actions");
        press("Как пользоваться");RoseSheet help=shot("guide");help.onBackPressed();peek();
        press("Виджеты");idle(120);assertFalse(h.overlay instanceof RoseSheet);h.closePanel();
        h.options();peek();press("Рабочий стол");press("Выбрать главный экран");
        Intent target=Shadows.shadowOf(h).getNextStartedActivity();
        assertEquals(android.provider.Settings.ACTION_HOME_SETTINGS,target.getAction());
        h.remove(5);h.options();peek();press("Рабочий стол");press("Отменить последнее изменение");
        assertEquals("security",h.board.at(5).key);
    }
    @Test public void foldersAndShortcuts()throws Exception{
        h.edit(7);RoseSheet folder=shot("folderMenu");folder.list.performItemClick(null,2,2);
        RoseSheet name=shot("rename");name.getButton(-2).performClick();
        assertEquals("Google",h.board.groups.get(3).name);
        h.confirmDelete(3);RoseSheet confirm=shot("delete");confirm.getButton(-2).performClick();
        assertTrue(h.folder(7));h.edit(5);shot("appMenu");h.chooseFolder(5);shot("toFolder");
        h.closePanel();h.folderName(-1,-1,-1);shot("newFolder");
    }
    @Test public void shortDisplayAndKeyboard()throws Exception{
        width=640;height=1136;position();h.options();shot("lookSmall");
        press("Рабочий стол");shot("actionsSmall");h.closePanel();
        h.edit(0);shot("appSmall");h.closePanel();
        h.folderName(-1,-1,-1);RoseSheet name=peek();height=630;layout(name.stage);
        assertTrue(name.getButton(-1).isShown());
        assertTrue(name.panel.getTop()>=0);assertTrue(name.scroll.getHeight()>=h.dp(42));
        name.getButton(-2).performClick();height=1136;h.emptyMenu(-1);peek().stage.performClick();
        idle(50);assertNull(h.overlay);
    }
    @Test public void widgetsAndNote()throws Exception{
        Widget t=Widget.builtIn(Widget.NOTE,"Заметка",2,1);assertTrue(h.widgets.store(null,t));
        h.widgets.menu(t);RoseSheet menu=shot("widgetMenu");menu.list.performItemClick(null,1,1);
        RoseSheet note=shot("noteInput");note.getButton(-2).performClick();
        h.widgets.menu(t);peek().list.performItemClick(null,2,2);
        RoseSheet confirm=shot("removeWidget");confirm.getButton(-1).performClick();assertTrue(h.board.widgets.isEmpty());
    }
    void pull(RoseSheet sheet,int length){
        long time=SystemClock.uptimeMillis();int x=width/2,y=sheet.panel.getTop()+h.dp(25);
        for(int i=0;i<3;i++){
            int action=i==0?MotionEvent.ACTION_DOWN:i==1?MotionEvent.ACTION_MOVE:MotionEvent.ACTION_UP;
            MotionEvent event=MotionEvent.obtain(time,time+i*100,action,x,y+(i==0?0:length),0);
            sheet.stage.dispatchTouchEvent(event);event.recycle();
        }
        idle(420);
    }
    @Test public void actualPullAndButtonPress()throws Exception{
        h.emptyMenu(-1);RoseSheet r=peek();pull(r,38);assertTrue(r.isShowing());
        assertEquals(0f,r.panel.getTranslationY(),.1f);pull(r,300);assertFalse(r.isShowing());
        h.options();r=peek();View v=find(r.stage,"На первом экране");assertNotNull(v);
        int[] loc=new int[2];v.getLocationInWindow(loc);
        long now=SystemClock.uptimeMillis();
        for(int a:new int[]{0,1}){
            MotionEvent touch=MotionEvent.obtain(now,now+a*100,a,loc[0]+v.getWidth()-h.dp(37),loc[1]+v.getHeight()/2f,0);
            r.stage.dispatchTouchEvent(touch);touch.recycle();
        }
        idle(300);assertTrue(h.labels());assertTrue(r.isShowing());
    }
}
