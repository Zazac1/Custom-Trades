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

// Search geometry and pagination adapted from Custom Recipe StationItems (MIT).
final class Picker extends Ui {
    final boolean blocks;
    final Consumer<String> after;
    int page;
    String query="";
    final Map<String,String> labels=new LinkedHashMap<>();
    final List<String> matches=new ArrayList<>();
    final List<Button> buttons=new ArrayList<>();
    Picker(Ui parent,boolean blocks,Consumer<String> after){super(parent);this.blocks=blocks;this.after=after;}
    void search(String s){
        query=s;page=0;matches.clear();String term=s.strip().toLowerCase(Locale.ROOT);
        labels.forEach((id,label)->{if(label.toLowerCase(Locale.ROOT).contains(term))matches.add(id);});refresh();
    }
    void refresh(){
        for(int i=0;i<buttons.size();i++){
            int n=page*buttons.size()+i;var b=buttons.get(i);
            b.active=n<matches.size();
            String label=b.active?labels.get(matches.get(n)):"";
            b.setMessage(Component.literal(fit(label,b.getWidth()-8)));
            b.setTooltip(font.width(label)>b.getWidth()-8?Tooltip.create(Component.literal(label)):null);
        }
    }
    void layout(){
        int w=Math.min(380,width-18),x=(width-w)/2;
        if(labels.isEmpty()){
            if(!blocks)for(String ref:home.book.items.keySet())labels.put(ref,"★ "+stack(ref,1).getHoverName().getString()+"  "+ref);
            BuiltInRegistries.ITEM.keySet().stream().map(Object::toString).sorted().filter(k->!k.equals("minecraft:air")&&(!blocks||allowed(k)))
                .forEach(id->labels.put(id,Component.translatable(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)).getDescriptionId()).getString()+"  "+id));
        }
        center(blocks?t("Bloc de métier","Workstation"):t("Sélectionner un objet","Select an item"),width/2,8,GOLD,w);
        EditBox field=field(query,x+3,26,w-6,this::search);setFocused(field);field.setFocused(true);
        buttons.clear();int count=Math.max(1,(height-82)/22);
        for(int i=0;i<count;i++){
            int row=i,y=48+i*22;
            buttons.add(btn("",x+24,y,w-24,20,()->{int n=page*count+row;if(n<matches.size()){after.accept(matches.get(n));onClose();}}));
            front.add(g->{int n=page*count+row;if(n<matches.size())g.item(stack(matches.get(n),1),x+3,y+2);});
        }
        int last=page;search(query);page=Math.min(last,Math.max(0,(matches.size()-1)/count));refresh();
        btn("<",x,height-27,24,20,()->{if(page>0){page--;refresh();}});
        front.add(g->g.text(font,(page+1)+" / "+Math.max(1,(matches.size()+count-1)/count),x+30,height-21,BLUE));
        btn(backText(),width/2-56,height-27,112,20,this::onClose);
        btn(">",x+w-24,height-27,24,20,()->{if((page+1)*count<matches.size()){page++;refresh();}});
    }
}
final class Guide extends Ui {
    int step;
    static Path file=ROOT.resolve("guide-v2");
    static void mark(int step){try{Files.createDirectories(ROOT);Files.writeString(file,""+step);}catch(Exception e){Trades.LOG.warn("Guide state unavailable");}}
    static int last(){try{return Integer.parseInt(Files.readString(file));}catch(Exception e){return -1;}}
    static boolean invite(){return last()<0;}
    static int resume(){int n=last();return n>0&&n<7?n:0;}
    Guide(Screen p,int n){super(p);step=n;}
    void layout(){
        int cx=width/2,cy=height/2;
        if(step<0){
            int w=Math.min(290,width-32),x=cx-w/2;
            center("Custom Trades",cx,cy-50,GOLD,w);
            center(t("Découvrir l’éditeur de villageois ?","Explore the villager editor?"),cx,cy-26,WHITE,w);
            btn(resume()>0?t("Reprendre","Resume"):t("Commencer","Start"),x,cy,w,20,()->{step=resume();update();});
            btn(t("Plus tard","Later"),x,cy+24,w/2-2,20,()->{mark(-1);onClose();});
            btn(t("Passer","Skip"),cx+2,cy+24,w/2-2,20,()->{mark(7);onClose();});
            return;
        }
        mark(step);
        boolean compact=width<610||height<310;
        int w=Math.min(344,width-20),x=cx-w/2,y=compact?height-98:cy+25;
        int top=Math.max(24,y-99);
        String[] labels={t("Sélectionner un monde","Select a world"),t("Profession","Profession"),t("Apparence","Appearance"),t("Échanges","Trades"),t("Vérifier","Review"),saveText(),t("Bloc de métier","Workstation")};
        String[][] info={
            {t("Choisissez le monde à modifier.","Choose the world you want to edit."),t("Global est un modèle. En jeu, la cible est fixe.","Global is a template. In game the target is fixed.")},
            {t("Créez un métier ou éditez un métier vanilla.","Create a job or edit a vanilla profession."),t("1 à 4 blocs. Ajouter garde le poste initial.","1–4 blocks. Add keeps the original workstation.")},
            {t("Choisissez une base et peignez le calque.","Select a base and paint your overlay."),t("Clic droit pour prélever. Ctrl + Z pour annuler.","Right-click to sample. Ctrl + Z to undo.")},
            {t("Réglez les 5 niveaux de novice à maître.","Edit all 5 levels from novice to master."),t("Cliquez sur les objets. Le coût B est facultatif.","Click the items. Cost B is optional.")},
            {t("Vérifiez les niveaux, le nom et les postes.","Review levels, name and workstations."),t("Ajouter / modifier met à jour le brouillon.","Add / update changes your draft.")},
            {t("Sauvegardez depuis la bibliothèque.","Save from the library."),t("Les offres déjà tirées sont conservées.","Existing offers are preserved.")},
            {t("Nouveau bloc ? Relancez le jeu ou le serveur.","New block? Restart the game or server."),t("Posez-le près d’un adulte sans métier le jour.","Place it near an unemployed adult during the day.")}
        };
        var job=Job.sample(CUSTOM.getFirst(),"Demo");Skins.show(job);
        panel(cx-120,top,240,88,0xb0141a24,0xff5b5a45);
        portrait(job,"minecraft:plains",1,cx-115,top+2,74,84);
        int bx=cx-35,by=top+32;
        btn(labels[step],bx,by,148,20,this::next);
        item("minecraft:amethyst_block",1,bx+4,by-22);item("minecraft:emerald",1,bx+4,by+26);item("minecraft:amethyst_shard",1,bx+50,by+26);
        text("→",bx+28,by+30,WHITE,20);
        front.add(g->{
            g.nextStratum();int shade=0xc0101216;
            g.fill(0,0,width,by-2,shade);g.fill(0,by+22,width,height,shade);
            g.fill(0,by-2,bx-2,by+22,shade);g.fill(bx+150,by-2,width,by+22,shade);
            g.outline(bx-2,by-2,152,24,GOLD);
            g.fill(x,y,x+w,y+67,0xff181b1e);g.outline(x,y,w,67,0xff6e7678);
            g.centeredText(font,(step+1)+" / 7 · "+labels[step],cx,y+7,GOLD);
            g.centeredText(font,fit(info[step][0],w-12),cx,y+21,WHITE);
            g.centeredText(font,fit(info[step][1],w-12),cx,y+33,WHITE);
            g.centeredText(font,t("Cliquez sur le bouton doré","Click the gold button"),cx,y+50,BLUE);
        });
    }
    void next(){if(++step==7){mark(7);onClose();}else update();}
}
