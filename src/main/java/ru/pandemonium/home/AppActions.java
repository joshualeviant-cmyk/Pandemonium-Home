package ru.pandemonium.home;

import android.app.Activity;
import android.content.*;
import android.content.pm.ApplicationInfo;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputFilter;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.*;

import static ru.pandemonium.home.Home.*;
import static ru.pandemonium.home.Rose.*;

/** Actions always target a resolved launcher component, never an approximate name match. */
final class AppActions {
    static final int UNINSTALL=1710;
    private static final String PENDING="removal.request";
    private final Home h;
    private Bundle pending;
    AppActions(Home home){h=home;}
    void restore(Bundle state){if(state!=null)pending=state.getBundle(PENDING);}
    void save(Bundle state){if(pending!=null)state.putBundle(PENDING,pending);}
    boolean hidden(String pkg){return h.board.appPrefs.hidden.containsKey(pkg);}
    String alias(App app){return h.board.appPrefs.names.get(app.id.flattenToString());}
    String name(App app){
        String nickname=alias(app);
        return nickname==null?app.label:nickname;
    }
    boolean live(App a){
        return a!=null&&!hidden(a.pkg)&&!h.getPackageName().equals(a.pkg)&&h.components.containsKey(a.id.flattenToString());
    }
    boolean check(App a){
        if(live(a))return true;
        h.notice("Приложение больше недоступно.");return false;
    }
    static boolean system(App a){
        ApplicationInfo info=a.info.activityInfo.applicationInfo;
        return info!=null&&(info.flags&(ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))!=0;
    }
    App certain(int slot){
        if(slot<0||slot>=h.bound.length)return null;
        App a=h.bound[slot];
        return a!=null&&!h.binding.isSuggestion(slot,a)?a:null;
    }
    void drawer(App a){
        if(!check(a))return;
        ArrayList<String> labels=new ArrayList<>();
        ArrayList<Runnable> actions=new ArrayList<>();
        labels.add("На рабочий стол");actions.add(()->{
            h.pickFor(-3,a);h.notice("Ярлык добавлен");
        });
        menu(-1,a,labels,actions);
    }
    void menu(int slot,App app,List<String> extra,List<Runnable> more){
        String title=slot<0?name(app):h.caption(slot);
        ArrayList<String> labels=new ArrayList<>();
        ArrayList<Runnable> actions=new ArrayList<>();
        if(app!=null){
            labels.add("О приложении");actions.add(()->info(app));
            labels.add("Свой значок");actions.add(()->new IconEditor(h,app,null).open());
            labels.add("Переименовать");actions.add(()->rename(slot,app));
            labels.add("Скрыть приложение");actions.add(()->confirmHide(app));
            if(!system(app)){
                labels.add("Удалить приложение");actions.add(()->uninstall(app));
            }
        }
        int split=labels.size();
        labels.addAll(extra);actions.addAll(more);
        Board.Item original=slot<0?null:h.board.at(slot);
        RoseSheet.Builder sheet=new RoseSheet.Builder(h).setTitle(title);
        if(app!=null)sheet.application(app,split);
        h.present(sheet.setItems(labels.toArray(new String[0]),(d,n)->{
            if(slot>=0&&(slot>=h.board.size()||h.board.at(slot)!=original)){
                h.notice("Раскладка изменилась. Выбери значок ещё раз.");return;
            }
            if(app!=null&&!check(app))return;
            if(slot>=0&&app!=null&&(certain(slot)==null||!app.id.equals(certain(slot).id))){
                h.notice("Назначение ярлыка изменилось. Открой меню ещё раз.");return;
            }
            actions.get(n).run();
        }).create());
    }
    private Uri uri(App app){return Uri.fromParts("package",app.pkg,null);}
    void info(App app){
        if(!check(app))return;
        try{h.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,uri(app)));}
        catch(ActivityNotFoundException|SecurityException ex){
            try{h.startActivity(new Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS));}
            catch(ActivityNotFoundException|SecurityException unavailable){h.notice("Открой раздел «Приложения» в настройках телефона.");}
        }
    }
    void uninstall(App app){
        if(!check(app))return;
        if(system(app)){info(app);return;}
        // Do not change any shortcuts on launch or cancellation. Keep a snapshot
        // for the case where Android kills Home under the system confirmation.
        pending=new Bundle();pending.putString("pkg",app.pkg);
        for(int i:copies(app.pkg,false))pending.putString("slot"+i,h.board.at(i).encode().toString());
        try{
            Intent intent=new Intent(Intent.ACTION_UNINSTALL_PACKAGE,uri(app)).putExtra(Intent.EXTRA_RETURN_RESULT,true);
            h.startActivityForResult(intent,UNINSTALL);
        }catch(ActivityNotFoundException|SecurityException unavailable){
            pending=null;
            h.notice("Запрос удаления недоступен. Открываю сведения о приложении.");
            info(app);
        }
    }
    void result(int result){
        if(pending==null)return;
        String pkg=pending.getString("pkg");
        if(result==Activity.RESULT_OK)h.index.removed(pkg);
        else{
            pending=null;
            if(result!=Activity.RESULT_CANCELED){
                h.notice("Android не смог удалить приложение. Проверь «О приложении».");
                h.index.changed(pkg);
            }
        }
    }
    private ArrayList<Integer> copies(String pkg,boolean includeSuggestions){
        ArrayList<Integer> ids=new ArrayList<>();
        for(int i=0;i<h.board.size();i++){
            Board.Item item=h.board.at(i);
            if(item.group>=0||item.empty()||item.home())continue;
            App a=i<h.bound.length?h.bound[i]:null;
            if(item.app.startsWith(pkg+"/")||a!=null&&pkg.equals(a.pkg)&&
                    (includeSuggestions||!h.binding.isSuggestion(i,a)))ids.add(i);
        }
        return ids;
    }
    /** Called with the OLD binding table and a PM-verified package removal. */
    boolean removed(String pkg){
        Board b=h.board;
        Set<Integer> ids=new HashSet<>(copies(pkg,false));
        if(pending!=null&&pkg.equals(pending.getString("pkg"))){
            for(int i=0;i<b.size();i++){
                String old=pending.getString("slot"+i);
                if(old!=null&&old.equals(b.at(i).encode().toString()))ids.add(i);
            }
            pending=null;
        }
        for(int id:ids)b.items.set(id,new Board.Item("-"));
        boolean hidden=b.appPrefs.hidden.remove(pkg)!=null;
        boolean named=b.appPrefs.names.keySet().removeIf(k->k.startsWith(pkg+"/"));
        return hidden||named||!ids.isEmpty();
    }

    void rename(int slot,App app){
        Board.Item item=slot<0?null:h.board.at(slot);
        String current=slot<0?name(app):h.caption(slot);
        String original=app!=null?app.label:h.defaultCaption(slot);
        LinearLayout form=col(h);
        TextView tip=label(h,app==null?"Название этого ярлыка":"Название в Pandemonium Home",14,SOFT);
        tip.setPadding(h.dp(3),h.dp(3),h.dp(3),h.dp(8));form.addView(tip);
        EditText text=new EditText(h);text.setSingleLine(true);text.setTextSize(17);
        text.setFilters(new InputFilter[]{new InputFilter.LengthFilter(48)});
        text.setText(current.replace('\n',' '));text.setSelectAllOnFocus(true);
        text.setHint(original.replace('\n',' '));Rose.field(h,text);
        form.addView(text,lp(MATCH,WRAP));
        TextView clear=label(h,"Вернуть исходное название",14,BUD);
        clear.setMinHeight(h.dp(46));clear.setPadding(h.dp(6),0,h.dp(4),0);
        clear.setBackground(tap(h,12));clear.setOnClickListener(v->{text.setText("");text.requestFocus();});
        form.addView(clear,lp(MATCH,WRAP));
        RoseSheet sheet=new RoseSheet.Builder(h).setTitle("Переименовать").setView(form)
            .setNegativeButton("Отмена",null)
            .setPositiveButton("Сохранить",(d,k)->{
                if(slot>=0&&(slot>=h.board.size()||item!=h.board.at(slot)))return;
                if(app!=null&&!check(app))return;
                String value=text.getText().toString().replace('\n',' ').replace('\r',' ').trim();
                if(value.equals(current.replace('\n',' ')))return;
                if(app==null)item.title=value.equals(original.replace('\n',' '))?"":value;
                else{
                    String id=app.id.flattenToString();
                    if(value.isEmpty()||value.equals(original))h.board.appPrefs.names.remove(id);
                    else h.board.appPrefs.names.put(id,value);
                    for(int i=0;i<h.bound.length;i++)
                        if(h.bound[i]!=null&&h.bound[i].id.equals(app.id))h.board.at(i).title="";
                }
                h.save();
            }).create();
        text.setImeOptions(EditorInfo.IME_ACTION_DONE);
        text.setOnEditorActionListener((v,a,event)->{
            if(a!=EditorInfo.IME_ACTION_DONE)return false;
            sheet.getButton(DialogInterface.BUTTON_POSITIVE).performClick();return true;
        });
        sheet.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE|
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        h.present(sheet);text.requestFocus();text.selectAll();
    }
    void confirmHide(App app){
        String who=name(app);
        String other="";
        for(App a:h.apps)if(a.pkg.equals(app.pkg)&&!a.id.equals(app.id)){
            other=" Другие значки этого же пакета тоже скроются.";break;
        }
        h.present(new RoseSheet.Builder(h).setTitle("Скрыть «"+who+"»?")
            .setMessage("Ярлыки исчезнут с рабочего стола, из папок, поиска и списка приложений."+other+
                "\n\nЧтобы вернуть их, открой настройки лаунчера → «Рабочий стол» → «Скрытые приложения».")
            .setNegativeButton("Отмена",null).setPositiveButton("Скрыть",(d,k)->hide(app)).create());
    }
    void hide(App app){
        if(!check(app))return;
        h.board.appPrefs.hide(h.board,app.pkg,name(app),copies(app.pkg,true));
        h.save();h.notice("Приложение скрыто в Pandemonium Home");
    }
    void reveal(String pkg){
        if(!hidden(pkg))return;
        h.board.appPrefs.reveal(h.board,pkg,h.screen);
        h.save();
    }
    void manage(){
        h.present(new RoseSheet.Builder(h).setTitle("Скрытые приложения")
            .back(()->new HomeSettings(h).open(1)).body(this::hiddenList).create());
    }
    private View hiddenList(RoseSheet sheet){
        LinearLayout body=col(h);
        TextView tip=label(h,"Скрытие действует только в лаунчере. Приложения доступны через настройки телефона.",14,SOFT);
        tip.setMaxLines(5);tip.setPadding(h.dp(3),h.dp(5),h.dp(3),h.dp(14));
        body.addView(tip,lp(MATCH,WRAP));
        LinearLayout rows=col(h);rows.setBackground(surface(h,18,0x1af38ebe,0x0dffbeeb,LINE));
        body.addView(rows,lp(MATCH,WRAP));
        TextView empty=label(h,"Нет скрытых приложений",16,PAPER);
        empty.setGravity(Gravity.CENTER);empty.setMinHeight(h.dp(70));
        body.addView(empty,lp(MATCH,WRAP));
        empty.setVisibility(h.board.appPrefs.hidden.isEmpty()?View.VISIBLE:View.GONE);
        for(Map.Entry<String,AppPreferences.Hidden> e:h.board.appPrefs.hidden.entrySet()){
            String pkg=e.getKey(),label=e.getValue().label;
            LinearLayout line=row(h);line.setMinimumHeight(h.dp(68));
            line.setPadding(h.dp(11),h.dp(9),h.dp(10),h.dp(9));line.setBackground(tap(h,16));
            ImageView image=new ImageView(h);
            App a=h.packages.get(pkg);
            if(a!=null)h.icons.thumbnail(image,h.binding.resolve(a),a,Math.min(192,h.dp(40)));
            else image.setImageResource(R.drawable.ui_hidden);
            line.addView(image,lp(h.dp(40),h.dp(40)));
            LinearLayout title=col(h);title.setPadding(h.dp(11),0,h.dp(7),0);
            TextView name=label(h,label,16,PAPER);name.setTypeface(h.fonts.menu(MEDIUM));name.setMaxLines(2);
            title.addView(name);
            TextView packageName=label(h,pkg,11,MUTED);packageName.setMaxLines(2);
            title.addView(packageName);line.addView(title,weight());
            TextView show=label(h,"Показать",14,BUD);show.setTypeface(h.fonts.menu(MEDIUM));
            show.setGravity(Gravity.CENTER);show.setPadding(h.dp(11),h.dp(8),h.dp(11),h.dp(8));
            show.setBackground(surface(h,16,0x44bc487e,0x304d1234,LINE));
            line.addView(show,lp(WRAP,WRAP));
            line.setContentDescription("Показать "+label+", "+pkg);
            line.setOnClickListener(v->{
                if(!sheet.isShowing())return;
                reveal(pkg);rows.removeView(line);
                if(rows.getChildCount()==0)empty.setVisibility(View.VISIBLE);
                h.notice("«"+label+"» снова видно в лаунчере");
            });
            rows.addView(line,lp(MATCH,WRAP));
        }
        return body;
    }
}
