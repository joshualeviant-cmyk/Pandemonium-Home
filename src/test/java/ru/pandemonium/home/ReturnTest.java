package ru.pandemonium.home;

import org.robolectric.*;
import org.robolectric.annotation.*;
import org.junit.*;
import org.junit.runner.RunWith;
import android.view.*;
import android.content.*;
import android.graphics.drawable.*;
import android.os.*;
import android.widget.*;
import java.util.concurrent.TimeUnit;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="ru-rRU-w360dp-h802dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ReturnTest {
    @Test public void repeatedHome() throws Exception {
        RuntimeEnvironment.getApplication().getSharedPreferences("desk",0).edit().clear().commit();
        Intent intent=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        org.robolectric.android.controller.ActivityController<Home> controller=Robolectric.buildActivity(Home.class,intent).setup();
        Home h=controller.get();
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(160,TimeUnit.MILLISECONDS);
        Ready.await(h);h.bind();
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(160,TimeUnit.MILLISECONDS);
        int rebind=0,art=0,dots=0,params=0,preview=0;
        for(int n=0;n<10;n++){
            Home.App[] last=h.bound;
            Drawable icon=((ImageView)h.cells[8].getChildAt(0)).getDrawable();
            Object old=h.deskDots.getChildAt(0),before=h.cells[0].getLayoutParams();
            Object folder=h.icons.previews.get(h.board.folder(7));
            controller.pause().stop().restart().start().newIntent(intent).resume().visible();
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(100,TimeUnit.MILLISECONDS);
            if(h.bound!=last)rebind++;
            if(((ImageView)h.cells[8].getChildAt(0)).getDrawable()!=icon)art++;
            if(h.deskDots.getChildAt(0)!=old)dots++;
            if(h.cells[0].getLayoutParams()!=before)params++;
            if(folder==null||h.icons.previews.get(h.board.folder(7))!=folder)preview++;
        }
        System.out.println("10 returns: bindings="+rebind+",dockIcon="+art+",dots="+dots+",layoutParams="+params+",folderPreviews="+preview);
        controller.pause().stop().destroy();
        org.junit.Assert.assertEquals(0,rebind);
        org.junit.Assert.assertEquals(0,art);
        org.junit.Assert.assertEquals(0,dots);
        org.junit.Assert.assertEquals(0,params);
        org.junit.Assert.assertEquals(0,preview);
    }
}
