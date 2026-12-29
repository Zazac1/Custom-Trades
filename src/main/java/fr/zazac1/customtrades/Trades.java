package fr.zazac1.customtrades;

import com.google.common.collect.ImmutableSet;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.village.poi.*;
import net.minecraft.world.entity.npc.villager.*;
import net.minecraft.world.level.storage.LevelResource;
import static fr.zazac1.customtrades.Library.*;

public final class Trades implements ModInitializer {
    public static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger("CustomTrades");
    public static volatile Book active=new Book();
    public static String target="";
    static long revision;
    static final Map<ResourceKey<PoiType>,String> loaded=new HashMap<>();
    static volatile Map<String,String> owners=Map.of();
    public static Collection<String> boundSites(){return List.copyOf(loaded.values());}
    public static Identifier id(String path){return Identifier.fromNamespaceAndPath("customtrades",path);}
    public static String profession(Villager v){return v.getVillagerData().profession().unwrapKey().orElseThrow().identifier().toString();}
    // Suppress the vanilla job site for both job search (including unemployed)
    // and assignment. Never turn off the fallback before replacement POIs exist.
    public static boolean allowsOriginal(Holder<PoiType> poi){
        String key=poi.unwrapKey().orElseThrow().identifier().toString();
        Job j=active.jobs.get(key);
        return j==null||!j.replacePost||!j.blocks.stream().allMatch(b->key.equals(owners.get(b)));
    }
    public static boolean accepts(VillagerProfession job,Holder<PoiType> poi,boolean seeking){
        String block=loaded.get(poi.unwrapKey().orElse(null));
        if(block==null)return false;
        String owner=owners.get(block);
        if(owner==null)return false;
        var id=BuiltInRegistries.VILLAGER_PROFESSION.getKey(job);
        Job j=active.jobs.get(owner);
        return id!=null && j!=null && (owner.equals(id.toString())||seeking&&!j.retired&&id.toString().equals("minecraft:none"));
    }
    private void bootstrap(){
        List<String> sites;
        try {
            sites=List.copyOf(POOL.start().sites);
            Library.registered=new RegistryPool(CUSTOM.size(),POOL.pois(),sites);
        } catch(Exception e){throw new IllegalStateException("Unsafe Custom Trades registry manifest. Restore matching config/customtrades before loading worlds.",e);}
        for(int i=0;i<POOL.pois();i++){
            ResourceKey<PoiType> key=ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE,id("work_"+i));
            if(i<sites.size()&&allowed(sites.get(i))){
                String block=sites.get(i);
                fr.zazac1.customtrades.mixin.Sites.customtrades$register(key,Set.copyOf(BuiltInRegistries.BLOCK.getValue(Identifier.parse(block)).getStateDefinition().getPossibleStates()),1,1);
                loaded.put(key,block);
            }else Registry.register(BuiltInRegistries.POINT_OF_INTEREST_TYPE,key,new PoiType(Set.of(),1,1));
        }
        for(String name:CUSTOM){
            var key=Identifier.parse(name);
            Registry.register(BuiltInRegistries.VILLAGER_PROFESSION,key,
                new VillagerProfession(Component.translatable("entity.customtrades.villager."+key.getPath()),
                h->false,h->false,ImmutableSet.of(),ImmutableSet.of(),SoundEvents.VILLAGER_WORK_MASON,new Int2ObjectOpenHashMap<>()));
        }
        LOG.info("Registered {} professions, {} POIs, {} active site bindings",CUSTOM.size(),POOL.pois(),loaded.size());
    }
    static void activate(Library lib,MinecraftServer server){
        Book next=lib.worlds.getOrDefault(target,new Book());
        next.check(server.registryAccess());
        Map<String,String> jobs=new HashMap<>();
        next.jobs.forEach((id,j)->j.blocks.forEach(b->{if(loaded.containsValue(b))jobs.put(b,id);}));
        owners=Map.copyOf(jobs);
        revision=lib.revision;
        active=next;
    }
    public static boolean permitted(MinecraftServer s,ServerPlayer p){
        return p.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER) ||
            s.getSingleplayerProfile()!=null&&s.getSingleplayerProfile().id().equals(p.getUUID());
    }
    static final Map<UUID,Wire.Inbox> incoming=new HashMap<>();
    static final Map<UUID,Long> last=new HashMap<>();
    static void sync(MinecraftServer s,ServerPlayer p,String status,Book previous){
        if(!ServerPlayNetworking.canSend(p,Wire.ID))return;
        boolean admin=permitted(s,p);
        Book view=admin?active:active.copy();
        if(!admin){view.items.clear();view.jobs.values().forEach(j->j.rows.clear());}
        var catalog=new TreeMap<String,List<String>>();
        if(admin)for(String id:VANILLA)for(int tier=1;tier<=5;tier++)
            catalog.put(id+"#"+tier,pool(id,tier,s.registryAccess()));
        if(JSON.toJson(catalog).length()>80000){LOG.warn("Trade catalog too large to synchronize");catalog.clear();}
        var state=new Wire.State(target,revision,admin,view,new ArrayList<>(loaded.values()),status,catalog);
        if(META.toJson(state).length()>295000)catalog.clear();
        var batch=Wire.prepare(state,previous,false);
        batch.send(packet->ServerPlayNetworking.send(p,packet));
    }
    public void onInitialize(){
        bootstrap();
        PayloadTypeRegistry.clientboundPlay().register(Wire.ID,Wire.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Wire.ID,Wire.UPLOAD);
        PayloadTypeRegistry.clientboundPlay().register(Wire.Frame.ID,Wire.Frame.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Wire.Frame.ID,Wire.Frame.CODEC);
        ServerLifecycleEvents.SERVER_STARTING.register(s->{
            target=s.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString();
            try{activate(load(),s);LOG.info("Target {} revision {} jobs {}",target,revision,active.jobs.keySet());}
            catch(Exception e){revision=-1;LOG.error("Library refused, no custom trades applied",e);}
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(s->{incoming.clear();last.clear();owners=Map.of();active=new Book();target="";});
        ServerPlayConnectionEvents.JOIN.register((h,sender,s)->sync(s,h.player,"join",null));
        ServerPlayConnectionEvents.DISCONNECT.register((h,s)->{
            incoming.remove(h.player.getUUID());last.remove(h.player.getUUID());
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s->
            incoming.values().removeIf(Wire.Inbox::expired));
        ServerPlayNetworking.registerGlobalReceiver(Wire.Frame.ID,(payload,ctx)->{
            if(permitted(ctx.server(),ctx.player()))
                incoming.computeIfAbsent(ctx.player().getUUID(),k->new Wire.Inbox()).add(payload);
        });
        ServerPlayNetworking.registerGlobalReceiver(Wire.ID,(payload,ctx)->{
            ServerPlayer p=ctx.player();
            MinecraftServer s=ctx.server();
            var inbox=incoming.remove(p.getUUID());
            long now=System.nanoTime();
            Long prior=last.get(p.getUUID());
            if(prior!=null&&now-prior<500_000_000L){
                if(ServerPlayNetworking.canSend(p,Wire.ID))ServerPlayNetworking.send(p,new Wire(""));
                return;
            }
            last.put(p.getUUID(),now);
            if(!permitted(s,p)){
                LOG.info("Denied editor write (non-OP)");
                sync(s,p,"denied",active);return;
            }
            try{
                var request=(inbox==null?new Wire.Inbox():inbox).finish(payload,active,true);
                require(target.equals(request.target())&&revision>=0&&request.revision()==revision,"revision");
                Book previous=active;
                activate(save(revision,target,request.book(),s.registryAccess()),s);
                for(var client:s.getPlayerList().getPlayers())sync(s,client,client==p?"saved":"changed",previous);
            }catch(Exception e){sync(s,p,Set.of("capacity","revision","reserved").contains(String.valueOf(e.getMessage()))?e.getMessage():"invalid",active);}
        });
    }
}
