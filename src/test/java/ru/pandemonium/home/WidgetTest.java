package ru.pandemonium.home;

import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import android.view.*;
import android.content.*;
import android.graphics.*;
import android.app.*;
import android.appwidget.*;
import android.os.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import java.util.concurrent.TimeUnit;
import static android.appwidget.AppWidgetProviderInfo.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="ru-rRU-w360dp-h802dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class WidgetTest {
    Home h; Board b; Widgets ws;
    Widget power=Widget.builtIn(Widget.POWER,"Заряд",2,1);
    Widget month=Widget.builtIn(Widget.MONTH,"Календарь",2,2);
    Widget note=Widget.builtIn(Widget.NOTE,"Заметка",2,1);
    Widget search=Widget.builtIn(Widget.SEARCH,"Поиск",4,1);
    void idle(long ms){Shadows.shadowOf(Looper.getMainLooper()).idleFor(ms,TimeUnit.MILLISECONDS);}
    void layout(View v,int w,int ht){
        v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(ht,View.MeasureSpec.EXACTLY));
        v.layout(0,0,w,ht);
    }
    void display(){
        idle(70);layout(h.root,720,1604);
        h.topInset=58;h.bottomInset=90;h.place();layout(h.root,720,1604);
        idle(85);layout(h.root,720,1604);
    }
    @Before public void init(){
        RuntimeEnvironment.getApplication().getSharedPreferences("desk",0).edit().clear().commit();
        android.os.SystemClock.setCurrentTimeMillis(new GregorianCalendar(2026,Calendar.DECEMBER,29,13,45,0).getTimeInMillis());
        h=Robolectric.buildActivity(Home.class).setup().get();b=h.board;ws=h.widgets;
        display();
    }
    @After public void clean(){h.closePanel();ws.stop();h.icons.release();}
    void shot(View v,String name)throws Exception{
        Bitmap bmp=Bitmap.createBitmap(v.getWidth(),v.getHeight(),Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(bmp));
        try(FileOutputStream s=new FileOutputStream(name+".png")){bmp.compress(Bitmap.CompressFormat.PNG,100,s);}bmp.recycle();
    }
    @Test public void collisionAndPersistence(){
        String old=b.encode();assertFalse(b.room(month.at(0,3,2,2),null));
        assertFalse(b.room(month.at(0,5,2,2),null));
        assertFalse(b.room(power.at(1,0,2,1),null));
        assertFalse(b.room(note.at(0,7,2,1),null));
        assertTrue(ws.store(null,month));assertTrue(b.covered(145));assertTrue(b.covered(150));
        assertFalse(b.exchange(7,150));assertFalse(b.exchange(150,0));
        assertEquals(-1,b.make(145,-1,"Нельзя"));
        assertEquals(-1,b.into(150,1));
        assertFalse(ws.store(null,power));
        assertTrue(b.room(month.at(0,1,2,2),month));
        assertFalse(b.blank(145));
        assertEquals(151,b.freeOnDesk(0));assertFalse(b.covered(b.freeOnDesk(0)));
        Board copy=new Board(h.prefs);assertEquals(1,copy.widgets.size());
        assertEquals("month",copy.widgets.get(0).type);assertEquals(copy.encode(),b.encode());
        assertTrue(copy.covered(145));h.undoLayout();assertEquals(old,b.encode());
        assertTrue(b.widgets.isEmpty());assertFalse(b.covered(145));assertEquals(0,ws.frames.size());
    }
    @Test public void localWidgetsAndSwipe()throws Exception{
        Widget a=power.at(0,2,2,1);
        Widget n=note.at(0,6,2,1).text("К 17:00 закончить конспект");
        assertTrue(ws.store(null,month));assertTrue(ws.store(null,a));assertTrue(ws.store(null,n));
        display();ws.changes.onReceive(h,new Intent(Intent.ACTION_BATTERY_CHANGED)
            .putExtra(BatteryManager.EXTRA_LEVEL,83).putExtra(BatteryManager.EXTRA_SCALE,100));
        assertEquals(83,ws.percent);assertTrue(ws.receiving);
        assertEquals(View.GONE,h.cells[25].getVisibility());
        assertEquals(View.VISIBLE,h.cells[0].getVisibility());
        assertTrue(ws.frames.get(n).getBottom()<h.cells[0].getTop());
        assertTrue(ws.frames.get(a).getLeft()>ws.frames.get(month).getRight());
        assertTrue(ws.frames.get(a).getTop()>=h.date.getBottom());
        shot(h.root,"widgets");
        h.swipe.drag(-247);assertEquals(-247,h.swipe.desk.getTranslationX(),.1);
        assertSame(h.swipe.desk,ws.frames.get(n).getParent());
        h.swipe.release(-500,false);idle(450);assertEquals(1,h.screen);
        h.swipe.drag(308);assertSame(h.swipe.sides[0],ws.frames.get(a).getParent());
        h.swipe.release(500,false);idle(450);
        assertSame(h.swipe.desk,ws.frames.get(a).getParent());assertEquals(0,h.screen);
        h.openFolder(3,0);assertNull(ws.frames.get(a).getParent());h.closeFolder();
        assertSame(h.swipe.desk,ws.frames.get(month).getParent());
        ws.remove(n);assertTrue(b.blank(151));assertTrue(b.blank(152));assertEquals(2,b.widgets.size());
        h.undoLayout();assertEquals(3,b.widgets.size());assertEquals(n.note,b.widgets.get(2).note);
    }
    @Test public void placementResizeAndNewPage()throws Exception{
        String before=b.encode();ws.edit(null,power,0);display();
        WidgetEditor e=ws.editor;assertTrue(e.valid);assertEquals(0,e.draft.pos);
        e.resize(1,0);e.resize(0,1);display();
        assertEquals(3,e.draft.w);assertEquals(2,e.draft.h);
        assertTrue(e.bar.getTop()>h.cells[6].getBottom());
        shot(h.root,"placement");
        e.switchPage(1);assertTrue(e.valid);assertEquals(1,e.draft.page);
        e.switchPage(1);assertEquals(2,e.draft.page);assertEquals(2,b.desktops.size());
        h.onBackPressed();assertNull(ws.editor);assertEquals(before,b.encode());assertEquals(0,h.screen);
        assertEquals(View.VISIBLE,h.swipe.desk.getVisibility());
        ws.edit(null,month,0);ws.editor.switchPage(1);ws.editor.switchPage(1);ws.editor.close(true);
        assertEquals(3,b.desktops.size());assertEquals(2,h.screen);
        Widget stored=b.widgets.get(0);assertEquals(2,stored.page);
        assertEquals(3,new Board(h.prefs).desktops.size());
        ws.edit(stored,stored,stored.pos);ws.editor.switchPage(-1);ws.editor.close(true);
        assertEquals(2,b.desktops.size());assertEquals(1,h.screen);
        h.undoLayout();assertEquals(3,b.desktops.size());
        ws.remove(b.widgets.get(0));assertEquals(2,b.desktops.size());assertTrue(b.widgets.isEmpty());
    }
    @Test public void chooserAndNote()throws Exception{
        h.emptyMenu(145);RoseSheet menu=(RoseSheet)h.overlay;assertTrue(menu.isShowing());
        assertEquals("Виджеты",menu.getListView().getItemAtPosition(2));h.closePanel();
        WidgetPicker p=new WidgetPicker(ws,0);idle(90);assertTrue(p.getCount()>=4);
        p.search.setText("ЗАМЁТКА");assertEquals(1,p.getCount());assertEquals("note",p.getItem(0).widget.type);
        p.list.performItemClick(null,0,0);idle(30);assertNotNull(ws.editor);ws.editor.close(true);display();
        Widget t=b.widgets.get(0);assertTrue(ws.frames.get(t).body.performClick());
        RoseSheet d=(RoseSheet)h.overlay;assertTrue(d.isShowing());EditText edit=find(d.getWindow().getDecorView());
        assertNotNull(edit);edit.setText("Первая строка\nВторая строка");d.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        idle(80);assertEquals("Первая строка\nВторая строка",new Board(h.prefs).widgets.get(0).note);
        p=new WidgetPicker(ws,0);p.current.performClick();assertEquals(1,p.getCount());
        p.list.performItemClick(null,0,0);assertTrue(h.overlay.isShowing());h.closePanel();
        ws.remove(b.widgets.get(0));ws.store(null,search);
        ws.frames.get(search).body.performClick();assertTrue(h.overlay.isShowing());
    }
    EditText find(View v){
        if(v instanceof EditText)return (EditText)v;
        if(v instanceof ViewGroup){
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++){EditText found=find(group.getChildAt(i));if(found!=null)return found;}
        }
        return null;
    }
    AppWidgetProviderInfo addFake(){
        AppWidgetProviderInfo info=new AppWidgetProviderInfo();
        info.provider=new ComponentName("example.weather","example.weather.Wind");
        info.label="Погода";info.resizeMode=RESIZE_BOTH;info.minWidth=250;info.minHeight=105;
        info.minResizeWidth=100;info.minResizeHeight=65;info.targetCellWidth=2;info.targetCellHeight=1;
        info.widgetCategory=WIDGET_CATEGORY_HOME_SCREEN;
        ShadowAppWidgetManager m=Shadows.shadowOf(ws.system.manager);
        m.addInstalledProvider(info);m.setValidWidgetProviderComponentName(true);
        return info;
    }
    @Test public void nativePermissionCancelAndRestore()throws Exception{
        AppWidgetProviderInfo info=addFake();
        ShadowAppWidgetHost holder=Shadows.shadowOf(ws.system.host);
        assertFalse(holder.isListening());assertEquals(SystemWidgets.HOST,holder.getHostId());
        ShadowAppWidgetManager manager=Shadows.shadowOf(ws.system.manager);
        manager.setAllowedToBindAppWidgets(false);holder.setAppWidgetIdToAllocate(48);
        Widget t=ws.system.model(info,"Погода");assertEquals(2,t.w);assertEquals(1,t.h);
        assertTrue(ws.system.providers().contains(info));
        WidgetPicker picker=new WidgetPicker(ws,0);assertEquals(5,picker.getCount());
        idle(70);View root=((ViewGroup)picker.dialog.findViewById(android.R.id.content)).getChildAt(0);
        layout(root,720,1604);idle(80);shot(root,"widgetpicker");picker.dialog.dismiss();
        String old=b.encode();ws.system.begin(t);
        Intent intent=Shadows.shadowOf(h).getNextStartedActivity();
        assertNotNull(intent);assertEquals(AppWidgetManager.ACTION_APPWIDGET_BIND,intent.getAction());
        assertEquals(48,intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,-1));
        assertTrue(b.widgets.isEmpty());assertNotNull(ws.system.pending);
        Bundle state=new Bundle();ws.system.save(state);assertTrue(state.containsKey(SystemWidgets.PENDING));
        SystemWidgets restored=new SystemWidgets(ws,state);assertEquals(48,restored.pending.id);
        h.onActivityResult(SystemWidgets.BIND,Activity.RESULT_CANCELED,null);assertNull(ws.system.pending);
        assertEquals(old,b.encode());assertFalse(h.prefs.contains(SystemWidgets.ALLOCATED));
        ws.stop();assertFalse(holder.isListening());ws.start();assertFalse(holder.isListening());
    }
    @Test public void nativeBindViewResizeAndDelete(){
        AppWidgetProviderInfo info=addFake();
        Shadows.shadowOf(ws.system.host).setAppWidgetIdToAllocate(36);
        ShadowAppWidgetManager manager=Shadows.shadowOf(ws.system.manager);
        manager.setAllowedToBindAppWidgets(true);
        Widget t=ws.system.model(info,"Погода");
        ws.system.begin(t);idle(80);display();
        assertEquals(1,b.widgets.size());
        ShadowAppWidgetHost holder=Shadows.shadowOf(ws.system.host);
        assertTrue(holder.isListening());
        ws.stop();assertFalse(holder.isListening());ws.start();assertTrue(holder.isListening());
        Widget stored=b.widgets.get(0);assertEquals(36,stored.id);
        assertTrue(ws.frames.get(stored).body instanceof AppWidgetHostView);
        AppWidgetHostView v=(AppWidgetHostView)ws.frames.get(stored).body;
        assertEquals(36,v.getAppWidgetId());
        assertEquals(36,new Board(h.prefs).widgets.get(0).id);
        assertNotNull(ws.system.options(stored));
        ws.edit(stored,stored,0);ws.editor.resize(1,0);ws.editor.close(true);
        assertEquals(3,b.widgets.get(0).w);assertEquals(36,b.widgets.get(0).id);
        ws.remove(b.widgets.get(0));assertFalse(b.canUndo());assertTrue(b.widgets.isEmpty());
        assertTrue(b.blank(145));assertFalse(holder.isListening());
    }
    void at(int action,float x,float y){
        int[] loc=new int[2];h.root.getLocationInWindow(loc);
        long now=SystemClock.uptimeMillis();
        MotionEvent e=MotionEvent.obtain(now,now,action,x+loc[0],y+loc[1],0);
        h.dispatchTouchEvent(e);e.recycle();
    }
    @Test public void actualWidgetGestures()throws Exception{
        ws.edit(null,power,0);display();
        Rect r=WidgetEditor.bounds(h,ws.editor.draft);
        Rect to=WidgetEditor.cell(h,0,2);
        at(0,r.left+24,r.centerY());at(2,to.centerX(),to.centerY());at(1,to.centerX(),to.centerY());
        assertEquals(2,ws.editor.draft.pos);ws.editor.save.performClick();display();
        Widget widget=b.widgets.get(0);assertEquals(2,widget.pos);
        FrameLayout a=ws.frames.get(widget);
        assertTrue(a.getHeight()<=h.dp(92));
        at(0,a.getLeft()+30,a.getTop()+30);idle(ViewConfiguration.getLongPressTimeout()+200);
        assertTrue(h.overlay instanceof RoseSheet);at(1,a.getLeft()+30,a.getTop()+30);h.closePanel();
        h.showDesk(0);display();
        at(0,a.getLeft()+40,a.getTop()+20);at(2,a.getLeft()+44,a.getTop()-120);
        at(1,a.getLeft()+44,a.getTop()-165);idle(400);assertNull(h.overlay);
        assertTrue(ws.store(null,note.text("К 17:00 закончить конспект")));
        ws.changes.onReceive(h,new Intent(Intent.ACTION_BATTERY_CHANGED)
            .putExtra(BatteryManager.EXTRA_LEVEL,83).putExtra(BatteryManager.EXTRA_SCALE,100));
        display();shot(h.root,"compact");
        assertTrue(ws.store(null,month.at(1,12,2,2)));
        assertTrue(ws.store(null,search.at(1,20,4,1)));display();
        shot(h.root,"second");
        WidgetPicker p=new WidgetPicker(ws,0);p.current.performClick();idle(70);
        View root=((ViewGroup)p.dialog.findViewById(android.R.id.content)).getChildAt(0);
        layout(root,720,1604);idle(90);shot(root,"manage");p.dialog.dismiss();
    }
    @Test public void compactPhoneGrid(){
        assertTrue(ws.store(null,month));
        assertTrue(ws.store(null,power.at(0,2,2,1)));
        assertTrue(ws.store(null,note.at(0,6,2,1)));
        layout(h.root,640,1136);h.topInset=50;h.bottomInset=84;h.place();layout(h.root,640,1136);
        for(Widget widget:b.widgets){
            Rect r=WidgetEditor.bounds(h,widget);
            assertTrue(r.top>=h.date.getBottom());assertTrue(r.bottom<=h.cells[0].getTop());
            for(Widget other:b.widgets)if(other!=widget)assertFalse(Rect.intersects(r,WidgetEditor.bounds(h,other)));
        }
        ws.edit(null,search,0);
        layout(h.root,640,1136);h.place();layout(h.root,640,1136);
        assertTrue(ws.editor.bar.getTop()>WidgetEditor.cell(h,1,23).bottom);
        ws.editor.close(false);
    }
    @Test public void optionalConfigurationAndBadResult(){
        AppWidgetProviderInfo info=addFake();
        info.configure=new ComponentName("example.weather","example.weather.Setup");
        info.widgetFeatures=WIDGET_FEATURE_CONFIGURATION_OPTIONAL|WIDGET_FEATURE_RECONFIGURABLE;
        ShadowAppWidgetHost holder=Shadows.shadowOf(ws.system.host);
        ShadowAppWidgetManager m=Shadows.shadowOf(ws.system.manager);
        m.setAllowedToBindAppWidgets(false);holder.setAppWidgetIdToAllocate(41);
        Widget t=ws.system.model(info,"Погода");
        ws.system.begin(t);
        h.onActivityResult(SystemWidgets.BIND,Activity.RESULT_OK,new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,99));
        assertTrue(b.widgets.isEmpty());assertNull(ws.system.pending);
        holder.setAppWidgetIdToAllocate(42);ws.system.begin(t);m.addBoundWidget(42,info);
        h.onActivityResult(SystemWidgets.BIND,Activity.RESULT_OK,null);
        assertEquals(1,b.widgets.size());assertEquals(42,b.widgets.get(0).id);
        assertNull(ws.system.pending);h.undoLayout();assertTrue(b.widgets.isEmpty());
    }
}
