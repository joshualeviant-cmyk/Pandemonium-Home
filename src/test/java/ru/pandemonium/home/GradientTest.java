package ru.pandemonium.home;

import android.graphics.*;
import android.graphics.drawable.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import java.util.Arrays;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.android.controller.ActivityController;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="ru-rRU-w360dp-h802dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class GradientTest {
    final RoseTest ui=new RoseTest();
    Home h;
    ActivityController<Home> controller;
    final int[] ocean={0xfffff8de,0xff64fff2,0xff421055,0xff0b2e63};
    @Before public void init(){
        RuntimeEnvironment.getApplication().getSharedPreferences("desk",0).edit().clear().commit();
        SystemClock.setCurrentTimeMillis(new java.util.GregorianCalendar(2026,11,31,12,6,0).getTimeInMillis());
        start();
    }
    void start(){
        controller=Robolectric.buildActivity(Home.class).setup();
        h=ui.h=controller.get();Ready.await(h);ui.position();
    }
    @After public void finish(){controller.pause().stop().destroy();}
    IconGradient custom(){return new IconGradient(ocean,IconGradient.START,1,true);}
    Bitmap icon(int cell){return render(((ImageView)h.cells[cell].getChildAt(0)).getDrawable());}
    Bitmap render(Drawable d){
        Bitmap out=Bitmap.createBitmap(112,112,Bitmap.Config.ARGB_8888);
        Rect old=d.copyBounds();d.setBounds(0,0,112,112);d.draw(new Canvas(out));d.setBounds(old);
        return out;
    }

    @Test public void horizontalAndReversedRamps(){
        IconGradient.Artwork shape=new IconGradient.Artwork(new ColorDrawable(Color.WHITE),25);
        Bitmap row=shape.render(new IconGradient(ocean,IconGradient.START,0,false));
        assertEquals(ocean[0],row.getPixel(0,12));assertEquals(ocean[1],row.getPixel(24,12));
        assertNotEquals(ocean[0],row.getPixel(12,12));assertNotEquals(ocean[1],row.getPixel(12,12));
        shape.render(new IconGradient(ocean,IconGradient.START,4,false));
        assertEquals(ocean[0],row.getPixel(24,12));assertEquals(ocean[1],row.getPixel(0,12));
        IconGradient.Artwork black=new IconGradient.Artwork(new ColorDrawable(Color.BLACK),25);
        Bitmap vertical=black.render(new IconGradient(ocean,IconGradient.START,2,false));
        assertEquals(ocean[2],vertical.getPixel(12,0));assertEquals(ocean[3],vertical.getPixel(12,24));
    }
    @Test public void landscapeWallpaperSamplesVisibleCenter(){
        Bitmap landscape=Bitmap.createBitmap(900,400,Bitmap.Config.ARGB_8888);
        landscape.eraseColor(Color.RED);Paint center=new Paint();center.setColor(Color.CYAN);
        new Canvas(landscape).drawRect(350,0,550,400,center);
        GradientEditor g=new GradientEditor(h,landscape);
        for(int color:g.colors)assertEquals(Color.CYAN,color);
    }
    @Test public void editorAndRestore()throws Exception{
        h.wallpapers.select(WallpaperStore.BUILT_IN[8]);Ready.await(h);
        String before=h.board.encode();
        Bitmap original=icon(0),dock=icon(8),folder=icon(7);
        h.options();ui.peek();Ready.await(h);
        ui.press("Градиент значков");
        ui.shot("gradient");
        ui.press("Применить");ui.peek();Ready.await(h);
        assertNotNull(h.icons.gradient);
        int[] saved=h.icons.gradient.colors();
        assertFalse(icon(0).sameAs(original));assertFalse(icon(8).sameAs(dock));assertFalse(icon(7).sameAs(folder));
        ui.shot("gradientSettings");
        h.closePanel();HomeTest.draw(h,"gradientHome.png",720,1604);
        assertEquals(before,h.board.encode());
        finish();start();
        assertArrayEquals(saved,h.icons.gradient.colors());assertEquals("wings",h.wallpapers.current());
        h.options();ui.press("Градиент значков");ui.peek();ui.press("Сбросить");ui.peek();
        assertNull(h.icons.gradient);assertNull(IconGradient.read(h.prefs));assertTrue(icon(0).sameAs(original));
    }

    void send(View sampler,int action,float x,float y){
        long t=SystemClock.uptimeMillis();
        MotionEvent e=MotionEvent.obtain(t,t,action,sampler.getWidth()*x,sampler.getHeight()*y,0);
        assertTrue(sampler.dispatchTouchEvent(e));e.recycle();
    }
    @Test public void dragFourStopsAndCancel()throws Exception{
        Bitmap picture=Bitmap.createBitmap(720,1604,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(picture);Paint paint=new Paint();
        paint.setShader(new LinearGradient(0,0,720,1604,Color.YELLOW,Color.BLUE,Shader.TileMode.CLAMP));
        c.drawPaint(paint);
        GradientEditor g=new GradientEditor(h,picture);
        g.open();ui.peek();
        for(int i=0;i<4;i++){
            float x=g.points[i*2],y=g.points[i*2+1];
            int old=g.colors[i];
            send(g.sampler,0,x,y);send(g.sampler,2,.50f,.15f);send(g.sampler,3,.50f,.15f);
            assertEquals(old,g.colors[i]);assertEquals(x,g.points[i*2],.0001f);
            float tx=i%2==0?.2f:.8f,ty=i<2?.2f:.9f;
            send(g.sampler,0,x,y);send(g.sampler,2,tx,ty);send(g.sampler,1,tx,ty);
            assertEquals(tx,g.points[2*i],.001f);assertEquals(ty,g.points[2*i+1],.001f);
            assertNotEquals(old,g.colors[i]);
        }
        assertNull(h.icons.gradient);
        ui.press("↘   45°");assertEquals(2,g.draft.angle);
        ui.press("Автоконтраст");assertFalse(g.draft.contrast);
        ui.peek().onBackPressed();ui.peek();
        assertNull(h.icons.gradient);assertNull(IconGradient.read(h.prefs));
    }

    @Test public void cacheAndOtherStyles(){
        FluidTest f=new FluidTest();f.h=h;Home.App unknown=f.demo("org.example.custom","Example");
        Bitmap app=render(h.icons.themed(null,unknown,false));
        Catalog.Entry e=Catalog.key("camera");
        Bitmap pink=render(h.icons.themed(e,null,true,1)),normal=render(h.icons.themed(e,null,true,2));
        ImageView row=new ImageView(h);
        h.icons.thumbnail(row,e,null,96);Ready.await(h);
        Bitmap oldThumb=render(row.getDrawable());Object tag=row.getTag();
        h.icons.applyGradient(custom());
        h.icons.thumbnail(row,e,null,96);Ready.await(h);
        assertNotEquals(tag,row.getTag());assertFalse(render(row.getDrawable()).sameAs(oldThumb));
        Bitmap colored=render(h.icons.themed(null,unknown,false));
        assertFalse(colored.sameAs(app));assertEquals(0,Color.alpha(colored.getPixel(0,0)));
        assertTrue(pink.sameAs(render(h.icons.themed(e,null,true,1))));
        assertTrue(normal.sameAs(render(h.icons.themed(e,null,true,2))));
        h.prefs.edit().putInt("iconMode",1).apply();h.bind();
        assertTrue(render(h.icons.themed(e,null,true)).sameAs(pink));
        h.prefs.edit().putInt("iconMode",0).apply();h.bind();
        assertFalse(render(h.icons.themed(e,null,true)).sameAs(normal));
    }
    @Test public void adjustColorByHand()throws Exception{
        GradientEditor g=new GradientEditor(h,((BitmapDrawable)h.wall.getDrawable()).getBitmap());
        g.open();ui.peek();int initial=g.colors[0];
        ui.press("1");RoseSheet picker=ui.shot("gradientColor");
        ui.press("Отмена");ui.peek();assertEquals(initial,g.colors[0]);
        ui.press("1");picker=ui.peek();
        View slider=ui.find(picker.stage,"Яркость цвета");
        assertNotNull(slider);
        send(slider,0,.22f,.5f);send(slider,2,.27f,.5f);send(slider,1,.27f,.5f);
        ui.press("Выбрать");ui.peek();assertNotEquals(initial,g.colors[0]);
        assertNull(h.icons.gradient);ui.press("Применить");assertArrayEquals(g.colors,h.icons.gradient.colors());
    }

    @Test @Config(sdk=26,qualifiers="ru-rRU-w320dp-h568dp-xhdpi") public void compactAndContrast()throws Exception{
        int[] same=new int[4];Arrays.fill(same,0xff404040);
        IconGradient g=new IconGradient(same,IconGradient.START,7,true);
        assertTrue(IconGradient.luma(g.ink(0))-IconGradient.luma(g.base(0))>115);
        ui.width=640;ui.height=1136;ui.position();
        h.options();ui.peek();ui.press("Градиент значков");
        RoseSheet sheet=ui.shot("gradientSmall");assertTrue(sheet.getButton(-1).isShown());
        View sampler=ui.find(sheet.stage,"Обои. Перемещай точки для выбора цвета.");
        assertNotNull(sampler);
        Rect bounds=new Rect(0,0,sampler.getWidth(),sampler.getHeight());
        sheet.scroll.offsetDescendantRectToMyCoords(sampler,bounds);
        assertTrue(bounds.toString(),bounds.top>=0&&bounds.bottom<=sheet.scroll.getHeight());
        sheet.getButton(-1).performClick();assertNotNull(h.icons.gradient);
    }
}
