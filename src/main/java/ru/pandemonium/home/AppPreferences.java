package ru.pandemonium.home;

import org.json.*;
import java.util.*;

/** Stored in the same snapshot as the grid, so undo, restart and restore agree. */
final class AppPreferences {
    // One package can expose independent activities (e.g. Phone and Contacts).
    final TreeMap<String,String> names=new TreeMap<>();
    final TreeMap<String,Hidden> hidden=new TreeMap<>();
    boolean empty(){return names.isEmpty()&&hidden.isEmpty();}

    static final class Hidden {
        final String label;
        final ArrayList<Place> copies=new ArrayList<>();
        Hidden(String title){label=title;}
    }
    /** Use logical positions, since Board can recycle unused cell IDs after a save. */
    static final class Place {
        final int folder,page,offset;
        final Board.Item item;
        Place(Board board,int id){
            folder=board.parent(id);page=board.screenFor(id);
            if(folder>=0)offset=board.groups.get(folder).slots.indexOf(id);
            else if(page>=0)offset=board.desktops.get(page).indexOf(id);
            else offset=id; // dock
            item=board.at(id);
        }
        Place(JSONArray a)throws JSONException {
            folder=a.getInt(0);page=a.getInt(1);offset=a.getInt(2);item=new Board.Item(a.getJSONArray(3));
            if(item.group>=0||item.empty()||item.home()||offset<0)throw new JSONException("Invalid saved shortcut");
        }
        JSONArray encode(){return new JSONArray().put(folder).put(page).put(offset).put(item.encode());}
        int preferred(Board b){
            if(folder>=0){
                Board.Folder f=b.groups.get(folder);
                return f!=null&&offset<f.slots.size()?f.slots.get(offset):-1;
            }
            if(page==-2)return offset>=8&&offset<=12?offset:-1;
            if(page<0||page>=b.desktops.size())return -1;
            ArrayList<Integer> ids=b.desktops.get(page);
            return offset<ids.size()?ids.get(offset):-1;
        }
    }
    void hide(Board board,String pkg,String label,List<Integer> ids){
        if(hidden.containsKey(pkg))return;
        Hidden entry=new Hidden(label);
        for(int id:ids){
            entry.copies.add(new Place(board,id));
            board.items.set(id,new Board.Item("-"));
        }
        hidden.put(pkg,entry);
    }
    void reveal(Board board,String pkg,int screen){
        Hidden entry=hidden.remove(pkg);
        if(entry==null)return;
        // First reserve every free original position. A displaced shortcut may
        // otherwise consume another one's original slot.
        ArrayList<Place> displaced=new ArrayList<>();
        for(Place place:entry.copies){
            int id=place.preferred(board);
            if(id<0||!board.blank(id))displaced.add(place);
            else board.items.set(id,place.item);
        }
        for(Place place:displaced){
            int id=board.groups.containsKey(place.folder)?board.freeInFolder(place.folder):
                board.freeOnDesk(place.page>=0&&place.page<board.desktops.size()?place.page:screen);
            board.items.set(id,place.item);
        }
    }
    JSONArray encode(){
        JSONArray labels=new JSONArray(),entries=new JSONArray();
        for(Map.Entry<String,String> e:names.entrySet())
            labels.put(new JSONArray().put(e.getKey()).put(e.getValue()));
        for(Map.Entry<String,Hidden> e:hidden.entrySet()){
            JSONArray list=new JSONArray();
            for(Place p:e.getValue().copies)list.put(p.encode());
            entries.put(new JSONArray().put(e.getKey()).put(e.getValue().label).put(list));
        }
        return new JSONArray().put(labels).put(entries);
    }
    static AppPreferences read(JSONArray extras)throws JSONException {
        AppPreferences prefs=new AppPreferences();
        if(extras==null)return prefs; // layouts before 1.7
        JSONArray labels=extras.getJSONArray(0),entries=extras.getJSONArray(1);
        for(int i=0;i<labels.length();i++){
            JSONArray row=labels.getJSONArray(i);
            prefs.names.put(row.getString(0),row.getString(1));
        }
        for(int i=0;i<entries.length();i++){
            JSONArray row=entries.getJSONArray(i),places=row.getJSONArray(2);
            Hidden app=new Hidden(row.getString(1));
            for(int j=0;j<places.length();j++)app.copies.add(new Place(places.getJSONArray(j)));
            prefs.hidden.put(row.getString(0),app);
        }
        return prefs;
    }
}
