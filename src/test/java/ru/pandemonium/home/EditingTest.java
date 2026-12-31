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
import android.os.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.io.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="ru-rRU-w360dp-h802dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class EditingTest {
 Home h; Board b;
 @Before public void init(){
    RuntimeEnvironment.getApplication().getSharedPreferences("desk",0).edit().clear().commit();
    h=Robolectric.buildActivity(Home.class).setup().get();b=h.board;layout();
 }
 void idle(long ms){Shadows.shadowOf(Looper.getMainLooper()).idleFor(ms,TimeUnit.MILLISECONDS);}
 void layout(){
    idle(30);
    FrameLayout panel=h.root;
    int x=View.MeasureSpec.makeMeasureSpec(720,View.MeasureSpec.EXACTLY),y=View.MeasureSpec.makeMeasureSpec(1604,View.MeasureSpec.EXACTLY);
    panel.measure(x,y);panel.layout(0,0,720,1604);
    h.topInset=58;h.bottomInset=90;h.place();
    panel.measure(x,y);panel.layout(0,0,720,1604);
 }
 void shot(String name)throws Exception{
    FrameLayout panel=h.root;Bitmap bmp=Bitmap.createBitmap(panel.getWidth(),panel.getHeight(),Bitmap.Config.ARGB_8888);
    panel.draw(new Canvas(bmp));
    try(FileOutputStream s=new FileOutputStream(name+".png")){bmp.compress(Bitmap.CompressFormat.PNG,100,s);}bmp.recycle();
 }
 long start;
 void send(int action,int x,int y){
    if(action==MotionEvent.ACTION_DOWN)start=SystemClock.uptimeMillis();
    int[] off=new int[2];h.root.getLocationInWindow(off);
    MotionEvent e=MotionEvent.obtain(start,SystemClock.uptimeMillis(),action,x+off[0],y+off[1],0);
    h.dispatchTouchEvent(e);e.recycle();
 }
 void event(int action,View v){send(action,(v.getLeft()+v.getRight())/2,(v.getTop()+v.getBottom())/2);}
 void press(View v){
    event(0,v);idle(ViewConfiguration.getLongPressTimeout()+200);
    assertEquals((int)(Integer)v.getTag(),h.moves.armed);
 }
 void drag(View a,View dst){
    press(a);event(2,dst);assertTrue(h.moves.dragging);event(1,dst);
    assertEquals(-1,h.moves.selected);layout();
 }
 @Test public void actualLongPressAndDrag()throws Exception{
    String value=b.at(0).key;
    drag(h.cells[0],h.cells[25]);
    assertTrue(b.blank(0));assertEquals(value,b.at(145).key);
    drag(h.cells[7],h.cells[0]);assertEquals(3,b.folder(0));assertTrue(b.blank(7));
    h.cells[0].performClick();layout();assertEquals(3,h.group);
    drag(h.tiles[0],h.tiles[1]);assertEquals("chrome",b.at(133).key);assertEquals("google",b.at(134).key);
    press(h.tiles[1]);send(2,338,148);send(1,338,148);layout();
    assertEquals(-1,h.group);assertTrue(b.blank(134));assertEquals("google",b.at(7).key);
    drag(h.cells[7],h.cells[0]);assertEquals("google",b.at(134).key);assertTrue(b.blank(7));
    press(h.cells[0]);send(2,710,643);idle(620);layout();assertEquals(1,h.screen);
    event(2,h.cells[24]);assertTrue(h.moves.dragging);layout();shot("move");
    event(1,h.cells[24]);layout();assertEquals(3,b.folder(24));
    assertEquals(3,new Board(h.prefs).folder(24));assertTrue(b.blank(0));
 }
 @Test public void holdWithoutMotionAndCancel()throws Exception{
    press(h.cells[7]);event(1,h.cells[7]);idle(10);
    RoseSheet menu=(RoseSheet)ShadowDialog.getLatestDialog();assertTrue(menu.isShowing());
    assertEquals("Удалить папку",menu.getListView().getAdapter().getItem(3));
    menu.dismiss();idle(40);layout();
    press(h.cells[1]);event(2,h.cells[25]);send(3,240,300);assertEquals(-1,h.moves.selected);assertEquals("happ",b.at(1).key);
    h.moves.begin(1,false);h.cells[25].performClick();assertTrue(b.blank(1));assertEquals("happ",b.at(145).key);
    h.undoLayout();assertEquals("happ",b.at(1).key);assertTrue(b.blank(145));
 }
 @Test public void createRenameDeleteFromMenus()throws Exception{
    drag(h.cells[2],h.cells[3]);idle(40);
    RoseSheet options=(RoseSheet)ShadowDialog.getLatestDialog();assertTrue(options.isShowing());
    options.getListView().performItemClick(null,1,1);idle(100);
    RoseSheet label=(RoseSheet)ShadowDialog.getLatestDialog();
    assertTrue(label.isShowing());EditText edit=field(label.getWindow().getDecorView());assertNotNull(edit);
    edit.setText("Мои дела");label.getButton(-1).performClick();idle(120);
    int id=b.folder(3);assertTrue(id>=4);assertEquals("Мои дела",b.groups.get(id).name);assertEquals(2,b.appCount(id));
    h.activate(3);layout();h.title.performClick();idle(100);
    label=(RoseSheet)ShadowDialog.getLatestDialog();
    field(label.getWindow().getDecorView()).setText("Учёба");label.getButton(-1).performClick();idle(100);
    assertEquals("Учёба",new Board(h.prefs).groups.get(id).name);
    h.closeFolder();h.confirmDelete(id);idle(100);
    label=(RoseSheet)ShadowDialog.getLatestDialog();label.getButton(-1).performClick();idle(80);
    assertFalse(b.groups.containsKey(id));assertEquals("mirpay",b.at(3).key);
    assertEquals("market",b.at(2).key);
    h.undoLayout();assertEquals(2,b.appCount(id));assertEquals("Учёба",b.groups.get(id).name);
    h.deleteFolder(id,false);assertTrue(b.blank(3));assertFalse(b.groups.containsKey(id));
    assertTrue(new Board(h.prefs).blank(3));
 }
 EditText field(View v){
    if(v instanceof EditText)return (EditText)v;
    if(v instanceof ViewGroup){
        ViewGroup group=(ViewGroup)v;
        for(int i=0;i<group.getChildCount();i++){EditText found=field(group.getChildAt(i));if(found!=null)return found;}
    }
    return null;
 }
 @Test public void oldPreferencesSurvive(){
    h.prefs.edit().clear().putString("app1","demo.pkg/.Activity").putString("art1","heart")
       .putBoolean("hide99",true).putInt("iconMode",1).putBoolean("labels",true)
       .putString("app7","custom.app/.Activity").apply();
    Board migrated=new Board(h.prefs);
    assertEquals(3,migrated.folder(7));assertTrue(migrated.blank(99));
    assertEquals("custom.app/.Activity",migrated.at(149).app);
    assertTrue(migrated.exchange(1,8));migrated.save();
    Board restored=new Board(h.prefs);assertEquals("demo.pkg/.Activity",restored.at(8).app);
    assertEquals("heart",restored.at(8).art);assertTrue(h.labels());assertEquals(1,h.icons.style());
    assertEquals("phone",restored.at(1).key);assertEquals("happ",restored.at(8).key);
 }
 @Test public void expandedFoldersAndSafeRemoval(){
    String old=b.encode();assertFalse(b.exchange(7,25));
    int dst=b.into(2,3);assertEquals(13,b.appCount(3));assertEquals(2,b.groups.get(3).pages());b.save();
    assertEquals("market",new Board(h.prefs).at(dst).key);
    assertTrue(b.out(dst,0)>=0);b.save();assertEquals(1,b.groups.get(3).pages());assertEquals(old,b.encode());
    int before=count();b.removeFolder(2,true,1);b.save();
    assertEquals(before,count());assertTrue(b.desktops.size()>2);assertFalse(b.groups.containsKey(2));
    assertEquals(b.encode(),new Board(h.prefs).encode());
    assertTrue(b.undo());assertEquals(old,b.encode());
 }
 int count(){int n=0;for(int i=0;i<b.size();i++)if(!b.blank(i)&&b.folder(i)<0)n++;return n;}
 @Test public void newEmptyFolder(){
    int g=b.make(145,-1,"Личное");b.save();h.bind();h.activate(145);layout();
    assertEquals(0,b.appCount(g));assertEquals(g,h.group);
    h.plus.performClick();assertTrue(ShadowDialog.getLatestDialog().isShowing());ShadowDialog.getLatestDialog().dismiss();
    int dst=b.into(3,g);assertTrue(dst>=0);b.save();h.bind();assertEquals(1,b.appCount(g));
    assertEquals("mirpay",b.at(dst).key);assertTrue(b.blank(3));assertTrue(b.exchange(dst,133));b.save();
    assertEquals("google",b.at(dst).key);assertEquals("mirpay",b.at(133).key);
 }
}
