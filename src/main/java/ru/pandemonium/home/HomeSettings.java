package ru.pandemonium.home;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import static ru.pandemonium.home.Rose.*;
import static ru.pandemonium.home.Home.*;

/** Settings are live. Toggling a label or choosing wallpaper leaves the controls open. */
final class HomeSettings {
    static final String[] STYLES={"Pandemonium","Розовые","Оригинальные"};
    final Home h;
    final TextView[] tabs=new TextView[2];
    final LinearLayout[] pages=new LinearLayout[2];
    final Switch[] switches=new Switch[2];
    RoseSheet sheet;
    int tab;
    final boolean compact;

    HomeSettings(Home home){
        h=home;
        compact=h.root.getHeight()-h.topInset-h.bottomInset<h.dp(550);
    }
    void open(int active){
        h.moves.cancel();tab=active;
        h.present(new RoseSheet.Builder(h).setTitle("Настройки").body(this::create).create());
    }
    View create(RoseSheet window){
        sheet=window;
        LinearLayout content=col(h);
        LinearLayout rail=row(h);tabs(h,rail);
        for(int i=0;i<2;i++){
            int n=i;
            TextView t=tabs[i]=label(h,i==0?"Оформление":"Рабочий стол",14,PAPER);
            t.setPadding(h.dp(2),h.dp(6),h.dp(2),h.dp(6));t.setMinHeight(h.dp(40));
            t.setGravity(Gravity.CENTER);t.setMaxLines(2);t.setOnClickListener(v->choose(n));
            rail.addView(t,weight());
        }
        content.addView(rail,lp(MATCH,WRAP));
        FrameLayout bay=new FrameLayout(h);bay.setMeasureAllChildren(!compact&&!h.board.canUndo());
        content.addView(bay,lp(MATCH,WRAP));
        pages[0]=appearance();pages[1]=controls();
        for(View body:pages)bay.addView(body,new FrameLayout.LayoutParams(MATCH,WRAP));
        choose(tab);return content;
    }
    void choose(int active){
        tab=active;
        for(int i=0;i<2;i++){
            Rose.tab(h,tabs[i],active==i);
            pages[i].setVisibility(active==i?View.VISIBLE:View.GONE);
        }
        if(sheet.scroll!=null)sheet.scroll.scrollTo(0,0);
    }
    LinearLayout appearance(){
        LinearLayout body=col(h);
        body.addView(new WallpaperStrip(h,compact),lp(MATCH,WRAP));
        LinearLayout style=row(h);style.setGravity(Gravity.CENTER_VERTICAL);
        style.setPadding(h.dp(12),h.dp(9),h.dp(9),h.dp(9));style.setMinimumHeight(h.dp(compact?54:62));
        style.setBackground(ripple(h,surface(h,17,0x20ee96b9,0x150e0511,LINE),17));
        style.addView(sample(h,h.icons.style()),lp(WRAP,WRAP));
        LinearLayout caption=col(h);caption.setPadding(h.dp(12),0,h.dp(4),0);
        TextView title=label(h,"Стиль значков",16,PAPER);title.setTypeface(h.fonts.menu(MEDIUM));
        caption.addView(title);
        caption.addView(label(h,STYLES[Math.max(0,Math.min(2,h.icons.style()))],13,SOFT));
        style.addView(caption,weight());more(h,style,false);
        style.setOnClickListener(v->styles());
        LinearLayout.LayoutParams sp=lp(MATCH,WRAP);sp.topMargin=h.dp(compact?9:13);body.addView(style,sp);
        if(h.icons.style()==0)body.addView(GradientEditor.entry(h),lp(MATCH,WRAP));
        body.addView(GradientEditor.windowEntry(h),lp(MATCH,WRAP));
        body.addView(FontEditor.entry(h),lp(MATCH,WRAP));
        body.addView(section(h,"Подписи значков",compact));
        LinearLayout group=col(h);group.setBackground(surface(h,18,0x19fa8dbe,0x0dffbeeb,LINE));
        switches[0]=toggle("На первом экране","labels",h.labels());
        switches[1]=toggle("На остальных экранах","secondLabels",h.secondLabels());
        group.addView(switches[0],lp(MATCH,WRAP));divider(h,group,13);
        group.addView(switches[1],lp(MATCH,WRAP));
        body.addView(group,lp(MATCH,WRAP));body.setPadding(0,0,0,h.dp(3));
        return body;
    }
    Switch toggle(String text,String setting,boolean active){
        Switch sw=switchView(h,text,active,compact);
        sw.setOnCheckedChangeListener((btn,value)->{
            h.prefs.edit().putBoolean(setting,value).apply();
            if(!InstallShortcuts.ENABLED.equals(setting))h.bind();
        });
        return sw;
    }
    static Switch switchView(Home h,String text,boolean active,boolean compact){
        Switch sw=new Switch(h);
        sw.setTypeface(h.fonts.menu(sw.getTypeface()));
        sw.setText(text);sw.setTextSize(15);sw.setTextColor(h.windows.paper);sw.setShowText(false);
        sw.setPadding(h.dp(14),h.dp(6),h.dp(14),h.dp(6));sw.setMinimumHeight(h.dp(compact?48:51));
        sw.setSplitTrack(false);sw.setSwitchMinWidth(h.dp(48));sw.setSwitchPadding(h.dp(10));sw.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        sw.setBackground(tap(h,16));
        GradientDrawable track=h.rounded(Color.WHITE,18);track.setSize(h.dp(48),h.dp(26));
        sw.setTrackDrawable(track);
        int[][] states={{android.R.attr.state_checked},{}};
        sw.setTrackTintList(new ColorStateList(states,h.windows.source==null?new int[]{0xffff93bf,0xff6a465d}:
            new int[]{h.windows.accent,WindowTheme.mix(h.windows.dark,h.windows.soft,91)}));
        GradientDrawable thumb=new GradientDrawable(){
            @Override public void draw(Canvas canvas){
                Rect b=getBounds();canvas.save();
                canvas.scale(.74f,.74f,b.exactCenterX(),b.exactCenterY());
                super.draw(canvas);canvas.restore();
            }
        };
        thumb.setCornerRadius(h.dp(16));thumb.setColor(Color.WHITE);thumb.setSize(h.dp(26),h.dp(26));
        sw.setThumbDrawable(thumb);
        sw.setThumbTintList(new ColorStateList(states,h.windows.source==null?new int[]{0xff400f29,0xffffe0ed}:
            new int[]{h.windows.dark,h.windows.paper}));
        sw.setChecked(active);return sw;
    }
    static LinearLayout sample(Home h,int mode){
        LinearLayout strip=row(h);strip.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        int size=h.dp(29),added=0;
        for(String key:new String[]{"camera","telegram","firefox","phone","messages","chrome"}){
            Catalog.Entry e=Catalog.key(key);Drawable icon=null;
            if(mode==2){
                for(String pkg:e.pkgs){
                    Home.App app=h.packages.get(pkg);if(app==null||h.applications.hidden(pkg))continue;
                    try{icon=app.info.loadIcon(h.getPackageManager());}catch(RuntimeException ignored){}
                    if(icon!=null)break;
                }
                if(icon==null)continue;
            }
            ImageView v=new ImageView(h);
            v.setImageDrawable(icon==null?h.icons.themed(e,null,true,mode):icon);
            LinearLayout.LayoutParams p=lp(size,size);if(added>0)p.leftMargin=-h.dp(6);
            strip.addView(v,p);if(++added==3)break;
        }
        if(added==0)strip.addView(badge(h,R.drawable.ui_apps,false),lp(h.dp(36),h.dp(36)));
        strip.setGravity(Gravity.CENTER);strip.setMinimumWidth(h.dp(75));return strip;
    }
    void styles(){
        h.present(new RoseSheet.Builder(h).setTitle("Стиль значков")
            .back(()->new HomeSettings(h).open(0))
            .setPositiveButton("Свои значки",(d,k)->h.pickIconApp(""))
            .setSingleChoiceItems(STYLES,h.icons.style(),(d,k)->{
                if(k!=h.icons.style()){
                    h.prefs.edit().putInt("iconMode",k).apply();h.icons.cache.evictAll();h.bind();
                }
                new HomeSettings(h).open(0);
            }).create());
    }
    void action(LinearLayout body,int icon,String title,boolean external,Runnable action){
        LinearLayout item=row(h);item.setMinimumHeight(h.dp(compact?49:55));item.setPadding(h.dp(5),h.dp(7),h.dp(6),h.dp(7));
        item.setBackground(tap(h,14));item.addView(badge(h,icon,false),lp(h.dp(35),h.dp(35)));
        TextView text=label(h,title,15,PAPER);text.setTypeface(h.fonts.menu(MEDIUM));text.setPadding(h.dp(12),0,h.dp(6),0);
        item.addView(text,weight());more(h,item,external);
        item.setOnClickListener(v->{sheet.dismiss();action.run();});body.addView(item,lp(MATCH,WRAP));
    }
    LinearLayout controls(){
        LinearLayout body=col(h);body.setPadding(0,h.dp(compact?4:8),0,0);
        Switch shortcut=toggle("Добавлять ярлыки после установки",InstallShortcuts.ENABLED,
            h.prefs.getBoolean(InstallShortcuts.ENABLED,true));
        shortcut.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_BALANCED);
        shortcut.setBackground(ripple(h,surface(h,16,0x20ee96b9,0x150e0511,LINE),16));
        body.addView(shortcut,lp(MATCH,WRAP));
        if(h.board.canUndo())action(body,R.drawable.ui_undo,"Отменить последнее изменение",false,h::undoLayout);
        action(body,R.drawable.ui_create,"Создать папку",false,()->h.folderName(-1,-1,-1));
        action(body,R.drawable.ui_apps,"Добавить приложение",false,()->h.pick(-3,false));
        action(body,R.drawable.ui_widgets,"Виджеты",false,()->h.widgets.pick(-1));
        action(body,R.drawable.ui_hidden,"Скрытые приложения",false,h.applications::manage);
        divider(h,body,5);
        action(body,R.drawable.ui_home,"Выбрать главный экран",true,()->system(Settings.ACTION_HOME_SETTINGS));
        action(body,R.drawable.ui_phone,"Настройки телефона",true,()->system(Settings.ACTION_SETTINGS));
        action(body,R.drawable.ui_help,"Как пользоваться",false,this::help);
        TextView footer=h.text("Pandemonium Home  ·  2.4",12,h.windows.muted);
        footer.setPadding(0,h.dp(compact?5:11),0,h.dp(4));body.addView(footer,lp(MATCH,WRAP));return body;
    }
    void system(String page){
        try{h.startActivity(new Intent(page));}
        catch(RuntimeException ex){h.notice("Открой настройки телефона и найди «Главный экран по умолчанию».");}
    }
    void tip(LinearLayout body,String heading,String message){
        TextView t=label(h,heading,16,BUD);t.setTypeface(h.fonts.menu(MEDIUM));t.setPadding(0,h.dp(12),0,h.dp(5));body.addView(t);
        TextView p=label(h,message,15,PAPER);p.setMaxLines(Integer.MAX_VALUE);
        p.setLineSpacing(h.dp(2),1);body.addView(p);
    }
    void help(){
        h.present(new RoseSheet.Builder(h).setTitle("Как пользоваться").back(()->new HomeSettings(h).open(1))
            .body(window->{
                LinearLayout body=col(h);body.setPadding(h.dp(5),0,h.dp(5),h.dp(6));
                tip(body,"Рабочий стол","Проведи вверх для поиска приложений. Удерживай свободное место для добавления ярлыка, папки или виджета.");
                tip(body,"Новые приложения","После установки ярлык займёт свободное место. Если все экраны заполнены, появится ещё один. Автодобавление можно отключить на вкладке «Рабочий стол». Для старых приложений выбери «Все приложения» → ⋯ → «На рабочий стол».");
                tip(body,"Значки","Удерживай ярлык и отпусти, чтобы сменить значок. Для переноса тяни его пальцем. Задержись у края для смены страницы.");
                tip(body,"Приложения","Удерживай значок или нажми на три точки в списке приложений. Здесь можно открыть сведения, изменить название или скрыть приложение.");
                tip(body,"Удаление","«Убрать ярлык» освобождает одно место. «Удалить приложение» открывает подтверждение Android. Для системных программ смотри «О приложении».");
                tip(body,"Скрытые приложения","На вкладке «Рабочий стол» открой «Скрытые приложения» и нажми «Показать». Если прежнее место занято, ярлык попадёт на свободное.");
                tip(body,"Папки","Перетащи значок на другой и выбери «Создать папку». В готовую папку можно перетащить любой ярлык.");
                tip(body,"Из папки на экран","Удерживай значок и потяни ниже последнего ряда, выше первого или к самому краю экрана. Когда папка закроется, отпусти значок в подсвеченной ячейке. Для отмены верни его на исходную папку.");
                tip(body,"Переименование и удаление","Коснись названия открытой папки, чтобы изменить его. Для удаления удерживай папку на рабочем столе и отпусти.");
                tip(body,"Виджеты","Перетащи рамку, измени размер кнопками и нажми «Готово». Для управления удерживай виджет или открой вкладку «На столе».");
                tip(body,"Шрифты","В «Оформлении» открой «Шрифты». Выбери часы, дату, подписи, меню или весь лаунчер. Нажми «Добавить шрифт» и открой файл TTF или OTF до 16 МБ. Проверь образец и нажми «Применить». Кнопка «Сбросить» вернёт оформление темы.");
                tip(body,"Свои значки","Открой «Оформление» → «Стиль значков» → «Свои значки» или удерживай приложение и выбери «Свой значок». Открой картинку, выбери форму и нажми «Применить». Для возврата к теме открой «Свой значок» → «Сбросить».");
                tip(body,"Градиент окон","В «Оформлении» открой «Градиент окон». Выбери «Как у значков», чтобы окна менялись вместе с ними. В режиме «Свой» точки 1 и 2 задают цвета кнопок и вкладок, а 3 и 4 — фон. Нажми «Применить». Кнопка «Сбросить» возвращает классические цвета окон.");
                tip(body,"Градиент значков","В «Оформлении» выбери стиль Pandemonium и нажми «Градиент значков». Перемещай точки на обоях или коснись цвета для точной настройки. Точки 1 и 2 окрашивают рисунок и рамку, 3 и 4 — фон. Нажми «Применить». Кнопка «Сбросить» вернёт исходные цвета.");
                tip(body,"Обои","Нажми на часы → «Оформление». Листай обои вбок и коснись миниатюры для выбора. Через «Добавить» выбери одно или несколько изображений. Удаление из подборки не затронет оригинал.");
                tip(body,"Настройки","Нажми на часы, чтобы поменять обои или подписи. На вкладке «Рабочий стол» можно отменить последнее изменение раскладки и выбрать другой лаунчер.");
                return body;
            }).setPositiveButton("Понятно",null).create());
    }
}
