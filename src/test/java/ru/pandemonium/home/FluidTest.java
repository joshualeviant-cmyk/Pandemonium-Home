package ru.pandemonium.home;

import org.robolectric.*;
import org.robolectric.annotation.*;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import android.view.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.app.*;
import android.os.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import java.util.concurrent.TimeUnit;


@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="ru-rRU-w360dp-h802dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class FluidTest {
    Home h;
    long start;
    int pointerId;
    void idle(long ms){Shadows.shadowOf(Looper.getMainLooper()).idleFor(ms,TimeUnit.MILLISECONDS);}
    void layout(View v){
        int w=View.MeasureSpec.makeMeasureSpec(720,View.MeasureSpec.EXACTLY);
        int ht=View.MeasureSpec.makeMeasureSpec(1604,View.MeasureSpec.EXACTLY);
        v.measure(w,ht);v.layout(0,0,720,1604);
    }
    @Before public void init(){
        RuntimeEnvironment.getApplication().getSharedPreferences("desk",0).edit().clear().commit();
        h=Robolectric.buildActivity(Home.class).setup().get();Ready.await(h);idle(120);
        layout(h.root);h.topInset=58;h.bottomInset=90;h.place();layout(h.root);idle(80);
    }
    @After public void close(){h.closePanel();h.icons.release();}
    void shot(View panel,String name)throws Exception{
        Bitmap bmp=Bitmap.createBitmap(panel.getWidth(),panel.getHeight(),Bitmap.Config.ARGB_8888);
        panel.draw(new Canvas(bmp));
        try(FileOutputStream s=new FileOutputStream(name+".png")){bmp.compress(Bitmap.CompressFormat.PNG,100,s);}bmp.recycle();
    }
    void at(int action,int x,int ms){
        // Robolectric 4.14 keeps samples for pointer 0 in pooled trackers across
        // tests. Give each gesture its own pointer without changing its timing.
        if(action==MotionEvent.ACTION_DOWN){start=SystemClock.uptimeMillis();pointerId++;}
        MotionEvent.PointerProperties pointer=new MotionEvent.PointerProperties();
        pointer.id=pointerId;pointer.toolType=MotionEvent.TOOL_TYPE_FINGER;
        MotionEvent.PointerCoords point=new MotionEvent.PointerCoords();
        point.x=x;point.y=865;point.pressure=1;point.size=1;
        MotionEvent e=MotionEvent.obtain(start,start+ms,action,1,
            new MotionEvent.PointerProperties[]{pointer},new MotionEvent.PointerCoords[]{point},
            0,0,1,1,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);
        h.dispatchTouchEvent(e);e.recycle();
    }
    @Test public void dragPreviewDoesNotMoveDockAndCanCancel()throws Exception{
        int[] loc=new int[2];h.cells[8].getLocationInWindow(loc);int before=loc[0];
        at(0,612,0);at(2,472,80);
        assertEquals(-140f,h.swipe.desk.getTranslationX(),.1f);
        assertEquals(580f,h.swipe.sides[1].getTranslationX(),.1f);
        assertEquals(0,h.screen);
        at(2,260,150);assertEquals(-352f,h.swipe.desk.getTranslationX(),.1f);
        h.cells[8].getLocationInWindow(loc);assertEquals(before,loc[0]);
        assertEquals(0f,h.wall.getTranslationX(),.1f);
        assertEquals(0f,h.handle.getTranslationX(),.1f);
        assertEquals(View.VISIBLE,h.swipe.sides[1].getVisibility());
        shot(h.root,"motion");
        at(3,260,170);idle(550);
        assertEquals(0,h.screen);assertEquals(0f,h.swipe.desk.getTranslationX(),.1f);
        assertEquals(View.INVISIBLE,h.swipe.sides[1].getVisibility());
        assertNull(h.overlay);
        at(0,128,0);at(2,432,120);
        assertTrue(h.swipe.desk.getTranslationX()>0&&h.swipe.desk.getTranslationX()<60);
        at(1,490,220);idle(510);assertEquals(0,h.screen);
    }
    @Test public void speedReversalAndInterrupt(){
        at(0,588,0);at(2,526,160);at(1,492,300);idle(500);assertEquals(0,h.screen);
        at(0,588,0);at(2,538,22);at(1,492,44);idle(500);assertEquals(1,h.screen);
        at(0,105,0);at(2,492,100);at(2,310,134);at(1,140,200);idle(500);
        assertEquals(1,h.screen);
        at(0,100,0);at(2,440,95);at(1,499,162);
        if(h.swipe.settling()){
            float last=h.swipe.desk.getTranslationX();at(0,400,0);
            assertEquals(last,h.swipe.desk.getTranslationX(),.1f);
            at(2,430,55);at(1,460,99);
        }
        idle(550);assertEquals(0,h.screen);assertEquals(0f,h.swipe.desk.getTranslationX(),.1f);
        assertNull(h.overlay);
    }
    @Test public void folderPagesStayAligned()throws Exception{
        h.openFolder(2,1);idle(80);
        at(0,560,0);at(2,242,130);
        assertEquals(-318f,h.swipe.folder.getTranslationX(),.1f);
        assertEquals(0f,h.title.getTranslationX(),.1f);
        assertEquals(0f,h.folderDots.getTranslationX(),.1f);
        assertEquals(402,h.swipe.sides[1].getTranslationX(),.1f);
        assertEquals(2,h.swipe.sides[1].target);
        at(1,167,160);idle(500);assertEquals(2,h.leaf);
        assertEquals("sbpay",h.board.at((Integer)h.tiles[0].getTag()).key);
        at(0,230,0);at(2,451,113);at(2,110,162);at(1,35,194);idle(450);
        assertEquals(3,h.leaf);h.closeFolder();assertEquals(1,h.screen);
        assertEquals(0f,h.swipe.desk.getTranslationX(),.1f);
    }
    Home.App demo(String pkg,String label){
        ActivityInfo i=new ActivityInfo(); i.name=pkg+".Main";i.packageName=pkg;i.exported=true;
        i.applicationInfo=new ApplicationInfo();i.applicationInfo.packageName=pkg;
        ResolveInfo r=new ResolveInfo();r.activityInfo=i;r.nonLocalizedLabel=label;
        Home.App a=new Home.App(r,h.getPackageManager());h.apps.add(a);h.components.put(a.id.flattenToString(),a);h.packages.put(pkg,a);return a;
    }
    void ready()throws Exception{
        h.icons.worker.submit(()->{}).get(12,TimeUnit.SECONDS);idle(48);
    }
    @Test public void iconCatalogAndNewArtwork()throws Exception{
        HashSet<String> ids=new HashSet<>();
        assertEquals(320,Catalog.ALL.length);
        for(Catalog.Entry e:Catalog.ALL){
            assertTrue(ids.add(e.key));assertSame(e,Catalog.key(e.key));
            assertNotNull(h.getDrawable(e.pink));assertNotNull(h.getDrawable(e.drawable));
        }
        String[] packs={"com.android.stk","com.hintsolutions.raintv","andes.oplus.documentsreader","com.xiaomi.calendar","com.mi.globalminusscreen","com.miui.player","com.google.ar.lens","com.mi.android.globalFileexplorer","ru.sbcs.store","com.oplus.tips","com.nearme.gamecenter","com.russians.checkers","com.yandex.searchapp","com.appstation.chatgpt","com.fullmetalgamedev.aquablockspuzzleseas","com.katanlabs.bubblepop","ai.character.app","com.katanlabs.matchballgame","com.cast4tv.dual.workspace","com.microsoft.office.excel","com.fullmetalgamedev.fruitshooting","io.meduza.meduza","org.torproject.android","com.kmo.pdf.editor","com.gamovation.quickcheckers","com.ketchapp.rider.evolution.world.race.car.bike.flip","com.roblox.client","com.paradyme.roomrampage","ru.rulate","com.shifthackz.aisdv1.app","com.xiaomi.midrop","com.shazam.android","org.thoughtcrime.securesms","ru.activelearn.skillcup","com.fullmetalgamedev.ultimatecruises","com.gimzat.tunnel.rush","com.instagram.barcelona","com.KatanLabs.tilematchpuzzlemaster","com.v2ray.ang","com.v2raytun.android","com.viber.voip","abdelrahman.wifianalyzerpro","com.katanlabs.wordconnectwondersofview","com.katanlabs.worm.ioeatemall","cn.wps.moffice_eng","com.twitter.android","com.xiaomi.smarthome","com.oplus.themestore","com.coloros.musiclink","ru.magnit.hrtest.android","ru.artforintrovert.app","pro.arora.mobile.milano15","ru.letobank.Prometheus","ru.pyaterochka.app.browser","info.shelflife.shelflife","com.breakpoint.ficbook","live.yasno.app","com.oplus.ai.magicstudio","com.xplay.pop_antistress_simulator","app.author.today.authortoday","ru.geo.ppmobile.dinapizza","com.ex3ndr.happy","jp.ne.ibis.ibispaintx.app","ru.kari.android","app.lawnchair.play","com.liberio.app","ru.ozon.fintech.finance","ru.ozon.select","com.adobe.photoshop.retail","com.pingsecure.client.app","com.tongyi.intl","ru.tensor.sbis.droid.saby","ru.magnit.tag","com.rezvorck.tiktokplugin"};
        for(String pkg:packs)assertNotNull(pkg,Catalog.resolve(pkg));
        assertEquals(74,packs.length);
        assertEquals("phone",h.binding.resolve(demo("com.android.contacts","Телефон")).key);
        assertEquals("contacts",h.binding.resolve(demo("com.android.contacts","Контакты")).key);
        Home.App a=demo("org.example.unlisted","Пример");
        assertNull(h.binding.resolve(a));
        Bitmap bitmap=h.icons.framed(a);assertSame(bitmap,h.icons.framed(a));
        assertNotEquals(0,bitmap.getPixel(bitmap.getWidth()/2,bitmap.getHeight()/2)>>>24);
        assertEquals(0,bitmap.getPixel(0,0)>>>24);
        ImageView reused=new ImageView(h);
        h.icons.thumbnail(reused,Catalog.key("phone"),null,88);
        h.icons.thumbnail(reused,null,a,88);
        h.icons.thumbnail(reused,Catalog.key("shazam"),null,88);
        ready();assertNotNull(reused.getDrawable());assertTrue(reused.getTag().toString().contains("shazam"));
    }
    @Test public void crossOriginResetsShadeAndKeepsShortcuts()throws Exception{
        View shade=h.root.getChildAt(h.root.indexOfChild(h.wall)+1);
        assertTrue(shade.getBackground() instanceof GradientDrawable);
        Drawable wallpaper=h.wall.getDrawable();
        float before=shade.getAlpha();
        assertEquals(0f,before,.001f);
        at(0,320,0);at(2,98,96);
        assertTrue(shade.getAlpha()>before);
        assertEquals(222f/720f,shade.getAlpha(),.001f);
        assertSame(wallpaper,h.wall.getDrawable());
        at(2,391,178);at(1,438,225);idle(440);
        assertEquals(0,h.screen);assertEquals(before,shade.getAlpha(),.001f);
        h.showDesk(1);
        String[] keys={"signal","shazam","excel","roblox","wordoffice","viber","lens","orbot","threads","wps","xcom","mihome"};
        for(int i=0;i<keys.length;i++){
            Catalog.Entry e=Catalog.key(keys[i]);
            Home.App app=demo(e.pkgs[0],e.label);
            Board.Item b=h.board.at(h.board.desktops.get(1).get(12+i));
            b.app=app.id.flattenToString();b.label=app.label;
        }
        h.save();idle(120);layout(h.root);
        h.topInset=58;h.bottomInset=90;h.place();layout(h.root);idle(80);
        Board restored=new Board(h.prefs);
        for(int i=0;i<keys.length;i++){
            int id=h.slot(33+i);
            assertEquals(keys[i],h.style(id,h.bound[id]).key);
            assertEquals(h.bound[id].id.flattenToString(),restored.at(id).app);
        }
        shot(h.root,"custom");
        h.prefs.edit().putInt("iconMode",1).apply();
        h.bind();idle(50);layout(h.root);shot(h.root,"customrose");
    }
    @Test public void searchApplyAndRestore()throws Exception{
        Gallery g=new Gallery(h,5);idle(130);
        assertEquals(320,g.getCount());g.tabs[1].performClick();assertEquals(163,g.getCount());
        View root=((ViewGroup)g.dialog.findViewById(android.R.id.content)).getChildAt(0);
        layout(root);idle(110);ready();layout(root);ready();
        shot(root,"newart");g.tabs[2].performClick();layout(root);idle(75);ready();layout(root);ready();
        shot(root,"gothic");
        g.tabs[1].performClick();g.search.setText("shaZam");assertEquals(1,g.getCount());
        assertEquals("shazam",g.getItem(0).key);
        g.search.setText("ВИТРАЖ");assertEquals("rune_window",g.getItem(0).key);
        g.grid.performItemClick(null,0,0);idle(60);
        assertEquals("rune_window",new Board(h.prefs).at(5).art);
        assertEquals("security",h.board.at(5).key);
        g=new Gallery(h,5);g.search.setText("qwen");assertEquals(1,g.getCount());
        root=((ViewGroup)g.dialog.findViewById(android.R.id.content)).getChildAt(0);
        ((LinearLayout)root).getChildAt(5).performClick();
        assertEquals("",new Board(h.prefs).at(5).art);
    }
    @Test public void drawerRecyclingAndSearch()throws Exception{
        h.apps.clear();
        for(String key:new String[]{"aichat","studio","antistress","aquablocks","author","bubblepop","characterai","collectball","dualspace","excel","shootfruit","happy","ibis","lawnchair","meduza","orbot","qwen","shazam","signal","viber","wps","xcom"}){
            Catalog.Entry e=Catalog.key(key);
            String pkg=e.pkgs.length>0?e.pkgs[0]:"com.ex3ndr.happy";
            demo(pkg,e.label);
        }
        h.bind();h.pick(-1,false);idle(100);
        LinearLayout root=(LinearLayout)((ViewGroup)h.overlay.findViewById(android.R.id.content)).getChildAt(0);
        layout(root);ready();layout(root);ready();
        ListView list=(ListView)root.getChildAt(2);
        for(int pos:new int[]{11,6,9,0}){
            list.setSelection(pos);idle(48);layout(root);ready();
        }
        for(int k=0;k<list.getChildCount();k++){
            LinearLayout row=(LinearLayout)list.getChildAt(k);
            ImageView image=(ImageView)row.getChildAt(0);
            assertNotNull(image.getDrawable());
            assertTrue(image.getTag().toString().contains(":"+h.binding.resolve(h.apps.get(list.getFirstVisiblePosition()+k)).key));
        }
        shot(root,"newdrawer");
        ((EditText)root.getChildAt(1)).setText("com.shazam");idle(40);
        assertEquals(1,list.getCount());
        assertEquals("Shazam",((Home.App)list.getItemAtPosition(0)).label);
    }
}
