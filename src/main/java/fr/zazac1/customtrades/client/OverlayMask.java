package fr.zazac1.customtrades.client;

import java.nio.ByteBuffer;
import java.util.Map;
import java.util.zip.CRC32;
import static fr.zazac1.customtrades.Library.require;

/** Optional private PNG chunk. One bit per pixel distinguishes erase from inherit.
 * An image editor changing IDAT should discard this unsafe-to-copy chunk.
 */
final class OverlayMask {
    static final int TYPE=0x63744d53; // ctMS
    static final int BYTES=4096/8;
    static byte[] encode(byte[] png, Map<Integer,Integer> pixels){
        if(pixels.values().stream().noneMatch(c->(c>>>24)==0))return png;
        int offset=png.length-12;
        require(ByteBuffer.wrap(png).getInt(offset+4)==0x49454e44,"png");
        var out=ByteBuffer.allocate(png.length+BYTES+12);
        out.put(png,0,offset).putInt(BYTES).putInt(TYPE);
        pixels.forEach((k,c)->{
            if((c>>>24)==0){
                int i=offset+8+(k>>3);
                out.put(i,(byte)(out.get(i)|(1<<(k&7))));
            }
        });
        CRC32 crc=new CRC32();
        crc.update(out.array(),offset+4,BYTES+4);
        out.position(offset+8+BYTES).putInt((int)crc.getValue()).put(png,offset,12);
        return out.array();
    }
    static void decode(byte[] png,Map<Integer,Integer> pixels){
        var b=ByteBuffer.wrap(png);
        boolean found=false;
        for(int i=8;i<=png.length-12;){
            int length=b.getInt(i),type=b.getInt(i+4);
            require(length>=0&&length<=png.length-i-12,"png");
            if(type==0x49454e44)return;
            if(type==TYPE){
                require(!found&&length==BYTES,"png");found=true;
                var crc=new CRC32();crc.update(png,i+4,length+4);
                require(b.getInt(i+8+length)==(int)crc.getValue(),"png");
                for(int k=0;k<4096;k++)if((png[i+8+(k>>3)]&(1<<(k&7)))!=0){
                    require(!pixels.containsKey(k),"png");
                    pixels.put(k,0);
                }
            }
            i+=length+12;
        }
        throw new IllegalArgumentException("png");
    }
}
