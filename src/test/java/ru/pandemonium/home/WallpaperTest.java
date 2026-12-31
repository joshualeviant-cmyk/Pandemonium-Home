package ru.pandemonium.home;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.BitmapDrawable;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Looper;
import android.view.View;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
import java.io.*;
import java.nio.file.Files;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;
import static ru.pandemonium.home.WallpaperStore.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="ru-rRU-w360dp-h802dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class WallpaperTest {
    Home h;
    ActivityController<Home> activity;
    Context app;
    @Before public void init(){
        app=RuntimeEnvironment.getApplication();
        app.getSharedPreferences("desk",0).edit().clear().putBoolean("door",true).commit();
        android.os.SystemClock.setCurrentTimeMillis(new java.util.GregorianCalendar(2026,11,30,22,22,0).getTimeInMillis());
        start();
    }
    void start(){
        activity=Robolectric.buildActivity(Home.class).setup();
        h=activity.get();Ready.await(h);
    }
    @After public void destroy(){activity.pause().stop().destroy();}
    void settle() throws Exception {
        h.wallpapers.imports.submit(()->{}).get(10,TimeUnit.SECONDS);
        for(int i=0;i<3;i++)Ready.await(h);
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(200,TimeUnit.MILLISECONDS);
        Ready.await(h);
    }
    Uri pick(String name,byte[] bytes){
        Uri uri=Uri.parse("content://example.images/"+name);
        Shadows.shadowOf(h.getContentResolver()).registerInputStreamSupplier(uri,()->new ByteArrayInputStream(bytes));
        return uri;
    }
    byte[] photo(int color){
        Bitmap b=Bitmap.createBitmap(120,180,Bitmap.Config.ARGB_8888);
        b.eraseColor(color);
        ByteArrayOutputStream buffer=new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.JPEG,98,buffer);b.recycle();
        return buffer.toByteArray();
    }
    void deliver(Intent intent) throws Exception {
        h.onActivityResult(Wallpapers.PICK,Activity.RESULT_OK,intent);settle();
        assertFalse(h.wallpapers.busy);
    }
    Bitmap image(){return ((BitmapDrawable)h.wall.getDrawable()).getBitmap();}

    @Test public void previousSettingsAndAllBuiltIns() throws Exception {
        assertEquals("door",h.wallpapers.current());
        assertEquals(10,h.wallpapers.items.size());
        String board=h.board.encode();
        h.dial.performClick();settle();
        WallpaperStrip strip=h.wallpapers.strip;
        assertEquals(View.GONE,strip.remove.getVisibility());
        assertTrue(strip.tiles.getChildAt(1).isSelected());
        for(int i=0;i<BUILT_IN.length;i++){
            Item item=BUILT_IN[i];
            Bitmap preview=h.wallpapers.store.read(item,true);
            assertNotNull(item.key,preview);preview.recycle();
            strip.tiles.getChildAt(i).performClick();settle();
            assertEquals(item.key,h.wallpapers.current());
            assertTrue(strip.tiles.getChildAt(i).isSelected());
            assertTrue(image().getHeight()>image().getWidth());
            if(i==2||i==5)HomeTest.draw(h,item.key+".png",720,1604);
        }
        assertEquals(board,h.board.encode());
        destroy();start();
        assertEquals("snow",h.wallpapers.current());
        assertNotNull(h.wall.getDrawable());
    }

    @Test public void pickerCancelAndBadInputKeepPreviousWallpaper() throws Exception {
        h.options();settle();
        h.wallpapers.strip.add.performClick();
        Intent request=Shadows.shadowOf(h).getNextStartedActivity();
        assertEquals(Intent.ACTION_OPEN_DOCUMENT,request.getAction());
        assertEquals("image/*",request.getType());
        assertTrue(request.hasCategory(Intent.CATEGORY_OPENABLE));
        assertTrue(request.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE,false));
        Bitmap before=image();
        h.onActivityResult(Wallpapers.PICK,Activity.RESULT_CANCELED,null);
        deliver(null);
        deliver(new Intent().setData(Uri.parse("file:///no-access.jpg")));
        deliver(new Intent().setData(pick("broken",new byte[]{2,5,6})));
        assertSame(before,image());assertEquals("door",h.wallpapers.current());
        assertEquals(BUILT_IN.length,h.wallpapers.store.list().size());
    }

    @Test public void importSeveralThenRestartAndRemoveWithConfirmation() throws Exception {
        String board=h.board.encode();
        Uri red=pick("red",photo(Color.RED));
        Uri blue=pick("blue",photo(Color.BLUE));
        ClipData clip=ClipData.newRawUri("first",red);
        clip.addItem(new ClipData.Item(pick("broken",new byte[0])));
        clip.addItem(new ClipData.Item(blue));
        Intent result=new Intent().setData(red);
        result.setClipData(clip);
        h.options();settle();deliver(result);
        assertEquals(BUILT_IN.length+2,h.wallpapers.items.size());
        assertEquals("photo_1",h.wallpapers.current());
        assertTrue(Color.red(image().getPixel(60,90))>230);
        h.wallpapers.strip.tiles.getChildAt(0).performClick();settle();
        Item selected=h.wallpapers.items.get(0);
        assertTrue(selected.file.isFile());
        assertTrue(Color.blue(image().getPixel(60,90))>230);
        destroy();start();
        assertEquals(selected.key,h.wallpapers.current());
        assertTrue(Color.blue(image().getPixel(60,90))>230);
        h.options();settle();
        assertTrue(h.wallpapers.strip.remove.isShown());
        h.wallpapers.strip.remove.performClick();
        ((RoseSheet)h.overlay).getButton(-2).performClick();settle();
        assertTrue(selected.file.exists());
        h.wallpapers.strip.remove.performClick();
        ((RoseSheet)h.overlay).getButton(-1).performClick();settle();
        assertFalse(selected.file.exists());
        assertEquals("bar",h.wallpapers.current());
        assertEquals(BUILT_IN.length+1,h.wallpapers.items.size());
        assertEquals(board,h.board.encode());
        try(InputStream in=h.getContentResolver().openInputStream(blue)){
            assertNotNull(BitmapFactory.decodeStream(in));
        }
    }

    @Test public void orientationAndMissingFileFallback() throws Exception {
        File original=new File(app.getCacheDir(),"source.jpg");
        Files.write(original.toPath(),photo(Color.GREEN));
        ExifInterface exif=new ExifInterface(original.getPath());
        exif.setAttribute(ExifInterface.TAG_ORIENTATION,"6");exif.saveAttributes();
        deliver(new Intent().setData(pick("camera",Files.readAllBytes(original.toPath()))));
        assertEquals(180,image().getWidth());assertEquals(120,image().getHeight());
        assertTrue(original.isFile());
        assertTrue(h.wallpapers.items.get(0).file.delete());
        destroy();start();settle();
        assertEquals("bar",h.wallpapers.current());assertNotNull(h.wall.getDrawable());
    }

    @Test @Config(sdk=26) public void pngOnAndroidEight() throws Exception {
        Bitmap photo=Bitmap.createBitmap(104,220,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(photo);
        Paint ink=new Paint();ink.setColor(Color.MAGENTA);
        canvas.drawRect(0,0,104,110,ink);
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        photo.compress(Bitmap.CompressFormat.PNG,100,out);photo.recycle();
        h.options();settle();
        deliver(new Intent().setData(pick("transparent",out.toByteArray())));
        assertEquals("photo_1",h.wallpapers.current());
        assertTrue(Color.red(image().getPixel(50,20))>220);
        assertTrue(Color.red(image().getPixel(50,190))<60);
        assertNotNull(h.wallpapers.strip);
        assertTrue(h.wallpapers.strip.tiles.getChildAt(0).isSelected());
    }

    @Test public void newerSelectionWinsAgainstPendingImport() throws Exception {
        h.onActivityResult(Wallpapers.PICK,Activity.RESULT_OK,new Intent().setData(pick("red",photo(Color.RED))));
        h.wallpapers.select(BUILT_IN[2]);h.wallpapers.select(BUILT_IN[3]);settle();
        assertEquals(BUILT_IN.length+1,h.wallpapers.items.size());
        assertEquals("masks",h.wallpapers.current());
        assertTrue(image().getHeight()>1000);
    }
}
