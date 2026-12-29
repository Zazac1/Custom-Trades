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

import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.core.component.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.villager.*;

public abstract class Ui extends Screen {
    static final int GOLD=0xffffdd88,BLUE=0xff91c9f0,MUTED=0xffbbbbbb,GREEN=0xff88ee99,WARN=0xffffaa77,WHITE=-1;
    final Screen parent;
    Home home;
    String note="";
    final List<Consumer<GuiGraphicsExtractor>> back=new ArrayList<>(),front=new ArrayList<>();
    final List<Hit> hits=new ArrayList<>();
    record Hit(int x,int y,int w,int h,Runnable fn){
        boolean over(double a,double b){return a>=x&&a<x+w&&b>=y&&b<y+h;}
    }
    Ui(Screen p){super(Component.literal("Custom Trades"));parent=p;if(p instanceof Ui u)home=u.home;}
    static String t(String fr,String en){return Minecraft.getInstance().options.languageCode.startsWith("fr")?fr:en;}
    String fit(String s,int w){if(font.width(s)<=w)return s;int n=s.length();while(n>0&&font.width(s.substring(0,n)+"…")>w)n--;return s.substring(0,n)+"…";}
    String saveText(){return t("Sauvegarder","Save");}
    String backText(){return t("Retour","Back");}
    String title(){return home==null?"Custom Trades":home.label();}
    void open(Screen s){minecraft.gui.setScreen(s);}
    public void onClose(){open(parent);}
    public boolean isPauseScreen(){return TradesClient.pending==null;}
    void update(){rebuildWidgets();}
    protected void init(){
        back.clear();front.clear();hits.clear();Skins.thumbnails.clear();Skins.preview="";
        layout();
    }
    abstract void layout();
    public void extractRenderState(GuiGraphicsExtractor g){
        if(!(this instanceof Home||this instanceof Shelf||this instanceof Modal))g.fill(0,0,width,height,0x990b1017);
        back.forEach(c->c.accept(g));super.extractRenderState(g);front.forEach(c->c.accept(g));
        if(!note.isEmpty())g.centeredText(font,fit(note,width-12),width/2,height-40,WARN);
    }
    public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        if(e.isLeftMouse())for(var h:hits)if(h.over(e.x(),e.y())){h.fn.run();return true;}
        return super.mouseClicked(e,twice);
    }
    Button btn(String label,int x,int y,int w,int h,Runnable action){
        String visible=fit(label,w-6);
        var b=addRenderableWidget(Button.builder(Component.literal(visible),ignored->action.run()).bounds(x,y,w,h).build());
        if(!visible.equals(label))tip(b,label);
        return b;
    }
    void tip(Button b,String label){b.setTooltip(Tooltip.create(Component.literal(label)));}
    EditBox field(String value,int x,int y,int w,Consumer<String> change){
        var b=addRenderableWidget(new EditBox(font,x,y,w,16,Component.literal(value)));
        b.setMaxLength(120);b.setValue(value);b.setResponder(change);return b;
    }
    void center(String s,int x,int y,int color,int w){front.add(g->g.centeredText(font,fit(s,w),x,y,color));}
    void text(String s,int x,int y,int color,int w){front.add(g->g.text(font,fit(s,w),x,y,color));}
    void panel(int x,int y,int w,int h,int fill,int line){
        back.add(g->{g.fill(x,y,x+w,y+h,fill);g.outline(x,y,w,h,line);});
    }
    void icon(String path,int x,int y){front.add(g->g.blit(GuiPipeline.TEXTURED,Trades.id("textures/gui/"+path+".png"),x,y,0,0,16,16,16,16));}
    void footer(Runnable next,String label){
        int w=Math.min(150,(width-24)/2);
        btn(backText(),width/2-w-3,height-27,w,20,this::onClose);
        btn(label,width/2+3,height-27,w,20,next);
    }
    static RegistryAccess access(){var c=Minecraft.getInstance().getConnection();return c==null?null:c.registryAccess();}
    public static ItemStack simple(String key){
        if(key.isBlank())return ItemStack.EMPTY;
        var id=Identifier.parse(key);
        if(access()!=null)return access().lookupOrThrow(Registries.ITEM).get(id).map(ItemStack::new).orElse(ItemStack.EMPTY);
        return BuiltInRegistries.ITEM.get(id).map(h->{
            if(!h.areComponentsBound())h.bindComponents(DataComponentMap.builder().set(DataComponents.ITEM_MODEL,id)
                .set(DataComponents.ITEM_NAME,Component.translatable(h.value().getDescriptionId())).set(DataComponents.MAX_STACK_SIZE,((fr.zazac1.customtrades.access.DefaultMaxStackSizeAccess)h.value()).customtrades$defaultMaxStackSize()).build());
            return new ItemStack(h);
        }).orElse(ItemStack.EMPTY);
    }
    ItemStack stack(String key,int count){
        if(key.isEmpty())return ItemStack.EMPTY;
        try{
            if(key.startsWith("@"))return home.book.stack(key,count,access());
            return simple(key).copyWithCount(count);
        }catch(Exception e){return simple("minecraft:barrier");}
    }
    void item(String key,int count,int x,int y){item(key,()->count,x,y);}
    void item(String key,IntSupplier amount,int x,int y){
        front.add(g->{int count=amount.getAsInt();var s=stack(key,count);if(s.isEmpty())return;
            g.item(s,x,y);if(count>1)g.itemDecorations(font,s,x,y);
            if(g.mouseX()>=x&&g.mouseY()>=y&&g.mouseX()<x+16&&g.mouseY()<y+16)
                g.setTooltipForNextFrame(font,s,g.mouseX(),g.mouseY());});
    }
    void portrait(Job j,String variant,int level,int x,int y,int w,int h){
        var profession=BuiltInRegistries.VILLAGER_PROFESSION.get(Identifier.parse(j.id)).orElseThrow();
        var type=BuiltInRegistries.VILLAGER_TYPE.get(Identifier.parse(variant)).orElseThrow();
        front.add(g->{
            var s=new VillagerRenderState();s.entityType=EntityTypes.VILLAGER;s.scale=1;s.ageScale=1;
            s.boundingBoxHeight=1.95f;s.boundingBoxWidth=.6f;s.eyeHeight=1.62f;s.lightCoords=15728880;
            s.pose=Pose.STANDING;s.ageInTicks=(System.nanoTime()/50000000L)%24000;
            s.villagerData=new VillagerData(type,profession,level);
            EntityPortraitWidget.extractEntityInInventoryFollowsMouse(g,x,y,x+w,y+h,Math.min(w*.67f,h*.43f),.0625f,.0016f,s);
        });
    }
    String level(int n){return Component.translatable("merchant.level."+n).getString();}
    String name(String id){return Component.translatable("entity.minecraft.villager."+Identifier.parse(id).getPath()).getString();}
    void badge(){panel(8,2,26,26,0xff505050,0xff505050);icon("world_globe",13,7);text(title(),40,11,WHITE,width-170);}
    void scroll(int x,int y,int h,int size,int visible,int offset,IntConsumer change){
        if(size<=visible)return;
        int travel=h-15;
        back.add(g->{g.fill(x,y,x+12,y+h,0xff5a5a5a);int a=y+travel*offset/(size-visible);
            g.fill(x+1,a,x+11,a+15,0xffdddddd);g.outline(x,a,12,15,0xff454545);});
        for(int i=0;i<h;i++){int n=Math.clamp((i-7)*(size-visible)/Math.max(1,travel),0,size-visible);
            hits.add(new Hit(x,y+i,12,1,()->change.accept(n)));}
    }
    void fail(Exception ex){
        String s=Objects.toString(ex.getMessage(),"");
        note=switch(s){
            case "capacity"->t("Limite de blocs. Réutilisez un bloc connu.","Block limit. Reuse a known block.");
            case "reserved"->t("Identifiant réservé","Reserved profession ID");
            case "png"->t("PNG RGBA 64 × 64 avec transparence requis","Transparent RGBA 64 × 64 PNG required");
            case "name"->t("Saisissez un nom valide","Enter a valid name");
            case "size"->t("Bibliothèque trop grande, brouillon conservé","Library too large, draft retained");
            case "skin"->t("Calque invalide ou endommagé","Invalid or damaged overlay");
            case "packet"->t("Envoi trop volumineux, brouillon conservé","Upload too large, draft retained");
            case "source"->t("Offre absente du catalogue serveur","Missing server trade");
            case "conflict"->t("Bloc déjà attribué","Workstation already assigned");
            case "revision"->t("Révision obsolète, brouillon conservé","Stale revision, draft retained");
            case "quantity","number"->t("Quantité ou valeur invalide","Invalid quantity or value");
            case "novice"->t("Il faut une offre novice active","Enable a novice trade");
            case "duplicate"->t("Offre en double","Duplicate offer");
            case "site"->t("Choisis un à quatre blocs","Select one to four blocks");
            case "item"->t("Objet invalide ou absent","Invalid or missing item");
            default->t("Données invalides ou fichier inaccessible","Invalid data or inaccessible file");
        };
    }
}
