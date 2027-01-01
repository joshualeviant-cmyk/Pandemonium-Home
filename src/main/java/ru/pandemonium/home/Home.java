package ru.pandemonium.home;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.*;


public final class Home extends Activity {
    int screen, group=-1, leaf;
    Board board;
    Move moves;
    Widgets widgets;
    boolean overWidget;
    Swipe swipe;
    TextView plus;
    final Binding binding=new Binding(this);
    final IconArt icons=new IconArt(this);
    FrameLayout surface,sheet;
    Motion motion;
    TextView title, exit;
    LinearLayout deskDots, folderDots;
    final LinearLayout[] tiles=new LinearLayout[12];
    static final int LIGHT=0xffffe8f4, PINK=0xffff9ac7;
    static final int MATCH=-1, WRAP=-2;
    static final Locale RU=new Locale("ru");
    AppIndex index;
    final AppActions applications=new AppActions(this);
    private int waitingFor=-1, revision;
    private boolean waitingEdit;
    ArrayList<App> apps=new ArrayList<>();
    Map<String,App> components=new HashMap<>(), packages=new HashMap<>();
    final LinearLayout[] cells=new LinearLayout[45];
    App[] bound;
    FrameLayout root;
    ImageView wall;
    Wallpapers wallpapers;
    WindowTheme windows;
    IconStore customIcons;
    IconEditor pickingIcon;
    Fonts fonts;
    TextClock dial, date;
    TextView handle;
    SharedPreferences prefs;
    int topInset=0, bottomInset=0;
    float startX, startY;
    boolean tracking;
    Dialog overlay;
    void present(Dialog dialog) {
        tracking=false;waitingFor=-1;index.refreshDrawer=null;
        if(overlay!=null && overlay.isShowing())overlay.dismiss();
        overlay=dialog;
        dialog.setOnDismissListener(x -> {if (overlay==dialog){overlay=null;index.refreshDrawer=null;icons.cancelRows();}});
        dialog.show();
    }
    void closePanel(){
        if(overlay!=null){index.refreshDrawer=null;overlay.dismiss();icons.cancelRows();}
        overlay=null;
    }
    int dp(float d){return Math.round(d*getResources().getDisplayMetrics().density);}
    static final class App {
        private static final java.util.concurrent.atomic.AtomicLong serial=new java.util.concurrent.atomic.AtomicLong();
        final String label, pkg, search, clean, imageId;
        final ComponentName id;
        final ResolveInfo info;
        App(ResolveInfo ri, PackageManager pm){
            info=ri;
            pkg=ri.activityInfo.packageName;
            id=new ComponentName(pkg,ri.activityInfo.name);
            imageId=id.flattenToString()+"#"+serial.incrementAndGet();
            CharSequence n=ri.loadLabel(pm);
            label=n==null?pkg:n.toString().trim();
            clean=Binding.normalized(label);
            search=label.toLowerCase(RU)+" "+pkg.toLowerCase(RU);
        }
    }
    boolean busyGesture(){
        return fingerDown||swipe.settling()||motion.switching()||moves.armed>=0||moves.dragging;
    }
    void indexError(){
        if(pickingIcon!=null)pickingIcon.deliver();
        waitingFor=-1;
        notice("Не удалось получить список приложений. Вернись на главный экран ещё раз.");
        if(index.refreshDrawer!=null)index.refreshDrawer.run();
    }
    void applyApps(){
        App[] old=bound;
        binding.bind();
        // A stock catalog symbol stays the same when its package is first resolved.
        // Only redraw miniature folders containing a changed app-provided image.
        boolean changed=false;
        for(int i=0;i<bound.length;i++){
            if(i<old.length&&old[i]==bound[i])continue;
            changed=true;
            int groupId=board.parent(i);
            if(groupId>=0&&(customIcons.key(bound[i])!=null||(i<old.length&&customIcons.key(old[i])!=null)||
                    icons.style()!=0||!board.at(i).app.isEmpty()||Catalog.key(board.at(i).key)==null))
                icons.previews.remove(groupId);
        }
        if(changed){
            revision++;swipe.invalidatePages();
            if(widgets.editor!=null)widgets.editor.show();else showActive();
        }
        finishPendingAction();
    }
    void finishPendingAction(){
        if(pickingIcon!=null)pickingIcon.deliver();
        int requested=waitingFor;waitingFor=-1;
        if(requested<0||requested>=bound.length||overlay!=null||empty(requested))return;
        if(waitingEdit)edit(requested);else activate(requested);
    }
    TextView text(String s,int size,int tint){
        TextView t=new TextView(this);
        if(fonts!=null&&fonts.custom(Fonts.MENU))t.setTypeface(fonts.menu(null));
        t.setText(s); t.setTextSize(size); t.setTextColor(tint); t.setGravity(Gravity.CENTER);
        t.setMaxLines(1);t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }
    GradientDrawable rounded(int fill,float radius){
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(fill);bg.setCornerRadius(dp(radius));return bg;
    }
    TextClock clock(int font,String pattern,int color){
        TextClock t=new TextClock(this);
        t.setFormat12Hour(pattern);t.setFormat24Hour(pattern);
        t.setTypeface(getResources().getFont(font));
        t.setTextColor(color); t.setGravity(Gravity.CENTER);
        t.setIncludeFontPadding(false); t.setMaxLines(1);
        t.setShadowLayer(dp(4),0,1,0x990c0311);
        t.setOnClickListener(v->options());
        return t;
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        prefs=getSharedPreferences("desk",MODE_PRIVATE);
        icons.gradient=IconGradient.read(prefs);
        windows=WindowTheme.read(prefs,icons.gradient);
        customIcons=new IconStore(this);
        pickingIcon=IconEditor.restore(this,b);
        index=new AppIndex(this);
        board=new Board(prefs);applications.restore(b);
        Window w=getWindow();
        w.setStatusBarColor(Color.TRANSPARENT); w.setNavigationBarColor(0x4410050c);
        if(Build.VERSION.SDK_INT>=30) w.setDecorFitsSystemWindows(false);
        else w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        root=new FrameLayout(this){
            @Override protected void onMeasure(int widthSpec,int heightSpec){
                int w=MeasureSpec.getSize(widthSpec),h=MeasureSpec.getSize(heightSpec);
                // Apply new cell geometry before measuring children. A resize can
                // otherwise draw one frame with the old folder width.
                if((w!=getWidth()||h!=getHeight())&&moves!=null)geometry(w,h);
                super.onMeasure(widthSpec,heightSpec);
            }
        };
        wall=new ImageView(this);
        wall.setScaleType(ImageView.ScaleType.CENTER_CROP);
        root.addView(wall,new FrameLayout.LayoutParams(MATCH,MATCH));
        wall.setOnLongClickListener(v->{tracking=false;moves.cancel();emptyMenu(-1);return true;});
        wall.setContentDescription("Удерживай для добавления виджета или папки");
        fonts=new Fonts(this,b);
        wallpapers=new Wallpapers(this);
        setWall();
        dial=clock(R.font.sul_dial,"HH:mm",0xffffe1f2);
        date=clock(R.font.pandemonium,"EEE ✦ d MMMM",PINK);
        surface=new FrameLayout(this);
        root.addView(surface,new FrameLayout.LayoutParams(MATCH,MATCH));
        FrameLayout deskLayer=new FrameLayout(this);
        surface.addView(deskLayer,new FrameLayout.LayoutParams(MATCH,MATCH));
        deskLayer.addView(dial);deskLayer.addView(date);
        for(int i=0;i<cells.length;i++){
            cells[i]=buildCell(false);(i>=8&&i<=12?surface:deskLayer).addView(cells[i]);
        }
        deskDots=new LinearLayout(this);
        surface.addView(deskDots);
        handle=text("⌃    Все приложения",12,LIGHT);
        handle.setBackground(rounded(0xd1300c23,22));
        handle.setOnClickListener(v->{moves.cancel();pick(-1,false);});
        handle.setOnLongClickListener(v->{options();return true;});
        surface.addView(handle);
        sheet=new FrameLayout(this){
            @Override public boolean dispatchTouchEvent(MotionEvent event){
                // While fading out, the old folder no longer owns new taps.
                return group>=0&&super.dispatchTouchEvent(event);
            }
        };
        sheet.setBackgroundColor(0xa0130412);
        sheet.setOnClickListener(v->closeFolder());
        sheet.setOnLongClickListener(v->{tracking=false;moves.cancel();pick(-2,false);return true;});
        sheet.setVisibility(View.GONE);
        root.addView(sheet,new FrameLayout.LayoutParams(MATCH,MATCH));
        title=text("",24,LIGHT);
        title.setTypeface(getResources().getFont(R.font.pandemonium));
        title.setShadowLayer(dp(4),0,1,0xb0000000);
        title.setOnClickListener(v->{moves.cancel();folderName(group,-1,-1);});
        title.setOnLongClickListener(v->{int i=board.anchor(group);moves.cancel();closeFolder();edit(i);return true;});
        plus=text("+",27,LIGHT);plus.setContentDescription("Добавить приложение в папку");
        plus.setOnClickListener(v->{moves.cancel();pick(-2,false);});sheet.addView(plus);
        sheet.addView(title);
        exit=text("×",25,LIGHT);
        exit.setContentDescription("Закрыть папку");exit.setOnClickListener(v->closeFolder());
        sheet.addView(exit);
        FrameLayout folderLayer=new FrameLayout(this);
        sheet.addView(folderLayer,new FrameLayout.LayoutParams(MATCH,MATCH));
        swipe=new Swipe(this,deskLayer,folderLayer);
        for(int n=0;n<12;n++){
            tiles[n]=buildCell(true);folderLayer.addView(tiles[n]);
        }
        folderDots=new LinearLayout(this);folderDots.setVisibility(View.GONE);sheet.addView(folderDots);
        fonts.styleDesk();
        motion=new Motion(this);
        moves=new Move(this);
        widgets=new Widgets(this,b);
        if(b!=null){
            screen=Math.max(0,Math.min(board.desktops.size()-1,b.getInt("screen",0)));
            int g=b.getInt("folder",-1);
            if(board.groups.containsKey(g)){
                group=g;leaf=Math.max(0,Math.min(board.groups.get(g).pages()-1,b.getInt("page",0)));
            }
        }
        root.setOnApplyWindowInsetsListener((v,in)->{
            topInset=in.getSystemWindowInsetTop();bottomInset=in.getSystemWindowInsetBottom();
            place();return in;
        });
        root.addOnLayoutChangeListener((v,l,t,r,bot,ol,ot,orr,ob)->{if(r-l!=orr-ol||bot-t!=ob-ot)place();});
        // Render the saved layout independently of installed app enumeration.
        bind();
        setContentView(root);
    }
    void setWall(){wallpapers.load();}
    @Override protected void onStart(){super.onStart();widgets.start();}
    @Override protected void onStop(){widgets.stop();super.onStop();}
    @Override protected void onActivityResult(int request,int result,Intent data){
        if(request==IconEditor.PICK){
            if(pickingIcon!=null)pickingIcon.result(result,data);
            return;
        }
        if(request==Fonts.PICK){fonts.result(result,data);return;}
        if(request==Wallpapers.PICK){wallpapers.result(result,data);return;}
        if(request==AppActions.UNINSTALL){applications.result(result);return;}
        if(!widgets.system.result(request,result,data))super.onActivityResult(request,result,data);
    }
    @Override protected void onResume(){
        super.onResume();index.resume();swipe.schedule();
    }
    @Override protected void onSaveInstanceState(Bundle b){
        if(pickingIcon!=null)pickingIcon.save(b);
        super.onSaveInstanceState(b);fonts.save(b);applications.save(b);widgets.system.save(b);b.putInt("screen",widgets.editor==null?screen:widgets.editor.original);b.putInt("folder",group);b.putInt("page",leaf);
    }
    private static final class Cell extends LinearLayout {
        int version=-1,id=-1,artMode=-1;
        Catalog.Entry artwork;
        IconGradient gradient;
        App iconApp;
        String customKey;
        boolean showsImage;
        Cell(Context c){super(c);}
    }
    LinearLayout buildCell(boolean inside){return buildCell(inside,true);}
    LinearLayout buildCell(boolean inside,boolean interactive){
        Cell c=new Cell(this);
        if(interactive){
            c.setOnClickListener(v->{
                int id=c.id;
                if(id<0)return;
                if(moves.selected>=0){moves.drop(id);return;}
                if(!empty(id))activate(id);
                else if(group>=0)closeFolder();
            });
            c.setOnLongClickListener(v->{
                int id=c.id;
                if(id<0)return false;
                tracking=false;waitingFor=-1;
                if(moves.selected>=0)moves.drop(id);
                else if(empty(id))emptyMenu(id);
                else if(fingerDown)moves.arm(id,c);
                else edit(id);
                return true;
            });
        }
        c.setOrientation(LinearLayout.VERTICAL);c.setGravity(Gravity.CENTER_HORIZONTAL|Gravity.TOP);
        c.setClipChildren(false); // Let the landing icon cross the cell boundary.
        ImageView emblem=new ImageView(this);
        emblem.setScaleType(ImageView.ScaleType.FIT_CENTER);
        c.addView(emblem,new LinearLayout.LayoutParams(MATCH,0,1));
        TextView name=text("",inside?13:12,LIGHT);
        name.setMaxLines(inside?2:1);name.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        name.setIncludeFontPadding(false);name.setShadowLayer(dp(3),0,dp(1),Color.BLACK);
        name.setPadding(0,dp(3),0,0);
        name.setAutoSizeTextTypeUniformWithConfiguration(9,inside?13:12,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        c.addView(name,new LinearLayout.LayoutParams(MATCH,dp(inside?36:20)));
        return c;
    }
    void dots(LinearLayout bar,int active,int count,boolean folder){
        if(bar.getBackground()==null){
            bar.setOrientation(LinearLayout.HORIZONTAL);bar.setGravity(Gravity.CENTER);
            bar.setBackground(rounded(0x95170816,21));
        }
        boolean resized=bar.getChildCount()!=count;
        while(bar.getChildCount()>count)bar.removeViewAt(bar.getChildCount()-1);
        for(int i=0;i<count;i++){
            final int p=i;
            FrameLayout box=(FrameLayout)bar.getChildAt(i);
            if(box==null){
                box=new FrameLayout(this);
                box.setOnClickListener(v->{if(folder)openFolder(group,p);else showDesk(p);});
                View dot=new View(this);
                dot.setBackground(rounded(0x8bc5789b,9));
                box.addView(dot,new FrameLayout.LayoutParams(dp(6),dp(6),Gravity.CENTER));
                bar.addView(box,new LinearLayout.LayoutParams(0,MATCH,1));
            }
            if(resized)box.setContentDescription("Страница "+(i+1)+" из "+count);
            if(box.isSelected()==(active==i))continue;
            box.setSelected(active==i);
            View dot=box.getChildAt(0);
            ((GradientDrawable)dot.getBackground()).setColor(active==i?0xffffd6e9:0x8bc5789b);
            dot.getLayoutParams().width=dp(active==i?14:6);dot.requestLayout();
        }
    }
    boolean folder(int i){return board.folder(i)>=0;}
    boolean special(int i){return folder(i)||board.at(i).home();}
    boolean empty(int i){return board.blank(i);}
    String caption(int i){
        Board.Item item=board.at(i);
        if(!item.title.isEmpty())return item.title;
        if(item.group<0&&!board.appPrefs.names.isEmpty()){
            App app=i<bound.length?bound[i]:null;
            String name=app!=null?applications.alias(app):board.appPrefs.names.get(item.app);
            if(name!=null)return name;
        }
        return defaultCaption(i);
    }
    String defaultCaption(int i){
        Board.Item v=board.at(i);
        if(v.group>=0)return board.groups.get(v.group).name;
        if(!v.app.isEmpty()){
            if(i<bound.length&&bound[i]!=null)return bound[i].label;
            if(!v.label.isEmpty())return v.label;
        }
        Catalog.Entry e=Catalog.key(v.key);
        if(e==null)return "Новое место";
        if(e.key.equals("halva"))return "Халва-\nСовкомбанк";
        return e.label;
    }
    Catalog.Entry style(int i,App a){
        Board.Item v=board.at(i);
        if(!v.art.isEmpty()&&Catalog.key(v.art)!=null)return Catalog.key(v.art);
        if(!v.app.isEmpty()&&a!=null)return binding.resolve(a);
        return Catalog.key(v.key);
    }
    boolean labels(){return prefs.getBoolean("labels",false);}
    boolean secondLabels(){return prefs.getBoolean("secondLabels",true);}
    // The top two extra rows on page one map to cells 25..32. The dock has stable positions.
    int slot(int view){return slot(view,screen);}
    int slot(int view,int screen){
        if(view>=8&&view<=12)return view;
        if(screen==0){
            if(view<8)return board.desktops.get(0).get(view+8);
            if(view>=25&&view<33)return board.desktops.get(0).get(view-25);
        }else{
            if(view>=13&&view<25)return board.desktops.get(screen).get(view-13);
            if(view>=33)return board.desktops.get(screen).get(view-33+12);
        }
        return -1;
    }
    android.graphics.drawable.Drawable iconAt(int id){
        if(folder(id))return icons.preview(board.folder(id));
        return icons.themed(style(id,bound[id]),bound[id],!board.at(id).art.isEmpty());
    }
    void bindCell(LinearLayout view,int i,boolean showName){
        Cell cell=(Cell)view;
        TextView name=(TextView)cell.getChildAt(1);
        name.setVisibility(showName?View.VISIBLE:View.GONE);
        if(cell.version==revision&&cell.id==i)return;
        cell.id=i;cell.version=revision;cell.setTag(i);
        name.setTypeface(fonts.label(android.graphics.Typeface.DEFAULT));
        ImageView image=(ImageView)cell.getChildAt(0);
        if(empty(i)){
            if(cell.showsImage){image.setImageDrawable(null);name.setText("");}
            cell.showsImage=false;cell.artwork=null;cell.iconApp=null;
            cell.setContentDescription("Свободное место. Удерживай, чтобы добавить.");
            return;
        }
        boolean dir=folder(i),forced=!board.at(i).art.isEmpty();
        int mode=icons.style();
        Catalog.Entry art=dir?null:style(i,bound[i]);
        App app=bound[i]!=null&&(!forced||art==null)&&(mode!=0||art==null)?bound[i]:null;
        IconGradient gradient=mode==0?icons.gradient:null;
        String key=customIcons.key(bound[i]);
        if(dir||!cell.showsImage||!Objects.equals(cell.customKey,key)||cell.artwork!=art||cell.artMode!=mode||cell.iconApp!=app||cell.gradient!=gradient){
            cell.gradient=gradient;cell.customKey=key;
            image.setImageDrawable(dir?icons.preview(board.folder(i)):icons.themed(art,bound[i],forced));
            cell.artwork=art;cell.iconApp=app;cell.artMode=dir?-1:mode;cell.showsImage=true;
        }
        String label=caption(i);
        String shown=board.at(i).home()?"Home":board.at(i).key.equals("bell")&&"Pandemonium Rose".equals(label)?"Rose":label;
        if(!TextUtils.equals(name.getText(),shown))name.setText(shown);
        cell.setContentDescription((dir?"Папка ":bound[i]==null&&!special(i)?"Назначить приложение — ":"")+label);
    }
    void bind(){
        widgets.prune();icons.previews.evictAll();binding.bind();revision++;swipe.invalidatePages();
        if(widgets.editor!=null)widgets.editor.show();else showActive();
    }
    void save(){
        board.save();bind();
    }
    void showActive(){
        screen=Math.max(0,Math.min(board.desktops.size()-1,screen));
        if(!board.groups.containsKey(group))group=-1;
        swipe.reset();
        motion.endLanding();
        boolean inside=group>=0;
        if(inside){
            Board.Folder f=board.groups.get(group);
            leaf=Math.max(0,Math.min(leaf,f.pages()-1));
            if(!TextUtils.equals(title.getText(),f.name))title.setText(f.name);
            for(int i=0;i<12;i++)bindCell(tiles[i],f.slots.get(leaf*12+i),true);
            dots(folderDots,leaf,f.pages(),true);
            folderDots.setVisibility(f.pages()==1?View.GONE:View.VISIBLE);
        }else{
            boolean primary=screen==0,showNames=primary?labels():secondLabels();
            dial.setVisibility(primary?View.VISIBLE:View.GONE);
            date.setVisibility(primary?View.VISIBLE:View.GONE);
            handle.setVisibility(View.VISIBLE);deskDots.setVisibility(View.VISIBLE);
            for(int i=0;i<cells.length;i++){
                int id=slot(i);
                if(board.covered(id))id=-1;
                cells[i].setVisibility(id>=0?View.VISIBLE:View.GONE);
                if(id>=0)bindCell(cells[i],id,!(i>=8&&i<=12)&&showNames);
            }
            dots(deskDots,screen,board.desktops.size(),false);
        }
        place();
        motion.display(inside);
        moves.paint();
    }
    void showDesk(int index){
        screen=Math.max(0,Math.min(board.desktops.size()-1,index));group=-1;leaf=0;showActive();
    }
    void openFolder(int g,int p){
        if(!board.groups.containsKey(g))return;
        int homePage=board.screenFor(board.anchor(g));
        if(homePage>=0)screen=homePage;
        group=g;leaf=Math.max(0,Math.min(board.groups.get(g).pages()-1,p));showActive();
    }
    void closeFolder(){showDesk(screen);}
    void goTo(int id){
        int g=board.parent(id);
        if(g>=0)openFolder(g,board.groups.get(g).slots.indexOf(id)/12);
        else{int dest=board.screenFor(id);showDesk(dest<0?screen:dest);}
    }
    static void put(View v,int x,int y,int width,int height){
        ViewGroup.LayoutParams current=v.getLayoutParams();
        if(current instanceof FrameLayout.LayoutParams){
            FrameLayout.LayoutParams old=(FrameLayout.LayoutParams)current;
            if(old.width==width&&old.height==height&&old.gravity==(Gravity.TOP|Gravity.LEFT)&&
               old.leftMargin==x-width/2&&old.topMargin==y-height/2)return;
        }
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(width,height,Gravity.TOP|Gravity.LEFT);
        p.leftMargin=x-width/2;p.topMargin=y-height/2;
        v.setLayoutParams(p);
    }
    void geometry(int width,int h){
        int bottom=h-bottomInset,usable=bottom-topInset;
        if(width<1||usable<1)return;
        int span=Math.min(width,Math.round(usable*.56f));
        int size=Math.min(Math.round(span*.151f),Math.round(usable*.076f));
        int large=Math.round(Math.min(span*.24f,usable*.111f));
        int small=Math.round(large*.237f);
        boolean fitClock=fonts.custom(Fonts.TIME),fitDate=fonts.custom(Fonts.DATE);
        Fonts.fit(dial,fitClock,large);Fonts.fit(date,fitDate,small);
        int cy=topInset+(int)(usable*.104f);
        int dateY=cy+Math.round((fitClock||fitDate?.78f:.69f)*large);
        put(dial,width/2,cy,span,Math.round(large*(fitClock?1.10f:1.29f)));
        put(date,width/2,dateY,span,fitDate?Math.round(small*1.6f):small*2);
        int dockY=bottom-size/2-Math.max(dp(9),usable/66);
        int rowH=size+(labels()?dp(20):0);
        int handleH=Math.min(dp(35),Math.round(.048f*usable));
        int handleY=dockY-size/2-handleH/2-usable/55;
        int dotH=Math.min(dp(23),Math.round(usable*.032f));
        int dotY=handleY-handleH/2-dotH/2-usable/93;
        int second=dotY-dotH/2-rowH/2-usable/84;
        int first=second-rowH-usable/59;
        put(handle,width/2,handleY,Math.min(span/2,dp(157)),handleH);
        put(deskDots,width/2,dotY,Math.min(span*3/4,dp(32)*board.desktops.size()),dotH);
        for(int i=0;i<13;i++){
            boolean lower=i>=8;
            int gap=Math.round(span*(lower?.184f:.224f));
            int x=width/2+(lower?(i-10)*gap:Math.round((i%4-1.5f)*gap));
            int y=lower?dockY:i<4?first:second;
            put(cells[i],x,y,gap-dp(2),lower?size:rowH);
        }
        int gap=Math.round(.231f*span);
        int top=topInset+Math.round(.090f*usable);
        int nameHeight=secondLabels()?dp(20):0;
        int step=Math.min(Math.round(.124f*usable),(dotY-dotH/2-dp(3)-top-size/2-nameHeight)/5);
        int secondSize=Math.max(1,Math.min(size,step-nameHeight-dp(2)));
        for(int i=0;i<24;i++){
            int x=width/2+Math.round((i%4-1.5f)*gap);
            put(cells[i<12?13+i:33+(i-12)],x,top+(i/4)*step+nameHeight/2,gap-dp(1),secondSize+nameHeight);
        }
        int upper=dateY+small+dp(4);
        int freeStep=(first-rowH/2-upper)/2;
        int extraHeight=Math.min(rowH,freeStep-dp(2));
        int dx0=Math.round(.224f*span);
        for(int j=0;j<8;j++){
            int x=width/2+Math.round((j%4-1.5f)*dx0);
            int y=first-rowH/2-freeStep*(2-j/4)+freeStep/2;
            put(cells[25+j],x,y,dx0-dp(2),Math.max(1,extraHeight));
        }
        if(group>=0){
            int dx=Math.round(.281f*span);
            int headerY=topInset+Math.round(.161f*usable);
            int topRow=topInset+Math.round(.284f*usable);
            int dy=Math.round(usable*.143f);
            int labelH=Math.min(dp(36),Math.round(.057f*usable));
            int emblem=Math.min(Math.round(span*.159f),dy-labelH-dp(3));
            int titleSize=Math.min(dp(28),Math.round(span*.080f));
            Fonts.fit(title,fonts.custom(Fonts.LABELS),titleSize);
            put(title,width/2,headerY,Math.round(.69f*span),titleSize*2);
            put(exit,width/2+(int)(span*.412f),headerY,dp(43),dp(45));
            put(plus,width/2-(int)(span*.412f),headerY,dp(43),dp(45));
            for(int i=0;i<12;i++){
                View label=tiles[i].getChildAt(1);
                if(label.getLayoutParams().height!=labelH)label.setLayoutParams(new LinearLayout.LayoutParams(MATCH,labelH));
                int x=width/2+dx*(i%3-1);
                int y=topRow+labelH/2+(i/3)*dy;
                put(tiles[i],x,y,dx-dp(3),emblem+labelH);
            }
            int barHeight=Math.min(dp(34),Math.round(.055f*usable));
            put(folderDots,width/2,topInset+Math.round(.859f*usable),Math.min(span*4/5,dp(30)*board.groups.get(group).pages()+dp(12)),barHeight);
        }
        put(moves.hint,width/2,topInset+dp(18),Math.min(width-dp(22),dp(340)),dp(34));
    }
    void place(){
        if(root.getWidth()<1||root.getHeight()<=topInset+bottomInset)return;
        geometry(root.getWidth(),root.getHeight());
        if(widgets!=null){
            widgets.mount(swipe.desk,group>=0?-1:screen);
            if(widgets.editor!=null)widgets.editor.arrange();
        }
        swipe.placed();
    }
    private boolean swiping, vertical, fingerDown;
    private VelocityTracker velocity;
    void recycleVelocity(){
        if(velocity!=null){velocity.recycle();velocity=null;}
    }
    void cancelTouch(MotionEvent event){
        MotionEvent cancel=MotionEvent.obtain(event);
        cancel.setAction(MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(cancel);cancel.recycle();
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event){
        if(widgets!=null&&widgets.editor!=null)return super.dispatchTouchEvent(event);
        int action=event.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            waitingFor=-1;
            overWidget=widgets!=null&&widgets.hit(event.getX(),event.getY());
            if(moves.dragging||moves.armed>=0)moves.cancel();
            fingerDown=true;startX=event.getX();startY=event.getY();tracking=true;vertical=false;swiping=false;
            recycleVelocity();velocity=VelocityTracker.obtain();
            if(swipe.settling()){
                startX-=swipe.takeOver();swiping=true;
                velocity.addMovement(event);return true;
            }
        }else if(action==MotionEvent.ACTION_POINTER_DOWN||action==MotionEvent.ACTION_CANCEL){
            boolean intercepted=swiping||moves.dragging||moves.armed>=0;
            if(swiping&&!vertical)swipe.release(0,true);
            fingerDown=false;tracking=false;swiping=false;recycleVelocity();
            if(moves.dragging||moves.armed>=0)moves.cancel();
            if(intercepted||action==MotionEvent.ACTION_POINTER_DOWN){cancelTouch(event);return true;}
        }
        if(velocity!=null)velocity.addMovement(event);
        float speed=0;
        if(action==MotionEvent.ACTION_UP){
            fingerDown=false;
            if(velocity!=null){
                velocity.computeCurrentVelocity(1000,ViewConfiguration.get(this).getScaledMaximumFlingVelocity());
                speed=velocity.getXVelocity();recycleVelocity();
            }
        }
        float dx=event.getX()-startX,dy=event.getY()-startY;
        if((moves.armed>=0||moves.dragging)&&(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP)){
            if(!moves.dragging&&Math.hypot(dx,dy)>dp(9)){
                cancelTouch(event);moves.begin(moves.armed,true);
            }
            if(moves.dragging){
                moves.follow(event);
                if(action==MotionEvent.ACTION_UP)moves.finish();
            }else if(action==MotionEvent.ACTION_UP){
                int pos=moves.armed;cancelTouch(event);moves.cancel();edit(pos);
            }
            return true;
        }
        if(tracking&&(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP)){
            float ax=Math.abs(dx),ay=Math.abs(dy);
            boolean sideways=ax>ay*1.12f, up=!overWidget&&dy<0&&ay>ax*1.25f;
            if(!swiping&&((sideways&&ax>swipe.slop)||(up&&ay>dp(17)))){
                cancelTouch(event);swiping=true;vertical=up;
            }
            if(swiping&&!vertical)swipe.drag(dx);
            if(action==MotionEvent.ACTION_UP){
                tracking=false;
                if(swiping){
                    swiping=false;
                    if(!vertical)swipe.release(speed,false);
                    else if(up&&ay>dp(55)&&group<0&&moves.selected<0)pick(-1,false);
                    return true;
                }
            }
            if(swiping)return true;
        }
        return super.dispatchTouchEvent(event);
    }
    void activate(int i){
        if(folder(i)){openFolder(board.folder(i),0);return;}
        if(board.at(i).home()){options();return;}
        App a=bound[i];
        if(a==null&&!index.ready){waitingFor=i;waitingEdit=false;return;}
        if(a==null){pick(i,false);return;}
        if(binding.isSuggestion(i,a)){
            present(new RoseSheet.Builder(this).setTitle("Открывать «"+caption(i)+"»?")
                .setMessage("Совпало название. Проверь приложение перед привязкой.\n\n"+a.label+"\n"+a.pkg)
                .setPositiveButton("Привязать",(d,k)->{accept(i,a);launch(a);})
                .setNeutralButton("Выбрать другое",(d,k)->pick(i,false))
                .setNegativeButton("Отмена",null).create());
        }else launch(a);
    }
    void accept(int i,App a){
        String key=board.at(i).key;
        for(int k=0;k<board.size();k++){
            Board.Item v=board.at(k);
            if(!key.equals(v.key)||!v.app.isEmpty()||empty(k)||special(k))continue;
            v.app=a.id.flattenToString();v.label=a.label;
            if(v.art.isEmpty())v.art=key;
        }
        save();
    }
    void launch(App a){
        if(applications.hidden(a.pkg))return;
        Intent intent=Intent.makeMainActivity(a.id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {startActivity(intent);}
        catch(RuntimeException unavailable){index.changed(a.pkg);notice("Не удалось открыть. Удерживай значок, чтобы заменить приложение.");}
    }
    void notice(String t){Toast.makeText(this,t,Toast.LENGTH_SHORT).show();}
    void assign(int i,App a){
        if(i<0||i>=board.size()||folder(i)||board.covered(i)||applications.hidden(a.pkg))return;
        Board.Item v=board.at(i);v.title="";
        boolean missing=i<bound.length&&bound[i]==null&&!empty(i)&&v.app.isEmpty();
        v.app=a.id.flattenToString();v.label=a.label;
        v.art=missing&&binding.resolve(a)==null?v.key:"";
        save();
    }
    void resetSlot(int i){
        if(folder(i))return;
        board.items.set(i,new Board.Item(board.at(i).key));save();
    }
    void remove(int i){
        if(folder(i)){confirmDelete(board.folder(i));return;}
        board.items.set(i,new Board.Item("-"));save();
        notice("Ярлык убран. Отменить можно в меню часов.");
    }
    /** A move only permutes two records. Keep the app index and unrelated previews. */
    private void saveMove(int src,int dst){
        int from=board.parent(src),to=board.parent(dst);
        if(from>=0)icons.previews.remove(from);
        if(to>=0&&to!=from)icons.previews.remove(to);
        board.save();
        // Moving the last app off a trailing page can retire the entire page.
        if(bound.length!=board.size())bound=Arrays.copyOf(bound,board.size());
        if(src<bound.length)bound[src]=binding.target(src,true);
        bound[dst]=binding.target(dst,true);
        revision++;swipe.invalidatePages();showActive();
    }
    void moveTo(int src,int dst){
        if(src<0||dst<0||src==dst||empty(src)||board.covered(src)||board.covered(dst))return;
        if(!folder(src)&&folder(dst)){
            int g=board.folder(dst);
            int pos=board.into(src,g);
            if(pos>=0){saveMove(src,pos);notice("Добавлено в «"+board.groups.get(g).name+"»");}
            return;
        }
        if(!folder(src)&&!folder(dst)&&!empty(dst)&&board.screenFor(src)!=-1&&board.screenFor(dst)!=-1){
            present(new RoseSheet.Builder(this).setTitle("«"+caption(src)+"» и «"+caption(dst)+"»")
                .setItems(new String[]{"Поменять местами","Создать папку"},(d,k)->{
                    if(k==0){if(board.exchange(src,dst))saveMove(src,dst);}
                    else folderName(-1,dst,src);
                }).setNegativeButton("Отмена",null).create());
        }else if(board.exchange(src,dst))saveMove(src,dst);
    }
    void takeOut(int i){
        int dst=board.out(i,screen);
        if(dst>=0){screen=board.screenFor(dst);group=-1;leaf=0;saveMove(i,dst);}
    }
    void chooseFolder(int src){
        ArrayList<Integer> ids=new ArrayList<>();
        ArrayList<String> names=new ArrayList<>();
        for(Map.Entry<Integer,Board.Folder> f:board.groups.entrySet()){
            if(f.getKey()==board.parent(src))continue;
            ids.add(f.getKey());names.add(f.getValue().name);
        }
        if(names.isEmpty()){notice("Сначала создай папку на рабочем столе.");return;}
        present(new RoseSheet.Builder(this).setTitle("Перенести в папку").folders()
            .setItems(names.toArray(new String[0]),(d,n)->{
                int dest=board.into(src,ids.get(n));
                if(dest>=0){saveMove(src,dest);goTo(dest);}
            }).setNegativeButton("Отмена",null).create());
    }
    void confirmDelete(int g){
        Board.Folder f=board.groups.get(g);if(f==null)return;
        boolean any=board.appCount(g)>0;
        RoseSheet.Builder dialog=new RoseSheet.Builder(this).setTitle("Удалить папку «"+f.name+"»?")
           .setMessage(any?"Приложения останутся на телефоне. Куда поместить ярлыки из папки?":"Папка пуста. Удалить её с рабочего стола?")
           .setNegativeButton("Отмена",null);
        if(any)dialog.setPositiveButton("На рабочий стол",(d,k)->deleteFolder(g,true))
                     .setNeutralButton("Убрать ярлыки",(d,k)->deleteFolder(g,false));
        else dialog.setPositiveButton("Удалить",(d,k)->deleteFolder(g,false));
        present(dialog.create());
    }
    void deleteFolder(int g,boolean keep){
        board.removeFolder(g,keep,screen);group=-1;leaf=0;save();
        notice("Папка удалена. Отменить можно в меню часов.");
    }
    void folderName(int g,int dst,int src){
        final EditText input=new EditText(this);
        input.setSingleLine(true);input.setHint("Название папки");input.setTextSize(17);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(36)});
        input.setTextColor(LIGHT);input.setText(g>=0?board.groups.get(g).name:"Новая папка");
        input.setSelectAllOnFocus(true);
        FrameLayout inputBox=new FrameLayout(this);
        inputBox.setPadding(0,dp(6),0,dp(1));Rose.field(this,input);
        inputBox.addView(input,new FrameLayout.LayoutParams(MATCH,WRAP));
        RoseSheet dialog=new RoseSheet.Builder(this).setTitle(g>=0?"Переименовать папку":"Создать папку")
            .setView(inputBox)
            .setPositiveButton(g>=0?"Сохранить":"Создать",(d,k)->{
                String name=input.getText().toString().trim();if(name.isEmpty())name="Новая папка";
                if(g>=0){board.groups.get(g).name=name;save();}
                else{
                    int to=dst>=0?dst:board.freeOnDesk(screen);
                    int created=board.make(to,src,name);if(created<0)return;
                    save();goTo(to);
                    if(board.appCount(created)==0)openFolder(created,0);
                }
            }).setNegativeButton("Отмена",null).create();
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        input.setOnEditorActionListener((v,action,e)->{
            if(action==android.view.inputmethod.EditorInfo.IME_ACTION_DONE){dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick();return true;}
            return false;
        });
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        present(dialog);input.requestFocus();input.selectAll();
    }
    void emptyMenu(int i){
        if(group>=0){
            if(i>=0)pick(i,false);else pick(-2,false);
            return;
        }
        String[] items={"Создать папку","Добавить приложение","Виджеты","Настройки лаунчера"};
        present(new RoseSheet.Builder(this).setTitle("Рабочий стол").setItems(items,(d,k)->{
            if(k==0)folderName(-1,i,-1);
            if(k==1)pick(i>=0?i:-3,false);
            if(k==2)widgets.pick(i);
            if(k==3)options();
        }).create());
    }
    void edit(int i){
        if(empty(i)){emptyMenu(i);return;}
        if(!special(i)&&!index.ready){waitingFor=i;waitingEdit=true;return;}
        ArrayList<String> names=new ArrayList<>();
        ArrayList<Runnable> actions=new ArrayList<>();
        App resolved=applications.certain(i);
        names.add("Переместить");actions.add(()->moves.begin(i,false));
        if(folder(i)){
            int g=board.folder(i);
            names.add("Добавить приложение");actions.add(()->{openFolder(g,0);pick(-2,false);});
            names.add("Переименовать");actions.add(()->folderName(g,-1,-1));
            names.add("Удалить папку");actions.add(()->confirmDelete(g));
        }else{
            if(board.parent(i)>=0){
                names.add("На рабочий стол");actions.add(()->takeOut(i));
            }else{
                names.add("Создать папку");actions.add(()->folderName(-1,i,-1));
            }
            if(!board.groups.isEmpty()){
                names.add(board.parent(i)>=0?"В другую папку":"В папку");actions.add(()->chooseFolder(i));
            }
            if(!board.at(i).home()){
                if(resolved==null){
                    if(bound[i]!=null){
                        App candidate=bound[i];
                        names.add("Проверить приложение");actions.add(()->{
                            if(!applications.check(candidate))return;
                            present(new RoseSheet.Builder(this).setTitle("Привязать приложение?")
                                .setMessage("Совпало только название. Проверь приложение перед привязкой.\n\n"+candidate.label+"\n"+candidate.pkg)
                                .setPositiveButton("Привязать",(d,k)->{
                                    if(applications.check(candidate)&&i<bound.length&&bound[i]!=null&&candidate.id.equals(bound[i].id)){
                                        accept(i,candidate);edit(i);
                                    }
                                }).setNegativeButton("Отмена",null).create());
                        });
                    }
                    names.add("Переименовать");actions.add(()->applications.rename(i,null));
                }
                names.add("Выбрать приложение");actions.add(()->pick(i,false));
                if(customIcons.key(resolved)==null){
                    names.add("Выбрать значок");actions.add(()->art(i));
                }
                if(!board.at(i).key.equals("-")&&(!board.at(i).app.isEmpty()||!board.at(i).art.isEmpty())){
                    names.add("Вернуть исходный ярлык");actions.add(()->resetSlot(i));
                }
            }
            names.add("Убрать ярлык");actions.add(()->remove(i));
        }
        applications.menu(i,resolved,names,actions);
    }
    void pickFor(int dest,App a){
        if(applications.hidden(a.pkg)||dest>=board.size())return;
        if(dest==-1){launch(a);return;}
        int pos=dest;
        if(dest==-2&&group>=0)pos=board.freeInFolder(group);
        else if(dest<0)pos=board.freeOnDesk(screen);
        assign(pos,a);goTo(pos);
    }
    void undoLayout(){widgets.undo();}
    void iconOptions(){new HomeSettings(this).styles();}
    void options(){new HomeSettings(this).open(0);}
    void art(int i){new Gallery(this,i);}
    EditText searchField(String hint){
        EditText search=new EditText(this);search.setTypeface(fonts.menu(search.getTypeface()));search.setHint(hint);search.setHintTextColor(windows.source==null?0xffc299b5:windows.soft);search.setTextColor(windows.paper);
        search.setSingleLine(true);search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);search.setBackground(Rose.surface(this,18,0xff46162f,0xff310f29,Rose.LINE));search.setPadding(dp(15),0,dp(13),0);
        search.setTextSize(16);search.setHighlightColor(windows.source==null?0x7ab93878:WindowTheme.alpha(windows.accent,90));
        search.setCompoundDrawablesRelative(Rose.glyph(this,R.drawable.ui_search,20,Rose.BUD),null,null,null);
        search.setCompoundDrawablePadding(dp(9));
        return search;
    }
    void pick(int slot,boolean googleOnly){pick(slot,googleOnly,null);}
    void pickIconApp(String query){pick(-4,false,query);}
    private void pick(int slot,boolean googleOnly,String iconQuery){
        boolean forIcon=iconQuery!=null;
        tracking=false;
        Dialog d=new Dialog(this,android.R.style.Theme_Material_NoActionBar);
        Window win=d.getWindow();
        win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);Rose.page(this,box);
        box.setPadding(dp(16),Math.max(dp(12),topInset),dp(16),Math.max(dp(8),bottomInset));
        TextView heading=Rose.pageTitle(this,(forIcon?"Свои значки":slot>=0?("Выбрать для «"+caption(slot)+"»"):slot==-2?"Добавить в папку":slot==-3?"На рабочий стол":"Все приложения"));
        heading.setGravity(Gravity.START|Gravity.CENTER_VERTICAL); heading.setOnClickListener(v->{
            d.dismiss();if(forIcon)new HomeSettings(this).styles();
        });
        if(forIcon)d.setOnCancelListener(v->new HomeSettings(this).styles());
        box.addView(heading,new LinearLayout.LayoutParams(MATCH,dp(52)));
        if(slot>=0&&bound[slot]==null&&!empty(slot)&&!folder(slot)){
            TextView hint=text("Для этого места нужен ярлык. Выбери приложение из списка.",13,0xffefbfdb);
            hint.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);hint.setMaxLines(3);
            box.addView(hint,new LinearLayout.LayoutParams(MATCH,dp(54)));
        }
        EditText search=searchField("Поиск по названию");
        if(forIcon){
            search.setText(iconQuery);search.setSelection(search.length());
            TextView tip=Rose.label(this,"Выбери приложение, чтобы поставить свою картинку. Изменённые значки вверху.",14,Rose.SOFT);
            tip.setPadding(dp(4),dp(4),dp(4),dp(14));box.addView(tip);
        }
        box.addView(search,new LinearLayout.LayoutParams(MATCH,dp(48)));
        ListView list=new ListView(this);list.setSelector(Rose.tap(this,13));list.setDividerHeight(0);list.setFastScrollEnabled(false);list.setSmoothScrollbarEnabled(true);list.setScrollingCacheEnabled(false);list.setPadding(0,dp(7),0,0);
        box.addView(list,new LinearLayout.LayoutParams(MATCH,0,1));
        TextView empty=text("Ничего не найдено",16,windows.accent);box.addView(empty,new LinearLayout.LayoutParams(MATCH,dp(82)));list.setEmptyView(empty);
        final ArrayList<App> view=new ArrayList<>();
        BaseAdapter adapter=new BaseAdapter(){
            public int getCount(){return view.size();}
            public App getItem(int n){return view.get(n);}
            public long getItemId(int n){return n;}
            public View getView(int n, View row,ViewGroup parent){
                LinearLayout r=(LinearLayout)row;
                if(r==null){
                    r=new LinearLayout(Home.this);r.setGravity(Gravity.CENTER_VERTICAL);r.setMinimumHeight(dp(62));
                    r.addView(new ImageView(Home.this),new LinearLayout.LayoutParams(dp(42),dp(42)));
                    LinearLayout col=new LinearLayout(Home.this);col.setOrientation(LinearLayout.VERTICAL);
                    col.setPadding(dp(14),0,dp(6),0);
                    for(int i=0;i<2;i++){
                        TextView t=text("",i==0?16:11,i==0?windows.paper:windows.soft);
                        if(i==0)t.setTypeface(fonts.label(android.graphics.Typeface.DEFAULT));
                        t.setGravity(Gravity.START);col.addView(t,new LinearLayout.LayoutParams(MATCH,WRAP));
                    }
                    r.addView(col,new LinearLayout.LayoutParams(0,WRAP,1));
                    if(slot==-1){
                        ImageView options=Rose.image(Home.this,R.drawable.ui_more,Rose.BUD);
                        options.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
                        options.setBackground(Rose.tap(Home.this,24));options.setFocusable(false);
                        int pad=dp(12);options.setPadding(pad,pad,pad,pad);
                        options.setOnClickListener(v->applications.drawer((App)v.getTag()));
                        r.addView(options,new LinearLayout.LayoutParams(dp(48),dp(48)));
                    }else if(forIcon){
                        ImageView edit=Rose.image(Home.this,R.drawable.ui_plus,Rose.BUD);
                        int pad=dp(8);edit.setPadding(pad,pad,pad,pad);
                        edit.setBackground(Rose.surface(Home.this,14,0x24ff98c2,0x15ef69ab,Rose.LINE));
                        r.addView(edit,new LinearLayout.LayoutParams(dp(36),dp(36)));
                    }
                }
                App a=getItem(n);icons.thumbnail((ImageView)r.getChildAt(0),binding.resolve(a),a,Math.min(192,dp(42)));
                LinearLayout col=(LinearLayout)r.getChildAt(1);
                String label=applications.name(a);
                ((TextView)col.getChildAt(0)).setText(label);
                if(slot==-1){
                    View options=r.getChildAt(2);options.setTag(a);
                    options.setContentDescription("Действия с приложением "+label);
                }
                if(forIcon){
                    boolean own=customIcons.key(a)!=null;
                    ((ImageView)r.getChildAt(2)).setImageResource(own?R.drawable.ui_edit:R.drawable.ui_plus);
                    r.setContentDescription(label+", "+a.pkg+(own?", изменить свой значок":", добавить значок"));
                }
                ((TextView)col.getChildAt(1)).setText(a.pkg);
                return r;
            }
        };
        list.setAdapter(adapter);icons.follow(list,Math.min(192,dp(42)),6);
        ArrayList<App> available=new ArrayList<>();
        Runnable filter=()->{
            empty.setText(index.ready?"Ничего не найдено":"Загрузка приложений…");
            view.clear();String term=search.getText().toString().trim().toLowerCase(RU);
            for(App a:available){
                if(a.search.contains(term)){view.add(a);continue;}
                if(board.appPrefs.names.isEmpty())continue;
                String alias=applications.alias(a);
                if(alias!=null&&alias.toLowerCase(RU).contains(term))view.add(a);
            }
            adapter.notifyDataSetChanged();list.setSelection(0);
        };
        Runnable reload=()->{
            available.clear();
            for(App a:apps)if(!applications.hidden(a.pkg)&&(!googleOnly||a.pkg.startsWith("com.google.")||
                a.pkg.equals("com.android.chrome")||a.pkg.equals("com.android.vending")))available.add(a);
            if(!board.appPrefs.names.isEmpty()){
                java.text.Collator order=java.text.Collator.getInstance(RU);
                available.sort((x,y)->order.compare(applications.name(x),applications.name(y)));
            }
            if(forIcon)available.sort(Comparator.comparing(a->customIcons.key(a)==null));
            filter.run();
        };
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int p,int c,int a){}
            public void onTextChanged(CharSequence s,int st,int b,int c){filter.run();}
            public void afterTextChanged(Editable s){}
        });
        list.setOnItemClickListener((v,cell,k,id)->{
            if(k<0||k>=view.size())return;
            App a=view.get(k);d.dismiss();
            if(forIcon)new IconEditor(this,a,search.getText().toString()).open();
            else pickFor(slot,a);
        });
        if(slot==-1)list.setOnItemLongClickListener((v,row,k,id)->{
            if(k>=0&&k<view.size())applications.drawer(view.get(k));
            return true;
        });
        reload.run();d.setContentView(box);present(d);
        index.refreshDrawer=()->{if(d.isShowing())reload.run();};
        if(slot==-1)Motion.enter(box,dp(22),.78f);
    }
    @Override public void onBackPressed(){
        if(waitingFor>=0){waitingFor=-1;return;}
        if(widgets.editor!=null){widgets.editor.close(false);return;}
        if(moves.selected>=0||moves.armed>=0){
            fingerDown=false;tracking=false;swiping=false;recycleVelocity();moves.cancel();
        }
        else if(group>=0)closeFolder();
        else if(screen!=0)showDesk(0);
        else if(!Intent.ACTION_MAIN.equals(getIntent().getAction())||!getIntent().hasCategory(Intent.CATEGORY_HOME)) super.onBackPressed();
    }
    @Override public void onNewIntent(Intent in){
        super.onNewIntent(in);waitingFor=-1;
        if(widgets.editor!=null)widgets.editor.close(false);
        moves.cancel();closePanel();setIntent(in);
        if(screen!=0||group>=0)showDesk(0);
    }
    @Override protected void onPause(){
        index.pause();waitingFor=-1;moves.cancel();fingerDown=false;tracking=false;swiping=false;
        motion.stop();swipe.pause();recycleVelocity();super.onPause();
    }
    @Override public void onTrimMemory(int level){
        super.onTrimMemory(level);
        if(level>=TRIM_MEMORY_RUNNING_LOW&&level!=TRIM_MEMORY_UI_HIDDEN)icons.trim();
    }
    @Override protected void onDestroy(){
        fonts.close();wallpapers.close();index.close();motion.stop();swipe.pause();closePanel();icons.release();super.onDestroy();
    }
}
