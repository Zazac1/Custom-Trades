package fr.zazac1.customtrades.client;

import fr.zazac1.customtrades.*;
import static fr.zazac1.customtrades.Library.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.*;
import java.util.*;
import java.util.function.*;
import java.nio.file.*;

final class Shelf extends Ui {
    final boolean vanilla;
    int offset,filter,tier=1,visible;
    String selected="",query="";
    List<Job> rows=List.of();
    static final String[] STATIONS="blast_furnace smoker cartography_table brewing_stand composter barrel fletching_table cauldron lectern stonecutter loom smithing_table grindstone".split(" ");
    Shelf(Home home,boolean vanilla){super(home);this.vanilla=vanilla;}
    void layout(){
        badge();
        if(vanilla)catalog();else library();
        int y=height-26;
        btn("",width/2-100,y,200,22,home::save);
        int tw=font.width(saveText());icon("save",width/2-(tw+20)/2,y+3);
        center(saveText(),width/2+10,y+7,WHITE,166);
    }
    void move(int n){offset=Math.clamp(n,0,Math.max(0,rows.size()-visible));update();}
    public boolean mouseScrolled(double x,double y,double dx,double dy){move(offset-(int)Math.signum(dy));return true;}
    String station(Job j){return !j.blocks.isEmpty()?j.blocks.getFirst():VANILLA.contains(j.id)?"minecraft:"+STATIONS[VANILLA.indexOf(j.id)]:"minecraft:emerald";}
    void library(){
        int top=width<540?52:28,end=height-66,right=width-36;
        int ty=width<540?30:4;
        btn(new String[]{t("Tous les métiers","All professions"),"Vanilla","Custom"}[filter],right-114,ty,114,20,()->{filter=(filter+1)%3;move(0);});
        panel(8,top,right-8,end-top,0x88101010,0xff505050);
        panel(right+4,top,24,end-top,0x88101010,0xff505050);
        back.add(g->g.fill(9,top+1,right-1,top+15,0xdd252b2a));
        boolean compact=right-8<370;
        int start=compact?62:151,state=right-(compact?90:120);
        int[] cols=compact?new int[]{56,state,right-26}:new int[]{53,104,146,state,right-26};
        back.add(g->{for(int c:cols)g.fill(c,top+2,c+1,end-2,0xff39433f);g.fill(9,top+15,right-1,top+16,0xff505050);});
        text(t("Métier","Job"),12,top+4,0xffbdcec8,40);
        if(!compact){text(t("Statut","Status"),57,top+4,0xffbdcec8,44);text(t("Bloc","Block"),109,top+4,0xffbdcec8,35);}
        text(t("Profession · échanges","Profession · trades"),start,top+4,0xffbdcec8,state-start-3);
        center(t("État","State"),(state+right-26)/2,top+4,0xffbdcec8,55);
        rows=home.book.jobs.values().stream().filter(j->filter==0||VANILLA.contains(j.id)==(filter==1)).toList();
        visible=Math.max(1,(end-top-16)/22);
        offset=Math.min(offset,Math.max(0,rows.size()-visible));
        for(int i=0;i<visible&&offset+i<rows.size();i++){
            var j=rows.get(offset+i);int y=top+16+i*22;
            var hit=new Hit(9,y,state-9,22,()->open(new Editor(this,j.copy())));hits.add(hit);
            back.add(g->g.fill(9,y,right-1,y+22,hit.over(g.mouseX(),g.mouseY())?0x50ffffff:0x47183924));
            Skins.thumbnail(j);portrait(j,"minecraft:plains",1,15,y+1,28,20);
            if(!compact){center("✔",78,y+7,GREEN,40);item(station(j),1,117,y+3);}
            text(j.name+" · "+j.rows.size(),start,y+7,WHITE,state-start-3);
            boolean changed=!JSON.toJson(j).equals(JSON.toJson(home.initial.jobs.get(j.id)));
            btn("§b"+(j.retired?t("Retiré","Retired"):changed?t("Brouillon","Draft"):home.remote?home.revision!=TradesClient.state.revision()?t("Obsolète","Stale"):!home.sites.containsAll(j.blocks)?t("Redémarrer","Restart"):t("Actif","Active"):t("Bibliothèque","Library")),state+4,y+2,right-state-33,18,hit.fn());
            boolean reserved=CUSTOM.contains(j.id)&&!home.target.equals("*")&&home.initial.jobs.containsKey(j.id);
            tip(btn(j.retired?"§a+":"§c✕",right-22,y+2,18,18,()->{
                if(reserved)j.retired=!j.retired;else home.book.jobs.remove(j.id);
                update();
            }),reserved?(j.retired?t("Réactiver ce métier","Reactivate profession"):
                t("Retirer des nouveaux métiers. ID et postes réservés aux anciens villageois.","Stop new assignments. Keep ID and blocks for existing villagers.")):
                t("Retirer de la bibliothèque","Remove from library"));
        }
        btn("+",right+6,top+3,20,20,home::create);
        for(int i=0;i<Math.min(5,(end-top-25)/20);i++){
            int n=i+1;int y=top+24+i*20;
            var b=btn("",right+6,y,20,20,()->{var screen=new Shelf(home,true);screen.selected=VANILLA.get(n-1);open(screen);});
            item("minecraft:"+STATIONS[i],1,right+8,y+2);tip(b,name(VANILLA.get(i)));
        }
        btn(t("+ Ajouter un villageois","+ Add a villager"),width/2-100,height-48,200,18,home::create);
    }
    void catalog(){
        int left=width/2-16,right=width/2-4,end=height-40;
        visible=Math.max(1,(end-78)/20);
        rows=VANILLA.stream().map(k->home.book.jobs.getOrDefault(k,new Job(k,name(k))))
            .filter(j->filter==0||home.book.jobs.containsKey(j.id)==(filter==1))
            .filter(j->(j.id+" "+j.name).toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT))).toList();
        text(rows.size()+" "+t("métiers","professions"),8,35,GOLD,95);
        int w=(width-116)/3;
        btn(level(tier),105,32,w,18,()->{tier=tier%5+1;update();});
        btn(new String[]{t("Tous","All"),t("Modifiés","Edited"),"Vanilla"}[filter],109+w,32,w,18,()->{filter=(filter+1)%3;move(0);});
        btn(t("Réinitialiser","Reset"),113+2*w,32,w,18,()->{filter=0;query="";tier=1;move(0);});
        var search=field(query,8,52,left-26,s->{query=s;offset=0;minecraft.execute(()->{if(minecraft.gui.screen()==this)update();});});
        if(!query.isEmpty()){setFocused(search);search.setFocused(true);}
        btn("§c✕",left-17,52,16,16,()->{query="";move(0);});
        panel(6,74,left-5,end-74,0x77314936,0xff505050);
        panel(right,54,width-right-8,end-54,0x99141a20,0xff45526b);
        for(int i=0;i<visible&&offset+i<rows.size();i++){
            int y=78+i*20;Job j=rows.get(offset+i);
            item(station(j),1,10,y+1);boolean changed=home.book.jobs.containsKey(j.id);
            int sw=width<480?20:61;
            btn(j.name,29,y,left-49-sw,18,()->{selected=j.id;update();});
            btn(changed?"§e●":"§a✔",left-18-sw,y,sw,18,()->open(new Editor(this,j.copy())));
        }
        scroll(left-11,75,end-75,rows.size(),visible,offset,this::move);
        int cx=(right+width-8)/2,pw=width-right-16;
        if(selected.isBlank()){center(t("Sélectionnez un métier","Select a profession"),cx,68,MUTED,pw);return;}
        Job j=home.book.jobs.getOrDefault(selected,new Job(selected,name(selected)));
        Skins.show(j);
        center(j.name+" · "+level(tier),cx,61,GOLD,pw);
        int ph=Math.max(54,(end-106)*2/3);
        portrait(j,"minecraft:plains",tier,right+5,73,pw,ph);
        int y=75+ph;
        var list=Catalog.sources(j.id,tier);
        if(list.isEmpty())center(t("Offres en jeu","Offers in world"),cx,y,BLUE,pw);
        for(int n=0;n<list.size()&&y+10<end-26;n++,y+=11)center(list.get(n),cx,y,MUTED,pw);
        btn(t("Modifier","Edit"),cx-pw/2,end-23,pw,19,()->{var ed=new Editor(this,j.copy());ed.tier=tier;ed.tab=2;open(ed);});
    }
}
