package ru.pandemonium.home;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.util.*;
import static ru.pandemonium.home.Rose.*;
import static ru.pandemonium.home.Home.*;
import static ru.pandemonium.home.Fonts.*;
import static ru.pandemonium.home.FontStore.Face;

/** Each selection updates a private draft. Only Apply changes the desktop. */
final class FontEditor {
    private static final String[] DEFAULT_NAMES={"Sul Dial","Pandemonium","Системный","Как в теме"};
    final Fonts fonts;
    final Home h;
    final String[] draft;
    int role;
    FontEditor(Fonts fonts,String[] choices){
        this.fonts=fonts;h=fonts.h;draft=choices.clone();
    }
    static View entry(Home h){
        LinearLayout item=row(h);item.setMinimumHeight(h.dp(50));item.setBackground(tap(h,14));
        item.setPadding(h.dp(12),0,h.dp(9),0);
        TextView aa=h.text("Аа",21,h.windows.accent);
        aa.setTypeface(h.fonts.label(h.getResources().getFont(R.font.pandemonium)));
        aa.setBackground(surface(h,12,0x44bd5389,0x22070309,LINE));
        item.addView(aa,lp(h.dp(52),h.dp(32)));
        TextView title=label(h,"Шрифты",15,PAPER);
        title.setTypeface(MEDIUM);title.setPadding(h.dp(12),0,h.dp(4),0);
        item.addView(title,weight());more(h,item,false);
        item.setOnClickListener(v->h.fonts.edit());return item;
    }
    void open(){
        show(new RoseSheet.Builder(h).setTitle("Шрифты").back(h::options)
            .body(s->content())
            .setNegativeButton("Сбросить",(d,k)->{Arrays.fill(draft,THEME);fonts.apply(draft);h.options();})
            .setPositiveButton("Применить",(d,k)->{fonts.apply(draft);h.options();}).create());
    }
    // The reset path stays readable even with a symbol-only menu font.
    private void show(RoseSheet dialog){
        dialog.heading.setTypeface(h.getResources().getFont(R.font.pandemonium));
        for(Button b:dialog.buttons.values())b.setTypeface(MEDIUM);
        h.present(dialog);
    }
    private TextView sample(String text,int size,int tint,int key,Typeface fallback){
        TextView t=h.text(text,size,tint);
        t.setTypeface(fonts.resolve(draft[key],fallback));
        t.setIncludeFontPadding(false);t.setShadowLayer(h.dp(3),0,1,0xdc0c0311);
        Fonts.fit(t,true,h.dp(size));return t;
    }
    private View preview(boolean compact){
        FrameLayout card=new FrameLayout(h);
        card.setBackground(surface(h,20,0xff4e1734,0xff180714,LINE));
        card.setClipToOutline(true);
        ImageView image=new ImageView(h);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        android.graphics.drawable.Drawable background=h.wall.getDrawable();
        if(background!=null&&background.getConstantState()!=null)
            image.setImageDrawable(background.getConstantState().newDrawable(h.getResources()));
        card.addView(image,new FrameLayout.LayoutParams(MATCH,MATCH));
        LinearLayout sample=col(h);sample.setGravity(Gravity.CENTER_HORIZONTAL);
        sample.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xb0190617,0x8820061b,0xe6150310}));
        sample.setPadding(h.dp(12),h.dp(7),h.dp(12),h.dp(8));
        sample.addView(sample(h.dial.getText().toString(),compact?36:48,LIGHT,TIME,fonts.theme(TIME)),lp(MATCH,h.dp(compact?44:57)));
        sample.addView(sample(h.date.getText().toString(),15,BUD,DATE,fonts.theme(DATE)),lp(MATCH,h.dp(22)));
        LinearLayout strip=row(h);strip.setGravity(Gravity.CENTER);
        String[] keys={"phone","messages","camera"};
        String[] titles={"Телефон","Сообщения","Камера"};
        for(int i=0;i<keys.length;i++){
            LinearLayout cell=col(h);cell.setGravity(Gravity.CENTER);
            ImageView pic=new ImageView(h);
            pic.setImageDrawable(h.icons.themed(Catalog.key(keys[i]),null,true));
            int size=h.dp(compact?30:37);
            cell.addView(pic,lp(size,size));
            cell.addView(sample(titles[i],12,PAPER,LABELS,Typeface.DEFAULT),lp(MATCH,h.dp(20)));
            strip.addView(cell,weight());
        }
        LinearLayout.LayoutParams p=lp(MATCH,WRAP);p.topMargin=h.dp(compact?6:13);
        sample.addView(strip,p);
        card.addView(sample,new FrameLayout.LayoutParams(MATCH,MATCH));
        card.setForeground(surface(h,20,0,0,0x55ffb7d6));
        return card;
    }
    private View content(){
        boolean compact=h.root.getHeight()-h.topInset-h.bottomInset<h.dp(590);
        LinearLayout body=col(h);
        // A full-height wallpaper must never measure the preview at its intrinsic height.
        body.addView(preview(compact),lp(MATCH,h.dp(compact?139:166)));
        LinearLayout group=col(h);group.setBackground(surface(h,18,0x24fb8abe,0x0dffbeeb,LINE));
        for(int i=0;i<ALL;i++){
            int target=i;
            LinearLayout line=row(h);line.setPadding(h.dp(12),0,h.dp(9),0);
            line.setMinimumHeight(h.dp(compact?44:50));line.setBackground(tap(h,14));
            TextView name=label(h,ROLES[i],15,PAPER);name.setTypeface(MEDIUM);
            line.addView(name,lp(h.dp(84),WRAP));
            Face face=fonts.faces.get(draft[i]);
            String chosen=face==null||face.type==null?DEFAULT_NAMES[i]:face.name;
            TextView current=sample(chosen,14,h.windows.accent,i,fonts.theme(i));
            current.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);current.setPadding(0,0,h.dp(6),0);
            line.addView(current,new LinearLayout.LayoutParams(0,h.dp(32),1));more(h,line,false);
            line.setOnClickListener(v->choose(target));group.addView(line,lp(MATCH,WRAP));
            if(i<ALL-1)divider(h,group,12);
        }
        LinearLayout.LayoutParams p=lp(MATCH,WRAP);p.topMargin=h.dp(12);body.addView(group,p);
        TextView all=h.text(ROLES[ALL],15,h.windows.accent);all.setTypeface(MEDIUM);all.setBackground(tap(h,14));
        all.setOnClickListener(v->choose(ALL));body.addView(all,lp(MATCH,h.dp(46)));
        TextView hint=h.text("Нажми на строку, чтобы выбрать шрифт или добавить файл TTF или OTF.",13,h.windows.soft);
        hint.setTypeface(Typeface.DEFAULT);hint.setMaxLines(3);
        body.addView(hint,lp(MATCH,WRAP));return body;
    }
    void choose(int target){
        role=target;
        show(new RoseSheet.Builder(h).setTitle(ROLES[target]).back(this::open)
            .body(s->choices()).create());
    }
    private View choices(){
        LinearLayout list=col(h);
        TextView add=h.text("Добавить шрифт",15,h.windows.paper);add.setTypeface(MEDIUM);
        add.setCompoundDrawablesRelative(glyph(h,R.drawable.ui_plus,19,BUD),null,null,null);
        add.setCompoundDrawablePadding(h.dp(8));add.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        add.setPadding(h.dp(15),0,h.dp(8),0);
        add.setBackground(ripple(h,surface(h,16,0x55b9457c,0x1f7a2a49,LINE),16));
        add.setOnClickListener(v->fonts.pick(this));list.addView(add,lp(MATCH,h.dp(48)));
        TextView hint=label(h,"TTF или OTF до 16 МБ",13,SOFT);hint.setTypeface(Typeface.DEFAULT);
        hint.setPadding(h.dp(13),h.dp(5),0,h.dp(9));list.addView(hint);
        for(Face f:fonts.faces.values())if(f.file!=null)option(list,f);
        for(Face f:fonts.faces.values())if(f.file==null)option(list,f);
        return list;
    }
    private void option(LinearLayout list,Face face){
        boolean selected=role==ALL||draft[role].equals(face.id);
        if(role==ALL)for(String key:draft)selected&=key.equals(face.id);
        LinearLayout line=row(h);line.setPadding(h.dp(11),h.dp(3),h.dp(5),h.dp(3));
        line.setMinimumHeight(h.dp(57));line.setSelected(selected);
        line.setBackground(selected?ripple(h,surface(h,15,0x48d05591,0x1cf593c5,LINE),15):tap(h,15));
        TextView specimen=h.text(role==TIME?"14:38":"Аа 09",19,h.windows.accent);
        specimen.setTypeface(face.type!=null?face.type:fonts.theme(role));
        Fonts.fit(specimen,true,h.dp(19));specimen.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        line.addView(specimen,lp(h.dp(66),h.dp(36)));
        TextView title=label(h,face.name,14,PAPER);
        title.setPadding(h.dp(10),0,h.dp(4),0);title.setMaxLines(2);
        title.setTypeface(selected?MEDIUM:Typeface.DEFAULT);line.addView(title,weight());
        if(selected)line.addView(image(h,R.drawable.ui_check,BUD),lp(h.dp(19),h.dp(19)));
        if(face.file!=null){
            ImageView del=image(h,R.drawable.ui_remove,SOFT);del.setContentDescription("Удалить шрифт "+face.name);
            del.setBackground(tap(h,22));int p=h.dp(13);del.setPadding(p,p,p,p);
            del.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            del.setOnClickListener(v->confirm(face));line.addView(del,lp(h.dp(46),h.dp(46)));
        }else line.setPadding(h.dp(11),0,h.dp(15),0);
        line.setOnClickListener(v->select(face.id));list.addView(line,lp(MATCH,WRAP));
    }
    void select(String id){
        if(role==ALL)Arrays.fill(draft,id);else draft[role]=id;
        open();
    }
    private void confirm(Face face){
        show(new RoseSheet.Builder(h).setTitle("Удалить шрифт?").back(()->choose(role))
            .setMessage("Копия «"+face.name+"» будет удалена из лаунчера. Для текста с этим шрифтом вернётся оформление темы. Исходный файл сохранится.")
            .setNegativeButton("Отмена",(d,k)->choose(role))
            .setPositiveButton("Удалить",(d,k)->fonts.remove(face,this)).create());
    }
}
