package ru.pandemonium.home;

import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import android.view.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.app.*;
import android.widget.*;
import java.util.*;
import java.io.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="ru-rRU-w360dp-h802dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PagesTest {
 Home h;
 @Before public void init(){
    Calendar sample=new GregorianCalendar(2026,Calendar.DECEMBER,29,0,22,0);
    android.os.SystemClock.setCurrentTimeMillis(sample.getTimeInMillis());
    h=Robolectric.buildActivity(Home.class).setup().get();
    h.prefs.edit().clear().commit();Ready.await(h);h.bind();
 }
 Bitmap render(String name,int w,int ht)throws Exception{
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(340,java.util.concurrent.TimeUnit.MILLISECONDS);
    if(h.group>=0){
        assertEquals(0f,h.tiles[0].getTranslationX(),0.05f);
        assertEquals(1f,h.tiles[0].getAlpha(),0.01f);
    }else if(h.screen==1){
        assertEquals(0f,h.cells[13].getTranslationX(),0.05f);
        assertEquals(1f,h.cells[13].getAlpha(),0.01f);
    }
    FrameLayout panel=h.root;
    int x=View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),y=View.MeasureSpec.makeMeasureSpec(ht,View.MeasureSpec.EXACTLY);
    panel.measure(x,y);panel.layout(0,0,w,ht);
    h.topInset=58;h.bottomInset=90;h.place();
    panel.measure(x,y);panel.layout(0,0,w,ht);
    Bitmap b=Bitmap.createBitmap(w,ht,Bitmap.Config.ARGB_8888);
    panel.draw(new Canvas(b));if(name!=null)try(FileOutputStream s=new FileOutputStream(name+".png")){b.compress(Bitmap.CompressFormat.PNG,100,s);}
    if(h.group>=0){
        assertTrue(h.title.getBottom()<=h.tiles[0].getTop());
        assertTrue("Folder bounds "+h.tiles[0].getLeft()+"…"+h.tiles[11].getRight()+" on "+w+" at "+h.tiles[11].getLayoutParams().width+" px per cell",h.tiles[0].getLeft()>=0&&h.tiles[11].getRight()<=w);
        if(h.folderDots.getVisibility()==View.VISIBLE)assertTrue(h.tiles[11].getBottom()<=h.folderDots.getTop());
        assertTrue(h.tiles[3].getTop()>=h.tiles[0].getBottom());
        assertTrue(h.folderDots.getBottom()<=ht-90);
    }else if(h.screen==1){
        assertTrue(h.cells[13].getTop()>=58);
        assertTrue(h.cells[23].getBottom()<=h.deskDots.getTop());
        assertTrue(h.cells[16].getRight()<=w);
        assertTrue(h.cells[13].getBottom()<=h.cells[17].getTop());
        assertTrue(h.deskDots.getBottom()<=h.handle.getTop());
    }
    return b;
 }
 void swipe(float sx,float sy,float tx,float ty){
    long stamp=android.os.SystemClock.uptimeMillis();
    for(int act:new int[]{0,2,1}){
        float t=act==1?1:act==2?.5f:0;
        MotionEvent e=MotionEvent.obtain(stamp,stamp+(long)(t*250),act,sx+t*(tx-sx),sy+t*(ty-sy),0);h.dispatchTouchEvent(e);e.recycle();
    }
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(420,java.util.concurrent.TimeUnit.MILLISECONDS);
 }
 @Test public void actualPages()throws Exception{
    assertEquals(133,Layout.KEYS.length);
    int total=0;Set<String> unique=new HashSet<>();
    for(int i=Layout.INSIDE;i<Layout.KEYS.length;i++) if(!h.empty(i)){
        total++;unique.add(Layout.KEYS[i]);assertNotNull(Catalog.key(Layout.KEYS[i]));
    }
    assertEquals(98,total);assertEquals(94,unique.size());
    render("main",720,1604).recycle();
    h.cells[7].performClick();assertEquals(3,h.group);render("google",720,1604).recycle();
    assertEquals(12,h.board.appCount(3));h.exit.performClick();assertEquals(0,h.screen);
    swipe(589,743,140,754);assertEquals(1,h.screen);
    render("desk",720,1604).recycle();
    int[] count={23,30,45};
    for(int g=0;g<3;g++){
        int n=0;
        h.cells[Layout.FOLDER_ICONS[g]].performClick();assertEquals(g,h.group);
        for(int p=0;p<Layout.PAGES[g];p++){
            assertEquals(p,h.leaf);render("folder"+g+"_"+p,720,1604).recycle();
            for(int i=0;i<12;i++){
                int k=Layout.START[g]+p*12+i;
                TextView label=(TextView)h.tiles[i].getChildAt(1);
                if(h.empty(k)){assertEquals("",label.getText().toString());continue;}
                assertEquals(h.caption(k),label.getText().toString());n++;
                assertNotNull(((ImageView)h.tiles[i].getChildAt(0)).getDrawable());
            }
            swipe(579,880,125,863);
        }
        assertEquals(count[g],n);
        assertEquals(Layout.PAGES[g]-1,h.leaf);
        swipe(120,870,610,870);assertEquals(Layout.PAGES[g]-2,h.leaf);
        h.onBackPressed();assertEquals(-1,h.group);assertEquals(1,h.screen);
    }
    h.prefs.edit().putInt("iconMode",1).apply();h.bind();render("rose",720,1604).recycle();
    h.showDesk(0);render("mainrose",720,1604).recycle();h.activate(7);render("googlerose",720,1604).recycle();h.closeFolder();h.showDesk(1);
    h.openFolder(0,0);render("roseCatalog",720,1604).recycle();
    h.closeFolder();h.onBackPressed();assertEquals(0,h.screen);
    System.out.println("Rendered two desktops, nine folder pages, 98 visible shortcuts, both palettes.");
 }
 @Test public void compact()throws Exception{
    h.showDesk(1);render(null,640,1136).recycle();
    h.openFolder(1,2);render(null,640,1136).recycle();
    h.exit.performClick();assertEquals(-1,h.group);
    h.deskDots.getChildAt(0).performClick();assertEquals(0,h.screen);
    swipe(342,850,338,443);
    Dialog d=ShadowDialog.getLatestDialog();assertTrue(d.isShowing());d.dismiss();
 }
 Home.App demo(String pkg,String label){
    ActivityInfo i=new ActivityInfo(); i.name=pkg+".MainActivity";i.packageName=pkg;i.exported=true;
    i.applicationInfo=new ApplicationInfo();i.applicationInfo.packageName=pkg;
    ResolveInfo r=new ResolveInfo();r.activityInfo=i;r.nonLocalizedLabel=label;
    Home.App a=new Home.App(r,h.getPackageManager());h.apps.add(a);h.components.put(a.id.flattenToString(),a);h.packages.put(pkg,a);return a;
 }
 @Test public void bindings()throws Exception{
    Home.App g=demo("com.github.android","GitHub"), t=demo("org.telegram.messenger","Telegram"), p=demo("local.app.pin","Pinterest");
    h.prefs.edit().putString("app1",t.id.flattenToString()).putString("art1","rose").putBoolean("labels",true).apply();
    h.prefs.edit().remove(Board.STATE).apply();h.board=new Board(h.prefs);h.bind();assertSame(t,h.bound[1]);assertEquals("rose",h.style(1,t).key);assertTrue(h.labels());
    h.showDesk(1);h.activate(15);assertSame(g,h.bound[38]);h.openFolder(0,1);h.tiles[1].performClick();
    Intent intent=Shadows.shadowOf(h).getNextStartedActivity();assertEquals(g.id,intent.getComponent());
    h.openFolder(0,0);assertSame(p,h.bound[26]);h.tiles[1].performClick();
    assertNull(Shadows.shadowOf(h).getNextStartedActivity());
    RoseSheet c=(RoseSheet)ShadowDialog.getLatestDialog();assertTrue(c.isShowing());c.dismiss();
    h.accept(26,p);assertEquals(p.id.flattenToString(),h.board.at(98).app);
    h.assign(26,g);assertSame(g,h.bound[26]);assertSame(p,h.bound[98]);h.resetSlot(26);
    demo("not.known.duplicate","Pinterest");h.bind();assertNull(h.bound[26]);
    h.openFolder(2,3);assertTrue(h.empty(131));h.assign(131,t);assertFalse(h.empty(131));
    assertSame(t,h.bound[131]);assertEquals("Telegram",h.caption(131));h.resetSlot(131);assertTrue(h.empty(131));
    assertEquals("Instagram",h.caption(132));
    h.closeFolder();h.cells[23].performClick();assertTrue(ShadowDialog.getLatestDialog().isShowing());ShadowDialog.getLatestDialog().dismiss();
    h.onNewIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME));assertEquals(0,h.screen);
 }

 @Test public void actualIconsAndPicker()throws Exception{
    Home.App telegram=demo("org.telegram.messenger","Telegram");
    demo("com.github.android","GitHub");
    h.prefs.edit().putInt("iconMode",1).apply();h.bind();h.showDesk(1);
    h.openFolder(0,1);render(null,720,1604).recycle();
    assertNotNull(h.icons.blush(telegram));
    h.prefs.edit().putInt("iconMode",2).apply();h.bind();
    render(null,720,1604).recycle();h.openFolder(1,1);
    h.tiles[11].performClick();Dialog d=ShadowDialog.getLatestDialog();
    assertTrue(d.isShowing());d.dismiss();h.closeFolder();
    h.openFolder(2,3);h.folderDots.getChildAt(1).performClick();
    assertEquals(1,h.leaf);h.exit.performClick();assertEquals(-1,h.group);
    h.onBackPressed();assertEquals(0,h.screen);
 }
}
