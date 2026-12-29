package fr.zazac1.customtrades;

import com.google.gson.*;
import java.util.*;
import java.nio.file.*;
import java.io.IOException;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponentExactPredicate;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.trading.*;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.block.Blocks;

public final class Library {
    public static final Gson JSON = new GsonBuilder().disableHtmlEscaping().create();
    // The control channel cannot deserialize inline pixels, including legacy maps.
    static final Gson META=new GsonBuilder().disableHtmlEscaping().setExclusionStrategies(new ExclusionStrategy(){
        public boolean shouldSkipClass(Class<?> c){return false;}
        public boolean shouldSkipField(FieldAttributes f){return f.getDeclaringClass()==Job.class&&f.getName().equals("pixels");}
    }).create();
    public static final Path ROOT = FabricLoader.getInstance().getConfigDir().resolve("customtrades");
    static final Path FILE = ROOT.resolve("library.json");
    public static final List<String> VANILLA = Arrays.stream("armorer butcher cartographer cleric farmer fisherman fletcher leatherworker librarian mason shepherd toolsmith weaponsmith".split(" ")).map(s->"minecraft:"+s).toList();
    public static final RegistryPool POOL=RegistryPool.read();
    public static final List<String> CUSTOM=POOL.keys();
    static RegistryPool registered=POOL;
    public int format=2;
    public long revision;
    public Map<String,Book> worlds=new TreeMap<>();
    // Append-only. A saved POI index is never reassigned to another block.
    public List<String> sites=new ArrayList<>();
    public static class Book {
        public int format=2;
        public Map<String,Job> jobs=new TreeMap<>();
        public Map<String,String> items=new TreeMap<>();
        public Book copy(){return JSON.fromJson(JSON.toJson(this),Book.class);}
        public void check(RegistryAccess access) {
            require((format==1||format==2) && jobs.size()<=VANILLA.size()+CUSTOM.size() && items.size()<=32 && META.toJson(this).length()<=200000,"size");
            require(JSON.toJson(this).getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=800000,"size");
            Set<String> seen=new HashSet<>();
            items.forEach((key,value)->{
                require(key.matches("@[a-z0-9_]{1,28}") && value.length()<16000,"item");
                if(access!=null) stack(key,1,access);
            });
            for(var e:jobs.entrySet()){
                Job j=e.getValue();
                require((CUSTOM.contains(j.id)||VANILLA.contains(j.id)) && e.getKey().equals(j.id),"id");
                require(!j.name.isBlank() && j.name.length()<=32 && j.name.chars().allMatch(c->c>=32 && c!=167),"name");
                require(j.base.isEmpty()||VANILLA.contains(j.base),"skin");
                require(j.pixels.size()<=4096 && j.pixels.entrySet().stream().allMatch(p->p.getKey()>=0 && p.getKey()<4096 && p.getValue()!=null),"skin");
                require(j.blocks.size()<=4 && (!CUSTOM.contains(j.id)||!j.blocks.isEmpty()),"site");
                require(!j.replacePost || (VANILLA.contains(j.id)&&!j.blocks.isEmpty()),"site");
                require(!j.retired || CUSTOM.contains(j.id),"id");
                for(String s:j.blocks) require(seen.add(s)&&allowed(s),"conflict");
                require(j.rows.size()<=64,"size");
                Set<String> unique=new HashSet<>();
                for(Row r:j.rows){
                    require(r.level>=1&&r.level<=5&&r.xp>=0&&r.xp<=1000&&r.uses>=1&&r.uses<=9999&&Float.isFinite(r.price)&&r.price>=0&&r.price<=10,"number");
                    if(!r.source.isEmpty()){
                        require(VANILLA.contains(j.id)&&Identifier.tryParse(r.source)!=null,"source");
                        if(access!=null&&access.lookup(Registries.TRADE_SET).isPresent())require(pool(j.id,r.level,access).contains(r.source),"source");
                    }
                    require(unique.add(r.level+"|"+(r.source.isEmpty()?List.of(r.a,r.na,r.b,r.nb,r.out,r.nout):r.source)),"duplicate");
                    for(String key:List.of(r.a,r.b,r.out))if(!key.isEmpty()){
                        require(key.startsWith("@")?items.containsKey(key):validItem(key),"item");
                    }
                    require(!r.a.isBlank()&&!r.out.isBlank()&&r.na>0&&r.nb>0&&r.nout>0&&Math.max(r.na,Math.max(r.nb,r.nout))<=99,"number");
                    if(access!=null) r.make(this,access);
                    else{
                        checkLimit(r.a,r.na);
                        if(!r.b.isBlank())checkLimit(r.b,r.nb);
                        checkLimit(r.out,r.nout);
                    }
                }
                if(CUSTOM.contains(j.id))require(j.rows.stream().anyMatch(r->r.level==1&&r.enabled),"novice");
            }
        }
        private static void checkLimit(String key,int count){
            if(key.startsWith("@"))return;
            var item=BuiltInRegistries.ITEM.getValue(Identifier.parse(key));
            require(count<=((fr.zazac1.customtrades.access.DefaultMaxStackSizeAccess)item).customtrades$defaultMaxStackSize(),"quantity");
        }
        public ItemStack stack(String key,int count,RegistryAccess access){
            ItemStack s;
            if(key.startsWith("@")){
                try {
                    s=ItemStack.CODEC.parse(RegistryOps.create(NbtOps.INSTANCE,access),TagParser.parseCompoundFully(items.get(key))).getOrThrow();
                }catch(Exception e){throw new IllegalArgumentException("item");}
            }else s=new ItemStack(access.lookupOrThrow(Registries.ITEM).get(Identifier.parse(key)).orElseThrow());
            require(!s.isEmpty()&&count>0&&count<=s.getMaxStackSize(),"quantity");
            return s.copyWithCount(count);
        }
        public void capture(String ref,ItemStack held,RegistryAccess access){
            require(!held.isEmpty()&&!items.containsKey(ref),"item");
            String data=ItemStack.CODEC.encodeStart(RegistryOps.create(NbtOps.INSTANCE,access),held.copyWithCount(1)).getOrThrow().toString();
            items.put(ref,data);
            try{require(ItemStack.isSameItemSameComponents(held,stack(ref,1,access)),"item");}
            catch(RuntimeException e){items.remove(ref);throw e;}
        }
    }
    public static class Job {
        public String id,name,base="";
        public boolean replacePost,retired;
        public List<String> blocks=new ArrayList<>();
        public List<Row> rows=new ArrayList<>();
        @com.google.gson.annotations.JsonAdapter(value=PixelCodec.class,nullSafe=false)
        public Map<Integer,Integer> pixels=new TreeMap<>();
        private Job(){} // Initialize empty pixels even when decoding a metadata-only job.
        public Job(String id,String name){this.id=id;this.name=name;if(VANILLA.contains(id))base=id;}
        public Job copy(){return JSON.fromJson(JSON.toJson(this),Job.class);}
        public static Job sample(String key,String name){
            Job j=new Job(key,name);
            j.blocks.add("minecraft:amethyst_block");
            String[] outputs={"amethyst_shard","spyglass","tinted_glass","quartz_block","diamond"};
            for(int i=0;i<5;i++){
                Row r=new Row(); r.level=i+1;r.out="minecraft:"+outputs[i];r.na=i+1;
                r.xp=new int[]{10,60,80,100,10}[i];r.uses=4;
                if(i==1)r.b="minecraft:amethyst_shard";
                j.rows.add(r);
            }
            // Original lapidary tabard, gold piping and amethyst emblem.
            for(int y=44;y<62;y++)for(int x=0;x<28;x++){
                int k=Math.abs(2*x-19)+Math.abs(2*y-109);
                j.pixels.put(64*y+x,k<=4?0xffefb9ff:k<=8||y==60||x==6||x==13?0xffffc654:y%5==1?0xff126078:0xff134055);
            }
            // Crossed arms occupy V=38..45. The hat brim begins at V=47.
            for(int y=38;y<46;y++)for(int x=40;x<64;x++)
                j.pixels.put(64*y+x,y==44?0xffffc654:0xff126078);
            for(int y=20;y<38;y++) for(int x=16;x<40;x++){
                int k=Math.abs(2*x-47)+Math.abs(2*y-51);
                j.pixels.put(64*y+x,k<=5?0xffefb9ff:k<=9||y==32||x==20||x==27?0xffffc654:y%5==1?0xff126078:0xff134055);
            }
            for(int y=12;y<=13;y++)for(int x=0;x<32;x++)j.pixels.put(64*y+x,x%8==4?0xfffcd77e:0xff8945b5);
            return j;
        }
    }
    public static class Row {
        public int level=1,na=1,nb=1,nout=1,uses=12,xp=10;
        public float price=0.05f;
        public boolean enabled=true;
        public String a="minecraft:emerald",b="",out="minecraft:bread",source="";
        public Row copy(){return JSON.fromJson(JSON.toJson(this),Row.class);}
        private ItemCost cost(Book book,String key,int count,RegistryAccess a){
            var s=book.stack(key,count,a);
            return key.startsWith("@")?new ItemCost(s.typeHolder(),count,DataComponentExactPredicate.allOf(s.getComponents())):new ItemCost(s.typeHolder(),count,DataComponentExactPredicate.EMPTY);
        }
        public MerchantOffer make(Book book,RegistryAccess access){
            return new MerchantOffer(cost(book,a,na,access),b.isEmpty()?Optional.empty():Optional.of(cost(book,b,nb,access)),book.stack(out,nout,access),uses,xp,price);
        }
    }
    public static List<String> pool(String job,int level,RegistryAccess access){
        var k=BuiltInRegistries.VILLAGER_PROFESSION.getValue(Identifier.parse(job)).getTrades(level);
        if(k==null||access==null)return List.of();
        return access.lookup(Registries.TRADE_SET).flatMap(reg->reg.getOptional(k)).stream().flatMap(t->t.trades().stream())
            .flatMap(h->h.unwrapKey().stream()).map(x->x.identifier().toString()).toList();
    }
    public static boolean validItem(String key){
        Identifier i=Identifier.tryParse(key);
        return i!=null&&i.toString().equals(key)&&BuiltInRegistries.ITEM.getOptional(i).filter(x->x!=Items.AIR).isPresent();
    }
    public static boolean allowed(String key){
        Identifier i=Identifier.tryParse(key);
        if(i==null||!i.toString().equals(key))return false;
        var block=BuiltInRegistries.BLOCK.getValue(i);
        return block!=null && block!=Blocks.AIR && block.asItem()!=Items.AIR &&
            block.getStateDefinition().getPossibleStates().stream().allMatch(s->PoiTypes.forState(s).map(h->h.unwrapKey().orElseThrow().identifier().getNamespace().equals("customtrades")).orElse(true));
    }
    public static void require(boolean ok,String message){if(!ok)throw new IllegalArgumentException(message);}
    public static String read(Path file,int limit)throws IOException{
        require(Files.size(file)<=limit,"size");return Files.readString(file);
    }
    public static Library load()throws IOException {
        Library l=Files.exists(FILE)?JSON.fromJson(read(FILE,4000000),Library.class):new Library();
        require(l.format==1||l.format==2,"format");
        for(Book b:l.worlds.values()){
            require(b.format==1||b.format==2,"format");
            b.format=2;
        }
        registered.verify(l);
        return l;
    }
    public static synchronized Library save(long expected,String target,Book draft,RegistryAccess access)throws IOException{
        draft.check(access);
        Files.createDirectories(ROOT);
        try(var channel=java.nio.channels.FileChannel.open(ROOT.resolve("library.lock"),StandardOpenOption.CREATE,StandardOpenOption.WRITE);
            var lock=channel.lock()){
            Library disk=load();
            require(expected==disk.revision,"revision");
            if(!target.equals("*")){
                Book previous=disk.worlds.get(target);
                if(previous!=null)for(String key:CUSTOM)
                    require(!previous.jobs.containsKey(key)||draft.jobs.containsKey(key),"reserved");
                for(Job j:draft.jobs.values())for(String s:j.blocks)if(!disk.sites.contains(s))disk.sites.add(s);
            }
            require(disk.sites.size()<=POOL.pois(),"capacity");
            disk.worlds.put(target,draft.copy());
            boolean migrate=disk.format==1;
            disk.format=2;
            disk.worlds.values().forEach(b->b.format=2);
            disk.revision++;
            String bytes=JSON.toJson(disk);
            require(bytes.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=4000000,"size");
            Path tmp=ROOT.resolve("library.tmp");
            if(migrate&&Files.exists(FILE)&&!Files.exists(ROOT.resolve("library.v1.bak")))
                Files.copy(FILE,ROOT.resolve("library.v1.bak"));
            Files.writeString(tmp,bytes);
            if(Files.exists(FILE))Files.copy(FILE,ROOT.resolve("library.previous"),StandardCopyOption.REPLACE_EXISTING);
            Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
            return disk;
        }
    }
}
