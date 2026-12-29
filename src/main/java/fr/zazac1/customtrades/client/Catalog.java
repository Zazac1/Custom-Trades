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


import com.google.gson.*;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

// The server supplies pool membership. Bundled game data only seeds the fixed replacement form.
final class Catalog {
    static final Map<String,Optional<Row>> templates=new HashMap<>();
    static JsonObject vanilla(String name) throws Exception{
        try(var in=Catalog.class.getResourceAsStream("/data/minecraft/"+name+".json")){
            return JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in),StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
    static List<String> sources(String id,int tier){
        if(!VANILLA.contains(id))return List.of();
        var state=TradesClient.state;
        if(state!=null)return state.catalog().getOrDefault(id+"#"+tier,List.of());
        try{
            var json=vanilla("tags/villager_trade/"+Identifier.parse(id).getPath()+"/level_"+tier);
            var ids=new ArrayList<String>();
            for(var e:json.getAsJsonArray("values"))if(e.isJsonPrimitive())ids.add(e.getAsString());
            return ids;
        }catch(Exception e){return List.of();}
    }
    static int count(JsonObject o){return o.has("count")?o.get("count").getAsInt():1;}
    static Optional<Row> read(String src){
        if(!src.matches("minecraft:[a-z0-9_/-]+"))return Optional.empty();
        try{
            var raw=vanilla("villager_trade/"+Identifier.parse(src).getPath());
            var a=raw.getAsJsonObject("wants");var out=raw.getAsJsonObject("gives");
            var r=new Row();r.a=a.get("id").getAsString();r.na=count(a);
            r.out=out.get("id").getAsString();r.nout=count(out);
            if(raw.has("additional_wants")){
                var b=raw.getAsJsonObject("additional_wants");r.b=b.get("id").getAsString();r.nb=count(b);
            }
            if(raw.has("max_uses"))r.uses=raw.get("max_uses").getAsInt();
            if(raw.has("reputation_discount"))r.price=raw.get("reputation_discount").getAsFloat();
            if(raw.has("xp"))r.xp=raw.get("xp").getAsInt();
            if(!validItem(r.a)||!validItem(r.out)||!r.b.isBlank()&&!validItem(r.b))return Optional.empty();
            return Optional.of(r);
        }catch(Exception e){return Optional.empty();}
    }
    static boolean simple(String src){return templates.computeIfAbsent(src,Catalog::read).isPresent();}
    static Row fixed(String src,int tier){
        var r=templates.computeIfAbsent(src,Catalog::read).map(Row::copy).orElseGet(Row::new);
        r.level=tier;r.source=src;return r;
    }
}
