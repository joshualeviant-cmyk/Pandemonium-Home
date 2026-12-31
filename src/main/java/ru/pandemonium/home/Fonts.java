package ru.pandemonium.home;

import android.app.Activity;
import android.content.*;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.widget.TextView;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import static ru.pandemonium.home.FontStore.Face;

/** Font choices belong to the launcher. Third-party widgets keep their own text. */
final class Fonts {
    static final int TIME=0,DATE=1,LABELS=2,MENU=3,ALL=4,PICK=1910;
    static final String[] ROLES={"Часы","Дата","Подписи","Меню","Для всего лаунчера"};
    static final String THEME="theme";
    final Home h;
    final FontStore store;
    final Map<String,Face> faces=new LinkedHashMap<>();
    final ExecutorService imports=Executors.newSingleThreadExecutor();
    final String[] active=new String[ALL];
    private final Typeface dial,rose;
    private FontEditor pending;
    private boolean loading=true;
    private boolean openWhenReady;
    boolean busy;

    Fonts(Home home,Bundle state){
        h=home;store=new FontStore(h);
        dial=h.getResources().getFont(R.font.sul_dial);
        rose=h.getResources().getFont(R.font.pandemonium);
        builtin(THEME,"Как в теме",null);
        builtin("rose","Pandemonium",rose);
        builtin("dial","Sul Dial",dial);
        builtin("sans","Системный",Typeface.DEFAULT);
        builtin("serif","С засечками",Typeface.SERIF);
        builtin("mono","Моноширинный",Typeface.MONOSPACE);
        for(int i=0;i<ALL;i++)active[i]=h.prefs.getString("font."+i,THEME);
        if(state!=null&&state.containsKey("font.draft")){
            pending=new FontEditor(this,state.getStringArray("font.draft"));
            pending.role=state.getInt("font.role");
        }
        h.icons.worker.execute(()->{
            List<Face> saved=store.list();
            h.icons.ui.post(()->{
                if(closed())return;
                for(Face f:saved)faces.putIfAbsent(f.id,f);
                loading=false;
                boolean update=false;
                for(int i=0;i<ALL;i++){
                    if(!faces.containsKey(active[i]))active[i]=THEME;
                    if(faces.get(active[i]).file!=null)update=true;
                }
                if(update)refresh();
                if(openWhenReady&&h.overlay!=null&&h.overlay.isShowing())edit();
                openWhenReady=false;
            });
        });
    }
    private void builtin(String key,String name,Typeface t){faces.put(key,new Face(key,name,t,null));}
    void save(Bundle state){
        if(pending!=null){
            state.putStringArray("font.draft",pending.draft);
            state.putInt("font.role",pending.role);
        }
    }
    Typeface resolve(String id,Typeface fallback){
        Face face=faces.get(id);
        return face==null||face.type==null?fallback:face.type;
    }
    Typeface menu(Typeface fallback){return resolve(active[MENU],fallback);}
    Typeface label(Typeface fallback){return resolve(active[LABELS],fallback);}
    Typeface theme(int role){return role==TIME?dial:role==DATE?rose:Typeface.DEFAULT;}
    boolean custom(int role){return !THEME.equals(active[role])&&faces.containsKey(active[role]);}
    void edit(){
        if(loading){openWhenReady=true;return;}
        new FontEditor(this,active).open();
    }
    void apply(String[] choices){
        SharedPreferences.Editor editor=h.prefs.edit();
        for(int i=0;i<ALL;i++){
            active[i]=faces.containsKey(choices[i])?choices[i]:THEME;
            editor.putString("font."+i,active[i]);
        }
        editor.apply();refresh();
    }
    void styleDesk(){
        h.dial.setTypeface(resolve(active[TIME],dial));
        h.date.setTypeface(resolve(active[DATE],rose));
        h.title.setTypeface(label(rose));
        h.handle.setTypeface(label(Typeface.DEFAULT));
        fit(h.handle,custom(LABELS),Math.round(TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,12,h.getResources().getDisplayMetrics())));
    }
    private void refresh(){styleDesk();h.bind();}
    static void fit(TextView view,boolean auto,int max){
        if(auto&&max>2){
            if(view.getAutoSizeMaxTextSize()!=max)
                view.setAutoSizeTextTypeUniformWithConfiguration(Math.max(1,max/3),max,1,TypedValue.COMPLEX_UNIT_PX);
        }else{
            if(view.getAutoSizeTextType()!=TextView.AUTO_SIZE_TEXT_TYPE_NONE)
                view.setAutoSizeTextTypeWithDefaults(TextView.AUTO_SIZE_TEXT_TYPE_NONE);
            view.setTextSize(TypedValue.COMPLEX_UNIT_PX,max);
        }
    }
    void pick(FontEditor editor){
        if(busy)return;
        // Android providers can advertise fonts as application/octet-stream.
        // Check actual font bytes when copying instead of trusting a MIME filter.
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        pending=editor;
        try{h.startActivityForResult(intent,PICK);}
        catch(ActivityNotFoundException|SecurityException e){
            try{h.startActivityForResult(intent.setAction(Intent.ACTION_GET_CONTENT),PICK);}
            catch(RuntimeException failure){pending=null;h.notice("Не удалось открыть выбор файла.");}
        }
    }
    void result(int code,Intent data){
        if(busy||pending==null)return;
        FontEditor editor=pending;pending=null;
        Uri uri=data==null?null:data.getData();
        if(code!=Activity.RESULT_OK||uri==null){
            if(h.overlay==null)editor.choose(editor.role);
            return;
        }
        busy=true;
        android.app.Dialog origin=h.overlay;
        imports.execute(()->{
            Face result=null;
            try{result=store.add(uri);}
            catch(IOException|RuntimeException ignored){ /* Keep the previous draft. */ }
            final Face loaded=result;
            h.icons.ui.post(()->{
                if(closed())return;
                busy=false;
                if(loaded!=null)faces.put(loaded.id,loaded);
                else h.notice("Не удалось добавить шрифт. Выбери файл TTF или OTF до 16 МБ.");
                if(h.overlay!=origin)return;
                if(loaded!=null)editor.select(loaded.id);
                else if(origin==null)editor.choose(editor.role);
            });
        });
    }
    void remove(Face face,FontEditor editor){
        if(face.file==null||busy)return;
        if(!store.remove(face)){h.notice("Не удалось удалить шрифт.");editor.open();return;}
        faces.remove(face.id);
        boolean inUse=false;
        for(int i=0;i<ALL;i++){
            if(face.id.equals(active[i]))inUse=true;
            if(face.id.equals(editor.draft[i]))editor.draft[i]=THEME;
        }
        if(inUse)apply(active);
        editor.choose(editor.role);
    }
    private boolean closed(){return imports.isShutdown()||h.isFinishing()||h.isDestroyed();}
    void close(){imports.shutdownNow();pending=null;}
}
