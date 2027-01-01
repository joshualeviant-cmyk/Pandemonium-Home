package ru.pandemonium.home;

import android.content.*;
import android.content.pm.*;
import android.os.*;
import java.text.Collator;
import java.util.*;
import java.util.concurrent.*;

/**
 * PM queries, label lookups and sorting run on a serial worker. The main thread sees
 * only complete snapshots. In a burst (for example an APK update), keep all dirty
 * package names, even if another query was in flight. Never interrupt a finger drag.
 */
final class AppIndex {
    private final Home h;
    private final Handler ui=new Handler(Looper.getMainLooper());
    final ThreadPoolExecutor worker=new ThreadPoolExecutor(1,1,5,TimeUnit.SECONDS,
        new LinkedBlockingQueue<>(),r->{
            Thread t=new Thread(r,"LauncherIndex");t.setDaemon(true);return t;
        });
    private final LauncherApps launcher;
    private final InstallShortcuts shortcuts;
    private final Set<String> dirty=new HashSet<>(),deletions=new HashSet<>();
    private final Set<String> announced=new HashSet<>();
    private boolean registered,full=true,running,closed,active;
    boolean ready;
    private Snapshot staged;
    private final Runnable apply=this::publish,scan=this::start;
    Runnable refreshDrawer;
    AppIndex(Home h){
        this.h=h;
        shortcuts=new InstallShortcuts(h);
        worker.allowCoreThreadTimeOut(true);
        launcher=h.getSystemService(LauncherApps.class);
        try{launcher.registerCallback(changes,ui);registered=true;}
        catch(RuntimeException unavailable){ /* Refresh when returning home instead. */ }
        start();
    }
    private final LauncherApps.Callback changes=new LauncherApps.Callback(){
        private void mark(UserHandle user,String... pkgs){
            if(!android.os.Process.myUserHandle().equals(user))return;
            for(String pkg:pkgs)changed(pkg);
        }
        public void onPackageAdded(String pkg,UserHandle user){
            if(closed||pkg==null||pkg.equals(h.getPackageName())||!android.os.Process.myUserHandle().equals(user))return;
            announced.add(pkg);changed(pkg);
        }
        public void onPackageChanged(String pkg,UserHandle user){mark(user,pkg);}
        public void onPackageRemoved(String pkg,UserHandle user){
            if(android.os.Process.myUserHandle().equals(user))removed(pkg);
        }
        public void onPackagesAvailable(String[] pkgs,UserHandle u,boolean replacing){mark(u,pkgs);}
        public void onPackagesUnavailable(String[] pkgs,UserHandle u,boolean replacing){mark(u,pkgs);}
        public void onPackagesSuspended(String[] pkgs,UserHandle u){mark(u,pkgs);}
        public void onPackagesUnsuspended(String[] pkgs,UserHandle u){mark(u,pkgs);}
    };
    void removed(String pkg){
        if(!closed&&pkg!=null&&!pkg.equals(h.getPackageName())){
            deletions.add(pkg);changed(pkg);
        }
    }
    void changed(String pkg){
        if(closed||pkg==null||pkg.equals(h.getPackageName()))return;
        dirty.add(pkg);
        if(!active||running)return;
        ui.removeCallbacks(scan);ui.postDelayed(scan,180);
    }
    void resume(){
        active=true;
        if(!registered&&ready)full=true;
        if(full||!dirty.isEmpty())start();
        else if(staged!=null)ui.post(apply);
    }
    void pause(){
        active=false;ui.removeCallbacks(scan);ui.removeCallbacks(apply);
    }
    void editorClosed(){
        if(active&&staged!=null)ui.post(apply);
    }
    void close(){
        closed=true;pause();refreshDrawer=null;staged=null;
        if(registered)try{launcher.unregisterCallback(changes);}catch(RuntimeException ignored){}
        worker.shutdownNow();ui.removeCallbacksAndMessages(null);
    }

    static final class Snapshot {
        final Map<String,Home.App> byId=new LinkedHashMap<>(),byPackage=new HashMap<>();
        final ArrayList<Home.App> sorted=new ArrayList<>();
        final Set<String> invalidated=new HashSet<>(),absent=new HashSet<>();
        final Set<String> forgotten=new HashSet<>();
        boolean reset;
        void query(PackageManager pm,String own,String pkg){
            Intent q=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            if(pkg!=null)q.setPackage(pkg);
            for(ResolveInfo r:pm.queryIntentActivities(q,0)){
                if(Thread.currentThread().isInterrupted())return;
                ActivityInfo info=r.activityInfo;
                if(info==null||!info.exported||own.equals(info.packageName)||
                   pkg!=null&&!pkg.equals(info.packageName))continue;
                try{
                    Home.App app=new Home.App(r,pm);
                    byId.putIfAbsent(app.id.flattenToString(),app);
                }catch(RuntimeException removed){ /* Removed during a scan. */ }
            }
        }
        private boolean uninstalled(PackageManager pm,String pkg){
            if(byPackage.containsKey(pkg))return false;
            try{pm.getApplicationInfo(pkg,0);return false;}
            catch(PackageManager.NameNotFoundException gone){return true;}
            catch(RuntimeException uncertain){return false;}
        }
        void build(PackageManager pm,String own,Map<String,Home.App> prior,Set<String> packages,Set<String> known){
            if(packages==null)query(pm,own,null);
            else{
                for(Map.Entry<String,Home.App> e:prior.entrySet())
                    if(!packages.contains(e.getValue().pkg))byId.put(e.getKey(),e.getValue());
                for(String pkg:packages)query(pm,own,pkg);
            }
            for(Home.App a:byId.values())byPackage.putIfAbsent(a.pkg,a);
            // Disabled launch activities, replacement and cancellation are not
            // removals. Check both the package event and actual installation.
            absent.removeIf(pkg->!uninstalled(pm,pkg));
            // A cold scan can detect a missed uninstall. Only forget membership
            // here: deleting layout entries still requires a removal event.
            if(reset)for(String pkg:known)
                if(!absent.contains(pkg)&&uninstalled(pm,pkg))forgotten.add(pkg);
            sorted.addAll(byId.values());
            Collator sort=Collator.getInstance(Home.RU);
            sorted.sort((a,b)->sort.compare(a.label,b.label));
        }
    }
    private void start(){
        if(running||closed||(!full&&dirty.isEmpty()))return;
        ui.removeCallbacks(scan);ui.removeCallbacks(apply);
        final Set<String> known=shortcuts.baseline();
        final Set<String> targets=full||dirty.size()>12?null:new HashSet<>(dirty);
        dirty.clear();full=false;running=true;
        final Snapshot next=new Snapshot();
        next.absent.addAll(deletions);deletions.clear();
        if(staged!=null){
            next.invalidated.addAll(staged.invalidated);
            next.absent.addAll(staged.absent);
        }
        if(targets!=null)next.invalidated.addAll(targets);
        next.reset=targets==null||(staged!=null&&staged.reset);
        // Published maps are replaced atomically on the main thread, never mutated.
        final Map<String,Home.App> previous=staged==null?h.components:staged.byId;
        final Context context=h.getApplicationContext();
        worker.execute(()->{
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            try{
                next.build(context.getPackageManager(),context.getPackageName(),previous,targets,known);
            }catch(RuntimeException failure){
                ui.post(()->{
                    if(closed)return;
                    deletions.addAll(next.absent);running=false;full=true;ready=true;
                    if(active)h.indexError();
                });
                return;
            }
            if(!worker.isShutdown())ui.post(()->{
                if(closed)return;
                staged=next;running=false;
                if(active)publish();
            });
        });
    }
    private void publish(){
        ui.removeCallbacks(apply);
        if(closed||!active||running||staged==null||h.isFinishing())return;
        if(full||!dirty.isEmpty()){start();return;}
        if(h.widgets.editor!=null||h.widgets.system.pending!=null)return; // keep the draft slot free
        if(h.busyGesture()){ui.postDelayed(apply,64);return;}
        Snapshot incoming=staged;staged=null;
        boolean first=!ready;
        ready=true;
        if(!first)h.icons.invalidateApps(incoming.reset?null:incoming.invalidated);
        boolean changed=false;
        for(String pkg:incoming.absent)changed|=h.applications.removed(pkg);
        for(String pkg:incoming.absent)h.customIcons.removed(pkg);
        for(String pkg:incoming.forgotten)h.customIcons.removed(pkg);
        h.components=incoming.byId;h.packages=incoming.byPackage;h.apps=incoming.sorted;
        shortcuts.apply(incoming,announced,changed);
        // Some installers announce a new package before the launcher activity
        // can be resolved. Retry once, only for that package. No polling loop.
        for(String pkg:announced)if(!incoming.byPackage.containsKey(pkg)&&!incoming.absent.contains(pkg)){
            ui.postDelayed(()->{if(!closed&&!h.packages.containsKey(pkg))changed(pkg);},950);
        }
        announced.clear();
        if(changed){h.moves.cancel();h.bind();h.finishPendingAction();}
        else h.applyApps();
        if(refreshDrawer!=null)refreshDrawer.run();
    }
}
