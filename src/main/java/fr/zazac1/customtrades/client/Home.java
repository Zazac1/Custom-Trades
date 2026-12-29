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

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

final class Home extends Ui {
    Book book,initial;
    boolean remote,closing;
    String target="*";
    long revision;
    List<String> sites=List.of();
    Home(Screen parent){
        super(parent);home=this;
        remote=Minecraft.getInstance().level!=null;
        if(remote&&TradesClient.canEdit()){
            var state=TradesClient.state;target=state.target();revision=state.revision();
            book=state.book().copy();sites=state.sites();
        }else select("*");
        initial=book.copy();
    }
    void select(String key){
        target=key;
        try{
            var l=load();revision=l.revision;sites=List.copyOf(Trades.boundSites());book=l.worlds.getOrDefault(key,new Book()).copy();initial=book.copy();note="";
        }catch(Exception e){book=new Book();revision=-1;fail(e);}
    }
    boolean dirty(){return !JSON.toJson(book).equals(JSON.toJson(initial));}
    String label(){return target.equals("*")?t("Bibliothèque globale","Global Library"):target;}
    void layout(){
        int w=Math.min(260,width-32),cx=width/2,x=cx-w/2,gap=height<274?3:8;
        int top=height/2-(28*6+5*gap)/2-(height<274?6:0);
        center("Custom Trades",cx,top-(height<274?16:27),WHITE,w);
        btn("?",width-52,height-28,20,20,()->open(new Guide(this,-1)));
        btn("",width-28,height-28,20,20,()->open(new Extras(this,2)));icon("settings",width-26,height-26);
        String[] labels={t("Sélectionner un monde","Select a world"),t("Bibliothèque","Library"),t("Objets personnalisés","Custom items"),t("Créer un villageois","Create a villager"),t("Villageois par défaut","Default villagers"),saveText()};
        String[] items={"","bookshelf","fishing_rod","crafting_table","grass_block",""};
        Runnable[] actions={()->{if(dirty())open(new Modal(this,this::save,()->{book=initial.copy();open(new Extras(this,0));}));else open(new Extras(this,0));},
            ()->open(new Shelf(this,false)),()->open(new Extras(this,1)),this::create,()->open(new Shelf(this,true)),this::save};
        for(int i=0;i<6;i++){
            int y=top+i*(28+gap);var b=btn("",x,y,w,28,actions[i]);
            if(i==0&&remote){b.active=false;tip(b,t("Monde actuel verrouillé","Current world locked"));}
            if(i==0)icon("world_globe",x+11,y+6);else if(i==5)icon("save",x+12,y+6);else item("minecraft:"+items[i],1,x+12,y+6);
            String sub=i==0?"("+(target.equals("*")?"Global":target)+")":i==2?""+book.items.size():null;
            center(labels[i],cx,y+(sub==null?10:4),b.active?WHITE:0xff777777,w-62);
            if(sub!=null)center(sub,cx,y+15,b.active?0xffb8b8b8:0xff666666,w-62);
        }
        int y=top+5*(28+gap)+32;
        btn(t("Exporter","Export"),cx-104,y,100,20,()->{
            try{Files.createDirectories(ROOT);Files.writeString(ROOT.resolve("export-"+System.currentTimeMillis()+".json"),JSON.toJson(book),StandardOpenOption.CREATE_NEW);
                status(t("Exporté dans config/customtrades","Exported to config/customtrades"));}
            catch(Exception e){fail(e);status(note);}
        });
        tip(btn(t("Importer","Import"),cx+4,y,100,20,()->{
            try{merge(JSON.fromJson(read(ROOT.resolve("import.json"),800000),Book.class));}
            catch(Exception e){fail(e);status(note);}
        }),"config/customtrades/import.json");
    }
    void merge(Book source){
        var copy=book.copy();
        source.check(access());source.format=2;
        source.jobs.forEach((k,v)->require(copy.jobs.putIfAbsent(k,v)==null,"conflict"));
        source.items.forEach((k,v)->require(copy.items.putIfAbsent(k,v)==null,"conflict"));
        copy.check(access());book=copy;open(new Shelf(this,false));
    }
    void create(){
        for(String key:CUSTOM)if(!book.jobs.containsKey(key)){
            var j=Job.sample(key,key.startsWith("customtrades:slot_")?t("Métier ","Profession ")+(CUSTOM.indexOf(key)+1):
                Component.translatable("entity.customtrades.villager."+Identifier.parse(key).getPath()).getString());
            if(book.jobs.values().stream().anyMatch(other->other.blocks.contains(j.blocks.getFirst())))j.blocks.clear();
            open(new Editor(this,j));return;
        }
        status(CUSTOM.size()+t(" métiers réservés, retraits inclus"," slots reserved, including retired jobs"));
    }
    void save(){
        try{
            book.check(access());
            if(remote){
                require(TradesClient.canEdit()&&TradesClient.pending==null,"permission");
                var request=TradesClient.request(book,target,revision);
                TradesClient.pending=this;
                try{TradesClient.send(request);}catch(RuntimeException e){TradesClient.pending=null;throw e;}
                status(t("Validation serveur…","Waiting for server…"));
            }else{
                var l=Library.save(revision,target,book,null);revision=l.revision;initial=book.copy();
                finish();
            }
        }catch(Exception e){closing=false;fail(e);status(note);}
    }
    void finish(){if(closing)open(parent);else open(new Extras(this,3));closing=false;}
    void ack(Wire.State state){
        if(!"saved".equals(state.status())){closing=false;if("capacity".equals(state.status())){fail(new IllegalArgumentException("capacity"));status(note);return;}status(t("Refus serveur, brouillon conservé","Server refused, draft retained")+" · "+state.status());return;}
        revision=state.revision();sites=state.sites();book=state.book().copy();initial=book.copy();finish();
    }
    void status(String msg){note="";var s=new Extras(this,3);s.message=msg;open(s);}
    public void onClose(){
        if(TradesClient.pending!=null)return;
        if(dirty())open(new Modal(this,()->{closing=true;save();},()->open(parent)));else super.onClose();
    }
}
final class Modal extends Ui {
    final Runnable save,discard;
    Modal(Screen p,Runnable save,Runnable discard){super(p);this.save=save;this.discard=discard;}
    void layout(){
        int y=height/2+16;
        btn(saveText(),width/2-132,y,84,20,save);btn(t("Ignorer","Discard"),width/2-42,y,84,20,discard);
        btn(t("Annuler","Cancel"),width/2+48,y,84,20,this::onClose);
        int x=width/2-145,top=height/2-46;
        back.add(g->{g.extractWithoutMouse(()->parent.extractRenderState(g));g.nextStratum();g.fill(0,0,width,height,0x66000000);});
        panel(x,top,290,92,0xf8181b1e,0xff6e7678);
        back.add(g->g.horizontalLine(x+8,x+281,top+52,0xff3e4749));
        center(t("Modifications non sauvegardées","Unsaved changes"),width/2,top+12,WHITE,274);
        center(t("Voulez-vous conserver vos modifications ?","Keep your changes?"),width/2,top+28,0xffe0e6e3,274);
        center(t("Annuler permet de reprendre l’édition.","Cancel to resume editing."),width/2,top+40,0xffb8c7c1,274);
    }
}
final class Extras extends Ui {
    int mode,page;String message="";
    Extras(Home p,int mode){super(p);this.mode=mode;}
    void layout(){
        int cx=width/2,w=Math.min(width-20,330),x=cx-w/2;
        center(new String[]{t("Sélectionner un monde","Select a world"),t("Objets personnalisés","Custom items"),t("Réglages","Settings"),title()}[mode],cx,12,GOLD,width-20);
        if(mode==0||mode==1){
            var list=new ArrayList<String>();
            if(mode==0){
                list.add("*");
                Path saves=minecraft.gameDirectory.toPath().resolve("saves");
                if(Files.isDirectory(saves))try(var paths=Files.list(saves)){
                    paths.filter(p->Files.isRegularFile(p.resolve("level.dat"))).map(p->p.getFileName().toString()).sorted().forEach(list::add);
                }catch(Exception e){fail(e);}
            }else{
                list.add("+");list.addAll(home.book.items.keySet());
            }
            int count=(height-82)/22;
            for(int i=0;i<count&&page*count+i<list.size();i++){
                String key=list.get(page*count+i);
                var b=btn(key.equals("*")?t("Bibliothèque globale","Global Library"):key.equals("+")?t("Ajouter l’objet en main","Capture held item"):key,x,34+i*22,w,20,()->{
                    if(mode==0){home.select(key);open(home);return;}
                    try{
                        if(key.equals("+")){
                            int n=1;while(home.book.items.containsKey("@item_"+n))n++;
                            home.book.capture("@item_"+n,minecraft.player.getMainHandItem(),access());
                        }else{
                            var copy=home.book.copy();copy.items.remove(key);copy.check(access());home.book=copy;
                        }
                        update();
                    }catch(Exception e){fail(e);}
                });
                if(mode==1){
                    if(key.equals("+"))b.active=minecraft.player!=null;
                    else{item(key,1,x+4,36+i*22);tip(b,t("Retirer si inutilisé","Remove if unused"));}
                }
            }
            btn("<",x,height-27,24,20,()->{page--;update();}).active=page>0;
            btn(">",x+w-24,height-27,24,20,()->{page++;update();}).active=(page+1)*count<list.size();
        }else if(mode==2){
            btn(t("Échelle automatique","Auto scale")+" · "+(TradesClient.auto?"ON":"OFF"),x,48,w,20,()->{
                try{
                    Files.createDirectories(ROOT);Path p=ROOT.resolve("manual");
                    if(TradesClient.auto)Files.writeString(p,"1");else Files.deleteIfExists(p);
                    TradesClient.auto=!TradesClient.auto;update();
                }catch(Exception e){fail(e);}
            });
            btn("Discord",x,72,w,20,()->ConfirmLinkScreen.confirmLinkNow(this,java.net.URI.create("https://discord.gg/fw6J3wuNUC"),false));
            if(!home.target.equals("*"))btn(t("Importer la bibliothèque globale","Import global library"),x,96,w,20,()->{
                try{home.merge(load().worlds.getOrDefault("*",new Book()));}catch(Exception e){fail(e);}
            });
        }else{
            boolean active=home.remote&&!home.dirty()&&message.isEmpty();
            center(message.isEmpty()?saveText()+" · r"+home.revision:message,cx,48,message.isEmpty()?GREEN:WARN,width-12);
            String state=home.dirty()?t("Brouillon","Draft"):active?t("Actif","Active"):t("Sauvegardé","Saved");
            center(t("Apparence","Appearance")+" · "+state,cx,78,WHITE,w);
            center(t("Nouvelles offres","New offers")+" · "+state,cx,96,WHITE,w);
            boolean needs=home.book.jobs.values().stream().flatMap(j->j.blocks.stream()).anyMatch(b->!home.sites.contains(b));
            center(t("Blocs","Workstations")+" · "+(needs&&!home.target.equals("*")?t("Redémarrage requis","Restart required"):state),cx,114,needs?WARN:GREEN,w);
            center(t("Métiers réservés","Reserved professions")+" · "+home.book.jobs.keySet().stream().filter(CUSTOM::contains).count()+" / "+CUSTOM.size(),cx,130,MUTED,w);
            if(needs&&!home.target.equals("*"))center(t("Relancez le jeu solo ou le serveur.","Restart the solo game or server."),cx,163,WARN,w);
            center(t("Les offres existantes sont conservées.","Existing offers are preserved."),cx,146,MUTED,w);
        }
        btn(backText(),cx-70,height-27,140,20,this::onClose).active=TradesClient.pending==null;
    }
    public void onClose(){
        if(TradesClient.pending==null)super.onClose();
    }
}
