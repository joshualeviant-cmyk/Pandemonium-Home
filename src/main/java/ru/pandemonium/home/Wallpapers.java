package ru.pandemonium.home;

import android.app.Activity;
import android.content.*;
import android.graphics.Bitmap;
import android.net.Uri;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import static ru.pandemonium.home.WallpaperStore.*;

/** Home owns the selected wallpaper. Closing settings never cancels a pending selection. */
final class Wallpapers {
    static final int PICK=1810;
    final Home h;
    final WallpaperStore store;
    final ExecutorService imports=Executors.newSingleThreadExecutor();
    List<Item> items=Arrays.asList(BUILT_IN);
    WallpaperStrip strip;
    private Runnable onReady;
    void editColors(boolean windows){
        // A user can tap the editor while the wallpaper they just picked is decoding.
        android.app.Dialog origin=h.overlay;
        Runnable open=()->{
            if(origin==h.overlay&&origin!=null&&origin.isShowing()&&h.wall.getDrawable() instanceof android.graphics.drawable.BitmapDrawable)
                new GradientEditor(h,((android.graphics.drawable.BitmapDrawable)h.wall.getDrawable()).getBitmap(),windows).open();
        };
        if(current().equals(h.wall.getTag()))open.run();
        else onReady=open;
    }
    private volatile int version;
    boolean busy;

    Wallpapers(Home home){
        h=home;
        store=new WallpaperStore(h);
        h.icons.worker.execute(()->{
            List<Item> saved=store.list();
            h.icons.ui.post(()->{
                items=saved;
                if(strip!=null)strip.rebuild();
            });
        });
    }
    String current(){
        return h.prefs.getString("wallpaper",h.prefs.getBoolean("door",false)?"door":"bar");
    }
    void select(Item item){
        h.prefs.edit().putString("wallpaper",item.key).putBoolean("door","door".equals(item.key)).apply();
        if(strip!=null)strip.mark();
        load();
    }
    void load(){
        String key=current();
        final int ticket=++version;
        h.icons.worker.execute(()->{
            if(ticket!=version)return;
            // Only resolve keys against the private catalog, never as arbitrary paths.
            Item choice=null;
            for(Item item:BUILT_IN)if(item.key.equals(key))choice=item;
            if(choice==null)for(Item item:store.list())if(item.key.equals(key))choice=item;
            Bitmap image=choice==null?null:store.read(choice,false);
            if(image!=null)image.prepareToDraw();
            h.icons.ui.post(()->{
                if(ticket!=version||closed())return;
                if(image!=null){
                    h.wall.setImageBitmap(image);h.wall.setTag(key);
                    Runnable ready=onReady;onReady=null;
                    if(ready!=null)ready.run();
                }
                else if(!key.equals(BUILT_IN[0].key)){
                    h.notice("Обои недоступны. Установлен фон «В баре».");
                    select(BUILT_IN[0]);
                }
            });
        });
    }
    void pick(){
        if(busy)return;
        Intent open=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*")
            .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try{h.startActivityForResult(open,PICK);}
        catch(ActivityNotFoundException|SecurityException e){
            try{h.startActivityForResult(open.setAction(Intent.ACTION_GET_CONTENT),PICK);}
            catch(RuntimeException unavailable){h.notice("Не удалось открыть выбор изображений.");}
        }
    }
    void result(int result,Intent data){
        if(result!=Activity.RESULT_OK||busy)return;
        Set<Uri> uris=new LinkedHashSet<>();
        if(data!=null){
            ClipData clip=data.getClipData();
            if(clip!=null)for(int i=0;i<clip.getItemCount();i++)uris.add(clip.getItemAt(i).getUri());
            if(data.getData()!=null)uris.add(data.getData());
        }
        uris.remove(null);
        if(uris.isEmpty()){h.notice("Изображение недоступно.");return;}
        final int ticket=version;
        busy=true;
        if(strip!=null)strip.progress(0,uris.size());
        imports.execute(()->{
            int number=store.number(store.list().get(0)),done=0;
            List<Item> added=new ArrayList<>();
            for(Uri uri:uris){
                if(Thread.currentThread().isInterrupted())return;
                try{added.add(store.save(uri,number+1));number++;}
                catch(IOException|RuntimeException|OutOfMemoryError badPhoto){ /* Keep other successful picks. */ }
                int count=++done;
                h.icons.ui.post(()->{if(!closed()&&strip!=null)strip.progress(count,uris.size());});
            }
            List<Item> saved=store.list();
            h.icons.ui.post(()->{
                if(closed())return;
                busy=false;items=saved;
                if(!added.isEmpty()&&ticket==version)select(added.get(0));
                if(strip!=null)strip.rebuild();
                if(added.isEmpty())h.notice("Не удалось открыть фото. Проверь формат, размер и свободное место.");
                else if(added.size()!=uris.size())h.notice("Добавлено обоев: "+added.size()+" из "+uris.size());
                else h.notice("Добавлено обоев: "+added.size());
            });
        });
    }
    void remove(Item item){
        if(item.file==null||busy)return;
        busy=true;
        // Serialize removal with thumbnail reads. Do not open a second strip
        // containing the pending deletion while the file is being removed.
        h.icons.worker.execute(()->{
            boolean removed=item.file.delete()||!item.file.exists();
            List<Item> saved=store.list();
            h.icons.ui.post(()->{
                if(closed())return;
                busy=false;items=saved;
                if(!removed)h.notice("Не удалось удалить обои.");
                else if(item.key.equals(current()))select(BUILT_IN[0]);
                if(strip!=null)strip.rebuild();
                else if(h.overlay==null||!h.overlay.isShowing())h.options();
            });
        });
    }
    boolean closed(){return imports.isShutdown()||h.isDestroyed()||h.isFinishing();}
    void close(){version++;imports.shutdownNow();strip=null;onReady=null;}
}
