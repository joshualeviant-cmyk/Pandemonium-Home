package ru.pandemonium.home;

import android.app.Activity;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="ru-rRU-w360dp-h802dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class CustomIconTest {
    static final String TG="org.telegram.messenger";
    final AppActionsTest ui=new AppActionsTest();
    final GradientTest image=new GradientTest();
    Home h;
    Home.App telegram;

    @Before public void start(){
        SystemClock.setCurrentTimeMillis(new GregorianCalendar(2027,0,1,18,57,0).getTimeInMillis());
        ui.setup();h=ui.h;
        h.prefs.edit().putString("wallpaper","snow").apply();h.setWall();
        telegram=ui.telegram();
    }
    @After public void close(){ui.close();}
    Uri uri(byte[] data){
        Uri u=Uri.parse("content://icons/"+UUID.randomUUID());
        Shadows.shadowOf(h.getContentResolver()).registerInputStreamSupplier(u,()->new ByteArrayInputStream(data));
        return u;
    }
    byte[] encode(Bitmap b,Bitmap.CompressFormat type){
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        assertTrue(b.compress(type,100,out));return out.toByteArray();
    }
    Uri png(int color){
        Bitmap b=Bitmap.createBitmap(200,100,Bitmap.Config.ARGB_8888);
        Paint p=new Paint();p.setColor(color);
        new Canvas(b).drawCircle(100,50,45,p);
        return uri(encode(b,Bitmap.CompressFormat.PNG));
    }
    void choose(){
        ui.peek();ui.press("Выбрать файл");
        Intent intent=Shadows.shadowOf(h).getNextStartedActivity();
        assertEquals(Intent.ACTION_OPEN_DOCUMENT,intent.getAction());
        assertTrue(intent.hasCategory(Intent.CATEGORY_OPENABLE));
        assertEquals("image/*",intent.getType());
        assertFalse(intent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE,false));
    }
    void deliver(Uri uri){
        h.onActivityResult(IconEditor.PICK,uri==null?Activity.RESULT_CANCELED:Activity.RESULT_OK,
            uri==null?null:new Intent().setData(uri));ui.settle();ui.peek();
    }
    void edit(){
        h.edit(12);ui.choose("Свой значок");choose();
    }
    void apply(){
        ui.press("Применить");ui.settle();Ready.await(h);
    }
    Bitmap dock(){return image.render(((ImageView)h.cells[12].getChildAt(0)).getDrawable());}
    Bitmap row(Home.App a){
        ImageView v=new ImageView(h);
        h.icons.thumbnail(v,h.binding.resolve(a),a,96);Ready.await(h);
        return image.render(v.getDrawable());
    }
    ListView list(){
        LinearLayout box=(LinearLayout)((ViewGroup)h.overlay.findViewById(android.R.id.content)).getChildAt(0);
        ui.layout(box);Ready.await(h);ui.layout(box);
        return (ListView)box.getChildAt(3);
    }
    void restore(Bundle state){
        ui.close();
        ui.activity=Robolectric.buildActivity(Home.class).create(state).start().restoreInstanceState(state).resume().visible();
        h=ui.h=ui.activity.get();Ready.await(h);ui.position();telegram=h.bound[12];
    }
    @Test public void styleManagerSearchCropAndReset() throws Exception {
        ui.install("org.mozilla.firefox","Firefox");ui.install("com.android.chrome","Chrome");ui.settle();
        h.fonts.apply(new String[]{"dial","rose","rose","rose"});
        h.options();ui.peek();ui.press("Стиль значков");ui.shot("customStyles");
        ui.press("Свои значки");
        ListView list=list();assertEquals(3,list.getCount());
        LinearLayout box=(LinearLayout)list.getParent();
        ((EditText)box.getChildAt(2)).setText("tele");assertEquals(1,list.getCount());
        list.performItemClick(null,0,0);ui.shot("customChoose");choose();
        Bitmap picture=BitmapFactory.decodeResource(h.getResources(),R.drawable.thumb_wings);
        deliver(uri(encode(picture,Bitmap.CompressFormat.JPEG)));
        ui.press("Скруглить");
        SeekBar scale=(SeekBar)ui.find(ui.peek().stage,"Масштаб значка");
        scale.setProgress(33);
        View preview=ui.find(ui.peek().stage,"Предпросмотр значка. Перетащи изображение для кадрирования.");
        image.send(preview,0,.5f,.5f);image.send(preview,2,.48f,.64f);image.send(preview,1,.48f,.64f);
        ui.shot("customCrop");assertNull(h.customIcons.key(telegram));
        apply();assertEquals(1,list().getCount());
        String key=h.customIcons.key(telegram);assertNotNull(key);
        assertTrue(h.customIcons.file(key).isFile());assertEquals(256,h.customIcons.read(key).getWidth());
        assertEquals(0,Color.alpha(dock().getPixel(0,0)));
        ((EditText)((ViewGroup)list().getParent()).getChildAt(2)).setText("");
        assertEquals(telegram,list().getItemAtPosition(0));h.closePanel();
        HomeTest.draw(h,"customDesktop.png",720,1604);
        h.edit(12);ui.shot("customActions");ui.choose("Свой значок");ui.shot("customReset");
        ui.press("Сбросить");ui.settle();assertNull(h.customIcons.key(telegram));
        assertFalse(h.customIcons.file(key).exists());
    }
    @Test public void transparentCopiesCacheAndRestart(){
        h.assign(26,telegram);h.assign(145,telegram);
        h.board.at(145).art="key_gold";h.save();
        String board=h.board.encode();
        Bitmap before=dock(),mini=image.render(h.icons.preview(0)),oldRow=row(telegram);
        String label=h.caption(12);
        edit();deliver(png(Color.CYAN));ui.press("Целиком");apply();
        assertEquals(Color.CYAN,dock().getPixel(56,56));
        assertEquals(0,Color.alpha(dock().getPixel(56,5)));
        assertFalse(before.sameAs(dock()));assertFalse(mini.sameAs(image.render(h.icons.preview(0))));
        assertFalse(oldRow.sameAs(row(telegram)));
        for(int i:new int[]{26,145})assertTrue(dock().sameAs(image.render(h.iconAt(i))));
        assertEquals(board,h.board.encode());assertEquals(label,h.caption(12));
        h.icons.applyGradient(image.custom());
        for(int i:new int[]{0,1,2}){
            h.prefs.edit().putInt("iconMode",i).apply();h.bind();
            assertEquals(Color.CYAN,dock().getPixel(56,56));assertEquals(Color.CYAN,row(telegram).getPixel(56,56));
        }
        restore(new Bundle());
        assertEquals(Color.CYAN,dock().getPixel(56,56));
        assertEquals(board,h.board.encode());
        h.icons.applyGradient(null);h.prefs.edit().putInt("iconMode",0).apply();
        h.edit(12);ui.choose("Свой значок");ui.button(-2);
        assertTrue(before.sameAs(dock()));assertTrue(oldRow.sameAs(row(telegram)));
        assertEquals("key_gold",h.board.at(145).art);
    }
    @Test public void cancellationAndBadFilesPreservePrevious(){
        edit();deliver(png(Color.GREEN));apply();
        String old=h.customIcons.key(telegram);
        for(Uri u:new Uri[]{null,uri(new byte[]{1,2,3}),Uri.parse("file:///private.png"),png(Color.BLUE)}){
            edit();deliver(u);ui.peek().onBackPressed();ui.idle(100);
            assertEquals(old,h.customIcons.key(telegram));assertEquals(Color.GREEN,dock().getPixel(56,56));
        }
        edit();deliver(png(Color.BLUE));apply();
        assertNotEquals(old,h.customIcons.key(telegram));assertFalse(h.customIcons.file(old).exists());
        assertEquals(Color.BLUE,row(telegram).getPixel(56,56));
        File file=h.customIcons.file(h.customIcons.key(telegram));
        assertTrue(file.delete());restore(new Bundle());
        assertNotEquals(Color.BLUE,dock().getPixel(56,56));
    }
    @Test public void failedSecondPickKeepsDraftAndCrop(){
        edit();deliver(png(Color.RED));ui.press("Круг");
        SeekBar scale=(SeekBar)ui.find(ui.peek().stage,"Масштаб значка");
        View circle=ui.find(ui.peek().stage,"Круг");
        assertTrue(circle.isSelected());
        scale.setProgress(50);
        ui.press("Другой файл");deliver(uri(new byte[]{1,2,3}));
        assertSame(circle,ui.find(ui.peek().stage,"Круг"));assertTrue(circle.isSelected());
        assertSame(scale,ui.find(ui.peek().stage,"Масштаб значка"));
        assertEquals(50,scale.getProgress());
        assertTrue(ui.peek().getButton(-1).isEnabled());assertNull(h.customIcons.key(telegram));
        apply();assertEquals(Color.RED,dock().getPixel(56,56));
    }
    @Test public void webpHideAndShowAndPackageLossDuringPicker(){
        Bitmap b=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888);b.eraseColor(Color.YELLOW);
        edit();deliver(uri(encode(b,Bitmap.CompressFormat.WEBP)));apply();
        assertTrue(Color.green(dock().getPixel(56,56))>230);
        String first=h.customIcons.key(telegram);h.applications.hide(telegram);
        assertTrue(h.empty(12));h.pickIconApp("");assertEquals(0,list().getCount());h.closePanel();
        h.applications.reveal(TG);assertEquals(first,h.customIcons.key(h.bound[12]));
        edit();ui.uninstallPackage(TG);ui.launcher.notifyPackageRemoved(TG);ui.settle();
        h.onActivityResult(IconEditor.PICK,Activity.RESULT_OK,new Intent().setData(png(Color.GREEN)));
        ui.settle();assertNull(h.customIcons.key(telegram));assertNull(h.pickingIcon);
        assertFalse(h.customIcons.file(first).exists());
    }
    @Test public void drawerMatchesExactActivityAcrossUpdatesAndUninstall(){
        ComponentName extra=new ComponentName(TG,TG+".Work");
        ActivityInfo info=ui.pm.addActivityIfNotPresent(extra);info.exported=true;
        info.enabled=true;info.nonLocalizedLabel="Telegram";
        IntentFilter filter=new IntentFilter(Intent.ACTION_MAIN);filter.addCategory(Intent.CATEGORY_LAUNCHER);
        ui.pm.addIntentFilterForActivity(extra,filter);h.index.changed(TG);ui.settle();
        ListView list=ui.drawer(TG);assertEquals(2,list.getCount());
        int index=((Home.App)list.getItemAtPosition(0)).id.equals(telegram.id)?0:1;
        list.getOnItemLongClickListener().onItemLongClick(list,null,index,index);ui.choose("Свой значок");
        choose();deliver(png(Color.MAGENTA));apply();
        String key=h.customIcons.key(telegram);assertNotNull(key);
        assertNull(h.customIcons.key(h.components.get(extra.flattenToString())));
        h.index.changed(TG);ui.settle();assertEquals(Color.MAGENTA,row(h.components.get(telegram.id.flattenToString())).getPixel(56,56));
        ui.pm.removeActivity(extra);ui.uninstallPackage(TG);ui.launcher.notifyPackageRemoved(TG);ui.settle();Ready.await(h);
        assertNull(h.customIcons.key(telegram));assertFalse(h.customIcons.file(key).exists());
    }
    @Test public void pendingPickerSurvivesRecreation(){
        h.art(12);ui.press("Свой значок");choose();
        Bundle state=new Bundle();h.onSaveInstanceState(state);restore(state);
        assertNotNull(h.pickingIcon);deliver(png(Color.YELLOW));ui.press("Целиком");apply();
        assertEquals(Color.YELLOW,dock().getPixel(56,56));assertNull(h.pickingIcon);
    }
    @Test @Config(sdk=26,qualifiers="ru-rRU-w320dp-h568dp-xhdpi")
    public void compactCircleAndManualCrop() throws Exception {
        ui.width=640;ui.height=1136;ui.position();
        h.icons.applyGradient(image.custom());
        Bitmap wide=Bitmap.createBitmap(240,120,Bitmap.Config.ARGB_8888);
        wide.eraseColor(Color.BLUE);
        Paint red=new Paint();red.setColor(Color.RED);new Canvas(wide).drawRect(0,0,105,120,red);
        edit();deliver(uri(encode(wide,Bitmap.CompressFormat.PNG)));
        ui.press("Круг");
        RoseSheet s=ui.shot("customSmall");
        View p=ui.find(s.stage,"Предпросмотр значка. Перетащи изображение для кадрирования.");
        image.send(p,0,.1f,.5f);image.send(p,2,.8f,.5f);image.send(p,1,.8f,.5f);
        assertTrue(s.getButton(-1).isShown());apply();
        assertEquals(Color.RED,dock().getPixel(56,56));assertEquals(0,Color.alpha(dock().getPixel(10,10)));
    }
}
