package ru.pandemonium.home;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import static ru.pandemonium.home.Home.*;

/** Coordinates live views, board reservations and the edit overlay. */
final class Widgets {
    final Home h;
    final SystemWidgets system;
    final HashMap<Widget,Frame> frames=new HashMap<>();
    WidgetEditor editor;
    boolean started,receiving,charging;
    int percent=-1;
    Widgets(Home home,Bundle saved){
        h=home;system=new SystemWidgets(this,saved);
    }
    private int registered;
    final BroadcastReceiver changes=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent intent){
            boolean power=Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction());
            if(power){
                int level=intent.getIntExtra(BatteryManager.EXTRA_LEVEL,-1);
                int max=intent.getIntExtra(BatteryManager.EXTRA_SCALE,100);
                int next=level<0||max<1?-1:Math.min(100,Math.round(level*100f/max));
                boolean plugged=intent.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)!=0;
                if(percent==next&&charging==plugged)return;
                percent=next;charging=plugged;
            }
            for(Frame frame:frames.values()){
                if(!(frame.body instanceof WidgetFace))continue;
                if(power&&Widget.POWER.equals(frame.item.type)){
                    frame.body.setContentDescription(batteryTitle());frame.body.invalidate();
                }else if(!power&&Widget.MONTH.equals(frame.item.type))frame.body.invalidate();
            }
        }
    };
    String batteryTitle(){
        return percent>=0?"Заряд "+percent+"%"+(charging?", заряжается":""):"Заряд";
    }
    void start(){
        started=true;listen();
        // Date broadcasts can have occurred while the launcher was stopped.
        for(Frame f:frames.values())if(Widget.MONTH.equals(f.item.type))f.body.invalidate();
    }
    void stop(){started=false;listen();}
    void listen(){
        boolean external=false;int mask=0;
        if(started)for(Widget w:h.board.widgets){
            if(Widget.POWER.equals(w.type))mask|=1;
            if(Widget.MONTH.equals(w.type))mask|=2;
            if(w.external())external=true;
        }
        if(external)system.start();else system.stop();
        if(registered==mask)return;
        if(receiving){h.unregisterReceiver(changes);receiving=false;registered=0;}
        if(mask==0)return;
        IntentFilter f=new IntentFilter();
        if((mask&1)!=0)f.addAction(Intent.ACTION_BATTERY_CHANGED);
        if((mask&2)!=0){
            f.addAction(Intent.ACTION_DATE_CHANGED);f.addAction(Intent.ACTION_TIME_CHANGED);
            f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        }
        try{
            Intent battery=Build.VERSION.SDK_INT>=33?h.registerReceiver(changes,f,Context.RECEIVER_NOT_EXPORTED):h.registerReceiver(changes,f);
            receiving=true;registered=mask;
            if(battery!=null)changes.onReceive(h,battery);
        }catch(RuntimeException ignored){}
    }
    final class Frame extends FrameLayout {
        final Widget item;
        final View body;
        final int slop;
        float px,py;
        long down;
        boolean held;
        Frame(Widget w){
            super(h);item=w;
            slop=ViewConfiguration.get(h).getScaledTouchSlop();
            setSaveFromParentEnabled(false);
            View view;
            if(w.external()){
                view=system.view(w);
                if(view==null){
                    TextView gone=h.text(w.label+"\nВиджет недоступен",13,LIGHT);
                    gone.setMaxLines(3);gone.setBackground(h.rounded(0xf0351027,18));
                    gone.setOnClickListener(v->menu(w));view=gone;
                }
            }else view=new WidgetFace(Widgets.this,w);
            body=view;
            if(Widget.POWER.equals(w.type))view.setContentDescription(batteryTitle());
            addView(view,new FrameLayout.LayoutParams(MATCH,MATCH));
            setOnLongClickListener(v->{menu(w);return true;});
        }
        void hold(){
            if(!isShown()||editor!=null||h.moves.selected>=0)return;
            held=true;h.tracking=false;
            MotionEvent cancel=MotionEvent.obtain(down,SystemClock.uptimeMillis(),MotionEvent.ACTION_CANCEL,px,py,0);
            super.dispatchTouchEvent(cancel);cancel.recycle();
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            menu(item);
        }
        final Runnable timer=this::hold;
        @Override protected void onDetachedFromWindow(){removeCallbacks(timer);super.onDetachedFromWindow();}
        @Override public boolean dispatchTouchEvent(MotionEvent e){
            int a=e.getActionMasked();
            if(a==MotionEvent.ACTION_DOWN){
                held=false;down=e.getDownTime();px=e.getX();py=e.getY();removeCallbacks(timer);
                postDelayed(timer,Math.max(250,ViewConfiguration.getLongPressTimeout()-35));
            }else if(a!=MotionEvent.ACTION_MOVE||Math.hypot(e.getX()-px,e.getY()-py)>slop){
                removeCallbacks(timer);
            }
            if(!held)super.dispatchTouchEvent(e);
            return true;
        }
    }
    static void detach(View view){
        if(view.getParent() instanceof ViewGroup)((ViewGroup)view.getParent()).removeView(view);
    }
    void forgetExternal(){
        Iterator<Frame> it=frames.values().iterator();
        while(it.hasNext()){
            Frame f=it.next();if(f.item.external()){detach(f);it.remove();}
        }
    }
    void prune(){
        Iterator<Frame> it=frames.values().iterator();
        while(it.hasNext()){
            Frame f=it.next();
            if(!h.board.widgets.contains(f.item)){detach(f);it.remove();}
        }
        listen();
    }
    void mount(FrameLayout layer,int page){
        if(h.root.getWidth()<=0)return;
        for(Frame f:frames.values())if(f.getParent()==layer&&
                (f.item.page!=page||editor!=null&&f.item==editor.old))detach(f);
        if(page<0)return;
        for(Widget item:h.board.widgets){
            if(item.page!=page||editor!=null&&item==editor.old)continue;
            Frame frame=frames.get(item);
            if(frame==null){frame=new Frame(item);frames.put(item,frame);}
            Rect bounds=WidgetEditor.bounds(h,item);
            if(frame.getParent()!=layer){detach(frame);layer.addView(frame);}
            FrameLayout.LayoutParams params=(FrameLayout.LayoutParams)frame.getLayoutParams();
            if(params.width!=bounds.width()||params.height!=bounds.height()||
               params.leftMargin!=bounds.left||params.topMargin!=bounds.top)
                Home.put(frame,bounds.centerX(),bounds.centerY(),bounds.width(),bounds.height());
        }
    }
    boolean hit(float x,float y){
        if(h.group>=0||h.board.widgets.isEmpty())return false;
        int[] loc=new int[2];h.root.getLocationInWindow(loc);
        for(Widget t:h.board.widgets)if(t.page==h.screen&&WidgetEditor.bounds(h,t).contains((int)x-loc[0],(int)y-loc[1]))return true;
        return false;
    }
    void pick(int id){
        h.moves.cancel();h.tracking=false;
        int pos=h.board.desktops.get(h.screen).indexOf(id);
        new WidgetPicker(this,Math.max(0,pos));
    }
    int[] limits(Widget t){
        if(t.external())return system.limits(t);
        if(t.type.equals(Widget.MONTH))return new int[]{2,4,2,6};
        if(t.type.equals(Widget.SEARCH))return new int[]{2,4,1,1};
        if(t.type.equals(Widget.POWER))return new int[]{1,4,1,2};
        return new int[]{2,4,1,6};
    }
    void edit(Widget old,Widget t,int desired){
        if(editor!=null||system.pending!=null)return;
        h.closePanel();h.moves.cancel();h.tracking=false;
        int page=old==null?h.screen:old.page;
        editor=new WidgetEditor(this,old,t,page,desired,limits(t));
        h.root.addView(editor,new FrameLayout.LayoutParams(MATCH,MATCH));
        editor.show();
    }
    void place(Widget old,Widget next){
        if(next.external()&&old==null)system.begin(next);
        else if(!store(old,next))h.notice("Место уже занято.");
    }
    boolean store(Widget old,Widget next){
        if(!h.board.setWidget(old,next))return false;
        h.screen=next.page;h.group=-1;h.save();return true;
    }
    void undo(){
        ArrayList<Widget> before=new ArrayList<>(h.board.widgets);
        if(h.board.undo()){
            for(Widget t:before)if(t.external()){
                boolean present=false;
                for(Widget w:h.board.widgets)if(t.id==w.id)present=true;
                if(!present)system.release(t.id);
            }
            h.group=-1;h.leaf=0;h.bind();h.notice("Последнее изменение отменено.");
        }else h.notice("Пока нечего отменять.");
    }
    void remove(Widget t){
        if(!h.board.removeWidget(t))return;
        if(t.external())system.release(t.id);
        h.bind();
    }
    void tap(Widget t){
        if(h.moves.selected>=0||editor!=null)return;
        if(t.type.equals(Widget.SEARCH)){h.pick(-1,false);return;}
        if(t.type.equals(Widget.NOTE)){note(t);return;}
        try{
            if(t.type.equals(Widget.MONTH))
                h.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("content://com.android.calendar/time/"+System.currentTimeMillis())));
            else h.startActivity(new Intent("android.intent.action.POWER_USAGE_SUMMARY"));
        }catch(RuntimeException unavailable){
            if(t.type.equals(Widget.MONTH)){
                for(String p:Catalog.key("calendar").pkgs)if(h.packages.containsKey(p)){h.launch(h.packages.get(p));return;}
            }
            h.notice("На телефоне нет приложения для этого действия.");
        }
    }
    void note(Widget t){
        EditText text=new EditText(h);text.setTextColor(LIGHT);text.setHintTextColor(0xffcf9ab6);
        text.setHint("Текст заметки");text.setTextSize(17);text.setMinLines(3);text.setMaxLines(8);
        text.setGravity(Gravity.TOP|Gravity.START);
        text.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(1200)});
        text.setText(t.note);text.setSelection(text.length());
        FrameLayout input=new FrameLayout(h);input.setPadding(0,h.dp(5),0,0);Rose.field(h,text);
        input.addView(text,new FrameLayout.LayoutParams(MATCH,WRAP));
        RoseSheet d=new RoseSheet.Builder(h).setTitle("Заметка").setView(input)
            .setPositiveButton("Сохранить",(dialog,k)->store(t,t.text(text.getText().toString())))
            .setNegativeButton("Отмена",null).create();
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        h.present(d);text.requestFocus();
    }
    void menu(Widget t){
        if(!h.board.widgets.contains(t)||editor!=null)return;
        h.tracking=false;h.moves.cancel();
        ArrayList<String> actions=new ArrayList<>();ArrayList<Runnable> handlers=new ArrayList<>();
        actions.add("Переместить или изменить размер");handlers.add(()->edit(t,t,t.pos));
        if(t.type.equals(Widget.NOTE)){actions.add("Изменить заметку");handlers.add(()->note(t));}
        if(t.external()){
            AppWidgetProviderInfo info=system.provider(t);
            if(info!=null&&info.configure!=null&&Build.VERSION.SDK_INT>=28&&
                    (info.widgetFeatures&AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE)!=0){
                actions.add("Настроить");handlers.add(()->system.configure(t));
            }
        }
        actions.add("Убрать виджет");handlers.add(()->h.present(new RoseSheet.Builder(h)
            .setTitle("Убрать «"+t.label+"»?")
            .setMessage(t.external()?"Приложение останется на телефоне. Чтобы вернуть виджет, добавь его заново.":"Вернуть виджет можно через отмену в меню часов.")
            .setPositiveButton("Убрать",(d,k)->remove(t)).setNegativeButton("Отмена",null).create()));
        h.present(new RoseSheet.Builder(h).setTitle(t.label+"  ·  "+t.w+" × "+t.h)
            .setItems(actions.toArray(new String[0]),(d,n)->handlers.get(n).run()).setNegativeButton("Отмена",null).create());
    }
}
