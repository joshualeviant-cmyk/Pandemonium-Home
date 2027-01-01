package ru.pandemonium.home;

import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import java.util.GregorianCalendar;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import org.robolectric.*;
import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="ru-rRU-w360dp-h802dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PinkGradientTest {
    private final GradientTest suite=new GradientTest();
    private final RoseTest ui=suite.ui;
    private Home h;
    private final int[] dusk={0xff361b70,0xff83215a,0xff8ff8ff,0xffffa7e3};
    private IconGradient palette(){return new IconGradient(dusk,IconGradient.START,1,false);}
    @Before public void init(){
        RuntimeEnvironment.getApplication().getSharedPreferences("desk",0).edit().clear()
            .putString("wallpaper","wings").commit();
        SystemClock.setCurrentTimeMillis(new GregorianCalendar(2027,0,1,22,9,0).getTimeInMillis());
        start();
    }
    void start(){suite.start();h=suite.h;}
    @After public void close(){suite.finish();}
    void style(int mode){
        ui.press("Стиль значков");RoseSheet choices=ui.peek();
        choices.list.performItemClick(null,mode,mode);ui.peek();
        assertEquals(mode,h.icons.style());
    }
    @Test public void twoPalettesAndLinkedWindows()throws Exception{
        IconGradient.save(h.prefs,suite.custom());close();start();
        String board=h.board.encode();
        Bitmap original=suite.icon(8);
        h.fonts.apply(new String[]{"dial","rose","rose","rose"});
        h.options();ui.peek();style(1);
        assertNull(h.icons.palette(1));
        Bitmap first=suite.icon(0),dock=suite.icon(8),folder=suite.icon(7);
        ui.press("Градиент значков");ui.peek();
        ui.press("↘   45°");ui.press("Автоконтраст");ui.press("Применить");ui.peek();
        IconGradient chosen=h.icons.palette(1);
        assertFalse(chosen.contrast);assertEquals(2,chosen.angle);
        assertSame(chosen,h.windows.source);
        assertFalse(first.sameAs(suite.icon(0)));assertFalse(dock.sameAs(suite.icon(8)));
        assertFalse(folder.sameAs(suite.icon(7)));
        assertArrayEquals(suite.ocean,h.icons.palette(0).colors());
        close();start();
        assertArrayEquals(chosen.colors(),h.icons.palette(1).colors());
        assertEquals(2,h.icons.palette(1).angle);assertFalse(h.icons.palette(1).contrast);
        assertSame(h.icons.palette(1),h.windows.source);
        h.options();ui.peek();style(0);
        assertTrue(original.sameAs(suite.icon(8)));assertSame(h.icons.palette(0),h.windows.source);
        style(1);ui.press("Градиент значков");ui.peek();ui.press("Сбросить");ui.peek();
        assertNull(h.icons.palette(1));assertNull(h.windows.source);
        assertTrue(first.sameAs(suite.icon(0)));assertTrue(dock.sameAs(suite.icon(8)));
        assertTrue(folder.sameAs(suite.icon(7)));
        assertArrayEquals(suite.ocean,h.icons.palette(0).colors());
        assertEquals(board,h.board.encode());
    }
    @Test public void previewRecolorAndCancel()throws Exception{
        h.icons.changeStyle(1);h.icons.applyGradient(palette());
        h.fonts.apply(new String[]{"dial","rose","rose","rose"});
        h.options();ui.shot("pinkSettings");ui.press("Стиль значков");ui.shot("pinkStyles");
        ui.peek().onBackPressed();ui.peek();ui.press("Градиент значков");ui.shot("pinkEditor");
        ui.press("1");View slider=ui.find(ui.peek().stage,"Яркость цвета");
        suite.send(slider,0,.4f,.5f);suite.send(slider,1,.75f,.5f);
        ui.press("Выбрать");ui.peek();ui.press("С обоев");ui.peek().onBackPressed();ui.peek();
        assertArrayEquals(dusk,h.icons.palette(1).colors());
        ui.press("Градиент окон");assertTrue(ui.find(ui.shot("pinkLinked").stage,"Как у значков").isSelected());
        h.closePanel();HomeTest.draw(h,"pinkHome.png",720,1604);
        IconGradient window=suite.custom();
        WindowTheme.apply(h,WindowTheme.CUSTOM,window);
        h.icons.changeStyle(0);h.icons.applyGradient(suite.custom());h.icons.applyGradient(null);
        assertArrayEquals(dusk,h.icons.palette(1).colors());
        assertArrayEquals(window.colors(),h.windows.source.colors());
        h.icons.changeStyle(2);h.options();assertNull(ui.find(ui.peek().stage,"Градиент значков"));
        assertArrayEquals(window.colors(),h.windows.source.colors());
    }
    @Test public void pinkMaskUsesInkAndTileIndependently(){
        int n=9;
        Bitmap source=Bitmap.createBitmap(n,n,Bitmap.Config.ARGB_8888);
        source.eraseColor(IconGradient.PINK_BASE);
        for(int x=0;x<n;x++)source.setPixel(x,4,IconGradient.PINK_INK);
        source.setPixel(0,0,Color.TRANSPARENT);
        IconGradient.Artwork mask=new IconGradient.Artwork(new BitmapDrawable(h.getResources(),source),n,true);
        Bitmap result=mask.render(new IconGradient(dusk,IconGradient.START,0,false));
        assertEquals(dusk[0],result.getPixel(0,4));assertEquals(dusk[1],result.getPixel(8,4));
        assertEquals(dusk[2],result.getPixel(0,6));assertEquals(dusk[3],result.getPixel(8,6));
        assertEquals(0,Color.alpha(result.getPixel(0,0)));
        mask.render(new IconGradient(dusk,IconGradient.START,4,false));
        assertEquals(dusk[1],result.getPixel(0,4));assertEquals(dusk[2],result.getPixel(8,6));
    }
    @Test public void allPinkAssetsRetainTheirSilhouette(){
        int n=64;
        int[] before=new int[n*n],after=new int[n*n];
        IconGradient colors=palette();
        for(Catalog.Entry e:Catalog.ALL){
            IconGradient.Artwork art=new IconGradient.Artwork(h.getDrawable(e.pink),n,true);
            art.bitmap.getPixels(before,0,n,0,0,n,n);
            art.render(colors).getPixels(after,0,n,0,0,n,n);
            boolean changed=false;
            for(int i=0;i<before.length;i++){
                if(Color.alpha(before[i])!=Color.alpha(after[i]))fail("Alpha changed for "+e.key);
                if(before[i]!=after[i]&&Color.alpha(before[i])==255)changed=true;
            }
            assertTrue(e.key,changed);
        }
    }
    private Home.App demo(String name,int color){
        ResolveInfo r=new ResolveInfo(){
            @Override public Drawable loadIcon(PackageManager pm){return new ColorDrawable(color);}
        };
        r.activityInfo=new ActivityInfo();r.activityInfo.name="sample."+name;r.activityInfo.packageName="sample";
        r.activityInfo.applicationInfo=new ApplicationInfo();r.activityInfo.applicationInfo.packageName="sample";
        r.nonLocalizedLabel=name;return new Home.App(r,h.getPackageManager());
    }
    private Bitmap thumbnail(Catalog.Entry e,Home.App app){
        ImageView row=new ImageView(h);
        h.icons.thumbnail(row,e,app,100);Ready.await(h);return suite.render(row.getDrawable());
    }
    @Test public void cacheKeepsActivityAndCatalogArtworkSeparate()throws Exception{
        Home.App a=demo("One",Color.BLACK),b=demo("Two",Color.WHITE);
        Catalog.Entry e=Catalog.key("camera");
        Bitmap raw=suite.render(h.icons.themed(e,a,false,2));
        h.icons.applyGradient(suite.custom());h.icons.changeStyle(1);
        Bitmap plain=thumbnail(e,a);
        h.icons.applyGradient(palette());
        Bitmap cell=thumbnail(e,a),other=thumbnail(e,b),catalog=thumbnail(e,null);
        assertFalse(cell.sameAs(plain));assertFalse(cell.sameAs(other));
        assertTrue(Color.red(cell.getPixel(50,50))<Color.red(other.getPixel(50,50)));
        assertFalse(catalog.sameAs(cell));assertFalse(catalog.sameAs(other));
        assertTrue(catalog.sameAs(thumbnail(e,null)));
        assertFalse(suite.render(h.icons.themed(e,null,true,0)).sameAs(suite.render(h.icons.themed(e,null,true,1))));
        assertTrue(raw.sameAs(suite.render(h.icons.themed(e,a,false,2))));
        assertEquals(Color.alpha(cell.getPixel(0,0)),0);
        assertFalse(thumbnail(null,a).sameAs(thumbnail(null,b)));
        h.icons.applyGradient(null);assertTrue(plain.sameAs(thumbnail(e,a)));
        Bitmap own=Bitmap.createBitmap(64,64,Bitmap.Config.ARGB_8888);own.eraseColor(Color.GREEN);
        h.customIcons.assign(a,h.customIcons.write(own),own);
        h.icons.applyGradient(palette());assertEquals(Color.GREEN,thumbnail(e,a).getPixel(50,50));
        assertEquals(Color.GREEN,suite.render(h.icons.themed(e,a,true,1)).getPixel(50,50));
        h.customIcons.assign(a,null,null);Ready.await(h);
    }
    @Test @Config(sdk=26,qualifiers="ru-rRU-w320dp-h568dp-xhdpi")
    public void wallpaperSamplesAndCompactEditor()throws Exception{
        ui.width=640;ui.height=1136;ui.position();h.icons.changeStyle(1);
        Bitmap photo=Bitmap.createBitmap(320,568,Bitmap.Config.ARGB_8888);
        photo.eraseColor(Color.WHITE);Paint black=new Paint();black.setColor(Color.BLACK);
        new Canvas(photo).drawRect(0,286,320,568,black);
        GradientEditor editor=new GradientEditor(h,photo);
        assertTrue(IconGradient.luma(editor.colors[0])<IconGradient.luma(editor.colors[2]));
        editor.open();ui.peek();
        suite.send(editor.sampler,0,editor.points[0],editor.points[1]);
        suite.send(editor.sampler,2,.17f,.71f);suite.send(editor.sampler,1,.17f,.71f);
        ui.press("Применить");ui.peek();
        assertEquals(.17f,h.icons.palette(1).positions()[0],.001f);
        h.icons.applyGradient(palette());h.options();ui.peek();
        ui.press("Градиент значков");RoseSheet sheet=ui.shot("pinkSmall");
        assertTrue(sheet.getButton(-1).isShown());
        View v=ui.find(sheet.stage,"Обои. Перемещай точки для выбора цвета.");
        Rect rect=new Rect(0,0,v.getWidth(),v.getHeight());sheet.scroll.offsetDescendantRectToMyCoords(v,rect);
        assertTrue(rect.top>=0&&rect.bottom<=sheet.scroll.getHeight());
        View toggle=ui.find(sheet.stage,"Автоконтраст");
        rect.set(0,0,toggle.getWidth(),toggle.getHeight());
        sheet.scroll.offsetDescendantRectToMyCoords(toggle,rect);
        assertTrue(rect+" in "+sheet.scroll.getHeight(),rect.top>=0&&rect.bottom<=sheet.scroll.getHeight());
    }
}
