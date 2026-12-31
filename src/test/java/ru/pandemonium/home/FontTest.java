package ru.pandemonium.home;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.android.controller.ActivityController;
import static ru.pandemonium.home.Fonts.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="ru-rRU-w360dp-h802dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class FontTest {
    Home h;
    final RoseTest ui=new RoseTest();
    ActivityController<Home> activity;
    @Before public void init(){
        Context app=RuntimeEnvironment.getApplication();
        app.getSharedPreferences("desk",0).edit().clear().putBoolean("labels",true).putString("wallpaper","snow").commit();
        SystemClock.setCurrentTimeMillis(new GregorianCalendar(2026,11,31,14,38,0).getTimeInMillis());
        start(null);
    }
    void start(Bundle saved){
        activity=Robolectric.buildActivity(Home.class);
        if(saved==null)activity.setup();else activity.setup(saved);
        h=ui.h=activity.get();Ready.await(h);ui.position();
    }
    @After public void stop(){activity.pause().stop().destroy();}
    Uri file(String name,byte[] data){
        Uri uri=Uri.parse("content://example.fonts/"+name);
        Shadows.shadowOf(h.getContentResolver()).registerInputStreamSupplier(uri,()->new ByteArrayInputStream(data));
        return uri;
    }
    byte[] ttf()throws Exception{
        try(InputStream in=h.getResources().openRawResource(R.font.pandemonium)){
            return in.readAllBytes();
        }
    }
    void open(){
        h.dial.performClick();ui.peek();ui.press("Шрифты");ui.peek();
    }
    void request(){
        ui.press("Добавить шрифт");
        Intent i=Shadows.shadowOf(h).getNextStartedActivity();
        assertEquals(Intent.ACTION_OPEN_DOCUMENT,i.getAction());
        assertTrue(i.hasCategory(Intent.CATEGORY_OPENABLE));
    }
    void deliver(Uri uri)throws Exception{
        h.onActivityResult(PICK,Activity.RESULT_OK,new Intent().setData(uri));
        h.fonts.imports.submit(()->{}).get(8,TimeUnit.SECONDS);
        Ready.await(h);ui.peek();
        assertFalse(h.fonts.busy);
    }
    FontStore.Face custom(){
        for(FontStore.Face f:h.fonts.faces.values())if(f.file!=null)return f;
        return null;
    }
    TextView labelAt(int index){return (TextView)h.cells[index].getChildAt(1);}

    @Test public void separateRolesPreviewAndReset()throws Exception{
        Typeface clock=h.dial.getTypeface(),date=h.date.getTypeface();
        String layout=h.board.encode();
        h.options();ui.shot("fontSettings");ui.press("Шрифты");ui.peek();
        ui.press("Часы");ui.shot("fontList");ui.press("С засечками");ui.peek();
        assertEquals(clock,h.dial.getTypeface());
        ui.press("Подписи");ui.peek();ui.press("Pandemonium");ui.peek();
        ui.press("Меню");ui.peek();ui.press("С засечками");RoseSheet sheet=ui.shot("fontEditor");
        View all=ui.find(sheet.stage,"Для всего лаунчера");
        Rect bounds=new Rect(0,0,all.getWidth(),all.getHeight());
        sheet.scroll.offsetDescendantRectToMyCoords(all,bounds);
        assertTrue(bounds.toString(),bounds.bottom<=sheet.scroll.getHeight());
        ui.press("Применить");ui.peek();
        assertEquals(Typeface.SERIF,h.dial.getTypeface());assertEquals(date,h.date.getTypeface());
        assertEquals(date,labelAt(0).getTypeface());assertEquals(date,h.handle.getTypeface());
        assertEquals(Typeface.SERIF,ui.peek().heading.getTypeface());
        h.closePanel();ui.position();HomeTest.draw(h,"fontHome.png",720,1604);
        assertEquals(layout,h.board.encode());
        stop();start(null);
        assertEquals(Typeface.SERIF,h.dial.getTypeface());
        h.openFolder(h.board.folder(7),0);
        assertEquals(date,((TextView)h.tiles[0].getChildAt(1)).getTypeface());
        h.closeFolder();open();ui.press("Сбросить");ui.peek();
        assertEquals(clock,h.dial.getTypeface());assertEquals(date,h.date.getTypeface());
        assertEquals(Typeface.DEFAULT,labelAt(0).getTypeface());
        assertEquals(TextView.AUTO_SIZE_TEXT_TYPE_NONE,h.dial.getAutoSizeTextType());
    }
    @Test public void updateCachedPageAndDrawer(){
        h.showDesk(1);ui.position();
        Swipe.Side before=h.swipe.side(-1);
        assertEquals(h.dial.getTypeface(),before.time.getTypeface());
        h.fonts.apply(new String[]{"serif","mono","rose","sans"});
        Swipe.Side next=h.swipe.side(-1);
        assertSame(before,next);assertEquals(Typeface.SERIF,next.time.getTypeface());
        assertEquals(Typeface.MONOSPACE,next.day.getTypeface());
        assertEquals(h.title.getTypeface(),((TextView)next.views[0].getChildAt(1)).getTypeface());
        assertEquals(h.dial.getAutoSizeMaxTextSize(),next.time.getAutoSizeMaxTextSize());
        h.showDesk(0);ui.position();
        FluidTest apps=new FluidTest();apps.h=h;
        h.apps.add(apps.demo("org.example.sample","Тест"));
        h.pick(-1,false);
        ui.idle(250);
        ViewGroup decor=(ViewGroup)h.overlay.getWindow().getDecorView();
        ListView list=findList(decor);
        assertNotNull(list);
        assertTrue(list.getCount()>0);
        LinearLayout row=(LinearLayout)list.getAdapter().getView(0,null,list);
        TextView title=(TextView)((LinearLayout)row.getChildAt(1)).getChildAt(0);
        assertEquals(h.title.getTypeface(),title.getTypeface());
    }
    ListView findList(View v){
        if(v instanceof ListView)return (ListView)v;
        if(v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++){
                ListView list=findList(g.getChildAt(i));if(list!=null)return list;
            }
        }
        return null;
    }
    @Test public void addCopyDeduplicateAndDelete()throws Exception{
        byte[] bytes=ttf();
        open();ui.press("Для всего лаунчера");ui.peek();request();
        deliver(file("Aurora.ttf",bytes));
        FontStore.Face f=custom();assertNotNull(f);assertTrue(f.file.exists());
        assertFalse(h.fonts.custom(TIME));ui.press("Применить");ui.peek();
        for(String id:h.fonts.active)assertEquals(f.id,id);
        stop();start(null);
        assertNotNull(custom());assertEquals(custom().type,h.dial.getTypeface());
        assertEquals(custom().type,h.date.getTypeface());assertEquals(custom().type,h.title.getTypeface());
        open();ui.press("Дата");ui.peek();request();
        deliver(file("Another.TTF",bytes));assertEquals(1,h.fonts.store.list().size());
        ui.press("Часы");ui.shot("fontImported");ui.press("Удалить шрифт Aurora");ui.peek();ui.press("Отмена");ui.peek();
        assertTrue(f.file.exists());
        ui.press("Удалить шрифт Aurora");ui.peek();ui.press("Удалить");ui.peek();
        assertFalse(f.file.exists());assertNull(custom());
        for(String name:h.fonts.active)assertEquals(THEME,name);
        assertEquals(h.getResources().getFont(R.font.sul_dial),h.dial.getTypeface());
    }
    @Test public void invalidOrCancelledInputKeepsDraft()throws Exception{
        open();ui.press("Дата");ui.peek();ui.press("Моноширинный");ui.peek();
        ui.press("Часы");ui.peek();request();h.onActivityResult(PICK,Activity.RESULT_CANCELED,null);
        ui.peek();request();deliver(file("сломанный.ttf",new byte[]{1,2,3,4,5}));
        request();deliver(Uri.parse("file:///bad.otf"));
        request();deliver(file("long.ttf",new byte[FontStore.LIMIT+1]));
        assertNull(custom());ui.peek().onBackPressed();ui.peek();ui.press("Применить");
        assertEquals(Typeface.MONOSPACE,h.date.getTypeface());assertFalse(h.fonts.custom(TIME));
    }
    @Test public void lostPrivateCopyAndClosedEditor()throws Exception{
        open();ui.press("Для всего лаунчера");ui.peek();ui.press("Моноширинный");
        ui.peek().onBackPressed();ui.peek();assertFalse(h.fonts.custom(MENU));
        ui.press("Шрифты");ui.peek();ui.press("Часы");ui.peek();request();
        deliver(file("Temp.ttf",ttf()));ui.press("Применить");ui.peek();
        assertTrue(h.fonts.custom(TIME));
        assertTrue(custom().file.delete());stop();start(null);
        assertFalse(h.fonts.custom(TIME));assertEquals(h.getResources().getFont(R.font.sul_dial),h.dial.getTypeface());
    }
    @Test public void returnFromPickerAfterRecreation()throws Exception{
        open();ui.press("Дата");ui.peek();ui.press("С засечками");ui.peek();
        ui.press("Подписи");ui.peek();request();
        Bundle state=new Bundle();activity.pause().saveInstanceState(state).stop().destroy();
        start(state);deliver(file("Sky.ttf",ttf()));ui.press("Применить");ui.peek();
        assertEquals(Typeface.SERIF,h.date.getTypeface());assertEquals(custom().type,labelAt(0).getTypeface());
        assertFalse(h.fonts.custom(TIME));
    }
    @Test @Config(sdk=26,qualifiers="ru-rRU-w320dp-h568dp-xhdpi")
    public void compactImportAndSizing()throws Exception{
        ui.width=640;ui.height=1136;ui.position();
        open();ui.press("Дата");ui.peek();request();
        deliver(file("Vintage.ttf",ttf()));
        assertNotNull(custom());ui.press("Часы");ui.peek();ui.press("Моноширинный");ui.shot("fontSmall");
        ui.press("Применить");ui.peek();h.closePanel();ui.position();
        assertEquals(1,h.dial.getLineCount());assertEquals(1,h.date.getLineCount());
        assertTrue(h.dial.getPaint().measureText(h.dial.getText().toString())<=h.dial.getWidth());
        assertTrue(h.dial.getBottom()<=h.date.getTop());
    }
}
