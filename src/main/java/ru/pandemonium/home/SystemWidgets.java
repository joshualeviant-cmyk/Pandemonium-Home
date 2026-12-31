package ru.pandemonium.home;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.Rect;
import android.os.*;
import android.util.SizeF;
import java.util.*;

import static android.appwidget.AppWidgetManager.*;
import static android.appwidget.AppWidgetProviderInfo.*;

/** Android owns provider configuration and permission dialogs. Only publish a fully bound id. */
final class SystemWidgets {
    static final int HOST=0x5a14,BIND=1410,CONFIGURE=1411,EDIT=1412;
    static final String PENDING="widget.waiting",STAGE="widget.stage",ALLOCATED="widget.allocated";
    final Widgets owner;
    final Home h;
    final AppWidgetHost host;
    final AppWidgetManager manager;
    Widget pending;
    int stage;
    boolean listening;
    SystemWidgets(Widgets widgets,Bundle state){
        owner=widgets;h=widgets.h;
        manager=AppWidgetManager.getInstance(h);
        host=new AppWidgetHost(h,HOST){
            @Override protected void onProvidersChanged(){
                super.onProvidersChanged();
                if(!h.isDestroyed()&&!h.board.widgets.isEmpty())h.root.post(()->{
                    if(!h.isDestroyed()&&owner.editor==null&&!h.swipe.settling()){
                        owner.forgetExternal();h.showActive();
                    }
                });
            }
        };
        int id=h.prefs.getInt(ALLOCATED,0);
        if(id<=0)return;
        if(state!=null&&state.containsKey(PENDING)){
            try{
                Widget t=Widget.read(new org.json.JSONArray(state.getString(PENDING)));
                int s=state.getInt(STAGE);
                if(t.id==id&&t.valid()&&t.external()&&(s==BIND||s==CONFIGURE)){
                    pending=t;stage=s;return;
                }
            }catch(Exception ignored){}
        }
        // Unfinished session after a cold launch. Never release a committed id.
        boolean used=false;
        for(Widget t:h.board.widgets)if(t.id==id)used=true;
        if(!used)release(id);
        clearPending();
    }
    void save(Bundle state){
        if(pending!=null){state.putString(PENDING,pending.encode().toString());state.putInt(STAGE,stage);}
    }
    void start(){
        if(!listening)try{host.startListening();listening=true;}catch(RuntimeException ignored){}
    }
    void stop(){
        if(listening)try{host.stopListening();}catch(RuntimeException ignored){}finally{listening=false;}
    }
    List<AppWidgetProviderInfo> providers(){
        ArrayList<AppWidgetProviderInfo> result=new ArrayList<>();
        if(manager==null)return result;
        try{
            for(AppWidgetProviderInfo info:manager.getInstalledProviders()){
                if(info==null||info.provider==null)continue;
                if(info.widgetCategory!=0&&(info.widgetCategory&WIDGET_CATEGORY_HOME_SCREEN)==0)continue;
                if(Build.VERSION.SDK_INT>=28&&(info.widgetFeatures&WIDGET_FEATURE_HIDE_FROM_PICKER)!=0)continue;
                result.add(info);
            }
        }catch(RuntimeException ignored){}
        return result;
    }
    AppWidgetProviderInfo provider(Widget t){
        if(manager==null)return null;
        if(t.id>0){
            try{
                AppWidgetProviderInfo info=manager.getAppWidgetInfo(t.id);
                if(info!=null&&info.provider!=null&&info.provider.flattenToString().equals(t.component))return info;
            }catch(RuntimeException ignored){}
            return null;
        }
        for(AppWidgetProviderInfo i:providers())if(i.provider.flattenToString().equals(t.component))return i;
        return null;
    }
    int span(int px,int cap){
        int unit=Math.max(1,h.dp(77));
        return Math.max(1,Math.min(cap,(px+unit-1)/unit));
    }
    Widget model(AppWidgetProviderInfo info,String name){
        int cols=span(info.minWidth,4),rows=span(info.minHeight,6);
        if(Build.VERSION.SDK_INT>=31){
            if(info.targetCellWidth>0)cols=Math.min(4,info.targetCellWidth);
            if(info.targetCellHeight>0)rows=Math.min(6,info.targetCellHeight);
        }
        return new Widget(Widget.SYSTEM,name,info.provider.flattenToString(),0,"",0,0,cols,rows);
    }
    int[] limits(Widget t){
        AppWidgetProviderInfo i=provider(t);
        if(i==null)return new int[]{t.w,t.w,t.h,t.h};
        boolean x=(i.resizeMode&RESIZE_HORIZONTAL)!=0,y=(i.resizeMode&RESIZE_VERTICAL)!=0;
        int minX=x?Math.min(t.w,span(i.minResizeWidth,4)):t.w;
        int minY=y?Math.min(t.h,span(i.minResizeHeight,6)):t.h;
        int maxX=x?4:t.w,maxY=y?6:t.h;
        if(Build.VERSION.SDK_INT>=31){
            if(x&&i.maxResizeWidth>0)maxX=Math.max(t.w,span(i.maxResizeWidth,4));
            if(y&&i.maxResizeHeight>0)maxY=Math.max(t.h,span(i.maxResizeHeight,6));
        }
        return new int[]{minX,maxX,minY,maxY};
    }
    Bundle options(Widget t){
        Bundle b=new Bundle();
        b.putInt(OPTION_APPWIDGET_HOST_CATEGORY,WIDGET_CATEGORY_HOME_SCREEN);
        if(h.root.getWidth()<=0)return b;
        Rect bounds=WidgetEditor.bounds(h,t);
        float density=h.getResources().getDisplayMetrics().density;
        Rect padding=AppWidgetHostView.getDefaultPaddingForWidget(h,ComponentName.unflattenFromString(t.component),null);
        int x=Math.max(1,(int)((bounds.width()-padding.left-padding.right)/density));
        int y=Math.max(1,(int)((bounds.height()-padding.top-padding.bottom)/density));
        b.putInt(OPTION_APPWIDGET_MIN_WIDTH,x);b.putInt(OPTION_APPWIDGET_MAX_WIDTH,x);
        b.putInt(OPTION_APPWIDGET_MIN_HEIGHT,y);b.putInt(OPTION_APPWIDGET_MAX_HEIGHT,y);
        if(Build.VERSION.SDK_INT>=31){
            ArrayList<SizeF> sizes=new ArrayList<>();
            sizes.add(new SizeF(x,y));b.putParcelableArrayList(OPTION_APPWIDGET_SIZES,sizes);
        }
        return b;
    }
    void begin(Widget t){
        if(pending!=null){h.notice("Заверши добавление предыдущего виджета.");return;}
        AppWidgetProviderInfo info=provider(t);
        if(info==null){h.notice("Виджет больше недоступен.");return;}
        try{
            int id=host.allocateAppWidgetId();
            if(id<=0){h.notice("Android не выделил место для виджета.");return;}
            pending=t.bound(id);stage=BIND;
            h.prefs.edit().putInt(ALLOCATED,id).apply();
            Bundle options=options(t);
            boolean allowed;
            try{allowed=manager.bindAppWidgetIdIfAllowed(id,info.provider,options);}
            catch(SecurityException ask){allowed=false;}
            if(allowed){afterBind();return;}
            Intent ask=new Intent(ACTION_APPWIDGET_BIND)
                .putExtra(EXTRA_APPWIDGET_ID,id).putExtra(EXTRA_APPWIDGET_PROVIDER,info.provider)
                .putExtra(EXTRA_APPWIDGET_OPTIONS,options);
            h.startActivityForResult(ask,BIND);
        }catch(RuntimeException failure){fail("Не удалось запросить разрешение на виджет.");}
    }
    void afterBind(){
        AppWidgetProviderInfo info=provider(pending);
        if(info==null){fail("Android не подтвердил привязку виджета.");return;}
        boolean optional=Build.VERSION.SDK_INT>=31&&(info.widgetFeatures&WIDGET_FEATURE_CONFIGURATION_OPTIONAL)!=0
                    &&(info.widgetFeatures&WIDGET_FEATURE_RECONFIGURABLE)!=0;
        if(info.configure==null||optional){commit();return;}
        stage=CONFIGURE;
        try{host.startAppWidgetConfigureActivityForResult(h,pending.id,0,CONFIGURE,null);}
        catch(RuntimeException unavailable){fail("Приложение не открыло настройки виджета.");}
    }
    void configure(Widget t){
        try{host.startAppWidgetConfigureActivityForResult(h,t.id,0,EDIT,null);}
        catch(RuntimeException unavailable){h.notice("Настройки этого виджета недоступны.");}
    }
    boolean result(int request,int result,Intent data){
        if(request==EDIT){owner.forgetExternal();h.showActive();return true;}
        if(request!=BIND&&request!=CONFIGURE)return false;
        if(pending==null||stage!=request)return true;
        if(result!=Activity.RESULT_OK){fail(null);return true;}
        if(data!=null&&data.getIntExtra(EXTRA_APPWIDGET_ID,pending.id)!=pending.id){
            fail("Android вернул другой виджет.");return true;
        }
        if(request==BIND)afterBind();else commit();
        return true;
    }
    void commit(){
        if(provider(pending)==null||!owner.store(null,pending)){
            fail("Не удалось разместить виджет. Проверь свободное место.");return;
        }
        clearPending();
    }
    void clearPending(){
        pending=null;stage=0;h.prefs.edit().remove(ALLOCATED).apply();
        h.index.editorClosed();
    }
    void fail(String msg){
        if(pending!=null)release(pending.id);
        clearPending();if(msg!=null)h.notice(msg);
    }
    void release(int id){
        if(id>0)try{host.deleteAppWidgetId(id);}catch(RuntimeException ignored){}
    }
    AppWidgetHostView view(Widget t){
        AppWidgetProviderInfo info=provider(t);
        if(info==null)return null;
        try{
            AppWidgetHostView view=host.createView(h,t.id,info);
            view.addOnLayoutChangeListener((v,l,top,r,b,ol,ot,orr,ob)->{
                if(r-l<=0||b-top<=0||(r-l==orr-ol&&b-top==ob-ot))return;
                float density=h.getResources().getDisplayMetrics().density;
                int width=Math.round((r-l)/density),height=Math.round((b-top)/density);
                try{
                    Bundle options=new Bundle();options.putInt(OPTION_APPWIDGET_HOST_CATEGORY,WIDGET_CATEGORY_HOME_SCREEN);
                    if(Build.VERSION.SDK_INT>=31)view.updateAppWidgetSize(options,Collections.singletonList(new SizeF(width,height)));
                    else view.updateAppWidgetSize(options,width,height,width,height);
                }catch(RuntimeException removed){}
            });
            return view;
        }catch(RuntimeException removed){return null;}
    }
}
