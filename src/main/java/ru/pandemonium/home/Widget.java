package ru.pandemonium.home;

import org.json.*;
import java.util.*;

/** A rectangle in the 4-column desktop grid. Slots and pages are zero-based. */
final class Widget {
    static final String SYSTEM="system",POWER="power",MONTH="month",NOTE="note",SEARCH="search";
    final int page,pos,w,h,id;
    final String type,label,component,note;
    Widget(String type,String label,String component,int id,String note,int page,int pos,int w,int h){
        this.type=type;this.label=label;this.component=component;this.id=id;this.note=note;
        this.page=page;this.pos=pos;this.w=w;this.h=h;
    }
    static Widget builtIn(String type,String label,int w,int h){
        return new Widget(type,label,"",0,"",0,0,w,h);
    }
    boolean external(){return SYSTEM.equals(type);}
    Widget at(int page,int pos,int w,int h){
        return new Widget(type,label,component,id,note,page,pos,w,h);
    }
    Widget text(String note){return new Widget(type,label,component,id,note,page,pos,w,h);}
    Widget bound(int key){return new Widget(type,label,component,key,note,page,pos,w,h);}
    static int rows(int page){return page==0?4:6;}
    boolean fits(){
        return page>=0&&pos>=0&&pos<24&&w>0&&w<=4&&h>0&&h<=6&&pos%4+w<=4&&pos/4+h<=rows(page);
    }
    boolean covers(int p,int cell){
        return page==p&&cell%4>=pos%4&&cell%4<pos%4+w&&cell/4>=pos/4&&cell/4<pos/4+h;
    }
    boolean valid(){
        if(!fits())return false;
        if(external())return id>0&&!component.isEmpty();
        return id==0&&(POWER.equals(type)||MONTH.equals(type)||NOTE.equals(type)||SEARCH.equals(type));
    }
    JSONArray encode(){
        return new JSONArray().put(type).put(label).put(component).put(id).put(note)
                .put(page).put(pos).put(w).put(h);
    }
    static Widget read(JSONArray a)throws JSONException{
        return new Widget(a.getString(0),a.getString(1),a.getString(2),a.getInt(3),a.getString(4),
            a.getInt(5),a.getInt(6),a.getInt(7),a.getInt(8));
    }
    static boolean mark(Widget t,List<? extends List<Integer>> pages,List<Board.Item> items,BitSet used){
        if(!t.valid()||t.page>=pages.size())return false;
        List<Integer> ids=pages.get(t.page);
        for(int y=0;y<t.h;y++)for(int x=0;x<t.w;x++){
            int id=ids.get(t.pos+4*y+x);
            if(!items.get(id).empty()||used.get(id))return false;
            used.set(id);
        }
        return true;
    }
}
