package ru.pandemonium.home;
import android.os.Looper;
import org.robolectric.Shadows;
import java.util.concurrent.TimeUnit;
final class Ready {
    static void await(Home h){
        try{
            h.icons.worker.submit(()->{}).get(8,TimeUnit.SECONDS);
            h.index.worker.submit(()->{}).get(8,TimeUnit.SECONDS);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }catch(Exception e){throw new AssertionError(e);}
        org.junit.Assert.assertTrue(h.index.ready);
    }
}
