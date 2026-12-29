package fr.zazac1.customtrades;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import static fr.zazac1.customtrades.Library.*;

/** Read once before registration. Numeric registry IDs are never used as persistent keys. */
public record RegistryPool(int professions,int pois,List<String> prefix) {
    private static final String ORIGINAL="lapidary weaver gardener potter jeweler navigator beekeeper sculptor";
    public RegistryPool {
        require(professions>=8&&professions<=32&&pois>=64&&pois<=128,"pool.properties: professions 8..32, pois 64..128");
        prefix=List.copyOf(prefix);
        require(prefix.size()<=pois&&new HashSet<>(prefix).size()==prefix.size(),"invalid POI prefix");
    }
    List<String> keys(){
        var names=new ArrayList<>(Arrays.asList(ORIGINAL.split(" ")));
        for(int i=9;i<=professions;i++)names.add("slot_"+i);
        return names.stream().map(n->"customtrades:"+n).toList();
    }
    void verify(Library lib){
        require(lib.sites.size()>=prefix.size()&&lib.sites.subList(0,prefix.size()).equals(prefix),
            "POI order changed or library.json missing. Restore matching Custom Trades files.");
        require(lib.sites.size()<=pois&&new HashSet<>(lib.sites).size()==lib.sites.size(),"invalid POI manifest");
        for(var book:lib.worlds.values())for(var key:book.jobs.keySet())
            require(!key.startsWith("customtrades:")||CUSTOM.contains(key),"pool.properties does not cover "+key);
    }
    static RegistryPool read(){
        Path cfg=ROOT.resolve("pool.properties"),floor=ROOT.resolve("pool-floor.json");
        try{
            var p=new Properties();
            if(Files.exists(cfg))p.load(new java.io.StringReader(Library.read(cfg,1024)));
            require(Set.of("professions","pois").containsAll(p.stringPropertyNames()),"unknown pool.properties setting");
            var requested=new RegistryPool(Integer.parseInt(p.getProperty("professions","8").trim()),
                Integer.parseInt(p.getProperty("pois","64").trim()),List.of());
            if(!Files.exists(floor))return requested;
            var old=JSON.fromJson(Library.read(floor,100000),RegistryPool.class);
            return new RegistryPool(Math.max(old.professions,requested.professions),Math.max(old.pois,requested.pois),old.prefix);
        }catch(IOException e){throw new IllegalStateException("Cannot read Custom Trades pool",e);}
    }
    // Record only bindings about to enter Minecraft. A draft can append more for the next boot.
    Library start()throws IOException {
        Files.createDirectories(ROOT);
        try(var channel=java.nio.channels.FileChannel.open(ROOT.resolve("library.lock"),StandardOpenOption.CREATE,StandardOpenOption.WRITE);
            var lock=channel.lock()){
            require(equals(read()),"pool changed during startup");
            var lib=load();
            var next=new RegistryPool(professions,pois,lib.sites);
            if(!equals(next)||professions>8||pois>64){
                Path tmp=ROOT.resolve("pool-floor.tmp");
                Files.writeString(tmp,JSON.toJson(next));
                Files.move(tmp,ROOT.resolve("pool-floor.json"),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
            }
            return lib;
        }
    }
}
