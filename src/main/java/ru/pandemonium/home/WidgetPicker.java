package ru.pandemonium.home;

import android.app.*;
import android.appwidget.*;
import android.content.pm.*;
import android.graphics.drawable.Drawable;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import static ru.pandemonium.home.Home.*;

/** Both local and installed widget providers share one searchable picker. */
final class WidgetPicker extends BaseAdapter {
    static final class Choice {
        final Widget widget;
        final AppWidgetProviderInfo info;
        final String detail,term;
        Choice(Widget t,String desc,AppWidgetProviderInfo i){
            widget=t;info=i;detail=desc;term=Binding.normalized(t.label+" "+desc+" "+t.component);
        }
    }
    final ArrayList<Choice> source=new ArrayList<>(),items=new ArrayList<>();
    final Widgets owner;
    final Home h;
    final Dialog dialog;
    final int desired;
    final EditText search;
    final ListView list;
    final TextView add,current,empty;
    boolean managing;
    WidgetPicker(Widgets owner,int desired){
        this.owner=owner;this.h=owner.h;this.desired=desired;
        source.add(new Choice(Widget.builtIn(Widget.POWER,"Заряд",2,1),"Процент и зарядка",null));
        source.add(new Choice(Widget.builtIn(Widget.MONTH,"Календарь",2,2),"Текущий месяц",null));
        source.add(new Choice(Widget.builtIn(Widget.NOTE,"Заметка",2,1),"Текст на рабочем столе",null));
        source.add(new Choice(Widget.builtIn(Widget.SEARCH,"Поиск",4,1),"Установленные приложения",null));
        PackageManager pm=h.getPackageManager();
        ArrayList<Choice> external=new ArrayList<>();
        for(AppWidgetProviderInfo info:owner.system.providers()){
            String pkg=info.provider.getPackageName(),label=info.label,app=pkg;
            if(h.applications.hidden(pkg))continue;
            try{String text=info.loadLabel(pm);if(text!=null)label=text;}catch(RuntimeException ignored){}
            try{app=pm.getApplicationLabel(pm.getApplicationInfo(pkg,0)).toString();}catch(Exception ignored){}
            if(label==null||label.trim().isEmpty())label=app;
            external.add(new Choice(owner.system.model(info,label),app,info));
        }
        java.text.Collator order=java.text.Collator.getInstance(RU);
        external.sort((a,b)->order.compare(a.detail+a.widget.label,b.detail+b.widget.label));
        source.addAll(external);
        dialog=new Dialog(h,android.R.style.Theme_Material_NoActionBar);
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        LinearLayout box=new LinearLayout(h);box.setOrientation(LinearLayout.VERTICAL);
        Rose.page(h,box);
        box.setPadding(h.dp(16),Math.max(h.dp(14),h.topInset),h.dp(16),Math.max(h.dp(8),h.bottomInset));
        TextView title=Rose.pageTitle(h,"Виджеты");
        title.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);title.setOnClickListener(v->dialog.dismiss());
        box.addView(title,new LinearLayout.LayoutParams(MATCH,h.dp(52)));
        search=h.searchField("Название или приложение");
        box.addView(search,new LinearLayout.LayoutParams(MATCH,h.dp(46)));
        LinearLayout tabs=new LinearLayout(h);tabs.setGravity(Gravity.CENTER_VERTICAL);
        add=h.text("Добавить",14,LIGHT);current=h.text("На столе  ·  "+h.board.widgets.size(),14,LIGHT);
        tabs.addView(add,new LinearLayout.LayoutParams(0,h.dp(36),1));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,h.dp(36),1);p.leftMargin=h.dp(8);
        tabs.addView(current,p);
        box.addView(tabs,new LinearLayout.LayoutParams(MATCH,h.dp(60)));
        add.setOnClickListener(v->{managing=false;search.setText("");filter();});
        current.setOnClickListener(v->{managing=true;search.setText("");filter();});
        list=new ListView(h);list.setSelector(Rose.tap(h,16));list.setDividerHeight(0);list.setAdapter(this);
        box.addView(list,new LinearLayout.LayoutParams(MATCH,0,1));
        empty=h.text("",16,h.windows.accent);empty.setMaxLines(3);
        box.addView(empty,new LinearLayout.LayoutParams(MATCH,h.dp(120)));list.setEmptyView(empty);
        list.setOnItemClickListener((v,row,k,id)->{
            Widget item=items.get(k).widget;
            dialog.dismiss();
            if(managing){h.showDesk(item.page);owner.menu(item);}
            else owner.edit(null,item,desired);
        });
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int p,int c,int a){}
            public void onTextChanged(CharSequence s,int start,int before,int count){filter();}
            public void afterTextChanged(Editable s){}
        });
        filter();dialog.setContentView(box);h.present(dialog);
    }
    void style(TextView label,boolean selected){
        if(h.windows.source!=null){Rose.tab(h,label,selected);return;}
        label.setTextColor(selected?0xff32071f:LIGHT);
        label.setBackground(h.rounded(selected?0xffffa4ca:0xff361329,22));label.setSelected(selected);
    }
    void filter(){
        items.clear();style(add,!managing);style(current,managing);
        String term=Binding.normalized(search.getText().toString());
        if(managing){
            for(Widget t:h.board.widgets){
                Choice c=new Choice(t,"Экран "+(t.page+1),t.external()?owner.system.provider(t):null);
                if(c.term.contains(term))items.add(c);
            }
        }else for(Choice c:source)if(c.term.contains(term)||c.info==null&&"pandemonium".contains(term))items.add(c);
        empty.setText(managing&&h.board.widgets.isEmpty()?"Пока нет виджетов.\nВыбери «Добавить».":"Ничего не найдено");
        notifyDataSetChanged();list.setSelection(0);
    }
    public int getCount(){return items.size();}
    public Choice getItem(int i){return items.get(i);}
    public long getItemId(int k){return k;}
    final class Row extends LinearLayout {
        final TextView section,name,desc,size;
        final ImageView icon;
        Runnable pending;
        Row(){
            super(h);setOrientation(LinearLayout.VERTICAL);
            section=h.text("",16,h.windows.accent);
            section.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            section.setTypeface(h.fonts.menu(h.getResources().getFont(R.font.pandemonium)));
            addView(section,new LinearLayout.LayoutParams(MATCH,h.dp(36)));
            LinearLayout row=new LinearLayout(h);row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(h.dp(74));
            icon=new ImageView(h);
            row.addView(icon,new LinearLayout.LayoutParams(h.dp(44),h.dp(44)));
            LinearLayout label=new LinearLayout(h);label.setOrientation(LinearLayout.VERTICAL);
            label.setPadding(h.dp(12),h.dp(6),h.dp(6),h.dp(6));
            name=h.text("",16,LIGHT);name.setGravity(Gravity.START);name.setMaxLines(2);
            desc=h.text("",13,h.windows.soft);desc.setGravity(Gravity.START);
            label.addView(name);label.addView(desc);row.addView(label,new LinearLayout.LayoutParams(0,WRAP,1));
            size=h.text("",13,h.windows.accent);size.setBackground(Rose.surface(h,12,0xff341126,0xff341126,0));
            row.addView(size,new LinearLayout.LayoutParams(h.dp(56),h.dp(28)));
            addView(row,new LinearLayout.LayoutParams(MATCH,WRAP));
        }
        void fill(int i){
            Choice c=items.get(i);Widget w=c.widget;
            boolean first=i==0||w.external()&&!items.get(i-1).widget.external();
            section.setVisibility(!managing&&first?VISIBLE:GONE);
            section.setText(w.external()?"Приложения":"Pandemonium");
            name.setText(w.label);desc.setText(c.detail);size.setText(w.w+" × "+w.h);
            if(pending!=null)h.icons.worker.remove(pending);
            icon.setTag(c);
            if(!w.external()){
                int res=R.drawable.widget_charge;
                if(w.type.equals(Widget.MONTH))res=R.drawable.calendar;
                if(w.type.equals(Widget.NOTE))res=R.drawable.notes;
                if(w.type.equals(Widget.SEARCH))res=R.drawable.widget_search;
                icon.setImageResource(res);
            }else{
                icon.setImageResource(R.drawable.folder_tools);
                if(c.info==null||h.icons.worker.isShutdown())return;
                pending=()->{
                    try{
                        Drawable image=c.info.loadIcon(h,0);
                        if(image!=null)h.icons.ui.post(()->{
                            if(dialog.isShowing()&&icon.getTag()==c)icon.setImageDrawable(image);
                        });
                    }catch(RuntimeException ignored){}
                };
                h.icons.worker.execute(pending);
            }
        }
    }
    public View getView(int i,View reusable,ViewGroup parent){
        Row row=reusable instanceof Row?(Row)reusable:new Row();
        row.fill(i);return row;
    }
}
