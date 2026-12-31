package ru.pandemonium.home;

import android.content.SharedPreferences;
import org.json.*;
import java.util.*;

/** Persistent positions. Only bottom dock positions 8 to 12 are shared by all desktops. */
final class Board {
    static final String STATE="home.layout.2", PREV="home.layout.undo";
    static final String[] GOOGLE={"google","chrome","gmail","gmaps","gdrive","gtv","gmeet","youtube","ytmusic","gphotos","gfiles","safety"};
    static final class Item {
        String key,app="",art="",label="",title="";
        int group=-1;
        Item(String key){this.key=key;}
        boolean empty(){return group<0&&key.equals("-")&&app.isEmpty();}
        boolean home(){return group<0&&app.isEmpty()&&key.equals("eye");}
        Item(JSONArray v)throws JSONException{
            key=v.getString(0);app=v.getString(1);art=v.getString(2);label=v.getString(3);group=v.getInt(4);title=v.optString(5,"");
        }
        JSONArray encode(){
            JSONArray row=new JSONArray().put(key).put(app).put(art).put(label).put(group);
            if(!title.isEmpty())row.put(title);
            return row;
        }
    }
    static final class Folder {
        String name;
        final ArrayList<Integer> slots=new ArrayList<>();
        Folder(String name){this.name=name;}
        int pages(){return slots.size()/12;}
    }
    AppPreferences appPrefs=new AppPreferences();
    final ArrayList<Item> items=new ArrayList<>();
    final ArrayList<ArrayList<Integer>> desktops=new ArrayList<>();
    final TreeMap<Integer,Folder> groups=new TreeMap<>();
    private final TreeSet<Integer> unused=new TreeSet<>();
    private int next;
    final SharedPreferences prefs;
    private String saved;
    Board(SharedPreferences prefs){
        this.prefs=prefs;
        String old=prefs.getString(STATE,null);
        if(!restore(old)){
            if(old==null||!restore(prefs.getString(PREV,null)))seed();
            if(old!=null)prefs.edit().putString("layout.recovery",old).apply();
            saved=encode();prefs.edit().putString(STATE,saved).apply();
        }else saved=old;
    }
    Item at(int i){return items.get(i);}
    final ArrayList<Widget> widgets=new ArrayList<>();
    private final BitSet occupied=new BitSet();
    boolean covered(int i){return i>=0&&occupied.get(i);}
    boolean blank(int i){return at(i).empty()&&!covered(i);}
    boolean room(Widget t,Widget replacing){
        if(!t.fits()||t.page>desktops.size())return false;
        if(t.page==desktops.size())return true; // preview of a new page
        List<Integer> ids=desktops.get(t.page);
        for(int y=0;y<t.h;y++)for(int x=0;x<t.w;x++){
            int pos=t.pos+4*y+x;
            if(!blank(ids.get(pos))&&(replacing==null||!replacing.covers(t.page,pos)))return false;
        }
        return true;
    }
    private void indexWidgets(){
        occupied.clear();
        for(Widget t:widgets)if(!Widget.mark(t,desktops,items,occupied))
            throw new IllegalStateException("Overlapping widget");
    }
    boolean setWidget(Widget old,Widget t){
        if(old!=null&&!widgets.contains(old))return false;
        if(!t.valid()||!room(t,old))return false;
        if(t.external())for(Widget other:widgets)if(other!=old&&other.id==t.id)return false;
        if(t.page==desktops.size()){
            ArrayList<Integer> page=new ArrayList<>();grow(page,24);desktops.add(page);
        }
        if(old==null)widgets.add(t);else widgets.set(widgets.indexOf(old),t);
        indexWidgets();return true;
    }
    boolean removeWidget(Widget t){
        if(!widgets.remove(t))return false;
        indexWidgets();save();
        // Releasing a system id is final. Never undo into a stale binding.
        if(t.external())prefs.edit().remove(PREV).apply();
        return true;
    }
    int folder(int i){return at(i).group;}
    int size(){return items.size();}
    int appCount(int g){
        int n=0;for(int i:groups.get(g).slots)if(!blank(i))n++;return n;
    }
    int screenFor(int i){
        if(i>=8&&i<=12)return -2;
        for(int p=0;p<desktops.size();p++)if(desktops.get(p).contains(i))return p;
        return -1;
    }
    int parent(int i){
        for(Map.Entry<Integer,Folder> f:groups.entrySet())if(f.getValue().slots.contains(i))return f.getKey();
        return -1;
    }
    int anchor(int group){
        for(int i=0;i<items.size();i++)if(folder(i)==group)return i;
        return -1;
    }
    int allocate(){
        if(!unused.isEmpty())return unused.pollFirst();
        items.add(new Item("-"));return items.size()-1;
    }
    void grow(List<Integer> positions,int count){
        for(int i=0;i<count;i++)positions.add(allocate());
    }
    private void seed(){
        items.clear();groups.clear();desktops.clear();unused.clear();
        // Preserve manual bindings, artwork choices and hidden slots from versions 1.0 / 1.1.
        for(int i=0;i<Layout.KEYS.length;i++){
            Item v=new Item(Layout.KEYS[i]);v.app=prefs.getString("app"+i,"");v.art=prefs.getString("art"+i,"");
            items.add(prefs.getBoolean("hide"+i,false)?new Item("-"):v);
        }
        for(String k:GOOGLE)items.add(new Item(k));
        for(int g=0;g<4;g++){
            int index=g==3?7:Layout.FOLDER_ICONS[g];
            int start=g==3?133:Layout.START[g],count=g==3?12:12*Layout.PAGES[g];
            Folder f=new Folder(g==3?"Google":Catalog.key(Layout.KEYS[index]).label);
            for(int j=0;j<count;j++)f.slots.add(start+j);
            groups.put(g,f);
            if(g<3)items.set(index,folderItem(g));
        }
        next=4;
        ArrayList<Integer> first=new ArrayList<>(),second=new ArrayList<>();
        grow(first,8);for(int i=0;i<8;i++)first.add(i);
        for(int i=13;i<=24;i++)second.add(i);grow(second,12);
        desktops.add(first);desktops.add(second);
        if(!at(7).app.isEmpty())items.set(first.get(4),at(7));
        items.set(7,folderItem(3));
    }
    private static Item folderItem(int id){Item v=new Item("-");v.group=id;return v;}
    private static final int[] FIRST_ROWS={8,12,4,0};
    /** A drag preview must never add a page, even on a completely full desktop. */
    int vacant(int page){
        List<Integer> ids=desktops.get(page);
        if(page==0){
            for(int offset:FIRST_ROWS)
                for(int i=0;i<4;i++){int k=ids.get(offset+i);if(blank(k))return k;}
        }else for(int i=0;i<ids.size();i++){int k=ids.get(i);if(blank(k))return k;}
        return -1;
    }
    int freeOnDesk(int preferred){
        // Keep the dock as the user arranged it.
        int n=desktops.size();
        for(int j=0;j<n;j++){
            int p=(Math.max(preferred,0)+j)%n;
            int k=vacant(p);
            if(k>=0)return k;
        }
        ArrayList<Integer> page=new ArrayList<>();grow(page,24);desktops.add(page);
        return page.get(0);
    }
    int freeInFolder(int g){
        Folder f=groups.get(g);
        for(int pos:f.slots)if(blank(pos))return pos;
        int n=f.slots.size();grow(f.slots,12);return f.slots.get(n);
    }
    int make(int destination,int source,String name){
        if(covered(destination)||covered(source)||screenFor(destination)==-1||folder(destination)>=0||source==destination||
           (source>=0&&folder(source)>=0))return -1;
        String label=name.trim();
        Folder f=new Folder(label.isEmpty()?"Новая папка":label);
        grow(f.slots,12);
        int k=0;
        if(!blank(destination))items.set(f.slots.get(k++),at(destination));
        if(source>=0&&!blank(source)){
            items.set(f.slots.get(k),at(source));items.set(source,new Item("-"));
        }
        int g=next++;groups.put(g,f);items.set(destination,folderItem(g));
        return g;
    }
    boolean exchange(int a,int b){
        if(covered(a)||covered(b)||a==b||blank(a))return false;
        if((folder(a)>=0&&screenFor(b)==-1)||(folder(b)>=0&&screenFor(a)==-1))return false;
        Collections.swap(items,a,b);return true;
    }
    int into(int src,int g){
        if(covered(src)||blank(src)||folder(src)>=0||!groups.containsKey(g)||parent(src)==g)return -1;
        int dst=freeInFolder(g);exchange(src,dst);return dst;
    }
    int out(int src,int screen){
        if(parent(src)<0||blank(src))return -1;
        int dst=freeOnDesk(screen);exchange(src,dst);return dst;
    }
    void removeFolder(int g,boolean keep,int preferred){
        int pos=anchor(g);
        if(pos<0)return;
        Folder f=groups.remove(g);
        items.set(pos,new Item("-"));
        for(int id:f.slots){
            Item child=at(id);
            if(keep&&!child.empty()){
                int dst=blank(pos)?pos:freeOnDesk(preferred);
                items.set(dst,child);
            }
            items.set(id,new Item("-"));
        }
    }
    void reclaim(){
        // Recycle cells from deleted folders/pages without renumbering surviving positions.
        BitSet used=new BitSet();
        used.set(8,13);
        for(List<Integer> page:desktops)for(int id:page)used.set(id);
        for(Folder f:groups.values())for(int id:f.slots)used.set(id);
        unused.clear();
        while(items.size()>used.length())items.remove(items.size()-1);
        for(int id=used.nextClearBit(0);id<items.size();id=used.nextClearBit(id+1))unused.add(id);
    }
    void normalize(){
        for(Folder f:groups.values()){
            while(f.pages()>1){
                int n=f.slots.size();
                boolean any=false;
                for(int j=n-12;j<n;j++)if(!blank(f.slots.get(j))){any=true;break;}
                if(any)break;
                f.slots.subList(n-12,n).clear();
            }
        }
        while(desktops.size()>2){
            boolean any=false;for(int k:desktops.get(desktops.size()-1))if(!blank(k)){any=true;break;}
            if(any)break;desktops.remove(desktops.size()-1);
        }
        reclaim();
    }
    boolean canUndo(){return prefs.contains(PREV);}
    boolean undo(){
        String old=prefs.getString(PREV,null);
        if(old==null||!restore(old))return false;
        saved=old;prefs.edit().putString(STATE,old).remove(PREV).apply();return true;
    }
    void save(){
        save(prefs.edit(),false);
    }
    /** Publish the new grid and its package baseline together. Undo affects only the grid. */
    void save(SharedPreferences.Editor editor,boolean removed){
        normalize();String value=encode();
        if(removed)editor.remove(PREV); // don't restore links to a removed package
        if(!value.equals(saved)){
            if(!removed)editor.putString(PREV,saved);
            editor.putString(STATE,value);
            saved=value;
        }
        editor.apply();
    }
    private static JSONArray ints(List<Integer> ids){JSONArray v=new JSONArray();for(int k:ids)v.put(k);return v;}
    String encode(){
        JSONArray records=new JSONArray(),pages=new JSONArray(),dirs=new JSONArray();
        for(Item item:items)records.put(item.empty()?0:item.encode());
        for(List<Integer> ids:desktops)pages.put(ints(ids));
        for(Map.Entry<Integer,Folder> f:groups.entrySet())
            dirs.put(new JSONArray().put(f.getKey()).put(f.getValue().name).put(ints(f.getValue().slots)));
        JSONArray out=new JSONArray().put(next).put(records).put(pages).put(dirs);
        if(!widgets.isEmpty()||!appPrefs.empty()){
            JSONArray list=new JSONArray();
            for(Widget t:widgets)list.put(t.encode());
            out.put(list);
        }
        if(!appPrefs.empty())out.put(appPrefs.encode());
        return out.toString();
    }
    static ArrayList<Integer> readIds(JSONArray v,Set<Integer> used,int limit)throws JSONException{
        ArrayList<Integer> ids=new ArrayList<>();
        for(int i=0;i<v.length();i++){
            int k=v.getInt(i);if(k<0||k>=limit||!used.add(k))throw new JSONException("Invalid slot");
            ids.add(k);
        }
        return ids;
    }
    private boolean restore(String value){
        if(value==null)return false;
        try{
            JSONArray a=new JSONArray(value),r=a.getJSONArray(1),p=a.getJSONArray(2),d=a.getJSONArray(3);
            int nextId=a.getInt(0);
            ArrayList<Item> all=new ArrayList<>();
            for(int i=0;i<r.length();i++)all.add(r.optJSONArray(i)==null?new Item("-"):new Item(r.getJSONArray(i)));
            if(all.size()<13||p.length()<2)return false;
            TreeMap<Integer,Folder> fs=new TreeMap<>();
            ArrayList<ArrayList<Integer>> pages=new ArrayList<>();
            HashSet<Integer> used=new HashSet<>();
            for(int i=8;i<13;i++)used.add(i);
            for(int i=0;i<p.length();i++){
                ArrayList<Integer> page=readIds(p.getJSONArray(i),used,all.size());
                if(page.size()!=(i==0?16:24))return false;
                pages.add(page);
            }
            for(int i=0;i<d.length();i++){
                JSONArray x=d.getJSONArray(i);int id=x.getInt(0);
                if(id<0||id>=nextId||fs.containsKey(id))return false;
                Folder f=new Folder(x.getString(1));f.slots.addAll(readIds(x.getJSONArray(2),used,all.size()));
                if(f.slots.size()<12||f.slots.size()%12!=0)return false;
                for(int k:f.slots)if(all.get(k).group>=0)return false;
                fs.put(id,f);
            }
            HashSet<Integer> anchors=new HashSet<>();
            for(int i=0;i<all.size();i++){
                Item t=all.get(i);
                if(!t.empty()&&!used.contains(i))return false;
                if(t.group>=0&&(!fs.containsKey(t.group)||!anchors.add(t.group)))return false;
            }
            if(anchors.size()!=fs.size())return false;
            ArrayList<Widget> restored=new ArrayList<>();
            BitSet marked=new BitSet();
            HashSet<Integer> providerIds=new HashSet<>();
            JSONArray panels=a.optJSONArray(4);
            if(panels!=null)for(int i=0;i<panels.length();i++){
                Widget t=Widget.read(panels.getJSONArray(i));
                if(!Widget.mark(t,pages,all,marked)||(t.external()&&!providerIds.add(t.id)))return false;
                restored.add(t);
            }
            appPrefs=AppPreferences.read(a.optJSONArray(5));
            widgets.clear();widgets.addAll(restored);
            occupied.clear();occupied.or(marked);
            items.clear();items.addAll(all);desktops.clear();desktops.addAll(pages);
            groups.clear();groups.putAll(fs);next=nextId;reclaim();
            return true;
        }catch(JSONException|RuntimeException ex){return false;}
    }
}
