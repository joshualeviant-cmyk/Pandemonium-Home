package ru.pandemonium.home;

import android.animation.ValueAnimator;
import android.app.Dialog;
import android.content.DialogInterface;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.util.TypedValue;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.widget.*;
import java.util.*;
import static ru.pandemonium.home.Home.*;
import static ru.pandemonium.home.Rose.*;

/** Bottom window shared by shortcuts, the desktop, settings and widget editors. */
final class RoseSheet extends Dialog {
    interface Content { View view(RoseSheet sheet); }
    static final class Builder {
        final Home h;
        String title="",message;
        String[] items;
        int choice=-1,split=-1;
        Home.App app;
        boolean folders;
        DialogInterface.OnClickListener selected;
        final Map<Integer,String> labels=new HashMap<>();
        final Map<Integer,DialogInterface.OnClickListener> actions=new HashMap<>();
        Runnable back;
        View custom;
        Content content;
        Builder(Home h){this.h=h;}
        Builder setTitle(String s){title=s;return this;}
        Builder setMessage(String s){message=s;return this;}
        Builder setView(View v){custom=v;return this;}
        Builder body(Content c){content=c;return this;}
        Builder back(Runnable r){back=r;return this;}
        Builder application(Home.App a,int firstShortcut){
            app=a;split=firstShortcut;return this;
        }
        Builder folders(){folders=true;return this;}
        Builder setItems(String[] titles,DialogInterface.OnClickListener action){
            items=titles;selected=action;return this;
        }
        Builder setSingleChoiceItems(String[] titles,int value,DialogInterface.OnClickListener action){
            choice=value;return setItems(titles,action);
        }
        Builder button(int k,String s,DialogInterface.OnClickListener action){
            labels.put(k,s);actions.put(k,action);return this;
        }
        Builder setPositiveButton(String s,DialogInterface.OnClickListener a){return button(BUTTON_POSITIVE,s,a);}
        Builder setNeutralButton(String s,DialogInterface.OnClickListener a){return button(BUTTON_NEUTRAL,s,a);}
        Builder setNegativeButton(String s,DialogInterface.OnClickListener a){return button(BUTTON_NEGATIVE,s,a);}
        RoseSheet create(){return new RoseSheet(this);}
    }
    final Builder spec;
    final Home h;
    final FrameLayout stage;
    final Panel panel;
    final Crest crest;
    final List<ImageView> navIcons=new ArrayList<>(2);
    final Map<Integer,Button> buttons=new HashMap<>();
    final TextView heading;
    ListView list;
    ScrollView scroll;
    boolean finishing;
    RoseSheet(Builder spec){
        super(spec.h,R.style.RoseModal);this.spec=spec;h=spec.h;
        setTitle(spec.title);
        Window win=getWindow();
        win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));win.setDimAmount(0);
        win.setGravity(Gravity.BOTTOM);win.setLayout(MATCH,MATCH);
        win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        if(Build.VERSION.SDK_INT>=30)win.setDecorFitsSystemWindows(false);
        else win.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        if(Build.VERSION.SDK_INT>=29)win.setNavigationBarContrastEnforced(false);
        stage=new FrameLayout(h);stage.setClipToPadding(false);
        stage.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0x530e030e,0x85140412,0xc80c030c}));
        stage.setOnClickListener(v->cancel());
        stage.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        stage.setPadding(h.dp(12),h.topInset+h.dp(12),h.dp(12),h.bottomInset+h.dp(12));
        stage.setOnApplyWindowInsetsListener((v,in)->{
            int l=in.getSystemWindowInsetLeft(),r=in.getSystemWindowInsetRight();
            int b=in.getSystemWindowInsetBottom(),t=in.getSystemWindowInsetTop();
            if(Build.VERSION.SDK_INT>=30){
                Insets safe=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.ime()|WindowInsets.Type.displayCutout());
                l=safe.left;r=safe.right;t=safe.top;b=safe.bottom;
            }
            int gap=h.dp(12);
            v.setPadding(l+gap,Math.max(h.topInset,t)+gap,r+gap,Math.max(h.bottomInset,b)+gap);return in;
        });
        panel=new Panel(h){
            @Override protected void onMeasure(int width,int height){
                int max=h.dp(468);
                if(MeasureSpec.getSize(width)>max)width=MeasureSpec.makeMeasureSpec(max,MeasureSpec.EXACTLY);
                super.onMeasure(width,height);
            }
        };
        panel.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        stage.addView(panel,new FrameLayout.LayoutParams(MATCH,WRAP,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL));
        FrameLayout top=new FrameLayout(h);
        LinearLayout caption=col(h);caption.setGravity(Gravity.CENTER_HORIZONTAL);
        caption.setPadding(h.dp(42),h.dp(6),h.dp(42),h.dp(10));
        crest=new Crest(h);caption.addView(crest,lp(h.dp(182),h.dp(24)));
        heading=label(h,spec.title,23,PAPER);
        heading.setMaxLines(2);heading.setGravity(Gravity.CENTER);
        if(spec.title.length()<24)heading.setTypeface(h.fonts.menu(h.getResources().getFont(R.font.pandemonium)));
        else heading.setTypeface(h.fonts.menu(MEDIUM));
        heading.setAutoSizeTextTypeUniformWithConfiguration(15,spec.title.length()<24?23:19,1,TypedValue.COMPLEX_UNIT_SP);
        heading.setMinHeight(h.dp(30));heading.setContentDescription(spec.title);
        if(Build.VERSION.SDK_INT>=28)heading.setAccessibilityHeading(true);
        if(spec.app==null)caption.addView(heading,lp(MATCH,WRAP));
        else{
            Home.App app=spec.app;
            LinearLayout identity=row(h);
            ImageView icon=new ImageView(h);
            icon.setImageDrawable(h.icons.themed(h.binding.resolve(app),app,false));
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            identity.addView(icon,lp(h.dp(44),h.dp(44)));
            LinearLayout names=col(h);names.setPadding(h.dp(11),0,0,0);
            heading.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            names.addView(heading,lp(MATCH,WRAP));
            String detail=app.pkg;
            if(AppActions.system(app))detail="Системное · "+detail;
            TextView subtitle=label(h,detail,12,SOFT);
            subtitle.setMaxLines(2);subtitle.setTextDirection(View.TEXT_DIRECTION_LTR);
            names.addView(subtitle,lp(MATCH,WRAP));identity.addView(names,weight());
            LinearLayout.LayoutParams params=lp(MATCH,WRAP);params.topMargin=h.dp(4);
            caption.addView(identity,params);
        }
        top.addView(caption,new FrameLayout.LayoutParams(MATCH,WRAP));
        if(spec.back!=null)nav(top,false);
        nav(top,true);
        top.setOnTouchListener(new Pull());
        top.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        panel.addView(top,lp(MATCH,WRAP));
        if(spec.items!=null)makeList();
        else makeBody();
        if(!spec.labels.isEmpty())makeActions();
        else panel.setPadding(0,0,0,h.dp(13));
        setContentView(stage);
    }
    void nav(FrameLayout header,boolean close){
        int dp=h.dp(48);
        FrameLayout hit=new FrameLayout(h);hit.setContentDescription(close?"Закрыть":"Назад");hit.setFocusable(true);
        hit.setBackground(tap(h,26));hit.setOnClickListener(v->{if(close)cancel();else onBackPressed();});
        ImageView glyph=image(h,close?R.drawable.ui_close:R.drawable.ui_left,PAPER);
        navIcons.add(glyph);
        glyph.setBackground(surface(h,18,0x18ffbadc,0x09ffd0e8,0x4eedacc9));
        int pad=h.dp(6);glyph.setPadding(pad,pad,pad,pad);
        hit.addView(glyph,new FrameLayout.LayoutParams(h.dp(30),h.dp(30),Gravity.CENTER));
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(dp,dp,Gravity.TOP|(close?Gravity.END:Gravity.START));
        lp.leftMargin=lp.rightMargin=h.dp(6);lp.topMargin=h.dp(5);
        header.addView(hit,lp);
    }
    @Override public void show(){
        super.show();
        Motion.enter(panel,h.dp(18),.72f);
    }
    /** Only the title can drag the panel, so lists, switches and text selection stay native. */
    final class Pull implements View.OnTouchListener {
        final int slop=ViewConfiguration.get(h).getScaledTouchSlop();
        float down,offset;
        boolean moving;
        @Override public boolean onTouch(View v,MotionEvent e){
            int a=e.getActionMasked();
            if(finishing)return true;
            if(a==MotionEvent.ACTION_DOWN){
                panel.animate().cancel();panel.setAlpha(1);
                down=e.getRawY();offset=panel.getTranslationY();moving=false;return true;
            }
            float distance=e.getRawY()-down;
            if(a==MotionEvent.ACTION_MOVE){
                if(distance>slop)moving=true;
                if(moving)panel.setTranslationY(Math.max(0,offset+distance-slop));
            }else if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL){
                boolean close=moving&&a==MotionEvent.ACTION_UP&&
                        distance>Math.min(h.dp(94),panel.getHeight()*.26f);
                if(close)finishing=true;
                boolean animate=panel.isHardwareAccelerated()&&ValueAnimator.areAnimatorsEnabled();
                if(animate){
                    panel.animate().translationY(close?stage.getHeight()-panel.getTop():0)
                        .setDuration(close?135:170).setInterpolator(new DecelerateInterpolator(1.35f))
                        .withEndAction(()->{if(close&&isShowing())cancel();}).start();
                }else if(close)cancel();else panel.setTranslationY(0);
                moving=false;
            }
            return true;
        }
    }
    @Override public void onBackPressed(){
        if(spec.back==null){super.onBackPressed();return;}
        if(!isShowing())return;
        dismiss();spec.back.run();
    }
    void makeBody(){
        scroll=new ScrollView(h);scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        LinearLayout content=col(h);content.setPadding(h.dp(17),0,h.dp(17),0);
        if(spec.message!=null){
            TextView p=label(h,spec.message,16,h.windows.source==null?0xfff0d7e5:PAPER);p.setMaxLines(Integer.MAX_VALUE);
            p.setLineSpacing(h.dp(3),1f);p.setPadding(h.dp(4),h.dp(5),h.dp(4),h.dp(10));
            p.setTextIsSelectable(true);content.addView(p,lp(MATCH,WRAP));
        }
        if(spec.custom!=null)content.addView(spec.custom,lp(MATCH,WRAP));
        if(spec.content!=null)content.addView(spec.content.view(this),lp(MATCH,WRAP));
        scroll.addView(content,new ScrollView.LayoutParams(MATCH,WRAP));
        panel.addView(scroll,new LinearLayout.LayoutParams(MATCH,WRAP,1));
    }
    void invoke(int key){
        if(!isShowing()||finishing)return;
        finishing=true;
        DialogInterface.OnClickListener action=spec.actions.get(key);
        dismiss();if(action!=null)action.onClick(this,key);
    }
    Button makeButton(int key){
        Button b=new Button(h);buttons.put(key,b);String name=spec.labels.get(key);
        boolean main=key==BUTTON_POSITIVE,remove=destructive(name);
        b.setAllCaps(false);b.setTypeface(h.fonts.menu(MEDIUM));b.setTextSize(15);b.setText(name);
        b.setLetterSpacing(0);
        b.setStateListAnimator(null);b.setMinHeight(h.dp(48));b.setMinimumHeight(h.dp(48));b.setMinWidth(0);b.setMinimumWidth(0);
        b.setPadding(h.dp(7),h.dp(9),h.dp(7),h.dp(9));
        paintButton(b,main,remove,h.windows);
        b.setOnClickListener(v->invoke(key));return b;
    }
    private void paintButton(Button button,boolean main,boolean remove,WindowTheme colors){
        button.setTextColor(main?(remove?DARK:colors.dark):(remove?DANGER:colors.paper));
        Drawable bg;
        if(!main)bg=colors.card(h,16,0x24fd92ba,0x16fb94c4,LINE);
        else if(remove)bg=plain(h,16,0xffffa7be,0xffff7e9f,0x80fff3f9);
        else bg=colors.source!=null?colors.button(h,16):plain(h,16,0xffffbeda,0xffff87bd,0x80fff3f9);
        button.setBackground(ripple(h,bg,16));
    }
    // Only the editor paints a draft. Other dialogs read the committed palette.
    void preview(WindowTheme colors){
        panel.paint(colors);crest.colors=colors;crest.invalidate();
        heading.setTextColor(colors.paper);
        for(ImageView icon:navIcons){
            icon.setColorFilter(colors.paper);
            icon.setBackground(colors.card(h,18,0x18ffbadc,0x09ffd0e8,0x4eedacc9));
        }
        for(Map.Entry<Integer,Button> e:buttons.entrySet())
            paintButton(e.getValue(),e.getKey()==BUTTON_POSITIVE,destructive(spec.labels.get(e.getKey())),colors);
    }
    void makeActions(){
        LinearLayout footer=col(h);footer.setPadding(h.dp(16),h.dp(12),h.dp(16),h.dp(16));
        boolean stack=spec.labels.size()>2||h.getResources().getConfiguration().fontScale>1.3f||
            spec.labels.getOrDefault(BUTTON_POSITIVE,"").length()>12;
        if(stack){
            for(int key:new int[]{BUTTON_POSITIVE,BUTTON_NEUTRAL,BUTTON_NEGATIVE})if(spec.labels.containsKey(key)){
                LinearLayout.LayoutParams p=lp(MATCH,WRAP);
                if(footer.getChildCount()>0)p.topMargin=h.dp(7);
                footer.addView(makeButton(key),p);
            }
        }else{
            footer.setOrientation(LinearLayout.HORIZONTAL);
            for(int key:new int[]{BUTTON_NEGATIVE,BUTTON_POSITIVE})if(spec.labels.containsKey(key)){
                LinearLayout.LayoutParams p=weight();
                if(footer.getChildCount()>0)p.leftMargin=h.dp(9);
                footer.addView(makeButton(key),p);
            }
        }
        panel.addView(footer,lp(MATCH,WRAP));
    }
    Button getButton(int key){return buttons.get(key);}
    ListView getListView(){return list;}
    static boolean destructive(String s){return s.startsWith("Удалить")||s.startsWith("Убрать");}
    static int symbol(String s){
        switch(s){
            case "О приложении":case "Проверить приложение":return R.drawable.ui_info;
            case "Скрыть приложение":return R.drawable.ui_hidden;
            case "Убрать ярлык":return R.drawable.ui_unpin;
            case "Создать папку":return R.drawable.ui_create;
            case "Добавить приложение":case "Выбрать приложение":return R.drawable.ui_apps;
            case "Виджеты":return R.drawable.ui_widgets;
            case "Настройки лаунчера":case "Настроить":return R.drawable.ui_tune;
            case "Переименовать":case "Изменить заметку":return R.drawable.ui_edit;
            case "Переместить":case "Переместить или изменить размер":return R.drawable.ui_move;
            case "Поменять местами":return R.drawable.ui_swap;
            case "На рабочий стол":return R.drawable.ui_home;
            case "Свой значок":case "Выбрать значок":return R.drawable.ui_art;
            case "Вернуть исходный ярлык":return R.drawable.ui_undo;
            default:return destructive(s)?R.drawable.ui_remove:R.drawable.ui_folder;
        }
    }
    void makeList(){
        list=new ListView(h);list.setDivider(null);list.setDividerHeight(0);
        list.setSelector(tap(h,16));list.setDrawSelectorOnTop(true);list.setPadding(h.dp(13),0,h.dp(13),0);
        list.setVerticalScrollBarEnabled(true);list.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        list.setAdapter(new BaseAdapter(){
            public int getCount(){return spec.items.length;}
            public String getItem(int i){return spec.items[i];}
            public long getItemId(int i){return i;}
            public View getView(int i,View unused,ViewGroup parent){
                String s=getItem(i);
                boolean danger=!spec.folders&&destructive(s)&&!s.equals("Убрать ярлык"),style=spec.choice>=0;
                boolean main=!spec.folders&&s.equals("Настройки лаунчера");
                LinearLayout block=col(h);
                if(i==spec.split){
                    TextView section=label(h,"Ярлык",13,BUD);section.setTypeface(h.fonts.menu(MEDIUM));
                    section.setPadding(h.dp(9),h.dp(12),0,h.dp(4));
                    block.addView(section,lp(MATCH,WRAP));
                }else if(i>0&&!main&&!style)divider(h,block,57);
                LinearLayout line=row(h);line.setMinimumHeight(h.dp(style?70:spec.app!=null?50:55));
                line.setPadding(h.dp(8),h.dp(7),h.dp(10),h.dp(7));
                if(style){
                    if(i==spec.choice)line.setBackground(surface(h,18,0x60b33572,0x4668264b,0x99ff9ac7));
                    line.addView(HomeSettings.sample(h,i),lp(WRAP,WRAP));
                }else {
                    if(main)line.setBackground(surface(h,17,0x55ad3b73,0x34742151,0x42eb77ae));
                    line.addView(badge(h,spec.folders?R.drawable.ui_folder:symbol(s),danger),lp(h.dp(36),h.dp(36)));
                }
                TextView text=label(h,s,style?15:16,danger?DANGER:main&&h.windows.source==null?0xffffc5de:PAPER);
                text.setPadding(h.dp(13),h.dp(3),h.dp(5),h.dp(3));text.setTypeface(h.fonts.menu(MEDIUM));
                line.addView(text,weight());
                if(style){
                    boolean on=i==spec.choice;
                    ImageView mark=image(h,R.drawable.ui_check,DARK);mark.setImageAlpha(on?255:0);
                    mark.setBackground(on?h.rounded(h.windows.accent,14):surface(h,14,0,0,0x89e69dc2));
                    int pad=h.dp(3);mark.setPadding(pad,pad,pad,pad);
                    line.addView(mark,lp(h.dp(21),h.dp(21)));
                    block.setSelected(on);block.setContentDescription(s+(on?", выбрано":""));
                }else if(!danger)more(h,line,s.equals("О приложении"));
                LinearLayout.LayoutParams p=lp(MATCH,WRAP);
                if(main)p.topMargin=h.dp(9);
                if(style)p.topMargin=h.dp(3);
                block.addView(line,p);return block;
            }
        });
        list.setOnItemClickListener((v,row,k,id)->{
            if(finishing||!isShowing())return;
            finishing=true;dismiss();spec.selected.onClick(this,k);
        });
        panel.addView(list,new LinearLayout.LayoutParams(MATCH,WRAP,1));
    }
}
