package ru.pandemonium.home;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.io.IOException;
import static ru.pandemonium.home.Home.*;
import static ru.pandemonium.home.Rose.*;

/** A picker round trip carries a component name, never a row number or a bitmap. */
final class IconEditor {
    static final int PICK=2010;
    private static final String TARGET="icon.target", QUERY="icon.query";
    private final Home h;
    private final String component,query;
    private RoseSheet sheet;
    private IconCrop draft;
    private boolean returned,busy;
    private Uri picked;

    IconEditor(Home home,App app,String query){this(home,app.id.flattenToString(),query);}
    private IconEditor(Home home,String target,String search){
        h=home;component=target;query=search;
    }
    void save(Bundle state){
        state.putString(TARGET,component);state.putString(QUERY,query);
        if(returned){state.putBoolean("icon.returned",true);state.putParcelable("icon.uri",picked);}
    }
    static IconEditor restore(Home h,Bundle state){
        if(state==null||!state.containsKey(TARGET))return null;
        IconEditor e=new IconEditor(h,state.getString(TARGET),state.getString(QUERY));
        e.returned=state.getBoolean("icon.returned");e.picked=state.getParcelable("icon.uri");
        return e;
    }
    private App app(){return h.components.get(component);}
    private void back(){if(query!=null)h.pickIconApp(query);}
    void open(){
        App a=app();
        if(!h.applications.check(a))return;
        RoseSheet.Builder builder=new RoseSheet.Builder(h).setTitle("Свой значок")
            .body(d->content(a))
            .setPositiveButton(draft==null?"Выбрать файл":"Применить",null);
        if(query!=null)builder.back(this::back);
        if(draft!=null)builder.setNegativeButton("Другой файл",null);
        else if(h.customIcons.key(a)!=null)builder.setNegativeButton("Сбросить",(d,k)->{
            if(h.applications.check(app())){h.customIcons.assign(app(),null,null);back();}
        });
        sheet=builder.create();
        Button main=sheet.getButton(DialogInterface.BUTTON_POSITIVE);
        if(draft==null)main.setOnClickListener(v->choose());
        else{
            main.setOnClickListener(v->apply());
            sheet.getButton(DialogInterface.BUTTON_NEGATIVE).setOnClickListener(v->choose());
        }
        h.present(sheet);
    }
    private View content(App app){
        boolean compact=h.root.getHeight()-h.topInset-h.bottomInset<h.dp(610);
        LinearLayout body=col(h);
        FrameLayout card=new FrameLayout(h);
        card.setBackground(surface(h,19,0xff481332,0xff1a0715,LINE));card.setClipToOutline(true);
        Drawable wall=h.wall.getDrawable();
        if(wall!=null&&wall.getConstantState()!=null){
            ImageView image=new ImageView(h);
            image.setImageDrawable(wall.getConstantState().newDrawable(h.getResources()));
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            card.addView(image,new FrameLayout.LayoutParams(MATCH,MATCH));
        }
        LinearLayout content=col(h);content.setGravity(Gravity.CENTER);
        content.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0x75150719,0x78150619,0xe90d0411}));
        View sample;
        if(draft==null){
            ImageView icon=new ImageView(h);
            icon.setImageDrawable(h.icons.themed(h.binding.resolve(app),app,false));
            icon.setContentDescription("Текущий значок");
            icon.setOnClickListener(v->choose());sample=icon;
        }else sample=draft.preview;
        int side=h.dp(compact?80:116);
        content.addView(sample,lp(side,side));
        TextView name=h.text(h.applications.name(app),16,Color.WHITE);
        name.setTypeface(h.fonts.label(Typeface.DEFAULT));name.setShadowLayer(4,0,1,Color.BLACK);
        name.setPadding(h.dp(8),h.dp(7),h.dp(8),0);content.addView(name,lp(MATCH,WRAP));
        TextView pkg=h.text(app.pkg,12,0xfff0e2ec);
        pkg.setTypeface(Typeface.DEFAULT);content.addView(pkg,lp(MATCH,WRAP));
        card.addView(content,new FrameLayout.LayoutParams(MATCH,MATCH));
        card.setForeground(surface(h,19,0,0,0x55ffb7d6));
        body.addView(card,lp(MATCH,h.dp(compact?145:202)));
        if(draft==null){
            String message=h.customIcons.key(app)==null?
                "Выбери PNG, JPG или WebP. Значок изменится на рабочем столе, в папках и в списке приложений.":
                "Выбери другую картинку или нажми «Сбросить», чтобы вернуть прежние значки этого приложения.";
            TextView detail=label(h,message,14,SOFT);
            detail.setPadding(h.dp(5),h.dp(14),h.dp(5),h.dp(3));detail.setMaxLines(6);
            body.addView(detail,lp(MATCH,WRAP));
        }else draft.controls(body,compact);
        return body;
    }
    private void choose(){
        if(busy||h.pickingIcon!=null||!h.applications.check(app()))return;
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*")
            .addCategory(Intent.CATEGORY_OPENABLE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        h.pickingIcon=this;
        try{h.startActivityForResult(intent,PICK);}
        catch(ActivityNotFoundException|SecurityException ex){
            try{h.startActivityForResult(intent.setAction(Intent.ACTION_GET_CONTENT),PICK);}
            catch(RuntimeException failure){h.pickingIcon=null;h.notice("Не удалось открыть выбор файла.");}
        }
    }
    void result(int code,Intent data){
        returned=true;picked=code==Activity.RESULT_OK&&data!=null?data.getData():null;
        if(picked==null&&code==Activity.RESULT_OK&&data!=null&&data.getClipData()!=null&&data.getClipData().getItemCount()>0)
            picked=data.getClipData().getItemAt(0).getUri();
        deliver();
    }
    // A result may arrive before the first installed-app snapshot after recreation.
    void deliver(){
        if(!returned||!h.index.ready)return;
        returned=false;h.pickingIcon=null;
        if(sheet!=null&&!current())return;
        if(!h.applications.check(app())){if(sheet!=null)sheet.dismiss();return;}
        if(sheet==null)open();
        Uri uri=picked;picked=null;
        if(uri==null)return;
        progress("Загрузка…");
        h.icons.worker.execute(()->{
            try{
                Bitmap image=PickedImage.read(h.getApplicationContext(),uri,true);
                h.icons.ui.post(()->{
                    if(!current()){image.recycle();return;}
                    if(!h.applications.live(app())){image.recycle();sheet.dismiss();return;}
                    busy=false;draft=new IconCrop(h,image);open();
                });
            }catch(IOException|RuntimeException|OutOfMemoryError ex){
                error("Не удалось открыть картинку. Выбери другой файл до 64 МБ.");
            }
        });
    }
    private boolean current(){
        return !h.isFinishing()&&!h.isDestroyed()&&h.overlay==sheet&&sheet.isShowing();
    }
    private void progress(String message){
        busy=true;
        for(Button b:sheet.buttons.values())b.setEnabled(false);
        sheet.getButton(DialogInterface.BUTTON_POSITIVE).setText(message);
    }
    private void error(String message){
        h.icons.ui.post(()->{
            if(!current())return;
            busy=false;
            for(Button b:sheet.buttons.values())b.setEnabled(true);
            sheet.getButton(DialogInterface.BUTTON_POSITIVE).setText(draft==null?"Выбрать файл":"Применить");
            h.notice(message);
        });
    }
    private void apply(){
        if(busy||!h.applications.check(app()))return;
        Bitmap image=draft.result();
        progress("Сохранение…");
        h.icons.worker.execute(()->{
            try{
                String key=h.customIcons.write(image);
                h.icons.ui.post(()->{
                    if(!current()||!h.applications.check(app())){
                        h.customIcons.file(key).delete();
                        if(current())sheet.dismiss();
                        return;
                    }
                    h.customIcons.assign(app(),key,image);
                    sheet.dismiss();back();
                });
            }catch(IOException|RuntimeException|OutOfMemoryError ex){
                error("Не удалось сохранить значок. Проверь свободное место.");
            }
        });
    }
}
