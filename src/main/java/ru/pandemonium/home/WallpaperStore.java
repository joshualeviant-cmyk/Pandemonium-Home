package ru.pandemonium.home;

import android.content.*;
import android.graphics.*;
import android.media.ExifInterface;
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
        if(!ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()))throw new IOException("Not a document");
        if(!directory.isDirectory()&&!directory.mkdirs())throw new IOException("No storage");
        File source=File.createTempFile("picked-", ".tmp",context.getCacheDir());
        try{
            try(InputStream in=context.getContentResolver().openInputStream(uri);
                OutputStream out=new FileOutputStream(source)){
                if(in==null)throw new IOException("Unavailable image");
                byte[] buf=new byte[32768];
                int total=0;
                for(int count;(count=in.read(buf))!=-1;){
                    if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                    total+=count;
                    if(total>64*1024*1024)throw new IOException("Image too large");
                    out.write(buf,0,count);
                }
            }
            Bitmap image=normalized(source);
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
        }finally{source.delete();}
    }

    private static Bitmap normalized(File file) throws IOException {
        String path=file.getPath();
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inJustDecodeBounds=true;
        BitmapFactory.decodeFile(path,options);
        int w=options.outWidth,h=options.outHeight;
        if(w<=0||h<=0||Math.max(w,h)>65535)throw new IOException("Invalid dimensions");
        options.inSampleSize=1;
        while((long)w*h>4500000||Math.max(w,h)>3200){
            options.inSampleSize*=2;
            w=(w+1)/2;h=(h+1)/2;
        }
        options.inJustDecodeBounds=false;
        options.inPreferredConfig=Bitmap.Config.ARGB_8888;
        int orientation=ExifInterface.ORIENTATION_NORMAL;
        try{
            orientation=new ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION,orientation);
        }catch(IOException ignored){ /* Some formats have no EXIF support on Android 8. */ }
        Bitmap source=BitmapFactory.decodeFile(path,options);
        if(source==null)throw new IOException("Invalid image");
        Matrix transform=new Matrix();
        switch(orientation){
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:transform.setScale(-1,1);break;
            case ExifInterface.ORIENTATION_ROTATE_180:transform.setRotate(180);break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL:transform.setScale(1,-1);break;
            case ExifInterface.ORIENTATION_TRANSPOSE:transform.setRotate(90);transform.postScale(-1,1);break;
            case ExifInterface.ORIENTATION_ROTATE_90:transform.setRotate(90);break;
            case ExifInterface.ORIENTATION_TRANSVERSE:transform.setRotate(-90);transform.postScale(-1,1);break;
            case ExifInterface.ORIENTATION_ROTATE_270:transform.setRotate(-90);break;
        }
        if(transform.isIdentity()&&!source.hasAlpha())return source;
        try{
            RectF bounds=new RectF(0,0,source.getWidth(),source.getHeight());
            transform.mapRect(bounds);transform.postTranslate(-bounds.left,-bounds.top);
            Bitmap result=Bitmap.createBitmap(Math.round(bounds.width()),Math.round(bounds.height()),Bitmap.Config.ARGB_8888);
            Canvas canvas=new Canvas(result);
            canvas.drawColor(0xff1c0718);
            canvas.drawBitmap(source,transform,null);
            return result;
        }finally{source.recycle();}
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
