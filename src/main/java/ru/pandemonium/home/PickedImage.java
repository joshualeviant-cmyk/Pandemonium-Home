package ru.pandemonium.home;

import android.content.*;
import android.graphics.*;
import android.media.ExifInterface;
import android.net.Uri;
import java.io.*;

/** A provider may expose a non-seekable stream. Read once, bound the decode,
 *  respect EXIF and preserve transparency for artwork. */
final class PickedImage {
    static Bitmap read(Context context,Uri uri,boolean icon) throws IOException {
        if(!ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()))throw new IOException("Not a document");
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
            return normalized(source,icon);
        }finally{source.delete();}
    }

    private static Bitmap normalized(File file,boolean icon) throws IOException {
        String path=file.getPath();
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inJustDecodeBounds=true;
        BitmapFactory.decodeFile(path,options);
        int w=options.outWidth,h=options.outHeight;
        if(w<=0||h<=0||Math.max(w,h)>65535)throw new IOException("Invalid dimensions");
        options.inSampleSize=1;
        while((long)w*h>(icon?1200000:4500000)||Math.max(w,h)>(icon?1400:3200)){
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
        if(transform.isIdentity()&&(icon||!source.hasAlpha()))return source;
        try{
            RectF bounds=new RectF(0,0,source.getWidth(),source.getHeight());
            transform.mapRect(bounds);transform.postTranslate(-bounds.left,-bounds.top);
            Bitmap result=Bitmap.createBitmap(Math.round(bounds.width()),Math.round(bounds.height()),Bitmap.Config.ARGB_8888);
            Canvas canvas=new Canvas(result);
            if(!icon)canvas.drawColor(0xff1c0718);
            canvas.drawBitmap(source,transform,null);
            return result;
        }finally{source.recycle();}
    }
}
