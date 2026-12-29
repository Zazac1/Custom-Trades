package fr.zazac1.customtrades;

import java.util.*;
import java.util.zip.*;
import java.io.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record Wire(String text) implements CustomPacketPayload {
    public record State(String target,long revision,boolean admin,Library.Book book,List<String> sites,String status,Map<String,List<String>> catalog){
        public State(String target,long revision,boolean admin,Library.Book book,List<String> sites,String status){
            this(target,revision,admin,book,sites,status,Map.of());
        }
    }
    // One control message commits the preceding frames. References are scoped
    // to the current connection and previous accepted state, never a global cache.
    record Manifest(State state,Map<String,String> overlays){}
    public record Batch(List<Frame> frames,Wire control){
        public void send(java.util.function.Consumer<CustomPacketPayload> send){
            frames.forEach(send);send.accept(control);
        }
    }
    public static final Type<Wire> ID=new Type<>(Trades.id("workspace_v2"));
    public static final StreamCodec<RegistryFriendlyByteBuf,Wire> CODEC=StreamCodec.composite(
        ByteBufCodecs.stringUtf8(300000),Wire::text,Wire::new);
    public static final StreamCodec<RegistryFriendlyByteBuf,Wire> UPLOAD=StreamCodec.composite(
        ByteBufCodecs.stringUtf8(32000),Wire::text,Wire::new);
    public Type<Wire> type(){return ID;}

    public record Frame(byte[] bytes) implements CustomPacketPayload {
        public static final Type<Frame> ID=new Type<>(Trades.id("overlay_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Frame> CODEC=StreamCodec.composite(
            ByteBufCodecs.byteArray(PixelCodec.MAX+1),Frame::bytes,Frame::new);
        public Type<Frame> type(){return ID;}
        static Frame pack(byte[] raw){
            byte[] out=new byte[raw.length+1];
            try(var zip=new Deflater(Deflater.BEST_SPEED)){
                zip.setInput(raw);zip.finish();
                int n=zip.deflate(out,1,raw.length);
                if(zip.finished()&&n<raw.length){
                    out[0]=1;return new Frame(Arrays.copyOf(out,n+1));
                }
            }
            System.arraycopy(raw,0,out,1,raw.length);
            return new Frame(out);
        }
        byte[] raw() throws DataFormatException{
            Library.require(bytes.length>1&&bytes.length<=PixelCodec.MAX+1,"skin");
            if(bytes[0]==0)return Arrays.copyOfRange(bytes,1,bytes.length);
            Library.require(bytes[0]==1,"skin");
            try(var zip=new Inflater()){
                zip.setInput(bytes,1,bytes.length-1);
                byte[] result=new byte[PixelCodec.MAX+1];
                int n=zip.inflate(result);
                Library.require(n<=PixelCodec.MAX&&zip.finished()&&zip.getRemaining()==0,"skin");
                return Arrays.copyOf(result,n);
            }
        }
    }
    static String hash(byte[] data){
        try{return Base64.getEncoder().encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(data));}
        catch(java.security.NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    static final int LIMIT=45;
    public static Batch prepare(State state,Library.Book previous,boolean upload){
        var refs=new TreeMap<String,String>();
        var frames=new LinkedHashMap<String,Frame>();
        Library.require(state.book.jobs.size()<=LIMIT,"size");
        state.book.jobs.forEach((key,job)->{
            if(job.pixels.isEmpty()){refs.put(key,"");return;}
            byte[] raw=PixelCodec.encode(job.pixels);
            String digest=hash(raw);
            refs.put(key,digest);
            var prior=previous==null?null:previous.jobs.get(key);
            if(prior==null||!job.pixels.equals(prior.pixels))frames.computeIfAbsent(digest,k->Frame.pack(raw));
        });
        String text=Library.META.toJson(new Manifest(state,refs));
        if(upload){
            var bytes=new ByteArrayOutputStream();
            byte[] raw=text.getBytes(UTF_8);
            Library.require(raw.length<=610000,"packet");
            try(var stream=new GZIPOutputStream(bytes)){stream.write(raw);}
            catch(IOException e){throw new UncheckedIOException(e);}
            text=Base64.getEncoder().encodeToString(bytes.toByteArray());
        }
        Library.require(text.length()<=(upload?32000:300000),"packet");
        return new Batch(List.copyOf(frames.values()),new Wire(text));
    }
    private Manifest manifest(boolean upload) throws IOException{
        if(!upload){
            Library.require(text.length()<=300000,"packet");
            return Library.META.fromJson(text,Manifest.class);
        }
        Library.require(text.length()<=32000,"packet");
        try(var stream=new GZIPInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(text)))){
            byte[] data=stream.readNBytes(610001);
            Library.require(data.length<=610000,"packet");
            return Library.META.fromJson(new String(data,UTF_8),Manifest.class);
        }
    }
    public static final class Inbox {
        private final List<Frame> frames=new ArrayList<>();
        private boolean invalid;
        private long started;
        public void clear(){frames.clear();invalid=false;}
        public boolean expired(){return (!frames.isEmpty()||invalid)&&System.nanoTime()-started>30_000_000_000L;}
        public void add(Frame frame){
            if(invalid)return;
            if(frames.isEmpty())started=System.nanoTime();
            if(expired()||frames.size()>=LIMIT||frame.bytes.length>PixelCodec.MAX+1){invalid=true;return;}
            frames.add(frame);
        }
        public State finish(Wire control,Library.Book previous,boolean upload)throws IOException,DataFormatException{
            try{
                Library.require(!invalid&&!expired(),"packet");
                Manifest m=control.manifest(upload);
                var state=m.state;var jobs=state.book.jobs;
                Library.require(state.book.format==2&&jobs.size()<=LIMIT&&jobs.keySet().equals(m.overlays.keySet()),"format");
                if(upload)Library.require("save".equals(state.status)&&state.sites.isEmpty()&&state.catalog.isEmpty(),"packet");
                var parts=new HashMap<String,byte[]>();
                for(Frame f:frames){
                    byte[] data=f.raw();
                    Library.require(parts.put(hash(data),data)==null,"skin");
                }
                var used=new HashSet<String>();
                for(var entry:jobs.entrySet()){
                    String key=entry.getKey(),ref=m.overlays.get(key);
                    var job=entry.getValue();
                    Library.require(key.equals(job.id)&&(Library.CUSTOM.contains(key)||Library.VANILLA.contains(key)),"id");
                    if(ref.isEmpty())continue;
                    byte[] raw=parts.get(ref);
                    if(raw!=null)used.add(ref);
                    else{
                        var prior=previous==null?null:previous.jobs.get(key);
                        Library.require(prior!=null&&!prior.pixels.isEmpty(),"skin");
                        raw=PixelCodec.encode(prior.pixels);
                        Library.require(hash(raw).equals(ref),"skin");
                    }
                    job.pixels=PixelCodec.decode(raw);
                }
                Library.require(used.size()==parts.size(),"skin");
                return state;
            }finally{clear();}
        }
    }
}
