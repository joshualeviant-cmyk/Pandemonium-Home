package ru.pandemonium.home;

import android.content.*;
import android.database.Cursor;
import android.graphics.Typeface;
import android.net.Uri;
import android.provider.OpenableColumns;
import java.io.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/** Private copies allow the launcher to work after a document grant expires. */
final class FontStore {
    static final int LIMIT=16*1024*1024;
    static final class Face {
        final String id,name;
        final Typeface type;
        final File file;
        Face(String id,String name,Typeface type,File file){
            this.id=id;this.name=name;this.type=type;this.file=file;
        }
    }
    private final File dir;
    private final ContentResolver resolver;
    private final SharedPreferences labels;
    FontStore(Context context){
        dir=new File(context.getFilesDir(),"typefaces");
        resolver=context.getContentResolver();
        labels=context.getSharedPreferences("fontNames",Context.MODE_PRIVATE);
    }
    private String displayName(Uri uri){
        String name=null;
        try(Cursor c=resolver.query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(c!=null&&c.moveToFirst())name=c.getString(c.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME));
        }catch(RuntimeException ignored){ /* Some providers only implement openInputStream. */ }
        if(name==null)name=uri.getLastPathSegment();
        if(name==null)return "Мой шрифт";
        name=name.substring(name.lastIndexOf('/')+1).replaceAll("(?i)\\.(ttf|otf)$","")
            .replaceAll("[\\p{Cc}\\p{Cf}]","").trim();
        if(name.isEmpty())return "Мой шрифт";
        return name.substring(0,Math.min(72,name.length()));
    }
    private static Typeface load(File file)throws IOException {
        if(file.length()<12||file.length()>LIMIT)throw new IOException();
        try(DataInputStream in=new DataInputStream(new FileInputStream(file))){
            int signature=in.readInt();
            if(signature!=0x00010000&&signature!=0x4f54544f&&signature!=0x74727565)
                throw new IOException();
            int tables=in.readUnsignedShort();
            if(tables<1||12+16L*tables>file.length())throw new IOException();
        }
        Typeface type=new Typeface.Builder(file).build();
        if(type==null)throw new IOException();
        return type;
    }
    List<Face> list(){
        List<Face> out=new ArrayList<>();
        File[] files=dir.listFiles();
        if(files==null)return out;
        Arrays.sort(files,Comparator.comparingLong(File::lastModified).reversed());
        for(File f:files){
            String id=f.getName();
            if(!id.matches("[a-f0-9]{64}"))continue;
            try{out.add(new Face(id,labels.getString(id,"Мой шрифт"),load(f),f));}
            catch(IOException|RuntimeException ignored){ /* Isolate missing or unreadable fonts. */ }
        }
        return out;
    }
    Face add(Uri uri)throws IOException {
        if(!"content".equals(uri.getScheme()))throw new IOException();
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException();
        File tmp=File.createTempFile("import-",".tmp",dir);
        try{
            MessageDigest hash;
            try{hash=MessageDigest.getInstance("SHA-256");}
            catch(NoSuchAlgorithmException unavailable){throw new IOException(unavailable);}
            try(InputStream in=resolver.openInputStream(uri);OutputStream out=new FileOutputStream(tmp)){
                if(in==null)throw new IOException();
                byte[] block=new byte[32768];int total=0,n;
                while((n=in.read(block))!=-1){
                    if(Thread.currentThread().isInterrupted()||(total+=n)>LIMIT)throw new IOException();
                    out.write(block,0,n);hash.update(block,0,n);
                }
            }
            StringBuilder id=new StringBuilder(64);
            for(byte b:hash.digest())id.append(Integer.toHexString((b&255)+256).substring(1));
            String key=id.toString();
            Typeface type=load(tmp);
            String name=labels.getString(key,null);
            if(name==null)name=displayName(uri);
            File target=new File(dir,key);
            if(!tmp.renameTo(target))throw new IOException();
            labels.edit().putString(key,name).apply();
            return new Face(key,name,type,target);
        }finally{if(tmp.exists())tmp.delete();}
    }
    boolean remove(Face face){
        if(face.file==null||(!face.file.delete()&&face.file.exists()))return false;
        labels.edit().remove(face.id).apply();
        return true;
    }
}
