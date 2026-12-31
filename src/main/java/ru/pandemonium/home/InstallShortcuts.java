package ru.pandemonium.home;

import android.content.SharedPreferences;
import java.util.*;

/** Reconcile only complete, current-profile snapshots on the UI thread. */
final class InstallShortcuts {
    static final String ENABLED="desk.addOnInstall", KNOWN="desk.knownLaunchers.1";
    private final Home h;
    // Null means that this installation of the launcher has no baseline yet.
    // A saved empty set is different: the next app must get its own shortcut.
    private Set<String> known;

    InstallShortcuts(Home h){
        this.h=h;
        known=h.prefs.getStringSet(KNOWN,null);
    }

    Set<String> baseline(){
        // Never mutate a published set. The scan worker may still be reading it.
        return known==null?Collections.emptySet():known;
    }
    void apply(AppIndex.Snapshot snapshot,Set<String> announced,boolean removed){
        // Keep disabled or temporarily unavailable packages. A confirmed removal
        // makes a later reinstallation eligible again, including after a restart.
        Set<String> next=new HashSet<>(baseline());
        next.removeAll(snapshot.absent);
        next.removeAll(snapshot.forgotten);
        boolean enabled=h.prefs.getBoolean(ENABLED,true);
        Map<String,Integer> pinned=null;
        int lastPage=-1;
        String location=null;
        for(Home.App app:snapshot.byId.values()){
            // One launcher activity per package, even for an install with aliases.
            if(!next.add(app.pkg))continue;
            if(known==null&&!announced.contains(app.pkg))continue;
            if(!enabled||h.applications.hidden(app.pkg)||AppActions.system(app))continue;
            if(pinned==null){
                pinned=new HashMap<>();
                for(int i=0;i<h.board.size();i++){
                    Home.App exact=h.binding.target(i,false);
                    if(exact!=null)pinned.putIfAbsent(exact.pkg,i);
                }
            }
            Integer existing=pinned.get(app.pkg);
            if(existing!=null){
                int folder=h.board.parent(existing);
                if(folder>=0)location="«"+app.label+"» в папке «"+h.board.groups.get(folder).name+"»";
                else{
                    int page=h.board.screenFor(existing);
                    if(page>=0&&page!=h.screen)location="«"+app.label+"» на экране "+(page+1);
                }
                continue;
            }
            int slot=h.board.freeOnDesk(h.screen);
            Board.Item item=new Board.Item("-");
            item.app=app.id.flattenToString();item.label=app.label;
            h.board.items.set(slot,item);
            lastPage=h.board.screenFor(slot);
        }
        boolean placed=lastPage>=0;
        if(removed||!next.equals(known)){
            known=next;
            SharedPreferences.Editor edit=h.prefs.edit().putStringSet(KNOWN,next);
            if(removed||placed)h.board.save(edit,removed);
            else edit.apply();
        }
        // Don't take the user out of a folder, a search or a swipe.
        if(placed&&lastPage!=h.screen)h.notice("Новый ярлык на экране "+(lastPage+1));
        else if(!placed&&location!=null)h.notice(location);
    }
}
