package ru.pandemonium.home;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import static ru.pandemonium.home.Home.*;
import static ru.pandemonium.home.Rose.*;
import ru.pandemonium.home.WallpaperStore.Item;

/** Live wallpaper controls inside the existing appearance sheet. */
final class WallpaperStrip extends LinearLayout {
    final Home h;
    final Wallpapers library;
    final HorizontalScrollView scroll;
    final LinearLayout tiles;
    final TextView count,add,remove;
    final int width,height,gap;
    int reveal=-1;

    WallpaperStrip(Home home,boolean compact){
        super(home);h=home;library=h.wallpapers;
        setOrientation(VERTICAL);
        width=h.dp(compact?103:114);height=h.dp(compact?91:148);gap=h.dp(9);
        LinearLayout header=row(h);
        header.setPadding(h.dp(4),h.dp(compact?0:5),0,h.dp(2));
        TextView title=label(h,"Обои",15,BUD);title.setTypeface(h.fonts.menu(MEDIUM));
        header.addView(title,lp(WRAP,WRAP));
        count=label(h,"",13,SOFT);count.setPadding(h.dp(7),0,0,0);
        header.addView(count,weight());
        add=h.text("Добавить",14,h.windows.accent);add.setTypeface(h.fonts.menu(MEDIUM));
        add.setPadding(h.dp(10),0,h.dp(5),0);add.setBackground(tap(h,16));
        add.setCompoundDrawablesRelative(glyph(h,R.drawable.ui_plus,18,BUD),null,null,null);
        add.setCompoundDrawablePadding(h.dp(5));add.setContentDescription("Добавить обои");
        add.setOnClickListener(v->library.pick());
        header.addView(add,lp(WRAP,h.dp(compact?44:48)));
        addView(header,lp(MATCH,WRAP));
        scroll=new HorizontalScrollView(h);scroll.setHorizontalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);
        tiles=row(h);scroll.addView(tiles,new FrameLayout.LayoutParams(WRAP,MATCH));
        scroll.setOnScrollChangeListener((v,x,y,oldX,oldY)->previews());
        addView(scroll,lp(MATCH,height));
        remove=h.text("Удалить из обоев",14,DANGER);
        remove.setCompoundDrawablesRelative(glyph(h,R.drawable.ui_remove,16,DANGER),null,null,null);
        remove.setCompoundDrawablePadding(h.dp(6));remove.setPadding(h.dp(8),0,h.dp(8),0);
        remove.setBackground(tap(h,16));
        addView(remove,lp(WRAP,h.dp(48)));
        rebuild();
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();library.strip=this;
        if(tiles.getChildCount()!=library.items.size())rebuild();
    }
    @Override protected void onDetachedFromWindow(){
        if(library.strip==this)library.strip=null;
        super.onDetachedFromWindow();
    }
    void rebuild(){
        tiles.removeAllViews();
        count.setText(String.valueOf(library.items.size()));
        for(Item item:library.items){
            LayoutParams p=lp(width,height);
            if(tiles.getChildCount()!=0)p.leftMargin=gap;
            tiles.addView(new Tile(item),p);
        }
        progress(0,0);mark();
        for(int i=0;i<tiles.getChildCount();i++)
            if(tiles.getChildAt(i).isSelected())reveal=i;
    }
    void progress(int done,int total){
        add.setEnabled(!library.busy);remove.setEnabled(!library.busy);
        add.setText(!library.busy?"Добавить":total>1?done+" / "+total:"Загрузка…");
    }
    void mark(){
        String active=library.current();
        remove.setVisibility(GONE);
        for(int i=0;i<tiles.getChildCount();i++){
            Tile tile=(Tile)tiles.getChildAt(i);
            boolean selected=tile.item.key.equals(active);
            tile.highlight(selected);
            if(selected&&tile.item.file!=null){
                remove.setVisibility(VISIBLE);
                remove.setOnClickListener(v->confirm(tile.item));
            }
        }
    }
    void confirm(Item item){
        if(library.busy)return;
        h.present(new RoseSheet.Builder(h).setTitle("Удалить обои?")
            .setMessage("«"+item.label+"» исчезнет из подборки. Оригинал останется на устройстве."+
                (item.key.equals(library.current())?" Фон сменится на «В баре».":""))
            .back(h::options).setNegativeButton("Отмена",(d,k)->h.options())
            .setPositiveButton("Удалить",(d,k)->library.remove(item)).create());
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        super.onLayout(changed,l,t,r,b);
        if(reveal>=0&&scroll.getWidth()>0){
            scroll.scrollTo(reveal*(width+gap)-(scroll.getWidth()-width)/2,0);
            reveal=-1;
        }
        previews();
    }
    // Retain images for the visible tiles and one neighbour on either side.
    private void previews(){
        if(scroll.getWidth()==0)return;
        int first=scroll.getScrollX()/(width+gap)-1;
        int last=(scroll.getScrollX()+scroll.getWidth())/(width+gap)+1;
        for(int i=0;i<tiles.getChildCount();i++)
            ((Tile)tiles.getChildAt(i)).preview(i>=first&&i<=last);
    }

    final class Tile extends FrameLayout {
        final Item item;
        final ImageView art,tick;
        final Path mask=new Path();
        volatile boolean requested;
        Tile(Item item){
            super(h);this.item=item;
            setBackground(h.rounded(0xff341329,17));setClipToOutline(true);
            setContentDescription("Обои «"+item.label+"»");setFocusable(true);
            art=new ImageView(h);art.setScaleType(ImageView.ScaleType.CENTER_CROP);
            addView(art,new LayoutParams(MATCH,MATCH));
            View shade=new View(h);
            GradientDrawable fade=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x110b000e,0x000b000e,0x000b000e,0x33090009,0xf0090009});
            fade.setCornerRadius(h.dp(17));shade.setBackground(fade);
            addView(shade,new LayoutParams(MATCH,MATCH));
            tick=image(h,R.drawable.ui_check,DARK);
            int pad=h.dp(3);tick.setPadding(pad,pad,pad,pad);
            tick.setBackground(h.rounded(h.windows.accent,14));
            LayoutParams corner=new LayoutParams(h.dp(20),h.dp(20),Gravity.TOP|Gravity.END);
            corner.topMargin=corner.rightMargin=h.dp(8);addView(tick,corner);
            TextView name=h.text(item.label,13,PAPER);
            name.setTypeface(h.fonts.menu(MEDIUM));name.setShadowLayer(4,0,1,Color.BLACK);
            name.setPadding(h.dp(4),0,h.dp(4),h.dp(9));
            addView(name,new LayoutParams(MATCH,WRAP,Gravity.BOTTOM));
            setOnClickListener(v->{
                if(!isSelected())library.select(item);
                if(getLeft()<scroll.getScrollX()||getRight()>scroll.getScrollX()+scroll.getWidth())
                    scroll.smoothScrollTo(getLeft()-(scroll.getWidth()-getWidth())/2,0);
            });
            if(item.file!=null)setOnLongClickListener(v->{confirm(item);return true;});
        }
        @Override protected void onSizeChanged(int w,int ht,int oldW,int oldH){
            super.onSizeChanged(w,ht,oldW,oldH);
            mask.reset();mask.addRoundRect(0,0,w,ht,h.dp(17),h.dp(17),Path.Direction.CW);
        }
        @Override protected void dispatchDraw(Canvas c){
            if(c.isHardwareAccelerated()){super.dispatchDraw(c);return;}
            c.save();c.clipPath(mask);super.dispatchDraw(c);c.restore();
        }
        @Override protected void onDetachedFromWindow(){
            preview(false);super.onDetachedFromWindow();
        }
        void highlight(boolean active){
            setSelected(active);
            tick.setVisibility(active?VISIBLE:GONE);
            GradientDrawable border=h.rounded(active?Color.TRANSPARENT:0x1d0d030e,17);
            border.setStroke(Math.max(1,h.dp(active?2:.7f)),active?h.windows.accent:WindowTheme.alpha(h.windows.accent,119));
            setForeground(ripple(h,border,17));
        }
        void preview(boolean needed){
            if(needed==requested)return;
            requested=needed;
            if(!needed){art.setImageDrawable(null);return;}
            h.icons.worker.execute(()->{
                if(!requested)return;
                Bitmap bitmap=library.store.read(item,true);
                h.icons.ui.post(()->{
                    if(requested&&isAttachedToWindow()&&!library.closed())art.setImageBitmap(bitmap);
                });
            });
        }
    }
}
