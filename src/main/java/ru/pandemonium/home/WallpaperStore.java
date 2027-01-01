package ru.pandemonium.home;

import android.content.*;
import android.graphics.*;
import android.net.Uri;
import java.io.*;
import java.util.*;

/** Only finished, normalized JPEGs in the private directory are part of the library. */
final class WallpaperStore {
    static final class Item {
        final String key,label;
        final int resource,thumb;
        final File file;
        Item(String key,String label,int resource,int thumb){
            this.key=key;this.label=label;this.resource=resource;this.thumb=thumb;file=null;
        }
        Item(File file){
            this.file=file;resource=thumb=0;
            key=file.getName().replace(".jpg","");
            label="Фото "+key.substring(6);
        }
    }
    static final Item[] BUILT_IN={
        new Item("bar","В баре",R.drawable.wall_bar,R.drawable.thumb_bar),
        new Item("door","У двери",R.drawable.wall_door,R.drawable.thumb_door),
        new Item("tea","Чаепитие",R.drawable.wall_tea,R.drawable.thumb_tea),
        new Item("masks","Маскарад",R.drawable.wall_masks,R.drawable.thumb_masks),
        new Item("roses","Розарий",R.drawable.wall_roses,R.drawable.thumb_roses),
        new Item("moon","Полумесяц",R.drawable.wall_moon,R.drawable.thumb_moon),
        new Item("library","Библиотека",R.drawable.wall_library,R.drawable.thumb_library),
        new Item("violin","Скрипка",R.drawable.wall_violin,R.drawable.thumb_violin),
        new Item("wings","Бабочка",R.drawable.wall_wings,R.drawable.thumb_wings),
        new Item("snow","Первый снег",R.drawable.wall_snow,R.drawable.thumb_snow)
    };
    final Context context;
    final File directory;

    WallpaperStore(Context context){
        this.context=context.getApplicationContext();
        directory=new File(this.context.getFilesDir(),"wallpapers");
    }
    List<Item> list(){
        ArrayList<Item> items=new ArrayList<>();
        File[] files=directory.listFiles((dir,name)->name.matches("photo_[1-9][0-9]{0,8}\\.jpg"));
        if(files!=null){
            for(File f:files)items.add(new Item(f));
            items.sort((a,b)->Integer.compare(number(b),number(a)));
        }
        Collections.addAll(items,BUILT_IN);
        return items;
    }
    int number(Item item){return item.file==null?0:Integer.parseInt(item.key.substring(6));}

    // Decode at most one photo at a time. The source can be a non-seekable
    // cloud stream. Keep it only long enough to inspect EXIF and decode once.
    Item save(Uri uri,int number) throws IOException {
        if(!directory.isDirectory()&&!directory.mkdirs())throw new IOException("No storage");
        Bitmap image=PickedImage.read(context,uri,false);
        try{
            File temp=File.createTempFile("saving-", ".tmp",directory);
            try{
                try(FileOutputStream out=new FileOutputStream(temp)){
                    if(!image.compress(Bitmap.CompressFormat.JPEG,94,out))throw new IOException("Encoding failed");
                }
                File target=new File(directory,"photo_"+number+".jpg");
                if(target.exists()||!temp.renameTo(target))throw new IOException("Saving failed");
                return new Item(target);
            }finally{temp.delete();}
        }finally{image.recycle();}
    }

    Bitmap read(Item item,boolean preview){
        try{
            if(item.file==null)
                return BitmapFactory.decodeResource(context.getResources(),preview?item.thumb:item.resource);
            if(!item.file.isFile())return null;
            BitmapFactory.Options options=new BitmapFactory.Options();
            if(preview){
                options.inJustDecodeBounds=true;
                BitmapFactory.decodeFile(item.file.getPath(),options);
                options.inJustDecodeBounds=false;
                options.inSampleSize=1;
                while(Math.max(options.outWidth,options.outHeight)/options.inSampleSize>600)
                    options.inSampleSize*=2;
            }
            return BitmapFactory.decodeFile(item.file.getPath(),options);
        }catch(RuntimeException|OutOfMemoryError unavailable){return null;}
    }
}
