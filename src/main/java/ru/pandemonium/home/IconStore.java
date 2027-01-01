package ru.pandemonium.home;

import android.content.*;
import android.graphics.*;
import java.io.*;
import java.util.*;

/** One private PNG per launcher component. A new filename also versions cached thumbnails. */
final class IconStore {
    private static final String PREFIX="app.icon.";
    private final Home h;
    final File directory;

    IconStore(Home home){
        h=home;directory=new File(h.getFilesDir(),"app-icons");
    }
    String key(Home.App app){
        return app==null?null:h.prefs.getString(PREFIX+app.id.flattenToString(),null);
    }
    File file(String key){return new File(directory,key+".png");}
    Bitmap read(String key){
        if(key==null)return null;
        Bitmap image=h.icons.cache.get(key);
        if(image!=null)return image;
        try{
            image=BitmapFactory.decodeFile(file(key).getPath());
            if(image!=null)h.icons.cache.put(key,image);
        }catch(RuntimeException|OutOfMemoryError unavailable){return null;}
        return image;
    }
    // Called on the worker. No mapping points at this file until the full PNG has closed.
    String write(Bitmap image) throws IOException {
        if(!directory.isDirectory()&&!directory.mkdirs())throw new IOException("No storage");
        String next=UUID.randomUUID().toString();
        File dst=file(next);
        boolean saved=false;
        try{
            try(FileOutputStream out=new FileOutputStream(dst)){
                if(!image.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("PNG");
                out.getFD().sync();
            }
            saved=true;return next;
        }finally{if(!saved)dst.delete();}
    }
    void assign(Home.App app,String key,Bitmap image){
        String previous=key(app);
        if(key!=null)h.icons.cache.put(key,image);
        h.prefs.edit().putString(PREFIX+app.id.flattenToString(),key).apply();
        discard(previous);
        h.icons.cancelRows();h.bind();
    }
    private void discard(String old){
        if(old==null)return;
        h.icons.cache.remove(old);
        h.icons.worker.execute(()->file(old).delete());
    }
    void removed(String pkg){
        String prefix=PREFIX+pkg+"/";
        for(String name:h.prefs.getAll().keySet()){
            if(!name.startsWith(prefix))continue;
            String old=h.prefs.getString(name,null);
            h.prefs.edit().remove(name).apply();
            discard(old);
        }
    }
}
