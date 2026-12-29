package fr.zazac1.customtrades.client;

import fr.zazac1.customtrades.*;
import static org.lwjgl.sdl.SDLScancode.*;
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

final class Editor extends Ui {
    final Job job;
    final String original;
    int tab,tier=1,variant,offset;
    final List<String> types=BuiltInRegistries.VILLAGER_TYPE.keySet().stream().map(Object::toString).sorted().toList();
    Editor(Screen p,Job j){super(p);job=j;original=JSON.toJson(j);variant=Math.max(0,types.indexOf("minecraft:plains"));}
    void layout(){
        Skins.show(job);int w=Math.min(width-16,520),x=(width-w)/2;
        center(t("Villageois","Villager")+" · "+title(),width/2,9,GOLD,w-54);
        btn("?",x+w-20,4,20,20,()->open(new Guide(this,tab==0?1:tab==1?2:3)));
        for(int i=0;i<3;i++){
            int n=i;String label=new String[]{t("Profession","Profession"),t("Apparence","Appearance"),t("Échanges","Trades")}[i];
            btn((tab==i?"§e":"")+label,x+i*(w+3)/3,29,(w-6)/3,20,()->{tab=n;offset=0;update();});
        }
        int y=55,body=height-101,pw=Math.min(164,w/3),r=x+pw+6,rw=w-pw-6;
        panel(x,y,pw,body,0xb0141a24,0xff5b5a45);
        portrait(job,types.get(variant),tier,x+2,y+3,pw-4,body-25);
        String biome=types.get(variant).split(":")[1];
        tip(btn(switch(biome){
            case "plains"->t("Plaines","Plains");case "taiga"->t("Taïga","Taiga");
            case "desert"->t("Désert","Desert");case "snow"->t("Neige","Snow");
            case "swamp"->t("Marais","Swamp");case "savanna"->t("Savane","Savanna");
            case "jungle"->"Jungle";default->biome;
        },x+4,y+body-22,pw-8,18,()->{variant=(variant+1)%types.size();update();}),t("Aperçu du biome seulement","Biome preview only"));
        if(tab==0){
            boolean vanilla=VANILLA.contains(job.id);
            text(job.id+(vanilla?"":"  ·  "+(CUSTOM.indexOf(job.id)+1)+" / "+CUSTOM.size()),r,y+2,BLUE,rw);
            if(vanilla)text(name(job.id),r,y+19,WHITE,rw);
            else {var name=field(job.name,r,y+17,rw,s->job.name=s);name.setMaxLength(32);}
            if(vanilla){
                var mode=btn((job.replacePost?t("Remplacer","Replace"):t("Ajouter","Add"))+" · "+job.blocks.size()+" / 4",r,y+35,rw,17,()->{job.replacePost=!job.replacePost;update();});
                tip(mode,t("Ajouter conserve le poste vanilla. Remplacer le désactive dès que tous les nouveaux blocs sont chargés.","Add keeps the original workstation. Replace disables it once all new blocks are loaded."));
            }else text((job.retired?t("Retiré","Retired"):t("Blocs de métier","Workstations"))+" · "+job.blocks.size()+" / 4",r,y+40,GOLD,rw);
            for(int i=0;i<job.blocks.size();i++){
                String key=job.blocks.get(i);int index=i,by=y+53+i*20;
                item(key,1,r,by+1);
                btn(key,r+20,by,rw-42,18,()->open(new Picker(this,true,k->job.blocks.set(index,k))));
                btn("§c✕",r+rw-19,by,19,18,()->{job.blocks.remove(index);if(job.blocks.isEmpty())job.replacePost=false;update();});
            }
            if(job.blocks.size()<4)btn(t("+ Ajouter un bloc","+ Add block"),r,y+53+20*job.blocks.size(),rw,18,()->open(new Picker(this,true,job.blocks::add)));
        }else if(tab==1){
            center(t("Texture de profession","Profession texture"),r+rw/2,y+5,GOLD,rw);
            btn(t("Base","Base")+" · "+(job.base.isEmpty()?t("Transparente","Transparent"):name(job.base)),r,y+23,rw,20,()->{
                int n=VANILLA.indexOf(job.base)+1;job.base=n==VANILLA.size()?"":VANILLA.get(n);update();});
            btn(t("Modifier les pixels","Edit pixels")+" · 64 × 64",r,y+47,rw,20,()->open(new Paint(this)));
            btn(t("Importer un PNG…","Import PNG…"),r,y+71,rw,20,()->open(new OverlayFiles(this)));
            btn(t("Exporter le calque","Export overlay"),r,y+95,rw,20,()->{
                try{note="config/customtrades/"+Skins.exportOverlay(job).getFileName();}catch(Exception e){fail(e);}
            });
        }else{
            int step=(rw+2)/5;
            for(int n=1;n<=5;n++){
                int k=n;
                var b=btn((tier==n?"§e":"")+(step<66?""+n:level(n)),r+(n-1)*step,y,step-2,18,()->{tier=k;offset=0;update();});tip(b,level(k));
            }
            var options=new ArrayList<Row>();
            for(Row a:job.rows)if(a.level==tier)options.add(a);
            for(String src:Catalog.sources(job.id,tier))if(options.stream().noneMatch(a->a.source.equals(src))){
                options.add(Catalog.fixed(src,tier));
            }
            int count=(body-66)/22;offset=Math.clamp(offset,0,Math.max(0,options.size()-count));
            text(level(tier)+" · "+options.size(),r,y+24,BLUE,rw-55);
            btn("<",r+rw-47,y+21,22,16,()->{offset--;update();}).active=offset>0;
            btn(">",r+rw-23,y+21,22,16,()->{offset++;update();}).active=offset+count<options.size();
            for(int i=0;i<count&&i+offset<options.size();i++){
                var a=options.get(i+offset);int by=y+40+i*22;
                boolean nativeRow=!a.source.isEmpty()&&!job.rows.contains(a);
                boolean described=nativeRow&&Catalog.simple(a.source);
                var b=btn(nativeRow&&!described?a.source.substring(a.source.lastIndexOf('/')+1):"",r,by,rw,20,()->open(new Offer(this,a)));
                if(!a.source.isEmpty())tip(b,a.source+" · "+t("tirage vanilla","vanilla pool"));
                if(!nativeRow||described){
                    item(a.a,a.na,r+8,by+2);item(a.b,a.nb,r+32,by+2);text("→",r+57,by+6,WHITE,15);item(a.out,a.nout,r+75,by+2);
                    text(a.enabled?a.uses+" ×  "+a.xp+" XP":t("Désactivé","Disabled"),r+104,by+6,a.enabled?GREEN:WARN,rw-109);
                }
            }
            btn(t("+ Ajouter un échange","+ Add trade"),r,y+body-21,rw,20,()->{var row=new Row();row.level=tier;open(new Offer(this,row));});
        }
        footer(this::review,t("Vérifier","Review"));
    }
    void review(){
        try{
            if(VANILLA.contains(job.id))job.name=name(job.id);
            var b=home.book.copy();b.jobs.put(job.id,job);b.check(access());
            open(new Review(this));
        }catch(Exception e){fail(e);}
    }
    public void onClose(){
        if(!original.equals(JSON.toJson(job)))open(new Modal(this,this::review,()->open(parent)));else super.onClose();
    }
}
final class Review extends Ui {
    final Editor ed;
    Review(Editor e){super(e);ed=e;}
    void layout(){
        Job j=ed.job;Skins.show(j);
        int w=Math.min(width-20,420),x=(width-w)/2,y=height/2-79;
        center(t("Vérifier","Review")+" · "+title(),width/2,12,GOLD,width-24);
        panel(x,y,w,150,0xb0141a24,0xff5b5a45);
        portrait(j,ed.types.get(ed.variant),ed.tier,x+2,y+6,w/3,136);
        int a=x+w/3+6,b=w*2/3-14;
        text(j.name,a,y+10,GOLD,b);text(j.id,a,y+24,MUTED,b);
        for(int i=0;i<j.blocks.size();i++)item(j.blocks.get(i),1,a+i*20,y+38);
        for(int i=1;i<=5;i++){
            int n=i;long count=j.rows.stream().filter(r->r.level==n&&r.enabled).count();
            text(level(i)+" · "+count+(VANILLA.contains(j.id)?" + vanilla":""),a,y+48+i*14,BLUE,b);
        }
        boolean restart=!home.target.equals("*")&&!home.sites.containsAll(j.blocks);
        String mode=j.replacePost?t("Remplacement","Replace"):j.retired?t("Retiré","Retired"):t("Brouillon valide","Draft valid");
        text(mode+(restart?t(" · Relancer"," · Restart"):""),a,y+132,restart?WARN:GREEN,b);
        footer(()->{home.book.jobs.put(j.id,j.copy());open(new Shelf(home,false));},t("Ajouter / modifier","Add / update"));
    }
}
final class Offer extends Ui {
    final Editor ed;
    final Row original,row;
    final String[] numbers;
    Offer(Editor e,Row r){super(e);ed=e;original=r;row=r.copy();numbers=new String[]{""+r.na,""+r.nb,""+r.nout,""+r.uses,""+r.xp,""+r.price};}
    void layout(){
        int w=Math.min(width-20,350),x=(width-w)/2,y=height/2-77;
        int left=Math.min(182,w/2+6),r=x+left+10,rw=w-left-10;
        panel(x-5,y-6,w+10,159,0xb0141a24,0xff5b5a45);
        center(ed.job.name+" · "+level(row.level),width/2,y-32,GOLD,w-50);
        btn("?",x+w-20,y-37,20,20,()->open(new Guide(this,3)));
        int bx=x+left/2-86;
        int u=left<176?115:100,ww=left<176?134:176;
        back.add(g->g.blit(GuiPipeline.TEXTURED,Identifier.withDefaultNamespace("textures/gui/container/villager.png"),bx+u-100,y+5,u,0,ww,70,512,256));
        back.add(g->g.centeredText(font,Component.literal(t("Échanges","Trades")),x+left/2,y+14,0xff404040));
        int[] coords={136,162,220};
        for(int i=0;i<3;i++){
            int n=i,sx=bx+coords[i]-100,sy=y+42;
            Hit hit=new Hit(sx,sy,16,16,()->open(new Picker(this,false,k->{if(n==0)row.a=k;else if(n==1)row.b=k;else row.out=k;})));
            hits.add(hit);back.add(g->{if(hit.over(g.mouseX(),g.mouseY()))g.fill(sx,sy,sx+16,sy+16,0x80ffffff);});
            item(new String[]{row.a,row.b,row.out}[i],()->previewCount(n),sx,sy);
        }
        btn(t("Retirer le coût B","Remove cost B"),x,y+85,left,18,()->{row.b="";numbers[1]="1";update();}).active=!row.b.isEmpty();
        btn(row.enabled?t("Activé","Enabled"):t("Désactivé","Disabled"),x,y+106,left,18,()->{row.enabled=!row.enabled;update();});
        boolean existing=ed.job.rows.contains(original);
        String[] labels={t("Coût A","Cost A"),t("Coût B","Cost B"),t("Résultat","Result"),t("Utilisations","Uses"),"XP",t("Multiplicateur","Multiplier")};
        for(int i=0;i<6;i++){
            int n=i,fy=y+i*20+(i>=3?5:0);
            text(labels[i],r,fy+4,WHITE,rw-55);
            field(numbers[i],r+rw-52,fy,52,v->numbers[n]=v);
        }
        back.add(g->g.horizontalLine(r,r+rw-1,y+60,0xff5b5a45));
        if(row.source.isEmpty()||existing)center(t("Cliquez sur les objets ou utilisez 1, 2, 3","Click items or use 1, 2, 3"),width/2,y-15,MUTED,w);
        else center(Catalog.simple(row.source)?t("Base locale · remplacement fixe si tiré","Local base · fixed replacement if drawn"):t("Exemple fixe · vérifier avant de remplacer","Fixed example · check before replacing"),width/2,y-14,WARN,w);
        btn(t("Dupliquer","Duplicate"),x,y+129,left,18,()->commit(true)).active=existing;
        btn(row.source.isEmpty()?t("Supprimer","Delete"):t("Restaurer","Restore"),r,y+129,rw,18,()->{ed.job.rows.remove(original);open(ed);}).active=existing;
        int fy=Math.min(height-27,y+164);
        btn(backText(),x,fy,left,20,this::onClose);
        btn(t("Valider","Apply"),r,fy,rw,20,()->commit(false));
    }
    int previewCount(int n){try{return Math.clamp(Integer.parseInt(numbers[n]),1,99);}catch(Exception e){return 1;}}
    public boolean keyPressed(net.minecraft.client.input.KeyEvent e){
        if(!(getFocused() instanceof EditBox)&&e.key()>=SDL_SCANCODE_1&&e.key()<=SDL_SCANCODE_3){hits.get(e.key()-SDL_SCANCODE_1).fn().run();return true;}
        return super.keyPressed(e);
    }
    void commit(boolean copy){
        try{
            row.na=Integer.parseInt(numbers[0]);row.nb=Integer.parseInt(numbers[1]);row.nout=Integer.parseInt(numbers[2]);
            row.uses=Integer.parseInt(numbers[3]);row.xp=Integer.parseInt(numbers[4]);row.price=Float.parseFloat(numbers[5].replace(',','.'));
            if(copy){var dup=row.copy();dup.source="";open(new Offer(ed,dup));return;}
            var j=ed.job.copy();int n=ed.job.rows.indexOf(original);
            if(n<0)j.rows.add(row);else j.rows.set(n,row);
            var b=home.book.copy();b.jobs.put(j.id,j);b.check(access());
            ed.job.rows=j.rows;open(ed);
        }catch(Exception e){fail(e);}
    }
}
