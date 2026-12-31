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
public class HomeTest {
 static void draw(Home h,String fname,int w,int ht)throws Exception{
    FrameLayout panel=h.root;
    int x=View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),y=View.MeasureSpec.makeMeasureSpec(ht,View.MeasureSpec.EXACTLY);
    panel.measure(x,y);panel.layout(0,0,w,ht);
    h.topInset=58;h.bottomInset=90;h.place();
    panel.measure(x,y);panel.layout(0,0,w,ht);
    Bitmap b=Bitmap.createBitmap(w,ht,Bitmap.Config.ARGB_8888);
    panel.draw(new Canvas(b));try(FileOutputStream s=new FileOutputStream(fname)){b.compress(Bitmap.CompressFormat.PNG,100,s);}
    b.recycle();
    assertTrue(h.cells[0].getTop()>ht*.52);
    assertTrue(h.cells[12].getRight()<w);
    assertTrue(h.cells[8].getBottom()<=ht-90);
    assertTrue(h.cells[1].getBottom()<=h.cells[5].getTop());
    assertTrue(h.cells[6].getBottom()<h.handle.getTop());
    assertTrue(h.cells[10].getTop()>h.handle.getBottom());
 }
 @Test public void actualScreen()throws Exception{
    Calendar sample=new GregorianCalendar(2026,Calendar.DECEMBER,29,0,8,0);
    android.os.SystemClock.setCurrentTimeMillis(sample.getTimeInMillis());
    Home h=Robolectric.buildActivity(Home.class).setup().get();
    Ready.await(h);assertNotNull(h.wall.getDrawable());
    assertEquals(h.getResources().getFont(R.font.sul_dial),h.dial.getTypeface());
    assertEquals(h.getResources().getFont(R.font.pandemonium),h.date.getTypeface());
    System.out.println("Clock = "+h.dial.getText()+" / "+h.date.getText());
    assertTrue(h.dial.getText().toString().matches("[0-9]{2}:[0-9]{2}"));
    assertTrue(h.date.getText().toString().contains("✦"));
    draw(h,"normal.png",720,1604);
    h.prefs.edit().putBoolean("labels",true).apply();h.bind();draw(h,"labels.png",720,1604);
    h.prefs.edit().putBoolean("door",true).apply();h.setWall();Ready.await(h);draw(h,"door.png",720,1604);
 }
 @Test public void drawerSelectionAndLaunch(){
    Home h=Robolectric.buildActivity(Home.class).setup().get();
    h.prefs.edit().clear().commit();Ready.await(h);
    for(String name:new String[]{"org.telegram.messenger","org.mozilla.firefox","com.android.vending"}){
        ActivityInfo i=new ActivityInfo(); i.name=name+".MainActivity";i.packageName=name;i.exported=true;
        i.applicationInfo=new ApplicationInfo();i.applicationInfo.packageName=name;
        ResolveInfo r=new ResolveInfo();r.activityInfo=i;r.nonLocalizedLabel=name.replace("."," ");
        Home.App a=new Home.App(r,h.getPackageManager());h.apps.add(a);h.components.put(a.id.flattenToString(),a);h.packages.put(name,a);
    }
    h.bind();assertEquals("org.telegram.messenger",h.bound[12].pkg); assertEquals("org.mozilla.firefox",h.bound[9].pkg);
    assertTrue(h.folder(7));
    h.handle.performClick();
    Dialog drawer=ShadowDialog.getLatestDialog();assertTrue(drawer.isShowing());
    LinearLayout box=(LinearLayout)((ViewGroup)drawer.findViewById(android.R.id.content)).getChildAt(0);
    EditText search=(EditText)box.getChildAt(1);
    search.setText("FIRE");ListView results=(ListView)box.getChildAt(2);
    assertEquals(1,results.getAdapter().getCount());
    results.performItemClick(null,0,0);assertFalse(drawer.isShowing());
    Intent target=Shadows.shadowOf(h).getNextStartedActivity();
    assertEquals("org.mozilla.firefox",target.getComponent().getPackageName());
    h.handle.performClick();
    Dialog open=ShadowDialog.getLatestDialog(); assertTrue(open.isShowing());
    h.onNewIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME));
    assertFalse(open.isShowing());
    h.cells[5].performLongClick();assertTrue(ShadowDialog.getLatestDialog().isShowing());ShadowDialog.getLatestDialog().dismiss();
    h.assign(5,h.bound[12]);assertEquals("org.telegram.messenger",h.bound[5].pkg);
    h.art(5);assertTrue(ShadowDialog.getLatestDialog().isShowing());ShadowDialog.getLatestDialog().dismiss();
    h.dial.performClick();assertTrue(ShadowDialog.getLatestDialog().isShowing());ShadowDialog.getLatestDialog().dismiss();
 }
}
