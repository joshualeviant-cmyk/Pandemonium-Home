package ru.pandemonium.home;

import android.graphics.*;
import android.graphics.drawable.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.android.controller.ActivityController;
import static ru.pandemonium.home.WindowTheme.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="ru-rRU-w360dp-h802dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class WindowThemeTest {
    final RoseTest ui=new RoseTest();
    Home h;
    ActivityController<Home> activity;
    final int[] lagoon={0xff8effec,0xff8bc4ff,0xff04444c,0xff100c31};
    final int[] dusk={0xffb5caff,0xffffaae4,0xff17235f,0xff561238};
    IconGradient palette(int[] c,int angle){return new IconGradient(c,IconGradient.START,angle,false);}
    @Before public void init(){
        RuntimeEnvironment.getApplication().getSharedPreferences("desk",0).edit().clear()
            .putString("wallpaper","wings").commit();
        SystemClock.setCurrentTimeMillis(new GregorianCalendar(2026,11,31,20,4,0).getTimeInMillis());
        start();
    }
    void start(){
        activity=Robolectric.buildActivity(Home.class).setup();
        h=ui.h=activity.get();Ready.await(h);ui.position();
    }
    @After public void stop(){activity.pause().stop().destroy();}
    void open(){
        h.dial.performClick();ui.peek();ui.press("Градиент окон");ui.peek();
    }
    @Test public void existingIconsFollowThroughSettings()throws Exception{
        assertNull(h.windows.source);
        IconGradient.save(h.prefs,palette(lagoon,1));
        stop();start();
        assertSame(h.icons.gradient,h.windows.source);
        h.dial.performClick();RoseSheet prefs=ui.shot("windowsLinked");
        assertSame(h.windows,prefs.panel.colors);
        assertEquals(h.windows.accent,((TextView)ui.find(prefs.stage,"Обои")).getCurrentTextColor());
        assertEquals(h.windows.dark,((TextView)ui.find(prefs.stage,"Оформление")).getCurrentTextColor());
        ui.press("Рабочий стол");ui.shot("windowsDesktop");
        ui.press("Как пользоваться");assertSame(h.windows,ui.peek().panel.colors);
        ui.peek().onBackPressed();ui.peek();ui.press("Оформление");ui.press("Шрифты");
        assertSame(h.windows,ui.shot("windowsFonts").panel.colors);
        ui.peek().onBackPressed();ui.peek();ui.press("Градиент окон");
        assertTrue(ui.find(ui.shot("windowsSync").stage,"Как у значков").isSelected());
        ui.press("Применить");ui.peek();
        h.icons.applyGradient(palette(dusk,3));
        assertArrayEquals(dusk,h.windows.source.colors());assertEquals(3,h.windows.source.angle);
        h.icons.applyGradient(null);assertNull(h.windows.source);
        stop();start();open();
        assertTrue(ui.find(ui.peek().stage,"Как у значков").isSelected());
    }
    @Test public void separateAndRestore()throws Exception{
        h.icons.applyGradient(palette(lagoon,1));
        String board=h.board.encode();
        h.fonts.apply(new String[]{"dial","rose","rose","rose"});
        WindowTheme.apply(h,CUSTOM,palette(dusk,1));
        open();
        assertTrue(ui.find(ui.peek().stage,"Свой").isSelected());
        RoseSheet editor=ui.shot("windowsEditor");
        assertArrayEquals(dusk,editor.panel.colors.source.colors());
        ui.press("↘   45°");assertEquals(2,editor.panel.colors.source.angle);
        assertEquals(1,h.windows.source.angle);
        ui.press("Как у значков");assertArrayEquals(lagoon,ui.peek().panel.colors.source.colors());
        ui.press("Свой");assertEquals(2,ui.peek().panel.colors.source.angle);
        ui.press("Применить");ui.shot("windowsCustom");
        assertEquals(CUSTOM,h.windows.mode);assertEquals(2,h.windows.source.angle);
        assertArrayEquals(lagoon,h.icons.gradient.colors());assertEquals(board,h.board.encode());
        stop();start();
        assertEquals(2,h.windows.source.angle);
        assertArrayEquals(dusk,h.windows.source.colors());assertEquals("rose",h.fonts.active[Fonts.MENU]);
        h.icons.applyGradient(null);assertArrayEquals(dusk,h.windows.source.colors());
        h.icons.applyGradient(palette(lagoon,0));
        open();ui.press("Сбросить");ui.peek();
        assertEquals(CLASSIC,h.windows.mode);assertNull(h.windows.source);
        assertArrayEquals(lagoon,h.icons.gradient.colors());
        stop();start();assertNull(h.windows.source);
        open();ui.press("Как у значков");ui.peek();ui.press("Применить");ui.peek();
        assertSame(h.icons.gradient,h.windows.source);
    }
    @Test public void dragCancelManualAndApply()throws Exception{
        h.prefs.edit().putInt("iconMode",2).apply();
        h.options();RoseSheet settings=ui.peek();
        assertNull(ui.find(settings.stage,"Градиент значков"));ui.press("Градиент окон");
        RoseSheet editor=ui.peek();
        GradientEditor.Sampler image=(GradientEditor.Sampler)ui.find(editor.stage,"Обои. Перемещай точки для выбора цвета.");
        assertNotNull(image);
        IconGradient before=editor.panel.colors.source;
        GradientTest events=new GradientTest();
        events.send(image,0,before.positions()[0],before.positions()[1]);
        events.send(image,2,.26f,.13f);events.send(image,1,.26f,.13f);
        assertEquals(.26f,editor.panel.colors.source.positions()[0],.001f);
        assertNotEquals(before.colors()[0],editor.panel.colors.source.colors()[0]);
        assertNull(h.windows.source);
        editor.onBackPressed();ui.peek();assertNull(h.windows.source);
        ui.press("Градиент окон");ui.peek();ui.press("4");
        RoseSheet picker=ui.peek();
        View slider=ui.find(picker.stage,"Яркость цвета");
        events.send(slider,0,.8f,.5f);events.send(slider,1,.92f,.5f);
        ui.press("Выбрать");RoseSheet draft=ui.peek();
        int[] picked=draft.panel.colors.source.colors();
        assertNotEquals(before.colors()[3],picked[3]);
        assertNull(h.windows.source);ui.press("Применить");ui.peek();
        assertArrayEquals(picked,h.windows.source.colors());
        assertNull(h.icons.gradient);assertEquals(2,h.icons.style());
        open();ui.press("С обоев");assertArrayEquals(before.colors(),ui.peek().panel.colors.source.colors());
        ui.peek().onBackPressed();ui.peek();assertArrayEquals(picked,h.windows.source.colors());
    }
    @Test public void orientationAndContrast(){
        Set<GradientDrawable.Orientation> directions=new HashSet<>();
        for(int i=0;i<8;i++){
            WindowTheme w=new WindowTheme(CUSTOM,palette(dusk,i));
            directions.add(w.background().getOrientation());
            assertEquals(w.direction,w.button(h,12).getOrientation());
            GradientDrawable background=w.background();
            Bitmap pixels=Bitmap.createBitmap(64,64,Bitmap.Config.ARGB_8888);
            background.setBounds(0,0,64,64);background.draw(new Canvas(pixels));
            int[] x={2,2,32,61,61,61,32,2},y={32,2,2,2,32,61,61,61};
            assertTrue(Color.red(pixels.getPixel(x[i],y[i]))<Color.red(pixels.getPixel(63-x[i],63-y[i])));
        }
        assertEquals(8,directions.size());
        for(int c:new int[]{Color.WHITE,Color.BLACK,Color.GREEN,Color.RED,Color.BLUE,Color.YELLOW,0xff686868}){
            WindowTheme w=new WindowTheme(CUSTOM,palette(new int[]{c,c,c,c},0));
            assertTrue(ratio(w.paper,w.start)>4.5);
            assertTrue(ratio(w.accent,w.end)>4.5);
            assertTrue(ratio(w.accentStart,w.dark)>4.5);
            assertTrue(ratio(w.accentEnd,w.dark)>4.5);
        }
    }
    double ratio(int light,int dark){
        return (Color.luminance(light)+.05)/(Color.luminance(dark)+.05);
    }
    @Test @Config(sdk=26,qualifiers="ru-rRU-w320dp-h568dp-xhdpi")
    public void compact()throws Exception{
        ui.width=640;ui.height=1136;ui.position();open();
        RoseSheet sheet=ui.shot("windowsSmall");
        View sampler=ui.find(sheet.stage,"Обои. Перемещай точки для выбора цвета.");
        Rect r=new Rect(0,0,sampler.getWidth(),sampler.getHeight());
        sheet.scroll.offsetDescendantRectToMyCoords(sampler,r);
        assertTrue(r.toString(),r.top>=0&&r.bottom<=sheet.scroll.getHeight());
        ui.press("Применить");ui.peek();
        assertEquals(CUSTOM,h.windows.mode);assertNull(h.icons.gradient);
    }
}
