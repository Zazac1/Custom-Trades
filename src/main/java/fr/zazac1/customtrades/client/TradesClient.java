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

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.*;

public final class TradesClient implements ClientModInitializer {
    static Wire.State state;
    static Home pending;
    static final Wire.Inbox incoming=new Wire.Inbox();
    static Wire.Batch request(Book draft,String target,long revision){
        return Wire.prepare(new Wire.State(target,revision,false,draft,List.of(),"save"),state.book(),true);
    }
    static void send(Wire.Batch batch){batch.send(packet->ClientPlayNetworking.send(packet));}
    public static String name(net.minecraft.world.entity.npc.villager.Villager v){
        String id=Trades.profession(v);
        if(!CUSTOM.contains(id))return null;
        Book book=v.level().isClientSide()?state==null?null:state.book():Trades.active;
        var job=book==null?null:book.jobs.get(id);
        return job==null?null:job.name;
    }
    static Integer prior;
    static int stable;
    static boolean offered;
    static boolean auto=!Files.exists(ROOT.resolve("manual"));
    public static boolean canEdit(){return state!=null&&state.admin()&&state.revision()>=0;}
    public static Screen open(Screen parent){return new Home(parent);}
    public void onInitializeClient(){
        ClientPlayNetworking.registerGlobalReceiver(Wire.Frame.ID,(payload,ctx)->incoming.add(payload));
        ClientPlayNetworking.registerGlobalReceiver(Wire.ID,(payload,ctx)->{
            if(payload.text().isEmpty()){
                incoming.clear();
                if(pending!=null){var h=pending;pending=null;h.closing=false;h.status(Ui.t("Réessayez, brouillon conservé","Try again, draft retained"));}
                return;
            }
            try{state=incoming.finish(payload,state==null?null:state.book(),false);}
            catch(Exception e){
                Trades.LOG.error("Rejected incomplete Custom Trades workspace",e);
                state=null;Skins.apply(new Book());
                if(pending!=null){var h=pending;pending=null;h.closing=false;h.status(Ui.t("Synchronisation refusée, reconnectez-vous","Sync failed, reconnect"));}
                return;
            }
            Skins.apply(state.book());
            Trades.LOG.info("Workspace {} revision {} admin {} status {}",state.target(),state.revision(),state.admin(),state.status());
            if(pending!=null&&!Set.of("join","changed").contains(state.status())){
                var dest=pending;pending=null;dest.ack(state);
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((h,c)->{incoming.clear();state=null;pending=null;Skins.apply(new Book());});
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            if(incoming.expired())incoming.clear();
            var screen=c.gui.screen();
            if(screen instanceof Ui && auto){
                if(prior==null)prior=c.options.guiScale().get();
                scale(c,Math.clamp(Math.min(c.getWindow().getWidth()/620,c.getWindow().getHeight()/350),1,3));
            }else if(prior!=null){int old=prior;prior=null;scale(c,old);}
            if(screen instanceof TitleScreen&&c.gui.overlay()==null&&c.player==null){
                if(++stable==40&&!offered&&Guide.invite()){
                    offered=true;
                    Guide.mark(-1);c.gui.setScreen(new Guide(screen,-1));
                }
            }else stable=0;
        });
    }
    static void scale(Minecraft c,int scale){
        if(c.options.guiScale().get()!=scale){c.options.guiScale().set(scale);c.resizeGui();}
    }
}
