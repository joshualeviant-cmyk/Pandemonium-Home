package ru.pandemonium.home;
import java.util.*;

final class Binding {
    final Home h;
    final Map<String,Home.App> single=new HashMap<>();
    final HashSet<String> collisions=new HashSet<>();
    final Map<String,Catalog.Entry> installed=new HashMap<>();
    static String normalized(String label){
        String lower=label.toLowerCase(Locale.ROOT).replace('ё','е');
        StringBuilder clean=new StringBuilder();
        for(int i=0;i<lower.length();i++)if(Character.isLetterOrDigit(lower.charAt(i)))clean.append(lower.charAt(i));
        return clean.toString();
    }
    Binding(Home h){this.h=h;}
    void index(){
        single.clear();collisions.clear();installed.clear();
        for(Home.App app:h.apps){
            if(h.applications.hidden(app.pkg))continue;
            String key=app.clean;
            if(single.containsKey(key))collisions.add(key);
            else single.put(key,app);
        }
        for(String k:collisions)single.remove(k);
    }
    // Exact matches use only the published package map, even before rebuilding the label index.
    Home.App target(int i,boolean allowSuggestion){
        String manual=h.board.at(i).app;
        if(!manual.isEmpty()){
            Home.App app=h.components.get(manual);
            return app!=null&&!h.applications.hidden(app.pkg)?app:null;
        }
        if(h.empty(i)||h.special(i))return null;
        Catalog.Entry e=Catalog.key(h.board.at(i).key);if(e==null)return null;
        for(String p:e.pkgs){
            Home.App app=h.packages.get(p);
            if(app!=null&&!h.applications.hidden(app.pkg))return app;
        }
        if(!allowSuggestion)return null;
        // A unique label is only a suggestion; Home asks before using an unknown package.
        Home.App candidate=single.get(normalized(e.label));
        if(candidate==null&&!e.aliases.isEmpty())for(String alias:e.aliases.split("\\|")){
            Home.App found=single.get(normalized(alias));if(found==null)continue;
            if(candidate!=null&&candidate!=found)return null;
            candidate=found;
        }
        return candidate;
    }
    boolean isSuggestion(int i,Home.App a){
        if(a==null||(!h.board.at(i).app.isEmpty()))return false;
        Catalog.Entry e=Catalog.key(h.board.at(i).key);
        for(String pack:e.pkgs)if(a.pkg.equals(pack))return false;
        return true;
    }
    void bind(){
        index();
        h.bound=new Home.App[h.board.size()];
        for(int i=0;i<h.board.size();i++){
            Home.App a=h.bound[i]=target(i,true);
            if(a!=null&&h.board.at(i).app.isEmpty()&&!isSuggestion(i,a))
                installed.put(a.pkg,Catalog.key(h.board.at(i).key));
        }
    }
    Catalog.Entry resolve(Home.App a){
        if(a==null)return null;
        // OPPO exports the dialler and contacts from a single package.
        if(a.pkg.equals("com.android.contacts")){
            String title=a.clean;
            return Catalog.key(title.contains("контакт")||title.contains("contact")?"contacts":"phone");
        }
        Catalog.Entry e=Catalog.resolve(a.pkg);
        return e!=null?e:installed.get(a.pkg);
    }
}
