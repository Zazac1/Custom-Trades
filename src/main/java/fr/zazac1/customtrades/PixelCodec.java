package fr.zazac1.customtrades;

import com.google.gson.TypeAdapter;
import com.google.gson.stream.*;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.zip.CRC32;
import static fr.zazac1.customtrades.Library.require;

/** CT1. Big-endian ARGB, with an independent presence bit so erase != inherit.
 * Disk is never inflated. At most one allocation per plane for pixel storage. */
public final class PixelCodec extends TypeAdapter<Map<Integer,Integer>> {
    static final int COUNT=4096, MASK=512, MAX=1+MASK+4*COUNT+4;
    private static int crc(byte[] data,int len){
        var crc=new CRC32();crc.update(data,0,len);return (int)crc.getValue();
    }
    static byte[] encode(Map<Integer,Integer> map){
        int n=map.size();
        require(n<=COUNT,"skin");
        boolean sparse=n<256;
        var buf=ByteBuffer.allocate(1+(sparse?6*n:MASK+4*n)+4);
        buf.put((byte)(sparse?1:2));
        if(!sparse)buf.position(1+MASK);
        int[] keys=map.keySet().stream().mapToInt(Integer::intValue).sorted().toArray();
        for(int k:keys){
            require(k>=0&&k<COUNT&&map.get(k)!=null,"skin");
            if(sparse)buf.putShort((short)k);
            else buf.array()[1+k/8]|=(byte)(1<<(k%8));
            buf.putInt(map.get(k));
        }
        buf.putInt(crc(buf.array(),buf.position()));
        return buf.array();
    }
    static Map<Integer,Integer> decode(byte[] data){
        int end=data.length-4;
        require(end>=1&&data.length<=MAX,"skin");
        var buf=ByteBuffer.wrap(data);
        require(crc(data,end)==buf.getInt(end),"skin");
        int tag=buf.get();
        boolean sparse=tag==1;
        require(sparse||tag==2,"skin");
        int n=sparse?(end-1)/6:(end-1-MASK)/4;
        require(sparse?n<256&&end==1+n*6:n>=256&&end==1+MASK+4*n,"skin");
        var map=new Int2IntOpenHashMap(n);
        if(sparse){
            int last=-1;
            for(int i=0;i<n;i++){
                int k=buf.getShort();require(k>last&&k<COUNT,"skin");
                map.put(k,buf.getInt());last=k;
            }
        }else{
            buf.position(1+MASK);
            for(int i=0;i<COUNT;i++)if((data[1+i/8]&(1<<(i%8)))!=0){
                require(buf.position()<end,"skin");
                map.put(i,buf.getInt());
            }
        }
        require(buf.position()==end,"skin");
        return map;
    }
    @Override public void write(JsonWriter out,Map<Integer,Integer> pixels)throws IOException{
        out.value("ct1."+Base64.getEncoder().encodeToString(encode(pixels)));
    }
    @Override public Map<Integer,Integer> read(JsonReader in)throws IOException{
        if(in.peek()==JsonToken.BEGIN_OBJECT){
            // Exact legacy integer map, including a zero value for explicit transparency.
            Map<Integer,Integer> old=new TreeMap<>();
            in.beginObject();
            while(in.hasNext()){
                int k=Integer.parseInt(in.nextName());
                require(k>=0&&k<COUNT&&old.putIfAbsent(k,in.nextInt())==null,"skin");
            }
            in.endObject();return old;
        }
        String text=in.nextString();
        require(text.startsWith("ct1.")&&text.length()<=4+4*((MAX+2)/3),"skin");
        return decode(Base64.getDecoder().decode(text.substring(4)));
    }
}
