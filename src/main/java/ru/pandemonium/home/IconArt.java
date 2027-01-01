package ru.pandemonium.home;
import android.os.*;
import java.util.concurrent.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Build;
import android.util.LruCache;
import android.view.*;
import android.widget.*;
import java.util.*;

final class IconArt {
    final Home home;
    volatile IconGradient gradient;
    private volatile IconGradient pinkGradient;
    private volatile int edition;
    void restore(){
        gradient=IconGradient.read(home.prefs);
        pinkGradient=IconGradient.read(home.prefs,IconGradient.PINK_KEY);
    }
    IconGradient palette(int mode){return mode==0?gradient:mode==1?pinkGradient:null;}
    // Original apps have no icon palette. Keep their existing window link to Pandemonium.
    int linkedStyle(){return style()==1?1:0;}
    IconGradient linkedPalette(){return palette(linkedStyle());}
    void changeStyle(int mode){
        if(mode==style())return;
        home.prefs.edit().putInt("iconMode",mode).apply();
        refresh();
    }
    void applyGradient(IconGradient value){applyGradient(linkedStyle(),value);}
    void applyGradient(int mode,IconGradient value){
        if(mode==0){
            IconGradient.save(home.prefs,value);gradient=value;
        }else if(mode==1){
            android.content.SharedPreferences.Editor edit=home.prefs.edit();
            IconGradient.put(edit,IconGradient.PINK_KEY,value);
            edit.apply();pinkGradient=value;
        }else return;
        refresh();
    }
    private void refresh(){
        edition++;
        if(home.windows.mode==WindowTheme.LINKED)home.windows=new WindowTheme(WindowTheme.LINKED,linkedPalette());
        cancelRows();cache.evictAll();home.bind();
    }
    // Limit retained artwork in bytes even on very dense displays.
    final LruCache<String,Bitmap> cache=new LruCache<String,Bitmap>(12*1024*1024){
        protected int sizeOf(String key,Bitmap image){return image.getAllocationByteCount();}
    };
    final LruCache<Integer,Bitmap> previews=new LruCache<>(12);
    final Handler ui=new Handler(Looper.getMainLooper());
    final ThreadPoolExecutor worker=new ThreadPoolExecutor(1,1,6,TimeUnit.SECONDS,
        new LinkedBlockingQueue<>(),r->{
            Thread t=new Thread(()->{android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);r.run();},"LauncherIcons");t.setDaemon(true);return t;
        });
    IconArt(Home home){this.home=home;worker.allowCoreThreadTimeOut(true);}
    int style(){return home.prefs.getInt("iconMode",0);}

    // Each activity supplies its own symbol in original / monochrome modes.
    Drawable themed(Catalog.Entry e,Home.App a,boolean forced){
        return themed(e,a,forced,style());
    }
    Drawable themed(Catalog.Entry e,Home.App a,boolean forced,int mode){
        return themed(e,a,forced,mode,home.customIcons.key(a));
    }
    private Drawable themed(Catalog.Entry e,Home.App a,boolean forced,int mode,String customKey){
        Bitmap custom=home.customIcons.read(customKey);
        if(custom!=null)return new BitmapDrawable(home.getResources(),custom);
        int version=edition;
        IconGradient palette=palette(mode);
        if(palette==null)return original(e,a,forced,mode);
        // Pink mode uses the installed activity's icon even for a known catalog entry.
        String sourceId=useApp(e,a,forced,mode)?a.imageId:e!=null?e.key:"rose";
        String id="gradient:"+mode+":"+version+":"+sourceId;
        Bitmap result=cache.get(id);
        if(result==null){
            Drawable source=original(e,a,forced,mode);
            int size=Math.min(192,home.dp(66));
            result=new IconGradient.Artwork(source,size,mode==1).render(palette);
            cache.put(id,result);
        }
        return new BitmapDrawable(home.getResources(),result);
    }
    private boolean useApp(Catalog.Entry e,Home.App a,boolean forced,int mode){
        return a!=null&&(!forced||e==null)&&(mode!=0||e==null);
    }
    private Drawable original(Catalog.Entry e,Home.App a,boolean forced,int mode){
        if(useApp(e,a,forced,mode)){
            try{
                if(mode==0)return new BitmapDrawable(home.getResources(),framed(a));
                if(mode==1)return new BitmapDrawable(home.getResources(),blush(a));
                return a.info.loadIcon(home.getPackageManager());
            }catch(RuntimeException removed){ /* fall back to the local drawing */ }
        }
        if(e==null)e=Catalog.key("rose");
        return home.getResources().getDrawable(mode==1?e.pink:e.drawable,null);
    }
    Bitmap blush(Home.App a){
        String id="pink"+a.imageId;
        Bitmap image=cache.get(id);if(image!=null)return image;
        Drawable raw=a.info.loadIcon(home.getPackageManager()).mutate();
        int n=Math.min(192,home.dp(66));
        image=Bitmap.createBitmap(n,n,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(image);
        Path path=new Path();
        path.addRoundRect(0,0,n,n,n*.26f,n*.26f,Path.Direction.CW);
        c.clipPath(path);
        c.drawColor(IconGradient.PINK_BASE);
        Drawable mono=null;
        if(Build.VERSION.SDK_INT>=33&&raw instanceof AdaptiveIconDrawable)
            mono=((AdaptiveIconDrawable)raw).getMonochrome();
        if(mono!=null){
            mono=mono.mutate();
            int over=n/5;
            mono.setBounds(-over,-over,n+over,n+over);
            mono.setTint(IconGradient.PINK_INK);
            mono.draw(c);
        }else{
            int inset=raw instanceof AdaptiveIconDrawable?0:Math.round(n*.045f);
            raw.setBounds(inset,inset,n-inset,n-inset);
            raw.setColorFilter(new ColorMatrixColorFilter(new float[]{
                .095f,.198f,.051f,0,167, .195f,.344f,.09f,0,10,
                .124f,.236f,.067f,0,94, 0,0,0,1,0
            }));
            raw.draw(c);
        }
        cache.put(id,image);
        return image;
    }
    /** Keep non-catalog apps recognizable, even if they only ship a full-color bitmap. */
    Bitmap framed(Home.App a){
        String id="dark"+a.imageId;
        Bitmap image=cache.get(id);if(image!=null)return image;
        Drawable raw=a.info.loadIcon(home.getPackageManager()).mutate();
        int n=Math.min(192,home.dp(66)),m=Math.round(.645f*n),in=(n-m)/2;
        image=Bitmap.createBitmap(n,n,Bitmap.Config.ARGB_8888);
        Canvas out=new Canvas(image);
        Drawable frame=home.getResources().getDrawable(R.drawable.emptytile,null);
        frame.setBounds(0,0,n,n);frame.draw(out);
        Drawable mono=Build.VERSION.SDK_INT>=33&&raw instanceof AdaptiveIconDrawable?
                ((AdaptiveIconDrawable)raw).getMonochrome():null;
        if(mono!=null){
            int over=Math.round(.19f*m);mono=mono.mutate();
            mono.setBounds(in-over,in-over,in+m+over,in+m+over);
            mono.setTint(0xffffd6ea);mono.draw(out);
        }else{
            Bitmap tiny=Bitmap.createBitmap(m,m,Bitmap.Config.ARGB_8888);
            raw.setBounds(0,0,m,m);raw.draw(new Canvas(tiny));
            // Map the brighter / darker border to wine and the symbol to pale pink.
            int[] pixels=new int[m*m];tiny.getPixels(pixels,0,m,0,0,m,m);
            int edge=0,count=0,lo=255,hi=0;
            for(int i=0;i<pixels.length;i++){
                int c=pixels[i],y=(Color.red(c)*3+Color.green(c)*6+Color.blue(c))/10;
                if(Color.alpha(c)>96){
                    lo=Math.min(lo,y);hi=Math.max(hi,y);
                    int x=i%m,j=i/m;
                    if(x<m/6||x>=m-m/6||j<m/6||j>=m-m/6){edge+=y;count++;}
                }
                pixels[i]=(c&0xff000000)|y;
            }
            boolean invert=count>0 && 2*edge>count*(lo+hi);
            int span=Math.max(1,hi-lo);
            for(int i=0;i<pixels.length;i++){
                int c=pixels[i],level=c&255;
                int t=span<22?235:Math.max(0,Math.min(255,255*(invert?hi-level:level-lo)/span));
                pixels[i]=Color.argb(Color.alpha(c),90+t*165/255,16+t*210/255,55+t*188/255);
            }
            tiny.setPixels(pixels,0,m,0,0,m,m);
            Path clip=new Path();clip.addRoundRect(in,in,in+m,in+m,.24f*m,.24f*m,Path.Direction.CW);
            out.clipPath(clip);out.drawBitmap(tiny,in,in,null);
        }
        cache.put(id,image);return image;
    }
    private String thumbnailKey(Catalog.Entry entry,Home.App app,int size,int mode,String custom){
        if(custom!=null)return "thumb:"+size+":custom:"+custom;
        return "thumb:"+size+":"+mode+":"+(mode==2?0:edition)+":"+(entry==null?"-":entry.key)+
            (app!=null&&(mode!=0||entry==null)?":"+app.imageId:"");
    }
    private Bitmap loadThumbnail(String id,Catalog.Entry entry,Home.App app,int size,int mode,String custom){
        Bitmap cached=cache.get(id);if(cached!=null)return cached;
        Drawable src=themed(entry,app,app==null,mode,custom);
        Bitmap bmp=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
        src.setBounds(0,0,size,size);src.draw(new Canvas(bmp));
        bmp.prepareToDraw();cache.put(id,bmp);return bmp;
    }
    // Warm up the next few rows in the direction of travel. Visible work takes priority.
    private Runnable lookahead;
    private interface RowTask extends Runnable {}
    void follow(AbsListView list,int size,int ahead){
        list.setOnScrollListener(new AbsListView.OnScrollListener(){
            int prev=-1,oldTotal,oldVisible;
            public void onScrollStateChanged(AbsListView v,int state){}
            public void onScroll(AbsListView v,int first,int visible,int total){
                if(visible==0||worker.isShutdown()||(first==prev&&total==oldTotal&&visible==oldVisible))return;
                int dir=first<prev?-1:1,mode=style();
                prev=first;oldVisible=visible;oldTotal=total;
                if(lookahead!=null)worker.remove(lookahead);
                Catalog.Entry[] entries=new Catalog.Entry[ahead];
                Home.App[] apps=new Home.App[ahead];
                int n=0;
                for(int pos=dir==1?first+visible:first-1;n<ahead&&pos>=0&&pos<total;pos+=dir){
                    if(pos>=v.getAdapter().getCount())break;
                    Object item=v.getAdapter().getItem(pos);
                    if(item instanceof Home.App){
                        apps[n]=(Home.App)item;entries[n]=home.binding.resolve(apps[n]);
                    }else entries[n]=(Catalog.Entry)item;
                    n++;
                }
                if(n==0)return;
                final int count=n;
                lookahead=()->{
                    for(int i=0;i<count&&!worker.isShutdown()&&worker.getQueue().isEmpty();i++){
                        String custom=home.customIcons.key(apps[i]);
                        String id=thumbnailKey(entries[i],apps[i],size,mode,custom);
                        try{loadThumbnail(id,entries[i],apps[i],size,mode,custom);}
                        catch(RuntimeException ignored){ /* removed mid-scroll */ }
                    }
                };
                worker.execute(lookahead);
            }
        });
    }
    // A row may be recycled before decoding finishes. A task may only update its own view.
    void thumbnail(ImageView view,Catalog.Entry entry,Home.App app,int size){
        final int mode=style();
        // Freeze both the source and its cache key before handing work to the decoder.
        String custom=home.customIcons.key(app);
        String id=thumbnailKey(entry,app,size,mode,custom);
        Object last=view.getTag();
        if(last instanceof Runnable)worker.remove((Runnable)last);
        Bitmap ready=cache.get(id);
        if(ready!=null){view.setTag(id);view.setImageBitmap(ready);return;}
        view.setImageDrawable(null);
        Runnable task=new RowTask(){
            public void run(){
                if(worker.isShutdown())return;
                final Bitmap result;
                try{result=loadThumbnail(id,entry,app,size,mode,custom);}
                catch(RuntimeException unavailable){
                    ui.post(()->{if(view.getTag()==this)view.setImageResource(R.drawable.rose);});return;
                }
                ui.post(()->{
                    if(!worker.isShutdown()&&view.getTag()==this){view.setTag(id);view.setImageBitmap(result);}
                });
            }
        };
        view.setTag(task);
        if(!worker.isShutdown())worker.execute(task);
    }
    void cancelRows(){
        if(lookahead!=null)worker.remove(lookahead);
        worker.getQueue().removeIf(r->r instanceof RowTask);
        lookahead=null;
    }
    // A stale decode can finish after a package replacement. Its imageId cannot
    // collide with the replacement, even if the activity name did not change.
    void invalidateApps(Set<String> pkgs){
        if(pkgs==null){cache.evictAll();return;}
        for(String key:cache.snapshot().keySet()){
            int slash=key.indexOf('/');
            if(slash<0)continue;
            int start=key.startsWith("thumb:")||key.startsWith("gradient:")?key.lastIndexOf(':',slash)+1:4;
            if(pkgs.contains(key.substring(start,slash)))cache.remove(key);
        }
    }
    void trim(){
        cache.trimToSize(1024*1024);
        previews.trimToSize(4);
        if(lookahead!=null){worker.remove(lookahead);lookahead=null;}
    }
    void release(){worker.shutdownNow();ui.removeCallbacksAndMessages(null);previews.evictAll();cache.evictAll();}
    Drawable preview(int group){
        Bitmap existing=previews.get(group);
        if(existing!=null)return new BitmapDrawable(home.getResources(),existing);
        // Draw the same icons in their fixed 3 x 3 positions as on page one of the folder.
        int n=Math.min(200,home.dp(74));
        Bitmap bitmap=Bitmap.createBitmap(n,n,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(bitmap);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(style()==1?0x880e0410:0xea26081c);
        IconGradient palette=palette(style());
        if(palette!=null)p.setShader(palette.shader(n,false));
        float r=.245f*n;
        c.drawRoundRect(1,1,n-1,n-1,r,r,p);
        p.setStyle(Paint.Style.STROKE);p.setColor(0x99ff9aca);p.setStrokeWidth(.015f*n);
        if(palette!=null)p.setShader(palette.shader(n,true));
        c.drawRoundRect(2,2,n-2,n-2,r,r,p);
        int k=0;
        for(int id:home.board.groups.get(group).slots){
            if(home.empty(id))continue;
            Drawable icon=themed(home.style(id,home.bound[id]),home.bound[id],!home.board.at(id).art.isEmpty());
            int x=Math.round(n*(.067f+.296f*(k%3))),y=Math.round(n*(.067f+.296f*(k/3)));
            int size=Math.round(n*.274f);
            icon.setBounds(x,y,x+size,y+size);
            icon.draw(c);
            if(++k==9)break;
        }
        if(k==0){
            p.setStyle(Paint.Style.FILL);p.setColor(0xfff6b4d2);
            c.drawRoundRect(n*.22f,n*.37f,n*.78f,n*.70f,n*.04f,n*.04f,p);
            c.drawRoundRect(n*.22f,n*.29f,n*.48f,n*.46f,n*.04f,n*.04f,p);
        }
        previews.put(group,bitmap);
        return new BitmapDrawable(home.getResources(),bitmap);
    }
}
