package ru.pandemonium.home;

import android.app.Dialog;
import android.view.*;
import android.text.*;
import android.widget.*;
import java.util.*;
import static ru.pandemonium.home.Home.*;

/** Searchable artwork picker. A change only affects the selected shortcut. */
final class Gallery extends BaseAdapter {
    final Home h;
    final int slot;
    final Dialog dialog;
    final ArrayList<Catalog.Entry> visible=new ArrayList<>();
    final GridView grid;
    final EditText search;
    final TextView[] tabs=new TextView[3];
    final TextView count;
    int tab,painted=-1;
    // Build the index once, only if the user searches. The separator prevents
    // a query from matching a partial label joined to a different field.
    private static final class Terms {
        static final String[] words=new String[Catalog.ALL.length];
        static final Set<String> ornaments=new HashSet<>(Arrays.asList(
            "rose","key_silver","key_gold","bell","bar","eye","night","heart"));
        static {
            for(int i=0;i<words.length;i++){
                Catalog.Entry e=Catalog.ALL[i];
                StringBuilder line=new StringBuilder(Binding.normalized(e.label));
                line.append(' ').append(Binding.normalized(e.key)).append(' ').append(Binding.normalized(e.aliases));
                for(String pkg:e.pkgs)line.append(' ').append(Binding.normalized(pkg));
                words[i]=line.toString();
            }
        }
    }
    Gallery(Home home,int i){
        h=home;slot=i;
        dialog=new Dialog(h,android.R.style.Theme_Material_NoActionBar);
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        LinearLayout box=new LinearLayout(h);box.setOrientation(LinearLayout.VERTICAL);
        Rose.page(h,box);
        box.setPadding(h.dp(15),Math.max(h.dp(12),h.topInset),h.dp(15),Math.max(h.dp(8),h.bottomInset));
        LinearLayout top=new LinearLayout(h);top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=Rose.pageTitle(h,"Выбрать значок");
        title.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);title.setOnClickListener(v->dialog.dismiss());
        top.addView(title,new LinearLayout.LayoutParams(0,MATCH,1));
        count=h.text("",14,h.windows.accent);top.addView(count,new LinearLayout.LayoutParams(WRAP,MATCH));
        box.addView(top,new LinearLayout.LayoutParams(MATCH,h.dp(52)));
        Home.App app=h.applications.certain(slot);
        if(app!=null){
            TextView upload=Rose.label(h,"Свой значок",15,Rose.PAPER);
            upload.setCompoundDrawablesRelative(Rose.glyph(h,R.drawable.ui_plus,19,Rose.BUD),null,null,null);
            upload.setCompoundDrawablePadding(h.dp(9));upload.setPadding(h.dp(14),0,h.dp(8),0);
            upload.setBackground(Rose.ripple(h,Rose.surface(h,17,0x55bb437a,0x29462136,Rose.LINE),17));
            upload.setOnClickListener(v->new IconEditor(h,app,null).open());
            LinearLayout.LayoutParams p=Rose.lp(MATCH,h.dp(48));p.bottomMargin=h.dp(10);box.addView(upload,p);
        }
        search=h.searchField("Поиск по названию");
        box.addView(search,new LinearLayout.LayoutParams(MATCH,h.dp(46)));
        LinearLayout rail=new LinearLayout(h);rail.setGravity(Gravity.CENTER_VERTICAL);
        for(int k=0;k<3;k++){
            final int choice=k;
            TextView t=tabs[k]=h.text(new String[]{"Все","Новые","Готика"}[k],14,LIGHT);
            t.setOnClickListener(v->{tab=choice;filter();});
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,h.dp(36),1);
            if(k!=0)params.leftMargin=h.dp(6);
            rail.addView(t,params);
        }
        box.addView(rail,new LinearLayout.LayoutParams(MATCH,h.dp(60)));
        grid=new GridView(h);grid.setSelector(Rose.tap(h,15));grid.setNumColumns(4);grid.setVerticalSpacing(h.dp(7));
        grid.setAdapter(this);grid.setSmoothScrollbarEnabled(true);
        h.icons.follow(grid,Math.min(192,h.dp(53)),8);
        grid.setOnItemClickListener((v,cell,k,id)->{
            h.board.at(i).art=getItem(k).key;dialog.dismiss();h.save();
        });
        box.addView(grid,new LinearLayout.LayoutParams(MATCH,0,1));
        TextView empty=h.text("Ничего не найдено",16,h.windows.accent);
        box.addView(empty,new LinearLayout.LayoutParams(MATCH,0,1));grid.setEmptyView(empty);
        TextView reset=h.text("Значок по умолчанию",15,h.windows.accent);
        reset.setBackground(Rose.ripple(h,Rose.surface(h,17,0xff451530,0xff310e28,Rose.LINE),17));reset.setOnClickListener(v->{h.board.at(slot).art="";dialog.dismiss();h.save();});
        box.addView(reset,new LinearLayout.LayoutParams(MATCH,h.dp(48)));
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){filter();}
            public void afterTextChanged(Editable s){}
        });
        filter();dialog.setContentView(box);h.present(dialog);
    }
    void filter(){
        if(painted!=tab)for(int i=0;i<tabs.length;i++){
            boolean active=i==tab;
            if(h.windows.source!=null){Rose.tab(h,tabs[i],active);continue;}
            tabs[i].setSelected(active);tabs[i].setTextColor(active?0xff32071f:LIGHT);
            tabs[i].setBackground(h.rounded(active?0xffffa4ca:0xff361329,20));
        }
        painted=tab;
        String term=Binding.normalized(search.getText().toString());
        visible.clear();
        for(int k=0;k<Catalog.ALL.length;k++){
            Catalog.Entry e=Catalog.ALL[k];
            if(tab==1&&k<Catalog.FIRST_NEW)continue;
            if(tab==2&&!e.key.startsWith("rune_")&&!Terms.ornaments.contains(e.key))continue;
            if(term.isEmpty()||Terms.words[k].contains(term))visible.add(e);
        }
        count.setText(Integer.toString(visible.size()));notifyDataSetChanged();grid.setSelection(0);
    }
    public int getCount(){return visible.size();}
    public Catalog.Entry getItem(int k){return visible.get(k);}
    public long getItemId(int k){return k;}
    public View getView(int k, View v,ViewGroup p){
        LinearLayout row=(LinearLayout)v;
        if(row==null){
            row=new LinearLayout(h);row.setGravity(Gravity.CENTER_HORIZONTAL);row.setOrientation(LinearLayout.VERTICAL);
            ImageView image=new ImageView(h);
            row.addView(image,new LinearLayout.LayoutParams(h.dp(53),h.dp(53)));
            TextView name=h.text("",11,LIGHT);name.setMaxLines(2);name.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);
            name.setPadding(h.dp(2),h.dp(3),h.dp(2),0);
            row.addView(name,new LinearLayout.LayoutParams(MATCH,h.dp(34)));
        }
        Catalog.Entry e=getItem(k);
        ImageView img=(ImageView)row.getChildAt(0);
        h.icons.thumbnail(img,e,null,Math.min(192,h.dp(53)));
        ((TextView)row.getChildAt(1)).setText(e.label);
        row.setContentDescription(e.label);
        return row;
    }
}
